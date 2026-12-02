package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Los Angeles, laid out the way the real one is (squeezed): the hills along the north with the observatory on top,
 * Hollywood Boulevard under them (the walk of stars, the movie palaces, the round record tower), Sunset with its
 * billboards, Wilshire's towers through the middle, Beverly Hills to the west (the palm-lined shopping street and the
 * mansions behind hedges), the Venice canals in the south-west, downtown's skyline in the east (the round-crowned
 * tallest tower, the sail-topped one, City Hall's pyramid, the steel concert hall, the arena, Union Station), Echo Park
 * lake and the ballpark in the hills above downtown, the concrete river along the east edge with the arched viaduct
 * over it, the freeways on legs (the 110 north-south, the 10 across the south, the 101 cutting up to Hollywood, stacked
 * where they meet), and palms down every street. All the names on things are made up.
 * <p>
 * From the corner: x east, z south.
 */
public final class LosAngeles {
    public static final int W = 1400, D = 1000;
    /** The hills' foot, the river's banks, the freeways' lines. */
    public static final int HILLS = 175, RIVER0 = 1330, RIVER1 = 1366, FWY_110 = 930, FWY_10 = 800;
    /** Streets: east-west {z, x0, x1, half-width} and north-south {x, z0, z1, half-width}. */
    static final int[][] EW = {{230, 90, 1330, 8}, {340, 0, 1330, 7}, {480, 0, 1330, 9}, {560, 960, 1330, 5}, {640, 0, 1400, 6}, {720, 960, 1330, 5},
        {900, 0, 1400, 6}};
    static final int[][] NS = {{100, 180, 1000, 6}, {260, 300, 740, 7}, {420, 180, 1000, 7}, {600, 180, 1000, 6}, {780, 180, 1000, 6}, {1040, 380, 1000, 5},
        {1180, 380, 1000, 5}, {1290, 380, 1000, 5}};
    /** The observatory on the hilltop, Echo Park lake, the ballpark. */
    static final int OBS_X = 330, OBS_Z = 70, LAKE_X = 1010, LAKE_Z = 320, PARK_X = 1180, PARK_Z = 285;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int lamps, hydrants, benches, towers, palms, stars, mansions, canalHouses, bungalows, billboards, landmarks, theatres, parked, shops, apartments, freewayBlocks;
    public static int tallest;

    private LosAngeles() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    // ---------------------------------------------------------------- the land

    /** How high the hills are (0 south of their foot): rolling, highest toward the north edge, flat on the observatory's top. */
    public static int hill(int lx, int lz) {
        if (lz >= HILLS) return 0;
        double t = (HILLS - lz) / (double) (HILLS - 20);
        t = Math.min(1, t);
        double base = t * t * (3 - 2 * t) * 42;
        double roll = 7 * Math.sin(lx * 0.021) + 4 * Math.sin(lx * 0.057 + 1.3) + 3 * Math.cos(lz * 0.09 + lx * 0.013);
        double h = Math.min(base + roll * t, obsTop() - 3); // (the observatory's hilltop is the highest)
        double dObs = Math.hypot(lx - OBS_X, (lz - OBS_Z) * 1.3);
        if (dObs < 46) h = obsTop();
        else if (dObs < 70) h = obsTop() + (h - obsTop()) * (dObs - 46) / 24;
        return Math.max(0, (int) Math.round(h));
    }

    static int obsTop() {
        return 50;
    }

    static int[] street(int lx, int lz) {
        for (int[] s : EW) if (Math.abs(lz - s[0]) <= s[3] && lx >= s[1] && lx < s[2]) return new int[]{0, s[0], s[3], lx};
        for (int[] s : NS) if (Math.abs(lx - s[0]) <= s[3] && lz >= s[1] && lz < s[2]) return new int[]{1, s[0], s[3], lz};
        return null;
    }

    static boolean river(int lx) {
        return lx >= RIVER0 && lx < RIVER1;
    }

    static boolean lake(int lx, int lz) {
        double dx = (lx - LAKE_X) / 52.0, dz = (lz - LAKE_Z) / 30.0;
        return dx * dx + dz * dz < 1;
    }

