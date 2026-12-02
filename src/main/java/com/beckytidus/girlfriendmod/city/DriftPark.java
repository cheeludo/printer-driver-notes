package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The drift park: a figure-eight track (one side climbs over the other on a bridge where they cross) with red and
 * white kerbs, grass islands ringed with tyre walls inside the loops, two skidpads and a cone slalom, a grandstand
 * with the big sign on its roof, the pits with drift cars, and floodlights for night sessions. The whole floor is
 * tarmac, so you can slide wide.
 *
 * <p>From the corner (x east, z south): the track's crossing is at (90, 72); the grandstand along the north side, the
 * pits in the north-east corner, the skidpads and slalom along the south side.
 */
public final class DriftPark {
    public static final int W = 180, D = 140, CX = 90, CZ = 72, A = 78, H = 8, TRACK = 12;
    static final double SPAN = 1.05;
    public static BlockPos lastOrigin;
    public static int lastGround, parked;

    private DriftPark() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** The track's middle line at t (a lemniscate: two loops crossing in the middle). Local x, height above ground, z. */
    static Vec3 at(double t) {
        double s = Math.sin(t), c = Math.cos(t), den = 1 + s * s;
        return new Vec3(CX + A * c / den, height(t), CZ + A * s * c / den);
    }

    /** One way through the crossing climbs over the other: the road rises around t = pi/2. */
    static double height(double t) {
        double d = Math.abs(((t - Math.PI / 2 + Math.PI) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI) - Math.PI);
        if (d >= SPAN) return 0;
        double u = d / SPAN;
        return H * (1 - u * u * (3 - 2 * u));
    }

    /** The whole lap, from the start line (the east end), about two points a block. */
    static List<Vec3> lap() {
        List<Vec3> out = new ArrayList<>();
        int n = 1000;
        for (int i = 0; i <= n; i++) out.add(at(2 * Math.PI * i / n));
        return out;
    }

    /** Inside one of the two loops (even-odd round the track's line)? */
    static boolean insideLoop(List<Vec3> lap, double x, double z) {
        boolean in = false;
        for (int i = 0, j = lap.size() - 1; i < lap.size(); j = i++) {
            Vec3 a = lap.get(i), b = lap.get(j);
            if ((a.z > z) != (b.z > z) && x < (b.x - a.x) * (z - a.z) / (b.z - a.z) + a.x) in = !in;
        }
        return in;
    }

