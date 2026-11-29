package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * The highway interchange: three levels of road. On the ground, a grid of streets with lamps and crossings; above them
 * the east-west highway (four lanes and a median) eleven blocks up; above that the north-south highway, twenty-two up;
 * and four curving ramps between them, one in each corner, so you can turn from one highway onto the other. Both
 * highways come down to the ground at their ends. Cars drive the highways and the ramps (see {@link HighwayTraffic}),
 * and two parking garages stand in the corners.
 *
 * <p>From the corner (x east, z south), the middle is (130, 130): highway A runs along z = 130, highway B along x = 130;
 * ground streets along x and z = 90 and 170.
 */
public final class Interchange {
    public static final int W = 260, D = 260, C = 130, A_UP = 11, B_UP = 22, R = 45;
    public static BlockPos lastOrigin;
    public static int lastGround;

    private Interchange() {
    }

    /** Highway A's road height above the ground at x (it comes down at both ends). */
    static double aY(double lx) {
        return Math.max(0, Math.min(A_UP, Math.min(lx / 4.0, (W - 1 - lx) / 4.0)));
    }

    static double bY(double lz) {
        return Math.max(0, Math.min(B_UP, Math.min(lz * B_UP / 60.0, (D - 1 - lz) * B_UP / 60.0)));
    }

    static boolean groundStreet(int lx, int lz) {
        for (int s : new int[]{C - 40, C + 40}) if (Math.abs(lx - s) <= 6 || Math.abs(lz - s) <= 6) return true;
        return false;
    }

    /** A point in the canonical (south-west) turn, and which road's height it takes: S the source highway, D the destination, R the ramp. */
    private record P(double dx, double dz, char tag) {
    }

    /** Rotates (dx, dz) about the middle q quarter turns (each turns eastbound into southbound). */
    private static double[] rot(double dx, double dz, int q) {
        for (int i = 0; i < q; i++) {
            double t = dx;
            dx = -dz;
            dz = t;
        }
        return new double[]{C + dx, C + dz};
    }

    /** A highway's road height at a local spot: A (east-west) or B (north-south). */
    private static double hwY(boolean isA, double lx, double lz) {
        return isA ? aY(lx) : bY(lz);
    }

    static final int EXIT = 20, SHIFT = 10;
    static final double OUT = 13.5, RR = R - OUT;

