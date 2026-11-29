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
 * The Hollywood hills: a big green hill with the famous white letters across its face, a palm-lined boulevard below
 * with the walk of stars (pink stars set in the pavement), and the movie palace: a marquee in lights, a tall neon sign,
 * a red carpet, two searchlight beams, and inside, rows of red seats facing the big screen.
 *
 * <p>Layout from the corner (x east, z south): the hill z 0..64, the boulevard 70..88, the theatre 89..140.
 */
public final class Hills {
    public static final int W = 200, D = 150;
    public static final String SIGN = "HOLLYWOOD";
    public static BlockPos lastOrigin;
    public static int lastGround;
    /** For tests: where the first letter's middle is (x, y, z). */
    public static BlockPos lastLetter;

    private Hills() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** How high the hill is at a spot (0 off the hill). */
    static int height(int lx, int lz) {
        if (lz > 64) return 0;
        double f = Math.pow(Math.clamp((64 - lz) / 56.0, 0, 1), 0.8);
        double e = Math.clamp(Math.min(lx, W - 1 - lx) / 40.0, 0, 1);
        e = e * e * (3 - 2 * e); // smooth shoulders
        return (int) Math.round(44 * f * e);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 50, mc("grass_block"));
        for (int sx = 0; sx < W; sx += 20) {
            int a = sx;
            steps.add(b -> hill(b, x0, z0, g, a, Math.min(W, a + 20)));
        }
        steps.add(b -> sign(b, x0, z0, g));
        steps.add(b -> boulevard(b, x0, z0, g));
        steps.add(b -> theatre(b, x0 + 72, z0 + 92, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + W / 2, g + 1, z0 + 86);
            Districts.save(level, "hills", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void hill(BuildQueue.Builder b, int x0, int z0, int g, int from, int to) {
        for (int lx = from; lx < to; lx++)
            for (int lz = 0; lz <= 64; lz++) {
                int h = height(lx, lz);
                for (int y = 1; y <= h; y++) b.set(x0 + lx, g + y, z0 + lz, y == h ? mc("grass_block") : y >= h - 2 ? mc("dirt") : mc("stone"));
                // a few bushes on the slopes
                if (h > 3 && Math.floorMod(lx * 31 + lz * 17, 53) == 0) b.set(x0 + lx, g + h + 1, z0 + lz, CityBuilder.leaves("oak_leaves"));
            }
    }

    /** The letters, each standing on the slope (on legs at the back), white, three blocks to a pixel. */
    private static void sign(BuildQueue.Builder b, int x0, int z0, int g) {
        int scale = 3, lz = 34;
        int w = Districts.textWidth(SIGN, scale), start = W / 2 - w / 2;
        int lx = start;
        for (int i = 0; i < SIGN.length(); i++) {
            int lw = Districts.textWidth(String.valueOf(SIGN.charAt(i)), scale);
            int ground = Math.min(height(lx + 1, lz), height(lx + lw - 2, lz));
            int top = g + ground + 15;
            Districts.text(b, String.valueOf(SIGN.charAt(i)), x0 + lx, top, z0 + lz, Direction.EAST, scale, mc("white_concrete"));
            // legs behind, down into the hill
            for (int k : new int[]{1, lw - 2}) for (int y = g + ground - 2; y <= top - 3; y++) b.set(x0 + lx + k, y, z0 + lz - 1, mc("spruce_fence"));
            if (i == 0) lastLetter = new BlockPos(x0 + lx + 4, top - 7, z0 + lz);
            lx += lw + scale;
        }
    }

    private static void boulevard(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + W; x++)
            for (int lz = 66; lz <= 90; lz++) {
                int z = z0 + lz;
                BlockState st;
                if (lz < 70) st = mc("smooth_stone");
                else if (lz <= 82) st = lz == 76 ? mc("yellow_concrete") : (lz == 73 || lz == 79) && Math.floorMod(x, 6) < 3 ? mc("white_concrete") : mc("black_concrete");
                else st = mc("gray_concrete"); // the walk of stars
                b.set(x, g, z, st);
            }
        // the stars: pink with a gold middle, every six blocks, two rows
        for (int x = x0 + 4; x < x0 + W - 3; x += 6) for (int lz : new int[]{85, 88}) {
            int z = z0 + lz, sx = x + (lz == 88 ? 3 : 0);
            b.set(sx, g, z, mc("gold_block"));
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(sx + d[0], g, z + d[1], mc("pink_concrete"));
        }
        // palms
        for (int x = x0 + 8; x < x0 + W; x += 14) {
            Districts.palm(b, x, g, z0 + 68, 8 + Math.floorMod(x, 3));
            if (Math.abs(x - (x0 + 100)) > 32) Districts.palm(b, x + 7, g, z0 + 84, 8 + Math.floorMod(x + 1, 3));
        }
    }

    /** The movie palace: red and gold, the marquee, the tall neon sign, searchlights, seats and the big screen. */
    private static void theatre(BuildQueue.Builder b, int tx, int tz, int g) {
        int w = 56, d = 46, h = 18;
        BlockState wall = mc("red_concrete"), gold = mc("gold_block");
        for (int x = tx; x < tx + w; x++) for (int z = tz; z < tz + d; z++) b.set(x, g, z, mc("red_wool"));
        for (int y = g + 1; y <= g + h; y++) Districts.walls(b, tx, y, tz, tx + w - 1, y, tz + d - 1, y % 5 == 0 ? gold : wall);
        Districts.box(b, tx, g + h + 1, tz, tx + w - 1, g + h + 1, tz + d - 1, mc("red_terracotta"));
        // a stepped crown over the front
        for (int k = 0; k < 4; k++) Districts.box(b, tx + 14 + k * 3, g + h + 2 + k, tz, tx + w - 15 - k * 3, g + h + 2 + k, tz + 3, k % 2 == 0 ? gold : wall);
        int mid = tx + w / 2;
        // the doors and the red carpet out to the walk
        for (int x = mid - 3; x <= mid + 2; x++) {
            for (int y = g + 1; y <= g + 4; y++) b.set(x, y, tz, mc("glass"));
            for (int z = tz - 3; z < tz; z++) b.set(x, g, z, mc("red_wool"));
        }
        for (int x = mid - 1; x <= mid; x++) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, tz, CityBuilder.AIR);
        for (int x : new int[]{mid - 5, mid + 4}) {
            for (int y = 1; y <= 2; y++) b.set(x, g + y, tz - 2, mc("gold_block"));
            b.set(x, g + 3, tz - 2, mc("ochre_froglight"));
        }
        // the marquee: a lit box sticking out over the doors, black letters on white
        String t = "PREMIERE";
        int tw = Districts.textWidth(t, 1);
        int mx0 = mid - tw / 2 - 2, mx1 = mid - tw / 2 + tw + 1;
        for (int x = mx0; x <= mx1; x++) {
            for (int y = g + 6; y <= g + 12; y++) b.set(x, y, tz - 2, y == g + 6 || y == g + 12 || x == mx0 || x == mx1 ? ((x + y) % 2 == 0 ? mc("ochre_froglight") : gold) : mc("white_concrete"));
            for (int z = tz - 1; z < tz; z++) b.set(x, g + 6, z, gold);
        }
        Districts.sign(b, t, mid, g + 11, tz - 3, Direction.NORTH, 1, mc("black_concrete"));
        // the tall neon sign up the front, one letter above the next
        String v = "THEATRE";
        for (int i = 0; i < v.length(); i++) {
            int top = g + h + 32 - i * 6;
            for (int y = top - 5; y <= top + 1; y++) for (int x = mid - 3; x <= mid + 3; x++) b.set(x, y, tz + 1, mc("black_concrete"));
            Districts.sign(b, String.valueOf(v.charAt(i)), mid, top, tz, Direction.NORTH, 1, mc("pearlescent_froglight"));
        }
        // searchlights either side of the forecourt (beacons on iron)
        for (int x : new int[]{tx + 6, tx + w - 7}) {
            Districts.box(b, x - 1, g - 1, tz - 5, x + 1, g - 1, tz - 3, mc("iron_block"));
            b.set(x, g, tz - 4, mc("beacon"));
        }
        // inside: rows of red seats facing the screen at the back, stepping up
        for (int row = 0; row < 12; row++) {
            int z = tz + 6 + row * 2;
            int y = g + 1 + row / 3;
            for (int x = tx + 4; x < tx + w - 4; x++) {
                if (Math.abs(x - mid) <= 1) continue; // the aisle
                for (int yy = g + 1; yy < y; yy++) b.set(x, yy, z, mc("red_terracotta"));
                for (int yy = g + 1; yy < y; yy++) b.set(x, yy, z + 1, mc("red_terracotta"));
                b.set(x, y, z, CityBuilder.facing(mc("red_nether_brick_stairs"), Direction.NORTH));
            }
        }
        for (int x = tx + 6; x < tx + w - 6; x++) for (int y = g + 5; y <= g + 15; y++) b.set(x, y, tz + d - 2, y == g + 5 || y == g + 15 || x == tx + 6 || x == tx + w - 7 ? mc("black_concrete") : mc("white_concrete"));
        for (int x = tx + 6; x < tx + w - 6; x += 7) b.set(x, g + h, tz + d / 2, mc("ochre_froglight"));
    }
}