    static double distToTrack(List<Vec3> lap, double x, double z) {
        double best = 1e9;
        for (int i = 0; i < lap.size(); i += 2) {
            Vec3 v = lap.get(i);
            double d = (v.x - x) * (v.x - x) + (v.z - z) * (v.z - z);
            if (d < best) best = d;
        }
        return Math.sqrt(best);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 30, mc("gray_concrete"));
        List<Vec3> lap = lap();
        steps.add(b -> track(b, x0, z0, g, lap));
        for (int sx = 0; sx < W; sx += 30) {
            int a = sx;
            steps.add(b -> islands(b, x0, z0, g, lap, a, Math.min(W, a + 30)));
        }
        steps.add(b -> border(b, x0, z0, g));
        steps.add(b -> grandstand(b, x0, z0, g));
        steps.add(b -> pits(b, x0, z0, g));
        steps.add(b -> skidpads(b, x0, z0, g));
        steps.add(b -> lights(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            parked = parkCars(level, x0, z0, g);
            BlockPos spawn = new BlockPos(x0 + CX, g + 1, z0 + 35);
            Districts.save(level, "driftpark", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void track(BuildQueue.Builder b, int x0, int z0, int g, List<Vec3> lap) {
        Roads.Style ground = new Roads.Style();
        ground.rails = false;
        ground.kerbs = true;
        ground.lampEvery = 0;
        ground.centre = ground.surface;
        Roads.Style bridge = new Roads.Style();
        bridge.kerbs = true;
        bridge.lampEvery = 10;
        bridge.centre = bridge.surface;
        bridge.rail = mc("red_nether_brick_wall");
        // the low part (from the end of the bridge, round, to its start), then the bridge
        List<Vec3> low = new ArrayList<>(), high = new ArrayList<>();
        int n = lap.size() - 1;
        int start = (int) Math.ceil((Math.PI / 2 + SPAN) / (2 * Math.PI) * n), end = (int) Math.floor((Math.PI / 2 - SPAN) / (2 * Math.PI) * n) + n;
        for (int i = start; i <= end; i++) {
            Vec3 v = lap.get(i % n);
            low.add(new Vec3(x0 + v.x, g, z0 + v.z));
        }
        for (int i = end - n - 2; i <= start + 2; i++) {
            Vec3 v = lap.get(((i % n) + n) % n);
            high.add(new Vec3(x0 + v.x, g + v.y, z0 + v.z));
        }
        var lowDeck = Roads.lay(b, low, TRACK, ground);
        var highDeck = Roads.lay(b, high, TRACK, bridge);
        Set<Long> under = new HashSet<>();
        for (int[] c : lowDeck) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) under.add(BlockPos.asLong(c[0] + dx, 0, c[1] + dz));
        Roads.pillars(b, high, TRACK, g, bridge, (x, z) -> under.contains(BlockPos.asLong(x, 0, z)));
        Roads.embank(b, highDeck, g, mc("stone_bricks"));
        // the start line: a chequered stripe across the east end (the track runs north-south there)
        Vec3 s0 = lap.get(0);
        int sx = x0 + (int) Math.floor(s0.x), sz = z0 + (int) Math.floor(s0.z);
        for (int dx = -6; dx <= 6; dx++) for (int dz = 0; dz < 2; dz++)
            b.set(sx + dx, g, sz + dz, ((dx + dz) & 1) == 0 ? mc("white_concrete") : mc("black_concrete"));
        // a gantry over it
        for (int y = g + 1; y <= g + 7; y++) {
            b.set(sx - 9, y, sz, mc("iron_bars"));
            b.set(sx + 9, y, sz, mc("iron_bars"));
        }
        for (int dx = -9; dx <= 9; dx++) b.set(sx + dx, g + 8, sz, (dx & 1) == 0 ? mc("white_concrete") : mc("black_concrete"));
    }

    /** Inside the loops: grass, ringed with a tyre wall, trees, and a light tower. */
    private static void islands(BuildQueue.Builder b, int x0, int z0, int g, List<Vec3> lap, int from, int to) {
        for (int lx = from; lx < to; lx++) for (int lz = 0; lz < D; lz++) {
            if (!insideLoop(lap, lx + 0.5, lz + 0.5)) continue;
            double d = distToTrack(lap, lx + 0.5, lz + 0.5);
            if (d < 9.5) continue;
            int x = x0 + lx, z = z0 + lz;
            if (d < 10.6) {
                b.set(x, g + 1, z, mc("black_wool"));
                b.set(x, g + 2, z, (lx + lz) % 3 == 0 ? mc("white_wool") : mc("black_wool"));
            } else {
                b.set(x, g, z, mc("grass_block"));
                if (d > 14 && (lx * 7 + lz * 13) % 53 == 0) {
                    for (int y = 1; y <= 4; y++) b.set(x, g + y, z, mc("oak_log"));
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 4; y <= 6; y++)
                        if (Math.abs(dx) + Math.abs(dz) + (y - 4) < 4 && b.get(x + dx, g + y, z + dz) == null) b.set(x + dx, g + y, z + dz, CityBuilder.leaves("oak_leaves"));
                }
            }
        }
    }

    /** A tyre wall round the outside, with a gap on the north-west to drive in. */
    private static void border(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 0; lx < W; lx++) for (int lz : new int[]{0, D - 1}) tyre(b, x0 + lx, g, z0 + lz, lx);
        for (int lz = 0; lz < D; lz++) for (int lx : new int[]{0, W - 1}) {
            if (lx == 0 && lz >= 10 && lz <= 22) continue; // the way in
            tyre(b, x0 + lx, g, z0 + lz, lz);
        }
    }