    /**
     * Turn q (0 south-west: eastbound onto southbound; 1 north-west: southbound onto westbound; 2 north-east; 3
     * south-east): along the source highway, across into the exit lane beside it, round the ramp, along the entry lane
     * beside the destination highway, and across into its lane. Local (x, road height, z) points.
     */
    static List<Vec3> turn(int q) {
        boolean srcA = q % 2 == 0;
        List<P> canon = new ArrayList<>();
        canon.add(new P(-C, 4.5, 'S'));
        canon.add(new P(-R - EXIT - SHIFT, 4.5, 'S'));
        canon.add(new P(-R - EXIT, OUT, 'S'));
        canon.add(new P(-R, OUT, 'S'));
        // (the ramp itself is filled in below)
        canon.add(new P(-OUT, R, 'D'));
        canon.add(new P(-OUT, R + EXIT, 'D'));
        canon.add(new P(-4.5, R + EXIT + SHIFT, 'D'));
        canon.add(new P(-4.5, C - 1, 'D'));
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < canon.size() - 1; i++) {
            P a = canon.get(i), b2 = canon.get(i + 1);
            if (i == 3) {
                // the ramp: a quarter circle from the exit lane to the entry lane, climbing (or dropping) between the two heights
                double[] st = rot(-R, OUT, q), en = rot(-OUT, R, q), ctr = rot(-R, R, q);
                double y0 = hwY(srcA, st[0], st[1]), y1 = hwY(!srcA, en[0], en[1]);
                out.addAll(Roads.arc(ctr[0], ctr[1], RR, -90 + 90 * q, 90 * q, y0, y1));
                continue;
            }
            double[] pa = rot(a.dx(), a.dz(), q), pb = rot(b2.dx(), b2.dz(), q);
            boolean tagA = a.tag() == 'S' ? srcA : !srcA;
            out.addAll(Roads.line(pa[0], pa[1], pb[0], pb[1], d -> 0));
            // heights from the road it's on
            for (int k = out.size() - 1; k >= 0 && out.get(k).y == 0; k--) {
                Vec3 v = out.get(k);
                out.set(k, new Vec3(v.x, hwY(tagA, v.x, v.z), v.z));
            }
        }
        return out;
    }

    /** The lanes cars drive, in local coordinates (x, road height, z): straight through both ways on both highways, and the four turns. */
    static List<List<Vec3>> routes() {
        List<List<Vec3>> out = new ArrayList<>();
        double ea = C + 4.5, wa = C - 4.5, sb = C - 4.5, nb = C + 4.5;
        out.add(Roads.line(0, ea, W - 1, ea, d -> aY(d)));                        // A eastbound
        out.add(Roads.line(W - 1, wa, 0, wa, d -> aY(W - 1 - d)));                // A westbound
        out.add(Roads.line(sb, 0, sb, D - 1, d -> bY(d)));                        // B southbound
        out.add(Roads.line(nb, D - 1, nb, 0, d -> bY(D - 1 - d)));                // B northbound
        for (int q = 0; q < 4; q++) out.add(turn(q));
        return out;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 45, Districts.mc("grass_block"));
        steps.add(b -> streets(b, x0, z0, g));
        steps.add(b -> highways(b, x0, z0, g));
        steps.add(b -> ParkingGarage.build(b, x0 + 8, z0 + 8, g, 4));
        steps.add(b -> ParkingGarage.build(b, x0 + W - 34, z0 + D - 34, g, 3));
        steps.add(b -> scenery(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Random r = new Random(origin.asLong());
            ParkingGarage.parkCars(level, x0 + 8, z0 + 8, g, 4, r);
            ParkingGarage.parkCars(level, x0 + W - 34, z0 + D - 34, g, 3, r);
            // you arrive on the ground street under the highways, looking at the stack
            BlockPos spawn = new BlockPos(x0 + C - 40, g + 1, z0 + C + 20);
            Districts.save(level, "highway", spawn, -135f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void streets(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 14;
        st.edge = Districts.mc("smooth_stone");
        for (int s : new int[]{C - 40, C + 40}) {
            Roads.lay(b, Roads.line(x0 + s, z0, x0 + s, z0 + D - 1, d -> g), 11, st);
            Roads.lay(b, Roads.line(x0, z0 + s, x0 + W - 1, z0 + s, d -> g), 11, st);
        }
    }

    private static void highways(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style hw = new Roads.Style();
        hw.lanesEachWay = 2;
        hw.median = true;
        Roads.Style ramp = new Roads.Style();
        ramp.lampEvery = 12;
        ramp.centre = ramp.surface; // one lane, no middle line
        List<Vec3> a = Roads.line(x0, z0 + C, x0 + W - 1, z0 + C, d -> g + aY(d));
        List<Vec3> bb = Roads.line(x0 + C, z0, x0 + C, z0 + D - 1, d -> g + bY(d));
        // each turn's own road: the exit lane, the ramp, the entry lane (the points from the lane change to the lane change)
        List<List<Vec3>> ramps = new ArrayList<>();
        for (int q = 0; q < 4; q++) {
            List<Vec3> t = turn(q), mine = new ArrayList<>();
            for (Vec3 v : t) {
                // keep the stretch that's outside the highways themselves (the exit lane, the ramp, the entry lane)
                boolean onA = Math.abs(v.z - C) < 9.5, onB = Math.abs(v.x - C) < 9.5;
                if (!onA && !onB) mine.add(new Vec3(x0 + v.x, g + v.y, z0 + v.z));
            }
            ramps.add(mine);
        }
        // the lowest first, so higher decks see what's under them
        var aDeck = Roads.lay(b, a, 18, hw);
        List<List<int[]>> rampDecks = new ArrayList<>();
        for (List<Vec3> r : ramps) rampDecks.add(Roads.lay(b, r, 8, ramp));
        var bDeck = Roads.lay(b, bb, 18, hw);
        // open the rails where an exit lane leaves a highway or an entry lane joins one
        for (int q = 0; q < 4; q++) {
            boolean srcA = q % 2 == 0;
            // (from the highway's outer lane out to the lane beside it: the lane change crosses all of that)
            for (double[] rect : new double[][]{{-R - EXIT - SHIFT - 2, 5, -R + 1, 12}, {-12, R - 1, -5, R + EXIT + SHIFT + 2}}) {
                double[] c1 = rot(rect[0], rect[1], q), c2 = rot(rect[2], rect[3], q);
                int xa = (int) Math.floor(Math.min(c1[0], c2[0])), xb = (int) Math.ceil(Math.max(c1[0], c2[0]));
                int za = (int) Math.floor(Math.min(c1[1], c2[1])), zb = (int) Math.ceil(Math.max(c1[1], c2[1]));
                boolean firstIsSrc = rect[1] == 5;
                boolean isA = firstIsSrc ? srcA : !srcA;
                for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) {
                    int y = g + (int) Math.floor(hwY(isA, x, z) + 0.5);
                    // the rail (and any lamp post) along this edge goes; the deck stays
                    for (int yy = y + 1; yy <= y + 5; yy++) b.set(x0 + x, yy, z0 + z, CityBuilder.AIR);
                    if (b.get(x0 + x, y, z0 + z) == null) b.set(x0 + x, y, z0 + z, Districts.mc("black_concrete"));
                }
            }
        }
        java.util.function.BiPredicate<Integer, Integer> clear = (x, z) -> groundStreet(x - x0, z - z0);
        Roads.pillars(b, a, 18, g, hw, clear);
        Roads.pillars(b, bb, 18, g, hw, clear);
        for (List<Vec3> r : ramps) Roads.pillars(b, r, 8, g, ramp, clear);
        Roads.embank(b, aDeck, g, Districts.mc("stone_bricks"));
        Roads.embank(b, bDeck, g, Districts.mc("stone_bricks"));
        for (var rd : rampDecks) Roads.embank(b, rd, g, Districts.mc("stone_bricks"));
    }

    /** Trees and grass in the corners, a sign over the eastbound lanes. */
    private static void scenery(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(x0 * 31L + z0);
        for (int i = 0; i < 70; i++) {
            int lx = 4 + r.nextInt(W - 8), lz = 4 + r.nextInt(D - 8);
            if (groundStreet(lx, lz) || Math.abs(lx - C) < 14 || Math.abs(lz - C) < 14) continue;
            if (lx < 40 && lz < 40 || lx > W - 40 && lz > D - 40) continue; // (the garages)
            boolean underRamp = false;
            for (int[] sg : new int[][]{{-1, 1}, {-1, -1}, {1, -1}, {1, 1}}) {
                double rd = Math.hypot(lx - (C + sg[0] * R), lz - (C + sg[1] * R));
                if (rd > RR - 7 && rd < RR + 7) underRamp = true;
            }
            if (underRamp || Math.abs(Math.abs(lx - C) - OUT) < 6 || Math.abs(Math.abs(lz - C) - OUT) < 6) continue; // (under the ramps and lanes)
            int x = x0 + lx, z = z0 + lz;
            for (int y = 1; y <= 4; y++) b.set(x, g + y, z, Districts.mc("oak_log"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 4; y <= 6; y++)
                if (Math.abs(dx) + Math.abs(dz) + (y - 4) < 4 && b.get(x + dx, g + y, z + dz) == null) b.set(x + dx, g + y, z + dz, CityBuilder.leaves("oak_leaves"));
        }
        // a green sign gantry over highway A (high enough to drive under)
        int gx = x0 + 108, gy = g + A_UP;
        for (int y = gy + 1; y <= gy + 10; y++) {
            b.set(gx, y, z0 + C + 10, Districts.mc("iron_bars"));
            b.set(gx, y, z0 + C - 10, Districts.mc("iron_bars"));
        }
        for (int z = z0 + C - 10; z <= z0 + C + 10; z++) b.set(gx, gy + 11, z, Districts.mc("gray_concrete"));
        for (int z = z0 + C - 9; z <= z0 + C + 9; z++) for (int y = gy + 5; y <= gy + 11; y++) b.set(gx - 1, y, z, Districts.mc("green_concrete"));
        Districts.sign(b, "CITY", z0 + C, gy + 10, gx - 2, net.minecraft.core.Direction.WEST, 1, Districts.mc("white_concrete"));
    }
}
