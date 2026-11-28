package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * /girlfriend city: a whole town on flat ground. A grid of streets (sidewalks, lane lines, crosswalks, streetlights),
 * an elevated highway over the north avenue with ramps down at both ends, and lots filled with apartments, office
 * towers, shops with awnings, a café with tables, houses with gardens, a park with a fountain, a plaza and a parking
 * lot. Built a slice at a time (BuildQueue) so the game keeps running.
 */
public final class CityBuilder {
    public static final int CELL = 26, ROAD = 11, P = CELL + ROAD;
    public static final int HIGHWAY_HEIGHT = 9, RAMP = 40;

    // results of the last build, for the tests and the chat message
    public static BlockPos lastOrigin;
    public static int lastGround, lastSpan, lastBlocks;
    public static final List<String> lastLots = new ArrayList<>();
    /** Where the café's door is (she suggests going there). */
    public static BlockPos lastCafe;
    /** The middle of the park and the plaza: where the townsfolk hang out. */
    public static final List<BlockPos> lastSquares = new ArrayList<>();

    private CityBuilder() {
    }

    static BlockState mc(String name) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
        return b == Blocks.AIR && !name.equals("air") ? Blocks.STONE.defaultBlockState() : b.defaultBlockState();
    }

    static BlockState mod(String name) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, name));
        return b == Blocks.AIR ? null : b.defaultBlockState();
    }

    static BlockState facing(BlockState st, Direction d) {
        if (st == null) return null;
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return st.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        return st;
    }

    static BlockState leaves(String name) {
        BlockState st = mc(name);
        return st.hasProperty(BlockStateProperties.PERSISTENT) ? st.setValue(BlockStateProperties.PERSISTENT, true) : st;
    }

    // materials
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    static BlockState ASPHALT, LINE_Y, LINE_W, WALK, CURB, POST, LAMP, DECK, DECK_SLAB, PILLAR, BARRIER;

    private static void materials() {
        ASPHALT = mc("black_concrete");
        LINE_Y = mc("yellow_concrete");
        LINE_W = mc("white_concrete");
        WALK = mc("smooth_stone");
        CURB = mc("polished_andesite");
        POST = mc("andesite_wall");
        LAMP = mc("lantern");
        DECK = mc("polished_blackstone");
        DECK_SLAB = mc("polished_blackstone_slab");
        PILLAR = mc("stone_bricks");
        BARRIER = mc("stone_brick_wall");
    }

    /** Builds a city of n x n blocks centred on {@code center}; {@code done} gets a summary when it's all placed. */
    public static BuildQueue.Job build(ServerLevel level, BlockPos center, int n, java.util.function.Consumer<String> done) {
        materials();
        n = Math.max(2, Math.min(8, n));
        int span = n * P + ROAD;
        int x0 = center.getX() - span / 2, z0 = center.getZ() - span / 2;
        // load every chunk the city touches first, so the ground height and what's standing there are real
        for (int cx = (x0 - RAMP - 8) >> 4; cx <= (x0 + span + RAMP + 8) >> 4; cx++)
            for (int cz = (z0 - 8) >> 4; cz <= (z0 + span + 8) >> 4; cz++) level.getChunk(cx, cz);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ()) - 1;
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        lastSpan = span;
        lastLots.clear();
        lastCafe = null;
        lastSquares.clear();
        BuildQueue.Builder b = new BuildQueue.Builder(level);
        Random r = new Random(center.asLong() ^ 0x5EEDC17EL);

        // 1. clear the space above the ground (city, plus the highway ramps out past the edges)
        for (int x = x0 - RAMP - 6; x < x0 + span + RAMP + 6; x++) {
            for (int z = z0 - 3; z < z0 + span + 3; z++) {
                boolean inCity = x >= x0 - 1 && x <= x0 + span && z >= z0 - 3;
                boolean inRamp = z >= z0 - 3 && z < z0 + ROAD + 3;
                if (!inCity && !inRamp) continue;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                for (int y = g + 1; y < Math.min(top, g + 64); y++) if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) b.set(x, y, z, AIR);
            }
        }

        // 2. streets: every column of the grid
        for (int lx = 0; lx < span; lx++) {
            for (int lz = 0; lz < span; lz++) {
                int ix = lx % P, iz = lz % P;
                boolean rx = ix < ROAD, rz = iz < ROAD;
                if (!rx && !rz) continue;
                b.set(x0 + lx, g, z0 + lz, street(ix, iz, rx, rz, lx, lz));
                streetLight(b, x0 + lx, g, z0 + lz, ix, iz, rx, rz);
            }
        }

        // 3. the highway over the north avenue (local z 0..10), deck at +9, ramps down past both ends
        highway(b, x0, z0, g, span);

        // 4. the lots
        List<String> kinds = plan(n, r);
        for (int a = 0; a < n; a++) {
            for (int c = 0; c < n; c++) {
                String kind = kinds.get(a * n + c);
                int lx0 = x0 + a * P + ROAD, lz0 = z0 + c * P + ROAD;
                lastLots.add(kind);
                lot(b, kind, lx0, lz0, g, r);
            }
        }
        lastBlocks = b.size();
        final int lots = n * n;
        return b.submit(() -> {
            if (done != null) done.accept("Your city is ready: " + lots + " blocks of streets, a highway with ramps, apartments, offices, shops, a café, a park, a plaza and parking.");
        });
    }

    /** Which building goes on each lot: a park in the middle, the café next to it, a plaza, parking, then a mix. */
    static List<String> plan(int n, Random r) {
        String[] kinds = new String[n * n];
        int mid = (n / 2) * n + n / 2;
        kinds[mid] = "park";
        int cafe = mid - n >= 0 ? mid - n : mid + n;
        kinds[cafe] = "cafe";
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < kinds.length; i++) if (kinds[i] == null) free.add(i);
        java.util.Collections.shuffle(free, r);
        String[] specials = {"plaza", "parking", "shops", "apartments", "office", "houses"};
        int s = 0;
        for (int i : free) {
            if (s < specials.length) kinds[i] = specials[s++];
            else {
                int roll = r.nextInt(10);
                kinds[i] = roll < 3 ? "apartments" : roll < 5 ? "office" : roll < 8 ? "shops" : "houses";
            }
        }
        return java.util.Arrays.asList(kinds);
    }

    // ---------------------------------------------------------------- streets

    private static boolean walkBand(int i) {
        return i <= 1 || i >= ROAD - 2;
    }

    private static BlockState street(int ix, int iz, boolean rx, boolean rz, int lx, int lz) {
        if (rx && rz) return walkBand(ix) && walkBand(iz) ? WALK : ASPHALT; // the junction (its corners are sidewalk)
        int i = rx ? ix : iz;          // across the road
        int along = rx ? iz : ix;      // along the road, measured from the last junction's edge
        if (walkBand(i)) return (i == 1 || i == ROAD - 2) ? CURB : WALK;
        // crosswalks just outside each junction
        int fromJunction = along - ROAD, toJunction = P - 1 - along;
        if (fromJunction <= 2 || toJunction <= 2) return i % 2 == 0 ? LINE_W : ASPHALT;
        if (i == ROAD / 2) return (along / 3) % 2 == 0 ? LINE_Y : ASPHALT;
        return ASPHALT;
    }

    private static void streetLight(BuildQueue.Builder b, int x, int g, int z, int ix, int iz, boolean rx, boolean rz) {
        boolean pole;
        if (rx && rz) pole = (ix == 0 || ix == ROAD - 1) && (iz == 0 || iz == ROAD - 1);
        else {
            int i = rx ? ix : iz, along = rx ? iz : ix;
            pole = (i == 0 || i == ROAD - 1) && (along == ROAD + 7 || along == ROAD + 19);
        }
        if (!pole) return;
        for (int y = 1; y <= 3; y++) b.set(x, g + y, z, POST);
        b.set(x, g + 4, z, LAMP);
    }

    private static void highway(BuildQueue.Builder b, int x0, int z0, int g, int span) {
        for (int lx = -RAMP; lx < span + RAMP; lx++) {
            int h2; // deck height in half blocks
            if (lx < 0) h2 = Math.round((lx + RAMP) * (HIGHWAY_HEIGHT * 2f) / RAMP);
            else if (lx >= span) h2 = Math.round((span + RAMP - 1 - lx) * (HIGHWAY_HEIGHT * 2f) / RAMP);
            else h2 = HIGHWAY_HEIGHT * 2;
            boolean ramp = lx < 0 || lx >= span;
            int x = x0 + lx;
            for (int lz = -1; lz <= ROAD; lz++) {
                int z = z0 + lz;
                boolean edge = lz == -1 || lz == ROAD, median = lz == ROAD / 2;
                if (h2 <= 0) {
                    // the ramp has landed: plain road out past the city
                    b.set(x, g, z, edge ? CURB : ASPHALT);
                    continue;
                }
                int full = h2 / 2;
                boolean half = h2 % 2 == 1 && !edge && !median;
                int top = half ? g + full + 1 : g + full;
                if (ramp) {
                    b.set(x, g, z, ASPHALT);
                    for (int y = g + 1; y < g + full; y++) b.set(x, y, z, PILLAR); // the embankment
                    if (full >= 1) b.set(x, g + full, z, half ? PILLAR : (h2 % 2 == 1 ? DECK : DECK));
                    if (half) b.set(x, g + full + 1, z, DECK_SLAB);
                } else {
                    b.set(x, g + full, z, DECK);
                    // pillars on the sidewalks below, every 14 blocks
                    if (lx % 14 == 7 && (lz == 0 || lz == 1 || lz == ROAD - 2 || lz == ROAD - 1))
                        for (int y = g + 1; y < g + full; y++) b.set(x, y, z, PILLAR);
                }
                if (edge || median) {
                    b.set(x, top + 1, z, BARRIER);
                    if (median && lx % 14 == 0 && !ramp) {
                        for (int y = 2; y <= 3; y++) b.set(x, top + y, z, POST);
                        b.set(x, top + 4, z, LAMP);
                    }
                } else if (!ramp && (lz == 2 || lz == ROAD - 3) && Math.floorMod(lx, 4) < 2) {
                    b.set(x, top, z, LINE_W); // lane dashes
                }
            }
        }
    }

    // ---------------------------------------------------------------- lots

    private static void lot(BuildQueue.Builder b, String kind, int x0, int z0, int g, Random r) {
        switch (kind) {
            case "park" -> park(b, x0, z0, g, r);
            case "cafe" -> cafe(b, x0, z0, g);
            case "plaza" -> plaza(b, x0, z0, g, r);
            case "parking" -> parking(b, x0, z0, g);
            case "office" -> {
                pave(b, x0, z0, g, WALK);
                tower(b, x0 + 3, z0 + 3, CELL - 6, CELL - 6, g, 9 + r.nextInt(7), mc("gray_concrete"), mc("light_blue_stained_glass"), mc("gray_concrete"), mc("smooth_stone"), true);
                lounge(b, x0 + 3, z0 + 3, g);
                trees(b, x0, z0, g, r, 2);
            }
            case "apartments" -> {
                pave(b, x0, z0, g, WALK);
                String[] walls = {"white_concrete", "light_gray_concrete", "bricks", "terracotta", "pink_terracotta"};
                BlockState wall = mc(walls[r.nextInt(walls.length)]);
                tower(b, x0 + 2, z0 + 2, 10, CELL - 4, g, 5 + r.nextInt(4), wall, mc("glass"), mc("light_gray_concrete"), mc("smooth_stone"), false);
                lounge(b, x0 + 2, z0 + 2, g);
                tower(b, x0 + 14, z0 + 2, 10, CELL - 4, g, 4 + r.nextInt(4), wall, mc("glass"), mc("light_gray_concrete"), mc("smooth_stone"), false);
            }
            case "shops" -> {
                pave(b, x0, z0, g, WALK);
                String[] awnings = {"red_wool", "blue_wool", "green_wool", "pink_wool", "orange_wool", "purple_wool"};
                for (int k = 0; k < 3; k++)
                    shop(b, x0 + 1 + k * 8, z0 + 8, 7, CELL - 9, g, 1 + r.nextInt(2), mc(awnings[r.nextInt(awnings.length)]), r);
            }
            default -> houses(b, x0, z0, g, r);
        }
    }

    private static void pave(BuildQueue.Builder b, int x0, int z0, int g, BlockState st) {
        for (int x = x0; x < x0 + CELL; x++) for (int z = z0; z < z0 + CELL; z++) b.set(x, g, z, st);
    }

    /** A box building, 4 blocks a floor: corner trim, a window grid, ceiling lights, a door in the middle of the south wall. */
    static void tower(BuildQueue.Builder b, int x0, int z0, int w, int d, int g, int floors, BlockState wall, BlockState glass, BlockState trim,
                      BlockState floor, boolean curtainWall) {
        BlockState light = mc("sea_lantern");
        for (int f = 0; f < floors; f++) {
            int y0 = g + 1 + f * 4;
            for (int y = y0; y < y0 + 4; y++) {
                for (int x = x0; x < x0 + w; x++) {
                    for (int z = z0; z < z0 + d; z++) {
                        boolean ex = x == x0 || x == x0 + w - 1, ez = z == z0 || z == z0 + d - 1;
                        boolean edge = ex || ez, corner = ex && ez;
                        if (y == y0 + 3) {
                            if (edge) b.set(x, y, z, trim);
                            else b.set(x, y, z, (x - x0) % 4 == 2 && (z - z0) % 4 == 2 ? light : floor);
                            continue;
                        }
                        if (!edge) continue;
                        if (corner) {
                            b.set(x, y, z, trim);
                            continue;
                        }
                        int c = ez ? x - x0 : z - z0;
                        boolean window = curtainWall ? c % 4 != 0 : (c % 3 != 0 && y > y0);
                        b.set(x, y, z, window ? glass : wall);
                    }
                }
            }
        }
        int roof = g + 1 + floors * 4;
        for (int x = x0; x < x0 + w; x++) {
            b.set(x, roof, z0, trim);
            b.set(x, roof, z0 + d - 1, trim);
        }
        for (int z = z0; z < z0 + d; z++) {
            b.set(x0, roof, z, trim);
            b.set(x0 + w - 1, roof, z, trim);
        }
        // a little rooftop machinery
        b.set(x0 + 2, roof, z0 + 2, mc("iron_block"));
        b.set(x0 + 3, roof, z0 + 2, mc("iron_block"));
        // the front door, and a ladder up every floor just inside it
        int dx = x0 + w / 2, dz = z0 + d - 1;
        b.set(dx, g + 1, dz, AIR);
        b.set(dx, g + 2, dz, AIR);
        b.set(dx - 1, g + 1, dz, AIR);
        b.set(dx - 1, g + 2, dz, AIR);
        BlockState ladder = facing(mc("ladder"), Direction.SOUTH);
        for (int y = g + 1; y < roof; y++) b.set(x0 + 1, y, z0 + 1, ladder);
        for (int f = 1; f < floors + 1; f++) b.set(x0 + 1, g + f * 4, z0 + 1, ladder);
    }

    /** A little lobby lounge just inside a building: a two-seat couch, a coffee table, a plant and a lamp (her couch scenes work here). */
    static void lounge(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState couch = mod("couch"), table = mod("coffee_table"), plant = mod("potted_plant"), lamp = mod("floor_lamp");
        if (couch != null) {
            BlockState c = facing(couch, Direction.SOUTH);
            if (c.hasProperty(com.beckytidus.girlfriendmod.block.FurnitureBlock.ARMS)) {
                b.set(x0 + 3, g + 1, z0 + 2, c.setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.ARMS, com.beckytidus.girlfriendmod.block.FurnitureBlock.Arms.CW));
                b.set(x0 + 4, g + 1, z0 + 2, c.setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.ARMS, com.beckytidus.girlfriendmod.block.FurnitureBlock.Arms.CCW));
            } else {
                b.set(x0 + 3, g + 1, z0 + 2, c);
                b.set(x0 + 4, g + 1, z0 + 2, c);
            }
        }
        if (table != null) b.set(x0 + 3, g + 1, z0 + 4, facing(table, Direction.SOUTH));
        if (plant != null) b.set(x0 + 6, g + 1, z0 + 2, plant);
        if (lamp != null) b.set(x0 + 2, g + 1, z0 + 2, lamp);
    }

    static void shop(BuildQueue.Builder b, int x0, int z0, int w, int d, int g, int floors, BlockState awning, Random r) {
        tower(b, x0, z0, w, d, g, floors, mc("white_concrete"), mc("glass"), mc("light_gray_concrete"), mc("smooth_stone"), false);
        // a big shop window across the front, and a striped awning over it
        int fz = z0 + d - 1;
        for (int x = x0 + 1; x < x0 + w - 1; x++) {
            boolean door = x == x0 + w / 2 || x == x0 + w / 2 - 1;
            b.set(x, g + 1, fz, door ? AIR : mc("glass"));
            b.set(x, g + 2, fz, door ? AIR : mc("glass"));
            b.set(x, g + 3, fz, mc("glass"));
        }
        for (int x = x0; x < x0 + w; x++) b.set(x, g + 4, fz + 1, (x - x0) % 2 == 0 ? awning : mc("white_wool"));
        // shelves inside
        BlockState shelf = mod("wall_shelf");
        for (int x = x0 + 2; x < x0 + w - 2; x += 2) b.set(x, g + 1, z0 + 2, shelf != null ? facing(shelf, Direction.SOUTH) : mc("barrel"));
    }

    private static void cafe(BuildQueue.Builder b, int x0, int z0, int g) {
        pave(b, x0, z0, g, mc("polished_granite"));
        int w = CELL - 6, d = 14, bx = x0 + 3, bz = z0 + 4;
        shop(b, bx, bz, w, d, g, 1, mc("pink_wool"), new Random(1));
        // inside: tables with chairs, the counter with the coffee maker, plants
        BlockState table = mod("dinner_table"), chair = mod("dining_chair"), counter = mod("kitchen_counter"), coffee = mod("coffee_maker"), plant = mod("potted_plant");
        for (int k = 0; k < 3; k++) {
            int tx = bx + 4 + k * 6, tz = bz + 7;
            if (table != null) b.set(tx, g + 1, tz, table);
            if (chair != null) {
                b.set(tx - 1, g + 1, tz, facing(chair, Direction.EAST));
                b.set(tx + 1, g + 1, tz, facing(chair, Direction.WEST));
            }
        }
        for (int x = bx + 2; x < bx + w - 2; x++) {
            if (counter != null) b.set(x, g + 1, bz + 3, facing(counter, Direction.SOUTH));
        }
        if (coffee != null) b.set(bx + w / 2, g + 2, bz + 3, facing(coffee, Direction.SOUTH));
        if (plant != null) {
            b.set(bx + 1, g + 1, bz + d - 2, plant);
            b.set(bx + w - 2, g + 1, bz + d - 2, plant);
        }
        // outdoor tables on the patio in front
        BlockState patio = mod("patio_set");
        for (int k = 0; k < 3; k++) {
            int px = bx + 3 + k * 6, pz = bz + d + 3;
            b.set(px, g + 1, pz, patio != null ? patio : mc("oak_fence"));
        }
        trees(b, x0, z0, g, new Random(7), 2);
        lastCafe = new BlockPos(bx + w / 2, g + 1, bz + d);
    }

    private static void park(BuildQueue.Builder b, int x0, int z0, int g, Random r) {
        pave(b, x0, z0, g, mc("grass_block"));
        int mx = x0 + CELL / 2, mz = z0 + CELL / 2;
        for (int k = 0; k < CELL; k++) {
            for (int t = -1; t <= 0; t++) {
                b.set(x0 + k, g, mz + t, mc("dirt_path"));
                b.set(mx + t, g, z0 + k, mc("dirt_path"));
            }
        }
        fountain(b, mx, mz, g);
        lastSquares.add(new BlockPos(mx, g + 1, mz));
        // trees and flowers in the four corners
        int[][] spots = {{4, 4}, {9, 5}, {5, 10}, {CELL - 5, 4}, {CELL - 10, 6}, {4, CELL - 5}, {10, CELL - 4}, {CELL - 5, CELL - 5}, {CELL - 9, CELL - 9}};
        for (int[] s : spots) tree(b, x0 + s[0], z0 + s[1], g, r.nextInt(3) == 0 ? "birch" : r.nextInt(4) == 0 ? "cherry" : "oak", 4 + r.nextInt(2));
        String[] flowers = {"poppy", "dandelion", "oxeye_daisy", "cornflower", "allium", "azure_bluet", "pink_tulip", "lily_of_the_valley"};
        for (int i = 0; i < 40; i++) {
            int x = x0 + 1 + r.nextInt(CELL - 2), z = z0 + 1 + r.nextInt(CELL - 2);
            if (Math.abs(x - mx) <= 3 || Math.abs(z - mz) <= 3) continue;
            if (free(b, x, g + 1, z)) b.set(x, g + 1, z, mc(flowers[r.nextInt(flowers.length)]));
        }
        // benches facing the paths, and lamps
        BlockState bench = mc("oak_stairs");
        for (int k : new int[]{4, CELL - 5}) {
            b.set(x0 + k, g + 1, mz - 2, facing(bench, Direction.SOUTH));
            b.set(x0 + k, g + 1, mz + 1, facing(bench, Direction.NORTH));
            b.set(mx - 2, g + 1, z0 + k, facing(bench, Direction.EAST));
            b.set(mx + 1, g + 1, z0 + k, facing(bench, Direction.WEST));
        }
        for (int[] c : new int[][]{{-3, -3}, {2, -3}, {-3, 2}, {2, 2}}) {
            for (int y = 1; y <= 3; y++) b.set(mx + c[0], g + y, mz + c[1], POST);
            b.set(mx + c[0], g + 4, mz + c[1], LAMP);
        }
    }

    private static void fountain(BuildQueue.Builder b, int mx, int mz, int g) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean ring = Math.abs(x) == 2 || Math.abs(z) == 2;
                b.set(mx + x, g, mz + z, ring ? mc("stone_bricks") : mc("water"));
                b.set(mx + x, g - 1, mz + z, mc("stone_bricks"));
                if (ring) b.set(mx + x, g + 1, mz + z, mc("stone_brick_slab"));
            }
        }
        b.set(mx, g, mz, mc("chiseled_stone_bricks"));
        b.set(mx, g + 1, mz, mc("chiseled_stone_bricks"));
        b.set(mx, g + 2, mz, mc("sea_lantern"));
    }

    private static void plaza(BuildQueue.Builder b, int x0, int z0, int g, Random r) {
        for (int x = x0; x < x0 + CELL; x++)
            for (int z = z0; z < z0 + CELL; z++) b.set(x, g, z, ((x - x0) / 3 + (z - z0) / 3) % 2 == 0 ? mc("smooth_stone") : mc("polished_andesite"));
        int mx = x0 + CELL / 2, mz = z0 + CELL / 2;
        fountain(b, mx, mz, g);
        lastSquares.add(new BlockPos(mx, g + 1, mz));
        BlockState plant = mod("potted_plant");
        for (int[] c : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
            b.set(mx + c[0], g + 1, mz + c[1], plant != null ? plant : mc("potted_azalea_bush"));
            for (int y = 1; y <= 3; y++) b.set(mx + c[0] / 2, g + y, mz + c[1] / 2, POST);
            b.set(mx + c[0] / 2, g + 4, mz + c[1] / 2, LAMP);
        }
        BlockState bench = mc("spruce_stairs");
        for (int k = -2; k <= 2; k++) {
            b.set(mx + k, g + 1, mz - 5, facing(bench, Direction.SOUTH));
            b.set(mx + k, g + 1, mz + 5, facing(bench, Direction.NORTH));
        }
        trees(b, x0, z0, g, r, 4);
    }

    private static void parking(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + CELL; x++) {
            for (int z = z0; z < z0 + CELL; z++) {
                int lx = x - x0, lz = z - z0;
                boolean stripe = (lz < 7 || lz > CELL - 8) && lx % 3 == 0 && lx > 0 && lx < CELL - 1;
                b.set(x, g, z, stripe ? LINE_W : mc("gray_concrete"));
            }
        }
        // a booth and lamps
        for (int y = 1; y <= 3; y++) b.set(x0 + 1, g + y, z0 + CELL / 2, POST);
        b.set(x0 + 1, g + 4, z0 + CELL / 2, LAMP);
        for (int y = 1; y <= 3; y++) b.set(x0 + CELL - 2, g + y, z0 + CELL / 2, POST);
        b.set(x0 + CELL - 2, g + 4, z0 + CELL / 2, LAMP);
    }

    private static void houses(BuildQueue.Builder b, int x0, int z0, int g, Random r) {
        pave(b, x0, z0, g, mc("grass_block"));
        String[][] styles = {{"oak_planks", "stripped_oak_log"}, {"bricks", "stone_bricks"}, {"birch_planks", "stripped_birch_log"}, {"spruce_planks", "stripped_spruce_log"},
            {"white_terracotta", "pink_terracotta"}};
        for (int k = 0; k < 2; k++) {
            String[] s = styles[r.nextInt(styles.length)];
            int hx = x0 + 2 + k * 13, hz = z0 + 5;
            tower(b, hx, hz, 10, 10, g, 2, mc(s[0]), mc("glass"), mc(s[1]), mc(s[0]), false);
            // a path to the door and a little fenced front garden with flowers
            for (int z = hz + 10; z < z0 + CELL; z++) b.set(hx + 4, g, z, mc("dirt_path"));
            for (int x = hx; x < hx + 10; x++) {
                if (x == hx + 4 || x == hx + 5) continue;
                b.set(x, g + 1, z0 + CELL - 1, mc("oak_fence"));
                if (r.nextInt(2) == 0) b.set(x, g + 1, hz + 11, mc(r.nextBoolean() ? "poppy" : "dandelion"));
            }
        }
        trees(b, x0, z0, g, r, 2);
    }

    private static void trees(BuildQueue.Builder b, int x0, int z0, int g, Random r, int count) {
        int[][] corners = {{1, 1}, {CELL - 2, 1}, {1, CELL - 2}, {CELL - 2, CELL - 2}};
        for (int i = 0; i < Math.min(count, 4); i++) tree(b, x0 + corners[i][0], z0 + corners[i][1], g, r.nextBoolean() ? "oak" : "birch", 4);
    }

    private static boolean free(BuildQueue.Builder b, int x, int y, int z) {
        BlockState st = b.get(x, y, z);
        return st == null || st.isAir();
    }

    static void tree(BuildQueue.Builder b, int x, int z, int g, String wood, int h) {
        b.set(x, g, z, mc("grass_block"));
        BlockState log = mc(wood + "_log"), leaf = leaves(wood + "_leaves");
        for (int y = 1; y <= h; y++) b.set(x, g + y, z, log);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                for (int dy = -1; dy <= 1; dy++) {
                    if (Math.abs(dx) + Math.abs(dz) + Math.abs(dy) > 3) continue;
                    if (dx == 0 && dz == 0 && dy <= 0) continue;
                    if (free(b, x + dx, g + h + dy, z + dz)) b.set(x + dx, g + h + dy, z + dz, leaf);
                }
        b.set(x, g + h + 2, z, leaf);
    }
}
