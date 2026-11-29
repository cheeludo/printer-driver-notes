package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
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
 * The suburbs: three streets of family houses, each one different (colours, one or two floors, roofs), with a
 * driveway and garage, a lawn and a tree, a mailbox, and a fenced back yard (some with a pool, some with a barbecue).
 * A park with a pond and a playground in the middle, and a corner market with a gas station by the way in.
 *
 * <p>From the corner (x east, z south): streets along z 8, 68 and 128 (twelve wide), cross streets along x 70 and 140;
 * five rows of lots, eight lots a row, each lot 22 wide and 24 deep.
 */
public final class Suburbs {
    public static final int W = 220, D = 168, LOT_W = 22, LOT_D = 24;
    static final int[] STREETS_Z = {8, 68, 128}, STREETS_X = {70, 140};
    /** Each row: its north edge, and whether its houses face north (their street is on that side). */
    static final int[][] ROWS = {{20, 1}, {44, 0}, {80, 1}, {104, 0}, {140, 1}};
    static final int[] LOTS_X = {4, 26, 48, 84, 106, 152, 174, 196};
    public static BlockPos lastOrigin;
    public static int lastGround, houses, parked, furnished;

    private Suburbs() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    /** What's on a lot: "house", "park", "market" or "gas". */
    static String lot(int row, int i) {
        if (row == 2 && (i == 3 || i == 4)) return "park";
        if (row == 0 && i == 0) return "market";
        if (row == 0 && i == 1) return "gas";
        return "house";
    }

