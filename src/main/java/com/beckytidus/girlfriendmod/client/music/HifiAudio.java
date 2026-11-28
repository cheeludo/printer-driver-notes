package com.beckytidus.girlfriendmod.client.music;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The hi-fi's sound: one song is decoded once (in stereo) and shared by every speaker wired to the amp, so they all
 * play the same moment of the song. Each speaker gets its own "tap": the left channel, the right one, or both; a
 * subwoofer's tap keeps only the bass (a low-pass filter, boosted); a TV's tap also measures the bands for its
 * visualizer. Every tap is mono, so it sounds from its own spot in the world.
 */
@Environment(EnvType.CLIENT)
public final class HifiAudio {
    private HifiAudio() {
    }

    // ---------------------------------------------------------------- decoding (stereo)

    /** Fills l/r with up to max frames; returns how many, or -1 at the end. */
    interface Src {
        float rate();

        int read(short[] l, short[] r, int max) throws IOException;

        void close();
    }

    static Src open(Path file) throws IOException {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (n.endsWith(".mp3")) return new Mp3Src(file);
        AudioStream s;
        if (n.endsWith(".wav")) s = new WavStream(file);
        else {
            Object ogg = new net.minecraft.client.sounds.JOrbisAudioStream(new BufferedInputStream(Files.newInputStream(file)));
            if (!(ogg instanceof AudioStream a)) throw new IOException("can't play " + file.getFileName());
            s = a;
        }
        return new StreamSrc(s);
    }

    private static final class Mp3Src implements Src {
        private final InputStream in;
        private final Bitstream bits;
        private final Decoder decoder = new Decoder();
        private float rate = 44100;
        private short[] pl = new short[2304], pr = new short[2304];
        private int plen, pat;

        Mp3Src(Path file) throws IOException {
            in = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
            bits = new Bitstream(in);
            if (!next()) throw new IOException("not an MP3: " + file.getFileName());
        }

