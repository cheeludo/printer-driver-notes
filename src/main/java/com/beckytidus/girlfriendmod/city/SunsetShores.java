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
 * Sunset Shores: the north coast, a beach town in the style of a famous Californian one (all its own names). Its
 * stretch of the real coastline runs across it (the sea to the north, never a straight line), and everything follows
 * the shore. From the west: a rocky point with the lighthouse, a row of beachfront mansions with decks and pools on
 * the sand, then the long main beach (umbrellas, lifeguard towers, volleyball) with the pier out over the sea and its
 * little amusement park on the end: a Ferris wheel, a roller coaster, the carousel, game stalls and food stands.
 * Behind the beach: the Strand (a palm-lined walk), Ocean Avenue, the cliff-top park, the hotel and the shops, and
 * Pier Avenue going inland.
 * <p>
 * From the corner (x east, z south): the sea, then the shore at about z 280 ({@link #lastWaterline}), the beach, the
 * Strand at shore + 92, Ocean Avenue at shore + 104 (the shore smoothed, so the road curves gently with it).
 */
public final class SunsetShores {
    public static final int W = 1000, D = 700;
    /** The pier's middle (x), its half width; the platform on the end: half its width, its depth. */
    public static final int PX = 590, PIER = 7, PLAT_HALF = 70, PLAT_D = 100;
    /** The mansions' lots: where the first starts, how wide each is, how many. */
    public static final int LOTS_FROM = 150, LOT = 50, LOTS = 6;
    /** Pier Avenue (x, its half width): inland from Ocean Avenue to the south edge (where a highway comes in). */
    public static final int AVE = 500, AVE_HALF = 7;
    public static BlockPos lastOrigin;
    /** For tests: where the land starts down each column (z offset), the smoothed line the road follows, the platform. */
    public static int[] lastWaterline, lastShore;
    public static int platformZ0, platformZ1;
    public static int mansions, umbrellas, lifeguards, palms, stalls, rides, lighthouses, boats;

    private SunsetShores() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** The largest value within r either side (so the smoothed line never cuts into a bump of the beach). */
    static int[] envelope(int[] line, int r) {
        int[] out = new int[line.length];
        for (int i = 0; i < line.length; i++) {
            int m = Integer.MIN_VALUE;
            for (int k = Math.max(0, i - r); k <= Math.min(line.length - 1, i + r); k++) m = Math.max(m, line[k]);
            out[i] = m;
        }
        return out;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        mansions = umbrellas = lifeguards = palms = stalls = rides = lighthouses = boats = 0;
        Shore shore = Shore.of(level.getServer(), "sunsetshores", x0, z0, W, D);
        int[] wl = shore.waterline(x0, z0, W, D, true);
        for (int i = 0; i < W; i++) wl[i] = Math.clamp(wl[i], PLAT_D + 60, D - 330);
        int[] s = Shore.smooth(envelope(wl, 40), 40);
        lastWaterline = wl;
        lastShore = s;
        int minY = level.getMinY();
        // the pier's platform: out past the beach, the pier between
        int pz1 = Math.max(PLAT_D + 8, wl[PX] - 60), pz0 = pz1 - PLAT_D;
        platformZ0 = pz0;
        platformZ1 = pz1;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("sand"));
        for (int sx = 0; sx < W; sx += 25) {
            int a = sx;
            steps.add(b -> ground(b, shore, x0, z0, g, minY, wl, s, a, Math.min(W, a + 25)));
        }
        steps.add(b -> point(b, x0, z0, g, wl, s));
        for (int i = 0; i < LOTS; i++) {
            int k = i;
            steps.add(b -> mansion(b, x0, z0, g, wl, s, k));
        }
        steps.add(b -> strand(b, x0, z0, g, s, 0, W / 2));
        steps.add(b -> strand(b, x0, z0, g, s, W / 2, W));
        steps.add(b -> town(b, x0, z0, g, s));
        steps.add(b -> pier(b, x0, z0, g, s, pz1));
        steps.add(b -> platform(b, x0, z0, g, pz0, pz1));
        steps.add(b -> CoralBay.ferrisWheel(b, x0 + PX + 46, z0 + pz0 + 38, g + 1));
        steps.add(b -> ThemePark.carousel(b, x0 + PX, z0 + pz0 + 30, g + 2));
        steps.add(b -> coaster(b, x0 + PX - 46, z0 + pz0 + 38, g + 3));
        steps.add(b -> stallsAndFood(b, x0, z0, g, pz0));
        steps.add(b -> beach(b, x0, z0, g, wl, s));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            rides = 3;
            BlockPos spawn = new BlockPos(x0 + PX + 12, g + 1, z0 + s[PX] + 102);
            Districts.save(level, "sunsetshores", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Sea, sand, the Strand, Ocean Avenue, the park and Pier Avenue, column by column. */
    static void ground(BuildQueue.Builder b, Shore shore, int x0, int z0, int g, int minY, int[] wl, int[] s, int a, int e) {
        for (int lx = a; lx < e; lx++)
            for (int lz = 0; lz < D; lz++) {
                int x = x0 + lx, z = z0 + lz;
                long h = Countryside.hash(x * 31L + 5, z * 17L - 3);
                if (lz < wl[lx]) {
                    sea(b, x, z, g, minY, shore.inland(x + 0.5, z + 0.5), h);
                    continue;
                }
                int t = lz - wl[lx], r = lz - s[lx];
                boolean lots = lx >= LOTS_FROM && lx < LOTS_FROM + LOTS * LOT;
                String top;
                if (r < 92) top = t <= 3 ? "sandstone" : "sand";
                else if (r < 100) top = lots ? "grass_block" : lx < 140 ? "grass_block" : (lx % 9 == 0 ? "cut_sandstone" : "smooth_sandstone");
                else if (r < 104 || (r >= 118 && r < 122)) top = "light_gray_concrete";
                else if (r < 118) top = r == 111 ? (lx % 10 < 6 ? "yellow_concrete" : "gray_concrete") : r == 104 || r == 117 ? "white_concrete" : "gray_concrete";
                else if (Math.abs(lx - AVE) <= AVE_HALF) top = lx == AVE ? ((lz % 10) < 6 ? "yellow_concrete" : "gray_concrete") : Math.abs(lx - AVE) == AVE_HALF ? "light_gray_concrete" : "gray_concrete";
                else top = "grass_block";
                b.set(x, g, z, mc(top));
                if (r < 92 && t > 6 && h % 53 == 0) b.set(x, g + 1, z, mc(h % 3 == 0 ? "dead_brain_coral_fan[waterlogged=false]" : h % 3 == 1 ? "dead_tube_coral_fan[waterlogged=false]" : "dead_fire_coral_fan[waterlogged=false]"));
                else if (top.equals("grass_block") && h % 9 == 0) b.set(x, g + 1, z, mc(h % 5 == 0 ? "poppy" : "short_grass"));
            }
    }

    /** One column of sea: a sandy bottom (gravel and clay further out, the odd weed), water up to the shore's level. */
    static void sea(BuildQueue.Builder b, int x, int z, int g, int minY, double inland, long h) {
        int dp = Math.max(1, Coast.depth(Math.min(-0.01, inland)));
        if (g - dp > minY) b.set(x, g - dp, z, mc(dp < 3 ? "sand" : h % 5 == 0 ? "gravel" : h % 7 == 0 ? "clay" : "sand"));
        for (int y = g - dp + 1; y <= g; y++) b.set(x, y, z, mc("water"));
        if (dp == 3 && h % 19 == 0) b.set(x, g - 2, z, mc("seagrass"));
    }

    /** The rocky point at the west end: a heap of rocks out into the sea, the lighthouse on top, a boardwalk out to it. */
    static void point(BuildQueue.Builder b, int x0, int z0, int g, int[] wl, int[] s) {
        int cx = 70, cz = wl[70] - 28;
        for (int lx = 8; lx < 140; lx++)
            for (int lz = Math.max(0, cz - 48); lz < Math.min(D, cz + 44); lz++) {
                int x = x0 + lx, z = z0 + lz;
                double n = Countryside.noise(x / 9.0, z / 9.0) * 0.18;
                double e = Math.pow((lx - cx) / 58.0, 2) + Math.pow((lz - cz) / 38.0, 2) + n;
                if (e >= 1) continue;
                long h = Countryside.hash(x * 7L, z * 13L);
                int top = g + (int) Math.round((1 - e) * 5) - 2 + (int) (h % 2);
                if (Math.hypot(lx - cx, lz - cz) < 10) top = Math.max(top, g + 2);
                String rock = h % 6 == 0 ? "mossy_cobblestone" : h % 6 == 1 ? "andesite" : h % 6 == 2 ? "cobblestone" : h % 6 == 3 ? "tuff" : "stone";
                for (int y = g - 2; y <= top; y++) b.set(x, y, z, mc(y == top && h % 5 == 0 ? "andesite" : rock));
                for (int y = top + 1; y <= g; y++) b.set(x, y, z, mc("water"));
                if (top > g) for (int y = top + 1; y <= top + 3; y++) b.set(x, y, z, CityBuilder.AIR);
            }
        CoralBay.lighthouse(b, x0 + cx, z0 + cz, g + 3);
        lighthouses++;
        // a boardwalk from the Strand out to it (on posts over the rocks and the sand)
        int bx = x0 + cx;
        for (int lz = cz + 8; lz <= s[cx] + 96; lz++) {
            int z = z0 + lz;
            int deck = lz > s[cx] + 86 ? g + 1 + Math.max(0, (s[cx] + 96 - lz) / 4) : g + 3;
            for (int dx = -2; dx <= 2; dx++) {
                b.set(bx + dx, deck, z, mc("spruce_planks"));
                for (int y = deck + 1; y <= deck + 3; y++) b.set(bx + dx, y, z, CityBuilder.AIR);
            }
            b.set(bx - 3, deck + 1, z, mc("spruce_fence"));
            b.set(bx + 3, deck + 1, z, mc("spruce_fence"));
            if (lz % 7 == 0) for (int y = g - 1; y < deck; y++) {
                b.set(bx - 2, y, z, mc("stripped_spruce_log"));
                b.set(bx + 2, y, z, mc("stripped_spruce_log"));
            }
        }
        // the point's name on a board at the start
        int sz = z0 + s[cx] + 97;
        for (int x = bx - 12; x <= bx + 12; x++) for (int y = g + 3; y <= g + 9; y++) b.set(x, y, sz, mc("white_concrete"));
        for (int y = g + 1; y <= g + 2; y++) {
            b.set(bx - 12, y, sz, mc("dark_oak_fence"));
            b.set(bx + 12, y, sz, mc("dark_oak_fence"));
        }
        Districts.sign(b, "POINT LIGHT", bx, g + 8, sz + 1, Direction.SOUTH, 1, mc("blue_concrete"));
    }

    /**
     * A beachfront mansion on lot k: a deck and a pool on the sand facing the sea, steps down to the beach, the house
     * (two floors, each one its own style), hedges down the sides, a lawn and a drive back to Ocean Avenue.
     */
    static void mansion(BuildQueue.Builder b, int x0, int z0, int g, int[] wl, int[] s, int k) {
        int l0 = LOTS_FROM + k * LOT;
        int far = 0;
        for (int lx = l0; lx < l0 + LOT; lx++) far = Math.max(far, wl[lx]);
        int dz = far + 26, road = s[l0 + LOT / 2] + 103;
        int x = x0 + l0, y = g;
        // the deck and the pool, a glass rail along the front, steps down to the sand in the middle
        for (int lx = 3; lx < LOT - 3; lx++) for (int lz = dz; lz < dz + 14; lz++) b.set(x + lx, y + 1, z0 + lz, mc(k % 2 == 0 ? "stripped_oak_wood" : "smooth_quartz"));
        for (int lx = 3; lx < LOT - 3; lx++) if (Math.abs(lx - LOT / 2) > 2) b.set(x + lx, y + 2, z0 + dz - 1, mc("glass_pane"));
        for (int lx = LOT / 2 - 2; lx <= LOT / 2 + 2; lx++) b.set(x + lx, y + 1, z0 + dz - 1, mc("smooth_quartz_slab"));
        Estates.pool(b, x + 10, z0 + dz + 3, y + 1, 20, 5, k % 2 == 0 ? "smooth_quartz" : "cut_sandstone");
        Districts.palm(b, x + 4, y + 1, z0 + dz + 1, 9 + k % 3);
        Districts.palm(b, x + LOT - 5, y + 1, z0 + dz + 1, 10 - k % 3);
        palms += 2;
        // the lawn and the drive behind the house, hedges down the sides
        for (int lx = 1; lx < LOT - 1; lx++)
            for (int lz = dz + 14; lz <= road; lz++) {
                boolean drive = Math.abs(lx - LOT / 2) <= 3 && lz > dz + 36;
                b.set(x + lx, y, z0 + lz, mc(drive ? "smooth_stone" : "grass_block"));
            }
        Estates.hedgeRow(b, x, z0 + dz, x, z0 + road - 1, y);
        Estates.hedgeRow(b, x + LOT - 1, z0 + dz, x + LOT - 1, z0 + road - 1, y);
        int hx = x + 7, hz = z0 + dz + 14, w = 36, d = 22;
        BlockState floor = mc("smooth_quartz");
        switch (k % 6) {
            case 0 -> { // a white modern villa: glass all along the sea side, the upper floor stepped back, a roof terrace
                Estates.storey(b, hx, hz, y + 1, w, d, 6, mc("white_concrete"), mc("glass"), floor, 5);
                Estates.storey(b, hx + 4, hz + 4, y + 7, w - 8, d - 6, 6, mc("white_concrete"), mc("glass"), floor, 4);
                Districts.box(b, hx + 4, y + 13, hz + 4, hx + w - 5, y + 13, hz + d - 3, mc("white_concrete"));
                for (int dx = 0; dx < w; dx++) b.set(hx + dx, y + 8, hz, mc("glass_pane"));
            }
            case 1 -> { // a Spanish villa: sandy walls, arches, a red tiled hip roof
                Estates.storey(b, hx, hz, y + 1, w, d, 6, mc("smooth_sandstone"), mc("glass_pane"), floor, 4);
                Estates.storey(b, hx, hz, y + 7, w, d, 5, mc("smooth_sandstone"), mc("glass_pane"), floor, 4);
                Estates.hip(b, hx, hz, y + 12, w, d, mc("red_terracotta"));
                for (int dx = 2; dx < w - 2; dx += 6) for (int yy = y + 2; yy <= y + 4; yy++) b.set(hx + dx, yy, hz - 1, mc("smooth_sandstone"));
            }
            case 2 -> { // a dark wood and glass house, flat roofs at two heights
                Estates.storey(b, hx, hz, y + 1, w, d, 6, mc("dark_oak_planks"), mc("glass"), floor, 5);
                Estates.storey(b, hx + 10, hz, y + 7, w - 10, d, 6, mc("black_concrete"), mc("glass"), floor, 5);
                Districts.box(b, hx, y + 7, hz, hx + 9, y + 7, hz + d - 1, mc("dark_oak_planks"));
                Districts.box(b, hx + 10, y + 13, hz, hx + w - 1, y + 13, hz + d - 1, mc("black_concrete"));
            }
            case 3 -> { // a shingled beach house: grey and white, a steep gable roof, a balcony
                Estates.storey(b, hx, hz, y + 1, w, d, 6, mc("white_terracotta"), mc("glass_pane"), floor, 4);
                Estates.storey(b, hx, hz, y + 7, w, d, 5, mc("light_gray_concrete"), mc("glass_pane"), floor, 4);
                Estates.gable(b, hx, hz, y + 12, w, d, "deepslate_tile_stairs", mc("light_gray_concrete"));
                for (int dx = 0; dx < w; dx++) {
                    b.set(hx + dx, y + 7, hz - 1, mc("spruce_slab[type=top]"));
                    b.set(hx + dx, y + 8, hz - 2, mc("white_stained_glass_pane"));
                }
            }
            case 4 -> { // a glass box on a stone base
                Estates.storey(b, hx, hz, y + 1, w, d, 5, mc("polished_andesite"), mc("light_gray_stained_glass"), floor, 6);
                Estates.storey(b, hx - 2, hz - 2, y + 6, w + 4, d + 2, 6, mc("light_gray_concrete"), mc("glass"), floor, 9);
                Districts.box(b, hx - 2, y + 12, hz - 2, hx + w + 1, y + 12, hz + d - 1, mc("light_gray_concrete"));
            }
            default -> { // a Mediterranean house: white walls, blue shutters, a terracotta hip roof
                Estates.storey(b, hx, hz, y + 1, w, d, 6, mc("white_concrete"), mc("light_blue_stained_glass"), floor, 4);
                Estates.storey(b, hx + 3, hz, y + 7, w - 6, d, 5, mc("white_concrete"), mc("light_blue_stained_glass"), floor, 4);
                Estates.hip(b, hx + 3, hz, y + 12, w - 6, d, mc("terracotta"));
                Districts.box(b, hx, y + 7, hz, hx + 2, y + 7, hz + d - 1, mc("white_concrete"));
                Districts.box(b, hx + w - 3, y + 7, hz, hx + w - 1, y + 7, hz + d - 1, mc("white_concrete"));
            }
        }
        // the front door on the sea side, a light by it
        Districts.box(b, hx + w / 2, y + 2, hz, hx + w / 2 + 1, y + 4, hz, CityBuilder.AIR);
        b.set(hx + w / 2 - 1, y + 5, hz - 1, mc("lantern"));
        mansions++;
    }

    /** The Strand (palms and lamps on the walk), the park on the land side of Ocean Avenue, benches. */
    static void strand(BuildQueue.Builder b, int x0, int z0, int g, int[] s, int a, int e) {
        for (int lx = a; lx < e; lx++) {
            int sz = z0 + s[lx];
            boolean lots = lx >= LOTS_FROM && lx < LOTS_FROM + LOTS * LOT;
            boolean pier = Math.abs(lx - PX) <= PIER + 3;
            if (lx % 18 == 9 && !lots && !pier && lx >= 140) {
                Districts.palm(b, x0 + lx, g, sz + 96, 10 + (lx / 18) % 4);
                palms++;
            }
            if (lx % 18 == 0 && !lots && !pier && lx >= 140) CoralBay.lamp(b, x0 + lx, g, sz + 99);
            if (lx % 36 == 18 && !lots && !pier && lx >= 140) {
                b.set(x0 + lx, g + 1, sz + 93, mc("spruce_stairs[facing=south]"));
                b.set(x0 + lx + 1, g + 1, sz + 93, mc("spruce_stairs[facing=south]"));
            }
            // the park: two rows of palms over the grass, lamps, benches facing the sea
            if (Math.abs(lx - AVE) <= AVE_HALF + 2) continue;
            if (lx % 16 == 4) {
                Districts.palm(b, x0 + lx, g, sz + 128, 12 + (lx / 16) % 5);
                palms++;
            }
            if (lx % 16 == 12) {
                Districts.palm(b, x0 + lx, g, sz + 146, 13 + (lx / 16) % 4);
                palms++;
            }
            if (lx % 24 == 0) CoralBay.lamp(b, x0 + lx, g, sz + 122);
            if (lx % 24 == 8) {
                b.set(x0 + lx, g + 1, sz + 124, mc("dark_oak_stairs[facing=south]"));
                b.set(x0 + lx + 1, g + 1, sz + 124, mc("dark_oak_stairs[facing=south]"));
            }
            for (int lz = 136; lz <= 138; lz++) b.set(x0 + lx, g, sz + lz, mc("coarse_dirt"));
        }
    }

    /** Behind the park: the Shoreline Hotel, the Ocean View Inn, a row of shops, a car park. */
    static void town(BuildQueue.Builder b, int x0, int z0, int g, int[] s) {
        // the hotel: white, eight floors, a band of balconies, its name along the top facing the sea
        int hz = z0 + s[545] + 165, hx = x0 + 515;
        for (int f = 0; f < 8; f++) Estates.storey(b, hx, hz, g + f * 5, 60, 30, 5, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_quartz"), 4);
        Districts.box(b, hx, g + 40, hz, hx + 59, g + 40, hz + 29, mc("white_concrete"));
        for (int f = 1; f < 8; f++) for (int dx = 0; dx < 60; dx++) {
            b.set(hx + dx, g + f * 5, hz - 1, mc("smooth_quartz_slab"));
            b.set(hx + dx, g + f * 5 + 1, hz - 1, mc("white_stained_glass_pane"));
        }
        for (int x = hx - 1; x <= hx + 60; x++) for (int y = g + 41; y <= g + 47; y++) b.set(x, y, hz + 2, mc("white_concrete"));
        Districts.sign(b, "SHORELINE HOTEL", hx + 30, g + 46, hz + 1, Direction.NORTH, 1, mc("blue_concrete"));
        Districts.box(b, hx + 27, g + 1, hz, hx + 32, g + 4, hz, CityBuilder.AIR);
        // the inn: smaller, sandy, a red roof
        int ix = x0 + 420, iz = z0 + s[450] + 165;
        for (int f = 0; f < 3; f++) Estates.storey(b, ix, iz, g + f * 5, 60, 24, 5, mc("smooth_sandstone"), mc("glass_pane"), mc("smooth_quartz"), 4);
        Estates.hip(b, ix, iz, g + 15, 60, 24, mc("red_terracotta"));
        for (int x = ix + 8; x <= ix + 52; x++) for (int y = g + 7; y <= g + 13; y++) b.set(x, y, iz - 1, mc("smooth_sandstone"));
        Districts.sign(b, "OCEAN VIEW INN", ix + 30, g + 12, iz - 2, Direction.NORTH, 1, mc("red_concrete"));
        // the shops: one floor each, a striped awning over the window, the name above
        String[][] shops = {{"SURF", "cyan"}, {"CAFE", "brown"}, {"GIFTS", "orange"}, {"TACOS", "lime"}, {"SWEETS", "light_blue"}};
        for (int i = 0; i < shops.length; i++) {
            int sx = x0 + 600 + i * 24, sz = z0 + s[610 + i * 24] + 165;
            Estates.storey(b, sx, sz, g, 22, 16, 7, mc(i % 2 == 0 ? "white_concrete" : "smooth_sandstone"), mc("glass"), mc("smooth_stone"), 3);
            Districts.box(b, sx, g + 7, sz, sx + 21, g + 7, sz + 15, mc("white_concrete"));
            for (int dx = 0; dx < 22; dx++) {
                b.set(sx + dx, g + 5, sz - 1, mc(dx % 2 == 0 ? shops[i][1] + "_wool" : "white_wool"));
                b.set(sx + dx, g + 5, sz - 2, mc(dx % 2 == 0 ? shops[i][1] + "_wool" : "white_wool"));
            }
            Districts.box(b, sx + 10, g + 1, sz, sx + 11, g + 3, sz, CityBuilder.AIR);
            Districts.sign(b, shops[i][0], sx + 11, g + 13, sz - 1, Direction.NORTH, 1, mc(shops[i][1] + "_concrete"));
            for (int x = sx; x < sx + 22; x++) for (int y = g + 8; y <= g + 14; y++) b.set(x, y, sz, mc("white_concrete"));
        }
        // the car park, east of the shops
        for (int lx = 730; lx < 860; lx++) for (int lz = 0; lz < 50; lz++) {
            int x = x0 + lx, z = z0 + s[790] + 165 + lz;
            b.set(x, g, z, mc((lx - 730) % 6 == 0 && lz % 25 > 3 && lz % 25 < 22 ? "white_concrete" : "gray_concrete"));
        }
    }

    /** The pier: a wide boardwalk from the Strand out over the beach and the sea, railings, lamps, the arch at the start. */
    static void pier(BuildQueue.Builder b, int x0, int z0, int g, int[] s, int pz1) {
        int start = s[PX] + 99;
        for (int lz = pz1; lz <= start; lz++) {
            int z = z0 + lz, deck = lz > start - 3 ? g + 1 : lz > start - 6 ? g + 2 : g + 3;
            for (int dx = -PIER; dx < PIER; dx++) {
                if (lz > start - 6) for (int y = g + 1; y < deck; y++) b.set(x0 + PX + dx, y, z, mc("spruce_planks"));
                b.set(x0 + PX + dx, deck, z, mc("spruce_planks"));
                for (int y = deck + 1; y <= deck + 4; y++) b.set(x0 + PX + dx, y, z, CityBuilder.AIR);
            }
            if (lz < start - 6) {
                b.set(x0 + PX - PIER - 1, deck, z, mc("spruce_planks"));
                b.set(x0 + PX + PIER, deck, z, mc("spruce_planks"));
                b.set(x0 + PX - PIER - 1, deck + 1, z, mc("spruce_fence"));
                b.set(x0 + PX + PIER, deck + 1, z, mc("spruce_fence"));
                if (lz % 6 == 0) for (int dx : new int[]{-PIER - 1, 0, PIER}) for (int y = g - 2; y < deck; y++) b.set(x0 + PX + dx, y, z, mc("stripped_spruce_log"));
                if (lz % 16 == 0) for (int dx : new int[]{-PIER - 1, PIER}) {
                    for (int y = deck + 2; y <= deck + 4; y++) b.set(x0 + PX + dx, y, z, mc("spruce_fence"));
                    b.set(x0 + PX + dx, deck + 5, z, mc("lantern"));
                }
            }
        }
        // the arch over the way on: two posts, a board with the name, lights under it
        int az = z0 + start - 1;
        for (int side : new int[]{-PIER - 2, PIER + 1}) for (int y = g + 1; y <= g + 15; y++) b.set(x0 + PX + side, y, az, mc("white_concrete"));
        for (int x = x0 + PX - 26; x <= x0 + PX + 25; x++) for (int y = g + 9; y <= g + 15; y++) b.set(x, y, az, mc("blue_concrete"));
        Districts.sign(b, "SUNSET PIER", x0 + PX, g + 14, az + 1, Direction.SOUTH, 1, mc("yellow_concrete"));
        for (int x = x0 + PX - 26; x <= x0 + PX + 25; x += 2) b.set(x, g + 8, az, mc("glowstone"));
        Districts.sign(b, "SUNSET PIER", x0 + PX, g + 14, az - 1, Direction.NORTH, 1, mc("yellow_concrete"));
    }

    /** The platform on the end of the pier: a wide deck on piles, railings and lamps all round. */
    static void platform(BuildQueue.Builder b, int x0, int z0, int g, int pz0, int pz1) {
        int deck = g + 3;
        for (int lx = PX - PLAT_HALF; lx <= PX + PLAT_HALF; lx++)
            for (int lz = pz0; lz <= pz1; lz++) {
                int x = x0 + lx, z = z0 + lz;
                boolean edge = lx == PX - PLAT_HALF || lx == PX + PLAT_HALF || lz == pz0 || (lz == pz1 && Math.abs(lx - PX) > PIER);
                b.set(x, deck, z, mc("spruce_planks"));
                for (int y = deck + 1; y <= deck + 3; y++) b.set(x, y, z, CityBuilder.AIR);
                if (edge) {
                    b.set(x, deck + 1, z, mc("spruce_fence"));
                    if ((lx + lz) % 12 == 0) {
                        for (int y = deck + 2; y <= deck + 4; y++) b.set(x, y, z, mc("spruce_fence"));
                        b.set(x, deck + 5, z, mc("lantern"));
                    }
                }
                if ((lx - PX) % 10 == 0 && (lz - pz0) % 10 == 0) for (int y = g - 2; y < deck; y++) b.set(x, y, z, mc("stripped_spruce_log"));
            }
        // benches facing out to sea along the far end, someone's fishing rods (fences leaning over the rail)
        for (int lx = PX - 60; lx <= PX + 60; lx += 8) b.set(x0 + lx, deck + 1, z0 + pz0 + 2, mc("spruce_stairs[facing=south]"));
    }

    /**
     * The roller coaster: a red steel track on white posts, looping round an oval with three hills, a station where
     * it's lowest, and a little train waiting in it.
     */
    static void coaster(BuildQueue.Builder b, int cx, int cz, int deck) {
        int n = 520;
        int lowK = 0, low = Integer.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            double t = 2 * Math.PI * k / n;
            int x = cx + (int) Math.round(Math.cos(t) * 20), z = cz + (int) Math.round(Math.sin(t) * 28);
            int h = height(t);
            double nx = Math.cos(t), nz = Math.sin(t) * 20 / 28.0, nl = Math.hypot(nx, nz);
            for (double o = -1; o <= 1; o += 0.5) {
                int bx = x + (int) Math.round(nx / nl * o), bz = z + (int) Math.round(nz / nl * o);
                b.set(bx, deck + h, bz, mc("red_concrete"));
                if (Math.abs(o) == 1) b.set(bx, deck + h + 1, bz, mc("iron_bars"));
            }
            if (k % 13 == 0) for (int y = deck + 1; y < deck + h; y++) b.set(x, y, z, mc("white_concrete"));
            if (h < low) {
                low = h;
                lowK = k;
            }
        }
        // the station: a roof over the lowest stretch, and the train in it
        double t = 2 * Math.PI * lowK / n;
        int sx = cx + (int) Math.round(Math.cos(t) * 20), sz = cz + (int) Math.round(Math.sin(t) * 28);
        Districts.box(b, sx - 4, deck + low + 5, sz - 7, sx + 4, deck + low + 5, sz + 7, mc("blue_concrete"));
        for (int[] c : new int[][]{{-4, -7}, {4, -7}, {-4, 7}, {4, 7}}) for (int y = deck + 1; y < deck + low + 5; y++) b.set(sx + c[0], y, sz + c[1], mc("white_concrete"));
        for (int k = -4; k <= 4; k++) {
            int car = Math.floorMod(lowK + k, n);
            double tt = 2 * Math.PI * car / n;
            int x = cx + (int) Math.round(Math.cos(tt) * 20), z = cz + (int) Math.round(Math.sin(tt) * 28);
            b.set(x, deck + height(tt) + 1, z, mc(k % 3 == 0 ? "black_concrete" : "yellow_concrete"));
        }
        for (int z = sz - 16; z <= sz + 16; z++) for (int y = deck + low + 6; y <= deck + low + 13; y++) b.set(sx - 1, y, z, mc("white_concrete"));
        Districts.sign(b, "COASTER", sz, deck + low + 12, sx, Direction.EAST, 1, mc("red_concrete"));
    }

    /** The coaster's height above the deck along its loop: three hills, never lower than the station. */
    static int height(double t) {
        return 4 + (int) Math.round(7 * (1 + Math.sin(2 * t + 0.6)) + 3 * (1 + Math.sin(5 * t)));
    }

    /** Game stalls along the platform, and two food stands. */
    static void stallsAndFood(BuildQueue.Builder b, int x0, int z0, int g, int pz0) {
        int deck = g + 3;
        String[][] kinds = {{"red", "target"}, {"blue", "target"}, {"yellow", "hay_block"}, {"lime", "melon"}, {"purple", "target"}, {"orange", "pumpkin"}};
        int[] at = {PX - 44, PX - 34, PX - 24, PX + 10, PX + 20, PX + 30};
        for (int k = 0; k < at.length; k++) {
            int bx = x0 + at[k], bz = z0 + pz0 + 76;
            String col = kinds[k][0];
            for (int dx = 0; dx < 8; dx++) {
                b.set(bx + dx, deck + 1, bz, mc("stripped_oak_log[axis=x]"));
                for (int dz = 0; dz < 5; dz++) b.set(bx + dx, deck + 4, bz + dz, (dx & 1) == 0 ? mc(col + "_wool") : mc("white_wool"));
                b.set(bx + dx, deck + 4, bz - 1, (dx & 1) == 0 ? mc(col + "_wool") : mc("white_wool"));
                for (int y = deck + 1; y <= deck + 3; y++) b.set(bx + dx, y, bz + 4, mc("oak_planks"));
            }
            for (int y = deck + 1; y <= deck + 3; y++) for (int dz = 1; dz < 5; dz++) {
                b.set(bx, y, bz + dz, mc("oak_planks"));
                b.set(bx + 7, y, bz + dz, mc("oak_planks"));
            }
            for (int dx = 1; dx < 7; dx += 2) b.set(bx + dx, deck + (kinds[k][1].equals("target") ? 2 : 1), bz + 3, mc(kinds[k][1]));
            b.set(bx + 3, deck + 3, bz, mc("lantern"));
            stalls++;
        }
        SandyPoint.snackBar(b, x0 + PX - 68, z0 + pz0 + 80, deck - 1, "HOT DOGS", "red_concrete", "white_concrete");
        SandyPoint.snackBar(b, x0 + PX + 48, z0 + pz0 + 80, deck - 1, "ICE CREAM", "light_blue_concrete", "white_concrete");
        stalls += 2;
    }

    /** Beach life: umbrellas and towels, lifeguard towers, volleyball, sailboats moored off the beach. */
    static void beach(BuildQueue.Builder b, int x0, int z0, int g, int[] wl, int[] s) {
        String[] canopies = {"red_wool", "yellow_wool", "light_blue_wool", "orange_wool", "lime_wool", "white_wool", "blue_wool", "green_wool"};
        String[] towels = {"red_carpet", "blue_carpet", "yellow_carpet", "cyan_carpet", "lime_carpet", "orange_carpet", "white_carpet"};
        for (int lx = 455; lx < W - 10; lx += 13) {
            if (Math.abs(lx - PX) < PIER + 8 || Math.abs(lx - 790) < 20) continue;
            long h = Countryside.hash(lx * 3L, 91);
            int lz = wl[lx] + 16 + (int) (h % 30);
            if (lz > s[lx] + 86) continue;
            CoralBay.umbrella(b, x0 + lx, g, z0 + lz, canopies[(int) ((h >>> 7) % canopies.length)]);
            b.set(x0 + lx + 3, g + 1, z0 + lz + 3, mc(towels[(int) ((h >>> 11) % towels.length)]));
            b.set(x0 + lx + 3, g + 1, z0 + lz + 4, mc(towels[(int) ((h >>> 11) % towels.length)]));
            umbrellas++;
        }
        for (int lx : new int[]{480, 690, 900}) {
            SandyPoint.lifeguard(b, x0 + lx, z0 + wl[lx] + 12, g);
            lifeguards++;
        }
        // the volleyball court
        int vx = x0 + 778, vz = z0 + wl[790] + 40;
        for (int dx = 0; dx <= 24; dx++) for (int dz = 0; dz <= 14; dz++) if (dx == 0 || dx == 24 || dz == 0 || dz == 14) b.set(vx + dx, g + 1, vz + dz, mc("white_carpet"));
        for (int dz = 0; dz <= 14; dz++) for (int y = g + 2; y <= g + 3; y++) b.set(vx + 12, y, vz + dz, mc("white_stained_glass_pane"));
        for (int dz : new int[]{-1, 15}) for (int y = g + 1; y <= g + 3; y++) b.set(vx + 12, y, vz + dz, mc("birch_fence"));
        // sailboats at their moorings off the beach
        Ships.Put put = b::set;
        for (int lx : new int[]{300, 380, 470, 760, 840, 930}) {
            int lz = wl[lx] - 40 - (lx % 3) * 12;
            if (lz < 6) continue;
            Ships.sailboat(put, x0 + lx, z0 + lz, true, g);
            boats++;
        }
    }
}
