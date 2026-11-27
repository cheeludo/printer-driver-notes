package com.beckytidus.girlfriendmod.client.music;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;

/** A plain WAV file as 16-bit little-endian PCM. */
@Environment(EnvType.CLIENT)
public class WavStream implements AudioStream {
    private final AudioInputStream in;

    public WavStream(Path file) throws IOException {
        try {
            AudioInputStream raw = AudioSystem.getAudioInputStream(file.toFile());
            AudioFormat f = raw.getFormat();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16, f.getChannels(), f.getChannels() * 2, f.getSampleRate(), false);
            in = AudioSystem.getAudioInputStream(pcm, raw);
        } catch (javax.sound.sampled.UnsupportedAudioFileException e) {
            throw new IOException(e);
        }
    }

    @Override
    public AudioFormat getFormat() {
        return in.getFormat();
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        int frame = Math.max(1, in.getFormat().getFrameSize());
        byte[] buf = new byte[size - size % frame];
        int n = in.readNBytes(buf, 0, buf.length);
        if (n <= 0) return null;
        ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(n);
        out.put(buf, 0, n).flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }
}
