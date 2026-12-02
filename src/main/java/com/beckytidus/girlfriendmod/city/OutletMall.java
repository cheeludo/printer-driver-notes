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
 * Sunrise Outlets: a huge one-storey outlet mall, the racetrack kind. One long concourse runs round in a loop (two
 * straight arms joined by round ends) under a skylight, with shops on both sides of it all the way round, six
 * "neighbourhoods" each in their own colour (the floor's border, the shop signs, the big entrance arch outside), four
 * big anchor stores (a 30-screen cinema, an arcade, a sports store and a home store), the food court in the middle of
 * the loop under a glass dome, and parking all round with lamp posts and tree islands.
 * <p>
 * Everything is laid out from the loop: for any spot, how far along the loop it is (s) and how far out from the
 * concourse's middle line (d, outward positive). From the corner (x east, z south).
 */
public final class OutletMall {
    public static final int W = 720, D = 440;
    /** The loop: the arms' ends (x), the middle (z), the round ends' radius; the concourse's half-width, a shop's depth and width. */
    public static final int XA = 190, XB = 530, CZ = 220, R = 70, HALF = 7, SHOP = 24, UNIT = 20, ANCHOR = 56;
    public static final double LS = XB - XA, LOOP = 2 * LS + 2 * Math.PI * R;
    /** The six neighbourhoods' colours, round the loop. */
    static final String[] HOOD = {"pink", "cyan", "orange", "purple", "lime", "light_blue"};
    /** The four anchors: where along the loop they start and end, their names, and (for the tests) which is which. */
    static final double[][] ANCHORS = {{40, 150}, {220, 320}, {LS + Math.PI * R + 30, LS + Math.PI * R + 140}, {LS + Math.PI * R + 200, LS + Math.PI * R + 300}};
    static final String[] ANCHOR_NAMES = {"MEGAPLEX 30", "SPORTS DEPOT", "HOME & MORE", "GAME ZONE"};
    /** The six entrances (along the loop), between the anchors and on the round ends. */
    static final double[] ENTRANCES = {185, LS + Math.PI * R / 2, LS + Math.PI * R + 170, 2 * LS + Math.PI * R + Math.PI * R / 2, 16, LS + Math.PI * R + 16};
    static final String[] NAMES = {"LUNA", "NOVA", "PEARL", "BLOOM", "JEANS", "SHOES", "TOYS", "GIFTS", "TECH", "BAGS", "KIDS", "SPA", "CAFE", "PETS", "GOLD",
        "MUSIC", "BOOKS", "SOCKS", "HATS", "GAMES", "CANDY", "DENIM", "SPORT", "BEAUTY", "WATCH", "SURF", "SKATE", "TEA", "SWIM", "LINEN"};
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int shops, signs, entrances, anchors, tables, stalls, seats, lamps, parked, machines, kiosks;

    private OutletMall() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** Where a spot is from the loop: {s along it, d out from its middle line (outward positive)}. */
    public static double[] loop(double x, double z) {
        if (x >= XA && x <= XB) {
            if (z < CZ) return new double[]{x - XA, (CZ - R) - z};
            return new double[]{LS + Math.PI * R + (XB - x), z - (CZ + R)};
        }
        double cx = x > XB ? XB : XA, dx = x - cx, dz = z - CZ, r = Math.hypot(dx, dz);
        double a = Math.atan2(dz, dx); // (-pi..pi; 0 = east)
        if (x > XB) return new double[]{LS + R * (a + Math.PI / 2), r - R};
        double t = a < 0 ? a + 2 * Math.PI : a; // pi/2 .. 3pi/2 on the west end
        return new double[]{2 * LS + Math.PI * R + R * (t - Math.PI / 2), r - R};
    }

    /** Which neighbourhood a spot along the loop is in. */
    static int hood(double s) {
        return Math.floorMod((int) (s / (LOOP / HOOD.length)), HOOD.length);
    }

    static int anchorAt(double s) {
        for (int i = 0; i < ANCHORS.length; i++) if (s >= ANCHORS[i][0] && s < ANCHORS[i][1]) return i;
        return -1;
    }

    static boolean entranceAt(double s) {
        for (double e : ENTRANCES) if (Math.abs(s - e) <= 6) return true;
        return false;
    }

    /** The food court in the middle of the loop, and the two halls joining it to the concourse. */
    static boolean foodCourt(int lx, int lz) {
        return lx >= 315 && lx <= 405 && lz >= 186 && lz <= 254;
    }

    static boolean foodHall(int lx, int lz) {
        return lx >= 352 && lx <= 368 && lz > CZ - R && lz < CZ + R;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        shops = signs = entrances = anchors = tables = stalls = seats = lamps = parked = machines = kiosks = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 30, mc("gray_concrete"));
        for (int sx = 0; sx < W; sx += 12) {
            int a = sx;
            steps.add(b -> {
                for (int lx = a; lx < Math.min(W, a + 12); lx++) for (int lz = 0; lz < D; lz++) column(b, x0, z0, g, lx, lz);
            });
        }
        for (int i = 0; i < ANCHORS.length; i++) {
            int k = i;
            steps.add(b -> anchor(b, x0, z0, g, k));
        }
        for (int i = 0; i < ENTRANCES.length; i++) {
            int k = i;
            steps.add(b -> entrance(b, x0, z0, g, k));
        }
        steps.add(b -> foodCourtHall(b, x0, z0, g));
        steps.add(b -> shopSigns(b, x0, z0, g));
        steps.add(b -> concourseDetails(b, x0, z0, g));
        steps.add(b -> rooftops(b, x0, z0, g));
        steps.add(b -> {
            // the big sign out by the road (south side), on two pylons
            int cx = x0 + W / 2, z = z0 + D - 6;
            for (int x = cx - 34; x <= cx + 34; x++) for (int y = g + 8; y <= g + 16; y++) b.set(x, y, z, mc(y == g + 8 || y == g + 16 ? "orange_terracotta" : "white_concrete"));
            for (int x : new int[]{cx - 28, cx + 28}) for (int y = g + 1; y < g + 8; y++) b.set(x, y, z, mc("orange_terracotta"));
            Districts.sign(b, "SUNRISE OUTLETS", cx, g + 14, z + 1, Direction.SOUTH, 1, mc("orange_concrete"));
            Districts.sign(b, "SUNRISE OUTLETS", cx, g + 14, z - 1, Direction.NORTH, 1, mc("orange_concrete"));
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            parked = parkCars(level, x0, z0, g);
            Districts.save(level, "outlets", new BlockPos(x0 + W / 2, g + 1, z0 + D - 14), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    // ---------------------------------------------------------------- the ground plan, column by column

    static void column(BuildQueue.Builder b, int x0, int z0, int g, int lx, int lz) {
        int x = x0 + lx, z = z0 + lz;
        double[] sd = loop(lx + 0.5, lz + 0.5);
        double s = sd[0], d = sd[1], ad = Math.abs(d);
        int an = anchorAt(s);
        String hood = HOOD[hood(s)];
        if (an >= 0 && d > HALF && d <= HALF + ANCHOR) return;             // (the anchors are built on their own)
        if (foodCourt(lx, lz) || foodHall(lx, lz) && d < -HALF) return;     // (and the food court)
        if (ad <= HALF + 0.5) {
            // the concourse: patterned floor, a coloured border, open up to the roof, the skylight down the middle
            boolean border = ad > HALF - 1.5;
            int band = (int) Math.floor(s / 4);
            b.set(x, g, z, mc(border ? hood + "_terracotta" : Math.floorMod(band, 2) == 0 ? "white_concrete" : "light_gray_concrete"));
            for (int y = g + 1; y < g + 10; y++) b.set(x, y, z, CityBuilder.AIR);
            b.set(x, g + 10, z, mc(ad <= 2.5 ? "glass" : Math.floorMod((int) s, 12) == 0 && ad > 4 ? "sea_lantern" : "smooth_quartz"));
            b.set(x, g + 11, z, ad <= 2.5 ? CityBuilder.AIR : mc("smooth_stone_slab"));
            return;
        }
        if (ad <= HALF + 1 + SHOP) {
            // a shop: party walls between units, the glass front with a door, the sign band, the back wall, the roof
            boolean outer = d > 0;
            double u = Math.floorMod((int) Math.floor(s), UNIT) + (s - Math.floor(s));
            boolean party = u < 1;
            boolean front = ad <= HALF + 1.5, back = ad > HALF + SHOP;
            b.set(x, g, z, mc(Math.floorMod((int) s / UNIT, 3) == 0 ? "polished_andesite" : Math.floorMod((int) s / UNIT, 3) == 1 ? "birch_planks" : "smooth_stone"));
            for (int y = g + 1; y <= g + 7; y++) {
                BlockState st = CityBuilder.AIR;
                if (party) st = mc("white_concrete");
                else if (front) {
                    boolean door = u >= 8 && u < 12 && y <= g + 3;
                    st = door ? CityBuilder.AIR : y <= g + 4 ? mc("glass") : mc(hood + "_concrete");
                } else if (back) st = outer ? mc(y == g + 6 ? hood + "_terracotta" : "smooth_sandstone") : mc("light_gray_concrete");
                b.set(x, y, z, st);
            }
            b.set(x, g + 8, z, mc(back && outer ? "sandstone_wall" : "smooth_stone"));
            if (!party && !front && !back && Math.floorMod((int) s, 6) == 3 && Math.floorMod((int) ad, 6) == 3) b.set(x, g + 7, z, mc("ochre_froglight"));
            return;
        }
        if (d < 0) {
            // inside the loop, behind the inner shops: the stock rooms (a flat roof over them)
            b.set(x, g, z, mc("smooth_stone"));
            for (int y = g + 1; y <= g + 6; y++) b.set(x, y, z, CityBuilder.AIR);
            b.set(x, g + 7, z, mc("light_gray_concrete"));
            return;
        }
        parking(b, x, z, g, lx, lz, d);
    }

    /** The car park: bays in rows (white lines), the aisles between, lamp posts and tree islands on the middle lines. */
    static void parking(BuildQueue.Builder b, int x, int z, int g, int lx, int lz, double d) {
        if (d < HALF + SHOP + 6) { // a pavement right round the building
            b.set(x, g, z, mc("smooth_stone"));
            return;
        }
        int row = Math.floorMod(lz, 19), col = Math.floorMod(lx, 3);
        BlockState surf = mc("black_concrete");
        if (row <= 12 && row != 6 && col == 0) surf = mc("white_concrete");
        if (row == 6) {
            surf = mc("smooth_stone"); // the middle line between two rows of bays
            if (Math.floorMod(lx, 24) == 0) {
                for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z, mc(y < g + 7 ? "iron_bars" : "sea_lantern"));
                b.set(x, g + 7, z + 1, mc("sea_lantern"));
                b.set(x, g + 7, z - 1, mc("sea_lantern"));
                lamps++;
            } else if (Math.floorMod(lx, 48) == 12) {
                b.set(x, g, z, mc("grass_block"));
                CityBuilder.tree(b, x, z, g, "oak", 5);
                return;
            }
        }
        b.set(x, g, z, surf);
    }

    // ---------------------------------------------------------------- the anchors

    static void anchor(BuildQueue.Builder b, int x0, int z0, int g, int i) {
        double sa = ANCHORS[i][0], se = ANCHORS[i][1];
        String col = i == 0 ? "red" : i == 1 ? "green" : i == 2 ? "blue" : "magenta";
        int top = g + 13;
        int[] bb = box(sa, se, HALF, HALF + ANCHOR);
        // every column the anchor covers (from the concourse out), walls round it, its own big front on the car park
        for (int lx = bb[0]; lx <= bb[2]; lx++)
            for (int lz = bb[1]; lz <= bb[3]; lz++) {
                double[] sd = loop(lx + 0.5, lz + 0.5);
                double s = sd[0], d = sd[1];
                if (s < sa || s >= se || d <= HALF || d > HALF + ANCHOR) continue;
                int x = x0 + lx, z = z0 + lz;
                boolean front = d <= HALF + 1.5, back = d > HALF + ANCHOR - 1, side = s < sa + 1 || s >= se - 1;
                b.set(x, g, z, mc(i == 0 ? "red_concrete" : i == 3 ? "black_concrete" : "polished_andesite"));
                for (int y = g + 1; y < top; y++) {
                    BlockState st = CityBuilder.AIR;
                    if (front) st = Math.abs(s - (sa + se) / 2) < 5 && y <= g + 4 ? CityBuilder.AIR : y <= g + 5 ? mc("glass") : mc(col + "_concrete");
                    else if (back) st = Math.abs(s - (sa + se) / 2) < 6 && y <= g + 4 ? mc("glass") : y >= top - 4 ? mc(col + "_concrete") : mc("smooth_sandstone");
                    else if (side) st = mc("white_concrete");
                    b.set(x, y, z, st);
                }
                b.set(x, top, z, mc("smooth_stone"));
                if (!front && !back && !side && Math.floorMod((int) s, 8) == 4 && Math.floorMod((int) d, 8) == 4) b.set(x, top - 1, z, mc("sea_lantern"));
            }
        // the name, big, on the car park side and over the door inside
        double sm = (sa + se) / 2;
        boolean north = sm < LS;
        int cxl = (int) Math.round(north ? XA + sm : XB - (sm - LS - Math.PI * R));
        int outerZ = north ? (CZ - R) - HALF - ANCHOR : (CZ + R) + HALF + ANCHOR;
        Districts.sign(b, ANCHOR_NAMES[i], x0 + cxl, top - 1, z0 + outerZ + (north ? -1 : 1), north ? Direction.NORTH : Direction.SOUTH, 1, mc("white_concrete"));
        int innerZ = north ? (CZ - R) - HALF - 1 : (CZ + R) + HALF + 1;
        Districts.sign(b, ANCHOR_NAMES[i], x0 + cxl, g + 9, z0 + innerZ + (north ? 1 : -1), north ? Direction.SOUTH : Direction.NORTH, 1, mc("white_concrete"));
        // inside: what each one is
        int depth0 = north ? outerZ + 3 : innerZ + 6, depth1 = north ? innerZ - 6 : outerZ - 3;
        int za = Math.min(depth0, depth1), zb = Math.max(depth0, depth1);
        int xa = (int) Math.round(north ? XA + sa + 3 : XB - (se - LS - Math.PI * R) + 3), xb = (int) Math.round(north ? XA + se - 3 : XB - (sa - LS - Math.PI * R) - 3);
        switch (i) {
            case 0 -> cinema(b, x0, z0, g, xa, za, xb, zb, north);
            case 1 -> sportsStore(b, x0, z0, g, xa, za, xb, zb);
            case 2 -> homeStore(b, x0, z0, g, xa, za, xb, zb);
            default -> arcade(b, x0, z0, g, xa, za, xb, zb);
        }
        anchors++;
    }

    /** The cinema: a lobby by the concourse (the box office, the snack bar, the posters), two big screens behind it. */
    static void cinema(BuildQueue.Builder b, int x0, int z0, int g, int xa, int za, int xb, int zb, boolean north) {
        int mid = (za + zb) / 2;
        // the lobby is the half nearest the concourse; the two auditoriums share the far half, side by side
        int lobbyZ0 = north ? mid : za, lobbyZ1 = north ? zb : mid;
        int audZ0 = north ? za : mid + 1, audZ1 = north ? mid - 1 : zb;
        for (int x = xa; x <= xb; x++) for (int y = g + 1; y <= g + 12; y++) b.set(x0 + x, y, z0 + (north ? mid : mid), mc("black_concrete")); // the wall between
        for (int k = 0; k < 6; k++) { // doors through it
            int dx = xa + 8 + k * ((xb - xa - 16) / 5);
            for (int y = g + 1; y <= g + 3; y++) for (int w = 0; w < 2; w++) b.set(x0 + dx + w, y, z0 + mid, CityBuilder.AIR);
        }
        // the snack bar along one side of the lobby, the box office opposite
        for (int z = lobbyZ0 + 3; z <= lobbyZ1 - 3; z++) {
            b.set(x0 + xa + 2, g + 1, z0 + z, mc("red_terracotta"));
            b.set(x0 + xa + 2, g + 2, z0 + z, mc("white_concrete"));
            if (Math.floorMod(z, 4) == 0) b.set(x0 + xa + 1, g + 2, z0 + z, mc("yellow_concrete")); // popcorn machines
            b.set(x0 + xb - 2, g + 1, z0 + z, mc("black_concrete"));
            b.set(x0 + xb - 2, g + 2, z0 + z, mc("glass_pane"));
        }
        // the posters along the dividing wall (lit frames)
        for (int x = xa + 4; x < xb - 4; x += 7) for (int dy = 2; dy <= 5; dy++) for (int w = 0; w < 3; w++)
            b.set(x0 + x + w, g + dy, z0 + mid + (north ? 1 : -1), mc(dy == 2 || dy == 5 || w != 1 ? "gold_block" : (x / 7) % 2 == 0 ? "blue_concrete" : "purple_concrete"));
        // two auditoriums: stepped rows of red seats facing a big white screen
        int half = (xa + xb) / 2;
        for (int a = 0; a < 2; a++) {
            int ax0 = a == 0 ? xa : half + 1, ax1 = a == 0 ? half - 1 : xb;
            for (int z = audZ0; z <= audZ1; z++) for (int y = g + 1; y <= g + 12; y++) b.set(x0 + (a == 0 ? half : half), y, z0 + z, mc("black_concrete"));
            int screenZ = north ? audZ0 + 1 : audZ1 - 1;
            for (int x = ax0 + 4; x <= ax1 - 4; x += 6) for (int z = audZ0 + 4; z < audZ1 - 2; z += 6) b.set(x0 + x, g + 12, z0 + z, mc("redstone_lamp[lit=true]")); // (dim house lights)
            for (int x = ax0 + 3; x <= ax1 - 3; x++) for (int y = g + 3; y <= g + 10; y++) b.set(x0 + x, y, z0 + screenZ, mc("white_concrete"));
            for (int row = 0; row < 8; row++) {
                int z = north ? audZ0 + 8 + row * 2 : audZ1 - 8 - row * 2;
                if (z <= audZ0 || z >= audZ1) continue;
                for (int x = ax0 + 4; x <= ax1 - 4; x++) {
                    for (int y = g + 1; y <= g + row / 2; y++) b.set(x0 + x, y, z0 + z, mc("black_concrete"));
                    for (int y = g + 1; y <= g + row / 2; y++) b.set(x0 + x, y, z0 + z + (north ? 1 : -1), mc("black_concrete"));
                    if (Math.floorMod(x - ax0, 6) != 0) {
                        b.set(x0 + x, g + 1 + row / 2, z0 + z, mc("red_nether_brick_stairs[facing=" + (north ? "south" : "north") + "]"));
                        seats++;
                    }
                }
            }
        }
    }

    static void sportsStore(BuildQueue.Builder b, int x0, int z0, int g, int xa, int za, int xb, int zb) {
        // racks of gear in rows, a climbing wall at the back, a little turf pitch to try shoes on
        for (int x = xa + 4; x < xb - 4; x += 6)
            for (int z = za + 4; z < zb - 12; z++) {
                b.set(x0 + x, g + 1, z0 + z, mc("spruce_fence"));
                b.set(x0 + x, g + 2, z0 + z, mc(Math.floorMod(z, 3) == 0 ? "lime_wool" : Math.floorMod(z, 3) == 1 ? "blue_wool" : "white_wool"));
            }
        for (int x = xa + 4; x < xa + 30 && x < xb; x++) for (int z = zb - 10; z < zb - 2; z++) b.set(x0 + x, g, z0 + z, mc(Math.floorMod(x, 4) < 2 ? "moss_block" : "green_concrete"));
        for (int x = xb - 24; x < xb - 4; x++) for (int y = g + 1; y <= g + 11; y++)
            b.set(x0 + x, y, z0 + zb - 1, mc(Math.floorMod(x * 7 + y * 3, 5) == 0 ? "orange_concrete" : Math.floorMod(x * 3 + y * 5, 7) == 0 ? "lime_concrete" : "gray_concrete"));
    }

    static void homeStore(BuildQueue.Builder b, int x0, int z0, int g, int xa, int za, int xb, int zb) {
        // room sets: a sofa and a lamp, a bed, a dining table, in rows
        for (int x = xa + 4; x + 10 < xb; x += 14)
            for (int z = za + 4; z + 8 < zb; z += 12) {
                int kind = Math.floorMod(x / 14 + z / 12, 3);
                for (int dx = 0; dx < 8; dx++) for (int dz = 0; dz < 6; dz++) b.set(x0 + x + dx, g + 1, z0 + z + dz, mc("light_gray_carpet"));
                if (kind == 0) {
                    for (int dx = 1; dx < 6; dx++) b.set(x0 + x + dx, g + 1, z0 + z + 1, mc("blue_wool"));
                    b.set(x0 + x + 7, g + 1, z0 + z + 1, mc("oak_fence"));
                    b.set(x0 + x + 7, g + 2, z0 + z + 1, mc("lantern"));
                } else if (kind == 1) {
                    for (int dx = 1; dx < 5; dx++) for (int dz = 1; dz < 4; dz++) b.set(x0 + x + dx, g + 1, z0 + z + dz, mc(dz == 1 ? "white_wool" : "pink_wool"));
                } else {
                    for (int dx = 2; dx < 6; dx++) b.set(x0 + x + dx, g + 1, z0 + z + 2, mc("dark_oak_planks"));
                    for (int dx = 2; dx < 6; dx++) for (int dz : new int[]{1, 3}) b.set(x0 + x + dx, g + 1, z0 + z + dz, mc("oak_stairs"));
                }
            }
    }

    static void arcade(BuildQueue.Builder b, int x0, int z0, int g, int xa, int za, int xb, int zb) {
        // rows of arcade machines (lit screens), a prize counter, air hockey tables, and bowling lanes at the back
        for (int x = xa + 4; x < xb - 4; x += 5)
            for (int z = za + 4; z < zb - 16; z += 6) {
                b.set(x0 + x, g + 1, z0 + z, mc("black_concrete"));
                b.set(x0 + x, g + 2, z0 + z, mc(Math.floorMod(x + z, 3) == 0 ? "magenta_stained_glass" : Math.floorMod(x + z, 3) == 1 ? "cyan_stained_glass" : "yellow_stained_glass"));
                b.set(x0 + x, g + 3, z0 + z, mc("redstone_lamp[lit=true]"));
                b.set(x0 + x + 1, g + 1, z0 + z, mc("black_concrete"));
                b.set(x0 + x + 1, g + 2, z0 + z, mc("black_concrete"));
                machines++;
            }
        for (int x = xa + 4; x < xb - 4; x++) for (int z = zb - 14; z < zb - 2; z++) {
            int lane = Math.floorMod(x - xa - 4, 5);
            b.set(x0 + x, g, z0 + z, mc(lane == 0 ? "black_concrete" : "birch_planks"));
            if (lane == 2 && z == zb - 3) b.set(x0 + x, g + 1, z0 + z, mc("white_candle"));
        }
    }

    // ---------------------------------------------------------------- the entrances

    static void entrance(BuildQueue.Builder b, int x0, int z0, int g, int i) {
        double se = ENTRANCES[i];
        String hood = HOOD[hood(se)];
        int[] bb = box(se - 7, se + 7, HALF, HALF + SHOP + 6);
        // the hall through the outer shops: the concourse's floor and roof carried out to the doors
        for (int lx = bb[0]; lx <= bb[2]; lx++)
            for (int lz = bb[1]; lz <= bb[3]; lz++) {
                double[] sd = loop(lx + 0.5, lz + 0.5);
                double s = sd[0], d = sd[1];
                if (Math.abs(s - se) > 6.5 || d <= HALF || d > HALF + SHOP + 6) continue;
                int x = x0 + lx, z = z0 + lz;
                boolean wall = Math.abs(s - se) > 5.5;
                boolean arch = d > HALF + SHOP + 1;
                b.set(x, g, z, mc(Math.abs(s - se) < 1 ? hood + "_terracotta" : "white_concrete"));
                for (int y = g + 1; y <= g + 14; y++) {
                    BlockState st = CityBuilder.AIR;
                    if (arch) {
                        // the arch: tall coloured pylons either side, a lintel with the mall's name, glass doors
                        if (wall) st = mc(y >= g + 12 ? "white_concrete" : hood + "_concrete");
                        else if (y >= g + 11) st = mc(hood + "_concrete");
                        else if (d < HALF + SHOP + 2 && y <= g + 3) st = Math.floorMod((int) Math.floor(s), 3) == 0 ? mc("iron_bars") : CityBuilder.AIR;
                        else if (d < HALF + SHOP + 2) st = mc("glass");
                    } else if (wall) st = y <= g + 9 ? mc("white_concrete") : CityBuilder.AIR;
                    else if (y == g + 10) st = mc(Math.abs(s - se) < 2 ? "glass" : "smooth_quartz");
                    b.set(x, y, z, st);
                }
            }
        // a big icon over each arch (a star, a heart, a sun...): a coloured disc of blocks standing on the lintel
        double[] at = point(se, HALF + SHOP + 3);
        int cx = x0 + (int) Math.round(at[0]), cz = z0 + (int) Math.round(at[1]);
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++)
            if (dx * dx + dy * dy <= 10) b.set(cx + dx, g + 18 + dy, cz, mc(dx * dx + dy * dy <= 3 ? "yellow_concrete" : hood + "_concrete"));
        entrances++;
    }

    /** The columns a stretch of the loop (s0..s1, d0..d1 out) covers: {x0, z0, x1, z1}, inside the mall's corner. */
    static int[] box(double s0, double s1, double d0, double d1) {
        double ax = 1e9, az = 1e9, bx = -1e9, bz = -1e9;
        for (double s = s0; s <= s1 + 0.01; s += Math.max(0.5, (s1 - s0) / 40))
            for (double d : new double[]{d0, d1, (d0 + d1) / 2}) {
                double[] p = point(Math.floorMod((long) Math.floor(s * 1000), (long) (LOOP * 1000)) / 1000.0, d);
                ax = Math.min(ax, p[0]);
                az = Math.min(az, p[1]);
                bx = Math.max(bx, p[0]);
                bz = Math.max(bz, p[1]);
            }
        return new int[]{Math.max(0, (int) ax - 3), Math.max(0, (int) az - 3), Math.min(W - 1, (int) bx + 3), Math.min(D - 1, (int) bz + 3)};
    }

    /** The spot s along the loop and d out from its middle line. */
    public static double[] point(double s, double d) {
        if (s < LS) return new double[]{XA + s, CZ - R - d};
        if (s < LS + Math.PI * R) {
            double a = (s - LS) / R - Math.PI / 2;
            return new double[]{XB + Math.cos(a) * (R + d), CZ + Math.sin(a) * (R + d)};
        }
        if (s < 2 * LS + Math.PI * R) return new double[]{XB - (s - LS - Math.PI * R), CZ + R + d};
        double a = (s - 2 * LS - Math.PI * R) / R + Math.PI / 2;
        return new double[]{XA + Math.cos(a) * (R + d), CZ + Math.sin(a) * (R + d)};
    }

    // ---------------------------------------------------------------- the food court

    static void foodCourtHall(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = 315, bx = 405, az = 186, bz = 254, cx = (ax + bx) / 2, cz = (az + bz) / 2;
        String[] names = {"TACOS", "PIZZA", "NOODLE", "BURGER", "BOBA", "SUSHI", "CURRY", "SALAD"};
        for (int lx = ax; lx <= bx; lx++)
            for (int lz = az; lz <= bz; lz++) {
                int x = x0 + lx, z = z0 + lz;
                boolean edge = lx == ax || lx == bx || lz == az || lz == bz;
                b.set(x, g, z, mc(Math.floorMod(lx / 3 + lz / 3, 2) == 0 ? "white_concrete" : "yellow_terracotta"));
                for (int y = g + 1; y <= g + 15; y++) b.set(x, y, z, edge && y > g + 4 ? mc("white_concrete") : CityBuilder.AIR);
                // the roof: a glass dome over the middle, white round it
                double r = Math.hypot((lx - cx) / 1.4, lz - cz);
                int domeY = r < 30 ? g + 16 + (int) Math.round(Math.sqrt(Math.max(0, 900 - r * r)) / 4) : g + 16;
                b.set(x, domeY, z, mc(r < 30 ? (Math.floorMod((int) (r), 6) == 0 ? "white_concrete" : "light_blue_stained_glass") : "smooth_quartz"));
                if (edge && (lx == ax || lx == bx) && Math.abs(lz - cz) > 6) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, z, mc("white_concrete"));
            }
        // the halls to the concourse (north and south)
        for (int lx = 352; lx <= 368; lx++)
            for (int lz = CZ - R + HALF; lz <= CZ + R - HALF; lz++) {
                if (lz >= az && lz <= bz) continue;
                int x = x0 + lx, z = z0 + lz;
                boolean wall = lx == 352 || lx == 368;
                b.set(x, g, z, mc("white_concrete"));
                for (int y = g + 1; y <= g + 9; y++) b.set(x, y, z, wall ? mc("white_concrete") : CityBuilder.AIR);
                b.set(x, g + 10, z, mc(wall ? "smooth_quartz" : Math.floorMod(lz, 4) == 0 ? "sea_lantern" : "glass"));
            }
        // the counters round the walls: eight places to eat, each with its name over it
        for (int k = 0; k < 8; k++) {
            boolean northSide = k < 4;
            int sx = ax + 6 + (k % 4) * 22, z = northSide ? az + 1 : bz - 1;
            for (int x = sx; x < sx + 18; x++) {
                b.set(x0 + x, g + 1, z0 + z + (northSide ? 2 : -2), mc(k % 2 == 0 ? "red_terracotta" : "orange_terracotta"));
                b.set(x0 + x, g + 2, z0 + z + (northSide ? 2 : -2), mc("smooth_quartz_slab"));
                if (Math.floorMod(x - sx, 5) == 2) b.set(x0 + x, g + 3, z0 + z + (northSide ? 1 : -1), mc("lantern"));
            }
            Districts.sign(b, names[k], x0 + sx + 9, g + 7, z0 + z + (northSide ? 1 : -1), northSide ? Direction.SOUTH : Direction.NORTH, 1, mc("white_concrete"));
            for (int x = sx; x < sx + 18; x++) for (int y = g + 5; y <= g + 8; y++) b.set(x0 + x, y, z0 + z, mc(k % 2 == 0 ? "red_concrete" : "orange_concrete"));
            stalls++;
        }
        // tables: four chairs round each, colourful umbrellas over some
        String[] chairs = {"red", "yellow", "cyan", "lime"};
        for (int x = ax + 8; x <= bx - 8; x += 7)
            for (int z = az + 12; z <= bz - 12; z += 6) {
                if (Math.abs(x - cx) < 5 && Math.abs(z - cz) < 5) continue; // (the fountain)
                b.set(x0 + x, g + 1, z0 + z, mc("dark_oak_fence"));
                b.set(x0 + x, g + 2, z0 + z, mc("white_carpet"));
                String c = chairs[Math.floorMod(x + z, chairs.length)];
                b.set(x0 + x + 1, g + 1, z0 + z, mc(c + "_concrete"));
                b.set(x0 + x - 1, g + 1, z0 + z, mc(c + "_concrete"));
                b.set(x0 + x, g + 1, z0 + z + 1, mc(c + "_concrete"));
                b.set(x0 + x, g + 1, z0 + z - 1, mc(c + "_concrete"));
                tables++;
            }
        // the fountain in the middle, under the dome, and four palms in planters
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int r2 = dx * dx + dz * dz;
            if (r2 > 18) continue;
            b.set(x0 + cx + dx, g + 1, z0 + cz + dz, mc(r2 > 12 ? "smooth_quartz" : "water"));
        }
        for (int y = g + 2; y <= g + 4; y++) b.set(x0 + cx, y, z0 + cz, mc(y == g + 4 ? "sea_lantern" : "quartz_pillar"));
        for (int[] pp : new int[][]{{cx - 20, cz - 14}, {cx + 20, cz - 14}, {cx - 20, cz + 14}, {cx + 20, cz + 14}}) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(x0 + pp[0] + dx, g + 1, z0 + pp[1] + dz, mc("polished_andesite"));
            b.set(x0 + pp[0], g + 1, z0 + pp[1], mc("grass_block"));
            Districts.palm(b, x0 + pp[0], g + 1, z0 + pp[1], 9);
        }
    }

    // ---------------------------------------------------------------- the shop signs and the concourse's details

    static void shopSigns(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(77);
        // along the two straight arms, a name over every shop on both sides (facing the concourse)
        for (int arm = 0; arm < 2; arm++)
            for (int k = 0; (k + 1) * UNIT <= LS; k++) {
                double s = arm == 0 ? k * UNIT + UNIT / 2.0 : LS + Math.PI * R + k * UNIT + UNIT / 2.0;
                int x = arm == 0 ? XA + k * UNIT + UNIT / 2 : XB - k * UNIT - UNIT / 2;
                for (int side = 0; side < 2; side++) {
                    boolean outer = side == 0;
                    if (outer && (anchorAt(s) >= 0 || entranceAt(s))) continue;
                    if (!outer && Math.abs(x - 360) < 14) continue; // (the halls to the food court)
                    String name = NAMES[r.nextInt(NAMES.length)];
                    int armZ = arm == 0 ? CZ - R : CZ + R;
                    // the shop's front is HALF + 1 out from the middle line; the letters go on the concourse side of it
                    int frontZ = armZ + (arm == 0 ? (outer ? -1 : 1) : (outer ? 1 : -1)) * (HALF + 1);
                    int letterZ = frontZ + (frontZ < armZ ? 1 : -1);
                    Direction facing = letterZ > frontZ ? Direction.SOUTH : Direction.NORTH;
                    Districts.sign(b, name, x0 + x, g + 7, z0 + letterZ, facing, 1, mc("white_concrete"));
                    signs++;
                }
            }
        // count the shops (every unit along both sides that is a shop, not an anchor, an entrance or a hall)
        for (double s = UNIT / 2.0; s < LOOP; s += UNIT) {
            if (anchorAt(s) < 0 && !entranceAt(s)) shops++;
            shops++;
        }
        shops -= 2; // (the two halls to the food court)
    }

    static void concourseDetails(BuildQueue.Builder b, int x0, int z0, int g) {
        // down the middle of the concourse: kiosks, benches, planters with little trees, every so often
        for (double s = 10; s < LOOP; s += 15) {
            double[] at = point(s, 0);
            int x = x0 + (int) Math.round(at[0]), z = z0 + (int) Math.round(at[1]);
            int kind = Math.floorMod((int) (s / 15), 3);
            if (kind == 0) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    b.set(x + dx, g + 1, z + dz, mc(dx == 0 && dz == 0 ? "white_concrete" : "smooth_quartz_slab"));
                    b.set(x + dx, g + 4, z + dz, mc(HOOD[hood(s)] + "_wool"));
                }
                for (int y = g + 2; y <= g + 3; y++) b.set(x, y, z, mc("quartz_pillar"));
                kiosks++;
            } else if (kind == 1) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(x + dx, g + 1, z + dz, mc("polished_andesite"));
                b.set(x, g + 1, z, mc("grass_block"));
                CityBuilder.tree(b, x, z, g + 1, "birch", 4);
            } else {
                b.set(x, g + 1, z, mc("spruce_stairs"));
                b.set(x + 1, g + 1, z, mc("spruce_stairs"));
                seats++;
            }
        }
    }

    /** Air conditioning units, vents and skylights on all the flat roofs (from the air it looks lived in). */
    static void rooftops(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 4; lx < W - 4; lx += 9)
            for (int lz = 4; lz < D - 4; lz += 9) {
                double[] sd = loop(lx + 0.5, lz + 0.5);
                double d = sd[1];
                long h = Countryside.hash(lx * 7 + 3, lz * 13 + 1);
                boolean onShops = Math.abs(d) > HALF + 3 && Math.abs(d) < HALF + SHOP - 2 && !entranceAt(sd[0]) && !foodCourt(lx, lz) && !foodHall(lx, lz);
                boolean onStock = d < -(HALF + SHOP + 2) && !foodCourt(lx, lz) && !foodHall(lx, lz);
                if (!onShops && !onStock || anchorAt(sd[0]) >= 0 && d > 0) continue;
                int x = x0 + lx + (int) (h % 3), z = z0 + lz + (int) ((h >>> 4) % 3), y = onStock ? g + 8 : g + 9;
                if ((h >>> 8) % 3 == 0) continue;
                b.set(x, y, z, mc("iron_block"));
                b.set(x + 1, y, z, mc("iron_block"));
                b.set(x, y, z + 1, mc("light_gray_concrete"));
                b.set(x + 1, y + 1, z, mc("iron_trapdoor"));
            }
    }

    // ---------------------------------------------------------------- cars

    static int parkCars(ServerLevel level, int x0, int z0, int g) {
        Random r = new Random(x0 * 31L + z0);
        int n = 0;
        DyeColor[] col = {DyeColor.WHITE, DyeColor.BLACK, DyeColor.GRAY, DyeColor.LIGHT_GRAY, DyeColor.RED, DyeColor.BLUE, DyeColor.WHITE, DyeColor.BLACK};
        for (int tries = 0; tries < 400 && n < 60; tries++) {
            int lx = 4 + r.nextInt(W - 8), lz = 4 + r.nextInt(D - 8);
            int row = Math.floorMod(lz, 19);
            if (row > 12 || row == 6 || Math.floorMod(lx, 3) != 1) continue;
            double d = loop(lx + 0.5, lz + 0.5)[1];
            if (d < HALF + SHOP + 8 || anchorAt(loop(lx + 0.5, lz + 0.5)[0]) >= 0 && d < HALF + ANCHOR + 4) continue;
            var type = r.nextInt(5) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN : r.nextInt(4) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR
                : com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR;
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, level);
            // (the middle of the bay: rows 0-5 are one row of bays, 7-12 the next, nose to nose across the middle line)
            int base = lz - row;
            car.snapTo(x0 + lx + 0.5, g + 1, z0 + base + (row < 6 ? 3.0 : 10.0), row < 6 ? 0 : 180, 0);
            car.setColor(col[r.nextInt(col.length)]);
            if (level.addFreshEntity(car)) n++;
        }
        return n;
    }
}
