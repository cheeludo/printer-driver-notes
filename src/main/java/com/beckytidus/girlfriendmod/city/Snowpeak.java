package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Snowpeak Village: a cosy alpine ski village under a snowy mountain. Timber chalets with steep snowy roofs and warm
 * windows round a plaza with a big lit-up tree, strings of lights across the lanes, an ice rink, steaming hot springs
 * in a stone pool, the grand lodge, and the mountain behind it all: snow and pines up its sides, a chairlift from the
 * village to a lookout hut at the top.
 * <p>
 * Layout from the corner (x east, z south): the mountain fills the north (peak at 180, 110), the village the south
 * (z 210..360), the plaza at (180, 285) where you arrive.
 */
public final class Snowpeak {
    public static final int W = 360, D = 360, PEAK_X = 180, PEAK_Z = 110, PEAK_H = 72, PEAK_R = 125, PLAZA_Z = 285;
    /** For tests: what the last build put up. */
    public static BlockPos lastOrigin;
    public static int lastGround, chalets, liftChairs;

    private Snowpeak() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** The mountain's height above the ground at a spot (a smooth peak, a little lumpy). */
    public static int mountain(int lx, int lz) {
        double d = Math.hypot(lx - PEAK_X, (lz - PEAK_Z) * 1.15);
        if (d >= PEAK_R) return 0;
        double t = 1 - d / PEAK_R;
        double h = PEAK_H * t * t * (3 - 2 * t) + 3 * Math.sin(lx * 0.11) * Math.cos(lz * 0.09) * t;
        return Math.max(0, (int) Math.round(h));
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        chalets = liftChairs = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 90, mc("snow_block"));
        // the mountain, in stripes: stone inside, snow on top, pines on the lower slopes
        Random r = new Random(origin.asLong() ^ 0x5E0A1L);
        for (int sx = 0; sx < W; sx += 24) {
            int a = sx;
            long seed = r.nextLong();
            steps.add(b -> {
                Random tr = new Random(seed);
                for (int x = x0 + a; x < x0 + Math.min(W, a + 24); x++)
                    for (int z = z0; z < z0 + D; z++) {
                        int lx = x - x0, lz = z - z0, h = mountain(lx, lz);
                        if (h <= 0) continue;
                        for (int y = g + 1; y < g + h; y++) b.set(x, y, z, mc("stone"));
                        b.set(x, g + h, z, mc("snow_block"));
                        if (h > 6 && h < 40 && tr.nextInt(70) == 0) pine(b, x, g + h, z, 6 + tr.nextInt(5));
                    }
            });
        }
        // the village: chalets in two rows along the lanes, the plaza in the middle
        int[][] spots = {{30, 215}, {75, 215}, {255, 215}, {300, 215}, {30, 318}, {75, 318}, {255, 318}, {300, 318}, {120, 330}, {210, 330}};
        for (int[] s : spots) {
            int seed = r.nextInt();
            steps.add(b -> chalet(b, x0 + s[0], z0 + s[1], g, 22, 16, seed));
        }
        steps.add(b -> plaza(b, x0 + PEAK_X, z0 + PLAZA_Z, g));
        steps.add(b -> lodge(b, x0 + 120, z0 + 222, g));
        steps.add(b -> rink(b, x0 + 30, z0 + 255, g));
        steps.add(b -> springs(b, x0 + 280, z0 + 260, g));
        steps.add(b -> lights(b, x0, z0, g));
        steps.add(b -> chairlift(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + PEAK_X, g + 1, z0 + PLAZA_Z + 14);
            Districts.save(level, "snowpeak", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** A snowy pine: a spruce trunk, layered rings of leaves getting smaller, snow on the tips. */
    static void pine(BuildQueue.Builder b, int x, int y0, int z, int h) {
        BlockState log = mc("spruce_log"), leaf = CityBuilder.leaves("spruce_leaves"), snow = mc("snow_block");
        for (int y = 1; y <= h; y++) b.set(x, y0 + y, z, log);
        for (int y = 3; y <= h + 1; y++) {
            int rr = Math.max(0, (h + 2 - y) / 2);
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++)
                if (dx * dx + dz * dz <= rr * rr + 1 && (dx != 0 || dz != 0 || y > h)) b.set(x + dx, y0 + y, z + dz, (y % 2 == 0 && rr > 0 && (Math.abs(dx) == rr || Math.abs(dz) == rr)) ? snow : leaf);
        }
        b.set(x, y0 + h + 2, z, snow);
    }

    /** A chalet: a stone base, timber walls, a steep snowy roof, warm lit windows and a balcony with flower boxes. */
    static void chalet(BuildQueue.Builder b, int x, int z, int g, int w, int d, int seed) {
        chalets++;
        Random r = new Random(seed);
        String wood = r.nextBoolean() ? "spruce_planks" : "dark_oak_planks", beam = r.nextBoolean() ? "stripped_dark_oak_log" : "stripped_spruce_log";
        Districts.box(b, x, g + 1, z, x + w - 1, g + 2, z + d - 1, mc("cobblestone"));
        Districts.box(b, x, g + 3, z, x + w - 1, g + 9, z + d - 1, mc(wood));
        Districts.box(b, x + 1, g + 1, z + 1, x + w - 2, g + 9, z + d - 2, CityBuilder.AIR);
        Districts.box(b, x + 1, g + 5, z + 1, x + w - 2, g + 5, z + d - 2, mc("spruce_planks"));
        for (int cx : new int[]{x, x + w - 1}) for (int cz : new int[]{z, z + d - 1}) for (int y = g + 1; y <= g + 9; y++) b.set(cx, y, cz, mc(beam));
        // warm windows on both long sides, a door in the middle facing the lane
        for (int wx = x + 3; wx < x + w - 3; wx += 4)
            for (int wz : new int[]{z, z + d - 1})
                for (int fy : new int[]{g + 2, g + 6}) {
                    Districts.box(b, wx, fy, wz, wx + 1, fy + 1, wz, mc("orange_stained_glass"));
                    b.set(wx, fy - 1, wz + (wz == z ? -1 : 1), mc("spruce_trapdoor"));
                }
        Districts.box(b, x + w / 2, g + 1, z + d - 1, x + w / 2, g + 2, z + d - 1, CityBuilder.AIR);
        Districts.box(b, x + w / 2, g + 1, z, x + w / 2, g + 2, z, CityBuilder.AIR);
        b.set(x + w / 2, g + 3, z + d, mc("lantern"));
        // lights inside
        for (int lx = x + 4; lx < x + w - 3; lx += 6) {
            b.set(lx, g + 4, z + d / 2, mc("lantern"));
            b.set(lx, g + 8, z + d / 2, mc("lantern"));
        }
        // the steep roof (ridge along x), snow on top, deep eaves
        int ridge = d / 2 + 1;
        for (int k = 0; k <= ridge; k++) {
            int y = g + 10 + k;
            for (int rx = x - 1; rx <= x + w; rx++) {
                b.set(rx, y, z - 1 + k, mc("snow_block"));
                b.set(rx, y, z + d - k, mc("snow_block"));
                b.set(rx, y - 1, z - 1 + k, mc("dark_oak_planks"));
                b.set(rx, y - 1, z + d - k, mc("dark_oak_planks"));
            }
            for (int gz = z + k; gz <= z + d - 1 - k; gz++) {
                b.set(x, y - 1, gz, mc(wood));
                b.set(x + w - 1, y - 1, gz, mc(wood));
            }
        }
        // a chimney with a little smoke
        Districts.box(b, x + 3, g + 10, z + 3, x + 4, g + 10 + ridge + 2, z + 4, mc("bricks"));
        b.set(x + 3, g + 11 + ridge + 2, z + 3, mc("campfire"));
    }

    /** The plaza: cobbles, a huge tree with lights and a star, benches, lamp posts. */
    static void plaza(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -26; dx <= 26; dx++) for (int dz = -20; dz <= 20; dz++) b.set(cx + dx, g, cz + dz, mc((dx + dz) % 3 == 0 ? "polished_andesite" : "stone_bricks"));
        // the big tree
        int h = 26;
        for (int y = 1; y <= h; y++) b.set(cx, g + y, cz, mc("spruce_log"));
        String[] baubles = {"red_concrete", "yellow_concrete", "light_blue_concrete", "magenta_concrete", "lime_concrete"};
        for (int y = 3; y <= h; y++) {
            int rr = Math.max(0, (h + 1 - y) / 2);
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) {
                if (dx * dx + dz * dz > rr * rr + 1) continue;
                boolean rim = dx * dx + dz * dz > (rr - 1) * (rr - 1);
                String what = rim && ((dx * 7 + dz * 3 + y) % 5 == 0) ? baubles[Math.floorMod(dx + dz + y, baubles.length)] : rim && (dx + dz + y) % 4 == 0 ? "glowstone" : "spruce_leaves";
                b.set(cx + dx, g + y, cz + dz, what.equals("spruce_leaves") ? CityBuilder.leaves("spruce_leaves") : mc(what));
            }
        }
        Districts.box(b, cx, g + h + 1, cz, cx, g + h + 2, cz, mc("gold_block"));
        b.set(cx, g + h + 3, cz, mc("glowstone"));
        // presents under it
        String[] wrap = {"red_wool", "lime_wool", "light_blue_wool", "pink_wool"};
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            b.set(cx + (int) Math.round(Math.cos(a) * 3), g + 1, cz + (int) Math.round(Math.sin(a) * 3), mc(wrap[k % wrap.length]));
        }
        // lamp posts and benches round the edge
        for (int dx = -24; dx <= 24; dx += 12)
            for (int dz : new int[]{-18, 18}) {
                for (int y = 1; y <= 4; y++) b.set(cx + dx, g + y, cz + dz, mc("dark_oak_fence"));
                b.set(cx + dx, g + 5, cz + dz, mc("lantern"));
                b.set(cx + dx + 3, g + 1, cz + dz, mc("spruce_stairs"));
            }
        Districts.sign(b, "SNOWPEAK", cx, g + 14, cz - 21, Direction.SOUTH, 1, mc("white_concrete"));
    }

    /** The grand lodge: twice a chalet's size, with a big glass front looking at the mountain and a balcony. */
    static void lodge(BuildQueue.Builder b, int x, int z, int g) {
        chalet(b, x, z, g, 46, 24, 7);
        for (int wx = x + 4; wx < x + 42; wx++) Districts.box(b, wx, g + 3, z, wx, g + 8, z, mc(wx % 4 == 0 ? "stripped_dark_oak_log" : "orange_stained_glass"));
        for (int wx = x; wx < x + 46; wx++) {
            b.set(wx, g + 5, z - 1, mc("spruce_slab"));
            b.set(wx, g + 6, z - 2, mc("spruce_fence"));
        }
        Districts.sign(b, "LODGE", x + 23, g + 26, z + 24, Direction.SOUTH, 1, mc("ochre_froglight"));
    }

    /** The ice rink: packed ice in a fence, lights on posts round it. */
    static void rink(BuildQueue.Builder b, int x, int z, int g) {
        int w = 60, d = 30;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dz == 0 || dx == w - 1 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc(edge ? "spruce_planks" : "packed_ice"));
            if (edge) b.set(x + dx, g + 1, z + dz, mc("spruce_fence"));
        }
        for (int dx = 0; dx < w; dx += 10) for (int dz : new int[]{0, d - 1}) {
            for (int y = 2; y <= 4; y++) b.set(x + dx, g + y, z + dz, mc("spruce_fence"));
            b.set(x + dx, g + 5, z + dz, mc("sea_lantern"));
        }
        b.set(x + w / 2, g + 1, z, CityBuilder.AIR);
    }

    /** The hot springs: a natural stone pool of warm water, lanterns round it, steam from the vents. */
    static void springs(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -14; dx <= 14; dx++) for (int dz = -10; dz <= 10; dz++) {
            double e = (dx * dx) / 196.0 + (dz * dz) / 100.0;
            if (e > 1) continue;
            if (e > 0.75) {
                b.set(cx + dx, g, cz + dz, mc("mossy_cobblestone"));
                b.set(cx + dx, g + 1, cz + dz, mc(e > 0.88 ? "cobblestone_wall" : "mossy_cobblestone"));
            } else {
                b.set(cx + dx, g - 1, cz + dz, mc("stone"));
                b.set(cx + dx, g, cz + dz, mc("water"));
                b.set(cx + dx, g + 1, cz + dz, mc("water"));
                if ((dx * 5 + dz * 3) % 23 == 0) b.set(cx + dx, g - 1, cz + dz, mc("magma_block"));
            }
        }
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5;
            int x = cx + (int) Math.round(Math.cos(a) * 16), z = cz + (int) Math.round(Math.sin(a) * 12);
            b.set(x, g + 1, z, mc("stone_brick_wall"));
            b.set(x, g + 2, z, mc("lantern"));
        }
        Districts.sign(b, "HOT SPRINGS", cx, g + 9, cz - 13, Direction.SOUTH, 1, mc("ochre_froglight"));
    }

    /** Strings of lights across the lanes (posts, a line of glowing bulbs in four colours). */
    static void lights(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] bulbs = {"red_stained_glass", "lime_stained_glass", "yellow_stained_glass", "light_blue_stained_glass"};
        for (int lz : new int[]{252, 312}) {
            for (int lx = 10; lx < W - 10; lx++) {
                int sag = (int) Math.round(2 * Math.sin(Math.PI * ((lx - 10) % 40) / 40.0));
                int y = g + 9 - sag;
                b.set(x0 + lx, y, z0 + lz, mc(lx % 4 == 0 ? "glowstone" : "black_wool"));
                if (lx % 4 == 2) b.set(x0 + lx, y - 1, z0 + lz, mc(bulbs[(lx / 4) % 4]));
                if ((lx - 10) % 40 == 0) for (int yy = g + 1; yy <= g + 9; yy++) b.set(x0 + lx, yy, z0 + lz, mc("dark_oak_fence"));
            }
        }
    }

    /** The chairlift: towers from the village up the mountain's side, a cable each way, chairs hanging off it, a hut at the top. */
    static void chairlift(BuildQueue.Builder b, int x0, int z0, int g) {
        int sx = PEAK_X - 40, sz = 212, ex = PEAK_X - 12, ez = PEAK_Z + 18;
        int hEnd = mountain(ex, ez);
        double len = Math.hypot(ex - sx, ez - sz);
        int towers = 6;
        int[] tx = new int[towers + 1], tz = new int[towers + 1], ty = new int[towers + 1];
        for (int i = 0; i <= towers; i++) {
            double t = i / (double) towers;
            tx[i] = (int) Math.round(sx + (ex - sx) * t);
            tz[i] = (int) Math.round(sz + (ez - sz) * t);
            int ground = mountain(tx[i], tz[i]);
            ty[i] = g + ground + 11;
            for (int y = g + ground + 1; y < ty[i]; y++) {
                b.set(x0 + tx[i], y, z0 + tz[i], mc("iron_block"));
            }
            for (int dx = -3; dx <= 3; dx++) b.set(x0 + tx[i] + dx, ty[i], z0 + tz[i], mc("iron_block"));
        }
        // the cables (each side of the towers) and the chairs
        for (int side : new int[]{-3, 3}) {
            for (int i = 0; i < towers; i++) {
                int steps = (int) Math.ceil(Math.hypot(tx[i + 1] - tx[i], tz[i + 1] - tz[i]) * 1.5);
                for (int s = 0; s <= steps; s++) {
                    double t = s / (double) steps;
                    double sag = Math.sin(Math.PI * t) * 1.5;
                    int x = (int) Math.round(tx[i] + (tx[i + 1] - tx[i]) * t) + side, z = (int) Math.round(tz[i] + (tz[i + 1] - tz[i]) * t);
                    int y = (int) Math.round(ty[i] + (ty[i + 1] - ty[i]) * t - sag);
                    b.set(x0 + x, y, z0 + z, mc("iron_chain"));
                    if (s % 9 == 4) {
                        liftChairs++;
                        b.set(x0 + x, y - 1, z0 + z, mc("iron_chain"));
                        b.set(x0 + x, y - 2, z0 + z, mc("iron_chain"));
                        b.set(x0 + x, y - 3, z0 + z, mc(side < 0 ? "red_concrete" : "blue_concrete"));
                        b.set(x0 + x, y - 3, z0 + z + 1, mc(side < 0 ? "red_concrete" : "blue_concrete"));
                    }
                }
            }
        }
        // the hut at the top: a lookout with big windows, a bench out front
        int hx = ex - 6, hz = ez - 14, hy = g + hEnd;
        Districts.box(b, x0 + hx, hy, z0 + hz, x0 + hx + 12, hy, z0 + hz + 10, mc("spruce_planks"));
        Districts.walls(b, x0 + hx, hy + 1, z0 + hz, x0 + hx + 12, hy + 4, z0 + hz + 10, mc("spruce_planks"));
        for (int wx = hx + 2; wx <= hx + 10; wx += 2) Districts.box(b, x0 + wx, hy + 2, z0 + hz + 10, x0 + wx, hy + 3, z0 + hz + 10, mc("glass_pane"));
        Districts.box(b, x0 + hx - 1, hy + 5, z0 + hz - 1, x0 + hx + 13, hy + 5, z0 + hz + 11, mc("snow_block"));
        b.set(x0 + hx + 6, hy + 4, z0 + hz + 5, mc("lantern"));
        // the bottom station in the village
        Districts.box(b, x0 + sx - 5, g + 1, z0 + sz - 2, x0 + sx + 5, g + 1, z0 + sz + 6, mc("spruce_planks"));
        for (int dx : new int[]{-5, 5}) for (int y = g + 2; y <= g + 10; y++) b.set(x0 + sx + dx, y, z0 + sz + 6, mc("stripped_dark_oak_log"));
        Districts.box(b, x0 + sx - 6, g + 11, z0 + sz - 3, x0 + sx + 6, g + 11, z0 + sz + 7, mc("dark_oak_planks"));
        Districts.box(b, x0 + sx - 6, g + 12, z0 + sz - 3, x0 + sx + 6, g + 12, z0 + sz + 7, mc("snow_block"));
    }
}