        private boolean next() {
            try {
                Header h = bits.readFrame();
                if (h == null) return false;
                SampleBuffer out = (SampleBuffer) decoder.decodeFrame(h, bits);
                rate = h.frequency();
                short[] buf = out.getBuffer();
                int ch = Math.max(1, decoder.getOutputChannels()), n = out.getBufferLength() / ch;
                if (pl.length < n) {
                    pl = new short[n];
                    pr = new short[n];
                }
                for (int i = 0; i < n; i++) {
                    pl[i] = buf[i * ch];
                    pr[i] = buf[i * ch + (ch > 1 ? 1 : 0)];
                }
                plen = n;
                pat = 0;
                bits.closeFrame();
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @Override
        public float rate() {
            return rate;
        }

        @Override
        public int read(short[] l, short[] r, int max) {
            int got = 0;
            while (got < max) {
                if (pat >= plen && !next()) break;
                int k = Math.min(plen - pat, max - got);
                System.arraycopy(pl, pat, l, got, k);
                System.arraycopy(pr, pat, r, got, k);
                pat += k;
                got += k;
            }
            return got == 0 ? -1 : got;
        }

        @Override
        public void close() {
            try {
                bits.close();
            } catch (Exception ignored) {
            }
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** OGG / WAV: 16-bit PCM, one or two channels. */
    private static final class StreamSrc implements Src {
        private final AudioStream s;
        private final int ch;
        private final float rate;
        private ByteBuffer left;

        StreamSrc(AudioStream s) {
            this.s = s;
            AudioFormat f = s.getFormat();
            ch = Math.max(1, f.getChannels());
            rate = f.getSampleRate();
        }

        @Override
        public float rate() {
            return rate;
        }

        @Override
        public int read(short[] l, short[] r, int max) throws IOException {
            int got = 0;
            while (got < max) {
                if (left == null || left.remaining() < 2 * ch) {
                    left = s.read(Math.max(4096, (max - got) * 2 * ch));
                    if (left == null || left.remaining() < 2 * ch) break;
                    left.order(ByteOrder.LITTLE_ENDIAN);
                }
                while (got < max && left.remaining() >= 2 * ch) {
                    short a = left.getShort();
                    short b = ch > 1 ? left.getShort() : a;
                    for (int c = 2; c < ch; c++) left.getShort();
                    l[got] = a;
                    r[got] = b;
                    got++;
                }
            }
            return got == 0 ? -1 : got;
        }

        @Override
        public void close() {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    // ---------------------------------------------------------------- the shared song

    /** The decoded song, kept in chunks until every tap has played past them. */
    public static final class Song {
        private static final int CHUNK = 4096, MAX_AHEAD = 44100 * 20;
        private final Src src;
        private final ArrayDeque<short[][]> chunks = new ArrayDeque<>();
        private long firstFrame, endFrame;
        private boolean eof;
        private final List<Tap> taps = new ArrayList<>();
        public final float rate;
        /** Played / total isn't known for streams, so this is just seconds in. */
        public volatile float seconds;

        Song(Src src) {
            this.src = src;
            this.rate = src.rate();
        }

        public static Song open(Path file) throws IOException {
            return new Song(HifiAudio.open(file));
        }

        public synchronized Tap tap(String kind, float volume, float bass) {
            Tap t = new Tap(this, kind, volume, bass);
            // a speaker plugged in mid-song joins in where the others are, not back at the start
            for (Tap o : taps) if (!o.closed) t.pos = Math.max(t.pos, o.pos);
            taps.add(t);
            return t;
        }

        public synchronized boolean finished() {
            if (!eof) return false;
            for (Tap t : taps) if (!t.closed && t.pos < endFrame) return false;
            return true;
        }

        public synchronized void close() {
            for (Tap t : taps) t.closed = true;
            chunks.clear();
            src.close();
        }

        /** Copies frames [from, from+n) into l/r. Returns how many were there (0 = song over). */
        synchronized int copy(long from, short[] l, short[] r, int n) throws IOException {
            if (from < firstFrame) from = firstFrame; // fell too far behind: skip ahead
            while (!eof && endFrame < from + n) {
                short[] a = new short[CHUNK], b = new short[CHUNK];
                int k = src.read(a, b, CHUNK);
                if (k <= 0) {
                    eof = true;
                    break;
                }
                if (k < CHUNK) {
                    a = java.util.Arrays.copyOf(a, k);
                    b = java.util.Arrays.copyOf(b, k);
                }
                chunks.add(new short[][]{a, b});
                endFrame += k;
            }
            int got = 0;
            long at = firstFrame;
            for (short[][] c : chunks) {
                int len = c[0].length;
                if (at + len <= from) {
                    at += len;
                    continue;
                }
                int off = (int) Math.max(0, from + got - at);
                int k = Math.min(len - off, n - got);
                if (k > 0) {
                    System.arraycopy(c[0], off, l, got, k);
                    System.arraycopy(c[1], off, r, got, k);
                    got += k;
                }
                at += len;
                if (got >= n) break;
            }
            trim();
            seconds = Math.max(seconds, (from + got) / rate);
            return got;
        }

        /** Drops chunks every tap has played (or that are far behind the leader). */
        private void trim() {
            long min = Long.MAX_VALUE, max = 0;
            for (Tap t : taps) {
                if (t.closed) continue;
                min = Math.min(min, t.pos);
                max = Math.max(max, t.pos);
            }
            if (min == Long.MAX_VALUE) min = endFrame;
            min = Math.max(min, max - MAX_AHEAD);
            while (!chunks.isEmpty() && firstFrame + chunks.peekFirst()[0].length <= min) firstFrame += chunks.pollFirst()[0].length;
        }
    }

    // ---------------------------------------------------------------- one speaker's stream

    public static final class Tap implements AudioStream {
        private final Song song;
        public final String kind;
        private final AudioFormat format;
        long pos;
        volatile boolean closed;
        public volatile float volume, bass;
        /** Loudness of what this tap just played (0..1), for the pumping cone. */
        public volatile float level;
        /** Visualizer bands (TV): low .. high, 0..1. */
        public final float[] bands = new float[8];
        private short[] l = new short[0], r = new short[0];
        // filter state
        private double x1, x2, y1, y2, x1b, x2b, y1b, y2b, shelf;
        private final double[] lp = new double[8], lpK = new double[8];
        private final double b0, b1, b2, a1, a2;

        Tap(Song song, String kind, float volume, float bass) {
            this.song = song;
            this.kind = kind;
            this.volume = volume;
            this.bass = bass;
            format = new AudioFormat(song.rate, 16, 1, true, false);
            // 2nd-order Butterworth low-pass at 110 Hz for the subwoofer (run twice: 24 dB/oct)
            double w = 2 * Math.PI * 110 / song.rate, cos = Math.cos(w), alpha = Math.sin(w) / (2 * 0.7071);
            double a0 = 1 + alpha;
            b0 = (1 - cos) / 2 / a0;
            b1 = (1 - cos) / a0;
            b2 = b0;
            a1 = -2 * cos / a0;
            a2 = (1 - alpha) / a0;
            for (int b = 0; b < lpK.length; b++) lpK[b] = Math.exp(-2 * Math.PI * 60 * Math.pow(2.2, b) / song.rate);
        }

        @Override
        public AudioFormat getFormat() {
            return format;
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            if (closed) return null;
            int n = Math.max(1, size / 2);
            if (l.length < n) {
                l = new short[n];
                r = new short[n];
            }
            int got = song.copy(pos, l, r, n);
            if (got <= 0) return null;
            pos += got;
            ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(got * 2).order(ByteOrder.LITTLE_ENDIAN);
            double sum = 0, shelfK = Math.exp(-2 * Math.PI * 160 / song.rate);
            float vol = volume, bs = bass;
            boolean tv = kind.equals("tv");
            double[] bandSum = tv ? new double[bands.length] : null;
            for (int i = 0; i < got; i++) {
                double x = switch (kind) {
                    case "left" -> l[i];
                    case "right" -> r[i];
                    default -> (l[i] + r[i]) * 0.5;
                } / 32768.0;
                double y;
                if (kind.equals("sub")) {
                    double s1 = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
                    x2 = x1;
                    x1 = x;
                    y2 = y1;
                    y1 = s1;
                    double s2 = b0 * s1 + b1 * x1b + b2 * x2b - a1 * y1b - a2 * y2b;
                    x2b = x1b;
                    x1b = s1;
                    y2b = y1b;
                    y1b = s2;
                    y = s2 * (1.4 + bs * 2.6);
                } else {
                    // a bass shelf: the "bass" knob also warms up the speakers a little
                    shelf = shelf * shelfK + x * (1 - shelfK);
                    y = x + shelf * bs * 0.8;
                }
                y *= vol;
                y = Math.tanh(y * 1.1) / 1.1; // soft clip instead of crackling
                sum += y * y;
                if (tv) {
                    // crude bands: a ladder of one-pole low-passes; each band is what one lets through that the one below doesn't
                    double prev = 0;
                    for (int b = 0; b < lp.length; b++) {
                        double k = lpK[b];
                        lp[b] = lp[b] * k + x * (1 - k);
                        bandSum[b] += Math.abs(lp[b] - prev);
                        prev = lp[b];
                    }
                }
                out.putShort((short) Math.round(Math.clamp(y, -1, 1) * 32767));
            }
            level = (float) Math.min(1, Math.sqrt(sum / got) * (kind.equals("sub") ? 2.2 : 3.0));
            if (tv) for (int b = 0; b < bands.length; b++) bands[b] = (float) Math.min(1, bands[b] * 0.4 + 0.6 * (bandSum[b] / got) * (6 + b * 2.5));
            out.flip();
            return out;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
