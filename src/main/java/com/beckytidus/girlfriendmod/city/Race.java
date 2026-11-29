package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Street races: /girlfriend race in a car in the city lays out eight checkpoints through the junctions (glowing columns,
 * and the next one is pinned on your minimap). 3, 2, 1, go: hit them in order against the clock. Your best time is
 * remembered, and she has opinions about your driving.
 */
public final class Race {
    record Run(List<Vec3> cps, long start, int index) {
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final Map<UUID, Long> BEST = new HashMap<>();
    public static final int CHECKPOINTS = 8;
    /** For tests. */
    public static int finished, checkpointsHit;
    public static long lastTime;

    private Race() {
    }

    public static void forgetAll() {
        RUNS.clear();
        BEST.clear();
    }

    /** For tests: the checkpoints of your race (empty if you're not racing). */
    public static List<Vec3> checkpoints(ServerPlayer p) {
        Run r = RUNS.get(p.getUUID());
        return r == null ? List.of() : r.cps();
    }

    /** For tests: which checkpoint you're heading for. */
    public static int index(ServerPlayer p) {
        Run r = RUNS.get(p.getUUID());
        return r == null ? -1 : r.index();
    }

    public static boolean racing(ServerPlayer p) {
        return RUNS.containsKey(p.getUUID());
    }

    /** Returns what to tell you. */
    public static String start(ServerPlayer p) {
        if (RUNS.remove(p.getUUID()) != null) {
            send(p, null, 0, 0);
            return "Race cancelled.";
        }
        if (!(p.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != p) return "Get in a car (in the driver's seat) first.";
        if (!(p.level() instanceof ServerLevel level)) return "";
        Traffic.Grid gr = Traffic.grid(level.getServer());
        if (gr == null) return "Races run through the city: build one first.";
        // the nearest junction, then a wander through the streets without doubling back
        int k = -1, m = -1;
        double bd = Double.MAX_VALUE;
        for (int a = 0; a <= gr.size(); a++) for (int c = 0; c <= gr.size(); c++) {
            double d = Math.hypot(gr.jx(a) + 5.5 - p.getX(), gr.jz(c) + 5.5 - p.getZ());
            if (d < bd) {
                bd = d;
                k = a;
                m = c;
            }
        }
        if (bd > 60) return "Drive into the city first.";
        var r = level.getRandom();
        List<Vec3> cps = new ArrayList<>();
        int lastDir = -1;
        double y = gr.g() + 1;
        for (int i = 0; i < 40 && cps.size() < CHECKPOINTS; i++) {
            List<Integer> ways = new ArrayList<>();
            for (int dir = 0; dir < 4; dir++) if (dir != (lastDir + 2) % 4 || lastDir < 0) if (Traffic.street(level, gr, k, m, dir)) ways.add(dir);
            if (ways.isEmpty()) break;
            int dir = ways.get(r.nextInt(ways.size()));
            // go 1-2 blocks that way
            int hops = 1 + r.nextInt(2);
            for (int h = 0; h < hops && Traffic.street(level, gr, k, m, dir); h++) {
                k += Traffic.DX[dir];
                m += Traffic.DZ[dir];
            }
            lastDir = dir;
            Vec3 cp = new Vec3(gr.jx(k) + 5.5, y, gr.jz(m) + 5.5);
            if (cps.isEmpty() || cps.get(cps.size() - 1).distanceTo(cp) > 5) cps.add(cp);
        }
        if (cps.size() < 3) return "Couldn't find a route from here.";
        long go = level.getGameTime() + 60;
        RUNS.put(p.getUUID(), new Run(cps, go, 0));
        send(p, cps.get(0), 0, cps.size());
        // the countdown
        for (int i = 0; i < 3; i++) {
            int n = 3 - i;
            com.beckytidus.girlfriendmod.util.Later.run(i * 20 + 1, () -> {
                p.sendSystemMessage(Component.literal("   " + n + "   ").withColor(0xFFE08A), true);
                level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1f, 0.8f);
            });
        }
        com.beckytidus.girlfriendmod.util.Later.run(60, () -> {
            p.sendSystemMessage(Component.literal("   GO!   ").withColor(0x8CF5A0), true);
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1f, 1.6f);
        });
        her(p, "Race! Okay, okay, go go go!", "Win this for me~", "I'll count the checkpoints. Floor it!");
        Long best = BEST.get(p.getUUID());
        return "Street race: " + cps.size() + " checkpoints, follow the pin on your map." + (best != null ? " Your best: " + fmt(best) + "." : "");
    }

