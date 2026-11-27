package com.beckytidus.girlfriendmod.client.music;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.network.VoicePayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Her voice: when she says something, a clip from config/girlfriend-mod/voice/&lt;kind&gt;/ (mp3, ogg or wav) plays from
 * her, following her around. Nothing in the folder = she stays quiet like before. The clips never leave your computer.
 */
@Environment(EnvType.CLIENT)
public final class VoicePlayer {
    private static final Identifier EVENT = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "music_player");
    private static Clip current;
    private static long lastStart;
    private static final Map<String, Path> LAST = new HashMap<>();
    private static boolean made;

    private VoicePlayer() {
    }

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("voice");
        if (!made) {
            made = true;
            try {
                for (String m : VoicePayload.MOMENTS) Files.createDirectories(dir.resolve(m));
                Path readme = dir.resolve("README.txt");
                if (!Files.exists(readme)) Files.writeString(readme, """
                    Her voice. Put short clips (mp3, ogg or wav) in these folders; when she says that kind of line,
                    a random clip from the folder plays from her. Empty folders = no sound for that kind.
                      goodnight     good night, sweet dreams, bedtime
                      good_morning  good morning, rise and shine
                      love_you      I love you
                      miss_you      I missed you, come back soon
                      kiss          kisses, mwah
                      giggle        giggles, hehe, haha
                      hug           hugs, cuddles
                      greeting      hi, hey, welcome back
                      goodbye       bye, be safe
                      sad           pouts, aww, sorry
                      surprised     gasps, squeals, oh my gosh
                      excited       yay!!, let's go
                      flirty        good boy, handsome, winks, blushes
                      hmm           hmm, hums, thinking
                      yes           okay, sure, of course
                      talk          anything else (keep these soft: a little "mm~", a short word)
                    """);
            } catch (IOException ignored) {
            }
        }
        return dir;
    }

    private static List<Path> clips(String moment) {
        List<Path> out = new ArrayList<>();
        try (var s = Files.list(folder().resolve(moment))) {
            s.filter(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                return n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav");
            }).forEach(out::add);
        } catch (IOException ignored) {
        }
        return out;
    }

    /** She said a line of this kind. */
    public static void play(int entityId, String moment) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entityId) instanceof Entity her)) return;
        if (current != null && mc.getSoundManager().isActive(current)) return; // one at a time: she doesn't talk over herself
        List<Path> list = clips(moment);
        if (list.isEmpty() && !moment.equals("talk") && System.currentTimeMillis() - lastStart > 4000) list = clips("talk");
        if (list.isEmpty()) return;
        Path pick = list.get(RandomSource.create().nextInt(list.size()));
        if (list.size() > 1 && pick.equals(LAST.get(moment))) pick = list.get((list.indexOf(pick) + 1) % list.size());
        LAST.put(moment, pick);
        current = new Clip(pick, her);
        lastStart = System.currentTimeMillis();
        mc.getSoundManager().play(current);
    }

    /** One clip, coming from her and following her. */
    private static final class Clip extends AbstractTickableSoundInstance {
        final Path file;
        final Entity her;

        Clip(Path file, Entity her) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(EVENT), SoundSource.VOICE, RandomSource.create());
            this.file = file;
            this.her = her;
            this.x = her.getX();
            this.y = her.getEyeY();
            this.z = her.getZ();
            this.volume = 1.2f;
            this.pitch = 1f;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public void tick() {
            if (her.isRemoved()) {
                stop();
                return;
            }
            x = her.getX();
            y = her.getEyeY();
            z = her.getZ();
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return MusicPlayer.open(file);
                } catch (IOException e) {
                    GirlfriendMod.LOGGER.warn("[girlfriend voice] could not play {}: {}", file.getFileName(), e.getMessage());
                    throw new java.util.concurrent.CompletionException(e);
                }
            }, net.minecraft.util.Util.nonCriticalIoPool());
        }
    }
}
