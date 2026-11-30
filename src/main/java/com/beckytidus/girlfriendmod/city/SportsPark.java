package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The sports park, every field at its real size (one block is a metre): the stadium with a 105 x 68 m football
 * pitch inside a 400 m eight-lane running track; an American football field (120 x 53⅓ yards); a baseball diamond
 * (90 ft bases, the mound at 60 ft 6 in, the fence 100 m out); basketball courts (28 x 15 m, rims at 3.05 m); tennis
 * courts (23.77 x 10.97 m); beach volleyball (16 x 8 m); the 50 m pool and a diving pool; the ice arena (a 60 x 30 m
 * rink for skating and hockey); an archery range; and the skate park. {@link Sports} keeps score.
 *
 * <p>From the corner (x east, z south): roads along z 8 and z 150 and x 8; the stadium centred on (120, 80); football
 * from x 240; baseball's home plate at (372, 128); courts from x 495; the pool from x 40, z 175; the ice arena from x
 * 170, z 165; the skate park from x 300, z 170; the archery range from x 400, z 170.
 */
public final class SportsPark {
    public static final int W = 620, D = 350;
    // the stadium
    public static final int SCX = 120, SCZ = 80;
    public static final double TRACK_R = 36.5, TRACK_L = 42.195, LANES = 9.76;
    // the football pitch, 105 x 68
    public static final int PX0 = 68, PX1 = 172, PZ0 = 46, PZ1 = 113;
    // American football: 110 x 49
    public static final int FX0 = 240, FX1 = 349, FZ0 = 24, FZ1 = 72;
    // baseball
    public static final int HX = 372, HZ = 128;
    public static final double BASE = 27.43, MOUND = 18.44, FENCE = 100;
    // basketball courts (x0, z0 of each), 28 x 15
    public static final int[][] HOOPS = {{495, 24}, {535, 24}, {495, 46}, {535, 46}};
    // tennis (x0, z0), 24 x 11
    public static final int[][] TENNIS = {{495, 78}, {535, 78}, {495, 104}, {535, 104}};
    // volleyball (x0, z0), 16 x 8
    public static final int[][] VOLLEY = {{580, 80}, {580, 106}};
    // pools
    public static final int POOL_X = 40, POOL_Z = 175, POOL_W = 50, POOL_D = 25;
    public static final int DIVE_X = 100, DIVE_Z = 177;
    // the ice arena and its 60 x 30 rink
    public static final int ARENA_X0 = 170, ARENA_Z0 = 165, ARENA_X1 = 269, ARENA_Z1 = 225;
    public static final int RINK_X0 = 190, RINK_Z0 = 180, RINK_X1 = 249, RINK_Z1 = 209;
    // archery: the shooting line along x 400, targets out east
    public static final int ARCH_X = 404, ARCH_Z0 = 176, ARCH_Z1 = 226;
    public static final int[] ARCH_DIST = {18, 30, 50, 70};
    public static BlockPos lastOrigin;
    public static int lastGround;

