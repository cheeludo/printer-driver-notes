package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gym day: once there's a fitness club in the world, on some mornings (about every other day, between 6 and 10am) she
 * asks if you want to go to the gym together. Yes: a fade, you're both in the yoga studio, and she starts the workout
 * date (changing into her gym set). No: she shrugs it off. At most once a day.
 */
public final class GymDay {
    /** The morning: day ticks 0 (6am) to 4000 (10am). */
    public static final int FROM = 0, TO = 4000;
    /** For tests: asked, said yes and started. Set force to ask whatever the day. */
    public static volatile int asked, accepted;
    public static volatile boolean force;
    private static final Map<UUID, Long> ASKED_ON = new HashMap<>();

    private GymDay() {
    }

    /** Is today a gym day (about every other day; the same for the whole day)? */
    public static boolean gymDay(long day) {
        return Math.floorMod(day * 0x9E3779B97F4A7C15L >>> 33, 2) == 0;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 0) return;
        if (com.beckytidus.girlfriendmod.city.Districts.origin(server, "gym") == null) return;
        ServerLevel level = server.overworld();
        long time = level.getOverworldClockTime(), day = time / 24000;
        int t = (int) (time % 24000);
        if (!force && (t < FROM || t > TO || !gymDay(day))) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!force && ASKED_ON.getOrDefault(p.getUUID(), -1L) == day) continue;
            GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (g == null || g.level() != p.level() || g.distanceTo(p) > 24 || g.isInInteraction() || g.asks().busy() || p.isPassenger() || p.isSleeping()) continue;
            if (com.beckytidus.girlfriendmod.util.RelationshipTier.of(g.getRelationshipLevel()).ordinal() < com.beckytidus.girlfriendmod.util.RelationshipTier.DATING.ordinal()) continue;
            ASKED_ON.put(p.getUUID(), day);
            force = false;
            asked++;
            g.asks().ask(p, g.pick("*bounces on her toes* Gym day? Gym day! Come work out with me~ 🏋",
                    "I'm feeling sporty today. Fitness club? Then smoothies? Pleeease~",
                    "Okay hear me out: workout date. You, me, leg day. ...and smoothies after."),
                () -> go(p, g),
                () -> g.say(g.pick("Aww. Fine, rest day it is. *flops onto you*", "Next time I'm dragging you there, mister~", "Okay okay. Tomorrow. Maybe.")));
        }
    }

    /** Off to the gym: a fade, you two in the yoga studio, and the workout starts. */
    public static void go(ServerPlayer p, GirlFriendEntity g) {
        MinecraftServer server = p.level().getServer();
        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "gym");
        if (o == null) return;
        ServerLevel level = server.overworld();
        com.beckytidus.girlfriendmod.network.FadePayload.send(p, 10, 16, 16);
        p.sendSystemMessage(Component.literal("🏋 Off to the fitness club~").withColor(0xFF9FE07A), true);
        com.beckytidus.girlfriendmod.util.Later.run(12, () -> {
            if (p.hasDisconnected() || !g.isAlive()) return;
            p.stopRiding();
            g.stopRiding();
            com.beckytidus.girlfriendmod.util.FarMove.hold(level, o.getX() + 95, o.getZ() + 24, 200);
            p.teleportTo(level, o.getX() + 95.5, o.getY() + 1, o.getZ() + 24.5, java.util.Set.of(), 180, 0, true);
            com.beckytidus.girlfriendmod.util.FarMove.to(g, o.getX() + 96.5, o.getY() + 1, o.getZ() + 24.5);
            com.beckytidus.girlfriendmod.util.Later.run(30, () -> {
                var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("workout_date");
                if (def == null || !g.isAlive() || g.isInInteraction()) return;
                if (g.startInteraction(p, def, true) == null) accepted++;
            });
        });
    }
}
