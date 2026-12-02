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
import java.util.function.Consumer;

/**
 * /girlfriend city: a whole city on flat ground, empty and quiet. A downtown of skyscrapers (glass curtain walls,
 * art deco piers, dark glass, banded and garden towers, some round, with setbacks, lit crowns and spires), a ring of
 * office towers and apartments around it, and shops, houses, little gardens and parking at the edges. A big central
 * park with a lake, a bridge, a gazebo, cherry trees and flower beds. Tree-lined streets with crosswalks and
 * streetlights, and elevated highways along the north and south sides with ramps down at both ends. Every floor is
 * lit, so it glows at night. Built one city block at a time (BuildQueue), so the game keeps running.
 */
public final class CityBuilder {
    public static final int CELL = 26, ROAD = 11, P = CELL + ROAD;
    public static final int HIGHWAY_HEIGHT = 9, RAMP = 40;
    /** The biggest city (blocks of streets each way): the world map's is nearly this, about a thousand blocks across. */
    public static final int MAX_SIZE = 28;

    // results of the last build, for the tests and the chat message
    public static BlockPos lastOrigin;
    public static int lastGround, lastSpan, lastBlocks, lastTallest, lastSkyscrapers;
    public static final List<String> lastLots = new ArrayList<>();
    /** Where the café's door is. */
    public static BlockPos lastCafe;
    /** The middle of the park and the plazas. */
    public static final List<BlockPos> lastSquares = new ArrayList<>();
    /** The middle of the central park. */
    public static BlockPos lastPark;
    /** The penthouse at the top of the tallest square tower: its floor's north-west inside corner, and how wide it is inside. */
    public static BlockPos lastPenthouse;
    /** The tallest square tower: lot corner x, z and its roof height (where the penthouse suite goes). */
    static int[] lastTopTower;
    /** Parking lots (north-west corner, ground level), to park cars in once the city is up. */
    public static final List<BlockPos> lastParking = new ArrayList<>();
    public static int penthouseSize;
    /** The casino lot's north-west corner at ground level (x0, ground, z0), or null. */
    public static BlockPos lastCasino;
    /** Every elevator pad put down (lobby and top floors). */
    public static final List<BlockPos> lastElevators = new ArrayList<>();

    private CityBuilder() {
    }

    /** Block names a builder asked for that this Minecraft doesn't have (they come out as stone). The tests want this empty. */
    public static final java.util.Set<String> UNKNOWN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static BlockState mc(String name) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
        if (b == Blocks.AIR && !name.equals("air")) {
            UNKNOWN.add(name);
            return Blocks.STONE.defaultBlockState();
        }
        return b.defaultBlockState();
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

