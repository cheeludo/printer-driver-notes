package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Streets outside the main city (downtown, the suburbs, the industrial park, the farmland): their junctions have
 * working traffic lights (each approach has its own signal on a mast arm: green, yellow, red, in turn with the cross
 * street) or stop signs (everyone stops at the line, then goes when the junction's clear). Cars drive the streets,
 * keep right, turn at junctions, wait at red lights and stop at stop signs. You get a star for running a red or
 * rolling through a stop sign when the police see it.
 */
public final class StreetTraffic {
    static final Random R = new Random();
    public static boolean enabled = true;
    /** Light cycle: a street's green, yellow, then both red for a moment, then the cross street's turn. */
    public static final int GREEN = 170, YELLOW = 40, ALL_RED = 10, CYCLE = 2 * (GREEN + YELLOW + ALL_RED);
    public static int spawned, redStops, signStops, signGoes;

    private StreetTraffic() {
    }

    // ---------------------------------------------------------------- the street network

    /** A straight street along x (horizontal: at z = c, from x a to b) or along z (vertical: at x = c). World coords. */
    public record Line(boolean alongX, int c, int a, int b) {
    }

    /** A district's streets: their lines, lane offset from the middle, the junction half width, the road's top y. */
    public record Net(String district, List<Line> lines, double lane, int half, int y, boolean lights) {
        public List<Junction> junctions() {
            List<Junction> out = new ArrayList<>();
            for (Line h : lines) {
                if (!h.alongX) continue;
                for (Line v : lines) {
                    if (v.alongX) continue;
                    if (v.c >= h.a && v.c <= h.b && h.c >= v.a && h.c <= v.b) out.add(new Junction(this, v.c, h.c));
                }
            }
            return out;
        }
    }

    /** Where a vertical street (x = x) crosses a horizontal one (z = z). */
    public record Junction(Net net, int x, int z) {
        public boolean contains(double px, double pz, double pad) {
            return Math.abs(px - (x + 0.5)) <= net.half + pad && Math.abs(pz - (z + 0.5)) <= net.half + pad;
        }

        long key() {
            return BlockPos.asLong(x, 0, z);
        }

        /** Each junction starts its cycle at a different point, so the lights don't all change together. */
        int offset() {
            return Math.floorMod(x * 31 + z * 17, CYCLE);
        }
    }

    /** The light for traffic moving along x (axis 0) or z (axis 1): 2 green, 1 yellow, 0 red. */
    public static int light(Junction j, long time, int axis) {
        int t = (int) Math.floorMod(time + j.offset(), CYCLE), half = GREEN + YELLOW + ALL_RED;
        int mine = axis == 1 ? t : (t + half) % CYCLE;
        return mine < GREEN ? 2 : mine < GREEN + YELLOW ? 1 : 0;
    }

    /** Every district's network (worked out from where it was built). */
    public static List<Net> nets(MinecraftServer server) {
        List<Net> out = new ArrayList<>();
        for (Districts.Kind k : Districts.everything()) {
            BlockPos o = Districts.origin(server, k.id());
            if (o == null) continue;
            Net n = switch (k.id()) {
                case "downtown" -> Downtown.net(o);
                case "suburbs" -> Suburbs.net(o);
                case "industrial" -> Industrial.net(o);
                case "farmland" -> Farmland.net(o);
                case "brookfield" -> Towns.brookfieldNet(o);
                case "riverton" -> Towns.rivertonNet(o);
                default -> null;
            };
            if (n != null) out.add(n);
        }
        return out;
    }

    // ---------------------------------------------------------------- building the signals

    /** Signal heads hang from mast arms over each approach (lights), or a stop sign and a white line (stop signs). */
    public static void hardware(BuildQueue.Builder b, Net net) {
        for (Junction j : net.junctions()) {
            int h = net.half, y = net.y;
            if (net.lights) {
                for (int[] a : approaches(j)) {
                    int px = a[0], pz = a[1], ax = a[2], az = a[3];
                    for (int yy = y + 1; yy <= y + 7; yy++) b.set(px, yy, pz, Districts.mc("gray_concrete"));
                    for (int k = 1; k <= h; k++) b.set(px + ax * k, y + 7, pz + az * k, Districts.mc("gray_concrete"));
                    int hx = px + ax * a[4], hz = pz + az * a[4];
                    b.set(hx, y + 6, hz, Districts.mc("black_concrete"));
                    b.set(hx, y + 5, hz, Districts.mc("black_concrete"));
                    b.set(hx, y + 4, hz, Districts.mc("black_concrete"));
                    b.set(px, y + 2, pz, Districts.mc("yellow_concrete")); // (a button box on the pole)
                }
            } else {
                for (int[] a : approaches(j)) {
                    int px = a[0], pz = a[1];
                    b.set(px, y + 1, pz, Districts.mc("dark_oak_fence"));
                    b.set(px, y + 2, pz, Districts.mc("dark_oak_fence"));
                    b.set(px, y + 3, pz, Districts.mc("red_concrete"));
                    b.set(px, y + 4, pz, Districts.mc("red_concrete"));
                    // the white line across the lane
                    for (int k = 0; k < h; k++) b.set(a[5] + a[7] * k, y, a[6] + a[8] * k, Districts.mc("white_concrete"));
                }
            }
        }
    }

    /**
     * For each approach: the pole (x, z), the arm's direction over the lane (dx, dz), how far along the arm the head
     * hangs, and the stop line's start (x, z) and direction across the lane (dx, dz); then the axis (0 x, 1 z) and the
     * travel direction's sign.
     */
    static List<int[]> approaches(Junction j) {
        int h = j.net.half, l = (int) Math.round(j.net.lane);
        List<int[]> out = new ArrayList<>();
        // southbound (coming from the north, lane on the west half): pole north-west, arm east
        out.add(new int[]{j.x - h - 1, j.z - h - 1, 1, 0, h - l, j.x - h, j.z - h - 1, 1, 0, 1, 1});
        // northbound (from the south, east half): pole south-east, arm west
        out.add(new int[]{j.x + h + 1, j.z + h + 1, -1, 0, h - l, j.x + h, j.z + h + 1, -1, 0, 1, -1});
        // eastbound (from the west, south half): pole south-west, arm north
        out.add(new int[]{j.x - h - 1, j.z + h + 1, 0, -1, h - l, j.x - h - 1, j.z + h, 0, -1, 0, 1});
        // westbound (from the east, north half): pole north-east, arm south
        out.add(new int[]{j.x + h + 1, j.z - h - 1, 0, 1, h - l, j.x + h + 1, j.z - h, 0, 1, 0, -1});
        return out;
    }

    /** The lamps: lit red, yellow or green on each head, the other two dark. Near players only. */
    static void lamps(ServerLevel level, List<Net> nets, List<ServerPlayer> players) {
        BlockState off = Districts.mc("black_concrete"), red = Districts.mc("redstone_block"), yellow = Districts.mc("ochre_froglight"), green = Districts.mc("verdant_froglight");
        long time = level.getGameTime();
        for (Net n : nets) {
            if (!n.lights) continue;
            for (Junction j : n.junctions()) {
                boolean near = false;
                for (ServerPlayer p : players) if (Math.abs(p.getX() - j.x) < 112 && Math.abs(p.getZ() - j.z) < 112) near = true;
                if (!near) continue;
                for (int[] a : approaches(j)) {
                    int l = light(j, time, a[9]);
                    int hx = a[0] + a[2] * a[4], hz = a[1] + a[3] * a[4];
                    set(level, hx, n.y + 6, hz, l == 0 ? red : off);
                    set(level, hx, n.y + 5, hz, l == 1 ? yellow : off);
                    set(level, hx, n.y + 4, hz, l == 2 ? green : off);
                }
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z);
        if (!level.hasChunkAt(p)) return;
        BlockState was = level.getBlockState(p);
        if (was == s) return;
        // (only our lamps: never paint over something else that's there now)
        var b = was.getBlock();
        if (b != Districts.mc("black_concrete").getBlock() && b != Districts.mc("redstone_block").getBlock() && b != Districts.mc("ochre_froglight").getBlock()
            && b != Districts.mc("verdant_froglight").getBlock()) return;
        level.setBlock(p, s, 2);
    }

    // ---------------------------------------------------------------- cars

    /** A place a car has to check before going on: the stop line at a junction, for traffic along an axis. */
    public record Stop(int index, Junction junction, int axis) {
    }

    /** A route through the streets from a lane spot: straight on or turning at each junction, a few junctions long. */
    static List<Vec3> plan(Net n, Line line, boolean forward, double startAt, List<Stop> stops) {
        List<Vec3> pts = new ArrayList<>();
        Line cur = line;
        boolean fwd = forward;
        double pos = startAt;
        double y = n.y + 1;
        for (int leg = 0; leg < 6; leg++) {
            // the next junction ahead on this street
            Line cross = null;
            double best = 1e9;
            for (Line o : n.lines) {
                if (o.alongX == cur.alongX) continue;
                if (cur.c < o.a || cur.c > o.b || o.c < cur.a || o.c > cur.b) continue;
                double d = (o.c - pos) * (fwd ? 1 : -1);
                if (d > n.half + 1.5 && d < best) {
                    best = d;
                    cross = o;
                }
            }
            double laneSide = (cur.alongX ? (fwd ? 1 : -1) : (fwd ? -1 : 1)) * n.lane; // keep right
            if (cross == null) {
                double end = fwd ? cur.b : cur.a;
                addLine(pts, cur, laneSide, pos, end, y);
                break;
            }
            double stopAt = cross.c + (fwd ? -1 : 1) * (n.half + 1.5);
            addLine(pts, cur, laneSide, pos, stopAt, y);
            Junction j = new Junction(n, cur.alongX ? cross.c : cur.c, cur.alongX ? cur.c : cross.c);
            stops.add(new Stop(pts.size() - 1, j, cur.alongX ? 0 : 1));
            // straight, right or left (no going back the way you came; not off the end of a street)
            int choice = R.nextInt(4); // 0,1 straight, 2 right, 3 left
            boolean canOn = fwd ? cur.b > cross.c + n.half + 2 : cur.a < cross.c - n.half - 2;
            boolean crossFwdOk = cross.b > cur.c + n.half + 2, crossBackOk = cross.a < cur.c - n.half - 2;
            // turning right: along x going +x (east) -> south (+z) ; going -x -> north ; along z going +z -> west (-x) ; -z -> east
            boolean rightFwd = cur.alongX == fwd; // the cross street's direction for a right turn
            if (choice >= 2) {
                boolean newFwd = choice == 2 ? rightFwd : !rightFwd;
                if (newFwd ? crossFwdOk : crossBackOk) {
                    double newSide = (cross.alongX ? (newFwd ? 1 : -1) : (newFwd ? -1 : 1)) * n.lane;
                    Vec3 from = pts.get(pts.size() - 1);
                    double outAt = cur.c + (newFwd ? 1 : -1) * (n.half + 1.5);
                    Vec3 to = cross.alongX ? new Vec3(outAt + 0.5, y, cross.c + 0.5 + newSide) : new Vec3(cross.c + 0.5 + newSide, y, outAt + 0.5);
                    Vec3 corner = cur.alongX ? new Vec3(to.x, y, from.z) : new Vec3(from.x, y, to.z);
                    for (int i = 1; i <= 8; i++) {
                        double t = i / 8.0, u = 1 - t;
                        pts.add(new Vec3(u * u * from.x + 2 * u * t * corner.x + t * t * to.x, y, u * u * from.z + 2 * u * t * corner.z + t * t * to.z));
                    }
                    cur = cross;
                    fwd = newFwd;
                    pos = outAt;
                    continue;
                }
            }
            if (!canOn) break;
            double through = cross.c + (fwd ? 1 : -1) * (n.half + 1.5);
            addLine(pts, cur, laneSide, stopAt, through, y);
            pos = through;
        }
        return pts;
    }

    private static void addLine(List<Vec3> pts, Line l, double side, double from, double to, double y) {
        double step = from <= to ? 0.5 : -0.5;
        for (double p = from; step > 0 ? p <= to : p >= to; p += step)
            pts.add(l.alongX ? new Vec3(p + 0.5, y, l.c + 0.5 + side) : new Vec3(l.c + 0.5 + side, y, p + 0.5));
    }

    /**
     * Before moving on: if there's a signal ahead the car has to obey, how fast it may go (blocks a tick), or -1 for no
     * limit. Called from {@link Traffic#drive} for district cars.
     */
    static double limit(CarEntity car, Traffic.Driver d, ServerLevel level) {
        if (d.stops == null) return -1;
        for (Stop s : d.stops) {
            if (s.index < d.ri - 1 || s.index <= d.stopCleared) continue;
            Vec3 at = d.route.get(Math.min(s.index, d.route.size() - 1));
            double dist = Math.hypot(at.x - car.getX(), at.z - car.getZ());
            if (dist > 14) return -1;
            if (s.junction.net.lights) {
                int l = light(s.junction, level.getGameTime(), s.axis);
                if (l == 2 || (l == 1 && dist < 3.5)) {
                    d.stopCleared = s.index;
                    return -1;
                }
                if (dist < 0.8 && d.speed < 0.02 && d.why.isEmpty()) redStops++;
                d.why = "light";
                return dist < 0.6 ? 0 : Math.min(d.cruise, (dist - 0.5) * 0.11);
            }
            // a stop sign: come to a full stop at the line, wait a moment, go when nobody's in the junction
            if (dist < 1.0) {
                if (d.speed < 0.02) {
                    if (d.stopWait++ == 0) signStops++;
                    if (d.stopWait > 25 && clear(level, s.junction, car)) {
                        d.stopCleared = s.index;
                        d.stopWait = 0;
                        signGoes++;
                        return -1;
                    }
                }
                d.why = "stop sign";
                return 0;
            }
            d.why = "stop sign";
            return Math.min(d.cruise, Math.max(0.03, (dist - 0.6) * 0.1));
        }
        return -1;
    }

    private static boolean clear(ServerLevel level, Junction j, CarEntity me) {
        AABB box = new AABB(j.x - j.net.half, j.net.y, j.z - j.net.half, j.x + j.net.half + 1, j.net.y + 4, j.z + j.net.half + 1);
        return level.getEntitiesOfClass(CarEntity.class, box, c -> c != me).isEmpty();
    }

    /** Every second: cars on the district streets near players; every tick: the lamps (every 10) and red-light runners. */
    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level && !p.isSpectator()) players.add(p);
        if (players.isEmpty()) return;
        List<Net> nets = cached(server);
        if (nets.isEmpty()) return;
        long t = server.getTickCount();
        if (t % 10 == 3) lamps(level, nets, players);
        violations(level, nets, players);
        if (!enabled || t % 20 != 13 || !com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic) return;
        for (Net n : nets) {
            // the players near this network
            List<ServerPlayer> near = new ArrayList<>();
            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
            for (Line l : n.lines) {
                minX = Math.min(minX, l.alongX ? l.a : l.c);
                maxX = Math.max(maxX, l.alongX ? l.b : l.c);
                minZ = Math.min(minZ, l.alongX ? l.c : l.a);
                maxZ = Math.max(maxZ, l.alongX ? l.c : l.b);
            }
            AABB area = new AABB(minX - 40, n.y - 4, minZ - 40, maxX + 40, n.y + 20, maxZ + 40);
            for (ServerPlayer p : players) if (area.contains(p.position())) near.add(p);
            List<CarEntity> cars = new ArrayList<>(level.getEntitiesOfClass(CarEntity.class, area.inflate(10), c -> c.isTraffic() && c.trafficDriver().stops != null));
            if (near.isEmpty()) {
                for (CarEntity c : cars) c.discard();
                continue;
            }
            int max = Math.min(16, 3 + n.lines.size() * 2);
            for (int tries = 0; tries < 3 && cars.size() < max; tries++) {
                CarEntity c = spawn(level, n, near.get(R.nextInt(near.size())), cars);
                if (c != null) cars.add(c);
            }
        }
    }

    private static List<Net> cache = List.of();
    private static long cacheAt = -1000;

    static List<Net> cached(MinecraftServer server) {
        if (server.getTickCount() - cacheAt > 200) {
            cache = nets(server);
            cacheAt = server.getTickCount();
        }
        return cache;
    }

    public static void forgetAll() {
        cache = List.of();
        cacheAt = -1000;
        LAST.clear();
        STOPPED.clear();
        POS.clear();
    }

    /** A car somewhere on a street of this network, 24 to 120 blocks from you, not on top of another. */
    public static CarEntity spawn(ServerLevel level, Net n, ServerPlayer p, List<CarEntity> cars) {
        Line l = n.lines.get(R.nextInt(n.lines.size()));
        boolean fwd = R.nextBoolean();
        double at = l.a + 8 + R.nextDouble() * Math.max(1, l.b - l.a - 16);
        return spawnOn(level, n, l, fwd, at, p, cars, 24);
    }

    public static CarEntity spawnOn(ServerLevel level, Net n, Line l, boolean fwd, double at, ServerPlayer p, List<CarEntity> cars, double minDist) {
        // not inside a junction
        for (Line o : n.lines) if (o.alongX != l.alongX && Math.abs(o.c - at) < n.half + 3 && l.c >= o.a && l.c <= o.b) return null;
        List<Stop> stops = new ArrayList<>();
        List<Vec3> route = plan(n, l, fwd, at, stops);
        if (route.size() < 12) return null;
        Vec3 pos = route.get(0), next = route.get(2);
        if (p != null) {
            double d = Math.sqrt(p.distanceToSqr(pos));
            if (d < minDist || d > 120) return null;
        }
        if (!level.hasChunkAt(BlockPos.containing(pos))) return null;
        for (CarEntity o : cars) if (o.position().distanceToSqr(pos) < 10 * 10) return null;
        int roll = R.nextInt(12);
        boolean heavy = n.district.equals("industrial") || n.district.equals("farmland");
        EntityType<CarEntity> type = heavy && roll < 3 ? (n.district.equals("farmland") ? com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR : com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI)
            : roll < 6 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : roll < 8 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR
            : roll < 10 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN : com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR;
        CarEntity car = new CarEntity(type, level);
        float yaw = (float) Math.toDegrees(Math.atan2(-(next.x - pos.x), next.z - pos.z));
        car.snapTo(pos.x, pos.y, pos.z, yaw, 0);
        car.setYRot(yaw);
        if (car.kind < 4) car.setColor(DyeColor.values()[R.nextInt(DyeColor.values().length)]);
        double cruise = car.kind == 5 ? 0.22 : car.kind == 4 ? 0.36 : 0.36 + R.nextDouble() * 0.12;
        Traffic.Driver d = new Traffic.Driver(0, 0, 0, cruise);
        d.route = route;
        d.stops = stops;
        d.ri = 1;
        d.speed = cruise * 0.6;
        car.makeTraffic(d);
        if (!level.addFreshEntity(car)) return null;
        spawned++;
        return car;
    }

    // ---------------------------------------------------------------- you, driving

    /** The junction each player was last in (to see when they drive into a new one), and when they last stopped. */
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<UUID, Long> STOPPED = new HashMap<>();
    private static final Map<UUID, Vec3> POS = new HashMap<>();
    public static int ranReds, ranStops;
    public static String lastViolation = "";

    static void violations(ServerLevel level, List<Net> nets, List<ServerPlayer> players) {
        long now = level.getGameTime();
        for (ServerPlayer p : players) {
            if (!(p.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != p) {
                LAST.remove(p.getUUID());
                POS.remove(p.getUUID());
                continue;
            }
            // (you steer your car on your side, so the server sees where it is, not how fast: measure it)
            Vec3 at = car.position(), prev = POS.put(p.getUUID(), at);
            Vec3 v = prev == null || prev.distanceToSqr(at) > 16 ? Vec3.ZERO : at.subtract(prev);
            double speed = Math.max(v.horizontalDistance(), car.getDeltaMovement().horizontalDistance());
            Junction in = null;
            boolean near = false;
            for (Net n : nets) {
                if (Math.abs(p.getY() - n.y) > 4) continue;
                for (Junction j : n.junctions()) {
                    if (j.contains(car.getX(), car.getZ(), 0)) in = j;
                    if (j.contains(car.getX(), car.getZ(), 9)) near = true;
                }
            }
            if (speed < 0.03 && near) STOPPED.put(p.getUUID(), now); // stopped at the line (not somewhere down the street)
            Long was = LAST.get(p.getUUID());
            if (in == null) {
                LAST.remove(p.getUUID());
                continue;
            }
            if (was != null && was == in.key()) continue;
            LAST.put(p.getUUID(), in.key());
            if (speed < 0.08) continue; // (crawling in counts as stopping)
            Vec3 dir = v.lengthSqr() > 1.0E-6 ? v : Vec3.directionFromRotation(0, car.getYRot());
            int axis = Math.abs(dir.x) > Math.abs(dir.z) ? 0 : 1;
            if (in.net.lights) {
                if (light(in, now, axis) == 0) {
                    ranReds++;
                    lastViolation = "red";
                    Wanted.sawViolation(level, p, car, "ran a red light");
                }
            } else {
                Long stopped = STOPPED.get(p.getUUID());
                if (stopped != null && now - stopped <= 80 && R.nextInt(4) == 0) {
                    var gf = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
                    if (gf != null && gf.getVehicle() == car) gf.say(gf.pick("Full stop at the sign. Good boy~", "Look at you, stopping properly. Good boy.", "*pats your knee* Safe driver. Good boy~"));
                }
                if (stopped == null || now - stopped > 80) {
                    ranStops++;
                    lastViolation = "stop";
                    Wanted.sawViolation(level, p, car, "rolled through a stop sign");
                }
            }
        }
    }
}
