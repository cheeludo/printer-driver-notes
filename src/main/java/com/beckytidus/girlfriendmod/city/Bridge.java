package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The bay bridge: a red suspension bridge across a wide strait. Two tall towers with cross beams, the main cables
 * sweeping down between them, hangers to the deck, a two-lane road with lamps you can drive across, ramps up from
 * the shore at each end, and a "Welcome to California" sign at the west end.
 *
 * <p>Layout from the corner (x east, z south): the shores x 0..39 and 220..259, water between, the deck along z 65..75.
 */
public final class Bridge {
    public static final int W = 260, D = 140;
    static final int Z0 = 65, Z1 = 75, TOWER_A = 85, TOWER_B = 174, DECK = 22, TOP = 80;
    public static BlockPos lastOrigin;
    public static int lastGround;
    /** The bottom of the bay (never down through the bottom of the world, on a flat world it's shallow). */
    static int floor;

    private Bridge() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /**
     * Out in the middle of the deck, between the towers, by the south railing (where the view is): feet height, for a
     * date out here (the arrival spot is down at the foot of the ramp).
     */
    public static BlockPos middle(BlockPos origin) {
        return new BlockPos(origin.getX() + (TOWER_A + TOWER_B) / 2, origin.getY() + DECK + 1, origin.getZ() + Z1 - 2);
    }

    /** The road surface height above ground at x (the ramps, then the deck). */
    static int road(int x) {
        if (x < 44) return 1 + x / 2;
        if (x > W - 45) return 1 + (W - 1 - x) / 2;
        return DECK;
    }