    /** The streets, for the traffic and its stop signs (see {@link StreetTraffic}). */
    public static StreetTraffic.Net net(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int z : STREETS_Z) lines.add(new StreetTraffic.Line(true, o.getZ() + z + 6, o.getX(), o.getX() + W - 1));
        for (int x : STREETS_X) lines.add(new StreetTraffic.Line(false, o.getX() + x + 6, o.getZ() + 8, o.getZ() + 139));
        return new StreetTraffic.Net("suburbs", lines, 2.5, 5, o.getY(), false);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 30, mc("grass_block"));
        steps.add(b -> streets(b, x0, z0, g));
        List<int[]> homes = new ArrayList<>();
        for (int row = 0; row < ROWS.length; row++) for (int i = 0; i < LOTS_X.length; i++) {
            int r = row, k = i;
            int lx = x0 + LOTS_X[i], lz = z0 + ROWS[row][0];
            boolean north = ROWS[row][1] == 1;
            switch (lot(row, i)) {
                case "park" -> {
                    if (i == 3) steps.add(b -> park(b, lx, lz, g));
                }
                case "market" -> steps.add(b -> market(b, lx, lz, g));
                case "gas" -> steps.add(b -> gas(b, lx, lz, g));
                default -> {
                    homes.add(new int[]{lx, lz, north ? 1 : 0, r * 16 + k});
                    steps.add(b -> house(b, lx, lz, g, north, new Random((long) (r * 16 + k) * 7919L + x0)));
                }
            }
        }
        steps.add(b -> StreetTraffic.hardware(b, net(new BlockPos(x0, g, z0))));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            houses = homes.size();
            parked = 0;
            Districts.Kit kit = new Districts.Kit();
            for (int[] h : homes) {
                Random r = new Random((long) h[3] * 7919L + x0);
                boolean north = h[2] == 1;
                int front = north ? h[1] : h[1] + LOT_D - 1, in = north ? 1 : -1;
                // the mailbox by the path, a car on some driveways
                kit.add(h[0] + 6, g + 1, front + in, north ? Direction.NORTH : Direction.SOUTH, "mailbox");
                if (r.nextInt(3) > 0) {
                    CarEntity car = new CarEntity(r.nextInt(4) == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN : r.nextBoolean()
                        ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, level);
                    car.snapTo(h[0] + 18.5, g + 1, front + in * 3 + 0.5, north ? 180 : 0, 0);
                    car.setColor(DyeColor.values()[r.nextInt(DyeColor.values().length)]);
                    if (level.addFreshEntity(car)) parked++;
                }
                // a barbecue or loungers out the back
                int back = north ? h[1] + 20 : h[1] + 3;
                if (r.nextBoolean()) kit.add(h[0] + 4, g + 1, back, north ? Direction.NORTH : Direction.SOUTH, "bbq_grill");
            }
            furnished = Districts.furnish(level, p, kit.spots, kit.ids);
            BlockPos spawn = new BlockPos(x0 + 110, g + 1, z0 + 74);
            Districts.save(level, "suburbs", spawn, -90f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void streets(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 11;
        st.edge = mc("smooth_stone");
        for (int z : STREETS_Z) Roads.lay(b, Roads.line(x0, z0 + z + 6, x0 + W - 1, z0 + z + 6, d -> g), 10, st);
        for (int x : STREETS_X) Roads.lay(b, Roads.line(x0 + x + 6, z0 + 8, x0 + x + 6, z0 + 139, d -> g), 10, st);
        // the way in from the west: a sign by the main street
        for (int y = g + 1; y <= g + 3; y++) {
            b.set(x0 + 1, y, z0 + 46, mc("dark_oak_fence"));
            b.set(x0 + 1, y, z0 + 64, mc("dark_oak_fence"));
        }
        for (int z = z0 + 44; z <= z0 + 66; z++) for (int y = g + 4; y <= g + 9; y++) b.set(x0 + 1, y, z, mc("white_concrete"));
        Districts.sign(b, "MAPLE", z0 + 55, g + 8, x0 + 0, Direction.WEST, 1, mc("green_concrete"));
    }

    // ---------------------------------------------------------------- a house

    private static final String[] WALLS = {"white_terracotta", "light_blue_terracotta", "pink_terracotta", "yellow_terracotta", "bricks", "birch_planks", "light_gray_concrete",
        "cyan_terracotta", "stone_bricks", "smooth_sandstone"};
    private static final String[] ROOFS = {"dark_oak_planks", "spruce_planks", "deepslate_tiles", "red_nether_bricks", "blackstone", "mud_bricks", "dark_prismarine"};

    /**
     * One house on its lot (corner at x, z; 22 wide, 24 deep), facing north (the street on the north side) or south.
     * Laid out as if facing north, and mirrored in z for the other side.
     */
    static void house(BuildQueue.Builder b, int x, int z, int g, boolean north, Random r) {
        BlockState wall = mc(WALLS[r.nextInt(WALLS.length)]), roof = mc(ROOFS[r.nextInt(ROOFS.length)]), trim = mc("white_concrete"),
            floor = mc(r.nextBoolean() ? "oak_planks" : "birch_planks"), glass = mc("glass_pane");
        int floors = r.nextInt(3) == 0 ? 1 : 2, storey = 4, top = g + floors * storey;
        // local z (0 at the street side) to world z
        java.util.function.IntUnaryOperator Z = lz -> north ? z + lz : z + LOT_D - 1 - lz;
        // the yard: sidewalk, lawn, driveway, the path to the door
        for (int lx = 0; lx < LOT_W; lx++) for (int lz = 0; lz < LOT_D; lz++) {
            BlockState s = lz < 2 ? mc("smooth_stone") : lx >= 16 && lx <= 20 && lz < 8 ? mc("gray_concrete") : lx >= 7 && lx <= 8 && lz < 8 ? mc("polished_andesite") : mc("grass_block");
            b.set(x + lx, g, Z.applyAsInt(lz), s);
        }
        // the house: x 2..15, z 8..19; the garage beside it, x 16..20, z 8..15
        int hx0 = x + 2, hx1 = x + 15;
        for (int lz = 8; lz <= 19; lz++) for (int lx = 2; lx <= 15; lx++) {
            int wz = Z.applyAsInt(lz);
            boolean edge = lx == 2 || lx == 15 || lz == 8 || lz == 19;
            for (int k = 0; k <= floors; k++) b.set(x + lx, g + k * storey, wz, k == floors ? roof : floor);
            if (edge) for (int y = g + 1; y < top; y++) {
                int inStorey = (y - g - 1) % storey;
                boolean band = inStorey == 1 || inStorey == 2, frontBack = lz == 8 || lz == 19, side = lx == 2 || lx == 15;
                boolean window = band && (frontBack && !side ? (lx - 2) % 3 == 1 && !(lz == 8 && (lx == 7 || lx == 8)) : side && !frontBack && (lz - 8) % 3 == 1);
                b.set(x + lx, y, wz, window ? glass : wall);
            }
        }
        // a white band between the floors, and corner trim
        for (int lx = 2; lx <= 15; lx++) for (int lz : new int[]{8, 19}) if (floors == 2) b.set(x + lx, g + storey, Z.applyAsInt(lz), trim);
        for (int lz = 8; lz <= 19; lz++) for (int lx : new int[]{2, 15}) if (floors == 2) b.set(x + lx, g + storey, Z.applyAsInt(lz), trim);
        for (int[] c : new int[][]{{2, 8}, {15, 8}, {2, 19}, {15, 19}}) for (int y = g + 1; y < top; y++) b.set(x + c[0], y, Z.applyAsInt(c[1]), trim);
        // the front door (and a step), a porch light
        int dz = Z.applyAsInt(8), out = Z.applyAsInt(7);
        Direction face = north ? Direction.NORTH : Direction.SOUTH;
        b.set(x + 8, g + 1, dz, mc("oak_door[half=lower,facing=" + face.getName() + "]"));
        b.set(x + 8, g + 2, dz, mc("oak_door[half=upper,facing=" + face.getName() + "]"));
        b.set(x + 7, g + 1, dz, wall);
        b.set(x + 7, g + 3, dz, mc("sea_lantern")); // the porch light
        b.set(x + 9, g + 3, dz, mc("sea_lantern"));
        // the roof: a gable along x, stepping up from both long sides to the ridge
        for (int k = 0; k <= 6; k++) {
            int y = top + 1 + k;
            for (int lx = 1; lx <= 16; lx++) {
                b.set(x + lx, y, Z.applyAsInt(7 + k), roof);
                b.set(x + lx, y, Z.applyAsInt(20 - k), roof);
            }
            // fill the gable ends
            for (int lz = 8 + k; lz <= 19 - k; lz++) {
                b.set(x + 2, y, Z.applyAsInt(lz), wall);
                b.set(x + 15, y, Z.applyAsInt(lz), wall);
            }
        }
        // inside: lights in the ceilings, a wall down the middle with a gap, stairs up
        for (int k = 1; k <= floors; k++) for (int lx = 5; lx <= 12; lx += 7) b.set(x + lx, g + k * storey, Z.applyAsInt(13), mc("glowstone"));
        for (int lz = 9; lz <= 18; lz++) for (int y = g + 1; y < g + storey; y++) if (lz < 12 || lz > 13) b.set(x + 10, y, Z.applyAsInt(lz), mc("white_concrete"));
        if (floors == 2) for (int s = 0; s < storey; s++) {
            b.set(x + 11 + s, g + 1 + s, Z.applyAsInt(18), mc("oak_stairs[facing=east]"));
            for (int y = g + 2 + s; y <= g + storey + 1; y++) if (y == g + storey) b.set(x + 11 + s, y, Z.applyAsInt(18), CityBuilder.AIR);
        }
        // the garage: walls, a flat roof, a wide open door to the drive
        for (int lz = 8; lz <= 15; lz++) for (int lx = 16; lx <= 20; lx++) {
            int wz = Z.applyAsInt(lz);
            b.set(x + lx, g, wz, mc("smooth_stone"));
            b.set(x + lx, g + 4, wz, roof);
            boolean edge = lx == 20 || lz == 15 || lz == 8;
            if (edge) for (int y = g + 1; y <= g + 3; y++) b.set(x + lx, y, wz, lz == 8 && lx >= 17 && lx <= 19 ? CityBuilder.AIR : wall);
        }
        for (int lx = 16; lx <= 20; lx++) b.set(x + lx, g + 4, Z.applyAsInt(7), trim);
        // the front: a tree, a hedge along the sidewalk with a gap for the path and the drive
        int tx = x + 3 + r.nextInt(2), tz = Z.applyAsInt(4);
        for (int y = 1; y <= 4; y++) b.set(tx, g + y, tz, mc("oak_log"));
        for (int ddx = -2; ddx <= 2; ddx++) for (int ddz = -2; ddz <= 2; ddz++) for (int y = 4; y <= 6; y++)
            if (Math.abs(ddx) + Math.abs(ddz) + (y - 4) < 4 && b.get(tx + ddx, g + y, tz + ddz) == null) b.set(tx + ddx, g + y, tz + ddz, CityBuilder.leaves("oak_leaves"));
        for (int lx = 0; lx < LOT_W; lx++) if (lx < 6 || lx > 9 && lx < 15) b.set(x + lx, g + 1, Z.applyAsInt(2), mc("azalea_leaves"));
        // the back yard: a fence round it, and a pool, a garden, or a swing set
        for (int lx = 0; lx < LOT_W; lx++) b.set(x + lx, g + 1, Z.applyAsInt(LOT_D - 1), mc("oak_fence"));
        for (int lz = 16; lz < LOT_D; lz++) {
            b.set(x, g + 1, Z.applyAsInt(lz), mc("oak_fence"));
            b.set(x + LOT_W - 1, g + 1, Z.applyAsInt(lz), mc("oak_fence"));
        }
        switch (r.nextInt(3)) {
            case 0 -> { // a pool
                for (int lx = 10; lx <= 18; lx++) for (int lz = 20; lz <= 22; lz++) {
                    boolean rim = lx == 10 || lx == 18 || lz == 20 || lz == 22;
                    b.set(x + lx, g, Z.applyAsInt(lz), rim ? mc("smooth_quartz") : mc("water"));
                    if (!rim) b.set(x + lx, g - 1, Z.applyAsInt(lz), mc("light_blue_concrete"));
                }
            }
            case 1 -> { // a vegetable garden
                for (int lx = 10; lx <= 18; lx++) for (int lz = 20; lz <= 22; lz++) {
                    b.set(x + lx, g, Z.applyAsInt(lz), (lx & 1) == 0 ? mc("farmland") : mc("dirt_path"));
                    if ((lx & 1) == 0) b.set(x + lx, g + 1, Z.applyAsInt(lz), mc(lz == 21 ? "carrots[age=7]" : "wheat[age=7]"));
                }
            }
            default -> { // a swing set
                for (int y = 1; y <= 3; y++) {
                    b.set(x + 11, g + y, Z.applyAsInt(21), mc("oak_fence"));
                    b.set(x + 16, g + y, Z.applyAsInt(21), mc("oak_fence"));
                }
                for (int lx = 11; lx <= 16; lx++) b.set(x + lx, g + 4, Z.applyAsInt(21), mc("oak_planks"));
                for (int lx : new int[]{13, 14}) {
                    b.set(x + lx, g + 3, Z.applyAsInt(21), mc("iron_chain"));
                    b.set(x + lx, g + 2, Z.applyAsInt(21), mc("oak_slab"));
                }
            }
        }
    }

    // ---------------------------------------------------------------- the park, the market, the gas station

    /** Two lots wide: a pond with a little bridge, paths, a playground, a gazebo and trees. */
    private static void park(BuildQueue.Builder b, int x, int z, int g) {
        int w = LOT_W * 2, d = LOT_D;
        for (int lx = 0; lx < w; lx++) for (int lz = 0; lz < d; lz++) {
            double pond = Math.hypot((lx - 12) / 8.0, (lz - 12) / 6.0);
            BlockState s = lz < 2 ? mc("smooth_stone") : pond < 1 ? mc("water") : pond < 1.15 ? mc("sand") : lz == 12 || lx == 26 ? mc("gravel") : mc("grass_block");
            b.set(x + lx, g, z + lz, s);
            if (pond < 1) b.set(x + lx, g - 1, z + lz, mc("water"));
        }
        // a little bridge over the pond along the path
        for (int lx = 3; lx <= 21; lx++) {
            b.set(x + lx, g + 1, z + 12, mc("spruce_slab"));
            b.set(x + lx, g + 2, z + 11, mc("spruce_fence"));
            b.set(x + lx, g + 2, z + 13, mc("spruce_fence"));
        }
        // a gazebo
        int gx = x + 34, gz = z + 7;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            b.set(gx + dx, g, gz + dz, mc("smooth_quartz"));
            b.set(gx + dx, g + 5, gz + dz, Math.abs(dx) + Math.abs(dz) <= 4 ? mc("white_concrete") : CityBuilder.AIR);
        }
        for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) for (int y = g + 1; y <= g + 4; y++) b.set(gx + c[0], y, gz + c[1], mc("quartz_pillar"));
        b.set(gx, g + 6, gz, mc("white_concrete"));
        b.set(gx, g + 4, gz, mc("lantern[hanging=true]"));
        // the playground: a slide and a sandpit
        for (int lx = 30; lx <= 40; lx++) for (int lz = 16; lz <= 21; lz++) b.set(x + lx, g, z + lz, mc("sand"));
        for (int y = g + 1; y <= g + 3; y++) b.set(x + 30, y, z + 18, mc("red_concrete"));
        b.set(x + 30, g + 4, z + 18, mc("yellow_concrete"));
        for (int s = 0; s < 3; s++) b.set(x + 31 + s, g + 3 - s, z + 18, mc("yellow_concrete"));
        for (int y = g + 1; y <= g + 4; y++) b.set(x + 29, y, z + 18, mc("ladder[facing=west]"));
        // trees and benches
        for (int[] t : new int[][]{{2, 4}, {24, 3}, {42, 4}, {24, 21}, {3, 21}, {42, 21}}) {
            for (int y = 1; y <= 5; y++) b.set(x + t[0], g + y, z + t[1], mc("dark_oak_log"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 5; y <= 7; y++)
                if (Math.abs(dx) + Math.abs(dz) + (y - 5) < 4 && b.get(x + t[0] + dx, g + y, z + t[1] + dz) == null) b.set(x + t[0] + dx, g + y, z + t[1] + dz, CityBuilder.leaves("dark_oak_leaves"));
        }
        for (int lx = 28; lx <= 40; lx += 4) b.set(x + lx, g + 1, z + 13, mc("spruce_stairs[facing=south]"));
    }

    /** The corner market: a shop with big windows, shelves, a car park out front. */
    private static void market(BuildQueue.Builder b, int x, int z, int g) {
        for (int lx = 0; lx < LOT_W; lx++) for (int lz = 0; lz < LOT_D; lz++) b.set(x + lx, g, z + lz, lz < 9 ? (lx % 4 == 0 && lz > 2 ? mc("white_concrete") : mc("black_concrete")) : mc("polished_andesite"));
        int y1 = g + 5;
        for (int lx = 1; lx <= 20; lx++) for (int lz = 9; lz <= 22; lz++) {
            boolean edge = lx == 1 || lx == 20 || lz == 9 || lz == 22;
            if (edge) for (int y = g + 1; y <= y1; y++) b.set(x + lx, y, z + lz, lz == 9 && y <= g + 3 && lx > 2 && lx < 19 ? (lx >= 10 && lx <= 11 ? CityBuilder.AIR : mc("glass")) : mc("red_concrete"));
            b.set(x + lx, y1 + 1, z + lz, mc("white_concrete"));
        }
        for (int lx = 3; lx <= 18; lx += 3) for (int lz = 12; lz <= 20; lz++) if (lz != 16) for (int y = g + 1; y <= g + 2; y++) b.set(x + lx, y, z + lz, mc("barrel"));
        for (int lx = 4; lx <= 16; lx += 6) b.set(x + lx, y1, z + 15, mc("sea_lantern"));
        Districts.sign(b, "MARKET", x + 11, g + 11, z + 8, Direction.NORTH, 1, mc("white_concrete"));
        for (int lx = 0; lx <= 21; lx++) for (int y = g + 6; y <= g + 12; y++) b.set(x + lx, y, z + 9, mc("red_concrete"));
    }

    /** The gas station: a canopy over four pumps, and a little kiosk. */
    private static void gas(BuildQueue.Builder b, int x, int z, int g) {
        for (int lx = 0; lx < LOT_W; lx++) for (int lz = 0; lz < LOT_D; lz++) b.set(x + lx, g, z + lz, mc("gray_concrete"));
        for (int lx = 2; lx <= 19; lx++) for (int lz = 4; lz <= 15; lz++) b.set(x + lx, g + 6, z + lz, lz == 4 || lz == 15 ? mc("lime_concrete") : mc("white_concrete"));
        for (int[] c : new int[][]{{3, 6}, {18, 6}, {3, 13}, {18, 13}}) for (int y = g + 1; y <= g + 5; y++) b.set(x + c[0], y, z + c[1], mc("white_concrete"));
        for (int lx : new int[]{7, 14}) for (int lz : new int[]{8, 11}) {
            b.set(x + lx, g + 1, z + lz, mc("iron_block"));
            b.set(x + lx, g + 2, z + lz, mc("lime_concrete"));
            b.set(x + lx, g + 3, z + lz, mc("sea_lantern"));
        }
        for (int lx = 6; lx <= 15; lx++) for (int lz = 18; lz <= 22; lz++) {
            boolean edge = lx == 6 || lx == 15 || lz == 18 || lz == 22;
            if (edge) for (int y = g + 1; y <= g + 3; y++) b.set(x + lx, y, z + lz, lz == 18 && y == g + 2 ? mc("glass") : mc("white_concrete"));
            b.set(x + lx, g + 4, z + lz, mc("lime_concrete"));
        }
        b.set(x + 10, g + 1, z + 18, CityBuilder.AIR);
        b.set(x + 10, g + 2, z + 18, CityBuilder.AIR);
        Districts.sign(b, "GAS", x + 11, g + 11, z + 3, Direction.NORTH, 1, mc("lime_concrete"));
        for (int lx = 4; lx <= 17; lx++) for (int y = g + 7; y <= g + 12; y++) b.set(x + lx, y, z + 4, mc("white_concrete"));
    }
}