    /** The Venice canals: water in a grid in the south-west corner. */
    static boolean canal(int lx, int lz) {
        if (lx < 8 || lx > 400 || lz < 912 || lz > 992) return false;
        return Math.floorMod(lx - 8, 64) < 6 || Math.floorMod(lz - 912, 40) < 6;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lamps = hydrants = benches = towers = palms = stars = mansions = canalHouses = bungalows = billboards = landmarks = theatres = parked = shops = apartments = freewayBlocks = 0;
        tallest = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("grass_block"));
        for (int sx = 0; sx < W; sx += 10) {
            int a = sx;
            steps.add(b -> {
                for (int lx = a; lx < Math.min(W, a + 10); lx++) for (int lz = 0; lz < D; lz++) ground(b, x0, z0, g, lx, lz);
            });
        }
        // the neighbourhoods, block by block (each block between streets is filled by what part of town it's in)
        List<int[]> blocks = blocks();
        for (int[] bl : blocks) steps.add(b -> fillBlock(b, x0, z0, g, bl));
        steps.add(b -> observatory(b, x0, z0, g));
        steps.add(b -> hillHouses(b, x0, z0, g));
        steps.add(b -> hollywood(b, x0, z0, g));
        steps.add(b -> sunsetBillboards(b, x0, z0, g));
        steps.add(b -> echoPark(b, x0, z0, g));
        steps.add(b -> ballpark(b, x0, z0, g));
        steps.add(b -> LaLandmarks.downtown(b, x0, z0, g));
        steps.add(b -> LaLandmarks.unionStation(b, x0, z0, g));
        steps.add(b -> viaduct(b, x0, z0, g));
        steps.add(b -> streetPalms(b, x0, z0, g));
        steps.add(b -> streetFurniture(b, x0, z0, g));
        for (int f = 0; f < 3; f++) {
            int k = f;
            steps.add(b -> freeway(b, x0, z0, g, k));
        }
        steps.add(b -> {
            // the welcome sign at the south edge, by the 110
            for (int x = x0 + FWY_110 - 60; x <= x0 + FWY_110 - 16; x++) for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z0 + D - 3, mc(y == g + 1 ? "stone_bricks" : y >= g + 7 ? "light_blue_concrete" : "white_concrete"));
            Districts.sign(b, "LOS ANGELES", x0 + FWY_110 - 38, g + 6, z0 + D - 2, Direction.SOUTH, 1, mc("blue_concrete"));
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            parked = parkCars(level, x0, z0, g);
            Districts.save(level, "losangeles", new BlockPos(x0 + 500, g + 1, z0 + 236), 90f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** One column of ground: the hills, the river channel, the lake, the canals, a street, or the ground of a block. */
    static void ground(BuildQueue.Builder b, int x0, int z0, int g, int lx, int lz) {
        int x = x0 + lx, z = z0 + lz;
        int h = hill(lx, lz);
        if (h > 0) {
            long hh = Countryside.hash(lx, lz);
            for (int y = g; y < g + h; y++) b.set(x, y, z, mc(y < g + h - 3 ? "stone" : "dirt"));
            boolean dry = (hh % 5) < 2;
            b.set(x, g + h, z, mc(dry ? "coarse_dirt" : "grass_block"));
            // the scrub on the hills: little bushes, the odd oak
            if ((hh >>> 7) % 23 == 0) b.set(x, g + h + 1, z, CityBuilder.leaves("oak_leaves"));
            else if ((hh >>> 7) % 37 == 0) b.set(x, g + h + 1, z, mc("dead_bush"));
            else if ((hh >>> 7) % 211 == 0 && Math.hypot(lx - OBS_X, lz - OBS_Z) > 75) CityBuilder.tree(b, x, z, g + h, "oak", 5);
            return;
        }
        if (river(lx)) {
            // the river: a wide concrete channel with sloping sides and a trickle of water down the middle (only three
            // deep: on a flat world the ground is just above the bottom of the world)
            int across = lx - RIVER0, w = RIVER1 - RIVER0;
            int depth = Math.min(3, Math.min(across, w - 1 - across) / 3 + 1);
            for (int y = g - 3; y <= g; y++) b.set(x, y, z, y < g - depth + 1 ? mc("light_gray_concrete") : CityBuilder.AIR);
            b.set(x, g - depth, z, mc("light_gray_concrete"));
            if (depth == 3 && Math.abs(across - w / 2) <= 4) b.set(x, g - 2, z, mc("water"));
            if (street(lx, lz) != null) b.set(x, g, z, mc("black_concrete")); // (a bridge deck)
            return;
        }
        if (lake(lx, lz)) {
            for (int y = g - 3; y < g; y++) b.set(x, y, z, mc("water"));
            b.set(x, g - 4, z, mc("clay"));
            b.set(x, g, z, mc("water"));
            if (Countryside.hash(lx, lz) % 9 == 0) b.set(x, g + 1, z, mc("lily_pad"));
            return;
        }
        if (canal(lx, lz)) {
            for (int y = g - 3; y <= g - 1; y++) b.set(x, y, z, mc("water"));
            b.set(x, g - 4, z, mc("stone_bricks"));
            b.set(x, g, z, CityBuilder.AIR);
            return;
        }
        int[] st = street(lx, lz);
        if (st != null) {
            int off = st[0] == 0 ? lz - st[1] : lx - st[1], half = st[2], along = st[3];
            int ao = Math.abs(off);
            BlockState s;
            if (ao > half - 3) s = mc(ao == half - 2 ? "smooth_stone_slab[type=double]" : "smooth_stone"); // the pavement and the kerb
            else if (off == 0) s = mc("yellow_concrete");
            else if (ao == (half - 3) / 2 + 1 && Math.floorMod(along, 8) < 4) s = mc("white_concrete");
            else s = mc("black_concrete");
            // crosswalks where the streets meet
            if (ao <= half - 3 && crossing(lx, lz)) s = Math.floorMod(along, 2) == 0 ? mc("white_concrete") : mc("black_concrete");
            b.set(x, g, z, s);
            return;
        }
        b.set(x, g, z, mc(zone(lx, lz) <= 1 || zone(lx, lz) == 6 ? "grass_block" : "smooth_stone"));
    }

    /** Near where two streets meet (the zebra crossings). */
    static boolean crossing(int lx, int lz) {
        for (int[] e : EW)
            for (int[] n : NS) {
                if (lx < e[1] || lx >= e[2] || lz < n[1] || lz >= n[2]) continue;
                int dx = Math.abs(lx - n[0]), dz = Math.abs(lz - e[0]);
                if (dx > n[3] && dx <= n[3] + 3 && dz <= e[3] - 3) return true;
                if (dz > e[3] && dz <= e[3] + 3 && dx <= n[3] - 3) return true;
            }
        return false;
    }

    /**
     * What part of town a spot is in: 0 Beverly Hills (mansions), 1 the Venice canals, 2 Hollywood, 3 mid-Wilshire, 4
     * downtown, 5 the arts district (over the river), 6 south LA (bungalows), 7 the hills.
     */
    public static int zone(int lx, int lz) {
        if (lz < HILLS) return 7;
        if (lx >= RIVER1) return 5;
        if (lz >= 908 && lx < 420) return 1;
        if (lx < 420 && lz >= 300 && lz < 908) return 0;
        if (lz < 300) return 2;
        if (lx >= 960 && lz >= 380 && lz < FWY_10) return 4;
        if (lz >= 800) return 6;
        return lx < FWY_110 ? 3 : 6;
    }

    /** The blocks between the streets: {x0, z0, x1, z1} (local, inside the pavements). */
    static List<int[]> blocks() {
        List<Integer> xs = new ArrayList<>(), zs = new ArrayList<>();
        xs.add(0);
        for (int[] n : NS) xs.add(n[0]);
        xs.add(RIVER0);
        xs.add(RIVER1);
        xs.add(W);
        zs.add(HILLS);
        for (int[] e : EW) zs.add(e[0]);
        zs.add(D);
        java.util.Collections.sort(xs);
        java.util.Collections.sort(zs);
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i + 1 < xs.size(); i++)
            for (int j = 0; j + 1 < zs.size(); j++) {
                int a = xs.get(i), bx = xs.get(i + 1), c = zs.get(j), dz = zs.get(j + 1);
                if (a == RIVER0) continue; // (the river itself)
                // split long runs into blocks no more than about 120 across
                int nx = Math.max(1, (bx - a) / 120), nz = Math.max(1, (dz - c) / 120);
                for (int u = 0; u < nx; u++)
                    for (int v = 0; v < nz; v++) {
                        int ax = a + (bx - a) * u / nx, ex = a + (bx - a) * (u + 1) / nx, az = c + (dz - c) * v / nz, ez = c + (dz - c) * (v + 1) / nz;
                        out.add(new int[]{ax + 10, az + 10, ex - 10, ez - 10});
                    }
            }
        return out;
    }

    static boolean reserved(int lx, int lz) {
        if (lake(lx, lz) || Math.hypot((lx - LAKE_X) / 70.0, (lz - LAKE_Z) / 44.0) < 1) return true;   // Echo Park
        if (Math.hypot((lx - PARK_X) / 110.0, (lz - PARK_Z) / 80.0) < 1) return true;                    // the ballpark
        if (LaLandmarks.taken(lx, lz)) return true;                                                     // downtown's landmarks
        if (lx >= 1240 && lx < 1330 && lz >= 300 && lz < 380) return true;                               // Union Station
        if (Math.abs(lx - FWY_110) < 16 && lz > HILLS || Math.abs(lz - FWY_10) < 16) return true;           // under the freeways
        if (Math.abs(lz - 230) < 28 && lx >= 90 && lx < 930) return true;                               // Hollywood Boulevard's frontage
        if (near101(lx, lz) < 18) return true;                                                          // under the 101
        return false;
    }

    /** How far a spot is from the 101's line (from the stack at (920, 430) to Sunset at (430, 340)). */
    static double near101(int lx, int lz) {
        double ax = 920, az = 430, bx = 430, bz = 340, vx = bx - ax, vz = bz - az;
        double t = Math.max(0, Math.min(1, ((lx - ax) * vx + (lz - az) * vz) / (vx * vx + vz * vz)));
        return Math.hypot(lx - (ax + vx * t), lz - (az + vz * t));
    }

    // ---------------------------------------------------------------- filling the blocks

    static void fillBlock(BuildQueue.Builder b, int x0, int z0, int g, int[] bl) {
        int ax = bl[0], az = bl[1], ex = bl[2], ez = bl[3];
        if (ex - ax < 12 || ez - az < 12) return;
        int zone = zone((ax + ex) / 2, (az + ez) / 2);
        Random r = new Random(ax * 131L + az * 7L);
        switch (zone) {
            case 0 -> beverlyHills(b, x0, z0, g, ax, az, ex, ez, r);
            case 1 -> venice(b, x0, z0, g, ax, az, ex, ez, r);
            case 2, 3 -> midrise(b, x0, z0, g, ax, az, ex, ez, r, zone == 3 && Math.abs((az + ez) / 2 - 480) < 80);
            case 4 -> LaLandmarks.downtownBlock(b, x0, z0, g, ax, az, ex, ez, r);
            case 5 -> artsDistrict(b, x0, z0, g, ax, az, ex, ez, r);
            case 6 -> southLA(b, x0, z0, g, ax, az, ex, ez, r);
            default -> {
            }
        }
    }

    /** Mansions on big lots behind hedges: a pool, palms in the garden. Rodeo Drive's shops along its street. */
    static void beverlyHills(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r) {
        boolean rodeo = Math.abs((ax + ex) / 2 - 260) < 90 && az < 520;
        if (rodeo) {
            // the shopping street's shops: low, white and cream, big windows, awnings, names over the doors
            String[] names = {"MAISON", "ATELIER", "VELOUR", "BIJOU", "SOLEIL", "LUXE", "ORO", "SILK"};
            boolean west = ax < 260;
            int front = west ? ex : ax; // (the side facing the shopping street)
            for (int z = az + 2; z + 18 < ez; z += 20) {
                int w = 18, x1 = west ? front - 14 : front, x2 = west ? front : front + 14;
                BlockState wall = mc(r.nextBoolean() ? "smooth_quartz" : "smooth_sandstone");
                for (int x = x1; x <= x2; x++)
                    for (int zz = z; zz < z + w; zz++)
                        for (int y = g + 1; y <= g + 9; y++) {
                            boolean edge = x == x1 || x == x2 || zz == z || zz == z + w - 1;
                            if (!edge) continue;
                            boolean face = x == (west ? x2 : x1);
                            b.set(x0 + x, y, z0 + zz, face && y <= g + 5 && zz > z + 2 && zz < z + w - 3 ? mc("glass") : wall);
                        }
                for (int x = x1; x <= x2; x++) for (int zz = z; zz < z + w; zz++) b.set(x0 + x, g + 10, z0 + zz, mc("smooth_quartz_slab"));
                int fx = west ? x2 + 1 : x1 - 1;
                for (int zz = z + 2; zz < z + w - 2; zz++) b.set(x0 + fx, g + 6, z0 + zz, mc(r.nextBoolean() ? "black_wool" : "green_wool")); // the awning
                Districts.sign(b, names[r.nextInt(names.length)], z0 + z + w / 2, g + 9, x0 + fx, west ? Direction.EAST : Direction.WEST, 1, mc("gold_block"));
                shops++;
            }
            return;
        }
        // mansions: one per lot of about 50 x 50
        for (int lx = ax; lx + 44 < ex; lx += 52)
            for (int lz = az; lz + 44 < ez; lz += 52) {
                hedge(b, x0, z0, g, lx, lz, lx + 46, lz + 46);
                if (reserved(lx + 23, lz + 23)) continue;
                Estates.pool(b, x0 + lx + 6, z0 + lz + 30, g, 12, 7, "smooth_quartz");
                mansion(b, x0 + lx + 6, z0 + lz + 5, g, r.nextInt(3));
                for (int k = 0; k < 4; k++) {
                    Districts.palm(b, x0 + lx + 3 + k * 13, g, z0 + lz + 43, 10 + r.nextInt(5));
                    palms++;
                }
                mansions++;
            }
    }

    /** A mansion about 34 x 22: white modern (flat roofs, glass), Spanish (cream walls, red tile roof, arches) or grand (columns). */
    static void mansion(BuildQueue.Builder b, int x, int z, int g, int style) {
        String wall = style == 0 ? "white_concrete" : style == 1 ? "smooth_sandstone" : "smooth_quartz";
        String roof = style == 0 ? "smooth_stone_slab" : style == 1 ? "red_terracotta" : "gray_concrete";
        int w = 34, d = 22;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                b.set(x + dx, g, z + dz, mc("polished_andesite"));
                for (int y = g + 1; y <= g + 8; y++) {
                    if (!edge) {
                        if (y == g + 4) b.set(x + dx, y, z + dz, mc("oak_planks"));
                        continue;
                    }
                    boolean win = (y - g) % 4 != 0 && (dx % 4 == 2 || dz % 4 == 2) && !(dx == w / 2 && dz == d - 1 && y <= g + 3);
                    if (style == 0 && dz == d - 1) win = (y - g) % 4 != 0; // the modern one: a glass back to the pool
                    b.set(x + dx, y, z + dz, win ? mc("glass") : mc(wall));
                }
                int top = style == 1 ? g + 9 + Math.min(dz, d - 1 - dz) / 3 : g + 9;
                b.set(x + dx, top, z + dz, mc(roof));
            }
        // the front door, a porch with columns (the grand one) or an arch (the Spanish one)
        for (int y = g + 1; y <= g + 3; y++) b.set(x + w / 2, y, z, CityBuilder.AIR);
        if (style == 2) for (int dx = w / 2 - 6; dx <= w / 2 + 6; dx += 4) for (int y = g + 1; y <= g + 8; y++) b.set(x + dx, y, z - 3, mc("quartz_pillar"));
        if (style == 2) for (int dx = w / 2 - 7; dx <= w / 2 + 7; dx++) for (int dz = -4; dz <= -1; dz++) b.set(x + dx, g + 9, z + dz, mc("smooth_quartz_slab"));
        if (style == 1) for (int dx = w / 2 - 3; dx <= w / 2 + 3; dx++) b.set(x + dx, g + 5, z - 1, mc("red_terracotta"));
        // a drive and a fountain in front
        for (int dz = -12; dz < 0; dz++) for (int dx = -2; dx <= 2; dx++) b.set(x + w / 2 + dx, g, z + dz, mc("smooth_stone"));
        b.set(x + w / 2 + 6, g + 1, z - 6, mc("water"));
    }

