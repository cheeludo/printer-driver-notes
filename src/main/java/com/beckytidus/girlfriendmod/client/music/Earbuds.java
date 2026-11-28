package com.beckytidus.girlfriendmod.client.music;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.interaction.InteractionClient;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Sharing earbuds: while you two sit in the "Share earbuds" scene your songs play softly, right in your ears (no
 * position, like real earbuds). "Next song" picks the next one; it stops when the scene ends.
 */
@Environment(EnvType.CLIENT)
public final class Earbuds {
    private static final Identifier EVENT = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "music_player");
    private static HifiAudio.Song song;
    private static Out out;
    private static int index = -1, seq = Integer.MIN_VALUE;
    public static volatile String playing = "";

    private Earbuds() {
    }

    public static void tick(Minecraft mc) {
        GirlFriendEntity gf = InteractionClient.current(mc);
        boolean on = gf != null && "share_earbuds".equals(gf.getInteractionId());
        if (!on) {
            if (song != null) stop(mc);
            seq = Integer.MIN_VALUE;
            return;
        }
        if (gf.getInteractionSeq() != seq) {
            seq = gf.getInteractionSeq();
            play(mc, index + 1); // the scene started, or "Next song"
        } else if (song != null && out != null && !mc.getSoundManager().isActive(out) && song.finished()) play(mc, index + 1);
    }

    private static void play(Minecraft mc, int i) {
        List<Path> list = MusicPlayer.songs();
        stop(mc);
        if (list.isEmpty()) {
            if (mc.player != null) mc.player.sendSystemMessage(Component.literal("🎧 No songs yet: put MP3 / OGG / WAV files in config/girlfriend-mod/music").withColor(0xB9A9C0));
            return;
        }
        if (HifiPlayer.isPlaying()) HifiPlayer.stop();
        if (MusicPlayer.isPlaying()) MusicPlayer.stop();
        index = Math.floorMod(i, list.size());
        try {
            song = HifiAudio.Song.open(list.get(index));
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend earbuds] {}", e.getMessage());
            return;
        }
        playing = MusicPlayer.title(list.get(index));
        out = new Out(song.tap("mix", 0.7f, 0.3f));
        mc.getSoundManager().play(out);
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("🎧 " + playing).withColor(0xFF9FD0));
    }

    private static void stop(Minecraft mc) {
        if (out != null) mc.getSoundManager().stop(out);
        out = null;
        if (song != null) song.close();
        song = null;
        playing = "";
    }

    public static boolean isPlaying() {
        return song != null;
    }

    private static final class Out extends AbstractTickableSoundInstance {
        private final HifiAudio.Tap tap;

        Out(HifiAudio.Tap tap) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(EVENT), SoundSource.RECORDS, RandomSource.create());
            this.tap = tap;
            this.volume = 0.8f;
            this.pitch = 1f;
            this.relative = true; // in your ears, not in the world
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.x = this.y = this.z = 0;
        }

        @Override
        public void tick() {
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
            return CompletableFuture.completedFuture(tap);
        }
    }
}
