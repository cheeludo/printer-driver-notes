package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * City traffic: cars that drive the street grid on their own. They keep to the right-hand lane, stop at red lights
 * (the junction poles show red / yellow / green), slow down behind each other and for anyone standing in the road
 * (and honk if you don't move), and pick a way to go at each junction. Only near you, so it costs nothing elsewhere;
 * they aren't saved. Get into one and it's yours.
 */
public final class Traffic {
    /** Signal cycle at each junction: north-south green, yellow, then east-west green, yellow. */
    static final int CYCLE = 400, GREEN = 170, YELLOW = 30;
    private static final Random R = new Random();
    /** For tests and the minimap. */
    public static int spawned, redStops, honks;
    public static boolean enabled = true;

    private Traffic() {
    }

    /** The grid a car drives on (from the saved city). */
    public record Grid(int x0, int z0, int size, int g) {
        public int jx(int k) {
            return x0 + k * CityBuilder.P;
        }

        public int jz(int m) {
            return z0 + m * CityBuilder.P;
        }
    }

    public static Grid grid(MinecraftServer server) {
        var p = CityLife.place(server);
        if (p == null || p.span() <= 0) return null;
        int size = (p.span() - CityBuilder.ROAD) / CityBuilder.P;
        return size < 1 ? null : new Grid(p.x0(), p.z0(), size, p.ground());
    }

    // directions: 0 north (-z), 1 east (+x), 2 south (+z), 3 west (-x)
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

    static double laneX(int dir, double X) {
        return dir == 2 ? X + 3.5 : X + 7.5;
    }

    static double laneZ(int dir, double Z) {
        return dir == 1 ? Z + 7.5 : Z + 3.5;
    }

    static boolean vertical(int dir) {
        return dir == 0 || dir == 2;
    }

    /** Where a car going {@code dir} enters junction (X, Z). */
    static Vec3 entry(int dir, double X, double Z, double y) {
        return switch (dir) {
            case 2 -> new Vec3(X + 3.5, y, Z);
            case 0 -> new Vec3(X + 7.5, y, Z + 11);
            case 1 -> new Vec3(X, y, Z + 7.5);
            default -> new Vec3(X + 11, y, Z + 3.5);
        };
    }

    /** Where a car going {@code dir} leaves junction (X, Z). */
    static Vec3 exit(int dir, double X, double Z, double y) {
        return switch (dir) {
            case 2 -> new Vec3(X + 3.5, y, Z + 11);
            case 0 -> new Vec3(X + 7.5, y, Z);
            case 1 -> new Vec3(X + 11, y, Z + 7.5);
            default -> new Vec3(X, y, Z + 3.5);
        };
    }

    /** The light for a car going {@code dir} at junction (k, m): 2 green, 1 yellow, 0 red. */
    public static int light(long time, int k, int m, int dir) {
        int t = (int) Math.floorMod(time + k * 97L + m * 61L, CYCLE);
        boolean ns = t < CYCLE / 2;
        int inPhase = ns ? t : t - CYCLE / 2;
        boolean mine = vertical(dir) == ns;
        if (!mine) return 0;
        return inPhase < GREEN ? 2 : 1;
    }

    private static boolean isRoad(BlockState s) {
        String n = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return n.equals("black_concrete") || n.equals("yellow_concrete") || n.equals("white_concrete");
    }

    /** Is there a drivable street from junction (k, m) going {@code dir}? */
    public static boolean street(ServerLevel level, Grid gr, int k, int m, int dir) {
        int nk = k + DX[dir], nm = m + DZ[dir];
        if (nk < 0 || nm < 0 || nk > gr.size() || nm > gr.size()) return false;
        // look at the lane halfway along
        double X = gr.jx(k), Z = gr.jz(m);
        Vec3 a = exit(dir, X, Z, gr.g()), b = entry(dir, gr.jx(nk), gr.jz(nm), gr.g());
        BlockPos mid = BlockPos.containing((a.x + b.x) / 2, gr.g(), (a.z + b.z) / 2);
        long key = mid.asLong();
        // far-off streets aren't loaded: remember what we saw, and assume a street where we haven't looked yet
        // (the grid has one everywhere except inside the park, and it's checked again up close)
        if (!level.hasChunkAt(mid)) return SEEN.getOrDefault(key, true);
        boolean road = isRoad(level.getBlockState(mid));
        SEEN.put(key, road);
        return road;
    }

    private static final java.util.Map<Long, Boolean> SEEN = new java.util.HashMap<>();

    public static void forgetAll() {
        SEEN.clear();
    }

    // ---------------------------------------------------------------- one car's driver

    /** The brain in a traffic car: where it's going and how fast. */
    public static final class Driver {
        int dir, k, m;           // heading, and the junction it's driving towards (or through)
        public boolean inJunction;
        final Deque<Vec3> path = new ArrayDeque<>();
        public double speed, cruise;
        int stopped, honkCooldown;
        /** Stuck behind something that isn't moving (a parked car, someone standing still) for long: edging past it for a while. */
        int edgePast;
        /** For tests: times a driver edged past something stuck in the way. */
        public static int edged;
        public String why = "";
        /** Set when she's driving you somewhere: the junction to head for, the spot itself, and how it's going. */
        public boolean chauffeur, arriving, done;
        /** A hired driver just cruising the streets (no destination): turns where it likes, never "arrives". */
        public boolean wander;
        /** A police car chasing someone (see {@link Wanted}): routes towards them, ignores the lights, sirens on. */
        public boolean police, direct;
        /** A car on a fixed route instead of the street grid (the highway interchange): its points and where it's got to. */
        public java.util.List<Vec3> route;
        public int ri;
        /** District streets: the signals along the route, how long it's waited at a stop sign, the last one passed. */
        public java.util.List<StreetTraffic.Stop> stops;
        public int stopWait, stopCleared = -1;
        int stuck, directCool;
        public java.util.UUID chase;
        int destK = -1, destM = -1;
        double tx, tz;

        /** For tests and logs. */
        public String debug() {
            return "k" + k + " m" + m + " dir" + dir + (inJunction ? " inJ" : "") + (direct ? " direct" : "") + " path" + path.size()
                + String.format(java.util.Locale.ROOT, " v%.2f", speed) + " " + why + " dest" + destK + "," + destM;
        }

        Driver(int dir, int k, int m, double cruise) {
            this.dir = dir;
            this.k = k;
            this.m = m;
            this.cruise = cruise;
        }
    }

    /** Moves a traffic car one tick. Returns false if it should be removed (lost its way). */
    public static boolean drive(CarEntity car, Driver d) {
        if (!(car.level() instanceof ServerLevel level)) return true;
        if (d.route != null) return driveRoute(car, d, level);
        Grid gr = grid(level.getServer());
        if (gr == null) return false;
        double y = gr.g() + 1;
        if (d.path.isEmpty()) {
            if (!d.inJunction) {
                // at the junction's edge: choose where to go and plan the curve through it
                List<Integer> ways = new ArrayList<>();
                List<Integer> weights = new ArrayList<>();
                int right = (d.dir + 1) % 4, left = (d.dir + 3) % 4;
                // right-hand traffic: "right" of north is east
                int routed = (d.chauffeur && !d.wander) || d.police ? route(level, gr, d) : -1;
                if (routed >= 0) {
                    ways.add(routed);
                    weights.add(1);
                } else for (int[] w : new int[][]{{d.dir, 6}, {right, 3}, {left, 2}}) if (street(level, gr, d.k, d.m, w[0])) {
                    ways.add(w[0]);
                    weights.add(w[1]);
                }
                if (ways.isEmpty()) {
                    int back = (d.dir + 2) % 4;
                    if (!street(level, gr, d.k, d.m, back)) return false;
                    ways.add(back);
                    weights.add(1);
                }
                int total = 0;
                for (int w : weights) total += w;
                int roll = R.nextInt(total), out = ways.get(0);
                for (int i = 0; i < ways.size(); i++) {
                    roll -= weights.get(i);
                    if (roll < 0) {
                        out = ways.get(i);
                        break;
                    }
                }
                double X = gr.jx(d.k), Z = gr.jz(d.m);
                Vec3 a = entry(d.dir, X, Z, y), c = exit(out, X, Z, y);
                Vec3 ctrl;
                if (out == d.dir) ctrl = a.add(c).scale(0.5);
                else if (out == (d.dir + 2) % 4) ctrl = new Vec3(X + 5.5, y, Z + 5.5); // a U-turn round the middle
                else if (vertical(d.dir)) ctrl = new Vec3(laneX(d.dir, X), y, laneZ(out, Z));
                else ctrl = new Vec3(laneX(out, X), y, laneZ(d.dir, Z));
                for (int i = 1; i <= 8; i++) {
                    double t = i / 8.0;
                    d.path.add(a.scale((1 - t) * (1 - t)).add(ctrl.scale(2 * t * (1 - t))).add(c.scale(t * t)));
                }
                d.dir = out;
                d.inJunction = true;
            } else if (d.arriving) {
                d.done = true; // pulled up at the spot
                d.speed = 0;
                return true;
            } else if (d.chauffeur && !d.wander && d.k == d.destK && d.m == d.destM) {
                // through the last junction: pull up a little way down the street
                Vec3 out = exit(d.dir, gr.jx(d.k), gr.jz(d.m), y);
                d.path.add(out.add(DX[d.dir] * 9, 0, DZ[d.dir] * 9));
                d.arriving = true;
            } else {
                // out of the junction: straight down the street to the next one
                d.k += DX[d.dir];
                d.m += DZ[d.dir];
                d.inJunction = false;
                d.path.add(entry(d.dir, gr.jx(d.k), gr.jz(d.m), y));
            }
        }
        Vec3 pos = car.position();
        Vec3 target = d.path.peekFirst();
        Vec3 to = new Vec3(target.x - pos.x, 0, target.z - pos.z);
        double dist = to.length();
        // how fast it wants to go
        double want = d.inJunction ? Math.min(d.cruise, d.police ? 0.4 : 0.26) : d.cruise;
        d.why = "";
        if (!d.inJunction && dist < 9 && !d.police) {
            int l = light(level.getGameTime(), d.k, d.m, d.dir);
            if (l == 0 || l == 1 && dist > 3) {
                want = dist < 1.2 ? 0 : Math.min(want, (dist - 1) * 0.08);
                d.why = "light";
            }
        }
        // anything in front of it: another car, a person, her, you
        Vec3 fwd = Vec3.directionFromRotation(0, car.getYRot());
        AABB look = car.getBoundingBox().inflate(7, 1, 7);
        double nearest = 99;
        Entity blocker = null;
        boolean youInTheWay = false; // (honks at you even if she, or someone else, is standing nearer)
        for (Entity e : level.getEntities(car, look, e -> e.isAlive() && !e.isSpectator() && !car.hasPassenger(e)
            && (e instanceof net.minecraft.world.entity.LivingEntity || e instanceof CarEntity))) {
            if (e.getVehicle() != null && e.getVehicle() != car) continue; // count the car, not the people in it
            if (d.edgePast > 0 && !(e instanceof ServerPlayer) && !(e instanceof CarEntity c3 && c3.getControllingPassenger() instanceof ServerPlayer)) continue; // edging past
            if (d.police && !(e instanceof ServerPlayer) && !(e instanceof CarEntity c2 && c2.getControllingPassenger() instanceof ServerPlayer)) continue; // sirens on: traffic makes way
            Vec3 rel = e.position().subtract(pos);
            double ahead = rel.x * fwd.x + rel.z * fwd.z, side = Math.abs(rel.x * fwd.z - rel.z * fwd.x);
            if (ahead > 0.5 && side < 1.8 && ahead < 7 && e instanceof ServerPlayer) youInTheWay = true;
            if (ahead > 0.5 && side < 1.8 && ahead < nearest) {
                nearest = ahead;
                blocker = e;
            }
        }
        if (nearest < 7) {
            want = Math.min(want, nearest < 3.6 ? 0 : (nearest - 3.6) * 0.1);
            d.why = "blocked";
        }
        if (want < 0.02) want = 0; // creeping up a hair at a time looks silly: just wait
        d.speed += Math.clamp(want - d.speed, -0.06, 0.02);
        if (d.speed < 0.003 && want == 0) d.speed = 0;
        if (d.speed == 0) {
            d.stopped++;
            if (d.why.equals("light") && d.stopped == 1) redStops++;
            // someone standing in the road: a polite honk, then a less polite one
            if (youInTheWay && d.why.equals("blocked") && d.stopped > 40 && d.honkCooldown <= 0) {
                level.playSound(null, car.getX(), car.getY(), car.getZ(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1.6f);
                d.honkCooldown = 60;
                honks++;
            }
        } else d.stopped = 0;
        if (d.honkCooldown > 0) d.honkCooldown--;
        // held up for ages by something that never moves (not you): ease past it rather than wait for ever
        if (d.edgePast > 0) d.edgePast--;
        else if (d.speed == 0 && d.why.equals("blocked") && d.stopped > 160 && !(blocker instanceof ServerPlayer)
            && !(blocker instanceof CarEntity c4 && c4.getControllingPassenger() instanceof ServerPlayer)) {
            d.edgePast = 80;
            d.stopped = 0;
            Driver.edged++;
        }
        // move along the path
        double step = d.speed;
        Vec3 p = pos;
        while (step > 0 && !d.path.isEmpty()) {
            Vec3 t = d.path.peekFirst();
            Vec3 v = new Vec3(t.x - p.x, 0, t.z - p.z);
            double len = v.length();
            if (len <= step) {
                p = new Vec3(t.x, y, t.z);
                step -= len;
                d.path.pollFirst();
                if (d.path.isEmpty()) break;
            } else {
                p = p.add(v.scale(step / len));
                step = 0;
            }
        }
        Vec3 moved = new Vec3(p.x - pos.x, 0, p.z - pos.z);
        float yaw = car.getYRot();
        if (moved.lengthSqr() > 1e-6) {
            float face = (float) Math.toDegrees(Math.atan2(-moved.x, moved.z));
            yaw = yaw + net.minecraft.util.Mth.wrapDegrees(face - yaw) * 0.5f;
        }
        car.setPos(p.x, y, p.z);
        car.setYRot(yaw);
        car.setYHeadRot(yaw);
        car.yBodyRot = yaw;
        car.setDeltaMovement(moved);
        return true;
    }

    /** Along a fixed route, keeping its distance from the car in front (up ramps and over bridges too). False at the end. */
    static boolean driveRoute(CarEntity car, Driver d, ServerLevel level) {
        if (d.ri >= d.route.size()) return false;
        Vec3 pos = car.position();
        Vec3 fwd = Vec3.directionFromRotation(0, car.getYRot());
        double nearest = 99;
        for (CarEntity o : level.getEntitiesOfClass(CarEntity.class, car.getBoundingBox().inflate(9, 2, 9), o -> o != car && o.isAlive())) {
            Vec3 rel = o.position().subtract(pos);
            if (Math.abs(rel.y) > 2.5) continue; // (on another level)
            double ahead = rel.x * fwd.x + rel.z * fwd.z, side = Math.abs(rel.x * fwd.z - rel.z * fwd.x);
            if (ahead > 0.5 && side < 1.7 && ahead < nearest) nearest = ahead;
        }
        for (var pl : level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, car.getBoundingBox().inflate(8, 2, 8), pl -> pl.getVehicle() == null && !pl.isSpectator())) {
            Vec3 rel = pl.position().subtract(pos);
            double ahead = rel.x * fwd.x + rel.z * fwd.z, side = Math.abs(rel.x * fwd.z - rel.z * fwd.x);
            if (Math.abs(rel.y) < 2.5 && ahead > 0.5 && side < 1.5 && ahead < nearest) nearest = ahead;
        }
        double want = d.cruise;
        d.why = "";
        double sig = StreetTraffic.limit(car, d, level);
        if (sig >= 0) want = Math.min(want, sig);
        if (nearest < 8) {
            want = Math.min(want, nearest < 3.8 ? 0 : (nearest - 3.8) * 0.12);
            d.why = "blocked";
        }
        if (want < 0.02) want = 0;
        d.speed += Math.clamp(want - d.speed, -0.06, 0.02);
        if (d.speed < 0.003 && want == 0) d.speed = 0;
        double step = d.speed;
        Vec3 p = pos;
        while (step > 0 && d.ri < d.route.size()) {
            Vec3 t = d.route.get(d.ri);
            Vec3 v = t.subtract(p);
            double len = Math.hypot(v.x, v.z);
            if (len <= step) {
                p = t;
                step -= len;
                d.ri++;
            } else {
                p = p.add(new Vec3(v.x, 0, v.z).scale(step / len));
                // (the height follows the road as it goes)
                double done = 1 - (len - step) / Math.max(1e-6, len);
                p = new Vec3(p.x, pos.y + (t.y - pos.y) * done, p.z);
                step = 0;
            }
        }
        if (d.ri >= d.route.size()) {
            if (d.stops == null) HighwayTraffic.finished++;
            return false;
        }
        Vec3 moved = p.subtract(pos);
        float yaw = car.getYRot();
        if (moved.horizontalDistanceSqr() > 1e-6) {
            float face = (float) Math.toDegrees(Math.atan2(-moved.x, moved.z));
            yaw = yaw + net.minecraft.util.Mth.wrapDegrees(face - yaw) * 0.5f;
        }
        car.setPos(p.x, p.y, p.z);
        car.setYRot(yaw);
        car.setYHeadRot(yaw);
        car.yBodyRot = yaw;
        car.setDeltaMovement(moved);
        return true;
    }

    /** Which way to leave junction (k, m) to get closer to her destination (a shortest path over the streets), or -1. */
    static int route(ServerLevel level, Grid gr, Driver d) {
        int n = gr.size() + 1;
        if (d.k == d.destK && d.m == d.destM) {
            // the last junction: leave by the street whose lane passes closest to the spot
            int best = -1;
            double bestD = Double.MAX_VALUE;
            for (int dir = 0; dir < 4; dir++) {
                if (!street(level, gr, d.k, d.m, dir)) continue;
                Vec3 out = exit(dir, gr.jx(d.k), gr.jz(d.m), 0).add(DX[dir] * 9, 0, DZ[dir] * 9);
                double dd = Math.hypot(out.x - d.tx, out.z - d.tz);
                if (dd < bestD) {
                    bestD = dd;
                    best = dir;
                }
            }
            return best;
        }
        // breadth-first from the destination back, then step to the neighbour one closer
        int[] dist = new int[n * n];
        java.util.Arrays.fill(dist, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        dist[d.destK * n + d.destM] = 0;
        q.add(new int[]{d.destK, d.destM});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int dir = 0; dir < 4; dir++) {
                int nk = c[0] + DX[dir], nm = c[1] + DZ[dir];
                if (nk < 0 || nm < 0 || nk >= n || nm >= n || dist[nk * n + nm] >= 0) continue;
                if (!street(level, gr, nk, nm, (dir + 2) % 4)) continue; // a street from there back to here
                dist[nk * n + nm] = dist[c[0] * n + c[1]] + 1;
                q.add(new int[]{nk, nm});
            }
        }
        int best = -1, bestD = Integer.MAX_VALUE;
        for (int dir = 0; dir < 4; dir++) {
            int nk = d.k + DX[dir], nm = d.m + DZ[dir];
            if (nk < 0 || nm < 0 || nk >= n || nm >= n || !street(level, gr, d.k, d.m, dir)) continue;
            int dd = dist[nk * n + nm];
            if (dd >= 0 && dd < bestD) {
                bestD = dd;
                best = dir;
            }
        }
        return best;
    }

    /**
     * She takes the wheel: puts the car on the nearest lane and plans a route to (tx, tz). Returns null if the car isn't
     * on (or right next to) the city's streets.
     */
    public static Driver chauffeur(CarEntity car, double tx, double tz) {
        return chauffeur(car, tx, tz, 30);
    }

    /** As above, but the nearest lane may be up to {@code maxDist} away (the car is put on it). */
    public static Driver chauffeur(CarEntity car, double tx, double tz, double maxDist) {
        if (!(car.level() instanceof ServerLevel level)) return null;
        Grid gr = grid(level.getServer());
        if (gr == null) return null;
        double y = gr.g() + 1;
        // the nearest lane
        double best = Double.MAX_VALUE;
        int bk = -1, bm = -1, bdir = -1;
        Vec3 bp = null;
        for (int k = 0; k <= gr.size(); k++) for (int m = 0; m <= gr.size(); m++) for (int dir = 0; dir < 4; dir++) {
            if (!street(level, gr, k, m, dir)) continue;
            Vec3 a = exit(dir, gr.jx(k), gr.jz(m), y), b = entry(dir, gr.jx(k + DX[dir]), gr.jz(m + DZ[dir]), y);
            Vec3 ab = b.subtract(a);
            double t = Math.clamp(car.position().subtract(a).dot(ab) / ab.lengthSqr(), 0.05, 0.85);
            Vec3 p = a.add(ab.scale(t));
            double dd = p.distanceToSqr(car.getX(), y, car.getZ());
            // prefer the lane going roughly the way the car points
            Vec3 face = Vec3.directionFromRotation(0, car.getYRot());
            if (face.x * DX[dir] + face.z * DZ[dir] < -0.3) dd += 16;
            if (dd < best) {
                best = dd;
                bk = k;
                bm = m;
                bdir = dir;
                bp = p;
            }
        }
        if (bp == null || best > maxDist * maxDist) return null;
        int nk = bk + DX[bdir], nm = bm + DZ[bdir];
        Driver d = new Driver(bdir, nk, nm, 0.42);
        d.chauffeur = true;
        d.tx = tx;
        d.tz = tz;
        // the junction nearest the spot
        double bd = Double.MAX_VALUE;
        for (int k = 0; k <= gr.size(); k++) for (int m = 0; m <= gr.size(); m++) {
            double dd = Math.hypot(gr.jx(k) + 5.5 - tx, gr.jz(m) + 5.5 - tz);
            if (dd < bd) {
                bd = dd;
                d.destK = k;
                d.destM = m;
            }
        }
        d.path.add(entry(bdir, gr.jx(nk), gr.jz(nm), y));
        float yaw = (float) Math.toDegrees(Math.atan2(-DX[bdir], DZ[bdir]));
        car.snapTo(bp.x, y, bp.z, yaw, 0);
        car.setYRot(yaw);
        return d;
    }

    // ---------------------------------------------------------------- keeping the streets busy near you

    /** Every second: spawn cars near players in the city, clear far ones, and switch the lights. */
    public static void tick(MinecraftServer server) {
        if (!enabled || !com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic || server.getTickCount() % 20 != 3) return;
        Grid gr = grid(server);
        if (gr == null) return;
        ServerLevel level = server.overworld();
        int span = gr.size() * CityBuilder.P + CityBuilder.ROAD;
        int target = Math.min(40, 8 + gr.size() * 3);
        List<ServerPlayer> inCity = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (p.level() == level && !p.isSpectator() && p.getX() > gr.x0() - 80 && p.getX() < gr.x0() + span + 80 && p.getZ() > gr.z0() - 80 && p.getZ() < gr.z0() + span + 80)
                inCity.add(p);
        List<CarEntity> cars = new ArrayList<>();
        for (CarEntity c : level.getEntitiesOfClass(CarEntity.class, new AABB(gr.x0() - 140, gr.g() - 8, gr.z0() - 140, gr.x0() + span + 140, gr.g() + 12, gr.z0() + span + 140),
            c -> c.isTraffic() && c.trafficDriver().route == null)) {
            boolean near = false;
            for (ServerPlayer p : inCity) if (p.distanceToSqr(c) < 130 * 130) near = true;
            if (!near) c.discard();
            else cars.add(c);
        }
        for (ServerPlayer p : inCity) lights(level, gr, p);
        if (inCity.isEmpty()) return;
        for (int tries = 0; tries < 6 && cars.size() < target; tries++) {
            ServerPlayer p = inCity.get(R.nextInt(inCity.size()));
            CarEntity c = spawnNear(level, gr, p, cars);
            if (c != null) cars.add(c);
        }
    }

    private static CarEntity spawnNear(ServerLevel level, Grid gr, ServerPlayer p, List<CarEntity> cars) {
        int k = R.nextInt(gr.size() + 1), m = R.nextInt(gr.size() + 1), dir = R.nextInt(4);
        if (!street(level, gr, k, m, dir)) return null;
        double y = gr.g() + 1;
        Vec3 a = exit(dir, gr.jx(k), gr.jz(m), y), b = entry(dir, gr.jx(k + DX[dir]), gr.jz(m + DZ[dir]), y);
        Vec3 at = a.add(b.subtract(a).scale(0.15 + R.nextDouble() * 0.6));
        double dist = Math.sqrt(p.distanceToSqr(at));
        if (dist < 28 || dist > 100) return null;
        if (!level.hasChunkAt(BlockPos.containing(at))) return null;
        for (CarEntity o : cars) if (o.distanceToSqr(at) < 14 * 14) return null;
        int roll = R.nextInt(10);
        EntityType<CarEntity> type = roll < 5 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : roll < 7 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR
            : roll < 9 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN;
        CarEntity car = new CarEntity(type, level);
        float yaw = (float) Math.toDegrees(Math.atan2(-DX[dir], DZ[dir]));
        car.snapTo(at.x, y, at.z, yaw, 0);
        car.setColor(DyeColor.values()[R.nextInt(DyeColor.values().length)]);
        Driver d = new Driver(dir, k + DX[dir], m + DZ[dir], 0.32 + R.nextDouble() * 0.14);
        d.path.add(b);
        car.makeTraffic(d);
        if (!level.addFreshEntity(car)) return null;
        spawned++;
        return car;
    }

    /** The signals at the junctions around you: the post just under each corner lamp turns red, yellow or green. */
    private static void lights(ServerLevel level, Grid gr, ServerPlayer p) {
        long time = level.getGameTime();
        BlockState red = Blocks.REDSTONE_BLOCK.defaultBlockState(), yellow = Blocks.OCHRE_FROGLIGHT.defaultBlockState(), green = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
        for (int k = 0; k <= gr.size(); k++) {
            for (int m = 0; m <= gr.size(); m++) {
                int X = gr.jx(k), Z = gr.jz(m);
                if (Math.abs(X + 5 - p.getX()) > 96 || Math.abs(Z + 5 - p.getZ()) > 96) continue;
                // north-west and south-east corners show north-south traffic; the other two, east-west
                int[][] corners = {{0, 0, 2}, {10, 10, 0}, {10, 0, 3}, {0, 10, 1}};
                for (int[] c : corners) {
                    BlockPos at = new BlockPos(X + c[0], gr.g() + 3, Z + c[1]);
                    if (!level.hasChunkAt(at)) continue;
                    BlockState now = level.getBlockState(at);
                    if (!(now.is(Blocks.ANDESITE_WALL) || now.is(Blocks.REDSTONE_BLOCK) || now.is(Blocks.OCHRE_FROGLIGHT) || now.is(Blocks.VERDANT_FROGLIGHT))) continue;
                    // only where there's a real lamp post (not a tree or the park)
                    if (!level.getBlockState(at.above()).is(Blocks.LANTERN)) continue;
                    int l = light(time, k, m, c[2]);
                    BlockState want = l == 2 ? green : l == 1 ? yellow : red;
                    if (now != want) level.setBlock(at, want, 2);
                }
            }
        }
    }
}