    static void materials() {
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

    public static BuildQueue.Job build(ServerLevel level, BlockPos center, int n, Consumer<String> done) {
        return build(level, center, n, null, done);
    }

    /** Builds a city of n x n blocks centred on {@code center}; {@code progress} hears the percentage, {@code done} gets a summary. */
    public static BuildQueue.Job build(ServerLevel level, BlockPos center, int n, Consumer<Integer> progress, Consumer<String> done) {
        materials();
        final int size = Math.max(2, Math.min(MAX_SIZE, n));
        int span = size * P + ROAD;
        int x0 = center.getX() - span / 2, z0 = center.getZ() - span / 2;
        level.getChunk(center.getX() >> 4, center.getZ() >> 4);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ()) - 1;
        int sky = level.getMaxY() - 24 - g; // room for the tallest tower and its spire
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        lastSpan = span;
        lastLots.clear();
        lastCafe = null;
        lastSquares.clear();
        lastPark = null;
        lastPenthouse = null;
        lastTopTower = null;
        lastParking.clear();
        Garage.lastDriveway = null;
        Club.lastFloor = null;
        PenthouseSuite.lastOrigin = null;
        PenthouseSuite.lastSafe = null;
        lastCasino = null;
        lastElevators.clear();
        lastTallest = 0;
        lastSkyscrapers = 0;
        Random r = new Random(center.asLong() ^ 0x5EEDC17EL);

        // the central park: 2 x 2 blocks (with the streets between them) on a big city, one block on a small one
        int c = size / 2;
        int pa0 = size >= 6 ? c - 1 : c, pa1 = c;
        int[] park = {pa0 * P + ROAD, pa0 * P + ROAD, pa1 * P + ROAD + CELL, pa1 * P + ROAD + CELL}; // local x0, z0, x1, z1 (exclusive)
        String[] kinds = plan(size, pa0, pa1, r);
        long seed = r.nextLong();

        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        for (int tx = 0; tx <= size; tx++) {
            for (int tz = 0; tz <= size; tz++) {
                final int ftx = tx, ftz = tz;
                steps.add(b -> {
                    Random tr = new Random(seed ^ (ftx * 341873128712L + ftz * 132897987541L));
                    tile(b, level, x0, z0, g, span, ftx, ftz, park);
                    if (ftx < size && ftz < size) {
                        String kind = kinds[ftx * size + ftz];
                        if (!kind.equals("park")) lot(b, kind, x0 + ftx * P + ROAD, z0 + ftz * P + ROAD, g, tr, sky, distance(size, ftx, ftz));
                    }
                });
            }
        }
        steps.add(b -> bigPark(b, x0 + park[0], z0 + park[1], park[2] - park[0], park[3] - park[1], g, new Random(seed)));
        // the highways, a stretch at a time: over the north avenue and over the south one
        for (int from = -RAMP; from < span + RAMP; from += 48) {
            final int f = from;
            steps.add(b -> {
                highway(b, x0, z0, g, span, f, f + 48);
                highway(b, x0, z0 + size * P, g, span, f, f + 48);
            });
        }
        // last of all: the penthouse suite across the top of the tallest tower
        steps.add(b -> {
            if (lastTopTower == null) return;
            PenthouseSuite.build(b, lastTopTower[0], lastTopTower[1], lastTopTower[2] - 1);
            lastPenthouse = PenthouseSuite.lastOrigin.offset(9, 1, 2); // the saved spot is +3, +6 from this: the living room
        });
        for (String k : kinds) lastLots.add(k);
        final int cells = size * size;
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            lastBlocks = (int) Math.min(Integer.MAX_VALUE, job.placed());
            if (done != null) done.accept("Your city is ready: " + cells + " blocks, " + lastSkyscrapers + " skyscrapers (the tallest " + lastTallest
                + " blocks high), a central park with a lake, tree-lined streets and highways on both sides. It's empty and quiet, just for the two of you.");
        };
        return job;
    }

    /** What each block of the city is (for the city map), saved beside the world. */
    public static void saveLots(ServerLevel level) {
        if (lastLots.isEmpty()) return;
        try {
            java.nio.file.Files.writeString(level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_city_lots.txt"),
                String.join(",", lastLots));
        } catch (Exception ignored) {
        }
    }

    /** The saved lots, in build order (x-major), or empty if this city was built before they were saved. */
    public static List<String> loadLots(net.minecraft.server.MinecraftServer server) {
        try {
            String s = java.nio.file.Files.readString(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_city_lots.txt")).trim();
            return s.isEmpty() ? List.of() : List.of(s.split(","));
        } catch (Exception e) {
            return List.of();
        }
    }

    /** How far a block is from the middle of the city: 0 in the centre, 1 at the edge. */
    static double distance(int n, int a, int c) {
        double m = n / 2.0;
        return Math.max(Math.abs(a + 0.5 - m), Math.abs(c + 0.5 - m)) / m;
    }

    /** What goes on each block: skyscrapers in the middle, towers around them, low buildings and gardens at the edge. */
    static String[] plan(int n, int pa0, int pa1, Random r) {
        String[] kinds = new String[n * n];
        for (int a = pa0; a <= pa1; a++) for (int c = pa0; c <= pa1; c++) kinds[a * n + c] = "park";
        int cafeA = pa0, cafeC = pa1 + 1 < n ? pa1 + 1 : pa0 - 1;
        if (cafeC >= 0) kinds[cafeA * n + cafeC] = "cafe";
        // the casino (with its bar) just east of the park, or west on a tiny city
        int casA = pa1 + 1 < n ? pa1 + 1 : pa0 - 1;
        if (casA >= 0 && kinds[casA * n + pa0] == null) kinds[casA * n + pa0] = "casino";
        boolean plaza = false, parking = false;
        for (int a = 0; a < n; a++) {
            for (int c = 0; c < n; c++) {
                int i = a * n + c;
                if (kinds[i] != null) continue;
                double d = distance(n, a, c);
                int roll = r.nextInt(10);
                // (a big city: the skyscrapers in its heart, towers round them, then a wide ring of lower town)
                double core = n > 14 ? 0.3 : 0.45, mid = n > 14 ? 0.6 : 0.7;
                if (d <= core) kinds[i] = roll < 9 ? "sky" : "plaza";
                else if (d <= mid) kinds[i] = roll < 4 ? "office" : roll < 7 ? "apartments" : roll < 8 ? "sky" : roll < 9 ? "plaza" : "shops";
                else kinds[i] = roll < 3 ? "shops" : roll < 5 ? "apartments" : roll < 8 ? "houses" : roll < 9 ? "garden" : "parking";
                plaza |= kinds[i].equals("plaza");
                parking |= kinds[i].equals("parking");
            }
        }
        // at least one plaza and one parking lot somewhere
        for (int i = n * n - 1; i >= 0 && (!plaza || !parking); i--) {
            if (kinds[i].equals("houses") || kinds[i].equals("shops")) {
                if (!parking) {
                    kinds[i] = "parking";
                    parking = true;
                } else {
                    kinds[i] = "plaza";
                    plaza = true;
                }
            }
        }
        // the nightclub goes downtown-ish: the first office block (or shops)
        boolean club = false;
        for (String want : new String[]{"office", "shops", "apartments", "houses"}) {
            for (int i = 0; i < kinds.length && !club; i++) if (kinds[i].equals(want)) {
                kinds[i] = "club";
                club = true;
            }
        }
        // a gas station out toward the edge: the last garden or pair of houses
        for (int i = kinds.length - 1; i >= 0; i--) if (kinds[i].equals("garden") || kinds[i].equals("houses")) {
            kinds[i] = "gas";
            break;
        }
        // Pink Customs takes the first row of shops (or a pair of houses)
        boolean garage = false;
        for (String want : new String[]{"shops", "houses", "apartments", "garden"}) {
            for (int i = 0; i < kinds.length && !garage; i++) if (kinds[i].equals(want)) {
                kinds[i] = "customs";
                garage = true;
            }
        }
        return kinds;
    }

    // ---------------------------------------------------------------- one P x P tile: its streets, lights and trees

    private static void tile(BuildQueue.Builder b, ServerLevel level, int x0, int z0, int g, int span, int tx, int tz, int[] park) {
        int lx0 = tx * P, lz0 = tz * P, lx1 = Math.min(lx0 + P, span), lz1 = Math.min(lz0 + P, span);
        for (int cx = (x0 + lx0) >> 4; cx <= (x0 + lx1) >> 4; cx++) for (int cz = (z0 + lz0) >> 4; cz <= (z0 + lz1) >> 4; cz++) level.getChunk(cx, cz);
        // clear anything standing here (on a flat world there's nothing)
        for (int lx = lx0 - (tx == 0 ? 2 : 0); lx < lx1 + (lx1 == span ? 2 : 0); lx++) {
            for (int lz = lz0 - (tz == 0 ? 2 : 0); lz < lz1 + (lz1 == span ? 2 : 0); lz++) {
                int x = x0 + lx, z = z0 + lz;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                for (int y = g + 1; y < Math.min(top, g + 120); y++) if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) b.set(x, y, z, AIR);
            }
        }
        for (int lx = lx0; lx < lx1; lx++) {
            for (int lz = lz0; lz < lz1; lz++) {
                if (lx >= park[0] && lx < park[2] && lz >= park[1] && lz < park[3]) continue; // the park covers its inner streets
                int ix = lx % P, iz = lz % P;
                boolean rx = ix < ROAD, rz = iz < ROAD;
                if (!rx && !rz) continue;
                b.set(x0 + lx, g, z0 + lz, street(ix, iz, rx, rz, lx, lz));
                streetLight(b, x0 + lx, g, z0 + lz, ix, iz, rx, rz);
                streetTree(b, x0 + lx, g, z0 + lz, ix, iz, rx, rz);
            }
        }
    }

    /** Little trees along the sidewalks, between the streetlights. */
    private static void streetTree(BuildQueue.Builder b, int x, int g, int z, int ix, int iz, boolean rx, boolean rz) {
        if (rx && rz) return;
        int i = rx ? ix : iz, along = rx ? iz : ix;
        if ((i != 0 && i != ROAD - 1) || (along != ROAD + 3 && along != ROAD + 13 && along != ROAD + 25)) return;
        boolean cherry = ((x * 31 + z * 17) & 3) == 0;
        b.set(x, g, z, mc("grass_block"));
        BlockState log = mc(cherry ? "cherry_log" : "oak_log"), leaf = leaves(cherry ? "cherry_leaves" : "flowering_azalea_leaves");
        for (int y = 1; y <= 3; y++) b.set(x, g + y, z, log);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dy = 3; dy <= 5; dy++) {
                    if (dx == 0 && dz == 0 && dy == 3) continue;
                    if (Math.abs(dx) + Math.abs(dz) == 2 && dy != 4) continue;
                    if (free(b, x + dx, g + dy, z + dz)) b.set(x + dx, g + dy, z + dz, leaf);
                }
    }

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


    private static void highway(BuildQueue.Builder b, int x0, int z0, int g, int span, int from, int to) {
        for (int lx = Math.max(-RAMP, from); lx < Math.min(span + RAMP, to); lx++) {
            int h2; // deck height in half blocks
            if (lx < 0) h2 = Math.round((lx + RAMP) * (HIGHWAY_HEIGHT * 2f) / RAMP);
            else if (lx >= span) h2 = Math.round((span + RAMP - 1 - lx) * (HIGHWAY_HEIGHT * 2f) / RAMP);
            else h2 = HIGHWAY_HEIGHT * 2;
            boolean ramp = lx < 0 || lx >= span;
            int x = x0 + lx;
            for (int lz = -1; lz <= ROAD; lz++) {
                int z = z0 + lz;
                boolean edge = lz == -1 || lz == ROAD, median = lz == ROAD / 2 && !(lx < 0 || lx >= span); // no median wall on the ramps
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
        // a billboard at the back of the square and two drinks machines
        Ads.billboardOnLegs(b, mx, g, z0 + 3, Direction.SOUTH, r.nextInt(4), 3);
        BlockState vend = mod("vending_machine");
        if (vend != null) {
            b.set(x0 + 2, g + 1, mz, facing(vend, Direction.WEST));
            b.set(x0 + CELL - 3, g + 1, mz, facing(vend, Direction.EAST));
        }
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
    // ---------------------------------------------------------------- lots

    private static void lot(BuildQueue.Builder b, String kind, int x0, int z0, int g, Random r, int sky, double d) {
        switch (kind) {
            case "cafe" -> cafe(b, x0, z0, g);
            case "casino" -> casino(b, x0, z0, g);
            case "customs" -> Garage.build(b, x0, z0, g);
            case "club" -> Club.build(b, x0, z0, g);
            case "gas" -> GasStation.build(b, x0, z0, g);
            case "plaza" -> plaza(b, x0, z0, g, r);
            case "parking" -> {
                parking(b, x0, z0, g);
                lastParking.add(new BlockPos(x0, g, z0));
            }
            case "garden" -> garden(b, x0, z0, g, r);
            case "sky" -> {
                paveCore(b, x0, z0, g);
                // taller toward the middle
                int floors = 20 + (int) ((1 - d) * 26) + r.nextInt(10);
                floors = Math.min(floors, (sky - 20) / 4);
                skyscraper(b, x0, z0, g, floors, r);
            }
            case "office" -> {
                paveCore(b, x0, z0, g);
                int floors = Math.min(10 + r.nextInt(14), (sky - 10) / 4);
                midTower(b, x0, z0, g, floors, r);
            }
            case "apartments" -> {
                pave(b, x0, z0, g, WALK);
                String[] walls = {"white_concrete", "light_gray_concrete", "bricks", "terracotta", "pink_terracotta", "smooth_sandstone", "mud_bricks"};
                BlockState wall = mc(walls[r.nextInt(walls.length)]);
                tower(b, x0 + 2, z0 + 2, 10, CELL - 4, g, 5 + r.nextInt(5), wall, mc("glass"), mc("light_gray_concrete"), mc("smooth_stone"), false);
                lounge(b, x0 + 2, z0 + 2, g);
                tower(b, x0 + 14, z0 + 2, 10, CELL - 4, g, 4 + r.nextInt(5), wall, mc("glass"), mc("light_gray_concrete"), mc("smooth_stone"), false);
                balconies(b, x0 + 2, z0 + 2 + CELL - 4, 10, g, 5, r);
            }
            case "shops" -> {
                pave(b, x0, z0, g, WALK);
                String[] awnings = {"red_wool", "blue_wool", "green_wool", "pink_wool", "orange_wool", "purple_wool", "cyan_wool", "yellow_wool"};
                for (int k = 0; k < 3; k++)
                    shop(b, x0 + 1 + k * 8, z0 + 8, 7, CELL - 9, g, 1 + r.nextInt(2), mc(awnings[r.nextInt(awnings.length)]), r);
                for (int k = 0; k < 3; k++) planter(b, x0 + 4 + k * 8, z0 + CELL - 1, g, r);
            }
            default -> houses(b, x0, z0, g, r);
        }
    }

    private static void pave(BuildQueue.Builder b, int x0, int z0, int g, BlockState st) {
        for (int x = x0; x < x0 + CELL; x++) for (int z = z0; z < z0 + CELL; z++) b.set(x, g, z, st);
    }

    /** Downtown paving: a soft checker of light stone. */
    private static void paveCore(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + CELL; x++)
            for (int z = z0; z < z0 + CELL; z++) b.set(x, g, z, ((x - x0) / 2 + (z - z0) / 2) % 2 == 0 ? mc("smooth_stone") : mc("polished_diorite"));
    }

    /** A planter box with flowers. */
    private static void planter(BuildQueue.Builder b, int x, int z, int g, Random r) {
        String[] flowers = {"poppy", "dandelion", "oxeye_daisy", "cornflower", "allium", "azure_bluet", "pink_tulip", "lily_of_the_valley", "white_tulip"};
        b.set(x, g + 1, z, mc("grass_block"));
        b.set(x + 1, g + 1, z, mc("grass_block"));
        b.set(x, g + 2, z, mc(flowers[r.nextInt(flowers.length)]));
        b.set(x + 1, g + 2, z, mc(flowers[r.nextInt(flowers.length)]));
    }

    /** Little balconies with railings down the front of an apartment block. */
    private static void balconies(BuildQueue.Builder b, int x0, int zFront, int w, int g, int floors, Random r) {
        for (int f = 1; f < floors; f++) {
            int y = g + 1 + f * 4;
            for (int k = 1; k < w - 1; k += 4) {
                for (int dx = 0; dx < 2; dx++) {
                    b.set(x0 + k + dx, y - 1, zFront + 1, mc("smooth_stone_slab"));
                    b.set(x0 + k + dx, y, zFront + 2, mc("iron_bars"));
                }
                if (r.nextInt(3) == 0) b.set(x0 + k, y, zFront + 1, mc("potted_azalea_bush"));
            }
        }
    }

    // ---------------------------------------------------------------- skyscrapers

    /** Which blocks a section covers: a rectangle or a circle. */
    private interface Shape {
        boolean in(int x, int z);
    }

    /** What the outside wall is made of at each spot. */
    private interface Facade {
        BlockState at(int x, int z, int dy, int floor, boolean corner);
    }

    private static Shape rect(int x0, int z0, int x1, int z1) {
        return (x, z) -> x >= x0 && x < x1 && z >= z0 && z < z1;
    }

    private static Shape circle(double cx, double cz, double rad) {
        return (x, z) -> (x + 0.5 - cx) * (x + 0.5 - cx) + (z + 0.5 - cz) * (z + 0.5 - cz) <= rad * rad;
    }

    /** Builds {@code floors} floors of a shape from {@code y0} up; returns the y just above its roof. */
    private static int section(BuildQueue.Builder b, Shape s, int bx0, int bz0, int bx1, int bz1, int y0, int floors, int floorBase, Facade facade,
                               BlockState trim, BlockState floor, BlockState light) {
        for (int x = bx0; x < bx1; x++) {
            for (int z = bz0; z < bz1; z++) {
                if (!s.in(x, z)) continue;
                boolean nx = !s.in(x - 1, z) || !s.in(x + 1, z), nz = !s.in(x, z - 1) || !s.in(x, z + 1);
                boolean edge = nx || nz, corner = nx && nz;
                for (int f = 0; f < floors; f++) {
                    int fy = y0 + f * 4;
                    if (edge) {
                        for (int dy = 0; dy < 3; dy++) b.set(x, fy + dy, z, facade.at(x, z, dy, floorBase + f, corner));
                        b.set(x, fy + 3, z, trim);
                    } else {
                        // lights in a grid, and closer together just inside the windows so the city glows at night
                        boolean nearWall = !s.in(x - 2, z) || !s.in(x + 2, z) || !s.in(x, z - 2) || !s.in(x, z + 2);
                        boolean lit = nearWall ? Math.floorMod(x + z, 3) == 0 : Math.floorMod(x, 5) == 2 && Math.floorMod(z, 5) == 2;
                        b.set(x, fy + 3, z, lit ? light : floor);
                    }
                }
                if (edge) b.set(x, y0 + floors * 4, z, trim); // the parapet
            }
        }
        return y0 + floors * 4;
    }

    /** A downtown tower: a podium, a tall shaft, a setback, a crown and a spire, in one of six looks. */
    static void skyscraper(BuildQueue.Builder b, int x0, int z0, int g, int floors, Random r) {
        int style = r.nextInt(6);
        boolean round = r.nextInt(4) == 0;
        String[] glassColors = {"light_blue_stained_glass", "cyan_stained_glass", "gray_stained_glass", "glass", "white_stained_glass", "blue_stained_glass"};
        BlockState glass = mc(glassColors[r.nextInt(glassColors.length)]);
        BlockState trim, pier;
        Facade facade;
        switch (style) {
            case 0 -> { // glass curtain wall with thin mullions
                trim = mc("light_gray_concrete");
                pier = trim;
                facade = (x, z, dy, f, corner) -> corner || Math.floorMod(x + z, 4) == 0 ? pier : glass;
            }
            case 1 -> { // art deco: stone piers, dark windows, spandrel bands
                trim = mc("smooth_quartz");
                pier = mc("quartz_pillar");
                BlockState dark = mc("gray_stained_glass"), band = mc("chiseled_quartz_block");
                facade = (x, z, dy, f, corner) -> corner || Math.floorMod(x + z, 3) == 0 ? pier : dy == 0 ? (f % 5 == 0 ? band : trim) : dark;
            }
            case 2 -> { // dark glass, black frame
                trim = mc("black_concrete");
                pier = mc("gray_concrete");
                BlockState black = mc("black_stained_glass");
                facade = (x, z, dy, f, corner) -> corner ? trim : Math.floorMod(x + z, 5) == 0 ? pier : black;
            }
            case 3 -> { // white bands and ribbon windows
                trim = mc("white_concrete");
                pier = trim;
                facade = (x, z, dy, f, corner) -> corner || dy == 0 ? trim : glass;
            }
            case 4 -> { // garden tower: green spandrels every other floor
                trim = mc("smooth_stone");
                pier = mc("stripped_birch_log");
                BlockState green = leaves("flowering_azalea_leaves");
                facade = (x, z, dy, f, corner) -> corner ? pier : dy == 0 && f % 2 == 0 ? green : dy == 0 ? trim : glass;
            }
            default -> { // pale stone and green-blue copper
                trim = mc("smooth_quartz");
                pier = mc("waxed_oxidized_cut_copper");
                BlockState teal = mc("light_blue_stained_glass");
                facade = (x, z, dy, f, corner) -> corner || Math.floorMod(x + z, 4) == 0 ? pier : (f % 6 == 0 && dy == 0 ? trim : teal);
            }
        }
        BlockState floorB = mc("smooth_stone"), light = mc("sea_lantern");
        // the podium: three floors, nearly the whole lot, a tall glass lobby
        int y = g + 1;
        Facade lobby = (x, z, dy, f, corner) -> corner ? pier : f == 0 ? mc("glass") : facade.at(x, z, dy, f, false);
        int px0 = x0 + 1, pz0 = z0 + 1, px1 = x0 + CELL - 1, pz1 = z0 + CELL - 1;
        y = section(b, rect(px0, pz0, px1, pz1), px0, pz0, px1, pz1, y, 3, 0, lobby, trim, floorB, light);
        // doors in the middle of the north and south sides
        for (int dx = -1; dx <= 0; dx++) for (int dy = 0; dy < 2; dy++) {
            b.set(x0 + CELL / 2 + dx, g + 1 + dy, pz1 - 1, AIR);
            b.set(x0 + CELL / 2 + dx, g + 1 + dy, pz0, AIR);
        }
        lounge(b, px0 + 2, pz0 + 2, g);
        // a little roof garden on the podium
        for (int[] c : new int[][]{{px0 + 1, pz0 + 1}, {px1 - 3, pz0 + 1}, {px0 + 1, pz1 - 2}, {px1 - 3, pz1 - 2}}) planter(b, c[0], c[1], y - 2, r);
        double cx = x0 + CELL / 2.0, cz = z0 + CELL / 2.0;
        int f1 = Math.max(6, (int) (floors * 0.6) - 3), f2 = Math.max(3, (int) (floors * 0.25)), f3 = Math.max(2, floors - 3 - f1 - f2);
        int[] insets = {3, 5, 7};
        int[] counts = {f1, f2, f3};
        int[] starts = new int[3];
        int base = 3;
        for (int k = 0; k < 3; k++) {
            starts[k] = y;
            int in = insets[k];
            Shape s = round ? circle(cx, cz, CELL / 2.0 - in) : rect(x0 + in, z0 + in, x0 + CELL - in, z0 + CELL - in);
            y = section(b, s, x0 + in - 1, z0 + in - 1, x0 + CELL - in + 1, z0 + CELL - in + 1, y, counts[k], base, facade, trim, floorB, light);
            base += counts[k];
            // lit corners on each setback
            if (k < 2 && !round) for (int[] c : new int[][]{{x0 + in, z0 + in}, {x0 + CELL - in - 1, z0 + in}, {x0 + in, z0 + CELL - in - 1}, {x0 + CELL - in - 1, z0 + CELL - in - 1}})
                b.set(c[0], y, c[1], mc("pearlescent_froglight"));
        }
        // big video walls on two opposite faces of the first section (night-city style)
        if (!round && counts[0] * 4 >= 22) {
            int vy = starts[0] + 4, c = CELL / 2;
            if (r.nextBoolean()) {
                Ads.board(b, "video_wall", x0 + c, vy, z0 + CELL - 3, Direction.SOUTH, r.nextInt(3));
                Ads.board(b, "video_wall", x0 + c - 1, vy, z0 + 2, Direction.NORTH, r.nextInt(3));
            } else {
                Ads.board(b, "video_wall", x0 + CELL - 3, vy, z0 + c - 1, Direction.EAST, r.nextInt(3));
                Ads.board(b, "video_wall", x0 + 2, vy, z0 + c, Direction.WEST, r.nextInt(3));
            }
        }
        // elevator pads in the same spot on the lobby floor and on the top floor of each section
        BlockState pad = mod("elevator");
        if (pad != null) {
            int ex = x0 + 9, ez = z0 + 9;
            b.set(ex, g, ez, pad);
            lastElevators.add(new BlockPos(ex, g, ez));
            for (int k = 0; k < 3; k++) {
                int top = starts[k] + (counts[k] - 1) * 4 - 1;
                b.set(ex, top, ez, pad);
                lastElevators.add(new BlockPos(ex, top, ez));
            }
        }
        // the tallest square tower's setback top floor is the penthouse (furnished once the city's done)
        int penthouseFloor = starts[1] + (counts[1] - 1) * 4;
        if (!round && (lastPenthouse == null || penthouseFloor > lastPenthouse.getY())) {
            lastPenthouse = new BlockPos(x0 + 6, penthouseFloor, z0 + 6);
            penthouseSize = CELL - 12;
        }
        // the tallest square tower gets the penthouse suite on top (built once the whole city is up)
        if (!round && (lastTopTower == null || y > lastTopTower[2])) lastTopTower = new int[]{x0, z0, y};
        // the crown: a lit ring and a spire, or a helipad
        int mx = x0 + CELL / 2, mz = z0 + CELL / 2;
        if (r.nextInt(3) == 0) {
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) b.set(mx + dx, y - 1, mz + dz, mc("gray_concrete"));
            for (int k = -2; k <= 2; k++) {
                b.set(mx - 2, y - 1, mz + k, LINE_W);
                b.set(mx + 2, y - 1, mz + k, LINE_W);
                b.set(mx + k, y - 1, mz, LINE_W);
            }
            for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) b.set(mx + c[0], y, mz + c[1], mc("ochre_froglight"));
        } else {
            int spire = 6 + r.nextInt(12);
            for (int dy = 0; dy < 3; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(mx + dx, y + dy, mz + dz, trim);
            for (int dy = 3; dy < spire; dy++) b.set(mx, y + dy, mz, mc(dy < spire / 2 ? "chiseled_quartz_block" : "iron_bars"));
            b.set(mx, y + spire, mz, mc("end_rod"));
            y += spire;
        }
        lastSkyscrapers++;
        lastTallest = Math.max(lastTallest, y - g);
    }

    /** A mid-rise office tower with one setback. */
    static void midTower(BuildQueue.Builder b, int x0, int z0, int g, int floors, Random r) {
        String[][] looks = {{"gray_concrete", "light_blue_stained_glass"}, {"white_concrete", "glass"}, {"bricks", "glass"}, {"light_gray_concrete", "cyan_stained_glass"},
            {"polished_andesite", "gray_stained_glass"}};
        String[] look = looks[r.nextInt(looks.length)];
        BlockState trim = mc(look[0]), glass = mc(look[1]);
        Facade f = (x, z, dy, fl, corner) -> corner || Math.floorMod(x + z, 3) == 0 ? trim : glass;
        int lower = Math.max(3, floors * 2 / 3);
        int y = section(b, rect(x0 + 3, z0 + 3, x0 + CELL - 3, z0 + CELL - 3), x0 + 2, z0 + 2, x0 + CELL - 2, z0 + CELL - 2, g + 1, lower, 0, f, trim,
            mc("smooth_stone"), mc("sea_lantern"));
        y = section(b, rect(x0 + 5, z0 + 5, x0 + CELL - 5, z0 + CELL - 5), x0 + 4, z0 + 4, x0 + CELL - 4, z0 + CELL - 4, y, floors - lower, lower, f, trim,
            mc("smooth_stone"), mc("sea_lantern"));
        for (int dx = -1; dx <= 0; dx++) for (int dy = 0; dy < 2; dy++) b.set(x0 + CELL / 2 + dx, g + 1 + dy, z0 + CELL - 4, AIR);
        lounge(b, x0 + 3, z0 + 3, g);
        b.set(x0 + 6, y, z0 + 6, mc("iron_block"));
        b.set(x0 + 7, y, z0 + 6, mc("iron_block"));
        Direction[] ways = {Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST};
        Direction way = ways[r.nextInt(4)];
        int c = CELL / 2, edge = CELL - 7;
        int bx = way == Direction.EAST ? x0 + edge : way == Direction.WEST ? x0 + 6 : x0 + c;
        int bz = way == Direction.SOUTH ? z0 + edge : way == Direction.NORTH ? z0 + 6 : z0 + c;
        Ads.billboardOnLegs(b, bx, y, bz, way, r.nextInt(4), 2);
        trees(b, x0, z0, g, r, 4);
        lastTallest = Math.max(lastTallest, y - g);
    }

    // ---------------------------------------------------------------- the casino

    private static final String[] LETTERS = {
        "111100100100111", // C
        "010101111101101", // A
        "111100111001111", // S
        "111010010010111", // I
        "110101101101101", // N
        "111101101101111"  // O
    };

    /** The casino: black walls with a gold band, pink neon along the roof, CASINO in lights over a glass front, a red carpet in. */
    static void casino(BuildQueue.Builder b, int x0, int z0, int g) {
        lastCasino = new BlockPos(x0, g, z0);
        BlockState wall = mc("black_concrete"), gold = mc("gold_block"), neon = mc("pearlescent_froglight"), glass = mc("purple_stained_glass");
        BlockState light = mc("pearlescent_froglight"), ceiling = mc("black_concrete");
        int bx0 = x0 + 1, bz0 = z0 + 1, bx1 = x0 + CELL - 2, bz1 = z0 + CELL - 2; // walls on these lines (inclusive)
        // the floor outside: dark paving; inside: a red and black checker
        for (int x = x0; x < x0 + CELL; x++) for (int z = z0; z < z0 + CELL; z++) b.set(x, g, z, mc("polished_blackstone"));
        for (int x = bx0 + 1; x < bx1; x++) for (int z = bz0 + 1; z < bz1; z++) b.set(x, g, z, ((x + z) & 1) == 0 ? mc("red_wool") : mc("black_wool"));
        for (int y = g + 1; y <= g + 10; y++) {
            for (int x = bx0; x <= bx1; x++) {
                for (int z = bz0; z <= bz1; z++) {
                    boolean edge = x == bx0 || x == bx1 || z == bz0 || z == bz1;
                    if (!edge) {
                        if (y == g + 10) b.set(x, y, z, Math.floorMod(x - bx0, 4) == 2 && Math.floorMod(z - bz0, 4) == 2 ? light : ceiling);
                        continue;
                    }
                    boolean front = z == bz1;
                    BlockState st = wall;
                    if (y == g + 10) st = neon;                                                 // pink neon along the roof line
                    else if (!front && y == g + 5) st = gold;                                    // a gold band
                    else if (!front && y >= g + 2 && y <= g + 4 && ((x + z) & 1) == 0) st = glass; // tinted windows
                    else if (front && y <= g + 4) st = (x == bx0 || x == bx1) ? gold : mc("glass");  // a glass front
                    b.set(x, y, z, st);
                }
            }
        }
        // CASINO in lights over the door (rows g+9 down to g+5)
        for (int li = 0; li < LETTERS.length; li++) {
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 3; col++) {
                    if (LETTERS[li].charAt(row * 3 + col) == '1') b.set(bx0 + 1 + li * 4 + col - 1 + 1, g + 9 - row, bz1, neon);
                }
            }
        }
        // the doors, and a red carpet out to the street with lamps either side
        int mx = x0 + CELL / 2;
        for (int x = mx - 2; x <= mx + 1; x++) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, bz1, AIR);
        for (int z = bz1; z < z0 + CELL; z++) for (int x = mx - 2; x <= mx + 1; x++) b.set(x, g, z, mc("red_wool"));
        for (int side : new int[]{mx - 4, mx + 3}) {
            for (int y = 1; y <= 3; y++) b.set(side, g + y, bz1 + 1, mc("polished_blackstone_wall"));
            b.set(side, g + 4, bz1 + 1, mc("pearlescent_froglight"));
        }
        // lights inside the walls at the gold band
        for (int x = bx0 + 2; x < bx1; x += 4) b.set(x, g + 6, bz0, light);
    }

    /** Puts the games and the bar in (like a player placing each piece). Returns how many kinds went in. */
    public static int furnishCasino(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        return furnishCasinoAt(level, player, lastCasino);
    }

    /** The same, for a casino built at lot {@code c} (the Vegas strip has several). */
    public static int furnishCasinoAt(ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos c) {
        if (c == null) return 0;
        int ix = c.getX() + 2, iy = c.getY() + 1, iz = c.getZ() + 2; // inside corner
        List<int[]> spots = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        java.util.function.BiConsumer<int[], String> add = (a, id) -> {
            spots.add(new int[]{ix + a[0], iy + (a.length > 4 ? a[4] : 0), iz + a[1], a[2], a[3]});
            ids.add(id);
        };
        int S = Direction.SOUTH.get3DDataValue(), N = Direction.NORTH.get3DDataValue(), E = Direction.EAST.get3DDataValue(), W = Direction.WEST.get3DDataValue();
        for (int k = 3; k <= 17; k += 2) {
            add.accept(new int[]{0, k, E, 0}, "slot_machine");
            add.accept(new int[]{21, k, W, 0}, "slot_machine");
        }
        for (int k : new int[]{2, 4, 6}) add.accept(new int[]{k, 0, S, 0}, "arcade_cabinet");
        add.accept(new int[]{6, 6, S, 0}, "blackjack_table");
        add.accept(new int[]{14, 6, S, 0}, "blackjack_table");
        add.accept(new int[]{6, 11, S, 0}, "roulette_table");
        add.accept(new int[]{14, 11, S, 0}, "roulette_table");
        add.accept(new int[]{9, 15, S, 0}, "pool_table");
        // the bar along the north wall: counter, stools, a coffee machine for the mocktails, plants
        for (int k = 10; k <= 18; k++) add.accept(new int[]{k, 2, S, 0}, "kitchen_counter");
        for (int k = 10; k <= 18; k += 2) add.accept(new int[]{k, 3, N, 0}, "bar_stool");
        add.accept(new int[]{12, 2, S, 1, 1}, "coffee_maker");
        add.accept(new int[]{16, 2, S, 1, 1}, "potted_plant");
        add.accept(new int[]{2, 20, E, 0}, "love_jukebox");
        add.accept(new int[]{19, 20, W, 0}, "photo_booth");
        add.accept(new int[]{0, 20, S, 0}, "potted_plant");
        add.accept(new int[]{21, 20, S, 0}, "potted_plant");
        return com.beckytidus.girlfriendmod.util.DreamHouse.placeLikePlayer(level, player, spots, ids);
    }

    /** Where the girls on the casino floor hang out, and where the bartender stands. */
    public static BlockPos casinoFloor() {
        return lastCasino == null ? null : lastCasino.offset(13, 1, 12);
    }

    public static BlockPos casinoBar() {
        return lastCasino == null ? null : lastCasino.offset(2 + 14, 1, 2 + 1);
    }

    /** Where to stand to walk in: on the red carpet outside the doors. */
    public static BlockPos casinoDoor(BlockPos lot) {
        return lot.offset(CELL / 2, 1, CELL - 1);
    }

    /** A casino on its own, right where you are (when there's no city yet). */
    public static BuildQueue.Job buildCasino(ServerLevel level, BlockPos at, Runnable done) {
        materials();
        int x0 = at.getX() - CELL / 2, z0 = at.getZ() - CELL / 2;
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        steps.add(b -> {
            for (int x = x0 - 1; x <= x0 + CELL; x++) {
                for (int z = z0 - 1; z <= z0 + CELL; z++) {
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    for (int y = g + 1; y < Math.min(top, g + 40); y++) if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) b.set(x, y, z, AIR);
                    for (int y = g - 3; y < g; y++) if (level.getBlockState(new BlockPos(x, y, z)).isAir()) b.set(x, y, z, mc("stone"));
                }
            }
            casino(b, x0, z0, g);
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, null, null);
        job.done = done;
        return job;
    }

    /** Fills the parking lots with parked cars (random makes and colours, some bays empty). Returns how many. */
    public static int parkCars(ServerLevel level) {
        Random r = new Random();
        int n = 0;
        for (BlockPos lot : lastParking) {
            for (int k = 0; k <= 7; k++) {
                for (int row = 0; row < 2; row++) {
                    if (r.nextInt(10) < 4) continue;
                    int roll = r.nextInt(10);
                    var type = roll < 5 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : roll < 7 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR
                        : roll < 9 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN;
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, level);
                    double x = lot.getX() + 3 * k + 2.0, z = row == 0 ? lot.getZ() + 3.5 : lot.getZ() + CELL - 3.5;
                    car.snapTo(x, lot.getY() + 1, z, row == 0 ? 0f : 180f, 0f);
                    car.setYHeadRot(row == 0 ? 0f : 180f);
                    car.setColor(net.minecraft.world.item.DyeColor.values()[r.nextInt(16)]);
                    if (level.addFreshEntity(car)) n++;
                }
            }
        }
        return n;
    }

    /** Remembers the penthouse in the world folder, so /girlfriend penthouse works after a restart. */
    public static void savePenthouse(ServerLevel level) {
        if (lastPenthouse == null) return;
        try {
            java.nio.file.Files.writeString(level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_penthouse.txt"),
                level.dimension().toString() + "\n" + lastPenthouse.getX() + " " + lastPenthouse.getY() + " " + lastPenthouse.getZ());
        } catch (Exception ignored) {
        }
    }

    /** The saved penthouse spot to stand on (inside, by the couch), or null. */
    public static BlockPos loadPenthouse(net.minecraft.server.MinecraftServer server) {
        try {
            String[] lines = java.nio.file.Files.readString(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_penthouse.txt")).split("\n");
            String[] p = lines[1].trim().split(" ");
            return new BlockPos(Integer.parseInt(p[0]) + 3, Integer.parseInt(p[1]), Integer.parseInt(p[2]) + 6);
        } catch (Exception e) {
            return null;
        }
    }

    /** Furnishes the penthouse (like a player placing each piece) and returns how many kinds went in. */
    public static int furnishPenthouse(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        if (PenthouseSuite.lastOrigin != null) return PenthouseSuite.furnish(level, player);
        BlockPos o = lastPenthouse;
        if (o == null) return 0;
        List<int[]> spots = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        java.util.function.BiConsumer<int[], String> add = (a, id) -> {
            spots.add(new int[]{o.getX() + a[0], o.getY() + (a.length > 4 ? a[4] : 0), o.getZ() + a[1], a[2], a[3]});
            ids.add(id);
        };
        int S = Direction.SOUTH.get3DDataValue(), N = Direction.NORTH.get3DDataValue(), E = Direction.EAST.get3DDataValue(), W = Direction.WEST.get3DDataValue();
        // living area by the north windows
        add.accept(new int[]{5, 1, S, 0}, "couch");
        add.accept(new int[]{6, 1, S, 0}, "couch");
        add.accept(new int[]{7, 1, S, 0}, "couch");
        add.accept(new int[]{6, 3, S, 0}, "coffee_table");
        add.accept(new int[]{4, 1, S, 0}, "floor_lamp");
        add.accept(new int[]{8, 1, S, 0}, "potted_plant");
        add.accept(new int[]{6, 5, S, 0}, "rug");
        // the bedroom corner
        add.accept(new int[]{11, 1, S, 0}, "double_bed");
        add.accept(new int[]{13, 1, S, 0}, "nightstand");
        add.accept(new int[]{13, 5, W, 0}, "vanity");
        // kitchen along the south windows, and a dining table
        for (int k = 1; k <= 4; k++) add.accept(new int[]{k, 13, N, 0}, "kitchen_counter");
        add.accept(new int[]{2, 13, N, 1, 1}, "coffee_maker");
        add.accept(new int[]{7, 10, S, 0}, "dinner_table");
        add.accept(new int[]{6, 10, E, 0}, "dining_chair");
        add.accept(new int[]{8, 10, W, 0}, "dining_chair");
        add.accept(new int[]{0, 13, S, 0}, "potted_plant");
        add.accept(new int[]{13, 13, S, 0}, "potted_plant");
        return com.beckytidus.girlfriendmod.util.DreamHouse.placeLikePlayer(level, player, spots, ids);
    }

    // ---------------------------------------------------------------- parks

    /** The central park: hedges, a lake with a bridge, a gazebo, cherry trees, flower beds, lamps and benches. */
    private static void bigPark(BuildQueue.Builder b, int x0, int z0, int w, int d, int g, Random r) {
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) b.set(x, g, z, mc("grass_block"));
        int mx = x0 + w / 2, mz = z0 + d / 2;
        BlockState hedge = leaves("oak_leaves");
        // a hedge around the edge with an opening in the middle of each side
        for (int k = 0; k < Math.max(w, d); k++) {
            boolean gapX = Math.abs(x0 + k - mx) <= 2, gapZ = Math.abs(z0 + k - mz) <= 2;
            if (k < w && !gapX) {
                b.set(x0 + k, g + 1, z0, hedge);
                b.set(x0 + k, g + 1, z0 + d - 1, hedge);
            }
            if (k < d && !gapZ) {
                b.set(x0, g + 1, z0 + k, hedge);
                b.set(x0 + w - 1, g + 1, z0 + k, hedge);
            }
        }
        boolean big = w > CELL + 4;
        if (!big) {
            // a small city: the old park with its fountain
            fountain(b, mx, mz, g);
            for (int k = 0; k < w; k++) for (int t = -1; t <= 0; t++) {
                b.set(x0 + k, g, mz + t, mc("dirt_path"));
                b.set(mx + t, g, z0 + k, mc("dirt_path"));
            }
            fountain(b, mx, mz, g);
            for (int i = 0; i < 8; i++) tree(b, x0 + 3 + r.nextInt(w - 6), z0 + 3 + r.nextInt(d - 6), g, r.nextBoolean() ? "cherry" : "oak", 4 + r.nextInt(2));
            lastSquares.add(new BlockPos(mx, g + 1, mz));
            lastPark = new BlockPos(mx, g + 1, mz);
            return;
        }
        // the lake: an oval in the north half
        int lx = mx, lz = z0 + d / 3;
        double ra = w * 0.28, rb = d * 0.14;
        for (int x = x0 + 2; x < x0 + w - 2; x++) {
            for (int z = z0 + 2; z < z0 + d - 2; z++) {
                double e = (x - lx) * (x - lx) / (ra * ra) + (z - lz) * (z - lz) / (rb * rb);
                if (e <= 1) {
                    b.set(x, g, z, mc("water"));
                    b.set(x, g - 1, z, e < 0.6 ? mc("water") : mc("sand"));
                    b.set(x, g - 2, z, mc("sand"));
                } else if (e <= 1.25) b.set(x, g, z, mc("sand"));
                else if (e <= 1.55) b.set(x, g, z, mc("dirt_path"));
            }
        }
        // a wooden bridge across the lake, north to south
        for (int z = (int) (lz - rb - 2); z <= lz + rb + 2; z++) {
            for (int dx = -1; dx <= 1; dx++) b.set(lx + dx, g, z, mc("spruce_planks"));
            b.set(lx - 2, g + 1, z, mc("spruce_fence"));
            b.set(lx + 2, g + 1, z, mc("spruce_fence"));
        }
        b.set(lx - 2, g + 2, (int) lz, mc("lantern"));
        b.set(lx + 2, g + 2, (int) lz, mc("lantern"));
        // paths: from each gate to the middle
        for (int k = 0; k < w; k++) for (int t = -1; t <= 1; t++) if (b.get(x0 + k, g, mz + t) == null || !b.get(x0 + k, g, mz + t).is(Blocks.WATER))
            b.set(x0 + k, g, mz + t, mc("dirt_path"));
        for (int z = (int) (lz + rb + 2); z < z0 + d; z++) for (int t = -1; t <= 1; t++) b.set(mx + t, g, z, mc("dirt_path"));
        for (int z = z0; z < lz - rb - 1; z++) for (int t = -1; t <= 1; t++) b.set(mx + t, g, z, mc("dirt_path"));
        // the gazebo in the south half, on a little round plaza
        int gx = mx, gz = z0 + d * 3 / 4;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (dx * dx + dz * dz <= 18) b.set(gx + dx, g, gz + dz, mc("polished_andesite"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) b.set(gx + dx, g + 1, gz + dz, mc("oak_planks"));
        for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) for (int dy = 2; dy <= 4; dy++) b.set(gx + c[0], g + dy, gz + c[1], mc("stripped_oak_log"));
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) b.set(gx + dx, g + 5, gz + dz, mc("dark_oak_slab"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) + Math.abs(dz) <= 2) b.set(gx + dx, g + 6, gz + dz, mc("dark_oak_slab"));
        b.set(gx, g + 7, gz, mc("dark_oak_planks"));
        b.set(gx, g + 4, gz, mc("lantern").hasProperty(BlockStateProperties.HANGING) ? mc("lantern").setValue(BlockStateProperties.HANGING, true) : mc("lantern"));
        BlockState bench = mc("spruce_stairs");
        b.set(gx - 1, g + 2, gz - 1, facing(bench, Direction.SOUTH));
        b.set(gx + 1, g + 2, gz - 1, facing(bench, Direction.SOUTH));
        // a fountain where the paths cross
        fountain(b, mx, mz, g);
        lastSquares.add(new BlockPos(mx, g + 1, mz));
        lastPark = new BlockPos(mx, g + 1, mz);
        // cherry and oak trees, flower beds, lamps and benches
        String[] flowers = {"poppy", "dandelion", "oxeye_daisy", "cornflower", "allium", "azure_bluet", "pink_tulip", "lily_of_the_valley", "white_tulip", "orange_tulip"};
        for (int i = 0; i < w * d / 60; i++) {
            int x = x0 + 3 + r.nextInt(w - 6), z = z0 + 3 + r.nextInt(d - 6);
            BlockState here = b.get(x, g, z);
            if (here == null || !here.is(Blocks.GRASS_BLOCK) || Math.abs(x - mx) <= 3 || Math.abs(z - mz) <= 3) continue;
            if (Math.abs(x - gx) <= 6 && Math.abs(z - gz) <= 6) continue;
            tree(b, x, z, g, r.nextInt(3) == 0 ? "oak" : r.nextInt(3) == 0 ? "birch" : "cherry", 4 + r.nextInt(3));
        }
        for (int bed = 0; bed < 10; bed++) {
            int x = x0 + 4 + r.nextInt(w - 10), z = z0 + 4 + r.nextInt(d - 10);
            BlockState flower = mc(flowers[r.nextInt(flowers.length)]);
            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 2; dz++) {
                BlockState here = b.get(x + dx, g, z + dz);
                if (here != null && here.is(Blocks.GRASS_BLOCK) && free(b, x + dx, g + 1, z + dz)) b.set(x + dx, g + 1, z + dz, flower);
            }
        }
        for (int k = 6; k < w - 6; k += 10) {
            for (int[] spot : new int[][]{{x0 + k, mz - 3}, {x0 + k, mz + 3}}) {
                if (Math.abs(spot[0] - mx) <= 4) continue;
                for (int dy = 1; dy <= 3; dy++) b.set(spot[0], g + dy, spot[1], POST);
                b.set(spot[0], g + 4, spot[1], LAMP);
            }
            if (Math.abs(x0 + k + 4 - mx) > 4) {
                b.set(x0 + k + 4, g + 1, mz - 2, facing(bench, Direction.SOUTH));
                b.set(x0 + k + 4, g + 1, mz + 2, facing(bench, Direction.NORTH));
            }
        }
    }

    /** A small garden lot: grass, a path, trees, flowers and benches. */
    private static void garden(BuildQueue.Builder b, int x0, int z0, int g, Random r) {
        pave(b, x0, z0, g, mc("grass_block"));
        int mx = x0 + CELL / 2, mz = z0 + CELL / 2;
        for (int k = 0; k < CELL; k++) for (int t = -1; t <= 0; t++) b.set(x0 + k, g, mz + t, mc("gravel"));
        for (int i = 0; i < 6; i++) {
            int x = x0 + 2 + r.nextInt(CELL - 4), z = z0 + 2 + r.nextInt(CELL - 4);
            if (Math.abs(z - mz) <= 2) continue;
            tree(b, x, z, g, r.nextBoolean() ? "cherry" : "birch", 4 + r.nextInt(2));
        }
        for (int i = 0; i < 25; i++) {
            int x = x0 + 1 + r.nextInt(CELL - 2), z = z0 + 1 + r.nextInt(CELL - 2);
            if (Math.abs(z - mz) <= 2) continue;
            if (free(b, x, g + 1, z)) b.set(x, g + 1, z, mc(r.nextBoolean() ? "pink_tulip" : "oxeye_daisy"));
        }
        for (int k = 4; k < CELL - 4; k += 6) b.set(x0 + k, g + 1, mz - 2, facing(mc("birch_stairs"), Direction.SOUTH));
        for (int dy = 1; dy <= 3; dy++) b.set(mx, g + dy, mz + 2, POST);
        b.set(mx, g + 4, mz + 2, LAMP);
    }

}