    private static void tyre(BuildQueue.Builder b, int x, int g, int z, int i) {
        b.set(x, g + 1, z, mc("black_wool"));
        b.set(x, g + 2, z, i % 4 == 0 ? mc("red_wool") : mc("black_wool"));
    }

    /** Seats in rows climbing away from the track (the front row nearest it), a roof, and the big sign on top facing the track. */
    private static void grandstand(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + 30, bx = x0 + 130;
        for (int row = 0; row < 8; row++) {
            int z = z0 + 32 - row * 2; // (row 0 at z 32-33, the top row at 18-19)
            for (int x = ax; x <= bx; x++) {
                for (int y = g + 1; y <= g + row + 1; y++) {
                    b.set(x, y, z, mc("light_gray_concrete"));
                    b.set(x, y, z + 1, mc("light_gray_concrete"));
                }
                // a bench along the back of each step (you sit facing the track)
                b.set(x, g + row + 2, z, (x / 5) % 2 == 0 ? mc("red_concrete") : mc("white_concrete"));
            }
        }
        // stairs up at both ends and the middle (gaps in the benches)
        for (int x : new int[]{ax + 1, (ax + bx) / 2, bx - 1}) for (int row = 0; row < 8; row++) b.set(x, g + row + 2, z0 + 32 - row * 2, CityBuilder.AIR);
        // the back wall (north) and the roof
        for (int x = ax - 1; x <= bx + 1; x++) {
            for (int y = g + 1; y <= g + 15; y++) b.set(x, y, z0 + 16, mc("gray_concrete"));
            for (int z = z0 + 16; z <= z0 + 35; z++) b.set(x, g + 15, z, mc("white_concrete"));
        }
        for (int x = ax - 1; x <= bx + 1; x += 10) for (int y = g + 1; y < g + 15; y++) b.set(x, y, z0 + 35, mc("andesite_wall"));
        for (int x = ax - 1; x <= bx + 1; x++) b.set(x, g + 14, z0 + 35, x % 2 == 0 ? mc("red_concrete") : mc("white_concrete"));
        // the sign: a billboard on the roof, its face to the track (south)
        for (int x = x0 + 38; x <= x0 + 122; x++) for (int y = g + 16; y <= g + 29; y++) b.set(x, y, z0 + 26, mc("black_concrete"));
        for (int x = x0 + 40; x <= x0 + 120; x += 16) for (int y = g + 16; y <= g + 29; y++) b.set(x, y, z0 + 25, mc("iron_bars"));
        Districts.sign(b, "DRIFT PARK", x0 + 80, g + 27, z0 + 27, Direction.SOUTH, 2, mc("orange_concrete"));
    }

