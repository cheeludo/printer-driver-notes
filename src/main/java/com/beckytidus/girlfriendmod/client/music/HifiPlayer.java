package com.beckytidus.girlfriendmod.client.music;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.block.HifiBlockEntity;
import com.beckytidus.girlfriendmod.block.HifiBlocks;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Plays your songs through the hi-fi: every speaker, subwoofer and TV wired to the amp sounds from its own spot at
 * the same moment of the song. When a song ends the next one starts; stop it from the amp's screen.
 */
@Environment(EnvType.CLIENT)
public final class HifiPlayer {
    private static final Identifier EVENT = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "music_player");
    private static BlockPos amp;
    private static HifiAudio.Song song;
    private static final List<Out> outs = new ArrayList<>();
    private static int index = -1, quietTicks;
    public static boolean shuffle;
    private static String title = "";
    /** Per output spot: the tap playing there (for the renderers: cone pulse, visualizer). */
    private static final Map<BlockPos, HifiAudio.Tap> TAPS = new HashMap<>();
    private static final Map<BlockPos, Out> OUTS = new HashMap<>();
    private static int syncTimer;
    /** Tests: how many times the speakers were re-wired live. */
    public static int liveRewires;

    private HifiPlayer() {
    }

    public static boolean isPlaying() {
        return song != null;
    }

    public static BlockPos amp() {
        return amp;
    }

    public static String nowPlaying() {
        return title;
    }

    public static float seconds() {
        return song == null ? 0 : song.seconds;
    }

    /** What's playing at a speaker / sub / TV right now (null = nothing). */
    public static HifiAudio.Tap tapAt(BlockPos pos) {
        return song == null ? null : TAPS.get(pos);
    }

    /** Every playing tap with its spot (tests). */
    public static List<HifiSelfTest.BlockPosTap> taps() {
        List<HifiSelfTest.BlockPosTap> out = new ArrayList<>();
        for (Map.Entry<BlockPos, HifiAudio.Tap> e : TAPS.entrySet()) out.add(new HifiSelfTest.BlockPosTap(e.getKey(), e.getValue()));
        return out;
    }

    /** Average loudness across the outputs (for the amp's meter). */
    public static float level() {
        float s = 0;
        int n = 0;
        for (HifiAudio.Tap t : TAPS.values()) {
            s += t.level;
            n++;
        }
        return n == 0 ? 0 : s / n;
    }

    public static void play(BlockPos at, int i) {
        Minecraft mc = Minecraft.getInstance();
        List<Path> list = MusicPlayer.songs();
        if (list.isEmpty() || mc.level == null) return;
        HifiBlockEntity be = HifiBlockEntity.at(mc.level, at);
        if (be == null) return;
        stopSound();
        if (MusicPlayer.isPlaying()) MusicPlayer.stop(); // one stereo at a time
        index = Math.floorMod(i, list.size());
        amp = at.immutable();
        Path file = list.get(index);
        title = MusicPlayer.title(file);
        try {
            song = HifiAudio.Song.open(file);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend hifi] could not play {}: {}", file.getFileName(), e.getMessage());
            song = null;
            return;
        }
        wire(mc, be);
        quietTicks = 0;
        MusicPlayer.tellHer(title, amp);
        GirlfriendMod.LOGGER.info("[girlfriend hifi] playing {} through {} outputs", title, outs.size());
    }

    /**
     * Makes the playing outputs match the amp's wiring: speakers added or unplugged, broken, or switched to another
     * channel join or leave right away, mid-song. With nothing wired the amp plays by itself.
     */
    private static void wire(Minecraft mc, HifiBlockEntity be) {
        if (song == null) return;
        float vol = be.volume / 100f, bass = be.bass / 100f;
        Map<BlockPos, String> want = new java.util.LinkedHashMap<>();
        for (BlockPos p : be.links) {
            BlockState st = mc.level.getBlockState(p);
            if (st.getBlock() instanceof HifiBlocks.Output o) want.put(p, o.kind(st));
        }
        if (want.isEmpty()) want.put(amp, "amp");
        boolean changed = false;
        for (BlockPos p : new ArrayList<>(TAPS.keySet())) {
            HifiAudio.Tap t = TAPS.get(p);
            String k = want.get(p);
            if (k != null && (k.equals("amp") ? t.kind.equals("mix") && p.equals(amp) : k.equals(t.kind))) continue;
            Out o = OUTS.remove(p);
            if (o != null) {
                mc.getSoundManager().stop(o);
                outs.remove(o);
            }
            t.closed = true;
            TAPS.remove(p);
            changed = true;
        }
        for (Map.Entry<BlockPos, String> e : want.entrySet()) {
            if (TAPS.containsKey(e.getKey())) continue;
            boolean alone = e.getValue().equals("amp");
            HifiAudio.Tap tap = song.tap(alone ? "mix" : e.getValue(), vol, bass);
            TAPS.put(e.getKey(), tap);
            Out out = new Out(tap, e.getKey(), alone ? 1.5f : e.getValue().equals("sub") ? 1.6f : 2.0f);
            outs.add(out);
            OUTS.put(e.getKey(), out);
            mc.getSoundManager().play(out);
            changed = true;
        }
        if (changed) liveRewires++;
    }

    public static void next() {
        if (amp == null) return;
        List<Path> list = MusicPlayer.songs();
        if (list.isEmpty()) return;
        play(amp, shuffle && list.size() > 1 ? index + 1 + RandomSource.create().nextInt(list.size() - 1) : index + 1);
    }

    public static void previous() {
        if (amp != null) play(amp, index - 1);
    }

    public static void stop() {
        stopSound();
        BlockPos was = amp;
        amp = null;
        title = "";
        if (was != null) MusicPlayer.tellHer("", null);
    }

    /** Volume / bass changed on the amp: the taps follow right away. */
    public static void retune(float volume, float bass) {
        for (HifiAudio.Tap t : TAPS.values()) {
            t.volume = volume;
            t.bass = bass;
        }
    }

    private static void stopSound() {
        Minecraft mc = Minecraft.getInstance();
        for (Out o : outs) mc.getSoundManager().stop(o);
        outs.clear();
        OUTS.clear();
        TAPS.clear();
        if (song != null) song.close();
        song = null;
    }

    /** Every client tick: next song when this one ends, bass particles, stop if you walk away or the amp is gone. */
    public static void tick(Minecraft mc) {
        if (song == null) return;
        if (mc.level == null || mc.player == null) {
            stopSound();
            amp = null;
            return;
        }
        if (mc.player.distanceToSqr(amp.getX() + 0.5, amp.getY(), amp.getZ() + 0.5) > 96 * 96
            || mc.level.isLoaded(amp) && !(mc.level.getBlockState(amp).getBlock() instanceof HifiBlocks.Amp)) {
            stop();
            return;
        }
        // the game's own background music steps aside while the hi-fi plays
        mc.getMusicManager().stopPlaying();
        // speakers plugged in, unplugged, broken or switched channel: follow it live
        if (++syncTimer >= 5) {
            syncTimer = 0;
            HifiBlockEntity be = HifiBlockEntity.at(mc.level, amp);
            if (be != null) {
                int before = liveRewires;
                wire(mc, be);
                if (liveRewires != before) quietTicks = -20; // new sounds take a moment to start
            }
        }
        boolean any = false;
        for (Out o : outs) any |= mc.getSoundManager().isActive(o);
        if (!any || song.finished()) {
            if (++quietTicks > 10) next();
        } else quietTicks = 0;
        // the bass you can see: subwoofers puff on the beat, notes float off the speakers
        for (Map.Entry<BlockPos, HifiAudio.Tap> e : TAPS.entrySet()) {
            HifiAudio.Tap t = e.getValue();
            BlockPos p = e.getKey();
            if (t.kind.equals("sub") && t.level > 0.55f && mc.level.getRandom().nextInt(3) == 0)
                mc.level.addParticle(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, 0, 0.02 + t.level * 0.04, 0);
            else if (!t.kind.equals("sub") && !t.kind.equals("tv") && t.level > 0.3f && mc.level.getRandom().nextInt(14) == 0)
                mc.level.addParticle(ParticleTypes.NOTE, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, mc.level.getRandom().nextInt(24) / 24.0, 0, 0);
        }
    }

    /** One speaker's sound, from its spot in the world. */
    private static final class Out extends AbstractSoundInstance {
        private final HifiAudio.Tap tap;

        Out(HifiAudio.Tap tap, BlockPos at, float reach) {
            super(EVENT, SoundSource.RECORDS, RandomSource.create());
            this.tap = tap;
            this.x = at.getX() + 0.5;
            this.y = at.getY() + 0.5;
            this.z = at.getZ() + 0.5;
            this.volume = reach; // 2 = carries about 32 blocks
            this.pitch = 1f;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
            return CompletableFuture.completedFuture(tap);
        }
    }
}
