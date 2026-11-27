package com.beckytidus.girlfriendmod.client.music;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Turns a 16-bit stereo stream (OGG, WAV) into mono, so it plays from a spot in the world. */
@Environment(EnvType.CLIENT)
public class MonoStream implements AudioStream {
    private final AudioStream src;
    private final AudioFormat format;
    private final int channels;

    public MonoStream(AudioStream src) {
        this.src = src;
        AudioFormat f = src.getFormat();
        channels = Math.max(1, f.getChannels());
        format = new AudioFormat(f.getSampleRate(), 16, 1, true, false);
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        ByteBuffer in = src.read(size * channels);
        if (in == null || channels == 1) return in;
        in.order(ByteOrder.LITTLE_ENDIAN);
        int frames = in.remaining() / (2 * channels);
        if (frames == 0) return null;
        ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(frames * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames; i++) {
            int sum = 0;
            for (int c = 0; c < channels; c++) sum += in.getShort();
            out.putShort((short) (sum / channels));
        }
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        src.close();
    }
}
