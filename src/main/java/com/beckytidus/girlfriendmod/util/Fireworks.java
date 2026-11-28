package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Random;

/**
 * /girlfriend fireworks: a little fireworks show around you (about 25 seconds), with a big finale. She stops, looks up
 * and says something. Over a city it's lovely from a rooftop.
 */
public final class Fireworks {
    private static final int[] COLORS = {0xFF7EB6, 0xFFB6D9, 0xB58CFF, 0x7EC8F0, 0xFFE070, 0xFFFFFF, 0xFF5A5A, 0x7EF0B0, 0xFFA040};
    private static final String[] SHAPES = {"large_ball", "small_ball", "star", "burst", "large_ball"};
    /** For the tests: rockets launched by the last show. */
    public static int lastLaunched;

    private Fireworks() {
    }

    public static void show(ServerLevel level, ServerPlayer player) {
        Random r = new Random();
        lastLaunched = 0;
        double cx = player.getX(), cz = player.getZ(), base = player.getY();
        int ticks = 0;
        for (int wave = 0; wave < 22; wave++) {
            int count = wave < 18 ? 1 + r.nextInt(2) : 4 + r.nextInt(3); // the finale
            ticks += wave < 18 ? 20 + r.nextInt(15) : 8;
            for (int i = 0; i < count; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = 10 + r.nextDouble() * 18;
                double x = cx + Math.cos(a) * d, z = cz + Math.sin(a) * d;
                int c1 = COLORS[r.nextInt(COLORS.length)], c2 = COLORS[r.nextInt(COLORS.length)];
                String shape = SHAPES[r.nextInt(SHAPES.length)];
                boolean heart = r.nextInt(5) == 0;
                String cmd = String.format(Locale.ROOT, "summon minecraft:firework_rocket %.1f %.1f %.1f {LifeTime:%d,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,"
                        + "components:{\"minecraft:fireworks\":{flight_duration:2,explosions:[{shape:\"%s\",colors:[I;%d,%d],fade_colors:[I;%d],has_twinkle:%s,has_trail:true}]}}}}",
                    x, base, z, 28 + r.nextInt(14), heart ? "large_ball" : shape, c1, c2, 0xFFFFFF, r.nextBoolean());
                Later.run(ticks, () -> {
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level), cmd);
                    lastLaunched++;
                });
            }
        }
        GirlFriendEntity g = null;
        for (GirlFriendEntity e : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(48), e -> player.getUUID().equals(e.getOwnerUUID()))) g = e;
        if (g != null) {
            GirlFriendEntity her = g;
            Later.run(30, () -> {
                her.getLookControl().setLookAt(player);
                her.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.LOOK_UP, 120);
                her.say(her.pick("Fireworks! For me? Look, look!", "Oh, they're so pretty. Hold my hand?", "Pink ones! You remembered my favorite color.",
                    "This is the best night ever. Don't let go."));
            });
            Later.run(ticks + 40, () -> {
                her.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HEART_HANDS, 50);
                her.say(her.pick("That was beautiful. Thank you.", "Again! Okay, maybe tomorrow.", "I'll remember that one forever."));
            });
        }
    }
}
