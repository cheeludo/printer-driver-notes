package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Crestview Estates: mansions on a hill behind a gate. Three terraces climb the hill to the north (retaining walls of
 * stone, hedges along the top), a drive up the middle with ramps between them, and two great houses on each, every one
 * different: a modern glass villa with an infinity pool, a Mediterranean villa round a courtyard, a white-columned
 * colonial manor with a fountain in its turning circle, a stone chateau with round turrets and a formal garden, a
 * Tudor manor of white plaster and dark beams, and a contemporary house of wood and glass with a roof garden. At the
 * bottom, the gate: stone pillars, iron gates, the guardhouse and the name.
 * <p>
 * From the corner (x east, z south): terraces z 0..99 (top, +16), 100..199 (+8), 200..D (ground); the drive x 202..217.
 */
public final class Estates {
    public static final int W = 420, D = 300, DRIVE_X0 = 202, DRIVE_X1 = 217;
    public static final int[] TERRACE_Z = {0, 100, 200}, TERRACE_UP = {16, 8, 0};
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int mansions, pools, cars;

    private Estates() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** How high the ground is (above the base) at a spot on the estate. */
    public static int up(int lz) {
        return lz < 100 ? 16 : lz < 200 ? 8 : 0;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        mansions = pools = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("grass_block"));
        for (int sx = 0; sx < W; sx += 30) {
            int a = sx;
            steps.add(b -> terraces(b, x0, z0, g, a, Math.min(W, a + 30)));
        }
        steps.add(b -> drive(b, x0, z0, g));
        steps.add(b -> gate(b, x0, z0, g));
        // the six houses: (lot corner x, z, terrace), west and east of the drive on each terrace
        int[][] lots = {{14, 10, 0}, {226, 10, 0}, {14, 110, 1}, {226, 110, 1}, {14, 212, 2}, {226, 212, 2}};
        for (int i = 0; i < lots.length; i++) {
            int[] l = lots[i];
            int kind = i, lx = x0 + l[0], lz = z0 + l[1], y = g + TERRACE_UP[l[2]];
            steps.add(b -> {
                switch (kind) {
                    case 0 -> modernVilla(b, lx, lz, y);
                    case 1 -> chateau(b, lx, lz, y);
                    case 2 -> mediterranean(b, lx, lz, y);
                    case 3 -> contemporary(b, lx, lz, y);
                    case 4 -> colonial(b, lx, lz, y);
                    default -> tudor(b, lx, lz, y);
                }
                mansions++;
            });
        }
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            // a fine car or two on each drive
            Random r = new Random(x0 * 31L + z0);
            cars = 0;
            int[][] spots = {{150, 70, 0}, {380, 70, 0}, {150, 170, 1}, {380, 170, 1}, {150, 272, 2}, {380, 272, 2}};
            for (int[] s : spots) {
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(r.nextBoolean() ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
                car.snapTo(x0 + s[0] + 0.5, g + TERRACE_UP[s[2]] + 1, z0 + s[1] + 0.5, 90, 0);
                car.setColor(new DyeColor[]{DyeColor.BLACK, DyeColor.WHITE, DyeColor.RED, DyeColor.GRAY}[r.nextInt(4)]);
                if (level.addFreshEntity(car)) cars++;
            }
            Districts.save(level, "estates", new BlockPos(x0 + 210, g + 1, z0 + D - 4), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The hill: each terrace filled up to its level, lawn on top, a retaining wall on its south face with a hedge above. */
    static void terraces(BuildQueue.Builder b, int x0, int z0, int g, int a, int e) {
        for (int x = x0 + a; x < x0 + e; x++)
            for (int z = z0; z < z0 + D; z++) {
                int lz = z - z0, u = up(lz);
                for (int y = g + 1; y <= g + u; y++) b.set(x, y, z, mc(y == g + u ? "grass_block" : (y < g + u - 3 ? "stone" : "dirt")));
                boolean face = (lz == 99 || lz == 199) && u > 0;
                if (face) {
                    for (int y = g + 1; y <= g + u; y++) b.set(x, y, z, mc((x + y) % 4 == 0 ? "mossy_stone_bricks" : "stone_bricks"));
                    b.set(x, g + u + 1, z, CityBuilder.leaves("oak_leaves"));
                }
            }
    }

    /** The drive up the middle, ramps between the terraces, lamps either side. */
    static void drive(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int z = z0; z < z0 + D; z++) {
            int lz = z - z0;
            // ramps: up 8 over the 32 blocks south of each wall
            int y;
            if (lz >= 200 && lz < 232) y = g + (int) Math.round(8 * (232 - lz) / 32.0);
            else if (lz >= 100 && lz < 132) y = g + 8 + (int) Math.round(8 * (132 - lz) / 32.0);
            else y = g + up(lz);
            for (int x = x0 + DRIVE_X0; x <= x0 + DRIVE_X1; x++) {
                for (int yy = g + 1; yy <= g + 20; yy++) if (yy > y) b.set(x, yy, z, CityBuilder.AIR);
                for (int yy = g + 1; yy < y; yy++) b.set(x, yy, z, mc("stone"));
                boolean edge = x == x0 + DRIVE_X0 || x == x0 + DRIVE_X1;
                b.set(x, y, z, mc(edge ? "polished_andesite" : (x + lz) % 7 == 0 ? "gray_concrete" : "smooth_stone"));
            }
            if (lz % 14 == 0) for (int x : new int[]{x0 + DRIVE_X0 - 1, x0 + DRIVE_X1 + 1}) {
                for (int yy = y + 1; yy <= y + 3; yy++) b.set(x, yy, z, mc("black_concrete"));
                b.set(x, y + 4, z, mc("lantern"));
            }
            if (lz % 14 == 7) for (int x : new int[]{x0 + DRIVE_X0 - 2, x0 + DRIVE_X1 + 2}) CityBuilder.tree(b, x, z, y, "birch", 6);
        }
        // a branch along each terrace to the houses
        for (int[] t : new int[][]{{80, 16}, {180, 8}, {278, 0}})
            for (int x = x0 + 10; x < x0 + W - 10; x++) {
                if (x >= x0 + DRIVE_X0 && x <= x0 + DRIVE_X1) continue;
                for (int dz = -3; dz <= 3; dz++) b.set(x, g + t[1], z0 + t[0] + dz, mc(Math.abs(dz) == 3 ? "polished_andesite" : "smooth_stone"));
            }
    }

    /** The gate at the bottom: stone pillars with lanterns, iron gates standing open, the guardhouse, the name. */
    static void gate(BuildQueue.Builder b, int x0, int z0, int g) {
        int z = z0 + D - 6;
        for (int px : new int[]{x0 + DRIVE_X0 - 3, x0 + DRIVE_X1 + 3}) {
            Districts.box(b, px - 1, g + 1, z - 1, px + 1, g + 6, z + 1, mc("stone_bricks"));
            b.set(px, g + 7, z, mc("stone_brick_wall"));
            b.set(px, g + 8, z, mc("lantern"));
        }
        for (int x = x0 + 4; x < x0 + DRIVE_X0 - 4; x++) {
            b.set(x, g + 1, z, mc("stone_bricks"));
            b.set(x, g + 2, z, mc("iron_bars"));
            b.set(x, g + 3, z, mc("iron_bars"));
        }
        for (int x = x0 + DRIVE_X1 + 5; x < x0 + W - 4; x++) {
            b.set(x, g + 1, z, mc("stone_bricks"));
            b.set(x, g + 2, z, mc("iron_bars"));
            b.set(x, g + 3, z, mc("iron_bars"));
        }
        // the open gates, swung back against the wall
        for (int k = 0; k < 7; k++) for (int y = g + 1; y <= g + 4; y++) {
            b.set(x0 + DRIVE_X0 - 4 - k, y, z - 1, mc("iron_bars"));
            b.set(x0 + DRIVE_X1 + 4 + k, y, z - 1, mc("iron_bars"));
        }
        // the guardhouse
        int hx = x0 + DRIVE_X1 + 8, hz = z0 + D - 14;
        for (int dx = 0; dx < 9; dx++) for (int dz = 0; dz < 8; dz++) {
            boolean edge = dx == 0 || dx == 8 || dz == 0 || dz == 7;
            for (int y = g + 1; y <= g + 4; y++) b.set(hx + dx, y, hz + dz, edge ? mc(y == g + 2 || y == g + 3 ? "glass" : "white_concrete") : CityBuilder.AIR);
            b.set(hx + dx, g + 5, hz + dz, mc("dark_oak_slab"));
        }
        b.set(hx, g + 1, hz + 3, CityBuilder.AIR);
        b.set(hx, g + 2, hz + 3, CityBuilder.AIR);
        // the name on a low stone wall by the gate
        for (int x = x0 + 92; x <= x0 + 196; x++) for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z + 4, mc(y == g + 8 ? "stone_brick_slab" : "stone_bricks"));
        Districts.sign(b, "CRESTVIEW ESTATES", x0 + 144, g + 7, z + 5, Direction.SOUTH, 1, mc("gold_block"));
    }

