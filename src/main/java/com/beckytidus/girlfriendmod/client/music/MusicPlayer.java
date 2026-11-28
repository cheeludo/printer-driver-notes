package com.beckytidus.girlfriendmod.client.music;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Your own music, played from her jukebox: MP3, OGG or WAV files in config/girlfriend-mod/music. The sound comes from
 * the jukebox itself and fades with distance. Plays through the songs in order (or shuffled), and she dances.
 */
@Environment(EnvType.CLIENT)
public final class MusicPlayer {
    private static final Identifier EVENT = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "music_player");
    private static Track current;
    private static BlockPos playingAt;
    private static int index = -1;
    public static boolean shuffle;
    private static int quietTicks;

    private MusicPlayer() {
    }

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("music");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
        return dir;
    }

    public static List<Path> songs() {
        List<Path> out = new ArrayList<>();
        try (var s = Files.list(folder())) {
            s.filter(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                return n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav");
            }).sorted().forEach(out::add);
        } catch (IOException ignored) {
        }
        return out;
    }

    public static String title(Path p) {
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    public static boolean isPlaying() {
        return current != null;
    }

    public static String nowPlaying() {
        return current == null ? "" : title(current.file);
    }

    public static BlockPos playingAt() {
        return playingAt;
    }

    public static void play(BlockPos at, int i) {
        List<Path> list = songs();
        if (list.isEmpty()) return;
        stopSound();
        if (HifiPlayer.isPlaying()) HifiPlayer.stop(); // one stereo at a time
        index = Math.floorMod(i, list.size());
        playingAt = at;
        current = new Track(list.get(index), at);
        Minecraft.getInstance().getSoundManager().play(current);
        quietTicks = 0;
        tellHer(title(list.get(index)));
    }

    public static void next() {
        if (playingAt == null) return;
        List<Path> list = songs();
        if (list.isEmpty()) return;
        play(playingAt, shuffle && list.size() > 1 ? (index + 1 + RandomSource.create().nextInt(list.size() - 1)) : index + 1);
    }

    public static void previous() {
        if (playingAt != null) play(playingAt, index - 1);
    }

    public static void stop() {
        stopSound();
        playingAt = null;
        tellHer("");
    }

    private static void stopSound() {
        if (current != null) Minecraft.getInstance().getSoundManager().stop(current);
        current = null;
    }

    /** Every client tick: when a song ends, the next one starts. */
    public static void tick(Minecraft mc) {
        if (current == null) return;
        mc.getMusicManager().stopPlaying(); // no game music over your songs
        if (mc.level == null || mc.player == null) {
            current = null;
            playingAt = null;
            return;
        }
        if (playingAt != null && mc.player.distanceToSqr(playingAt.getX() + 0.5, playingAt.getY(), playingAt.getZ() + 0.5) > 96 * 96) {
            stop();
            return;
        }
        if (playingAt != null && mc.level.isLoaded(playingAt) && !(mc.level.getBlockState(playingAt).getBlock() instanceof com.beckytidus.girlfriendmod.block.MusicBoxBlock)) {
            stop(); // the jukebox is gone
            return;
        }
        if (!mc.getSoundManager().isActive(current)) {
            if (++quietTicks > 10) next();
        } else quietTicks = 0;
    }

    /** She hears it too: dances along (or stops). */
    private static void tellHer(String title) {
        tellHer(title, playingAt);
    }

    static void tellHer(String title, BlockPos playingAt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : mc.level.getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(24))) {
            if (best == null || g.distanceToSqr(mc.player) < best.distanceToSqr(mc.player)) best = g;
        }
        if (best != null) ClientPlayNetworking.send(new GirlfriendActionPayload(best.getId(), "music", title + "|" + (playingAt == null ? "" : playingAt.asLong())));
    }

    static AudioStream open(Path file) throws IOException {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (n.endsWith(".mp3")) return new Mp3AudioStream(file);
        if (n.endsWith(".wav")) return new MonoStream(new WavStream(file));
        Object ogg = new net.minecraft.client.sounds.JOrbisAudioStream(new java.io.BufferedInputStream(Files.newInputStream(file)));
        if (ogg instanceof AudioStream a) return new MonoStream(a);
        throw new IOException("can't play " + file.getFileName());
    }

    /** One song, streamed from its file, sounding from the jukebox. */
    private static final class Track extends AbstractSoundInstance {
        final Path file;

        Track(Path file, BlockPos at) {
            super(EVENT, SoundSource.RECORDS, RandomSource.create());
            this.file = file;
            this.x = at.getX() + 0.5;
            this.y = at.getY() + 0.5;
            this.z = at.getZ() + 0.5;
            this.volume = 2.0f; // carries about 32 blocks
            this.pitch = 1f;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return open(file);
                } catch (IOException e) {
                    GirlfriendMod.LOGGER.warn("[girlfriend music] could not play {}: {}", file.getFileName(), e.getMessage());
                    throw new java.util.concurrent.CompletionException(e);
                }
            }, net.minecraft.util.Util.nonCriticalIoPool());
        }
    }
}