    private SportsPark() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    /** Distance from the inside edge of the track's lane 1 (negative inside the infield). */
    public static double trackOffset(double x, double z) {
        double dx = Math.abs(x - SCX - 0.5), dz = z - SCZ - 0.5;
        double d = dx <= TRACK_L ? Math.abs(dz) : Math.hypot(dx - TRACK_L, dz);
        return d - TRACK_R;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> roads(b, x0, z0, g));
        steps.add(b -> stadium(b, x0, z0, g));
        steps.add(b -> stands(b, x0, z0, g));
        steps.add(b -> football(b, x0, z0, g));
        steps.add(b -> baseball(b, x0, z0, g));
        steps.add(b -> courts(b, x0, z0, g));
        steps.add(b -> pools(b, x0, z0, g));
        steps.add(b -> arena(b, x0, z0, g));
        steps.add(b -> skatePark(b, x0, z0, g));
        steps.add(b -> archery(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Sports.forgetAll();
            BlockPos spawn = new BlockPos(x0 + SCX, g + 1, z0 + 153);
            Districts.save(level, "sports", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void roads(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 14;
        st.edge = mc("smooth_stone");
        Roads.lay(b, Roads.line(x0, z0 + 8, x0 + W - 1, z0 + 8, d -> g), 12, st);
        Roads.lay(b, Roads.line(x0, z0 + 150, x0 + W - 1, z0 + 150, d -> g), 10, st);
        Roads.lay(b, Roads.line(x0 + 8, z0, x0 + 8, z0 + D - 1, d -> g), 12, st);
        // the welcome arch over the middle road
        int ax = x0 + SCX;
        for (int y = g + 1; y <= g + 10; y++) for (int z : new int[]{z0 + 144, z0 + 156}) b.set(ax, y, z, mc("white_concrete"));
        for (int z = z0 + 144; z <= z0 + 156; z++) for (int y = g + 10; y <= g + 15; y++) b.set(ax, y, z, mc("blue_concrete"));
        Districts.sign(b, "SPORTS", z0 + 150, g + 14, ax - 1, Direction.WEST, 1, mc("white_concrete"));
        Districts.sign(b, "SPORTS", z0 + 150, g + 14, ax + 1, Direction.EAST, 1, mc("white_concrete"));
    }

    // ---------------------------------------------------------------- the stadium

    private static void stadium(BuildQueue.Builder b, int x0, int z0, int g) {
        int reach = (int) (TRACK_L + TRACK_R + LANES + 2);
        for (int x = SCX - reach; x <= SCX + reach; x++) for (int z = SCZ - (int) (TRACK_R + LANES + 2); z <= SCZ + (int) (TRACK_R + LANES + 2); z++) {
            double off = trackOffset(x, z);
            int X = x0 + x, Z = z0 + z;
            if (off >= 0 && off < LANES) {
                // the track: red, white kerb inside, white line outside, lane lines on the straights, the finish line
                boolean lane = Math.abs(x - SCX) <= TRACK_L && Math.abs((off % 1.22)) < 0.18 && off > 0.6;
                boolean finish = x == SCX + (int) TRACK_L && z > SCZ;
                boolean start = x == SCX - (int) TRACK_L && z > SCZ && (int) off % 2 == 0;
                b.set(X, g, Z, off < 0.6 || off > LANES - 0.6 || finish ? mc("white_concrete") : lane || start ? mc("white_terracotta") : mc("red_terracotta"));
            } else if (off < 0) {
                b.set(X, g, Z, pitch(x, z));
            } else if (off < LANES + 2) b.set(X, g, Z, mc("red_terracotta"));
        }
        // the goals: 7.32 m wide, 2.44 m high, nets behind
        for (int s : new int[]{-1, 1}) {
            int gx = x0 + (s < 0 ? PX0 : PX1), cz = z0 + SCZ;
            for (int dz = -4; dz <= 4; dz++) {
                b.set(gx, g + 3, cz + dz, mc("white_concrete"));
                if (Math.abs(dz) == 4) for (int y = g + 1; y <= g + 2; y++) b.set(gx, y, cz + dz, mc("white_concrete"));
                for (int y = g + 1; y <= g + 3; y++) b.set(gx + s * 2, y, cz + dz, mc("white_stained_glass_pane[north=true,south=true]"));
                b.set(gx + s, g + 3, cz + dz, mc("white_stained_glass_pane[east=true,west=true]"));
            }
            for (int y = g + 1; y <= g + 3; y++) for (int k = 1; k <= 2; k++) {
                b.set(gx + s * k, y, cz - 4, mc("white_stained_glass_pane[east=true,west=true]"));
                b.set(gx + s * k, y, cz + 4, mc("white_stained_glass_pane[east=true,west=true]"));
            }
        }
        // corner flags
        for (int[] c : new int[][]{{PX0, PZ0}, {PX1, PZ0}, {PX0, PZ1}, {PX1, PZ1}}) {
            b.set(x0 + c[0], g + 1, z0 + c[1], mc("oak_fence"));
            b.set(x0 + c[0], g + 2, z0 + c[1], mc("yellow_wool"));
        }
        // benches by the halfway line
        for (int dx = -8; dx <= 8; dx++) if (Math.abs(dx) > 2) b.set(x0 + SCX + dx, g + 1, z0 + PZ0 - 3, mc("spruce_stairs[facing=north]"));
        kiosk(b, x0 + SCX + 11, g, z0 + PZ0 - 3, "north");
        // the finish line and the 100 m start
        Districts.textFlat(b, "FINISH", x0 + SCX + (int) TRACK_L - 12, g, z0 + SCZ + (int) TRACK_R + 11, 1, mc("white_concrete"));
    }

    /** A little stand with a bell: ring it for balls. */
    static void kiosk(BuildQueue.Builder b, int x, int g, int z, String facing) {
        b.set(x, g + 1, z, mc("spruce_planks"));
        b.set(x, g + 2, z, mc("bell[attachment=floor,facing=" + facing + "]"));
        b.set(x + 1, g + 1, z, mc("barrel[facing=up]"));
    }

    /** The football pitch: mown stripes, and the lines (all at their real sizes). */
    private static BlockState pitch(int x, int z) {
        if (x < PX0 || x > PX1 || z < PZ0 || z > PZ1) return mc("grass_block");
        int lx = x - PX0, lz = z - PZ0; // 0..104, 0..67
        double cz = 33.5, cx = 52;
        boolean line = lx == 0 || lx == 104 || lz == 0 || lz == 67 || lx == 52;
        if (Math.abs(Math.hypot(lx - cx, lz - cz) - 9.15) < 0.5) line = true;
        for (int s = 0; s < 2; s++) {
            int ex = s == 0 ? lx : 104 - lx; // from that end's goal line
            // the penalty area, 16.5 deep, 40.32 wide
            if ((ex == 16 && Math.abs(lz - cz) <= 20.2) || (ex <= 16 && Math.abs(Math.abs(lz - cz) - 20.2) < 0.5)) line = true;
            // the goal area, 5.5 deep, 18.32 wide
            if ((ex == 5 && Math.abs(lz - cz) <= 9.2) || (ex <= 5 && Math.abs(Math.abs(lz - cz) - 9.2) < 0.5)) line = true;
            // the penalty spot and the arc
            if (ex == 11 && Math.abs(lz - cz) < 0.6) line = true;
            if (ex > 16 && Math.abs(Math.hypot(ex - 11, lz - cz) - 9.15) < 0.5) line = true;
        }
        if (lx == 52 && Math.abs(lz - cz) < 0.6) line = true;
        if (line) return mc("white_concrete");
        return (lx * 20 / 105) % 2 == 0 ? mc("grass_block") : mc("moss_block");
    }

    /** Stands all the way round: rows rising away from the track, blue and white seats, four gates, floodlights, a scoreboard. */
    private static void stands(BuildQueue.Builder b, int x0, int z0, int g) {
        int reach = (int) (TRACK_L + TRACK_R + LANES + 15);
        for (int x = SCX - reach; x <= SCX + reach; x++) for (int z = SCZ - (int) (TRACK_R + LANES + 15); z <= SCZ + (int) (TRACK_R + LANES + 15); z++) {
            double off = trackOffset(x, z) - LANES - 2;
            if (off < 0 || off > 13) continue;
            boolean gate = Math.abs(x - SCX) <= 2 || Math.abs(z - SCZ) <= 2;
            int X = x0 + x, Z = z0 + z;
            if (gate) continue;
            int rows = Math.min(12, (int) off + 1);
            if (off > 12) {
                for (int y = g + 1; y <= g + 16; y++) b.set(X, y, Z, y % 5 == 0 ? mc("blue_concrete") : mc("white_concrete"));
                continue;
            }
            for (int y = g + 1; y <= g + rows; y++) b.set(X, y, Z, y == g + rows ? (((x + z) & 3) == 0 ? mc("white_concrete") : mc("blue_concrete")) : mc("light_gray_concrete"));
        }
        // floodlights on the four corners
        int fx = (int) (TRACK_L + TRACK_R * 0.7) + 6, fz = (int) (TRACK_R * 0.7) + 6;
        for (int[] c : new int[][]{{-fx, -fz}, {fx, -fz}, {-fx, fz}, {fx, fz}}) {
            int x = x0 + SCX + c[0], z = z0 + SCZ + c[1];
            for (int y = g + 1; y <= g + 34; y++) b.set(x, y, z, mc("iron_bars"));
            for (int dx = -2; dx <= 2; dx++) for (int dy = 0; dy <= 2; dy++) b.set(x + dx, g + 35 + dy, z, mc("sea_lantern"));
        }
        // the scoreboard over the east end
        int sx = x0 + SCX + (int) (TRACK_L + TRACK_R + LANES + 14);
        for (int z = z0 + SCZ - 16; z <= z0 + SCZ + 16; z++) for (int y = g + 17; y <= g + 27; y++) b.set(sx, y, z, mc("black_concrete"));
        Districts.sign(b, "HOME 0-0", z0 + SCZ, g + 25, sx - 1, Direction.WEST, 1, mc("yellow_concrete"));
    }

    // ---------------------------------------------------------------- American football

    private static void football(BuildQueue.Builder b, int x0, int z0, int g) {
        double yd = 0.9144;
        int len = FX1 - FX0 + 1; // 110
        for (int x = FX0; x <= FX1; x++) for (int z = FZ0; z <= FZ1; z++) {
            double ydX = (x - FX0 + 0.5) / yd; // yards from the back of the west end zone (at the block's middle)
            boolean endZone = ydX < 10 || ydX >= 110;
            boolean side = z == FZ0 || z == FZ1 || x == FX0 || x == FX1;
            boolean yardLine = !endZone && Math.abs((ydX - 10) - Math.round((ydX - 10) / 5) * 5) < 0.55;
            boolean goal = Math.abs(ydX - 10) < 0.55 || Math.abs(ydX - 110) < 0.55;
            BlockState st;
            if (side || goal || yardLine) st = mc("white_concrete");
            else if (endZone) st = ydX < 10 ? mc("blue_concrete") : mc("red_concrete");
            else st = ((int) ((ydX - 10) / 5) & 1) == 0 ? mc("grass_block") : mc("moss_block");
            b.set(x0 + x, g, z0 + z, st);
        }
        // the numbers every ten yards (both sides), and the end zone names
        String[] nums = {"10", "20", "30", "40", "50", "40", "30", "20", "10"};
        for (int k = 0; k < nums.length; k++) {
            int x = FX0 + (int) Math.round((20 + k * 10) * yd) - 3;
            Districts.textFlat(b, nums[k], x0 + x, g, z0 + FZ1 - 11, 1, mc("white_concrete"));
            Districts.textFlat(b, nums[k], x0 + x, g, z0 + FZ0 + 6, 1, mc("white_concrete"));
        }
        // goalposts: uprights 5.64 m apart, crossbar 3.05 m up, at the back of each end zone
        int cz = (FZ0 + FZ1) / 2;
        for (int x : new int[]{FX0, FX1}) {
            int X = x0 + x;
            for (int y = g + 1; y <= g + 3; y++) b.set(X, y, z0 + cz, mc("yellow_concrete"));
            for (int dz = -3; dz <= 3; dz++) b.set(X, g + 4, z0 + cz + dz, mc("yellow_concrete"));
            for (int y = g + 4; y <= g + 13; y++) {
                b.set(X, y, z0 + cz - 3, mc("yellow_concrete"));
                b.set(X, y, z0 + cz + 3, mc("yellow_concrete"));
            }
        }
        kiosk(b, x0 + FX0 + 4, g, z0 + FZ1 + 1, "north");
        // bleachers on both sides
        bleachers(b, x0 + FX0 + 10, x0 + FX1 - 10, z0 + FZ1 + 2, 1, 7, g, "red");
        bleachers(b, x0 + FX0 + 10, x0 + FX1 - 10, z0 + FZ0 - 2, -1, 7, g, "blue");
    }

    /** Rows of seats rising away from a field (dir is the way they rise). */
    static void bleachers(BuildQueue.Builder b, int xa, int xb, int zFront, int dir, int rows, int g, String colour) {
        for (int r = 0; r < rows; r++) for (int x = xa; x <= xb; x++) {
            int z = zFront + dir * r;
            for (int y = g + 1; y < g + 1 + r; y++) b.set(x, y, z, mc("gray_concrete"));
            b.set(x, g + 1 + r, z, (x & 1) == 0 ? mc(colour + "_concrete") : mc("white_concrete"));
        }
        for (int x = xa; x <= xb; x++) for (int y = g + 1; y <= g + rows + 2; y++) b.set(x, y, zFront + dir * rows, mc("gray_concrete"));
    }

    // ---------------------------------------------------------------- baseball

    private static void baseball(BuildQueue.Builder b, int x0, int z0, int g) {
        // home plate at (HX, HZ); first base out along +x, third along -z, the outfield north-east
        for (int x = HX - 22; x <= HX + (int) FENCE + 6; x++) for (int z = HZ - (int) FENCE - 6; z <= HZ + 22; z++) {
            double dx = x - HX, dz = HZ - z; // dz grows toward the outfield
            double r = Math.hypot(dx, dz);
            int X = x0 + x, Z = z0 + z;
            boolean fair = dx >= -0.5 && dz >= -0.5;
            if (!fair) {
                // foul ground behind and beside the plate: dirt near it, grass further out
                if (r < 20) b.set(X, g, Z, mc("packed_mud"));
                continue;
            }
            if (r > FENCE + 0.5) continue;
            // the foul lines
            if ((Math.abs(dx) < 0.5 || Math.abs(dz) < 0.5) && r < FENCE) {
                b.set(X, g, Z, mc("white_concrete"));
                continue;
            }
            double mx = MOUND / Math.sqrt(2), mr = Math.hypot(dx - mx, dz - mx);
            boolean basePath = (Math.abs(dz) < 1.5 || Math.abs(dx) < 1.5 || Math.abs(dz - BASE) < 1.5 || Math.abs(dx - BASE) < 1.5) && dx <= BASE + 1.5 && dz <= BASE + 1.5;
            boolean infieldDirt = mr < 29 && !(dx < BASE - 1.5 && dz < BASE - 1.5 && dx > 1.5 && dz > 1.5);
            if (r > FENCE - 4.5) b.set(X, g, Z, mc("coarse_dirt")); // the warning track
            else if (mr < 2.7) b.set(X, g, Z, mc("packed_mud"));
            else if (basePath || infieldDirt) b.set(X, g, Z, mc("packed_mud"));
            else b.set(X, g, Z, r > 40 && (((int) (r / 6)) & 1) == 0 ? mc("moss_block") : mc("grass_block"));
        }
        // the mound and the rubber, the bases, home plate
        int mx = HX + (int) Math.round(MOUND / Math.sqrt(2)), mz = HZ - (int) Math.round(MOUND / Math.sqrt(2));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(x0 + mx + dx, g + 1, z0 + mz + dz, mc("mud_brick_slab[type=bottom]"));
        b.set(x0 + mx, g + 1, z0 + mz, mc("smooth_quartz_slab[type=bottom]"));
        int bs = (int) Math.round(BASE);
        b.set(x0 + HX + bs, g + 1, z0 + HZ, mc("smooth_quartz_slab[type=bottom]"));
        b.set(x0 + HX + bs, g + 1, z0 + HZ - bs, mc("smooth_quartz_slab[type=bottom]"));
        b.set(x0 + HX, g + 1, z0 + HZ - bs, mc("smooth_quartz_slab[type=bottom]"));
        b.set(x0 + HX, g, z0 + HZ, mc("white_concrete"));
        // the fence round the outfield, foul poles at the ends
        for (double a = 0; a <= 90; a += 0.25) {
            double rad = Math.toRadians(a);
            int x = HX + (int) Math.round(Math.cos(rad) * FENCE), z = HZ - (int) Math.round(Math.sin(rad) * FENCE);
            for (int y = g + 1; y <= g + 3; y++) b.set(x0 + x, y, z0 + z, mc("green_concrete"));
            b.set(x0 + x, g + 4, z0 + z, mc("yellow_concrete"));
        }
        for (int y = g + 1; y <= g + 14; y++) {
            b.set(x0 + HX + (int) FENCE, y, z0 + HZ, mc("yellow_concrete"));
            b.set(x0 + HX, y, z0 + HZ - (int) FENCE, mc("yellow_concrete"));
        }
        // the backstop behind home, dugouts down each line
        for (double a = 180; a <= 270; a += 1) {
            double rad = Math.toRadians(a);
            int x = HX + (int) Math.round(Math.cos(rad) * 14), z = HZ - (int) Math.round(Math.sin(rad) * 14);
            for (int y = g + 1; y <= g + 6; y++) b.set(x0 + x, y, z0 + z, mc("iron_bars"));
        }
        for (int k = 0; k < 12; k++) {
            b.set(x0 + HX + 6 + k, g + 1, z0 + HZ + 6, mc("spruce_stairs[facing=south]"));
            b.set(x0 + HX + 6 + k, g + 3, z0 + HZ + 6, mc("spruce_slab[type=bottom]"));
            b.set(x0 + HX - 6, g + 1, z0 + HZ - 6 - k, mc("spruce_stairs[facing=west]"));
            b.set(x0 + HX - 6, g + 3, z0 + HZ - 6 - k, mc("spruce_slab[type=bottom]"));
        }
        kiosk(b, x0 + HX + 20, g, z0 + HZ + 6, "north");
        // a strike zone marker: chalk boxes either side of the plate
        b.set(x0 + HX - 1, g, z0 + HZ, mc("white_concrete"));
        b.set(x0 + HX + 1, g, z0 + HZ, mc("white_concrete"));
    }

    // ---------------------------------------------------------------- courts

    private static void courts(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int[] c : HOOPS) {
            basketball(b, x0 + c[0], z0 + c[1], g);
            kiosk(b, x0 + c[0] + 10, g, z0 + c[1] - 2, "south");
        }
        for (int[] c : TENNIS) tennis(b, x0 + c[0], z0 + c[1], g);
        for (int[] c : VOLLEY) volleyball(b, x0 + c[0], z0 + c[1], g);
    }

    /** A 28 x 15 court: the key, the three-point line (6.75 m), the circle, and a hoop at each end (rims at 3.05 m). */
    private static void basketball(BuildQueue.Builder b, int X, int Z, int g) {
        double cz = 7;
        for (int x = -2; x <= 29; x++) for (int z = -2; z <= 16; z++) {
            boolean in = x >= 0 && x <= 27 && z >= 0 && z <= 14;
            if (!in) {
                b.set(X + x, g, Z + z, mc("gray_concrete"));
                continue;
            }
            boolean line = x == 0 || x == 27 || z == 0 || z == 14 || x == 14 || Math.abs(Math.hypot(x - 13.5, z - cz) - 1.8) < 0.5;
            for (int s = 0; s < 2; s++) {
                int ex = s == 0 ? x : 27 - x;
                double hx = 1.575; // the rim's centre from the baseline
                if (ex <= 5 && Math.abs(Math.abs(z - cz) - 2.45) < 0.5) line = true;
                if (ex == 5 && Math.abs(z - cz) <= 2.45) line = true;
                double r3 = Math.hypot(ex - hx, z - cz);
                if (ex > 2 && Math.abs(r3 - 6.75) < 0.5) line = true;
                if (ex <= 2 && Math.abs(Math.abs(z - cz) - 6.6) < 0.5) line = true;
            }
            boolean key = (x <= 5 || x >= 22) && Math.abs(z - cz) <= 2.45;
            b.set(X + x, g, Z + z, line ? mc("white_concrete") : key ? mc("orange_terracotta") : mc("blue_concrete"));
        }
        for (int s = 0; s < 2; s++) {
            int bx = s == 0 ? X : X + 27, dir = s == 0 ? 1 : -1;
            int zc = Z + 7;
            // pole behind the baseline, an arm over to the backboard 1.2 m in
            for (int y = g + 1; y <= g + 4; y++) b.set(bx - dir, y, zc, mc("gray_concrete"));
            b.set(bx, g + 4, zc, mc("gray_concrete"));
            for (int dz = -1; dz <= 1; dz++) for (int y = g + 4; y <= g + 5; y++) b.set(bx + dir, y, zc + dz, mc("white_stained_glass"));
            // the rim round the hole one block further in (its top at 3.05 m above the court)
            int hx = bx + dir * 2;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (dx == -dir) continue; // (that's the backboard side)
                b.set(hx + dx, g + 3, zc + dz, mc("acacia_slab[type=top]"));
            }
            b.set(hx, g + 3, zc, net());
        }
    }

    private static BlockState net() {
        return CityBuilder.AIR;
    }

    /** A 23.77 x 10.97 m court, the net across the middle, a fence round it. */
    private static void tennis(BuildQueue.Builder b, int X, int Z, int g) {
        for (int x = -6; x <= 29; x++) for (int z = -3; z <= 13; z++) {
            boolean in = x >= 0 && x <= 23 && z >= 0 && z <= 10;
            boolean line = in && (x == 0 || x == 23 || z == 0 || z == 10 || z == 1 || z == 9 // doubles and singles sidelines
                || ((x == 5 || x == 18) && z >= 1 && z <= 9) // service lines 6.4 m from the net
                || (z == 5 && x >= 5 && x <= 18));
            b.set(X + x, g, Z + z, line ? mc("white_concrete") : in ? mc("blue_terracotta") : mc("green_terracotta"));
            boolean edge = x == -6 || x == 29 || z == -3 || z == 13;
            if (edge) for (int y = g + 1; y <= g + 3; y++) b.set(X + x, y, Z + z, mc("iron_bars"));
        }
        for (int z = -1; z <= 11; z++) b.set(X + 11, g + 1, Z + z, z == -1 || z == 11 ? mc("gray_concrete") : mc("white_stained_glass_pane[north=true,south=true]"));
        for (int x : new int[]{-6, 29}) b.set(X + x, g + 1, Z + 5, CityBuilder.AIR);
    }

    /** Beach volleyball: a 16 x 8 m court of sand, the net at 2.43 m. */
    private static void volleyball(BuildQueue.Builder b, int X, int Z, int g) {
        for (int x = -3; x <= 18; x++) for (int z = -3; z <= 10; z++) {
            boolean in = x >= 0 && x <= 15 && z >= 0 && z <= 7;
            boolean line = in && (x == 0 || x == 15 || z == 0 || z == 7);
            b.set(X + x, g, Z + z, line ? mc("blue_wool") : mc("sand"));
        }
        for (int y = g + 1; y <= g + 3; y++) {
            b.set(X + 8, y, Z - 1, mc("oak_fence"));
            b.set(X + 8, y, Z + 8, mc("oak_fence"));
        }
        for (int z = 0; z <= 7; z++) b.set(X + 8, g + 3, Z + z, mc("white_stained_glass_pane[north=true,south=true]"));
    }

    // ---------------------------------------------------------------- pools

    private static void pools(BuildQueue.Builder b, int x0, int z0, int g) {
        int X = x0 + POOL_X, Z = z0 + POOL_Z;
        // the deck round both pools
        for (int x = X - 6; x <= x0 + DIVE_X + 30; x++) for (int z = Z - 6; z <= Z + POOL_D + 6; z++) b.set(x, g, z, mc("smooth_sandstone"));
        // 50 x 25 m, 2 m deep, ten lanes marked on the bottom
        for (int x = X; x < X + POOL_W; x++) for (int z = Z; z < Z + POOL_D; z++) {
            b.set(x, g - 3, z, (z - Z) % 5 == 2 && x - X > 1 && x - X < POOL_W - 2 ? mc("blue_concrete") : mc("light_blue_concrete"));
            for (int y = g - 2; y <= g; y++) b.set(x, y, z, mc("water"));
        }
        for (int x = X - 1; x <= X + POOL_W; x++) for (int y = g - 3; y <= g; y++) {
            b.set(x, y, Z - 1, mc("white_concrete"));
            b.set(x, y, Z + POOL_D, mc("white_concrete"));
        }
        for (int z = Z - 1; z <= Z + POOL_D; z++) for (int y = g - 3; y <= g; y++) {
            b.set(X - 1, y, z, mc("white_concrete"));
            b.set(X + POOL_W, y, z, mc("white_concrete"));
        }
        // starting blocks at the west end, a lap clock at the east
        for (int k = 0; k < 10; k++) b.set(X - 2, g + 1, Z + 2 + k * 2 + (k >= 5 ? 1 : 0), mc("smooth_quartz_slab[type=bottom]"));
        for (int z = Z + 8; z <= Z + 16; z++) for (int y = g + 1; y <= g + 4; y++) b.set(X + POOL_W + 3, y, z, mc("black_concrete"));
        // the diving pool: 25 x 20, 5 m deep, a 3 m springboard and 5 and 10 m platforms
        int DX = x0 + DIVE_X, DZ = z0 + DIVE_Z;
        for (int x = DX; x < DX + 25; x++) for (int z = DZ; z < DZ + 20; z++) {
            b.set(x, g - 6, z, mc("light_blue_concrete"));
            for (int y = g - 5; y <= g; y++) b.set(x, y, z, mc("water"));
        }
        for (int x = DX - 1; x <= DX + 25; x++) for (int y = g - 6; y <= g; y++) {
            b.set(x, y, DZ - 1, mc("white_concrete"));
            b.set(x, y, DZ + 20, mc("white_concrete"));
        }
        for (int z = DZ - 1; z <= DZ + 20; z++) for (int y = g - 6; y <= g; y++) {
            b.set(DX - 1, y, z, mc("white_concrete"));
            b.set(DX + 25, y, z, mc("white_concrete"));
        }
        // the tower on the north side
        int tx = DX + 12;
        for (int y = g + 1; y <= g + 10; y++) for (int dx = -1; dx <= 1; dx++) b.set(tx + dx, y, DZ - 3, mc("white_concrete"));
        for (int h : new int[]{5, 10}) for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) b.set(tx + dx, g + h, DZ - 3 + dz + 2, mc("smooth_quartz"));
        for (int y = g + 1; y <= g + 10; y++) b.set(tx + 2, y, DZ - 4, mc("scaffolding"));
        for (int dz = 0; dz < 4; dz++) b.set(DX + 4, g + 3, DZ - 1 + dz, mc("birch_slab[type=bottom]"));
        for (int y = g + 1; y <= g + 2; y++) b.set(DX + 4, y, DZ - 2, mc("white_concrete"));
        // loungers and umbrellas
        for (int x = X; x < X + POOL_W; x += 6) {
            b.set(x, g + 1, Z + POOL_D + 3, mc("birch_slab[type=bottom]"));
            b.set(x, g + 1, Z + POOL_D + 2, mc("birch_stairs[facing=south]"));
        }
    }