    // ---------------------------------------------------------------- shared bits

    /** A storey's walls round a box: windows in bands, a floor under it, an open middle. */
    static void storey(BuildQueue.Builder b, int x, int z, int y, int w, int d, int h, BlockState wall, BlockState win, BlockState floor, int every) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, y, z + dz, floor);
            for (int k = 1; k < h; k++) {
                boolean window = edge && k >= 2 && k <= h - 2 && ((dz == 0 || dz == d - 1) ? dx % every != 0 : dz % every != 0) && !((dx == 0 || dx == w - 1) && (dz == 0 || dz == d - 1));
                b.set(x + dx, y + k, z + dz, edge ? (window ? win : wall) : CityBuilder.AIR);
            }
        }
    }

    /** A gable roof along x (sloping down to the north and south), with the ends filled. */
    static void gable(BuildQueue.Builder b, int x, int z, int y, int w, int d, String stairs, BlockState end) {
        for (int k = 0; k <= d / 2; k++) for (int dx = -1; dx <= w; dx++) {
            b.set(x + dx, y + k, z - 1 + k, mc(stairs + "[facing=south]"));
            b.set(x + dx, y + k, z + d - k, mc(stairs + "[facing=north]"));
        }
        for (int k = 0; k < d / 2; k++) for (int dz = k; dz < d - k; dz++) {
            b.set(x, y + k, z + dz, end);
            b.set(x + w - 1, y + k, z + dz, end);
        }
    }

    /** A hip roof (sloping on all four sides). */
    static void hip(BuildQueue.Builder b, int x, int z, int y, int w, int d, BlockState st) {
        for (int k = 0; k <= Math.min(w, d) / 2; k++)
            for (int dx = k - 1; dx <= w - k; dx++) for (int dz = k - 1; dz <= d - k; dz++) {
                boolean rim = dx == k - 1 || dx == w - k || dz == k - 1 || dz == d - k;
                if (rim) b.set(x + dx, y + k, z + dz, st);
            }
    }

    /** A pool: a coping edge, water two deep (cut into the ground), loungers along one side. */
    static void pool(BuildQueue.Builder b, int x, int z, int y, int w, int d, String edge) {
        for (int dx = -1; dx <= w; dx++) for (int dz = -1; dz <= d; dz++) {
            boolean rim = dx == -1 || dx == w || dz == -1 || dz == d;
            if (rim) b.set(x + dx, y, z + dz, mc(edge));
            else {
                b.set(x + dx, y - 2, z + dz, mc("light_blue_concrete"));
                b.set(x + dx, y - 1, z + dz, mc("water"));
                b.set(x + dx, y, z + dz, mc("water"));
            }
        }
        for (int dx = 1; dx < w; dx += 4) {
            b.set(x + dx, y + 1, z + d + 2, mc("white_bed[part=foot,facing=north]"));
            b.set(x + dx, y + 1, z + d + 1, mc("white_bed[part=head,facing=north]"));
        }
        pools++;
    }

    static void hedgeRow(BuildQueue.Builder b, int x0, int z0, int x1, int z1, int y) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
            b.set(x, y + 1, z, CityBuilder.leaves("oak_leaves"));
            b.set(x, y + 2, z, CityBuilder.leaves("oak_leaves"));
        }
    }

    static void cypress(BuildQueue.Builder b, int x, int z, int y) {
        for (int k = 1; k <= 9; k++) {
            b.set(x, y + k, z, CityBuilder.leaves("spruce_leaves"));
            if (k > 1 && k < 8) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + d[0], y + k, z + d[1], CityBuilder.leaves("spruce_leaves"));
        }
        b.set(x, y, z, mc("grass_block"));
    }

    /** A turning circle in front of a house: gravel round a fountain. */
    static void turningCircle(BuildQueue.Builder b, int cx, int cz, int y) {
        Shapes.disc(b, cx, y, cz, 9, mc("gravel"));
        Shapes.disc(b, cx, y, cz, 3, mc("stone_bricks"));
        Shapes.ring(b, cx, y + 1, cz, 3, mc("stone_brick_wall"));
        Shapes.disc(b, cx, y + 1, cz, 2, mc("water"));
        b.set(cx, y + 2, cz, mc("water"));
    }

    // ---------------------------------------------------------------- the six houses (lot: 180 wide, 80 deep)

    /** Modern glass villa: white boxes, floor-to-ceiling glass, a cantilevered upper floor, an infinity pool with a glass edge. */
    static void modernVilla(BuildQueue.Builder b, int x, int z, int y) {
        BlockState white = mc("white_concrete"), glass = mc("glass"), floor = mc("smooth_quartz");
        storey(b, x + 30, z + 18, y, 60, 30, 6, white, glass, floor, 6);
        storey(b, x + 18, z + 12, y + 6, 56, 26, 6, white, glass, floor, 5);
        for (int dx = 17; dx <= 74; dx++) for (int dz = 11; dz <= 38; dz++) b.set(x + dx, y + 12, z + dz, white);
        for (int dx = 30; dx < 90; dx++) for (int dz = 18; dz < 48; dz++) if (b.get(x + dx, y + 6, z + dz) == null) b.set(x + dx, y + 6, z + dz, white);
        // a glass railing on the roof terrace, a slatted wood screen
        for (int dx = 76; dx < 90; dx++) b.set(x + dx, y + 7, z + 47, mc("glass_pane"));
        for (int dz = 20; dz < 46; dz += 2) for (int k = 1; k < 6; k++) b.set(x + 29, y + k, z + dz, mc("stripped_oak_log"));
        // the infinity pool out front, long and narrow, its far edge glass
        pool(b, x + 40, z + 54, y, 60, 9, "smooth_quartz");
        for (int dx = 39; dx <= 100; dx++) b.set(x + dx, y, z + 64, mc("light_blue_stained_glass"));
        for (int dx = 110; dx < 140; dx++) for (int dz = 40; dz < 72; dz++) b.set(x + dx, y, z + dz, mc((dx + dz) % 2 == 0 ? "smooth_stone" : "polished_andesite"));
        for (int dx = 112; dx < 140; dx += 9) CityBuilder.tree(b, x + dx, z + 36, y, "birch", 5);
    }

    /** A stone chateau: three storeys of stone, a steep slate roof, round turrets with cone roofs, a formal garden. */
    static void chateau(BuildQueue.Builder b, int x, int z, int y) {
        BlockState stone = mc("stone_bricks"), win = mc("glass_pane"), floor = mc("oak_planks");
        int hx = x + 40, hz = z + 16, w = 64, d = 26;
        for (int f = 0; f < 3; f++) storey(b, hx, hz, y + f * 5, w, d, 5, stone, win, floor, 4);
        hip(b, hx, hz, y + 15, w, d, mc("deepslate_tiles"));
        for (int[] t : new int[][]{{hx, hz}, {hx + w - 1, hz}, {hx, hz + d - 1}, {hx + w - 1, hz + d - 1}}) {
            Shapes.cylinder(b, t[0], y + 1, t[1], 4, 20, stone, true);
            Shapes.cone(b, t[0], y + 21, t[1], 5, 10, mc("deepslate_tiles"), 1);
        }
        for (int dx = w / 2 - 2; dx <= w / 2 + 1; dx++) for (int k = 1; k <= 4; k++) b.set(hx + dx, y + k, hz + d - 1, k <= 3 ? CityBuilder.AIR : stone);
        // the formal garden: hedges in squares, gravel paths, a fountain
        int gx = x + 30, gz = z + 48;
        for (int dx = 0; dx < 84; dx++) b.set(gx + dx, y, gz + 12, mc("gravel"));
        for (int i = 0; i < 4; i++) {
            int sx = gx + 4 + i * 21;
            hedgeRow(b, sx, gz + 2, sx + 14, gz + 2, y);
            hedgeRow(b, sx, gz + 9, sx + 14, gz + 9, y);
            hedgeRow(b, sx, gz + 2, sx, gz + 9, y);
            hedgeRow(b, sx + 14, gz + 2, sx + 14, gz + 9, y);
            for (int dx = 2; dx < 13; dx++) for (int dz = 4; dz < 8; dz++) b.set(sx + dx, y + 1, gz + dz, mc((dx + dz) % 2 == 0 ? "red_tulip" : "white_tulip"));
        }
        turningCircle(b, x + 150, z + 30, y);
    }

    /** A Mediterranean villa: warm plaster, a terracotta roof, arches round a courtyard with a fountain, cypresses, a pool. */
    static void mediterranean(BuildQueue.Builder b, int x, int z, int y) {
        BlockState wall = mc("smooth_sandstone"), win = mc("glass_pane"), floor = mc("terracotta");
        int hx = x + 30, hz = z + 10, w = 60, d = 40;
        // a U round the courtyard (open to the south)
        storey(b, hx, hz, y, w, 12, 6, wall, win, floor, 4);
        storey(b, hx, hz, y, 14, d, 6, wall, win, floor, 4);
        storey(b, hx + w - 14, hz, y, 14, d, 6, wall, win, floor, 4);
        hip(b, hx, hz, y + 6, w, 12, mc("granite"));
        hip(b, hx, hz, y + 6, 14, d, mc("granite"));
        hip(b, hx + w - 14, hz, y + 6, 14, d, mc("granite"));
        // the arcade along the courtyard sides
        for (int dz = 12; dz < d; dz += 4) for (int xx : new int[]{hx + 14, hx + w - 15}) for (int k = 1; k <= 5; k++) b.set(xx, y + k, hz + dz, k == 5 ? wall : (k <= 3 ? mc("sandstone_wall") : wall));
        for (int dx = 14; dx < w - 14; dx++) for (int dz = 12; dz < d; dz++) b.set(hx + dx, y, hz + dz, mc((dx + dz) % 2 == 0 ? "terracotta" : "smooth_sandstone"));
        turningCircle(b, hx + w / 2, hz + 26, y);
        for (int[] c : new int[][]{{-6, 4}, {-6, 20}, {-6, 36}, {w + 5, 4}, {w + 5, 20}, {w + 5, 36}}) cypress(b, hx + c[0], hz + c[1], y);
        pool(b, x + 104, z + 30, y, 26, 12, "smooth_sandstone");
        for (int dx = 100; dx < 136; dx += 6) b.set(x + dx, y + 1, z + 26, mc("potted_red_tulip"));
    }

    /** A contemporary house: dark timber and big glass, flat roofs at two heights, a roof garden, a pool deck. */
    static void contemporary(BuildQueue.Builder b, int x, int z, int y) {
        BlockState wood = mc("spruce_planks"), dark = mc("black_concrete"), glass = mc("glass"), floor = mc("spruce_planks");
        storey(b, x + 20, z + 14, y, 46, 30, 5, wood, glass, floor, 4);
        storey(b, x + 46, z + 22, y + 5, 46, 26, 5, dark, glass, floor, 3);
        for (int dx = 45; dx <= 92; dx++) for (int dz = 21; dz <= 48; dz++) b.set(x + dx, y + 10, z + dz, dark);
        // the roof garden on the lower wing
        for (int dx = 21; dx < 45; dx++) for (int dz = 15; dz < 43; dz++) b.set(x + dx, y + 5, z + dz, mc((dx + dz) % 5 == 0 ? "moss_block" : "grass_block"));
        for (int dx = 24; dx < 44; dx += 5) b.set(x + dx, y + 6, z + 18, mc("flowering_azalea"));
        for (int dx = 20; dx <= 45; dx++) for (int dz : new int[]{14, 43}) b.set(x + dx, y + 6, z + dz, mc("glass_pane"));
        // the pool deck
        for (int dx = 98; dx < 150; dx++) for (int dz = 24; dz < 56; dz++) b.set(x + dx, y, z + dz, mc("stripped_spruce_wood"));
        pool(b, x + 104, z + 30, y, 36, 12, "stripped_spruce_wood");
    }

    /** A colonial manor: white walls, black shutters, a row of tall columns across the front, a slate roof, chimneys. */
    static void colonial(BuildQueue.Builder b, int x, int z, int y) {
        BlockState white = mc("white_concrete"), win = mc("glass_pane"), floor = mc("oak_planks");
        int hx = x + 40, hz = z + 8, w = 60, d = 28;
        storey(b, hx, hz, y, w, d, 6, white, win, floor, 4);
        storey(b, hx, hz, y + 6, w, d, 6, white, win, floor, 4);
        hip(b, hx, hz, y + 12, w, d, mc("deepslate_tiles"));
        for (int cx : new int[]{hx + 6, hx + w - 7}) for (int k = 12; k <= 22; k++) b.set(cx, y + k, hz + d / 2, mc("bricks"));
        // the portico: tall columns, a balcony on top
        for (int dx = 16; dx <= w - 17; dx++) for (int dz = d; dz <= d + 5; dz++) b.set(hx + dx, y + 12, hz + dz, white);
        for (int dx = 16; dx <= w - 17; dx += 4) for (int k = 1; k < 12; k++) b.set(hx + dx, y + k, hz + d + 5, mc("quartz_pillar"));
        for (int dx = 16; dx <= w - 17; dx++) b.set(hx + dx, y + 13, hz + d + 5, mc("quartz_slab"));
        for (int dx = w / 2 - 2; dx <= w / 2 + 1; dx++) for (int k = 1; k <= 4; k++) b.set(hx + dx, y + k, hz + d - 1, CityBuilder.AIR);
        // black shutters beside the windows
        for (int dx = 2; dx < w - 1; dx += 4) for (int f = 0; f < 2; f++) for (int k = 2; k <= 4; k++) b.set(hx + dx, y + f * 6 + k, hz + d, mc("black_concrete"));
        turningCircle(b, hx + w / 2, z + 62, y);
        for (int dx = 0; dx < 180; dx += 12) {
            b.set(x + dx, y + 1, z + 76, mc("white_concrete"));
            b.set(x + dx + 6, y + 1, z + 76, mc("white_concrete"));
        }
    }

    /** A Tudor manor: white plaster between dark oak beams, steep gables, tall brick chimneys, a rose garden. */
    static void tudor(BuildQueue.Builder b, int x, int z, int y) {
        int hx = x + 36, hz = z + 10, w = 56, d = 22;
        BlockState plaster = mc("white_terracotta"), beam = mc("dark_oak_log"), win = mc("glass_pane"), floor = mc("dark_oak_planks");
        storey(b, hx, hz, y, w, d, 5, mc("bricks"), win, floor, 4);
        storey(b, hx, hz, y + 5, w, d, 5, plaster, win, floor, 4);
        // the beams over the plaster: posts, a mid rail, crosses
        for (int dx = 0; dx < w; dx += 4) for (int k = 5; k <= 9; k++) for (int dz : new int[]{0, d - 1}) b.set(hx + dx, y + k, hz + dz, beam);
        for (int dx = 0; dx < w; dx++) for (int dz : new int[]{0, d - 1}) b.set(hx + dx, y + 5, hz + dz, beam);
        gable(b, hx, hz, y + 10, w, d, "dark_oak_stairs", plaster);
        // a cross gable over the door
        for (int k = 0; k <= 6; k++) for (int dz = d - 2; dz <= d + 4; dz++) {
            b.set(hx + w / 2 - 7 + k, y + 10 + k, hz + dz, mc("dark_oak_stairs[facing=east]"));
            b.set(hx + w / 2 + 6 - k, y + 10 + k, hz + dz, mc("dark_oak_stairs[facing=west]"));
        }
        for (int cx : new int[]{hx + 3, hx + w - 4}) for (int k = 1; k <= 22; k++) b.set(cx, y + k, hz + 2, mc("bricks"));
        for (int dx = w / 2 - 1; dx <= w / 2; dx++) for (int k = 1; k <= 3; k++) b.set(hx + dx, y + k, hz + d - 1, CityBuilder.AIR);
        // the rose garden
        for (int dx = 0; dx < 60; dx++) for (int dz = 42; dz < 62; dz++) {
            boolean path = dx % 10 < 2 || dz == 52;
            b.set(x + 40 + dx, y, z + dz, mc(path ? "gravel" : "grass_block"));
            if (!path && (dx + dz) % 2 == 0) b.set(x + 40 + dx, y + 1, z + dz, mc((dx / 10) % 2 == 0 ? "rose_bush[half=lower]" : "peony[half=lower]"));
            if (!path && (dx + dz) % 2 == 0) b.set(x + 40 + dx, y + 2, z + dz, mc((dx / 10) % 2 == 0 ? "rose_bush[half=upper]" : "peony[half=upper]"));
        }
    }
}