    static void hedge(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez) {
        BlockState h = CityBuilder.leaves("oak_leaves");
        for (int x = ax; x <= ex; x++)
            for (int z = az; z <= ez; z++) {
                if (x != ax && x != ex && z != az && z != ez) continue;
                if (z == az && Math.abs(x - (ax + ex) / 2) < 3) continue; // the gate (the drive comes in from the street side)
                for (int y = g + 1; y <= g + 3; y++) b.set(x0 + x, y, z0 + z, h);
            }
    }

    /** The Venice canals: little bungalows on the banks, footbridges over the water, boats tied up. */
    static void venice(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r) {
        String[] walls = {"white_concrete", "light_blue_terracotta", "yellow_terracotta", "pink_terracotta", "cyan_terracotta", "white_terracotta"};
        for (int lx = ax; lx + 10 < ex; lx += 12)
            for (int lz = az; lz + 9 < ez; lz += 11) {
                boolean wet = false;
                for (int dx = -1; dx <= 11 && !wet; dx++) for (int dz = -1; dz <= 10 && !wet; dz++) if (canal(lx + dx, lz + dz)) wet = true;
                if (wet) continue;
                BlockState wall = mc(walls[r.nextInt(walls.length)]);
                for (int x = lx; x < lx + 9; x++)
                    for (int z = lz; z < lz + 8; z++)
                        for (int y = g + 1; y <= g + 4; y++) {
                            boolean edge = x == lx || x == lx + 8 || z == lz || z == lz + 7;
                            if (edge) b.set(x0 + x, y, z0 + z, y == g + 2 && (x + z) % 3 == 0 ? mc("glass_pane") : wall);
                        }
                for (int x = lx - 1; x <= lx + 9; x++) for (int z = lz - 1; z <= lz + 8; z++) b.set(x0 + x, g + 5, z0 + z, mc(r.nextBoolean() ? "dark_oak_slab" : "spruce_slab"));
                b.set(x0 + lx + 4, g + 1, z0 + lz + 7, CityBuilder.AIR);
                b.set(x0 + lx + 4, g + 2, z0 + lz + 7, CityBuilder.AIR);
                if (r.nextInt(3) == 0) {
                    Districts.palm(b, x0 + lx + 10, g, z0 + lz + 2, 9);
                    palms++;
                }
                canalHouses++;
            }
        // footbridges where the walks cross the canals: little arches
        for (int lx = ax; lx < ex; lx++)
            for (int lz = az; lz < ez; lz++) {
                if (!canal(lx, lz) || Math.floorMod(lx - 8 - 30, 64) != 0 && Math.floorMod(lz - 912 - 20, 40) != 0) continue;
                b.set(x0 + lx, g, z0 + lz, mc("spruce_planks"));
                b.set(x0 + lx, g + 1, z0 + lz, mc("spruce_fence"));
            }
    }

