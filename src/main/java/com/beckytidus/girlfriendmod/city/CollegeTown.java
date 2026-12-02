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
 * Oakridge: a college town. The university's quad (a big lawn crossed by paths, old oaks) ringed by red-brick halls with
 * white columns and green copper roofs, the clock tower at its head, the domed library facing it; dorms behind; the
 * football stadium (a bowl with the field striped and the end zones in colour); and the town's main street of coffee
 * shops, the bookstore, a pizza place and a record shop, with bikes outside. From the corner: x east, z south.
 */
public final class CollegeTown {
    public static final int W = 520, D = 420, QX = 160, QZ = 120, QW = 200, QD = 160, MAIN_Z = 380;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int halls, dorms, shops, oaks, bikes, columns;

    private CollegeTown() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        halls = dorms = shops = oaks = bikes = columns = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("grass_block"));
        steps.add(b -> quad(b, x0, z0, g));
        // the halls round the quad: three down each side
        for (int k = 0; k < 3; k++) {
            int kk = k;
            steps.add(b -> hall(b, x0 + QX - 44, z0 + QZ + 6 + kk * 52, g, true));
            steps.add(b -> hall(b, x0 + QX + QW + 6, z0 + QZ + 6 + kk * 52, g, false));
        }
        steps.add(b -> clockTower(b, x0 + QX + QW / 2, z0 + QZ - 22, g));
        steps.add(b -> library(b, x0 + QX + QW / 2, z0 + QZ + QD + 26, g));
        steps.add(b -> dorms(b, x0, z0, g));
        steps.add(b -> stadium(b, x0 + 470, z0 + 150, g));
        steps.add(b -> mainStreet(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Districts.save(level, "oakridge", new BlockPos(x0 + QX + QW / 2, g + 1, z0 + MAIN_Z - 6), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The quad: lawn, two paths crossing it corner to corner and one down the middle, old oaks, benches, lamp posts. */
    static void quad(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = QX; lx < QX + QW; lx++)
            for (int lz = QZ; lz < QZ + QD; lz++) {
                double u = (lx - QX) / (double) QW, v = (lz - QZ) / (double) QD;
                boolean path = Math.abs(u - v) * QD < 2.2 || Math.abs(u + v - 1) * QD < 2.2 || Math.abs(lx - (QX + QW / 2)) < 3;
                b.set(x0 + lx, g, z0 + lz, mc(path ? "bricks" : "grass_block"));
            }
        Random r = new Random(4);
        for (int k = 0; k < 24; k++) {
            int lx = QX + 10 + r.nextInt(QW - 20), lz = QZ + 10 + r.nextInt(QD - 20);
            double u = (lx - QX) / (double) QW, v = (lz - QZ) / (double) QD;
            if (Math.abs(u - v) * QD < 10 || Math.abs(u + v - 1) * QD < 10 || Math.abs(lx - (QX + QW / 2)) < 12) continue;
            CityBuilder.tree(b, x0 + lx, z0 + lz, g, "dark_oak", 7 + r.nextInt(3));
            oaks++;
        }
        for (int lz = QZ + 8; lz < QZ + QD; lz += 16) {
            for (int s : new int[]{-5, 5}) {
                b.set(x0 + QX + QW / 2 + s, g + 1, z0 + lz, mc("spruce_stairs[facing=" + (s < 0 ? "east" : "west") + "]"));
                for (int y = g + 1; y <= g + 4; y++) b.set(x0 + QX + QW / 2 + s, y, z0 + lz + 8, mc(y == g + 4 ? "lantern" : "dark_oak_fence"));
            }
        }
    }

    /** A hall: red brick, three storeys, white columns across a porch facing the quad, a green copper roof, a name. */
    static void hall(BuildQueue.Builder b, int x, int z, int g, boolean west) {
        String[] names = {"SCIENCE", "HISTORY", "ARTS", "MUSIC", "LAW", "MATH"};
        int w = 38, d = 44, h = 13;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                b.set(x + dx, g, z + dz, mc("polished_andesite"));
                for (int y = g + 1; y <= g + h && edge; y++) {
                    int c = dx == 0 || dx == w - 1 ? dz : dx;
                    boolean win = (y - g) % 4 != 0 && (y - g) % 4 != 1 && c % 4 == 2;
                    b.set(x + dx, y, z + dz, win ? mc("glass_pane") : (y - g) % 4 == 0 ? mc("smooth_quartz") : mc("bricks"));
                }
                int k = Math.min(dz, d - 1 - dz);
                b.set(x + dx, g + h + 1 + k / 3, z + dz, mc("oxidized_cut_copper"));
            }
        // the porch: columns along the quad side, a pediment above, steps up
        int fx = west ? x + w : x - 1, dir = west ? 1 : -1;
        for (int dz = 6; dz < d - 6; dz++) {
            for (int t = 0; t < 5; t++) b.set(fx + dir * t, g + 10, z + dz, mc("smooth_quartz"));
            b.set(fx + dir * 5, g, z + dz, mc("smooth_quartz_slab[type=double]"));
            if ((dz - 6) % 5 == 0) {
                for (int y = g + 1; y <= g + 9; y++) b.set(fx + dir * 4, y, z + dz, mc("quartz_pillar"));
                columns++;
            }
            int top = g + 11 + (int) Math.round(5 * (1 - Math.abs(dz - d / 2.0) / (d / 2.0 - 6)));
            for (int y = g + 11; y <= top; y++) b.set(fx + dir * 4, y, z + dz, mc("smooth_quartz"));
        }
        for (int y = g + 1; y <= g + 4; y++) for (int dz = d / 2 - 1; dz <= d / 2 + 1; dz++) b.set(west ? x + w - 1 : x, y, z + dz, CityBuilder.AIR);
        Districts.sign(b, names[halls % names.length], z + d / 2, g + 15, fx + dir * 5, west ? Direction.EAST : Direction.WEST, 1, mc("black_concrete"));
        halls++;
    }

    /** The clock tower at the head of the quad: brick, a clock face on each side, a copper spire. */
    static void clockTower(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int y = g + 1; y <= g + 44; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
            if (Math.abs(dx) == 5 || Math.abs(dz) == 5) b.set(cx + dx, y, cz + dz, mc(y > g + 36 && Math.abs(dx) < 4 && Math.abs(dz) < 4 ? "air" : (y - g) % 8 == 0 ? "smooth_quartz" : "bricks"));
        for (int[] f : new int[][]{{0, 6, 0}, {0, -6, 0}, {6, 0, 1}, {-6, 0, 1}})
            for (int a = -3; a <= 3; a++) for (int c = -3; c <= 3; c++) {
                double rr = Math.hypot(a, c);
                if (rr > 3.4) continue;
                BlockState st = mc(rr < 0.6 || (c == 0 && a > 0 && a < 3) || (a == 0 && c > 0) ? "black_concrete" : "white_concrete");
                if (f[2] == 0) b.set(cx + a, g + 30 + c, cz + f[1], st);
                else b.set(cx + f[0], g + 30 + c, cz + a, st);
            }
        b.set(cx, g + 38, cz, mc("bell[attachment=ceiling]"));
        for (int k = 0; k <= 14; k++) {
            int rr = 5 - k / 3;
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) if (Math.abs(dx) == rr || Math.abs(dz) == rr) b.set(cx + dx, g + 45 + k, cz + dz, mc("oxidized_cut_copper"));
        }
        b.set(cx, g + 60, cz, mc("gold_block"));
    }

    /** The library: a wide classical front with a row of columns, a big dome over the reading room, shelves inside. */
    static void library(BuildQueue.Builder b, int cx, int cz, int g) {
        int hw = 34, d = 40;
        for (int dx = -hw; dx <= hw; dx++)
            for (int dz = 0; dz < d; dz++) {
                boolean edge = Math.abs(dx) == hw || dz == 0 || dz == d - 1;
                b.set(cx + dx, g, cz + dz, mc("polished_andesite"));
                for (int y = g + 1; y <= g + 14 && edge; y++) b.set(cx + dx, y, cz + dz, (y - g) % 5 == 2 && Math.floorMod(dx, 4) == 0 && dz != 0 ? mc("glass_pane") : mc("smooth_sandstone"));
                b.set(cx + dx, g + 15, cz + dz, mc("smooth_sandstone"));
                if (!edge && Math.floorMod(dz, 5) == 2 && Math.abs(dx) > 4) for (int y = g + 1; y <= g + 4; y++) b.set(cx + dx, y, cz + dz, mc("bookshelf"));
            }
        for (int dx = -hw + 4; dx <= hw - 4; dx += 6) {
            for (int y = g + 1; y <= g + 13; y++) b.set(cx + dx, y, cz - 3, mc("quartz_pillar"));
            columns++;
        }
        for (int dx = -hw + 2; dx <= hw - 2; dx++) for (int dz = -4; dz <= -1; dz++) b.set(cx + dx, g + 14, cz + dz, mc("smooth_quartz"));
        for (int dx = -2; dx <= 2; dx++) for (int y = g + 1; y <= g + 5; y++) b.set(cx + dx, y, cz, CityBuilder.AIR);
        LosAngeles.dome(b, cx, g + 15, cz + d / 2, 14, "oxidized_cut_copper", "smooth_sandstone");
        Districts.sign(b, "LIBRARY", cx, g + 12, cz - 4, Direction.NORTH, 1, mc("black_concrete"));
    }

    /** The dorms: tall brick blocks in a row behind the halls, windows in a grid, bikes in racks out front. */
    static void dorms(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] walls = {"bricks", "red_terracotta", "brown_terracotta", "bricks"};
        for (int k = 0; k < 4; k++) {
            int x = x0 + 20, z = z0 + 30 + k * 80;
            if (z - z0 > MAIN_Z - 60) break;
            LaLandmarks.box(b, x, z, 60, 26, g, 6, mc(walls[k]), mc("glass"), 1);
            for (int t = 0; t < 8; t++) {
                b.set(x + 6 + t * 3, g + 1, z + 28, mc("iron_bars"));
                bikes++;
            }
            dorms++;
        }
    }

    /** The stadium: a bowl of stands round the field, the field striped every ten, the end zones in the school's colour. */
    static void stadium(BuildQueue.Builder b, int cx, int cz, int g) {
        int fw = 26, fl = 60;
        for (int dx = -48; dx <= 48; dx++)
            for (int dz = -90; dz <= 90; dz++) {
                double rr = Math.hypot(dx / 48.0, dz / 90.0);
                if (rr > 1) continue;
                int x = cx + dx, z = cz + dz;
                if (Math.abs(dx) <= fw && Math.abs(dz) <= fl) {
                    boolean endZone = Math.abs(dz) > fl - 10;
                    boolean line = !endZone && Math.floorMod(dz + fl, 10) == 0;
                    b.set(x, g, z, mc(endZone ? "red_concrete" : line ? "white_concrete" : Math.floorMod(dz, 20) < 10 ? "grass_block" : "moss_block"));
                    continue;
                }
                if (rr > 0.62) {
                    int tier = (int) ((rr - 0.62) * 50);
                    for (int y = g + 1; y <= g + tier; y++) b.set(x, y, z, mc(y == g + tier ? (Math.floorMod(dx + dz, 4) == 0 ? "white_concrete" : "red_concrete") : "light_gray_concrete"));
                } else b.set(x, g, z, mc("red_sand"));
            }
        for (int[] t : new int[][]{{-44, -40}, {44, -40}, {-44, 40}, {44, 40}}) {
            for (int y = g + 1; y <= g + 26; y++) b.set(cx + t[0], y, cz + t[1], mc("iron_bars"));
            for (int k = -2; k <= 2; k++) b.set(cx + t[0], g + 27, cz + t[1] + k, mc("sea_lantern"));
        }
    }

    /** Main street: a row of little shops on each side (coffee, books, pizza, records...), lamps, bikes. */
    static void mainStreet(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 0; lx < W; lx++) for (int dz = -6; dz <= 6; dz++)
            b.set(x0 + lx, g, z0 + MAIN_Z + dz, mc(Math.abs(dz) > 4 ? "smooth_stone" : dz == 0 && lx % 6 < 3 ? "yellow_concrete" : "black_concrete"));
        String[] names = {"COFFEE", "BOOKS", "PIZZA", "RECORDS", "BAGELS", "TEA", "GAMES", "TACOS", "BIKES", "DINER"};
        String[] awnings = {"green", "red", "orange", "blue", "brown", "purple"};
        Random r = new Random(6);
        int k = 0;
        for (int lx = 20; lx + 18 < W - 10; lx += 24) {
            boolean north = k % 2 == 0;
            int z = north ? MAIN_Z - 7 - 16 : MAIN_Z + 8;
            if (z + 16 > D - 2) {
                k++;
                continue;
            }
            CityBuilder.shop(b, x0 + lx, z0 + z, 20, 16, g, 2, mc(awnings[k % awnings.length] + "_wool"), r);
            Districts.sign(b, names[k % names.length], x0 + lx + 10, g + 10, z0 + (north ? z + 16 : z - 1), north ? Direction.SOUTH : Direction.NORTH, 1, mc("white_concrete"));
            shops++;
            k++;
        }
        for (int lx = 10; lx < W - 10; lx += 20) for (int s : new int[]{-6, 6}) for (int y = g + 1; y <= g + 5; y++) b.set(x0 + lx, y, z0 + MAIN_Z + s, mc(y == g + 5 ? "lantern" : "black_concrete_powder"));
    }
}
