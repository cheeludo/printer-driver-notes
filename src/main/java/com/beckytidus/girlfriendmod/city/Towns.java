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
 * The two countryside towns, each with a library worth a visit.
 * <ul>
 * <li>Brookfield: a classic small town round its square. Main street shops and brick apartments, the town square
 * (lawns, a fountain, the bandstand, flower beds), the town hall with its clock tower, a white church with a steeple,
 * four blocks of family houses, and the grand Brookfield Public Library: columns and steps out front, a green copper
 * dome, and inside a two-storey reading room with a gallery round it, long tables with lamps, the front desk and
 * shelves of books floor to ceiling.</li>
 * <li>Riverton: a city on a river. Office towers along the north bank, shops facing the water, the riverwalk on both
 * banks, four bridges, a riverside park with a fountain, apartment blocks and a hotel, and the Riverton Central
 * Library: a glass box on a white frame, three floors of shelves round a bright atrium, reading pods, a children's
 * corner and a cafe.</li>
 * </ul>
 */
public final class Towns {
    public static final int BW = 400, BD = 320, RW = 440, RD = 360;
    /** Brookfield's streets (their middle lines), and Riverton's, and the river (z, inside its walls). */
    static final int[] B_SX = {30, 130, 270, 370}, B_SZ = {30, 112, 208, 290};
    static final int[] R_SX = {30, 160, 280, 410}, R_SZ = {30, 110, 250, 330};
    public static final int RIVER_Z0 = 170, RIVER_Z1 = 190;
    /** Where each town's library is (corner, size), for tests. */
    public static final int[] B_LIB = {145, 40, 110, 60}, R_LIB = {176, 262, 90, 58};
    public static BlockPos lastBrookfield, lastRiverton;
    /** For tests: what the last builds put up. */
    public static int shelves, tables, lecterns, houses, shops, towers, bridges;