    private static void her(ServerPlayer p, String... lines) {
        if (p.getVehicle() == null) return;
        for (Entity e : p.getVehicle().getPassengers())
            if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) g.say(lines[g.getRandom().nextInt(lines.length)]);
    }

    static String fmt(long ticks) {
        long ms = ticks * 50;
        return String.format(java.util.Locale.ROOT, "%d:%02d.%d", ms / 60000, ms / 1000 % 60, ms / 100 % 10);
    }

    /** The next checkpoint goes to the client as a GPS pin ("Checkpoint 2/8"). */
    private static void send(ServerPlayer p, Vec3 cp, int index, int count) {
        String data = cp == null ? "" : cp.x + "|" + cp.z + "|Checkpoint " + (index + 1) + "/" + count + "|race";
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__gps__", "", "", data));
    }

    public static void tick(MinecraftServer server) {
        if (RUNS.isEmpty() || server.getTickCount() % 2 != 0) return;
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) step(server, p);
    }

    /** One look at how your race is going (public for tests: right after moving the car). */
    public static void step(MinecraftServer server, ServerPlayer p) {
        {
            Run run = RUNS.get(p.getUUID());
            if (run == null) return;
            ServerLevel level = (ServerLevel) p.level();
            if (!(p.getVehicle() instanceof CarEntity)) {
                RUNS.remove(p.getUUID());
                send(p, null, 0, 0);
                p.sendSystemMessage(Component.literal("Race over: you got out.").withColor(0xFF7EB6), true);
                return;
            }
            Vec3 cp = run.cps().get(run.index());
            // the glowing column at the next checkpoint (and a faint one at the one after)
            if (server.getTickCount() % 6 == 0) {
                for (int h = 0; h < 8; h++) level.sendParticles(ParticleTypes.END_ROD, cp.x, cp.y + h * 0.8, cp.z, 2, 0.4, 0.2, 0.4, 0.01);
                if (run.index() + 1 < run.cps().size()) {
                    Vec3 nx = run.cps().get(run.index() + 1);
                    level.sendParticles(ParticleTypes.GLOW, nx.x, nx.y + 2, nx.z, 2, 0.4, 1, 0.4, 0.01);
                }
            }
            long now = level.getGameTime();
            if (now < run.start()) return;
            if (p.getVehicle().position().distanceTo(cp) < 7) {
                checkpointsHit++;
                int next = run.index() + 1;
                level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 1.2f + next * 0.05f);
                if (next >= run.cps().size()) {
                    long t = now - run.start();
                    RUNS.remove(p.getUUID());
                    send(p, null, 0, 0);
                    finished++;
                    lastTime = t;
                    Long best = BEST.get(p.getUUID());
                    boolean record = best == null || t < best;
                    if (record) BEST.put(p.getUUID(), t);
                    p.sendSystemMessage(Component.literal("🏁 Finished in " + fmt(t) + (record ? "  (new best!)" : "  (best " + fmt(best) + ")")).withColor(0xFFE08A));
                    level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.2f);
                    if (record) her(p, "NEW RECORD! You're amazing!", "That's the fastest ever! I'm keeping you.", "Record time~ Kiss for the champion?");
                    else her(p, "Not bad! Again?", "So close to your best!", "I had fun. Let's go again~");
                } else {
                    RUNS.put(p.getUUID(), new Run(run.cps(), run.start(), next));
                    send(p, run.cps().get(next), next, run.cps().size());
                    p.sendSystemMessage(Component.literal("Checkpoint " + next + "/" + run.cps().size() + "   " + fmt(now - run.start())).withColor(0xFFE08A), true);
                }
            }
        }
    }
}