    /** Mid-rise blocks (Hollywood and mid-Wilshire): apartment buildings round a courtyard, office towers on Wilshire. */
    static void midrise(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r, boolean wilshire) {
        String[][] looks = {{"white_concrete", "glass"}, {"pink_terracotta", "glass"}, {"smooth_sandstone", "light_blue_stained_glass"}, {"light_gray_concrete", "gray_stained_glass"},
            {"yellow_terracotta", "glass"}, {"white_terracotta", "cyan_stained_glass"}};
        for (int lx = ax; lx + 20 <= ex; lx += 26)
            for (int lz = az; lz + 20 <= ez; lz += 26) {
                if (reserved(lx + 10, lz + 10)) continue;
                String[] look = looks[r.nextInt(looks.length)];
                int floors = wilshire ? 10 + r.nextInt(16) : 3 + r.nextInt(4);
                LaLandmarks.box(b, x0 + lx, z0 + lz, 20, 20, g, floors, mc(look[0]), mc(look[1]), wilshire ? 0 : 1);
                if (!wilshire && r.nextBoolean()) { // a little pool on the courtyard roof, a palm on the corner
                    Districts.palm(b, x0 + lx - 2, g, z0 + lz + 22, 11);
                    palms++;
                }
                if (wilshire) towers++;
                else apartments++;
                tallest = Math.max(tallest, floors * 4);
            }
    }

    /** The arts district over the river: brick warehouses with big murals and loading doors. */
    static void artsDistrict(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r) {
        String[] murals = {"red", "orange", "yellow", "lime", "cyan", "magenta", "purple", "pink"};
        for (int lx = ax; lx + 22 <= ex; lx += 28)
            for (int lz = az; lz + 30 <= ez; lz += 36) {
                if (reserved(lx + 10, lz + 10)) continue;
                LaLandmarks.box(b, x0 + lx, z0 + lz, 22, 30, g, 2 + r.nextInt(2), mc("bricks"), mc("glass"), 2);
                // a mural on the west wall: big bands of colour
                for (int z = lz + 2; z < lz + 28; z++)
                    for (int y = g + 1; y <= g + 7; y++)
                        b.set(x0 + lx - 1, y, z0 + z, mc(murals[Math.floorMod(z / 4 + y / 3 + lx, murals.length)] + "_concrete"));
                shops++;
            }
    }

