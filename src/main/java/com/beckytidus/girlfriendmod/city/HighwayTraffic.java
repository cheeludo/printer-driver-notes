package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Cars on the highway interchange: they drive both highways both ways and take the curving ramps between them, up
 * and over each other on the three levels, keeping their distance from the car in front. Spawned while you're near,
 * cleared when you go.
 */
public final class HighwayTraffic {
    static final Random R = new Random();
    public static boolean enabled = true;
    public static int spawned, finished;
    /** The routes in world coordinates (cached per interchange). */
    private static List<List<Vec3>> routes;
    private static BlockPos routesFor;
    static final int MAX = 14;

    private HighwayTraffic() {
    }

    /** The lanes in the world: on each road block (a car stands one above the road surface). */
    public static List<List<Vec3>> routes(MinecraftServer server) {
        BlockPos o = Districts.origin(server, "highway");
        if (o == null) return null;
        if (!o.equals(routesFor)) {
            List<List<Vec3>> out = new ArrayList<>();
            for (List<Vec3> r : Interchange.routes()) {
                List<Vec3> w = new ArrayList<>();
                for (Vec3 v : r) w.add(new Vec3(o.getX() + v.x, o.getY() + Math.floor(v.y + 0.5) + 1, o.getZ() + v.z));
                out.add(w);
            }
            routes = out;
            routesFor = o;
        }
        return routes;
    }

    public static void forgetAll() {
        routes = null;
        routesFor = null;
    }

    public static void tick(MinecraftServer server) {
        if (!enabled || !com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic || server.getTickCount() % 20 != 9) return;
        List<List<Vec3>> rs = routes(server);
        if (rs == null) return;
        BlockPos o = routesFor;
        ServerLevel level = server.overworld();
        double cx = o.getX() + Interchange.C, cz = o.getZ() + Interchange.C;
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (p.level() == level && !p.isSpectator() && Math.abs(p.getX() - cx) < 250 && Math.abs(p.getZ() - cz) < 250) near.add(p);
        AABB area = new AABB(o.getX() - 30, o.getY() - 6, o.getZ() - 30, o.getX() + Interchange.W + 30, o.getY() + 40, o.getZ() + Interchange.D + 30);
        List<CarEntity> cars = new ArrayList<>(level.getEntitiesOfClass(CarEntity.class, area, c -> c.isTraffic() && c.trafficDriver().route != null && c.trafficDriver().stops == null));
        if (near.isEmpty()) {
            for (CarEntity c : cars) c.discard();
            return;
        }
        for (int tries = 0; tries < 4 && cars.size() < MAX; tries++) {
            CarEntity c = spawn(level, rs, near.get(R.nextInt(near.size())), cars);
            if (c != null) cars.add(c);
        }
    }

    /** One car somewhere along a random lane, not too close to you or to another car. */
    public static CarEntity spawn(ServerLevel level, List<List<Vec3>> rs, ServerPlayer p, List<CarEntity> cars) {
        int ri = R.nextInt(rs.size());
        List<Vec3> route = rs.get(ri);
        int at = R.nextInt(Math.max(1, (int) (route.size() * 0.7)));
        return spawnAt(level, route, at, p, cars, 26);
    }

    /** A car at point {@code at} of a lane (tests use this directly). */
    public static CarEntity spawnAt(ServerLevel level, List<Vec3> route, int at, ServerPlayer p, List<CarEntity> cars, double minDist) {
        if (at >= route.size() - 2) return null;
        Vec3 pos = route.get(at), next = route.get(at + 2);
        if (p != null) {
            double d = Math.sqrt(p.distanceToSqr(pos));
            if (d < minDist || d > 160) return null;
        }
        if (!level.hasChunkAt(BlockPos.containing(pos))) return null;
        for (CarEntity o : cars) if (Math.hypot(o.getX() - pos.x, o.getZ() - pos.z) < 12 && Math.abs(o.getY() - pos.y) < 3) return null;
        int roll = R.nextInt(10);
        EntityType<CarEntity> type = roll < 4 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : roll < 6 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR
            : roll < 8 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN;
        CarEntity car = new CarEntity(type, level);
        float yaw = (float) Math.toDegrees(Math.atan2(-(next.x - pos.x), next.z - pos.z));
        car.snapTo(pos.x, pos.y, pos.z, yaw, 0);
        car.setYRot(yaw);
        car.setColor(DyeColor.values()[R.nextInt(DyeColor.values().length)]);
        Traffic.Driver d = new Traffic.Driver(0, 0, 0, 0.5 + R.nextDouble() * 0.22);
        d.route = route;
        d.ri = at + 1;
        d.speed = d.cruise * 0.7;
        car.makeTraffic(d);
        if (!level.addFreshEntity(car)) return null;
        spawned++;
        return car;
    }
}
