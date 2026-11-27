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

/** Streams an MP3 file as 16-bit mono PCM (mono, so it plays from the jukebox's spot in the world). */
@Environment(EnvType.CLIENT)
public class Mp3AudioStream implements AudioStream {
    private final InputStream in;
    private final Bitstream bits;
    private final Decoder decoder = new Decoder();
    private final AudioFormat format;
    private short[] pending;
    private int pendingLen;
    private boolean done;

    public Mp3AudioStream(Path file) throws IOException {
        in = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
        bits = new Bitstream(in);
        if (!decodeNext()) throw new IOException("not an MP3: " + file.getFileName());
        format = new AudioFormat(sampleRate, 16, 1, true, false);
    }

    private float sampleRate = 44100;

    /** Decodes one frame into {@link #pending} (mono). False at the end. */
    private boolean decodeNext() {
        try {
            Header h = bits.readFrame();
            if (h == null) return false;
            SampleBuffer out = (SampleBuffer) decoder.decodeFrame(h, bits);
            sampleRate = h.frequency();
            short[] buf = out.getBuffer();
            int len = out.getBufferLength(), ch = Math.max(1, decoder.getOutputChannels());
            int n = len / ch;
            if (pending == null || pending.length < n) pending = new short[Math.max(n, 2304)];
            for (int i = 0; i < n; i++) {
                int sum = 0;
                for (int c = 0; c < ch; c++) sum += buf[i * ch + c];
                pending[i] = (short) (sum / ch);
            }
            pendingLen = n;
            bits.closeFrame();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        if (done) return null;
        int want = Math.max(2, size / 2);
        ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(want * 2).order(ByteOrder.LITTLE_ENDIAN);
        int written = 0;
        while (written < want) {
            if (pendingLen == 0 && !decodeNext()) {
                done = true;
                break;
            }
            int take = Math.min(pendingLen, want - written);
            for (int i = 0; i < take; i++) out.putShort(pending[i]);
            System.arraycopy(pending, take, pending, 0, pendingLen - take);
            pendingLen -= take;
            written += take;
        }
        if (written == 0) return null;
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        try {
            bits.close();
        } catch (Exception ignored) {
        }
        in.close();
    }
}