    /** South LA: bungalows with lawns and palms, and on the corners the donut shop, the burger stand, gas. */
    static void southLA(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r) {
        String[] walls = {"white_concrete", "yellow_terracotta", "light_blue_terracotta", "pink_terracotta", "white_terracotta", "lime_terracotta"};
        boolean corner = r.nextInt(4) == 0;
        if (corner) {
            int kind = r.nextInt(3);
            if (kind == 0) LaLandmarks.donutShop(b, x0 + ax + 4, z0 + az + 4, g);
            else if (kind == 1) LaLandmarks.burgerStand(b, x0 + ax + 4, z0 + az + 4, g);
            else GasStation.build(b, x0 + ax + 4, z0 + az + 4, g);
            shops++;
            ax += 40;
        }
        for (int lx = ax; lx + 12 <= ex; lx += 16)
            for (int lz = az; lz + 12 <= ez; lz += 18) {
                if (reserved(lx + 6, lz + 6)) continue;
                BlockState wall = mc(walls[r.nextInt(walls.length)]);
                for (int x = lx; x < lx + 11; x++)
                    for (int z = lz; z < lz + 9; z++)
                        for (int y = g + 1; y <= g + 4; y++) {
                            boolean edge = x == lx || x == lx + 10 || z == lz || z == lz + 8;
                            if (edge) b.set(x0 + x, y, z0 + z, y == g + 2 && (x - lx) % 3 == 1 ? mc("glass_pane") : wall);
                        }
                for (int x = lx - 1; x <= lx + 11; x++) for (int z = lz - 1; z <= lz + 9; z++) b.set(x0 + x, g + 5, z0 + z, mc("red_terracotta"));
                b.set(x0 + lx + 5, g + 1, z0 + lz + 8, mc("oak_door[half=lower,facing=south]"));
                b.set(x0 + lx + 5, g + 2, z0 + lz + 8, mc("oak_door[half=upper,facing=south]"));
                if (r.nextInt(3) == 0) {
                    Districts.palm(b, x0 + lx + 12, g, z0 + lz + 10, 12 + r.nextInt(6));
                    palms++;
                }
                bungalows++;
            }
    }

    // ---------------------------------------------------------------- the hills

