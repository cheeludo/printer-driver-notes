package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.entity.SkyPlaneEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.util.ModSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Planes in the sky over the overworld: now and then an airliner crosses high overhead, a little prop plane putters
 * over lower down, or one tows a banner full of hearts. With an airport nearby, airliners come in to land on the runway
 * (gear down, a long approach, a roll-out) and others take off. She points them out sometimes.
 */
public final class AirTraffic {
    private static final Random R = new Random();
    private static final Map<UUID, Long> SAID = new HashMap<>();
    private static long nextAirport;
    /** For tests. */
    public static int flyovers, landings, takeoffs;

    private AirTraffic() {
    }

    /** Every plane in the sky (they keep flying over chunks that aren't ticking, and go when nobody's near). */
    static final List<SkyPlaneEntity> LIVE = new java.util.ArrayList<>();

    static SkyPlaneEntity add(ServerLevel level, SkyPlaneEntity plane) {
        if (!level.addFreshEntity(plane)) return null;
        LIVE.add(plane);
        return plane;
    }

    public static int live() {
        return LIVE.size();
    }

    private static void keepFlying(MinecraftServer server) {
        if (LIVE.isEmpty()) return;
        var players = server.getPlayerList().getPlayers();
        for (var it = LIVE.iterator(); it.hasNext(); ) {
            SkyPlaneEntity plane = it.next();
            if (plane.isRemoved()) {
                it.remove();
                continue;
            }
            boolean near = false;
            for (ServerPlayer p : players) if (p.level() == plane.level() && Math.hypot(p.getX() - plane.getX(), p.getZ() - plane.getZ()) < 700) near = true;
            if (!near || !ModSettings.planes) {
                plane.discard();
                it.remove();
                continue;
            }
            plane.fly(); // (does nothing if it already moved this tick)
        }
    }