    /** The main cable's height above ground at x. */
    static int cable(int x) {
        if (x <= TOWER_A) return DECK + 1 + (int) Math.round((TOP - DECK - 1) * Math.pow((x - 40) / (double) (TOWER_A - 40), 2));
        if (x >= TOWER_B) return DECK + 1 + (int) Math.round((TOP - DECK - 1) * Math.pow((219 - x) / (double) (219 - TOWER_B), 2));
        double mid = (TOWER_A + TOWER_B) / 2.0, half = (TOWER_B - TOWER_A) / 2.0;
        return DECK + 4 + (int) Math.round((TOP - DECK - 4) * Math.pow((x - mid) / half, 2));
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        int maxY = level.getMaxY() - 2;
        floor = Math.max(g - 9, level.getMinY() + 1);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 90, mc("grass_block"));
        for (int sx = 40; sx < 220; sx += 20) {
            int a = sx;
            steps.add(b -> water(b, x0, z0, g, a, Math.min(220, a + 20)));
        }
        steps.add(b -> deck(b, x0, z0, g));
        steps.add(b -> tower(b, x0 + TOWER_A, z0, g, maxY));
        steps.add(b -> tower(b, x0 + TOWER_B, z0, g, maxY));
        steps.add(b -> cables(b, x0, z0, g, maxY));
        steps.add(b -> welcome(b, x0 + 12, z0 + 78, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + 3, g + 2, z0 + 70);
            Districts.save(level, "bridge", spawn, -90f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void water(BuildQueue.Builder b, int x0, int z0, int g, int from, int to) {
        for (int x = x0 + from; x < x0 + to; x++)
            for (int z = z0; z < z0 + D; z++) {
                for (int y = floor + 1; y <= g; y++) b.set(x, y, z, mc("water"));
                b.set(x, floor, z, mc("sand"));
            }
    }

    private static void deck(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 0; lx < W; lx++) {
            int x = x0 + lx, top = g + road(lx);
            boolean overWater = lx >= 40 && lx < 220;
            for (int z = z0 + Z0; z <= z0 + Z1; z++) {
                // below the road: solid ramps on land, a red truss over the water
                if (!overWater) for (int y = g + 1; y < top; y++) b.set(x, y, z, mc("stone_bricks"));
                else if (lx > 44 && lx < W - 45) {
                    boolean edge = z == z0 + Z0 || z == z0 + Z1;
                    for (int y = top - 3; y < top; y++) if (edge && (lx % 3 == 0 || y == top - 3 || y == top - 1)) b.set(x, y, z, mc("red_concrete"));
                    b.set(x, top - 1, z, mc("red_concrete"));
                } else for (int y = floor + 1; y < top; y++) b.set(x, y, z, mc("stone_bricks"));
                int lz = z - z0;
                BlockState surface = lz == Z0 || lz == Z1 ? mc("smooth_stone") : lz == 70 ? mc("yellow_concrete") : (lz == 67 || lz == 73) && lx % 6 < 3 ? mc("white_concrete") : mc("black_concrete");
                b.set(x, top, z, surface);
            }
            // railings, lamps
            for (int z : new int[]{z0 + Z0, z0 + Z1}) {
                b.set(x, top + 1, z, mc("red_nether_brick_wall"));
                if (lx % 12 == 6 && overWater) {
                    for (int y = top + 2; y <= top + 5; y++) b.set(x, y, z, mc("red_nether_brick_wall"));
                    b.set(x, top + 6, z, mc("sea_lantern"));
                }
            }
        }
    }

    private static void tower(BuildQueue.Builder b, int tx, int z0, int g, int maxY) {
        int top = Math.min(g + TOP + 2, maxY - 2);
        BlockState red = mc("red_concrete");
        for (int zLeg : new int[]{z0 + Z0 - 1, z0 + Z1 + 1}) {
            Districts.box(b, tx - 1, floor, zLeg - 1, tx + 1, top, zLeg + 1, red);
            Districts.box(b, tx - 2, floor, zLeg - 2, tx + 2, g + 1, zLeg + 2, mc("stone_bricks")); // footing
        }
        // portal beams between the legs (and none across the road itself)
        for (int y : new int[]{g + DECK + 14, g + DECK + 32, g + DECK + 48, top - 2}) {
            if (y > top) continue;
            Districts.box(b, tx - 1, y, z0 + Z0 - 1, tx + 1, y + 2, z0 + Z1 + 1, red);
            for (int z = z0 + Z0 + 1; z < z0 + Z1; z += 2) b.set(tx, y + 1, z, mc("ochre_froglight"));
        }
        Districts.box(b, tx - 1, top + 1, z0 + Z0 - 2, tx + 1, top + 1, z0 + Z0, mc("sea_lantern"));
        Districts.box(b, tx - 1, top + 1, z0 + Z1, tx + 1, top + 1, z0 + Z1 + 2, mc("sea_lantern"));
    }

    private static void cables(BuildQueue.Builder b, int x0, int z0, int g, int maxY) {
        BlockState red = mc("red_concrete");
        for (int z : new int[]{z0 + Z0 - 1, z0 + Z1 + 1}) {
            int prev = -1;
            for (int lx = 40; lx < 220; lx++) {
                int y = Math.min(g + cable(lx), maxY - 2);
                // a continuous line: fill the step from the last column
                int from = prev < 0 ? y : Math.min(prev, y), to = prev < 0 ? y : Math.max(prev, y);
                for (int yy = from; yy <= to; yy++) b.set(x0 + lx, yy, z, red);
                prev = y;
                // hangers down to the deck every third block
                if (lx % 3 == 0) for (int yy = g + DECK + 2; yy < y; yy++) b.set(x0 + lx, yy, z, mc("iron_chain"));
            }
        }
    }

    /** A big green road sign at the west end: WELCOME TO / CALIFORNIA, read as you drive east. */
    private static void welcome(BuildQueue.Builder b, int sx, int sz, int g) {
        int w = 43, bottom = g + 4, top = g + 17;
        for (int z = sz; z < sz + w; z++)
            for (int y = bottom; y <= top; y++) b.set(sx, y, z, y == bottom || y == top || z == sz || z == sz + w - 1 ? mc("white_concrete") : mc("green_concrete"));
        for (int y = g + 1; y < bottom; y++) {
            b.set(sx, y, sz + 8, mc("iron_bars"));
            b.set(sx, y, sz + w - 9, mc("iron_bars"));
        }
        // facing west: a reader looking east has south on their right
        Districts.text(b, "WELCOME TO", sx - 1, top - 2, sz + 2, Direction.SOUTH, 1, mc("white_concrete"));
        Districts.text(b, "CALIFORNIA", sx - 1, top - 8, sz + 2, Direction.SOUTH, 1, mc("white_concrete"));
    }
}