    static void observatory(BuildQueue.Builder b, int x0, int z0, int g) {
        int y = g + obsTop(), cx = x0 + OBS_X, cz = z0 + OBS_Z;
        // the lawn and the terrace in front (south), the monument on the lawn
        for (int dx = -40; dx <= 40; dx++) for (int dz = -30; dz <= 36; dz++) {
            if (Math.hypot(dx, dz * 1.2) > 44) continue;
            b.set(cx + dx, y, cz + dz, mc(dz > 14 && Math.abs(dx) < 30 ? "grass_block" : "smooth_stone"));
        }
        for (int k = 1; k <= 12; k++) b.set(cx, y + k, cz + 26, mc(k > 10 ? "chiseled_quartz_block" : "quartz_pillar"));
        // the building: a long white front, a big green-copper dome in the middle, a small dome at each end
        for (int dx = -26; dx <= 26; dx++) for (int dz = -8; dz <= 8; dz++) for (int k = 1; k <= 8; k++) {
            boolean edge = Math.abs(dx) == 26 || Math.abs(dz) == 8;
            if (edge) b.set(cx + dx, y + k, cz + dz, mc(k == 8 ? "smooth_quartz" : k <= 5 && dz == 8 && Math.abs(dx) % 5 == 2 ? "glass_pane" : "white_concrete"));
        }
        for (int dx = -26; dx <= 26; dx++) for (int dz = -8; dz <= 8; dz++) b.set(cx + dx, y + 9, cz + dz, mc("smooth_quartz_slab"));
        dome(b, cx, y + 9, cz, 9, "oxidized_cut_copper", "white_concrete");
        dome(b, cx - 22, y + 9, cz, 5, "oxidized_cut_copper", "white_concrete");
        dome(b, cx + 22, y + 9, cz, 5, "oxidized_cut_copper", "white_concrete");
        // the doors, the telescopes on the terrace
        for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 4; k++) b.set(cx + dx, y + k, cz + 8, CityBuilder.AIR);
        for (int dx : new int[]{-14, 14}) {
            b.set(cx + dx, y + 1, cz + 18, mc("iron_bars"));
            b.set(cx + dx, y + 2, cz + 18, mc("iron_block"));
        }
        Districts.sign(b, "OBSERVATORY", cx, y + 7, cz + 9, Direction.SOUTH, 1, mc("black_concrete"));
        // the road up: a switchback down the south slope
        for (int lz = OBS_Z + 36; lz < HILLS + 6; lz++) {
            int lx = OBS_X + (int) Math.round(18 * Math.sin((lz - OBS_Z) * 0.06));
            int h = hill(lx, lz);
            for (int w = -3; w <= 3; w++) {
                b.set(x0 + lx + w, g + h, z0 + lz, mc(w == 0 && lz % 6 < 3 ? "yellow_concrete" : "black_concrete"));
                for (int k = 1; k <= 3; k++) b.set(x0 + lx + w, g + h + k, z0 + lz, CityBuilder.AIR);
            }
        }
        landmarks |= 1;
    }

    /** A dome of radius r on top of a drum (its base at y). */
    static void dome(BuildQueue.Builder b, int cx, int y, int cz, int r, String roof, String drum) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > r + 0.5) continue;
                for (int k = 0; k < 2; k++) if (d > r - 1.2) b.set(cx + dx, y + k, cz + dz, mc(drum));
                int top = (int) Math.round(Math.sqrt(Math.max(0, r * r - d * d)));
                for (int k = Math.max(0, top - 1); k <= top; k++) b.set(cx + dx, y + 2 + k, cz + dz, mc(roof));
            }
        b.set(cx, y + 3 + r, cz, mc("lightning_rod"));
    }

    /** Modern houses stepping up the foot of the hills on stilts, glass to the view. */
    static void hillHouses(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(5);
        for (int lx = 30; lx < 1300; lx += 34) {
            if (Math.abs(lx - OBS_X) < 80) continue;
            int lz = HILLS - 30 - r.nextInt(30), h = hill(lx, lz);
            if (h < 6) continue;
            int base = g + h - 3;
            for (int[] leg : new int[][]{{0, 10}, {13, 10}, {0, 14}, {13, 14}})
                for (int y = g + hill(lx + leg[0], lz + leg[1]); y < base; y++) b.set(x0 + lx + leg[0], y, z0 + lz + leg[1], mc("gray_concrete"));
            for (int x = lx; x <= lx + 13; x++)
                for (int z = lz; z <= lz + 14; z++) {
                    b.set(x0 + x, base, z0 + z, mc("smooth_stone"));
                    boolean edge = x == lx || x == lx + 13 || z == lz || z == lz + 14;
                    for (int y = base + 1; y <= base + 4 && edge; y++) b.set(x0 + x, y, z0 + z, z == lz + 14 ? mc("glass") : mc("white_concrete"));
                    b.set(x0 + x, base + 5, z0 + z, mc("smooth_stone_slab"));
                }
            // the deck out front with a little pool
            for (int x = lx + 2; x <= lx + 11; x++) for (int z = lz + 15; z <= lz + 18; z++) b.set(x0 + x, base, z0 + z, mc(z > lz + 16 && x > lx + 3 && x < lx + 10 ? "water" : "spruce_planks"));
            apartments++;
        }
    }

    // ---------------------------------------------------------------- Hollywood and Sunset

    static void hollywood(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(11);
        int bz = 230;
        // the walk of stars on both pavements: a pink star in a dark square every few blocks, brass edges
        for (int lx = 92; lx < 928; lx++)
            for (int side : new int[]{-1, 1}) {
                int z = bz + side * 7;
                if (Math.floorMod(lx, 4) == 1) {
                    b.set(x0 + lx, g, z0 + z, mc("pink_terracotta"));
                    stars++;
                } else b.set(x0 + lx, g, z0 + z, mc(Math.floorMod(lx, 4) == 3 ? "gold_block" : "black_concrete"));
            }
        // the buildings along both sides: art deco fronts, theatres with marquees, the round record tower
        String[] marquee = {"STARLIGHT", "THE PALACE", "EL DORADO", "THE ROYAL", "PARAMOUNTE"};
        for (int lx = 100; lx + 22 < 900; lx += 26) {
            if (Math.abs(lx - 420) < 14 || Math.abs(lx - 600) < 14 || Math.abs(lx - 780) < 14) continue; // (the cross streets)
            for (int side : new int[]{-1, 1}) {
                int fz = bz + side * 10, z1 = fz + side * 16;
                int za = Math.min(fz, z1), zb = Math.max(fz, z1);
                int k = (lx / 26 + (side > 0 ? 1 : 0));
                if (k % 7 == 3) {
                    theatre(b, x0 + lx, z0 + za, z0 + zb, g, side, marquee[theatres % marquee.length]);
                    theatres++;
                } else if (k % 11 == 5 && side < 0) {
                    LaLandmarks.recordTower(b, x0 + lx + 11, z0 + za + 6, g);
                    landmarks |= 2;
                } else {
                    String[] walls = {"white_terracotta", "pink_terracotta", "light_blue_terracotta", "smooth_sandstone", "yellow_terracotta", "white_concrete"};
                    LaLandmarks.box(b, x0 + lx, z0 + za, 22, zb - za, g, 2 + r.nextInt(5), mc(walls[r.nextInt(walls.length)]), mc("glass"), 1);
                    // a neon sign hanging over the pavement
                    for (int y = g + 5; y <= g + 9; y++) b.set(x0 + lx + 11, y, z0 + fz - side, mc(r.nextBoolean() ? "magenta_stained_glass" : "cyan_stained_glass"));
                    shops++;
                }
            }
        }
    }

    /** A movie palace: a tall front with its name in lights, the marquee over the doors, a red carpet out to the street. */
    static void theatre(BuildQueue.Builder b, int x, int za, int zb, int g, int side, String name) {
        int front = side < 0 ? zb : za, back = side < 0 ? za : zb;
        for (int dx = 0; dx < 22; dx++)
            for (int z = Math.min(front, back); z <= Math.max(front, back); z++)
                for (int y = g + 1; y <= g + 14; y++) {
                    boolean edge = dx == 0 || dx == 21 || z == front || z == back;
                    if (!edge) continue;
                    BlockState st = mc(y >= g + 12 ? "gold_block" : "red_terracotta");
                    if (z == front && y <= g + 3 && dx > 6 && dx < 15) st = CityBuilder.AIR;
                    b.set(x + dx, y, z, st);
                }
        int mz = front + (side < 0 ? 1 : -1);
        for (int dx = 2; dx < 20; dx++) for (int y = g + 4; y <= g + 6; y++) b.set(x + dx, y, mz, mc(y == g + 5 ? "white_concrete" : "glowstone"));
        Districts.sign(b, name.length() > 9 ? name.substring(0, 9) : name, x + 11, g + 11, mz, side < 0 ? Direction.SOUTH : Direction.NORTH, 1, mc("yellow_concrete"));
        for (int z = mz; z != mz + (side < 0 ? 6 : -6); z += side < 0 ? 1 : -1) for (int dx = 8; dx < 14; dx++) b.set(x + dx, g, z, mc("red_wool"));
    }

    /** Sunset: huge billboards on legs along the strip (all made-up ads). */
    static void sunsetBillboards(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] ads = {"DRINK SUNNY", "GO SURF", "NEW SHOW", "LA LA LAND", "STAR TOURS", "SUNSCREEN", "MOVIE NIGHT", "BIG BURGER"};
        String[] colours = {"orange", "light_blue", "magenta", "yellow", "lime", "red", "purple", "cyan"};
        int k = 0;
        for (int lx = 440; lx + 30 < 920; lx += 60) {
            if (Math.abs(lx + 14 - 600) < 20 || Math.abs(lx + 14 - 780) < 20) continue;
            int z = 340 - 12;
            for (int y = g + 1; y <= g + 10; y++) for (int dx : new int[]{6, 22}) b.set(x0 + lx + dx, y, z0 + z, mc("iron_bars"));
            String c = colours[k % colours.length];
            for (int dx = 0; dx < 30; dx++) for (int y = g + 11; y <= g + 19; y++) b.set(x0 + lx + dx, y, z0 + z, mc(y == g + 11 || y == g + 19 ? "black_concrete" : c + "_concrete"));
            Districts.sign(b, ads[k % ads.length].length() > 7 ? ads[k % ads.length].split(" ")[0] : ads[k % ads.length], x0 + lx + 15, g + 17, z0 + z + 1, Direction.SOUTH, 1, mc("white_concrete"));
            billboards++;
            k++;
        }
    }

    // ---------------------------------------------------------------- Echo Park, the ballpark, the viaduct

    static void echoPark(BuildQueue.Builder b, int x0, int z0, int g) {
        // palms round the lake, a fountain jet in the middle, rowboats, a path round
        for (int a = 0; a < 360; a += 12) {
            double t = Math.toRadians(a);
            int lx = LAKE_X + (int) Math.round(Math.cos(t) * 60), lz = LAKE_Z + (int) Math.round(Math.sin(t) * 36);
            Districts.palm(b, x0 + lx, g, z0 + lz, 12 + (a / 12) % 5);
            palms++;
        }
        for (int a = 0; a < 360; a += 2) {
            double t = Math.toRadians(a);
            int lx = LAKE_X + (int) Math.round(Math.cos(t) * 56), lz = LAKE_Z + (int) Math.round(Math.sin(t) * 33);
            b.set(x0 + lx, g, z0 + lz, mc("smooth_stone"));
        }
        for (int y = g + 1; y <= g + 7; y++) b.set(x0 + LAKE_X, y, z0 + LAKE_Z, mc(y == g + 7 ? "white_stained_glass" : "water"));
        landmarks |= 4;
    }

    static void ballpark(BuildQueue.Builder b, int x0, int z0, int g) {
        int cx = x0 + PARK_X, cz = z0 + PARK_Z;
        // the field: a diamond in a fan of grass, the stands stepping up round it, light towers, the car park round that
        for (int dx = -100; dx <= 100; dx++)
            for (int dz = -70; dz <= 70; dz++) {
                double rr = Math.hypot(dx / 100.0, dz / 70.0);
                if (rr > 1) continue;
                int x = cx + dx, z = cz + dz;
                double fx = dx, fz = dz + 40; // (home plate toward the south)
                double fan = Math.hypot(fx, fz);
                boolean field = fz < 0 && fan < 62 && Math.abs(Math.atan2(fx, -fz)) < Math.PI / 4 + 0.05 || fan < 8;
                if (field) {
                    boolean dirt = fan < 8 || Math.abs(fan - 22) < 3 || Math.abs(Math.abs(fx) - Math.abs(fz)) < 1.5 && fan < 28;
                    b.set(x, g, z, mc(dirt ? "red_sand" : Math.floorMod(dx / 4 + dz / 4, 2) == 0 ? "grass_block" : "moss_block"));
                    continue;
                }
                if (rr < 0.8 && fan < 80) {
                    int tier = (int) ((fan - 62) / 2);
                    for (int y = g + 1; y <= g + Math.min(18, Math.max(1, tier)); y++)
                        b.set(x, y, z, mc(y == g + Math.min(18, Math.max(1, tier)) ? (Math.floorMod(dx, 3) == 0 ? "white_concrete" : "blue_concrete") : "light_gray_concrete"));
                    continue;
                }
                b.set(x, g, z, mc(Math.floorMod(dx, 3) == 0 && Math.floorMod(dz, 8) < 6 ? "white_concrete" : "black_concrete"));
            }
        for (int[] t : new int[][]{{-55, -20}, {55, -20}, {-30, -60}, {30, -60}}) {
            for (int y = g + 1; y <= g + 32; y++) b.set(cx + t[0], y, cz + t[1], mc("iron_bars"));
            for (int dx = -2; dx <= 2; dx++) b.set(cx + t[0] + dx, g + 33, cz + t[1], mc("sea_lantern"));
        }
        Districts.sign(b, "BALLPARK", cx, g + 22, cz + 78, Direction.SOUTH, 2, mc("blue_concrete"));
        for (int dx = -36; dx <= 36; dx++) for (int y = g + 14; y <= g + 24; y++) b.set(cx + dx, y, cz + 77, mc("white_concrete"));
        landmarks |= 8;
    }

    /** The arched viaduct over the river (on the street at z 640): two big white arches over the deck. */
    static void viaduct(BuildQueue.Builder b, int x0, int z0, int g) {
        int z = 640;
        for (int lx = RIVER0 - 30; lx < Math.min(W, RIVER1 + 30); lx++) {
            double t = (lx - (RIVER0 - 30)) / (double) (RIVER1 - RIVER0 + 60);
            int top = g + 2 + (int) Math.round(18 * Math.sin(Math.PI * t));
            for (int side : new int[]{-7, 7}) {
                b.set(x0 + lx, top, z0 + z + side, mc("white_concrete"));
                b.set(x0 + lx, top + 1, z0 + z + side, mc("white_concrete"));
                if (Math.floorMod(lx, 6) == 0) for (int y = g + 1; y < top; y++) b.set(x0 + lx, y, z0 + z + side, mc("iron_bars"));
            }
            for (int y = g - 3; y < g; y++) if (river(lx) && Math.floorMod(lx - RIVER0, 12) == 0) for (int dz = -7; dz <= 7; dz++) b.set(x0 + lx, y, z0 + z + dz, mc("white_concrete"));
        }
        landmarks |= 16;
    }

    /** Palms down both pavements of every street (tall and skinny, the LA way), every 14 blocks. */
    static void streetPalms(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(3);
        for (int[] e : EW)
            for (int lx = e[1] + 7; lx < e[2]; lx += 14) {
                if (river(lx) || Math.abs(lx - FWY_110) < 14) continue;
                for (int side : new int[]{-1, 1}) {
                    int lz = e[0] + side * (e[3] - 1);
                    if (street(lx, lz) == null || crossingNear(lx, lz) || hill(lx, lz) > 0) continue;
                    Districts.palm(b, x0 + lx, g, z0 + lz, 14 + r.nextInt(7));
                    palms++;
                }
            }
        for (int[] n : NS)
            for (int lz = n[1] + 7; lz < n[2]; lz += 14)
                for (int side : new int[]{-1, 1}) {
                    int lx = n[0] + side * (n[3] - 1);
                    if (street(lx, lz) == null || crossingNear(lx, lz) || hill(lx, lz) > 0 || Math.abs(lz - FWY_10) < 14) continue;
                    Districts.palm(b, x0 + lx, g, z0 + lz, 14 + r.nextInt(7));
                    palms++;
                }
    }

    /**
     * The little things on the pavements between the palms: tall street lamps with an arm out over the road, red
     * hydrants, bus benches with an ad on the back, newspaper boxes, bins.
     */
    static void streetFurniture(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int[] e : EW)
            for (int lx = e[1] + 14; lx < e[2]; lx += 14)
                for (int side : new int[]{-1, 1}) {
                    int lz = e[0] + side * (e[3] - 1);
                    if (river(lx) || street(lx, lz) == null || crossingNear(lx, lz) || hill(lx, lz) > 0 || Math.abs(lx - FWY_110) < 14) continue;
                    furniture(b, x0 + lx, z0 + lz, g, Math.floorMod(lx / 14 + side, 4), side, true);
                }
        for (int[] n : NS)
            for (int lz = n[1] + 14; lz < n[2]; lz += 14)
                for (int side : new int[]{-1, 1}) {
                    int lx = n[0] + side * (n[3] - 1);
                    if (street(lx, lz) == null || crossingNear(lx, lz) || hill(lx, lz) > 0 || Math.abs(lz - FWY_10) < 14) continue;
                    furniture(b, x0 + lx, z0 + lz, g, Math.floorMod(lz / 14 + side, 4), side, false);
                }
    }

    /** One thing on a pavement at (x, z): 0 a lamp, 1 a hydrant, 2 a bench, 3 a bin and a newspaper box. side: which kerb. */
    static void furniture(BuildQueue.Builder b, int x, int z, int g, int kind, int side, boolean alongX) {
        int ox = alongX ? 0 : -side, oz = alongX ? -side : 0; // (toward the road)
        switch (kind) {
            case 0 -> {
                for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z, mc("gray_concrete"));
                b.set(x + ox, g + 8, z + oz, mc("gray_concrete"));
                b.set(x + 2 * ox, g + 8, z + 2 * oz, mc("gray_concrete"));
                b.set(x + 2 * ox, g + 7, z + 2 * oz, mc("ochre_froglight"));
                lamps++;
            }
            case 1 -> {
                b.set(x, g + 1, z, mc("red_terracotta"));
                b.set(x, g + 2, z, mc("red_nether_brick_wall"));
                hydrants++;
            }
            case 2 -> {
                for (int k = -1; k <= 1; k++) {
                    int bx = x + (alongX ? k : 0), bz = z + (alongX ? 0 : k);
                    b.set(bx, g + 1, bz, mc("spruce_stairs[facing=" + (alongX ? (side < 0 ? "north" : "south") : (side < 0 ? "west" : "east")) + "]"));
                    b.set(bx - ox, g + 2, bz - oz, mc(k == 0 ? "yellow_concrete" : "white_concrete"));
                }
                benches++;
            }
            default -> {
                b.set(x, g + 1, z, mc("green_terracotta"));
                b.set(x + (alongX ? 1 : 0), g + 1, z + (alongX ? 0 : 1), mc("blue_concrete"));
            }
        }
    }

    static boolean crossingNear(int lx, int lz) {
        for (int[] e : EW) if (Math.abs(lz - e[0]) <= e[3] + 4 && lx >= e[1] && lx < e[2]) for (int[] n : NS) if (Math.abs(lx - n[0]) <= n[3] + 4 && lz >= n[1] && lz < n[2]) return true;
        return false;
    }

    // ---------------------------------------------------------------- the freeways

    /** 0: the 110 north-south (8 up), 1: the 10 across the south (rising to 16 over the 110), 2: the 101 from the stack up to Hollywood (16 up, down to the ground at the end). */
    static void freeway(BuildQueue.Builder b, int x0, int z0, int g, int k) {
        Roads.Style st = new Roads.Style();
        st.lanesEachWay = 3;
        st.median = true;
        st.pillar = mc("light_gray_concrete");
        st.under = mc("light_gray_concrete");
        st.lampEvery = 30;
        List<Vec3> path;
        if (k == 0) path = Roads.line(x0 + FWY_110, z0 + HILLS + 10, x0 + FWY_110, z0 + D - 1, s -> g + 8);
        else if (k == 1) path = Roads.line(x0, z0 + FWY_10, x0 + W - 1, z0 + FWY_10, s -> {
            double d = Math.abs(s - FWY_110);
            return g + 8 + (d < 40 ? 8 : d < 160 ? 8 * (1 - (d - 40) / 120) : 0);
        });
        else {
            double len = Math.hypot(920 - 430, 430 - 340);
            path = Roads.line(x0 + 920, z0 + 430, x0 + 430, z0 + 340, s -> {
                double fromEnd = len - s;
                return fromEnd < 160 ? g + 16 * Math.max(0, fromEnd - 20) / 140 : g + 16;
            });
        }
        freewayBlocks += Roads.lay(b, path, 22, st).size();
        Roads.pillars(b, path, 22, g, st);
        // green signs over the lanes every so often
        for (int i = 120; i < path.size(); i += 400) {
            Vec3 p = path.get(i);
            int y = (int) Math.floor(p.y + 0.5);
            if (y - g < 6) continue;
            Vec3 a = path.get(Math.min(path.size() - 1, i + 1)).subtract(path.get(i - 1));
            boolean alongX = Math.abs(a.x) > Math.abs(a.z);
            for (int o = -11; o <= 11; o++) for (int dy = 6; dy <= 8; dy++)
                b.set((int) Math.floor(p.x) + (alongX ? 0 : o), y + dy, (int) Math.floor(p.z) + (alongX ? o : 0), mc(dy == 8 ? "white_concrete" : "green_concrete"));
        }
    }

    // ---------------------------------------------------------------- cars

    static int parkCars(ServerLevel level, int x0, int z0, int g) {
        Random r = new Random(x0 * 7L + z0);
        int n = 0;
        DyeColor[] col = {DyeColor.WHITE, DyeColor.BLACK, DyeColor.GRAY, DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.LIGHT_GRAY};
        // parked along the kerbs of the streets
        for (int tries = 0; tries < 600 && n < 80; tries++) {
            int[] e = EW[r.nextInt(EW.length)];
            int lx = e[1] + 10 + r.nextInt(Math.max(1, e[2] - e[1] - 20)), side = r.nextBoolean() ? 1 : -1, lz = e[0] + side * (e[3] - 4);
            if (river(lx) || crossingNear(lx, lz) || Math.abs(lx - FWY_110) < 14 || hill(lx, lz) > 0) continue;
            var type = r.nextInt(6) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR : r.nextInt(8) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR
                : r.nextInt(12) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY : com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR;
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, level);
            car.snapTo(x0 + lx + 0.5, g + 1, z0 + lz + 0.5, side > 0 ? 90 : 270, 0);
            if (type != com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY) car.setColor(col[r.nextInt(col.length)]);
            if (level.addFreshEntity(car)) n++;
        }
        return n;
    }
}