    /** Three open garages for the cars, with a lit sign and tools. */
    private static void pits(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + 140, bx = x0 + 176, az = z0 + 4, bz = z0 + 26;
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
            b.set(x, g, z, mc("polished_andesite"));
            b.set(x, g + 7, z, mc("gray_concrete"));
        }
        for (int y = g + 1; y <= g + 6; y++) {
            for (int x = ax; x <= bx; x++) b.set(x, y, az, mc("gray_concrete"));
            for (int z = az; z <= bz; z++) {
                b.set(ax, y, z, mc("gray_concrete"));
                b.set(bx, y, z, mc("gray_concrete"));
                b.set(ax + 12, y, z, mc("gray_concrete"));
                b.set(ax + 24, y, z, mc("gray_concrete"));
            }
            // the front is open: just a header over each bay
            for (int x = ax; x <= bx; x++) if (y >= g + 6) b.set(x, y, bz, mc("orange_concrete"));
        }
        for (int x = ax; x <= bx; x += 12) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, bz, mc("gray_concrete"));
        for (int x = ax + 2; x < bx; x += 4) b.set(x, g + 6, az + 1, mc("sea_lantern"));
        // shelves of tyres and a workbench in each bay
        for (int k = 0; k < 3; k++) {
            int bx0 = ax + 1 + k * 12;
            for (int y = g + 1; y <= g + 3; y++) b.set(bx0, y, az + 2, mc("black_wool"));
            b.set(bx0 + 1, g + 1, az + 1, mc("smithing_table"));
            b.set(bx0 + 2, g + 1, az + 1, mc("anvil"));
        }
        Districts.sign(b, "PITS", (ax + bx) / 2, g + 12, bz + 1, Direction.SOUTH, 1, mc("orange_concrete"));
        for (int x = ax + 6; x <= bx - 6; x++) for (int y = g + 7; y <= g + 13; y++) b.set(x, y, bz, mc("black_concrete"));
    }

    /** Two skidpads to hold a slide round, and a cone slalom. */
    private static void skidpads(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int[] c : new int[][]{{30, 124}, {72, 124}}) {
            for (int dx = -15; dx <= 15; dx++) for (int dz = -15; dz <= 15; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 14.5) continue;
                BlockState s = Math.abs(r - 11) < 0.55 ? mc("white_concrete") : r < 2.5 ? mc("yellow_concrete") : mc("black_concrete");
                b.set(x0 + c[0] + dx, g, z0 + c[1] + dz, s);
            }
            b.set(x0 + c[0], g + 1, z0 + c[1], mc("orange_terracotta"));
            b.set(x0 + c[0], g + 2, z0 + c[1], mc("white_carpet"));
        }
        // the slalom: a lane with cones every 9 blocks
        for (int lx = 100; lx <= 172; lx++) for (int lz = 118; lz <= 130; lz++)
            b.set(x0 + lx, g, z0 + lz, lz == 118 || lz == 130 ? mc("white_concrete") : mc("black_concrete"));
        for (int lx = 106; lx <= 168; lx += 9) {
            b.set(x0 + lx, g + 1, z0 + 124, mc("orange_terracotta"));
            b.set(x0 + lx, g + 2, z0 + 124, mc("white_carpet"));
        }
    }

    /** Light towers round the edge and in the islands. */
    private static void lights(BuildQueue.Builder b, int x0, int z0, int g) {
        int[][] at = {{4, 40}, {176, 40}, {4, 106}, {176, 106}, {CX - 52, CZ}, {CX + 52, CZ}, {100, 112}, {20, 4}};
        for (int[] a : at) {
            int x = x0 + a[0], z = z0 + a[1];
            for (int y = g + 1; y <= g + 16; y++) b.set(x, y, z, mc("polished_andesite"));
            for (int dx = -1; dx <= 1; dx++) {
                b.set(x + dx, g + 17, z, mc("sea_lantern"));
                b.set(x + dx, g + 18, z, mc("iron_bars"));
            }
        }
    }

    /** Drift cars in the pits and on the grid. */
    private static int parkCars(ServerLevel level, int x0, int z0, int g) {
        int n = 0;
        Object[][] cars = {{147, 15, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, DyeColor.PINK},
            {159, 15, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, DyeColor.ORANGE},
            {171, 15, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, DyeColor.LIGHT_BLUE},
            {96, 35, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, DyeColor.WHITE},
            {84, 35, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, DyeColor.BLACK},
            {108, 35, 0, com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR, DyeColor.ORANGE}};
        for (Object[] c : cars) {
            @SuppressWarnings("unchecked")
            var type = (net.minecraft.world.entity.EntityType<CarEntity>) c[3];
            CarEntity car = new CarEntity(type, level);
            car.snapTo(x0 + (int) c[0] + 0.5, g + 1, z0 + (int) c[1] + 0.5, ((Integer) c[2]).floatValue(), 0);
            car.setColor((DyeColor) c[4]);
            if (level.addFreshEntity(car)) n++;
        }
        return n;
    }
}
