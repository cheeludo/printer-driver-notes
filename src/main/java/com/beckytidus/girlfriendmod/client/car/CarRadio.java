package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.music.HifiAudio;
import com.beckytidus.girlfriendmod.client.music.HifiPlayer;
import com.beckytidus.girlfriendmod.client.music.MusicPlayer;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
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
 * The car radio: your songs (config/girlfriend-mod/music), played from the car itself as you drive. R turns it on
 * (and skips to the next song); R twice quickly turns it off. It stops when you get out.
 */
@Environment(EnvType.CLIENT)
public final class CarRadio {
    private static final Identifier EVENT = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "music_player");
    public static KeyMapping KEY;
    private static HifiAudio.Song song;
    private static Out out;
    private static int index = -1, quiet;
    private static long lastPress;
    private static String title = "";

    private CarRadio() {
    }

    public static void register() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "car"));
        KEY = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(new KeyMapping("key.girlfriend-mod.car_radio", com.mojang.blaze3d.platform.InputConstants.KEY_R /* R */, cat));
        CustomsClient.register(cat);
    }

    public static boolean isOn() {
        return song != null;
    }

    public static String nowPlaying() {
        return title;
    }

    public static void tick(Minecraft mc) {
        CarEntity car = mc.player != null && mc.player.getVehicle() instanceof CarEntity c ? c : null;
        boolean pressed = false;
        if (KEY != null) while (KEY.consumeClick()) pressed = true;
        if (car == null) {
            if (song != null) stop(mc, false);
            return;
        }
        if (pressed) {
            long now = System.currentTimeMillis();
            if (song != null && now - lastPress < 400) stop(mc, true);
            else play(mc, car, index + 1);
            lastPress = now;
        }
        if (song != null && out != null && (!mc.getSoundManager().isActive(out) || song.finished())) {
            if (++quiet > 10) play(mc, car, index + 1);
        } else quiet = 0;
    }

    /** Starts song {@code i} (wrapping) from the car. Returns false if there are no songs. */
    public static boolean play(Minecraft mc, CarEntity car, int i) {
        List<Path> list = MusicPlayer.songs();
        if (list.isEmpty()) {
            if (mc.player != null) mc.player.sendSystemMessage(Component.literal("📻 No songs yet: put MP3 / OGG / WAV files in config/girlfriend-mod/music").withColor(0xB9A9C0));
            return false;
        }
        stopSound(mc);
        if (HifiPlayer.isPlaying()) HifiPlayer.stop();
        if (MusicPlayer.isPlaying()) MusicPlayer.stop();
        index = Math.floorMod(i, list.size());
        title = MusicPlayer.title(list.get(index));
        try {
            song = HifiAudio.Song.open(list.get(index));
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend radio] {}: {}", title, e.getMessage());
            song = null;
            return false;
        }
        out = new Out(song.tap("mix", 0.85f, 0.55f), car);
        mc.getSoundManager().play(out);
        quiet = 0;
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("📻 " + title).withColor(0xFF9FD0));
        tellHer(mc, title);
        return true;
    }

    private static void stop(Minecraft mc, boolean say) {
        stopSound(mc);
        title = "";
        if (say && mc.player != null) mc.player.sendSystemMessage(Component.literal("📻 Radio off").withColor(0xB9A9C0));
    }

    private static void stopSound(Minecraft mc) {
        if (out != null) mc.getSoundManager().stop(out);
        out = null;
        if (song != null) song.close();
        song = null;
    }

    /** She hears the radio too (and sings along). */
    private static void tellHer(Minecraft mc, String t) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof CarEntity car)) return;
        for (var e : car.getPassengers()) {
            if (e instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity g)
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.beckytidus.girlfriendmod.network.GirlfriendActionPayload(g.getId(), "radio", t));
        }
    }

    /** The radio's sound, riding along with the car. */
    private static final class Out extends AbstractTickableSoundInstance {
        private final HifiAudio.Tap tap;
        private final CarEntity car;

        Out(HifiAudio.Tap tap, CarEntity car) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(EVENT), SoundSource.RECORDS, RandomSource.create());
            this.tap = tap;
            this.car = car;
            this.volume = 1.2f;
            this.pitch = 1f;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            follow();
        }

        private void follow() {
            this.x = car.getX();
            this.y = car.getY() + 0.8;
            this.z = car.getZ();
        }

        @Override
        public void tick() {
            if (car.isRemoved()) stop();
            else follow();
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
            return CompletableFuture.completedFuture(tap);
        }
    }
}