    private Towns() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    public static StreetTraffic.Net brookfieldNet(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int z : B_SZ) lines.add(new StreetTraffic.Line(true, o.getZ() + z, o.getX() + B_SX[0], o.getX() + B_SX[3]));
        for (int x : B_SX) lines.add(new StreetTraffic.Line(false, o.getX() + x, o.getZ() + B_SZ[0], o.getZ() + B_SZ[3]));
        return new StreetTraffic.Net("brookfield", lines, 2.5, 5, o.getY(), false);
    }

    public static StreetTraffic.Net rivertonNet(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int z : R_SZ) lines.add(new StreetTraffic.Line(true, o.getZ() + z, o.getX() + R_SX[0], o.getX() + R_SX[3]));
        for (int x : R_SX) lines.add(new StreetTraffic.Line(false, o.getX() + x, o.getZ() + R_SZ[0], o.getZ() + R_SZ[3]));
        return new StreetTraffic.Net("riverton", lines, 2.5, 5, o.getY(), true);
    }

    static Roads.Style street() {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 12;
        st.edge = mc("smooth_stone");
        return st;
    }

    // ================================================================ Brookfield

    public static void buildBrookfield(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, BW, BD);
        lastBrookfield = new BlockPos(x0, g, z0);
        shelves = tables = lecterns = houses = shops = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, BW, BD, g, 50, mc("grass_block"));
        steps.add(b -> {
            Roads.Style st = street();
            for (int z : B_SZ) Roads.lay(b, Roads.line(x0 + B_SX[0] - 5, z0 + z, x0 + B_SX[3] + 5, z0 + z, d -> g), 10, st);
            for (int x : B_SX) Roads.lay(b, Roads.line(x0 + x, z0 + B_SZ[0] - 5, x0 + x, z0 + B_SZ[3] + 5, d -> g), 10, st);
            // the ways in: from the middle of each side out to the edge (where the highways come in)
            Roads.lay(b, Roads.line(x0 + 200, z0, x0 + 200, z0 + B_SZ[0], d -> g), 10, st);
            Roads.lay(b, Roads.line(x0 + 200, z0 + B_SZ[3], x0 + 200, z0 + BD - 1, d -> g), 10, st);
            Roads.lay(b, Roads.line(x0, z0 + 160, x0 + B_SX[0], z0 + 160, d -> g), 10, st);
            Roads.lay(b, Roads.line(x0 + B_SX[3], z0 + 160, x0 + BW - 1, z0 + 160, d -> g), 10, st);
        });
        // the four corner blocks: houses facing the streets
        int[][] blocks = {{36, 36}, {276, 36}, {36, 214}, {276, 214}};
        int k = 0;
        for (int[] bl : blocks) {
            for (int i = 0; i < 4; i++) {
                int hx = x0 + bl[0] + i * 22, kk = k++;
                steps.add(b -> {
                    Suburbs.house(b, hx, z0 + bl[1], g, true, new Random(kk * 7919L + x0));
                    Suburbs.house(b, hx, z0 + bl[1] + 46, g, false, new Random(kk * 104729L + z0));
                    houses += 2;
                });
            }
        }
        steps.add(b -> square(b, x0 + 136, z0 + 118, g));
        steps.add(b -> classicLibrary(b, x0 + B_LIB[0], z0 + B_LIB[1], g, B_LIB[2], B_LIB[3]));
        steps.add(b -> townHall(b, x0 + 160, z0 + 220, g));
        steps.add(b -> church(b, x0 + 44, z0 + 126, g));
        steps.add(b -> mainStreet(b, x0 + 276, z0 + 118, g));
        steps.add(b -> {
            // a parking lot behind the church, the welcome sign by the way in from the south
            for (int x = x0 + 36; x < x0 + 124; x++) for (int z = z0 + 176; z < z0 + 202; z++)
                b.set(x, g, z, mc((x - x0) % 6 == 0 ? "white_concrete" : "gray_concrete"));
            for (int x = x0 + 216; x <= x0 + 256; x++) for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z0 + BD - 8, mc(y == g + 1 || y == g + 7 ? "dark_oak_planks" : "white_concrete"));
            Districts.sign(b, "BROOKFIELD", x0 + 236, g + 6, z0 + BD - 7, Direction.SOUTH, 1, mc("green_concrete"));
            // trees round the edge of town
            for (int x = x0 + 8; x < x0 + BW - 8; x += 14) {
                CityBuilder.tree(b, x, z0 + 10, g, (x / 14) % 3 == 0 ? "birch" : "oak", 5);
                CityBuilder.tree(b, x, z0 + BD - 16, g, (x / 14) % 3 == 1 ? "birch" : "oak", 5);
            }
        });
        steps.add(b -> StreetTraffic.hardware(b, brookfieldNet(new BlockPos(x0, g, z0))));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Districts.save(level, "brookfield", new BlockPos(x0 + 200, g + 1, z0 + 196), 180f, lastBrookfield);
            if (done != null) done.run();
        };
    }

    /** The town square: lawns crossed by paths, a fountain in the middle, the bandstand, flower beds, benches, lamps, trees. */
    static void square(BuildQueue.Builder b, int x, int z, int g) {
        int w = 128, d = 84, cx = x + w / 2, cz = z + d / 2;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            int px = x + dx, pz = z + dz;
            boolean path = Math.abs(px - cx) <= 2 || Math.abs(pz - cz) <= 2 || dx < 3 || dz < 3 || dx > w - 4 || dz > d - 4
                || Math.abs(Math.abs(px - cx) - Math.abs(pz - cz) * 1.5) < 2;
            b.set(px, g, pz, mc(path ? ((dx + dz) % 4 == 0 ? "polished_andesite" : "smooth_stone") : "grass_block"));
            boolean bed = !path && ((dx + dz) % 9 == 0) && (dx < 18 || dx > w - 18);
            if (bed) b.set(px, g + 1, pz, mc(new String[]{"red_tulip", "pink_tulip", "white_tulip", "allium", "azure_bluet"}[(dx * 3 + dz) % 5]));
        }
        // the fountain: a round basin, a column, water spilling
        Shapes.disc(b, cx, g, cz, 7, mc("polished_andesite"));
        Shapes.ring(b, cx, g + 1, cz, 7, mc("stone_brick_wall"));
        Shapes.disc(b, cx, g + 1, cz, 6, mc("water"));
        for (int y = g + 1; y <= g + 4; y++) b.set(cx, y, cz, mc("quartz_pillar"));
        b.set(cx, g + 5, cz, mc("water"));
        // the bandstand: a raised octagon, white posts, a red and white roof, in the north-west lawn
        int bx = x + 30, bz = z + 20;
        Shapes.disc(b, bx, g + 1, bz, 7, mc("smooth_quartz"));
        for (int a = 0; a < 8; a++) {
            int px = bx + (int) Math.round(Math.cos(a * Math.PI / 4) * 6), pz = bz + (int) Math.round(Math.sin(a * Math.PI / 4) * 6);
            for (int y = g + 2; y <= g + 5; y++) b.set(px, y, pz, mc("white_concrete"));
        }
        for (int k = 0; k <= 4; k++) Shapes.disc(b, bx, g + 6 + k, bz, 8 - 2 * k, mc(k % 2 == 0 ? "red_concrete" : "white_concrete"));
        b.set(bx, g + 5, bz, mc("lantern[hanging=true]"));
        // trees on the other lawns, benches and lamps along the paths
        for (int[] t : new int[][]{{w - 30, 18}, {w - 18, 30}, {28, d - 20}, {w - 28, d - 20}, {16, d - 30}}) CityBuilder.tree(b, x + t[0], z + t[1], g, "oak", 6);
        for (int dx = 10; dx < w - 6; dx += 16) {
            b.set(x + dx, g + 1, cz - 4, mc("dark_oak_stairs[facing=south]"));
            b.set(x + dx, g + 1, cz + 4, mc("dark_oak_stairs[facing=north]"));
            for (int y = g + 1; y <= g + 3; y++) b.set(x + dx + 4, y, cz + 3, mc("dark_oak_fence"));
            b.set(x + dx + 4, g + 4, cz + 3, mc("lantern"));
        }
    }

    /**
     * The grand public library (front to the south): a stone hall with six columns and steps up to the doors, a green
     * dome over the reading room; inside, the reading room two storeys high with a gallery round it on columns, bookshelves
     * round every wall on both levels and in rows along the sides, long tables with lamps down the middle, lecterns,
     * the front desk by the doors, a red carpet, chandeliers.
     */
    static void classicLibrary(BuildQueue.Builder b, int x, int z, int g, int w, int d) {
        int h = 14, fz = z + d - 1;
        BlockState wall = mc("smooth_stone"), trim = mc("quartz_block"), pillar = mc("quartz_pillar"), shelf = mc("bookshelf");
        // the hall
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            int px = x + dx, pz = z + dz;
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(px, g, pz, mc((dx + dz) % 2 == 0 ? "polished_andesite" : "smooth_stone"));
            for (int y = g + 1; y < g + h; y++) {
                if (!edge) {
                    b.set(px, y, pz, CityBuilder.AIR);
                    continue;
                }
                boolean window = (y - g) % 7 >= 2 && (y - g) % 7 <= 5 && ((dz == 0 || dz == d - 1) ? dx % 8 == 4 || dx % 8 == 5 : dz % 8 == 4 || dz % 8 == 5);
                b.set(px, y, pz, window ? mc("glass") : (dx % 8 == 0 || dz % 8 == 0) ? trim : wall);
            }
            b.set(px, g + h, pz, edge ? trim : mc((dx % 10 == 5 && dz % 10 == 5) ? "glowstone" : "smooth_stone"));
        }
        // the cornice and a parapet
        for (int dx = -1; dx <= w; dx++) {
            b.set(x + dx, g + h, z - 1, trim);
            b.set(x + dx, g + h, z + d, trim);
            b.set(x + dx, g + h + 1, z - 1, mc("quartz_slab"));
            b.set(x + dx, g + h + 1, z + d, mc("quartz_slab"));
        }
        // the portico: steps, six columns, the pediment, the doors
        int px0 = x + w / 2 - 18, px1 = x + w / 2 + 18;
        for (int s = 0; s < 3; s++) for (int dx = px0 - s; dx <= px1 + s; dx++) b.set(dx, g + 1 + 2 - s, fz + 1 + s, mc("quartz_stairs[facing=south]"));
        for (int dx = px0; dx <= px1; dx++) for (int dz = fz + 1; dz <= fz + 1; dz++) b.set(dx, g + 3, dz, trim);
        for (int c = 0; c < 6; c++) {
            int cx = px0 + 2 + c * 6;
            for (int y = g + 4; y < g + h; y++) b.set(cx, y, fz + 2, pillar);
        }
        for (int k = 0; k < 8; k++) for (int dx = px0 + k * 2; dx <= px1 - k * 2; dx++) {
            b.set(dx, g + h + k, fz + 2, trim);
            b.set(dx, g + h + k, fz + 1, trim);
        }
        for (int dx = px0; dx <= px1; dx++) b.set(dx, g + h, fz + 3, mc("quartz_slab"));
        for (int dx = x + w / 2 - 2; dx <= x + w / 2 + 1; dx++) for (int y = g + 1; y <= g + 5; y++) b.set(dx, y, fz, CityBuilder.AIR);
        Districts.sign(b, "PUBLIC LIBRARY", x + w / 2, g + h - 1, fz + 3, Direction.SOUTH, 1, mc("black_concrete"));
        // the dome over the reading room: a drum of windows, then green copper
        int cx = x + w / 2, cz = z + d / 2;
        Shapes.cylinder(b, cx, g + h + 1, cz, 13, 5, mc("quartz_block"), true);
        for (int a = 0; a < 16; a++) {
            int wx = cx + (int) Math.round(Math.cos(a * Math.PI / 8) * 13), wz = cz + (int) Math.round(Math.sin(a * Math.PI / 8) * 13);
            for (int y = g + h + 2; y <= g + h + 4; y++) b.set(wx, y, wz, mc("glass"));
        }
        Shapes.dome(b, cx, g + h + 6, cz, 14, 0.8, mc("oxidized_cut_copper"));
        for (int y = g + h + 17; y <= g + h + 19; y++) b.set(cx, y, cz, mc("gold_block"));
        // the reading room: a gallery at half height all round on columns, bookshelves round the walls on both levels
        int gy = g + 7;
        for (int dx = 1; dx < w - 1; dx++) for (int dz = 1; dz < d - 1; dz++) {
            boolean ring = dx <= 6 || dx >= w - 7 || dz <= 6 || dz >= d - 7;
            if (!ring) continue;
            b.set(x + dx, gy, z + dz, mc("dark_oak_planks"));
            boolean rail = dx == 6 || dx == w - 7 || dz == 6 || dz == d - 7;
            boolean stairGap = dz >= d - 7 && dx >= w / 2 - 22 && dx <= w / 2 - 18;
            if (rail && !(dz >= d - 7 && dx > 6 && dx < w - 7 && !stairGap && dz != d - 7)) b.set(x + dx, gy + 1, z + dz, mc("dark_oak_fence"));
            if (stairGap) b.set(x + dx, gy, z + dz, CityBuilder.AIR);
        }
        for (int dx = 6; dx < w - 6; dx += 8) for (int dz : new int[]{6, d - 7}) for (int y = g + 1; y < gy; y++) b.set(x + dx, y, z + dz, pillar);
        for (int dz = 6; dz < d - 6; dz += 8) for (int dx : new int[]{6, w - 7}) for (int y = g + 1; y < gy; y++) b.set(x + dx, y, z + dz, pillar);
        // stairs up to the gallery
        for (int s = 0; s < 6; s++) for (int dx = w / 2 - 22; dx <= w / 2 - 18; dx++) b.set(x + dx, g + 1 + s, z + d - 8 - s, mc("dark_oak_stairs[facing=north]"));
        // shelves round the walls, both levels (leaving the windows and the doors)
        for (int dx = 1; dx < w - 1; dx++) for (int dz = 1; dz < d - 1; dz++) {
            boolean wallSide = dx == 1 || dx == w - 2 || dz == 1 || dz == d - 2;
            if (!wallSide) continue;
            if (dz == d - 2 && Math.abs(dx - w / 2) < 6) continue;
            for (int y = g + 1; y < g + h - 1; y++) {
                if (y == gy) continue;
                int ox = dx == 1 ? -1 : dx == w - 2 ? 1 : 0, oz = dz == 1 ? -1 : dz == d - 2 ? 1 : 0;
                var behind = b.get(x + dx + ox, y, z + dz + oz);
                if (behind != null && behind.is(net.minecraft.world.level.block.Blocks.GLASS)) continue;
                b.set(x + dx, y, z + dz, (dx + y) % 5 == 0 ? mc("chiseled_bookshelf") : shelf);
                shelves++;
            }
        }
        // rows of shelves along the sides, under the gallery
        for (int dz = 10; dz < d - 10; dz += 5) for (int dx : new int[]{2, 3, 4, w - 5, w - 4, w - 3}) {
            for (int y = g + 1; y <= g + 4; y++) b.set(x + dx, y, z + dz, shelf);
            shelves += 4;
        }
        // long reading tables down the middle with lamps and chairs, a red carpet up the middle
        for (int dz = 12; dz < d - 14; dz += 8)
            for (int tx : new int[]{w / 2 - 14, w / 2 + 6}) {
                for (int dx = 0; dx < 9; dx++) {
                    b.set(x + tx + dx, g + 1, z + dz, mc("dark_oak_slab[type=top]"));
                    if (dx % 3 == 1) {
                        b.set(x + tx + dx, g + 1, z + dz - 1, mc("spruce_stairs[facing=south]"));
                        b.set(x + tx + dx, g + 1, z + dz + 1, mc("spruce_stairs[facing=north]"));
                    }
                }
                b.set(x + tx + 2, g + 2, z + dz, mc("lantern"));
                b.set(x + tx + 6, g + 2, z + dz, mc("lantern"));
                tables++;
            }
        for (int dz = 2; dz < d - 1; dz++) for (int dx = w / 2 - 2; dx <= w / 2 + 1; dx++) if (b.get(x + dx, g + 1, z + dz) == null || b.get(x + dx, g + 1, z + dz).isAir())
            b.set(x + dx, g + 1, z + dz, mc("red_carpet"));
        // the front desk by the doors, lecterns, chandeliers
        for (int dx = w / 2 - 8; dx <= w / 2 + 8; dx++) if (Math.abs(dx - w / 2) > 3) b.set(x + dx, g + 1, z + d - 9, mc("polished_deepslate"));
        b.set(x + w / 2 - 6, g + 2, z + d - 9, mc("lantern"));
        b.set(x + w / 2 + 6, g + 2, z + d - 9, mc("bell[attachment=floor,facing=south]"));
        for (int dx : new int[]{w / 2 - 20, w / 2 + 20}) for (int dz : new int[]{14, d - 16}) {
            b.set(x + dx, g + 1, z + dz, mc("lectern[facing=south,has_book=true]"));
            lecterns++;
        }
        for (int dz = 14; dz < d - 10; dz += 16) for (int y = g + h - 1; y >= g + h - 3; y--) b.set(x + w / 2, y, z + dz, y == g + h - 3 ? mc("sea_lantern") : mc("iron_chain"));
    }

    /** The town hall (facing north over the square): red brick, white trim, a clock tower with a clock face each way. */
    static void townHall(BuildQueue.Builder b, int x, int z, int g) {
        int w = 80, d = 40, h = 12;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("polished_andesite"));
            for (int y = g + 1; y < g + h; y++) {
                boolean window = edge && (y - g) % 5 >= 2 && (y - g) % 5 <= 3 && (dz == 0 || dz == d - 1 ? dx % 5 == 2 : dz % 5 == 2);
                b.set(x + dx, y, z + dz, edge ? (window ? mc("glass") : (dx % 10 == 0 ? mc("white_concrete") : mc("bricks"))) : CityBuilder.AIR);
            }
            b.set(x + dx, g + h, z + dz, mc(edge ? "white_concrete" : "smooth_stone"));
            if (edge) b.set(x + dx, g + h + 1, z + dz, mc("brick_wall"));
        }
        for (int dx = w / 2 - 2; dx <= w / 2 + 1; dx++) for (int y = g + 1; y <= g + 4; y++) b.set(x + dx, y, z, CityBuilder.AIR);
        for (int s = 0; s < 3; s++) for (int dx = w / 2 - 6; dx <= w / 2 + 5; dx++) b.set(x + dx, g, z - 1 - s, mc("smooth_stone"));
        Districts.sign(b, "TOWN HALL", x + w / 2, g + h - 2, z - 1, Direction.NORTH, 1, mc("white_concrete"));
        // the clock tower in the middle, a clock face on each side, a copper spire
        int tx = x + w / 2 - 5, tz = z + d / 2 - 5;
        for (int y = g + h + 1; y <= g + h + 22; y++) for (int dx = 0; dx < 10; dx++) for (int dz = 0; dz < 10; dz++) {
            boolean edge = dx == 0 || dx == 9 || dz == 0 || dz == 9;
            if (edge) b.set(tx + dx, y, tz + dz, mc(y > g + h + 15 && y < g + h + 21 && dx > 2 && dx < 7 ? "white_concrete" : "bricks"));
        }
        for (int[] f : new int[][]{{4, -1}, {4, 10}, {-1, 4}, {10, 4}}) {
            b.set(tx + f[0], g + h + 18, tz + f[1], mc("black_concrete"));
            b.set(tx + f[0], g + h + 19, tz + f[1], mc("black_concrete"));
        }
        Shapes.pyramid(b, tx, g + h + 23, tz, 10, mc("oxidized_cut_copper"), 1);
        for (int y = g + h + 28; y <= g + h + 31; y++) b.set(tx + 4, y, tz + 4, mc("gold_block"));
    }

    /** A white church with a steeple, a red door and coloured windows; benches inside facing the altar. */
    static void church(BuildQueue.Builder b, int x, int z, int g) {
        int w = 30, d = 44, h = 10;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("spruce_planks"));
            for (int y = g + 1; y < g + h; y++) {
                boolean window = edge && (dx == 0 || dx == w - 1) && dz % 6 == 3 && y >= g + 3 && y <= g + 7;
                b.set(x + dx, y, z + dz, edge ? (window ? mc(dz % 12 == 3 ? "blue_stained_glass" : "red_stained_glass") : mc("white_concrete")) : CityBuilder.AIR);
            }
        }
        for (int k = 0; k <= w / 2; k++) for (int dz = -1; dz <= d; dz++) {
            b.set(x - 1 + k, g + h + k, z + dz, mc("deepslate_tiles"));
            b.set(x + w - k, g + h + k, z + dz, mc("deepslate_tiles"));
        }
        for (int dz : new int[]{0, d - 1}) for (int k = 0; k < w / 2; k++) for (int dx = k; dx < w - k; dx++) b.set(x + dx, g + h + k, z + dz, mc("white_concrete"));
        // the steeple over the door (the south end)
        int sx = x + w / 2 - 3, sz = z + d - 6;
        for (int y = g + h; y <= g + h + 20; y++) for (int dx = 0; dx < 6; dx++) for (int dz = 0; dz < 6; dz++)
            if (dx == 0 || dx == 5 || dz == 0 || dz == 5) b.set(sx + dx, y, sz + dz, mc(y > g + h + 14 && (dx == 2 || dx == 3 || dz == 2 || dz == 3) ? "air" : "white_concrete"));
        b.set(sx + 2, g + h + 16, sz + 2, mc("bell[attachment=ceiling]"));
        Shapes.pyramid(b, sx, g + h + 21, sz, 6, mc("deepslate_tiles"), 1);
        for (int y = g + h + 24; y <= g + h + 27; y++) b.set(sx + 2, y, sz + 2, mc("gold_block"));
        b.set(sx + 1, g + h + 26, sz + 2, mc("gold_block"));
        b.set(sx + 3, g + h + 26, sz + 2, mc("gold_block"));
        for (int dx = w / 2 - 2; dx <= w / 2 + 1; dx++) for (int y = g + 1; y <= g + 4; y++) b.set(x + dx, y, z + d - 1, y <= g + 3 ? CityBuilder.AIR : mc("red_concrete"));
        for (int dz = 6; dz < d - 8; dz += 3) for (int dx = 3; dx < w - 3; dx++) if (Math.abs(dx - w / 2 + 0.5) > 2) b.set(x + dx, g + 1, z + dz, mc("spruce_stairs[facing=south]"));
        for (int dx = w / 2 - 3; dx <= w / 2 + 2; dx++) b.set(x + dx, g + 1, z + 3, mc("smooth_quartz"));
    }

    /** Main street: shops with awnings facing the street, brick apartments above a corner cafe. */
    static void mainStreet(BuildQueue.Builder b, int x, int z, int g) {
        Random r = new Random(x * 31L + z);
        String[] awnings = {"red_wool", "green_wool", "blue_wool", "orange_wool", "cyan_wool", "purple_wool"};
        for (int i = 0; i < 4; i++) {
            CityBuilder.shop(b, x + 2 + i * 22, z + 50, 20, 30, g, 2, mc(awnings[i % awnings.length]), r);
            shops++;
        }
        for (int i = 0; i < 3; i++)
            CityBuilder.tower(b, x + 4 + i * 28, z + 4, 24, 36, g, 4 + i, mc(i == 1 ? "red_nether_bricks" : "bricks"), mc("glass"), mc("white_concrete"), mc("oak_planks"), false);
    }

    // ================================================================ Riverton

    public static void buildRiverton(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, RW, RD);
        lastRiverton = new BlockPos(x0, g, z0);
        shelves = tables = lecterns = towers = bridges = shops = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, RW, RD, g, 120, mc("grass_block"));
        steps.add(b -> river(b, x0, z0, g));
        steps.add(b -> {
            Roads.Style st = street();
            for (int z : R_SZ) Roads.lay(b, Roads.line(x0 + R_SX[0] - 5, z0 + z, x0 + R_SX[3] + 5, z0 + z, d -> g), 10, st);
            for (int x : R_SX) {
                // (nothing of the riverwalk left standing on the road where it crosses)
                for (int dx = -5; dx <= 5; dx++) for (int z = z0 + RIVER_Z0 - 9; z <= z0 + RIVER_Z1 + 9; z++) for (int y = g + 1; y <= g + 12; y++) b.set(x0 + x + dx, y, z, CityBuilder.AIR);
                Roads.lay(b, Roads.line(x0 + x, z0 + R_SZ[0] - 5, x0 + x, z0 + R_SZ[3] + 5, d -> g), 10, st);
                // the bridge's railings and lamps over the water
                for (int z = z0 + RIVER_Z0 - 1; z <= z0 + RIVER_Z1 + 1; z++) {
                    b.set(x0 + x - 6, g + 1, z, mc("stone_brick_wall"));
                    b.set(x0 + x + 6, g + 1, z, mc("stone_brick_wall"));
                    for (int y = g - 2; y < g; y++) {
                        b.set(x0 + x - 6, y, z, mc("stone_bricks"));
                        b.set(x0 + x + 6, y, z, mc("stone_bricks"));
                    }
                }
                for (int side : new int[]{-6, 6}) {
                    b.set(x0 + x + side, g + 2, z0 + 180, mc("stone_brick_wall"));
                    b.set(x0 + x + side, g + 3, z0 + 180, mc("lantern"));
                }
                bridges++;
            }
            Roads.lay(b, Roads.line(x0 + 220, z0, x0 + 220, z0 + R_SZ[0], d -> g), 10, st);
            Roads.lay(b, Roads.line(x0 + 220, z0 + R_SZ[3], x0 + 220, z0 + RD - 1, d -> g), 10, st);
            Roads.lay(b, Roads.line(x0, z0 + R_SZ[1], x0 + R_SX[0], z0 + R_SZ[1], d -> g), 10, st);
            Roads.lay(b, Roads.line(x0 + R_SX[3], z0 + R_SZ[2], x0 + RW - 1, z0 + R_SZ[2], d -> g), 10, st);
        });
        // north bank: office towers, shops facing the water
        Random r = new Random(x0 * 7L + z0);
        for (int bx : new int[]{36, 166, 286}) {
            int span = bx == 166 ? 108 : 118;
            for (int i = 0; i * 30 + 26 <= span; i++) {
                int tx = x0 + bx + i * 30, floors = 10 + r.nextInt(bx == 166 ? 26 : 14);
                long seed = r.nextLong();
                steps.add(b -> {
                    if (floors > 28) CityBuilder.skyscraper(b, tx, z0 + 40, g, floors, new Random(seed));
                    else CityBuilder.midTower(b, tx, z0 + 40, g, floors, new Random(seed));
                    towers++;
                });
            }
            steps.add(b -> {
                Random rr = new Random(bx * 31L);
                String[] aw = {"red_wool", "blue_wool", "yellow_wool", "green_wool", "cyan_wool"};
                for (int i = 0; i * 22 + 20 <= span; i++) {
                    CityBuilder.shop(b, x0 + bx + i * 22, z0 + 120, 20, 32, g, 2, mc(aw[Math.floorMod(i + bx, aw.length)]), rr);
                    shops++;
                }
            });
        }
        // south bank: the riverside park, apartments and a hotel, the library
        steps.add(b -> riversidePark(b, x0 + 166, z0 + 206, g));
        steps.add(b -> {
            for (int[] a : new int[][]{{40, 262}, {72, 262}, {104, 262}, {290, 262}, {322, 262}}) {
                CityBuilder.tower(b, x0 + a[0], z0 + a[1], 28, 40, g, 6 + (a[0] / 32) % 4, mc((a[0] / 32) % 2 == 0 ? "bricks" : "light_gray_concrete"), mc("glass"),
                    mc("white_concrete"), mc("oak_planks"), false);
                towers++;
            }
            CityBuilder.tower(b, x0 + 356, z0 + 258, 44, 52, g, 12, mc("white_concrete"), mc("light_blue_stained_glass"), mc("gold_block"), mc("smooth_stone"), true);
            Districts.sign(b, "HOTEL", x0 + 378, g + 46, z0 + 311, Direction.SOUTH, 1, mc("gold_block"));
            towers++;
        });
        steps.add(b -> modernLibrary(b, x0 + R_LIB[0], z0 + R_LIB[1], g, R_LIB[2], R_LIB[3]));
        steps.add(b -> {
            for (int x = x0 + 234; x <= x0 + 290; x++) for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z0 + RD - 8, mc(y == g + 1 || y == g + 7 ? "black_concrete" : "white_concrete"));
            Districts.sign(b, "RIVERTON", x0 + 262, g + 6, z0 + RD - 7, Direction.SOUTH, 1, mc("blue_concrete"));
        });
        steps.add(b -> StreetTraffic.hardware(b, rivertonNet(new BlockPos(x0, g, z0))));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Districts.save(level, "riverton", new BlockPos(x0 + 220, g + 1, z0 + 202), 0f, lastRiverton);
            if (done != null) done.run();
        };
    }

    /** The river across the middle: stone walls, water two deep, the riverwalk on each bank with trees, benches and lamps. */
    static void river(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + RW; x++) {
            for (int z = z0 + RIVER_Z0; z <= z0 + RIVER_Z1; z++) {
                boolean wall = z == z0 + RIVER_Z0 || z == z0 + RIVER_Z1;
                if (wall) {
                    for (int y = g - 2; y <= g; y++) b.set(x, y, z, mc("stone_bricks"));
                    b.set(x, g + 1, z, mc("stone_brick_wall"));
                } else {
                    b.set(x, g - 3, z, mc((x + z) % 3 == 0 ? "gravel" : "sand"));
                    b.set(x, g - 2, z, mc("water"));
                    b.set(x, g - 1, z, mc("water"));
                    b.set(x, g, z, CityBuilder.AIR);
                }
            }
            // the riverwalks
            for (int z : new int[]{z0 + RIVER_Z0 - 8, z0 + RIVER_Z1 + 1}) for (int dz = 0; dz < 8; dz++) b.set(x, g, z + dz, mc((x + dz) % 5 == 0 ? "polished_andesite" : "smooth_stone"));
            if ((x - x0) % 16 == 8) for (int z : new int[]{z0 + RIVER_Z0 - 6, z0 + RIVER_Z1 + 6}) {
                CityBuilder.tree(b, x, z, g, "birch", 5);
            }
            if ((x - x0) % 16 == 0) for (int z : new int[]{z0 + RIVER_Z0 - 2, z0 + RIVER_Z1 + 2}) {
                for (int y = g + 1; y <= g + 3; y++) b.set(x, y, z, mc("black_concrete"));
                b.set(x, g + 4, z, mc("lantern"));
            }
            if ((x - x0) % 16 == 4) {
                b.set(x, g + 1, z0 + RIVER_Z0 - 3, mc("dark_oak_stairs[facing=south]"));
                b.set(x, g + 1, z0 + RIVER_Z1 + 3, mc("dark_oak_stairs[facing=north]"));
            }
        }
    }

    /** The riverside park: lawns, a round fountain with jets, paths, trees, a little playground. */
    static void riversidePark(BuildQueue.Builder b, int x, int z, int g) {
        int w = 108, d = 38;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean path = Math.abs(dx - w / 2) <= 2 || dz == 2 || dz == d - 3;
            b.set(x + dx, g, z + dz, mc(path ? "smooth_stone" : "grass_block"));
        }
        int cx = x + w / 2, cz = z + d / 2;
        Shapes.disc(b, cx, g, cz, 9, mc("smooth_quartz"));
        Shapes.ring(b, cx, g + 1, cz, 9, mc("quartz_slab"));
        Shapes.disc(b, cx, g + 1, cz, 8, mc("water"));
        for (int[] j : new int[][]{{0, 0}, {4, 0}, {-4, 0}, {0, 4}, {0, -4}}) for (int y = g + 1; y <= g + (j[0] == 0 && j[1] == 0 ? 5 : 3); y++) b.set(cx + j[0], y, cz + j[1], mc("water"));
        for (int dx = 8; dx < w - 6; dx += 14) {
            CityBuilder.tree(b, x + dx, z + 8, g, "oak", 6);
            CityBuilder.tree(b, x + dx + 6, z + d - 9, g, "cherry", 5);
        }
        // a little playground: a slide and swings
        int px = x + 12, pz = z + 22;
        for (int y = g + 1; y <= g + 4; y++) b.set(px, y, pz, mc("yellow_concrete"));
        for (int k = 0; k < 4; k++) b.set(px + 1 + k, g + 4 - k, pz, mc("red_concrete"));
        for (int y = g + 1; y <= g + 4; y++) {
            b.set(px + 10, y, pz, mc("iron_bars"));
            b.set(px + 16, y, pz, mc("iron_bars"));
        }
        for (int dx = 10; dx <= 16; dx++) b.set(px + dx, g + 5, pz, mc("iron_block"));
        b.set(px + 12, g + 2, pz, mc("iron_chain"));
        b.set(px + 12, g + 1, pz, mc("oak_slab"));
        b.set(px + 14, g + 2, pz, mc("iron_chain"));
        b.set(px + 14, g + 1, pz, mc("oak_slab"));
    }

    /**
     * The modern library (front to the north, onto the park): a glass box on a white frame, three floors round a
     * bright atrium open to a skylight; shelves in rows on every floor, reading pods by the glass, a children's corner
     * in bright carpets, and a cafe by the doors.
     */
    static void modernLibrary(BuildQueue.Builder b, int x, int z, int g, int w, int d) {
        int floors = 3, fh = 5, top = g + floors * fh;
        BlockState frame = mc("white_concrete"), glass = mc("light_blue_stained_glass"), shelf = mc("bookshelf");
        int ax0 = 30, ax1 = w - 31, az0 = 18, az1 = d - 19; // (the atrium)
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            int px = x + dx, pz = z + dz;
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1, atrium = dx > ax0 && dx < ax1 && dz > az0 && dz < az1;
            boolean lamp = dx % 6 == 3 && dz % 6 == 3;
            for (int f = 0; f <= floors; f++) {
                int y = g + f * fh;
                if (f == 0) b.set(px, y, pz, mc((dx + dz) % 2 == 0 ? "white_concrete" : "light_gray_concrete"));
                else if (f == floors) b.set(px, y, pz, atrium ? mc("glass") : lamp ? mc("sea_lantern") : frame);
                else b.set(px, y, pz, atrium ? CityBuilder.AIR : lamp ? mc("sea_lantern") : mc("birch_planks"));
                if (f < floors) for (int yy = y + 1; yy < y + fh; yy++) b.set(px, yy, pz, edge ? ((dx % 9 == 0 || dz % 9 == 0) ? frame : glass) : CityBuilder.AIR);
            }
            // a glass rail round the atrium on the upper floors
            boolean rail = !atrium && (dx == ax0 || dx == ax1 || dz == az0 || dz == az1) && dx >= ax0 && dx <= ax1 && dz >= az0 && dz <= az1;
            if (rail) for (int f = 1; f < floors; f++) b.set(px, g + f * fh + 1, pz, mc("glass_pane"));
        }
        // the doors (north), the name over them
        for (int dx = w / 2 - 3; dx <= w / 2 + 2; dx++) for (int y = g + 1; y <= g + 3; y++) b.set(x + dx, y, z, CityBuilder.AIR);
        Districts.sign(b, "LIBRARY", x + w / 2, top + 6, z, Direction.NORTH, 1, mc("black_concrete"));
        for (int dx = w / 2 - 22; dx <= w / 2 + 22; dx++) for (int y = top + 1; y <= top + 7; y++) b.set(x + dx, y, z + 1, frame);
        // shelves in rows on every floor (round the atrium), reading pods by the glass
        for (int f = 0; f < floors; f++) {
            int y = g + f * fh;
            for (int dx = 4; dx < w - 4; dx += 4) for (int dz = 4; dz < d - 4; dz++) {
                boolean inAtrium = dx >= ax0 - 2 && dx <= ax1 + 2 && dz >= az0 - 2 && dz <= az1 + 2;
                if (inAtrium || dz % 12 == 0 || (f == 0 && dz < 10 && Math.abs(dx - w / 2) < 14)) continue;
                for (int yy = y + 1; yy <= y + 3; yy++) {
                    b.set(x + dx, yy, z + dz, shelf);
                    shelves++;
                }
            }
            for (int dx = 6; dx < w - 6; dx += 10) {
                b.set(x + dx, y + 1, z + d - 2, mc("light_blue_wool"));
                b.set(x + dx + 1, y + 1, z + d - 2, mc("white_wool"));
                b.set(x + dx, y + 2, z + d - 2, mc("glass_pane"));
            }
            // a stair core in the corner
            for (int s = 0; s < fh && f < floors - 1; s++) b.set(x + 2 + s, y + 1 + s, z + 2, mc("smooth_quartz_stairs[facing=east]"));
            for (int s = 0; s < fh && f < floors - 1; s++) b.set(x + 2 + s, y + fh, z + 2, CityBuilder.AIR);
        }
        // the atrium floor: reading tables round a tree, lecterns
        for (int dx = ax0 + 3; dx < ax1 - 2; dx += 7) for (int dz : new int[]{az0 + 3, az1 - 3}) {
            for (int k = 0; k < 4; k++) b.set(x + dx + k, g + 1, z + dz, mc("birch_slab[type=top]"));
            b.set(x + dx - 1, g + 1, z + dz, mc("white_wool"));
            b.set(x + dx + 4, g + 1, z + dz, mc("white_wool"));
            b.set(x + dx + 1, g + 2, z + dz, mc("lantern"));
            tables++;
        }
        CityBuilder.tree(b, x + w / 2, z + d / 2, g, "oak", 7);
        for (int[] l : new int[][]{{ax0 + 2, d / 2}, {ax1 - 2, d / 2}}) {
            b.set(x + l[0], g + 1, z + l[1], mc("lectern[facing=north,has_book=true]"));
            lecterns++;
        }
        // the children's corner (bright carpets, small tables) and the cafe by the doors
        String[] carpets = {"red_carpet", "yellow_carpet", "lime_carpet", "light_blue_carpet", "pink_carpet"};
        for (int dx = 4; dx < 22; dx++) for (int dz = d - 14; dz < d - 3; dz++) if (b.get(x + dx, g + 1, z + dz) == null || b.get(x + dx, g + 1, z + dz).isAir())
            b.set(x + dx, g + 1, z + dz, mc(carpets[(dx / 3 + dz / 3) % carpets.length]));
        for (int dx = w - 22; dx < w - 4; dx++) b.set(x + dx, g + 1, z + 6, mc("polished_deepslate"));
        b.set(x + w - 12, g + 2, z + 6, mc("bell[attachment=floor,facing=north]"));
        for (int[] t : new int[][]{{w - 20, 10}, {w - 14, 10}, {w - 8, 10}}) {
            b.set(x + t[0], g + 1, z + t[1], mc("dark_oak_fence"));
            b.set(x + t[0], g + 2, z + t[1], mc("dark_oak_pressure_plate"));
        }
    }

    static void parkCars(ServerLevel level, int x0, int z0, int g, int[][] spots) {
        Random r = new Random(x0 * 13L + z0);
        for (int[] s : spots) {
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(r.nextBoolean() ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, level);
            car.snapTo(x0 + s[0] + 0.5, g + 1, z0 + s[1] + 0.5, s[2], 0);
            car.setColor(DyeColor.values()[r.nextInt(DyeColor.values().length)]);
            level.addFreshEntity(car);
        }
    }
}