    // ---------------------------------------------------------------- the ice arena

    private static void arena(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + ARENA_X0, bx = x0 + ARENA_X1, az = z0 + ARENA_Z0, bz = z0 + ARENA_Z1, h = 16;
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
            b.set(x, g, z, mc("polished_andesite"));
            b.set(x, g + h, z, (x - ax) % 8 == 4 && (z - az) % 8 == 4 ? mc("sea_lantern") : mc("white_concrete"));
        }
        for (int y = g + 1; y < g + h; y++) {
            for (int x = ax; x <= bx; x++) for (int z : new int[]{az, bz}) b.set(x, y, z, y > g + 10 && (x - ax) % 6 < 3 ? mc("light_blue_stained_glass") : mc("light_gray_concrete"));
            for (int z = az; z <= bz; z++) for (int x : new int[]{ax, bx}) b.set(x, y, z, y > g + 10 && (z - az) % 6 < 3 ? mc("light_blue_stained_glass") : mc("light_gray_concrete"));
        }
        // doors on the west side (toward the road) and the north
        for (int z = (z0 + (ARENA_Z0 + ARENA_Z1) / 2) - 2; z <= (z0 + (ARENA_Z0 + ARENA_Z1) / 2) + 2; z++) for (int y = g + 1; y <= g + 4; y++) b.set(ax, y, z, CityBuilder.AIR);
        for (int x = (x0 + (ARENA_X0 + ARENA_X1) / 2) - 2; x <= (x0 + (ARENA_X0 + ARENA_X1) / 2) + 2; x++) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, az, CityBuilder.AIR);
        Districts.sign(b, "ICE", (z0 + (ARENA_Z0 + ARENA_Z1) / 2), g + h - 2, ax - 1, Direction.WEST, 2, mc("light_blue_concrete"));
        // the rink: 60 x 30 with 8.5 m corners, boards round it, the lines under clear ice
        int rx0 = x0 + RINK_X0, rx1 = x0 + RINK_X1, rz0 = z0 + RINK_Z0, rz1 = z0 + RINK_Z1;
        for (int x = rx0 - 1; x <= rx1 + 1; x++) for (int z = rz0 - 1; z <= rz1 + 1; z++) {
            int lx = x - rx0, lz = z - rz0;
            double inset = corner(lx, lz);
            if (inset > 0.5) continue;
            boolean board = inset > -0.5 || x == rx0 - 1 || x == rx1 + 1 || z == rz0 - 1 || z == rz1 + 1;
            if (board) {
                b.set(x, g + 1, z, mc("white_concrete"));
                b.set(x, g, z, mc("yellow_concrete"));
                b.set(x, g + 2, z, mc("glass_pane"));
                continue;
            }
            String under = "white_concrete";
            if (lx == 30 || lx == 29) under = "red_concrete";
            else if (lx == 22 || lx == 37) under = "blue_concrete";
            else if (lx == 4 || lx == 55) under = "red_concrete";
            for (double[] c : new double[][]{{29.5, 14.5}, {10, 7.5}, {10, 21.5}, {49, 7.5}, {49, 21.5}})
                if (Math.abs(Math.hypot(lx - c[0], lz - c[1]) - 4.5) < 0.5) under = c[0] == 29.5 ? "blue_concrete" : "red_concrete";
            b.set(x, g - 1, z, mc(under));
            b.set(x, g, z, mc("ice"));
        }
        // light: hidden lamps a few metres over the ice (not so close that it melts), and up under the roof
        for (int x = rx0 + 3; x <= rx1 - 3; x += 6) for (int z = rz0 + 3; z <= rz1 - 3; z += 6) b.set(x, g + 6, z, mc("light[level=14]"));
        for (int x = ax + 4; x <= bx - 4; x += 8) for (int z = az + 4; z <= bz - 4; z += 8) b.set(x, g + 12, z, mc("light[level=15]"));
        // the hockey goals on the goal lines: 1.83 m wide, 1.22 m high
        for (int s = 0; s < 2; s++) {
            int gx = s == 0 ? rx0 + 4 : rx1 - 4, back = s == 0 ? -1 : 1, cz = rz0 + 14;
            for (int dz = 0; dz <= 1; dz++) {
                b.set(gx + back, g + 1, cz + dz, mc("white_stained_glass_pane[north=true,south=true]"));
                b.set(gx, g + 2, cz + dz, mc("red_stained_glass_pane[north=true,south=true]"));
            }
            b.set(gx, g + 1, cz - 1, mc("red_concrete"));
            b.set(gx, g + 1, cz + 2, mc("red_concrete"));
            b.set(gx + back, g + 1, cz - 1, mc("white_stained_glass_pane[east=true,west=true]"));
            b.set(gx + back, g + 1, cz + 2, mc("white_stained_glass_pane[east=true,west=true]"));
        }
        // gates onto the ice, the benches and the stands along both long sides
        // (two gates in the south boards, two wide, onto the ice)
        for (int x : new int[]{rx0 + 26, rx0 + 27, rx0 + 32, rx0 + 33}) {
            for (int y = g + 1; y <= g + 2; y++) b.set(x, y, rz1, CityBuilder.AIR);
            b.set(x, g, rz1, mc("ice"));
            b.set(x, g - 1, rz1, mc("white_concrete"));
        }
        for (int r = 0; r < 7; r++) for (int x = rx0 + 2; x <= rx1 - 2; x++) {
            int z = rz0 - 3 - r;
            for (int y = g + 1; y < g + 1 + r; y++) b.set(x, y, z, mc("gray_concrete"));
            b.set(x, g + 1 + r, z, (x & 1) == 0 ? mc("blue_concrete") : mc("white_concrete"));
        }
        for (int r = 0; r < 6; r++) for (int x = rx0 + 2; x <= rx1 - 2; x++) {
            if (x >= rx0 + 24 && x <= rx0 + 35) continue; // the walkway to the gates
            int z = rz1 + 4 + r;
            for (int y = g + 1; y < g + 1 + r; y++) b.set(x, y, z, mc("gray_concrete"));
            b.set(x, g + 1 + r, z, (x & 1) == 0 ? mc("red_concrete") : mc("white_concrete"));
        }
        // a skate rental counter by the door, with its bell
        for (int z = (z0 + (ARENA_Z0 + ARENA_Z1) / 2) + 5; z <= (z0 + (ARENA_Z0 + ARENA_Z1) / 2) + 10; z++) b.set(ax + 4, g + 1, z, mc("spruce_planks"));
        b.set(ax + 4, g + 2, (z0 + (ARENA_Z0 + ARENA_Z1) / 2) + 7, mc("bell[attachment=floor,facing=east]"));
    }

    /** How far a rink spot is outside the rounded corners (positive: outside the ice; -0.5..0.5: the boards). */
    static double corner(int lx, int lz) {
        double r = 8.5, w = 59, d = 29;
        double cx = lx < r ? r : lx > w - r ? w - r : lx, cz = lz < r ? r : lz > d - r ? d - r : lz;
        boolean inCorner = (lx < r || lx > w - r) && (lz < r || lz > d - r);
        if (inCorner) return Math.hypot(lx - cx, lz - cz) - r;
        double edge = Math.min(Math.min(lx, w - lx), Math.min(lz, d - lz));
        return -edge;
    }

    // ---------------------------------------------------------------- skate park and archery

    private static void skatePark(BuildQueue.Builder b, int x0, int z0, int g) {
        int X = x0 + 300, Z = z0 + 170;
        for (int x = X; x < X + 70; x++) for (int z = Z; z < Z + 60; z++) b.set(x, g, z, mc("smooth_stone"));
        // a half pipe, a quarter pipe each end, a funbox, rails
        for (int k = 0; k < 4; k++) for (int z = Z + 4; z < Z + 20; z++) {
            b.set(X + 4 + k, g + 1 + (3 - k) / 2, z, k % 2 == 0 ? mc("smooth_stone_slab[type=top]") : mc("smooth_stone_slab[type=bottom]"));
            b.set(X + 26 - k, g + 1 + (3 - k) / 2, z, k % 2 == 0 ? mc("smooth_stone_slab[type=top]") : mc("smooth_stone_slab[type=bottom]"));
        }
        for (int x = X + 36; x <= X + 50; x++) for (int z = Z + 30; z <= Z + 38; z++) {
            boolean edge = x == X + 36 || x == X + 50;
            b.set(x, g + 1, z, edge ? mc("smooth_stone_slab[type=bottom]") : mc("smooth_stone"));
        }
        for (int x = X + 10; x <= X + 30; x++) b.set(x, g + 1, Z + 44, mc("iron_bars"));
        for (int x = X + 40; x <= X + 60; x++) b.set(x, g + 1, Z + 14, mc("andesite_wall"));
        // bowl: a dip ringed with slabs
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 7.4) continue;
            int x = X + 15 + dx, z = Z + 38 + dz;
            b.set(x, g, z, r < 4.5 ? CityBuilder.AIR : mc("smooth_stone_slab[type=bottom]"));
            if (r < 4.5) b.set(x, g - 1, z, mc("smooth_stone"));
        }
        for (int[] graffiti : new int[][]{{X + 2, 0}, {X + 67, 1}})
            for (int z = Z + 24; z <= Z + 34; z++) for (int y = g + 1; y <= g + 4; y++)
                b.set(graffiti[0], y, z, mc(new String[]{"lime", "magenta", "cyan", "yellow", "orange"}[Math.floorMod(z + y + graffiti[1], 5)] + "_concrete"));
    }

    private static void archery(BuildQueue.Builder b, int x0, int z0, int g) {
        int X = x0 + ARCH_X, Z0 = z0 + ARCH_Z0, Z1 = z0 + ARCH_Z1;
        for (int x = X - 4; x <= X + 80; x++) for (int z = Z0 - 3; z <= Z1 + 3; z++) b.set(x, g, z, x == X ? mc("white_concrete") : mc("grass_block"));
        // targets on straw bales at 18, 30, 50 and 70 m, three of each
        for (int k = 0; k < ARCH_DIST.length; k++) for (int lane = 0; lane < 3; lane++) {
            int tx = X + ARCH_DIST[k], tz = Z0 + 4 + k * 12 + lane * 3;
            b.set(tx, g + 1, tz, mc("hay_block"));
            b.set(tx, g + 2, tz, mc("target"));
        }
        // a berm behind
        for (int z = Z0 - 3; z <= Z1 + 3; z++) for (int y = g + 1; y <= g + 4; y++) b.set(X + 80, y, z, mc("hay_block"));
        // the equipment shed by the line, with its bell
        for (int z = Z0 + 20; z <= Z0 + 26; z++) b.set(X - 3, g + 1, z, mc("spruce_planks"));
        b.set(X - 3, g + 2, Z0 + 23, mc("bell[attachment=floor,facing=east]"));
    }

    // ---------------------------------------------------------------- for Sports

    /** Every place to score, in absolute coordinates for a park at {@code o}. */
    public static List<Sports.Target> targets(BlockPos o) {
        List<Sports.Target> out = new ArrayList<>();
        int X = o.getX(), Y = o.getY(), Z = o.getZ();
        // football goals: behind each goal line, 7.32 wide, 2.44 high
        out.add(new Sports.Target("soccer", "GOAL!", new AABB(X + PX0 - 2, Y + 1, Z + SCZ - 3, X + PX0, Y + 3.4, Z + SCZ + 4), false));
        out.add(new Sports.Target("soccer", "GOAL!", new AABB(X + PX1 + 1, Y + 1, Z + SCZ - 3, X + PX1 + 3, Y + 3.4, Z + SCZ + 4), false));
        // basketball: down through a rim
        for (int[] c : HOOPS) for (int s = 0; s < 2; s++) {
            int hx = X + c[0] + (s == 0 ? 2 : 25), hz = Z + c[1] + 7;
            out.add(new Sports.Target("basketball", "Swish! Two points", new AABB(hx, Y + 3.1, hz, hx + 1, Y + 4.0, hz + 1), true));
        }
        // hockey: into a net
        int cz = Z + RINK_Z0 + 14;
        out.add(new Sports.Target("hockey", "GOAL! Hockey goal", new AABB(X + RINK_X0 + 3, Y + 1, cz, X + RINK_X0 + 4, Y + 2.2, cz + 2), false));
        out.add(new Sports.Target("hockey", "GOAL! Hockey goal", new AABB(X + RINK_X1 - 3, Y + 1, cz, X + RINK_X1 - 2, Y + 2.2, cz + 2), false));
        // American football: between the uprights, over the crossbar
        int fz = Z + (FZ0 + FZ1) / 2;
        for (int x : new int[]{FX0, FX1}) out.add(new Sports.Target("football", "It's good! Field goal", new AABB(X + x, Y + 5, fz - 2, X + x + 1, Y + 16, fz + 3), false));
        // baseball: a pitch through the strike zone over home plate
        out.add(new Sports.Target("baseball", "Strike!", new AABB(X + HX, Y + 1.5, Z + HZ, X + HX + 1, Y + 2.6, Z + HZ + 1), false));
        return out;
    }

    /** The whole park, for finding balls in flight. */
    public static AABB bounds(BlockPos o) {
        return new AABB(o.getX(), o.getY() - 4, o.getZ(), o.getX() + W, o.getY() + 40, o.getZ() + D);
    }

    public static AABB rink(BlockPos o) {
        return new AABB(o.getX() + RINK_X0, o.getY(), o.getZ() + RINK_Z0, o.getX() + RINK_X1 + 1, o.getY() + 4, o.getZ() + RINK_Z1 + 1);
    }

    public static AABB pool(BlockPos o) {
        return new AABB(o.getX() + POOL_X, o.getY() - 3, o.getZ() + POOL_Z, o.getX() + POOL_X + POOL_W, o.getY() + 2, o.getZ() + POOL_Z + POOL_D);
    }

    public static AABB archery(BlockPos o) {
        return new AABB(o.getX() + ARCH_X - 4, o.getY(), o.getZ() + ARCH_Z0 - 3, o.getX() + ARCH_X + 81, o.getY() + 20, o.getZ() + ARCH_Z1 + 4);
    }
}
