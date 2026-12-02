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
 * West Harbor: the west coast's working waterfront, the sea to the west. From the north: a long beach, then the
 * fishing harbour between two rock breakwaters (a stone quay, two docks with fishing boats tied up both sides, the
 * Fish Market hall, the open-air market called The Catch, the harbour master's office, crates and barrels), the cruise
 * terminal with a cruise ship alongside its quay, and another long beach. Harbor Road runs the length of it behind the
 * shore; Harbor Way goes inland from the middle (where a highway comes in).
 * <p>
 * From the corner (x east, z south): the sea, the shore at about x 280 ({@link #lastWaterline}), the road at shore + 60.
 */
public final class Harbor {
    public static final int W = 700, D = 1100;
    /** The fishing harbour (z from, to), the breakwaters' width, the docks (z), how far they reach out. */
    public static final int HARBOUR0 = 250, HARBOUR1 = 560, BREAK = 12, DOCK_LEN = 110;
    public static final int[] DOCKS = {330, 450};
    /** The cruise terminal's quay (z from, to). */
    public static final int CRUISE0 = 586, CRUISE1 = 864;
    /** Harbor Way: inland from Harbor Road to the east edge, along this z. */
    public static final int WAY = 550, WAY_HALF = 7;
    public static BlockPos lastOrigin;
    public static int[] lastWaterline, lastShore;
    /** For tests: the quays' lines (x offsets), and what's there. */
    public static int harbourQuay, cruiseQuay;
    public static int fishingBoats, markets, stalls, umbrellas, lifeguards, cruiseShips, docks, beacons;

    private Harbor() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    static int avg(int[] a, int from, int to) {
        long s = 0;
        for (int i = from; i < to; i++) s += a[i];
        return (int) Math.round(s / (double) (to - from));
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        fishingBoats = markets = stalls = umbrellas = lifeguards = cruiseShips = docks = beacons = 0;
        Shore shore = Shore.of(level.getServer(), "harbor", x0, z0, W, D);
        int[] wl = shore.waterline(x0, z0, D, W, false);
        for (int i = 0; i < D; i++) wl[i] = Math.clamp(wl[i], 200, W - 320);
        int[] s = Shore.smooth(SunsetShores.envelope(wl, 40), 40);
        lastWaterline = wl;
        lastShore = s;
        int q1 = avg(s, HARBOUR0, HARBOUR1), q2 = avg(s, CRUISE0, CRUISE1);
        harbourQuay = q1;
        cruiseQuay = q2;
        int minY = level.getMinY();
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("sand"));
        for (int sz = 0; sz < D; sz += 25) {
            int a = sz;
            steps.add(b -> ground(b, shore, x0, z0, g, minY, wl, s, q1, q2, a, Math.min(D, a + 25)));
        }
        steps.add(b -> breakwaters(b, x0, z0, g, q1, q2, wl));
        for (int dock : DOCKS) steps.add(b -> dock(b, x0, z0, g, q1, dock));
        steps.add(b -> fishMarket(b, x0 + q1 + 6, z0 + 268, g));
        steps.add(b -> theCatch(b, x0 + q1 + 4, z0 + 370, g));
        steps.add(b -> quayside(b, x0, z0, g, q1, s));
        steps.add(b -> warehouses(b, x0, z0, g, s));
        steps.add(b -> {
            Ships.cruiseShip(b::set, x0 + q2 - 47, z0 + CRUISE0 + 10, 260, 40, false, false, g);
            cruiseShips++;
        });
        steps.add(b -> terminal(b, x0, z0, g, q2, s));
        steps.add(b -> beaches(b, x0, z0, g, wl, s));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + q1 + 30, g + 1, z0 + 432);
            Districts.save(level, "harbor", spawn, 90f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Which quay (an x offset) a row is on, or -1 where the shore's left as it is (the beaches). */
    static int quay(int lz, int q1, int q2) {
        if (lz >= HARBOUR0 && lz < HARBOUR1) return q1;
        if (lz >= CRUISE0 && lz < CRUISE1) return q2;
        return -1;
    }

    /** Sea, sand, the quays, Harbor Road and Harbor Way, row by row. */
    static void ground(BuildQueue.Builder b, Shore shore, int x0, int z0, int g, int minY, int[] wl, int[] s, int q1, int q2, int a, int e) {
        for (int lz = a; lz < e; lz++) {
            int q = quay(lz, q1, q2);
            for (int lx = 0; lx < W; lx++) {
                int x = x0 + lx, z = z0 + lz;
                long h = Countryside.hash(x * 29L - 1, z * 37L + 9);
                boolean sea = q >= 0 ? lx < q : lx < wl[lz];
                if (sea) {
                    if (q >= 0) {
                        // dredged deep alongside the quay
                        if (g - 3 > minY) b.set(x, g - 3, z, mc(h % 4 == 0 ? "gravel" : "mud"));
                        for (int y = g - 2; y <= g; y++) b.set(x, y, z, mc("water"));
                    } else SunsetShores.sea(b, x, z, g, minY, shore.inland(x + 0.5, z + 0.5), h);
                    continue;
                }
                int r = lx - s[lz], t = lx - (q >= 0 ? q : wl[lz]);
                String top;
                if (q >= 0 && r < 57) top = t == 0 ? "stone_bricks" : (lx + lz) % 11 == 0 ? "andesite" : "smooth_stone";
                else if (r < 45) top = t <= 3 ? "sandstone" : "sand";
                else if (r < 57) top = "sand";
                else if (r < 60 || (r >= 75 && r < 78)) top = "light_gray_concrete";
                else if (r < 75) top = r == 67 ? (lz % 10 < 6 ? "yellow_concrete" : "gray_concrete") : r == 60 || r == 74 ? "white_concrete" : "gray_concrete";
                else if (Math.abs(lz - WAY) <= WAY_HALF) top = lz == WAY ? (lx % 10 < 6 ? "yellow_concrete" : "gray_concrete") : Math.abs(lz - WAY) == WAY_HALF ? "light_gray_concrete" : "gray_concrete";
                else top = "grass_block";
                b.set(x, g, z, mc(top));
                if (q < 0 && r >= 45 && r < 57 && h % 3 == 0) b.set(x, g + 1, z, mc(h % 2 == 0 ? "short_dry_grass" : "tall_dry_grass"));
                else if (q < 0 && r < 45 && t > 6 && h % 61 == 0) b.set(x, g + 1, z, mc(h % 3 == 0 ? "dead_brain_coral_fan[waterlogged=false]" : "dead_tube_coral_fan[waterlogged=false]"));
                else if (top.equals("grass_block") && h % 11 == 0) b.set(x, g + 1, z, mc("short_grass"));
            }
        }
    }

    /** Rock arms either side of the fishing harbour, a light on the end of each, and short rock groynes at the cruise quay's ends. */
    static void breakwaters(BuildQueue.Builder b, int x0, int z0, int g, int q1, int q2, int[] wl) {
        for (int[] arm : new int[][]{{HARBOUR0, HARBOUR0 + BREAK, q1 - 160, q1}, {HARBOUR1 - BREAK, HARBOUR1, q1 - 160, q1}, {CRUISE0, CRUISE0 + 5, q2 - 55, q2}, {CRUISE1 - 5, CRUISE1, q2 - 55, q2}}) {
            for (int lz = arm[0]; lz < arm[1]; lz++)
                for (int lx = Math.max(0, arm[2]); lx < arm[3] + 2; lx++) {
                    int x = x0 + lx, z = z0 + lz;
                    long h = Countryside.hash(x * 3L, z * 7L);
                    double across = Math.min(lz - arm[0], arm[1] - 1 - lz) / (double) Math.max(1, (arm[1] - arm[0]) / 2);
                    int hi = (int) Math.round(-1 + across * 3 + (h % 3) - 1);
                    String rock = h % 6 == 0 ? "mossy_cobblestone" : h % 6 == 1 ? "andesite" : h % 6 == 2 ? "cobblestone" : h % 6 == 3 ? "tuff" : "stone";
                    for (int y = Math.max(g - 3, b.level().getMinY() + 1); y <= g + Math.max(-1, hi); y++) b.set(x, y, z, mc(rock));
                    if (hi < 0) for (int y = g + hi + 1; y <= g; y++) b.set(x, y, z, mc("water"));
                }
        }
        // the lights on the ends of the harbour's arms: red to the north, green to the south
        beacon(b, x0 + q1 - 156, z0 + HARBOUR0 + BREAK / 2, g, "red_concrete");
        beacon(b, x0 + q1 - 156, z0 + HARBOUR1 - BREAK / 2, g, "green_concrete");
    }

    static void beacon(BuildQueue.Builder b, int x, int z, int g, String colour) {
        Districts.box(b, x - 2, g - 2, z - 2, x + 2, g + 2, z + 2, mc("stone_bricks"));
        for (int y = g + 3; y <= g + 10; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (dx != 0 || dz != 0) b.set(x + dx, y, z + dz, mc(((y - g) / 2) % 2 == 0 ? colour : "white_concrete"));
        b.set(x, g + 11, z, mc("sea_lantern"));
        b.set(x, g + 12, z, mc(colour));
        beacons++;
    }

    /** A dock out from the quay: a timber deck on piles, bollards, lamps, and fishing boats tied up along both sides. */
    static void dock(BuildQueue.Builder b, int x0, int z0, int g, int q1, int dz) {
        for (int lx = q1 - DOCK_LEN; lx < q1; lx++)
            for (int k = 0; k < 8; k++) {
                int x = x0 + lx, z = z0 + dz + k;
                b.set(x, g + 1, z, mc("spruce_planks"));
                for (int y = g + 2; y <= g + 4; y++) b.set(x, y, z, CityBuilder.AIR);
                if ((k == 0 || k == 7) && (lx - q1) % 8 == 0) {
                    for (int y = g - 2; y <= g; y++) b.set(x, y, z, mc("stripped_spruce_log"));
                    b.set(x, g + 2, z, mc("polished_blackstone_wall"));
                }
                if (k == 0 && (lx - q1) % 24 == 0) {
                    for (int y = g + 2; y <= g + 4; y++) b.set(x, y, z + 3, mc("spruce_fence"));
                    b.set(x, g + 5, z + 3, mc("lantern"));
                }
            }
        String[] paints = {"red_concrete", "blue_concrete", "green_concrete", "orange_concrete", "cyan_concrete", "yellow_concrete", "white_concrete", "light_blue_concrete"};
        Ships.Put put = b::set;
        int i = 0;
        for (int lx = q1 - DOCK_LEN + 4; lx + 16 < q1 - 4; lx += 22)
            for (int side = 0; side < 2; side++) {
                int z = side == 0 ? z0 + dz - 7 : z0 + dz + 9;
                Ships.fishingBoat(put, x0 + lx, z, true, false, g, paints[Math.floorMod(dz / 10 + i, paints.length)]);
                fishingBoats++;
                i++;
            }
        docks++;
    }

    /** The Fish Market: a long timber hall open along the quay, ice counters with the catch on them, barrels, the name. */
    static void fishMarket(BuildQueue.Builder b, int x, int z, int g) {
        int w = 44, d = 52; // (deep enough for the name board along its front)
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            b.set(x + dx, g, z + dz, mc("polished_andesite"));
            boolean post = (dx % 6 == 0 || dx == w - 1) && (dz == 0 || dz == d - 1);
            boolean backWall = dx == w - 1;
            for (int y = g + 1; y <= g + 7; y++) b.set(x + dx, y, z + dz, post || (backWall && y > g + 4) ? mc("dark_oak_log") : backWall ? mc("spruce_planks") : CityBuilder.AIR);
        }
        Estates.gable(b, x, z, g + 8, w, d, "dark_oak_stairs", mc("spruce_planks"));
        // the counters: packed ice with the catch laid out on it, a barrel at each end, lights above
        for (int row = 5; row < d - 4; row += 7) {
            for (int dx = 4; dx < w - 6; dx++) {
                b.set(x + dx, g + 1, z + row, mc(dx % 9 == 0 ? "barrel" : "packed_ice"));
                if (dx % 9 != 0 && dx % 2 == 0) b.set(x + dx, g + 2, z + row, mc("sea_pickle[pickles=" + (1 + dx % 4) + ",waterlogged=false]"));
            }
            for (int dx = 6; dx < w - 6; dx += 8) b.set(x + dx, g + 7, z + row, mc("lantern[hanging=true]"));
            stalls++;
        }
        for (int dz = 2; dz < d - 2; dz += 4) b.set(x + w - 2, g + 1, z + dz, mc("blue_ice"));
        // the name on a board along the front (toward the sea)
        int half = Districts.textWidth("FISH MARKET", 1) / 2 + 3;
        for (int dz = d / 2 - half; dz <= d / 2 + half; dz++) for (int y = g + 8; y <= g + 14; y++) b.set(x - 1, y, z + dz, mc("white_concrete"));
        Districts.sign(b, "FISH MARKET", z + d / 2, g + 13, x - 2, Direction.WEST, 1, mc("blue_concrete"));
        markets++;
    }

    /** The Catch: an open-air market on the quay, rows of stalls under striped awnings, crates, strings of lights. */
    static void theCatch(BuildQueue.Builder b, int x, int z, int g) {
        String[] colours = {"blue", "red", "cyan", "orange", "green", "light_blue"};
        int k = 0;
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 4; col++) {
                int sx = x + col * 11, sz = z + row * 18;
                String c = colours[k++ % colours.length];
                for (int dx = 0; dx < 8; dx++)
                    for (int dz = 0; dz < 6; dz++) {
                        b.set(sx + dx, g + 4, sz + dz, mc((dx & 1) == 0 ? c + "_wool" : "white_wool"));
                        if (dz == 0) b.set(sx + dx, g + 1, sz + dz, mc(dx % 3 == 0 ? "barrel" : "packed_ice"));
                        if (dz == 0 && dx % 3 != 0) b.set(sx + dx, g + 2, sz + dz, mc("sea_pickle[pickles=" + (1 + dx % 3) + ",waterlogged=false]"));
                    }
                for (int[] c2 : new int[][]{{0, 0}, {7, 0}, {0, 5}, {7, 5}}) for (int y = g + 1; y <= g + 3; y++) b.set(sx + c2[0], y, sz + c2[1], mc("spruce_fence"));
                b.set(sx + 3, g + 1, sz + 4, mc("chest[facing=north]"));
                stalls++;
            }
        // lights strung over the walkways between the rows
        for (int row = 0; row < 2; row++) for (int dx = 0; dx < 44; dx += 4) b.set(x + dx, g + 6, z + row * 18 + 12, mc("lantern[hanging=true]"));
        for (int dx = 0; dx < 44; dx++) for (int row = 0; row < 2; row++) b.set(x + dx, g + 7, z + row * 18 + 12, mc("iron_chain[axis=x]"));
        // the sign over the way in
        for (int y = g + 1; y <= g + 10; y++) {
            b.set(x - 2, y, z - 4, mc("dark_oak_log"));
            b.set(x + 46, y, z - 4, mc("dark_oak_log"));
        }
        for (int dx = -2; dx <= 46; dx++) for (int y = g + 8; y <= g + 13; y++) b.set(x + dx, y, z - 4, mc("spruce_planks"));
        Districts.sign(b, "THE CATCH", x + 22, g + 12, z - 5, Direction.NORTH, 1, mc("white_concrete"));
        markets++;
    }

    /** Along the quay: bollards, crates and lobster pots, the harbour master's office with its flag. */
    static void quayside(BuildQueue.Builder b, int x0, int z0, int g, int q1, int[] s) {
        for (int lz = HARBOUR0 + BREAK + 2; lz < HARBOUR1 - BREAK - 2; lz += 9) {
            boolean dock = false;
            for (int d : DOCKS) if (lz >= d - 2 && lz <= d + 10) dock = true;
            if (!dock) b.set(x0 + q1 + 1, g + 1, z0 + lz, mc("polished_blackstone_wall"));
        }
        for (int lz = 312; lz < 326; lz += 3) {
            b.set(x0 + q1 + 50, g + 1, z0 + lz, mc("barrel"));
            b.set(x0 + q1 + 51, g + 1, z0 + lz, mc(lz % 2 == 0 ? "barrel" : "spruce_trapdoor[half=top]"));
            b.set(x0 + q1 + 50, g + 2, z0 + lz, mc("barrel"));
        }
        // the harbour master's office: a little white house with a blue roof, a flagpole
        int hx = x0 + q1 + 12, hz = z0 + 478;
        Estates.storey(b, hx, hz, g, 16, 12, 6, mc("white_concrete"), mc("glass_pane"), mc("spruce_planks"), 3);
        Estates.hip(b, hx, hz, g + 6, 16, 12, mc("blue_terracotta"));
        Districts.box(b, hx, g + 1, hz + 5, hx, g + 3, hz + 6, CityBuilder.AIR);
        for (int y = g + 1; y <= g + 16; y++) b.set(hx - 3, y, hz + 2, mc("white_concrete"));
        b.set(hx - 3, g + 15, hz + 3, mc("blue_wool"));
        b.set(hx - 3, g + 14, hz + 3, mc("white_wool"));
        b.set(hx - 3, g + 15, hz + 4, mc("white_wool"));
        b.set(hx - 3, g + 14, hz + 4, mc("blue_wool"));
    }

    /** Behind Harbor Road: the canneries and the boat sheds, a car park. */
    static void warehouses(BuildQueue.Builder b, int x0, int z0, int g, int[] s) {
        int[][] sheds = {{270, 330}, {350, 410}, {430, 535}, {568, 640}, {660, 760}};
        String[] walls = {"red_terracotta", "light_gray_concrete", "cyan_terracotta", "white_terracotta", "brown_terracotta"};
        for (int i = 0; i < sheds.length; i++) {
            int z = z0 + sheds[i][0], d = sheds[i][1] - sheds[i][0], x = x0 + s[sheds[i][0]] + 84;
            Estates.storey(b, x, z, g, 50, d, 12, mc(walls[i]), mc("glass_pane"), mc("smooth_stone"), 8);
            Estates.gable(b, x, z, g + 12, 50, d, i % 2 == 0 ? "cut_copper_stairs" : "deepslate_tile_stairs", mc(walls[i]));
            Districts.box(b, x, g + 1, z + d / 2 - 3, x, g + 7, z + d / 2 + 3, CityBuilder.AIR);
        }
        for (int lz = 790; lz < 860; lz++) for (int lx = 0; lx < 90; lx++) {
            int x = x0 + s[lz] + 84 + lx, z = z0 + lz;
            b.set(x, g, z, mc(lx % 6 == 0 && (lz - 790) % 30 > 3 && (lz - 790) % 30 < 26 ? "white_concrete" : "gray_concrete"));
        }
    }

    /** The cruise terminal: a long glass hall along the quay, a covered gangway out to the ship, the name facing the sea. */
    static void terminal(BuildQueue.Builder b, int x0, int z0, int g, int q2, int[] s) {
        int x = x0 + q2 + 8, z = z0 + 640, w = 44, d = 160;
        Estates.storey(b, x, z, g, w, d, 8, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_quartz"), 5);
        Estates.storey(b, x, z, g + 8, w, d, 8, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_quartz"), 5);
        // a curved roof: a low arch across, all along
        for (int dx = -1; dx <= w; dx++) {
            int up = (int) Math.round(Math.sin(Math.PI * (dx + 1) / (w + 1)) * 5);
            for (int dz = -1; dz <= d; dz++) b.set(x + dx, g + 16 + up, z + dz, mc("white_concrete"));
        }
        // the gangway, up at the ship's deck, from the hall's upper floor out across the quay
        int gz = z0 + 716;
        for (int gx = x0 + q2 - 8; gx < x; gx++)
            for (int k = 0; k < 4; k++) {
                b.set(gx, g + 9, gz + k, mc("white_concrete"));
                b.set(gx, g + 13, gz + k, mc("white_concrete"));
                for (int y = g + 10; y <= g + 12; y++) b.set(gx, y, gz + k, k == 0 || k == 3 ? mc("light_blue_stained_glass") : CityBuilder.AIR);
            }
        for (int y = g + 1; y <= g + 8; y++) b.set(x0 + q2 + 2, y, gz + 1, mc("white_concrete"));
        Districts.box(b, x, g + 10, gz + 1, x, g + 12, gz + 2, CityBuilder.AIR);
        // the doors on the land side, the name on the sea side
        Districts.box(b, x + w - 1, g + 1, z + d / 2 - 3, x + w - 1, g + 4, z + d / 2 + 3, CityBuilder.AIR);
        for (int dz = 40; dz <= 120; dz++) for (int y = g + 17; y <= g + 23; y++) b.set(x, y, z + dz, mc("white_concrete"));
        Districts.sign(b, "CRUISE TERMINAL", z + d / 2, g + 22, x - 1, Direction.WEST, 1, mc("blue_concrete"));
        // bollards with the ship's lines
        for (int lz = CRUISE0 + 12; lz < CRUISE1 - 8; lz += 20) b.set(x0 + q2 + 1, g + 1, z0 + lz, mc("polished_blackstone_wall"));
    }

    /** The beaches north and south: umbrellas, lifeguard towers, palms along the road, a beach bar. */
    static void beaches(BuildQueue.Builder b, int x0, int z0, int g, int[] wl, int[] s) {
        String[] canopies = {"red_wool", "yellow_wool", "light_blue_wool", "orange_wool", "lime_wool", "white_wool", "blue_wool"};
        for (int[] range : new int[][]{{14, HARBOUR0 - 20}, {CRUISE1 + 16, D - 14}}) {
            for (int lz = range[0]; lz < range[1]; lz += 14) {
                long h = Countryside.hash(41, lz * 5L);
                int lx = wl[lz] + 14 + (int) (h % 24);
                if (lx > s[lz] + 40) continue;
                CoralBay.umbrella(b, x0 + lx, g, z0 + lz, canopies[(int) ((h >>> 6) % canopies.length)]);
                umbrellas++;
            }
            for (int lz = range[0]; lz < range[1]; lz += 20) {
                Districts.palm(b, x0 + s[lz] + 56, g, z0 + lz, 9 + (lz / 20) % 4);
                CoralBay.lamp(b, x0 + s[lz] + 78, g, z0 + lz + 10);
            }
            int mid = (range[0] + range[1]) / 2;
            SandyPoint.lifeguard(b, x0 + wl[mid] + 10, z0 + mid, g);
            lifeguards++;
        }
        SandyPoint.snackBar(b, x0 + s[960] + 30, z0 + 960, g, "BEACH BAR", "orange_concrete", "white_concrete");
    }
}