    public static void tick(MinecraftServer server) {
        keepFlying(server);
        if (!ModSettings.planes || server.getTickCount() % 20 != 11) return;
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() != level || p.isSpectator()) continue;
            List<SkyPlaneEntity> near = level.getEntitiesOfClass(SkyPlaneEntity.class, p.getBoundingBox().inflate(400, 300, 400), SkyPlaneEntity::isAlive);
            if (near.size() < 2 && R.nextInt(40) == 0) {
                int roll = R.nextInt(10);
                flyover(p, roll < 5 ? SkyPlaneEntity.AIRLINER : roll < 8 ? SkyPlaneEntity.PROP : SkyPlaneEntity.BANNER);
            }
            notice(p, near);
        }
        airport(server, level);
    }

    /** How high to fly over a spot: well above the ground (and anything built on it), below the clouds' ceiling. */
    private static double cruise(ServerLevel level, double x, double z, double above) {
        int ground = level.hasChunkAt(BlockPos.containing(x, 0, z)) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z) : 64;
        return Math.min(level.getMaxY() - 20, Math.max(ground + above, level.getMinY() + 60));
    }

    /** A plane crossing the sky near you. Returns it (or null). Public for tests. */
    public static SkyPlaneEntity flyover(ServerPlayer p, int kind) {
        ServerLevel level = (ServerLevel) p.level();
        double a = R.nextDouble() * Math.PI * 2;
        Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        double off = (R.nextDouble() - 0.5) * (kind == SkyPlaneEntity.BANNER ? 60 : 140);
        double alt = cruise(level, p.getX(), p.getZ(), kind == SkyPlaneEntity.AIRLINER ? 95 + R.nextInt(30) : kind == SkyPlaneEntity.PROP ? 50 + R.nextInt(20) : 38 + R.nextInt(10));
        Vec3 mid = new Vec3(p.getX(), alt, p.getZ()).add(side.scale(off));
        double half = kind == SkyPlaneEntity.AIRLINER ? 300 : 220;
        Vec3 from = mid.subtract(dir.scale(half)), to = mid.add(dir.scale(half));
        double v = kind == SkyPlaneEntity.AIRLINER ? 0.95 : kind == SkyPlaneEntity.PROP ? 0.5 : 0.38;
        SkyPlaneEntity plane = new SkyPlaneEntity(EntityRegistry.SKY_PLANE, level);
        plane.setKind(kind, R.nextInt(5));
        plane.route(List.of(from, mid, to), List.of(v, v, v));
        if (add(level, plane) == null) return null;
        flyovers++;
        return plane;
    }

    // ---------------------------------------------------------------- the airport

    /** The runway: its west end (x, ground, centre z), or null with no airport. */
    static Vec3 runway(MinecraftServer server) {
        BlockPos s = AirportBuilder.load(server);
        if (s == null) return null;
        return new Vec3(s.getX() - 252, s.getY() - 1, s.getZ() - 94 + 11.5);
    }

    private static void airport(MinecraftServer server, ServerLevel level) {
        if (server.getTickCount() < nextAirport) return;
        Vec3 rw = runway(server);
        if (rw == null) return;
        boolean someone = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (p.level() == level && Math.hypot(p.getX() - (rw.x + 200), p.getZ() - rw.z) < 450) someone = true;
        if (!someone) return;
        nextAirport = server.getTickCount() + 20L * (40 + R.nextInt(40));
        if (R.nextBoolean()) landing(level, rw);
        else takeoff(level, rw);
    }

    /** An airliner on a long approach from the west, wheels down, touching down and rolling out. Public for tests. */
    public static SkyPlaneEntity landing(ServerLevel level, Vec3 rw) {
        if (rw == null || !level.hasChunkAt(BlockPos.containing(rw.x + 60, rw.y, rw.z))) return null;
        double wheels = rw.y + 1 + 1.55; // (the plane's origin is its belly; the wheels hang 1.55 below)
        SkyPlaneEntity plane = new SkyPlaneEntity(EntityRegistry.SKY_PLANE, level);
        plane.setKind(SkyPlaneEntity.AIRLINER, R.nextInt(5));
        plane.setGear(true);
        plane.route(List.of(new Vec3(rw.x - 560, wheels + 52, rw.z), new Vec3(rw.x - 200, wheels + 18, rw.z), new Vec3(rw.x + 45, wheels, rw.z),
                new Vec3(rw.x + 260, wheels, rw.z), new Vec3(rw.x + 330, wheels, rw.z)),
            List.of(0.85, 0.75, 0.6, 0.2, 0.06));
        if (add(level, plane) == null) return null;
        landings++;
        return plane;
    }

    /** An airliner rolling down the runway, lifting off and climbing away east. Public for tests. */
    public static SkyPlaneEntity takeoff(ServerLevel level, Vec3 rw) {
        if (rw == null || !level.hasChunkAt(BlockPos.containing(rw.x + 60, rw.y, rw.z))) return null;
        double wheels = rw.y + 1 + 1.55;
        SkyPlaneEntity plane = new SkyPlaneEntity(EntityRegistry.SKY_PLANE, level);
        plane.setKind(SkyPlaneEntity.AIRLINER, R.nextInt(5));
        plane.setGear(true);
        plane.retractAbove(wheels + 14);
        plane.route(List.of(new Vec3(rw.x + 30, wheels, rw.z), new Vec3(rw.x + 230, wheels, rw.z), new Vec3(rw.x + 400, wheels + 22, rw.z),
                new Vec3(rw.x + 900, wheels + 130, rw.z)),
            List.of(0.05, 0.8, 0.9, 1.0));
        if (add(level, plane) == null) return null;
        takeoffs++;
        level.playSound(null, rw.x + 30, rw.y + 2, rw.z, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 1.5f, 0.5f);
        return plane;
    }

    // ---------------------------------------------------------------- her

    /** Now and then, when one goes over and she's with you outside, she points it out. */
    private static void notice(ServerPlayer p, List<SkyPlaneEntity> near) {
        long now = p.level().getGameTime();
        if (now - SAID.getOrDefault(p.getUUID(), -100000L) < 20 * 180) return;
        for (SkyPlaneEntity plane : near) {
            if (Math.hypot(plane.getX() - p.getX(), plane.getZ() - p.getZ()) > 90 || plane.tickCount < 40) continue;
            GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (g == null || g instanceof FriendEntity || g.distanceTo(p) > 10 || g.isInInteraction() || !p.level().canSeeSky(p.blockPosition().above())) return;
            SAID.put(p.getUUID(), now);
            g.say(switch (plane.kind()) {
                case SkyPlaneEntity.BANNER -> g.pick("Look up! That plane's pulling a banner full of hearts! ...Did you do that?!", "A heart banner! Somebody's getting proposed to~");
                case SkyPlaneEntity.PROP -> g.pick("A little plane! Can we fly one of those someday?", "Hehe, it sounds like a sewing machine.");
                default -> plane.gearDown() ? g.pick("It's landing! Wave!", "Look how big it is up close!")
                    : g.pick("Look, a plane! Where do you think they're going?", "Let's go somewhere far away together someday. Just us.", "*waves at the plane* Hi!");
            });
            return;
        }
    }

    public static void forgetAll() {
        LIVE.clear();
        SAID.clear();
        nextAirport = 0;
    }
}
