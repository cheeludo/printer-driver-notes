package com.beckytidus.girlfriendmod.client.music;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * For the scene tests: makes a little stereo test song (a 50 Hz bass note on the left, a 2 kHz tone on the right)
 * and checks the hi-fi's taps really split it: the left speaker gets the bass side, the right the high side, the
 * subwoofer only the bass, the TV's visualizer lights up its low bands for the bass.
 */
@Environment(EnvType.CLIENT)
public final class HifiSelfTest {
    private HifiSelfTest() {
    }

    /** A 16-bit stereo WAV: left = 50 Hz, right = 2000 Hz, {@code seconds} long. */
    public static Path writeTestSong(Path file, float seconds) throws IOException {
        return writeTestSong(file, seconds, 50, 2000);
    }

    public static Path writeTestSong(Path file, float seconds, double leftHz, double rightHz) throws IOException {
        int rate = 44100, n = (int) (rate * seconds);
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        for (int i = 0; i < n; i++) {
            short l = (short) (Math.sin(2 * Math.PI * leftHz * i / rate) * 12000);
            short r = (short) (Math.sin(2 * Math.PI * rightHz * i / rate) * 12000);
            pcm.write(l & 0xFF);
            pcm.write((l >> 8) & 0xFF);
            pcm.write(r & 0xFF);
            pcm.write((r >> 8) & 0xFF);
        }
        byte[] data = pcm.toByteArray();
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + data.length).put("WAVE".getBytes()).put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2)
            .putInt(rate).putInt(rate * 4).putShort((short) 4).putShort((short) 16).put("data".getBytes()).putInt(data.length);
        Files.createDirectories(file.getParent());
        try (var out = Files.newOutputStream(file)) {
            out.write(h.array());
            out.write(data);
        }
        return file;
    }

    private static double rms(HifiAudio.Tap t, int reads) throws IOException {
        double sum = 0;
        long count = 0;
        for (int k = 0; k < reads; k++) {
            ByteBuffer b = t.read(8192);
            if (b == null) break;
            b.order(ByteOrder.LITTLE_ENDIAN);
            while (b.remaining() >= 2) {
                double s = b.getShort() / 32768.0;
                sum += s * s;
                count++;
            }
        }
        return count == 0 ? 0 : Math.sqrt(sum / count);
    }

    /** Returns "report|PASS" or "report|FAIL". */
    public static String run(Path dir) {
        try {
            Path wav = writeTestSong(dir.resolve("hifi-test.wav"), 2f);
            StringBuilder r = new StringBuilder();
            // the left speaker hears the bass side, the right the high side
            HifiAudio.Song song = HifiAudio.Song.open(wav);
            HifiAudio.Tap left = song.tap("left", 1f, 0f), right = song.tap("right", 1f, 0f), sub = song.tap("sub", 1f, 0.5f), tv = song.tap("tv", 1f, 0f);
            double l = rms(left, 6), rr = rms(right, 6), s = rms(sub, 6);
            rms(tv, 6);
            float low = tv.bands[0] + tv.bands[1], high = tv.bands[5] + tv.bands[6] + tv.bands[7];
            song.close();
            // a song with only high notes: the subwoofer stays nearly silent
            HifiAudio.Song song2 = HifiAudio.Song.open(writeTestSong(dir.resolve("hifi-test-high.wav"), 1f, 2000, 2000));
            HifiAudio.Tap subR = song2.tap("sub", 1f, 0.5f);
            double subMix = rms(subR, 6);
            song2.close();
            // a song with no wired speakers ends cleanly
            HifiAudio.Song song3 = HifiAudio.Song.open(wav);
            HifiAudio.Tap all = song3.tap("mix", 1f, 0f);
            int reads = 0;
            while (all.read(16384) != null && reads < 1000) reads++;
            boolean ends = song3.finished();
            song3.close();
            r.append("left=").append(fmt(l)).append(" right=").append(fmt(rr)).append(" sub=").append(fmt(s)).append(" subOnHighs=").append(fmt(subMix))
                .append(" tvLow=").append(fmt(low)).append(" tvHigh=").append(fmt(high)).append(" ends=").append(ends).append(" reads=").append(reads);
            boolean ok = l > 0.15 && rr > 0.15 && s > 0.1 && subMix < 0.05 && ends && reads > 5 && low > 0.01;
            return r + "|" + (ok ? "PASS" : "FAIL");
        } catch (Exception e) {
            return "error " + e + "|FAIL";
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }

    /** Reads a little from every tap that's playing, so the visualizer and cones move even with no sound card (tests). */
    public static void pump() {
        for (BlockPosTap t : HifiPlayer.taps()) {
            try {
                t.tap().read(4096);
            } catch (IOException ignored) {
            }
        }
    }

    public record BlockPosTap(net.minecraft.core.BlockPos pos, HifiAudio.Tap tap) {
    }
}
