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
 * Downtown: nine blocks of civic buildings on a street grid. Police station (with its cars out front), hospital (with a
 * helipad on the roof), fire station (and its tower); the mall, the stadium, the hotel (with a pool on the roof); the
 * train station, two parking garages and the bank; the school, the church and the library.
 *
 * <p>From the corner (x east, z south): streets 12 wide at 0, 78, 156 and 234 each way; each block is 66 square,
 * starting at 12, 90 and 168.
 */
public final class Downtown {
    public static final int W = 246, D = 246, STREET = 12, BLOCK = 66;
    public static BlockPos lastOrigin;
    public static int lastGround, parked, furnished;

    private Downtown() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    /** A block's corner (local), for block column i and row j (0..2). */
    static int bx(int i) {
        return STREET + i * (BLOCK + STREET);
    }

    /** The street grid, for the traffic and its lights (see {@link StreetTraffic}). */
    public static StreetTraffic.Net net(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            int s = k * (BLOCK + STREET) + STREET / 2;
            lines.add(new StreetTraffic.Line(true, o.getZ() + s, o.getX(), o.getX() + W - 1));
            lines.add(new StreetTraffic.Line(false, o.getX() + s, o.getZ(), o.getZ() + D - 1));
        }
        return new StreetTraffic.Net("downtown", lines, 2.5, 5, o.getY(), true);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 70, mc("smooth_stone"));
        steps.add(b -> streets(b, x0, z0, g));
        steps.add(b -> StreetTraffic.hardware(b, net(new BlockPos(x0, g, z0))));
        steps.add(b -> police(b, x0 + bx(0), z0 + bx(0), g));
        steps.add(b -> hospital(b, x0 + bx(1), z0 + bx(0), g));
        steps.add(b -> fireStation(b, x0 + bx(2), z0 + bx(0), g));
        steps.add(b -> mall(b, x0 + bx(0), z0 + bx(1), g));
        steps.add(b -> stadium(b, x0 + bx(1), z0 + bx(1), g));
        steps.add(b -> hotel(b, x0 + bx(2), z0 + bx(1), g));
        steps.add(b -> station(b, x0 + bx(0), z0 + bx(2), g));
        steps.add(b -> {
            ParkingGarage.build(b, x0 + bx(1) + 4, z0 + bx(2) + 2, g, 3);
            ParkingGarage.build(b, x0 + bx(1) + 36, z0 + bx(2) + 2, g, 2);
        });
        steps.add(b -> bank(b, x0 + bx(1), z0 + bx(2), g));
        steps.add(b -> school(b, x0 + bx(2), z0 + bx(2), g));
        steps.add(b -> church(b, x0 + bx(2), z0 + bx(2), g));
        steps.add(b -> library(b, x0 + bx(2), z0 + bx(2), g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Random r = new Random(origin.asLong());
            parked = 0;
            parked += ParkingGarage.parkCars(level, x0 + bx(1) + 4, z0 + bx(2) + 2, g, 3, r);
            parked += ParkingGarage.parkCars(level, x0 + bx(1) + 36, z0 + bx(2) + 2, g, 2, r);
            parked += cars(level, x0, z0, g);
            furnish(level, p, x0, z0, g);
            // you arrive on the middle street, between the mall and the stadium, looking east
            BlockPos spawn = new BlockPos(x0 + 84, g + 1, z0 + 123);
            Districts.save(level, "downtown", spawn, -90f, lastOrigin);
            if (done != null) done.run();
        };
    }

    // ---------------------------------------------------------------- streets

    private static void streets(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 12;
        st.edge = mc("smooth_stone");
        for (int k = 0; k < 4; k++) {
            int s = k * (BLOCK + STREET) + STREET / 2;
            Roads.lay(b, Roads.line(x0 + s, z0, x0 + s, z0 + D - 1, d -> g), 10, st);
            Roads.lay(b, Roads.line(x0, z0 + s, x0 + W - 1, z0 + s, d -> g), 10, st);
        }
        // zebra crossings at every junction
        for (int k = 0; k < 4; k++) for (int m = 0; m < 4; m++) {
            int jx = x0 + k * (BLOCK + STREET), jz = z0 + m * (BLOCK + STREET);
            for (int i = 1; i < STREET - 1; i += 2) {
                for (int t = 0; t < 2; t++) {
                    set(b, jx + i, g, jz - 1 - t, mc("white_concrete"), x0, z0);
                    set(b, jx + i, g, jz + STREET + t, mc("white_concrete"), x0, z0);
                    set(b, jx - 1 - t, g, jz + i, mc("white_concrete"), x0, z0);
                    set(b, jx + STREET + t, g, jz + i, mc("white_concrete"), x0, z0);
                }
            }
        }
    }

    /** Only inside the district (the crossings at the edges would spill out). */
    private static void set(BuildQueue.Builder b, int x, int y, int z, BlockState s, int x0, int z0) {
        if (x >= x0 && x < x0 + W && z >= z0 && z < z0 + D) b.set(x, y, z, s);
    }

    // ---------------------------------------------------------------- shared building pieces

    /**
     * A building: walls with bands of windows, a floor every {@code storey}, a flat roof with a parapet. Returns the
     * roof's y.
     */
    static int shell(BuildQueue.Builder b, int ax, int az, int bx, int bz, int g, int floors, int storey, BlockState wall, BlockState window, BlockState floor) {
        int top = g + floors * storey;
        for (int y = g + 1; y <= top; y++) {
            int inStorey = (y - g - 1) % storey;
            boolean band = inStorey >= 1 && inStorey <= storey - 2;
            for (int x = ax; x <= bx; x++) {
                b.set(x, y, az, band && x != ax && x != bx && (x - ax) % 4 != 0 ? window : wall);
                b.set(x, y, bz, band && x != ax && x != bx && (x - ax) % 4 != 0 ? window : wall);
            }
            for (int z = az; z <= bz; z++) {
                b.set(ax, y, z, band && z != az && z != bz && (z - az) % 4 != 0 ? window : wall);
                b.set(bx, y, z, band && z != az && z != bz && (z - az) % 4 != 0 ? window : wall);
            }
        }
        for (int k = 0; k <= floors; k++) {
            int y = g + k * storey;
            for (int x = ax + 1; x < bx; x++) for (int z = az + 1; z < bz; z++) b.set(x, y, z, k == floors ? mc("gray_concrete") : floor);
            // lights under each ceiling
            if (k > 0) for (int x = ax + 3; x < bx - 1; x += 6) for (int z = az + 3; z < bz - 1; z += 6) b.set(x, y, z, mc("sea_lantern"));
        }
        for (int x = ax; x <= bx; x++) {
            b.set(x, top + 1, az, wall);
            b.set(x, top + 1, bz, wall);
        }
        for (int z = az; z <= bz; z++) {
            b.set(ax, top + 1, z, wall);
            b.set(bx, top + 1, z, wall);
        }
        return top;
    }

    /** Stairs up through every floor in one corner (a straight flight per storey, alternating direction). */
    static void stairs(BuildQueue.Builder b, int x, int z, int g, int floors, int storey) {
        for (int k = 0; k < floors - 1; k++) {
            int base = g + k * storey;
            boolean east = k % 2 == 0;
            for (int s = 0; s < storey; s++) {
                int sx = east ? x + s : x + storey - 1 - s;
                // a hole in the floor above the flight, and the step
                for (int dz = 0; dz < 2; dz++) {
                    b.set(sx, base + s + 1, z + dz, mc(east ? "stone_brick_stairs[facing=east]" : "stone_brick_stairs[facing=west]"));
                    for (int y = base + s + 2; y <= base + storey + 1 && y <= base + s + 4; y++) b.set(sx, y, z + dz, CityBuilder.AIR);
                }
            }
        }
    }

    /** A doorway (2 wide, 3 high) in a wall along x at z, or along z at x. */
    static void door(BuildQueue.Builder b, int x, int z, int g, boolean alongX) {
        for (int i = 0; i < 2; i++) for (int y = g + 1; y <= g + 3; y++) b.set(alongX ? x + i : x, y, alongX ? z : z + i, CityBuilder.AIR);
    }

    private static void lawn(BuildQueue.Builder b, int ax, int az, int bx, int bz, int g) {
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) b.set(x, g, z, mc("grass_block"));
    }

    private static void tree(BuildQueue.Builder b, int x, int g, int z) {
        for (int y = 1; y <= 4; y++) b.set(x, g + y, z, mc("oak_log"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 4; y <= 6; y++)
            if (Math.abs(dx) + Math.abs(dz) + (y - 4) < 4 && b.get(x + dx, g + y, z + dz) == null) b.set(x + dx, g + y, z + dz, CityBuilder.leaves("oak_leaves"));
    }

    private static void lot(BuildQueue.Builder b, int ax, int az, int bx, int bz, int g) {
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++)
            b.set(x, g, z, (x - ax) % 5 == 0 && z != az && z != bz && (z - az) % 12 != 6 ? mc("white_concrete") : mc("black_concrete"));
    }

    // ---------------------------------------------------------------- the buildings

    /** Police: a white and blue station with blue lamps by the door, cells at the back, and a car park. */
    static void police(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 4, az = Z + 4, bx = X + 46, bz = Z + 28;
        shell(b, ax, az, bx, bz, g, 3, 5, mc("white_concrete"), mc("light_blue_stained_glass"), mc("polished_andesite"));
        for (int x = ax; x <= bx; x++) for (int y : new int[]{g + 5, g + 10, g + 15}) b.set(x, y, bz, mc("blue_concrete"));
        door(b, (ax + bx) / 2, bz, g, true);
        for (int dx : new int[]{-2, 3}) {
            b.set((ax + bx) / 2 + dx, g + 1, bz + 1, mc("polished_andesite_wall"));
            b.set((ax + bx) / 2 + dx, g + 2, bz + 1, mc("polished_andesite_wall"));
            b.set((ax + bx) / 2 + dx, g + 3, bz + 1, mc("blue_stained_glass"));
            b.set((ax + bx) / 2 + dx, g + 4, bz + 1, mc("sea_lantern"));
        }
        // the cells: iron bars across the back of the ground floor
        for (int k = 0; k < 4; k++) {
            int cx = ax + 2 + k * 6;
            for (int y = g + 1; y <= g + 4; y++) {
                for (int z = az + 1; z <= az + 5; z++) b.set(cx, y, z, mc("iron_bars"));
                for (int x = cx; x <= cx + 6; x++) b.set(x, y, az + 6, x == cx + 3 && y <= g + 2 ? CityBuilder.AIR : mc("iron_bars"));
            }
        }
        for (int y = g + 1; y <= g + 4; y++) for (int z = az + 1; z <= az + 6; z++) b.set(ax + 26, y, z, mc("iron_bars"));
        stairs(b, bx - 12, az + 2, g, 3, 5);
        Districts.sign(b, "POLICE", (ax + bx) / 2, g + 14, bz + 1, Direction.SOUTH, 1, mc("blue_concrete"));
        lot(b, X + 4, Z + 34, X + 62, Z + 62, g);
        // a flagpole
        for (int y = g + 1; y <= g + 14; y++) b.set(X + 60, y, Z + 31, mc("iron_bars"));
        for (int x = X + 56; x < X + 60; x++) for (int y = g + 11; y <= g + 13; y++) b.set(x, y, Z + 31, (y + x) % 2 == 0 ? mc("blue_wool") : mc("white_wool"));
    }

    /** The hospital: tall and white with a red cross, an ambulance bay, and a helipad on the roof. */
    static void hospital(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 6, az = Z + 4, bx = X + 58, bz = Z + 36;
        int top = shell(b, ax, az, bx, bz, g, 7, 4, mc("white_concrete"), mc("cyan_stained_glass"), mc("white_terracotta"));
        door(b, (ax + bx) / 2, bz, g, true);
        door(b, bx - 8, bz, g, true);
        // the ambulance bay: a red canopy over the second door
        for (int x = bx - 12; x <= bx - 3; x++) for (int z = bz + 1; z <= bz + 7; z++) b.set(x, g + 5, z, mc("red_concrete"));
        for (int y = g + 1; y <= g + 4; y++) {
            b.set(bx - 12, y, bz + 7, mc("polished_andesite_wall"));
            b.set(bx - 3, y, bz + 7, mc("polished_andesite_wall"));
        }
        // the red cross on the front, high up
        int cx = (ax + bx) / 2, cy = g + 22;
        for (int d = -3; d <= 3; d++) for (int w = -1; w <= 1; w++) {
            b.set(cx + d, cy + w, bz + 1, mc("red_concrete"));
            b.set(cx + w, cy + d, bz + 1, mc("red_concrete"));
        }
        Districts.sign(b, "HOSPITAL", cx, g + 15, bz + 1, Direction.SOUTH, 1, mc("red_concrete"));
        // the helipad: a yellow ring with an H
        int hx = (ax + bx) / 2, hz = (az + bz) / 2;
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double r = Math.hypot(dx, dz);
            if (r <= 9.4) b.set(hx + dx, top, hz + dz, r > 8.3 ? mc("yellow_concrete") : mc("gray_concrete"));
        }
        Districts.textFlat(b, "H", hx - 4, top, hz - 7, 3, mc("white_concrete"));
        for (int dx : new int[]{-10, 10}) for (int dz : new int[]{-10, 10}) b.set(hx + dx, top + 1, hz + dz, mc("sea_lantern"));
        stairs(b, ax + 2, az + 2, g, 7, 4);
        // a little garden with benches out front
        lawn(b, X + 4, Z + 46, X + 62, Z + 62, g);
        for (int x = X + 10; x <= X + 56; x += 12) tree(b, x, g, Z + 54);
    }

    /** The fire station: red brick, three big doors, a hose tower, and the trucks in the bays. */
    static void fireStation(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 6, az = Z + 6, bx = X + 46, bz = Z + 32;
        shell(b, ax, az, bx, bz, g, 2, 6, mc("bricks"), mc("glass_pane"), mc("polished_andesite"));
        // the bay doors (open), with white frames
        for (int k = 0; k < 3; k++) {
            int dx = ax + 3 + k * 12;
            for (int x = dx; x < dx + 8; x++) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, bz, CityBuilder.AIR);
            for (int x = dx - 1; x <= dx + 8; x++) b.set(x, g + 6, bz, mc("white_concrete"));
            // the apron out front
            for (int x = dx; x < dx + 8; x++) for (int z = bz + 1; z <= Z + 50; z++) b.set(x, g, z, z % 3 == 0 ? mc("yellow_concrete") : mc("gray_concrete"));
        }
        for (int x = ax; x <= bx; x++) b.set(x, g + 12, bz, mc("red_concrete"));
        Districts.sign(b, "FIRE", (ax + bx) / 2, g + 11, bz + 1, Direction.SOUTH, 1, mc("white_concrete"));
        // the hose tower
        int tx = bx + 3, tz = az;
        for (int y = g + 1; y <= g + 22; y++) Districts.walls(b, tx, y, tz, tx + 5, y, tz + 5, (y - g) % 6 == 3 ? mc("glass") : mc("red_nether_bricks"));
        for (int x = tx; x <= tx + 5; x++) for (int z = tz; z <= tz + 5; z++) b.set(x, g + 23, z, mc("red_concrete"));
        b.set(tx + 2, g + 24, tz + 2, mc("bell"));
        // the pole down from upstairs
        for (int y = g + 1; y <= g + 12; y++) b.set(ax + 3, y, az + 3, mc("iron_bars"));
        // a hydrant or two
        for (int x : new int[]{X + 2, X + 60}) {
            b.set(x, g + 1, Z + 62, mc("red_concrete"));
            b.set(x, g + 2, Z + 62, mc("red_nether_brick_wall"));
        }
    }

    /** The mall: two floors of shops round a glass-roofed atrium with a fountain. */
    private static void mall(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 2, az = Z + 8, bx = X + 63, bz = Z + 56;
        int top = shell(b, ax, az, bx, bz, g, 2, 6, mc("light_gray_concrete"), mc("glass"), mc("polished_diorite"));
        // the atrium: no upper floor in the middle, a glass roof over it
        int mx0 = ax + 14, mx1 = bx - 14, mz0 = az + 12, mz1 = bz - 12;
        for (int x = mx0; x <= mx1; x++) for (int z = mz0; z <= mz1; z++) {
            b.set(x, g + 6, z, CityBuilder.AIR);
            b.set(x, top, z, mc("glass"));
        }
        for (int x = mx0; x <= mx1; x++) {
            b.set(x, g + 7, mz0 - 1, mc("glass_pane"));
            b.set(x, g + 7, mz1 + 1, mc("glass_pane"));
        }
        for (int z = mz0; z <= mz1; z++) {
            b.set(mx0 - 1, g + 7, z, mc("glass_pane"));
            b.set(mx1 + 1, g + 7, z, mc("glass_pane"));
        }
        // the fountain
        int fx = (ax + bx) / 2, fz = (az + bz) / 2;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 4.4) continue;
            b.set(fx + dx, g + 1, fz + dz, r > 3.4 ? mc("smooth_quartz") : mc("water"));
        }
        for (int y = g + 1; y <= g + 3; y++) b.set(fx, y, fz, mc("quartz_pillar"));
        b.set(fx, g + 4, fz, mc("water"));
        // shops along the north and south walls, each with its own coloured front
        String[] colours = {"pink", "cyan", "lime", "orange", "purple", "yellow", "red", "light_blue"};
        for (int k = 0; k < 4; k++) for (int side = 0; side < 2; side++) for (int fl = 0; fl < 2; fl++) {
            int sx0 = ax + 2 + k * 15, sz = side == 0 ? az + 9 : bz - 9, base = g + fl * 6;
            String c = colours[(k + side * 4 + fl * 3) % colours.length];
            for (int x = sx0; x < sx0 + 13; x++) {
                for (int y = base + 1; y <= base + 5; y++) b.set(x, y, sz, x - sx0 >= 5 && x - sx0 <= 7 && y <= base + 3 ? CityBuilder.AIR : y == base + 5 ? mc(c + "_concrete") : mc("glass_pane"));
            }
            for (int y = base + 1; y <= base + 5; y++) {
                b.set(sx0 - 1, y, side == 0 ? az + 1 : bz - 1, mc("light_gray_concrete"));
                for (int z = Math.min(sz, side == 0 ? az + 1 : bz - 1); z <= Math.max(sz, side == 0 ? az + 1 : bz - 1); z++) b.set(sx0 - 1, y, z, mc("light_gray_concrete"));
            }
            // a counter and some stock on shelves
            for (int x = sx0 + 1; x < sx0 + 5; x++) b.set(x, base + 1, side == 0 ? az + 3 : bz - 3, mc(c + "_terracotta"));
            for (int x = sx0 + 1; x < sx0 + 12; x += 2) b.set(x, base + 1, side == 0 ? az + 1 + 1 : bz - 2, mc("barrel"));
        }
        // escalators: stairs up from the atrium floor, one each end
        for (int s = 0; s < 6; s++) for (int dz = 0; dz < 2; dz++) {
            b.set(mx0 - 8 + s, g + 1 + s, fz + dz, mc("quartz_stairs[facing=east]"));
            for (int y = g + 2 + s; y <= g + 6; y++) b.set(mx0 - 8 + s, y, fz + dz, CityBuilder.AIR);
            b.set(mx1 + 8 - s, g + 1 + s, fz + dz - 3, mc("quartz_stairs[facing=west]"));
            for (int y = g + 2 + s; y <= g + 6; y++) b.set(mx1 + 8 - s, y, fz + dz - 3, CityBuilder.AIR);
        }
        door(b, ax, fz, g, false);
        door(b, bx, fz, g, false);
        door(b, fx, az, g, true);
        door(b, fx, bz, g, true);
        Districts.sign(b, "MALL", fx, top + 7, az - 1, Direction.NORTH, 1, mc("pink_concrete"));
        for (int x = fx - 10; x <= fx + 10; x++) for (int y = top + 1; y <= top + 8; y++) b.set(x, y, az, mc("white_concrete"));
        Districts.sign(b, "MALL", fx, top + 7, bz + 1, Direction.SOUTH, 1, mc("pink_concrete"));
        for (int x = fx - 10; x <= fx + 10; x++) for (int y = top + 1; y <= top + 8; y++) b.set(x, y, bz, mc("white_concrete"));
    }

    /** A small stadium: a regulation futsal pitch (40 x 20 m, 3 m goals, 6 m penalty arcs), stands all round, floodlights, and a scoreboard. */
    private static void stadium(BuildQueue.Builder b, int X, int Z, int g) {
        int cx = X + 33, cz = Z + 33;
        for (int dx = -32; dx <= 32; dx++) for (int dz = -32; dz <= 32; dz++) {
            double ex = dx / 32.0, ez = dz / 30.0, e = Math.sqrt(ex * ex + ez * ez);
            int x = cx + dx, z = cz + dz;
            if (Math.abs(dx) <= 23 && Math.abs(dz) <= 13) {
                // the pitch, 40 x 20: touchlines, halfway line, centre circle (3 m), the penalty areas (6 m arcs from
                // each post joined by a line), the penalty marks at 6 and 10 m; a strip of grass round it
                if (Math.abs(dx) > 20 || Math.abs(dz) > 10) {
                    b.set(x, g, z, mc("green_concrete"));
                    continue;
                }
                int fromGoal = 20 - Math.abs(dx); // from the goal line
                double arc = Math.min(Math.hypot(fromGoal, dz - 1.5), Math.hypot(fromGoal, dz + 1.5));
                boolean box = (Math.abs(dz) <= 1.5 && fromGoal == 6) || (Math.abs(dz) > 1.5 && Math.abs(arc - 6) < 0.5);
                boolean line = Math.abs(dx) == 20 || Math.abs(dz) == 10 || dx == 0 || Math.abs(Math.hypot(dx, dz) - 3) < 0.5 || box
                    || (dz == 0 && (fromGoal == 6 || fromGoal == 10));
                b.set(x, g, z, line ? mc("white_concrete") : (dx + 40) / 4 % 2 == 0 ? mc("green_concrete") : mc("lime_concrete"));
                continue;
            }
            if (e > 1) continue;
            // the stands climb outward from the pitch to the outer wall
            double inner = Math.max(Math.abs(dx) / 22.0, Math.abs(dz) / 15.0);
            int rows = (int) Math.min(10, Math.max(0, (e - 0.66) / 0.34 * 10) + (inner > 1 ? 1 : 0));
            boolean gate = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
            if (e > 0.94) {
                for (int y = g + 1; y <= g + 13; y++) b.set(x, y, z, gate && y <= g + 3 ? CityBuilder.AIR : y % 4 == 0 ? mc("blue_concrete") : mc("white_concrete"));
                continue;
            }
            if (gate) continue;
            for (int y = g + 1; y <= g + rows; y++) b.set(x, y, z, y == g + rows ? ((x + z) % 2 == 0 ? mc("blue_concrete") : mc("white_concrete")) : mc("light_gray_concrete"));
        }
        // the goals: 3 m wide, 2 m high, nets behind
        for (int s : new int[]{-1, 1}) {
            int gx = cx + s * 21;
            for (int dz = -2; dz <= 2; dz++) {
                b.set(gx, g + 3, cz + dz, mc("white_concrete"));
                for (int y = g + 1; y <= g + 2; y++) b.set(gx + s, y, cz + dz, mc("white_stained_glass_pane[north=true,south=true]"));
            }
            for (int y = g + 1; y <= g + 2; y++) {
                b.set(gx, y, cz - 2, mc("white_concrete"));
                b.set(gx, y, cz + 2, mc("white_concrete"));
            }
        }
        // floodlights at the four corners
        for (int[] c : new int[][]{{-26, -22}, {26, -22}, {-26, 22}, {26, 22}}) {
            int x = cx + c[0], z = cz + c[1];
            for (int y = g + 1; y <= g + 24; y++) b.set(x, y, z, mc("iron_bars"));
            for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) b.set(x + dx, g + 25 + dy, z, mc("sea_lantern"));
        }
        // the scoreboard over the north stand
        for (int x = cx - 12; x <= cx + 12; x++) for (int y = g + 14; y <= g + 22; y++) b.set(x, y, cz - 30, mc("black_concrete"));
        Districts.sign(b, "HOME 2-1", cx, g + 20, cz - 29, Direction.SOUTH, 1, mc("yellow_concrete"));
    }

    /** The hotel: a tall glass tower with a canopy, a lobby with a piano, and a pool on the roof. */
    private static void hotel(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 18, az = Z + 8, bx = X + 46, bz = Z + 36;
        int top = shell(b, ax, az, bx, bz, g, 14, 4, mc("quartz_block"), mc("light_blue_stained_glass"), mc("polished_diorite"));
        door(b, (ax + bx) / 2, bz, g, true);
        // a gold canopy out the front
        for (int x = (ax + bx) / 2 - 4; x <= (ax + bx) / 2 + 5; x++) for (int z = bz + 1; z <= bz + 6; z++) b.set(x, g + 5, z, mc("gold_block"));
        for (int y = g + 1; y <= g + 4; y++) for (int dx : new int[]{-4, 5}) b.set((ax + bx) / 2 + dx, y, bz + 6, mc("quartz_pillar"));
        // the rooftop: a pool sunk into the roof, a deck, a glass fence
        int px0 = ax + 6, px1 = bx - 6, pz0 = az + 8, pz1 = bz - 8;
        for (int x = ax + 1; x < bx; x++) for (int z = az + 1; z < bz; z++) b.set(x, top, z, mc("smooth_sandstone"));
        for (int x = px0; x <= px1; x++) for (int z = pz0; z <= pz1; z++) {
            b.set(x, top, z, mc("water"));
            b.set(x, top - 1, z, mc("water"));
            b.set(x, top - 2, z, mc("light_blue_concrete"));
        }
        for (int x = px0 - 1; x <= px1 + 1; x++) {
            b.set(x, top - 1, pz0 - 1, mc("light_blue_concrete"));
            b.set(x, top - 1, pz1 + 1, mc("light_blue_concrete"));
        }
        for (int z = pz0 - 1; z <= pz1 + 1; z++) {
            b.set(px0 - 1, top - 1, z, mc("light_blue_concrete"));
            b.set(px1 + 1, top - 1, z, mc("light_blue_concrete"));
        }
        for (int x = ax; x <= bx; x++) {
            b.set(x, top + 1, az, mc("glass_pane"));
            b.set(x, top + 1, bz, mc("glass_pane"));
        }
        for (int z = az; z <= bz; z++) {
            b.set(ax, top + 1, z, mc("glass_pane"));
            b.set(bx, top + 1, z, mc("glass_pane"));
        }
        // the lift up: a shaft with a ladder in the corner, from the lobby to the roof
        for (int y = g + 1; y <= top; y++) b.set(bx - 2, y, az + 1, mc("quartz_block"));
        for (int y = g + 1; y <= top; y++) b.set(bx - 2, y, az + 2, mc("ladder[facing=south]"));
        // the name up top, both ways
        for (int x = ax + 2; x <= bx - 2; x++) for (int y = top + 2; y <= top + 8; y++) b.set(x, y, az + 3, mc("black_concrete"));
        Districts.sign(b, "HOTEL", (ax + bx) / 2, top + 7, az + 4, Direction.SOUTH, 1, mc("gold_block"));
        Districts.sign(b, "HOTEL", (ax + bx) / 2, top + 7, az + 2, Direction.NORTH, 1, mc("gold_block"));
        // the drive-up: a little round fountain
        int fx = (ax + bx) / 2, fz = Z + 50;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double r = Math.hypot(dx, dz);
            if (r <= 2.5) b.set(fx + dx, g, fz + dz, mc("water"));
            else if (r <= 3.5) b.set(fx + dx, g + 1, fz + dz, mc("smooth_quartz_slab"));
            else if (r <= 5.4) b.set(fx + dx, g, fz + dz, mc("polished_andesite"));
        }
        for (int x = X + 4; x <= X + 62; x += 14) {
            Districts.palm(b, x, g, Z + 60, 7);
        }
    }

    /** The train station: a hall with a clock, and platforms under an arched glass roof with the tracks. */
    private static void station(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 2, az = Z + 2, bx = X + 63, bz = Z + 20;
        int top = shell(b, ax, az, bx, bz, g, 2, 6, mc("sandstone"), mc("glass_pane"), mc("polished_granite"));
        door(b, (ax + bx) / 2, az, g, true);
        door(b, (ax + bx) / 2, bz, g, true);
        Districts.sign(b, "STATION", (ax + bx) / 2, g + 11, az - 1, Direction.NORTH, 1, mc("dark_oak_planks"));
        // a big clock face on the front
        int cx = (ax + bx) / 2;
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) if (Math.hypot(dx, dy) <= 2.4) b.set(cx + dx, top + 3 + dy, az, mc("white_concrete"));
        b.set(cx, top + 3, az - 1, mc("black_concrete"));
        b.set(cx, top + 4, az - 1, mc("black_concrete"));
        b.set(cx + 1, top + 3, az - 1, mc("black_concrete"));
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) if (b.get(cx + dx, top + 3 + dy, az) == null && Math.hypot(dx, dy) <= 3.4) b.set(cx + dx, top + 3 + dy, az, mc("sandstone"));
        // the platforms and tracks behind (south)
        for (int x = ax; x <= bx; x++) {
            for (int z = bz + 1; z <= Z + 63; z++) {
                int lz = z - bz;
                boolean track = lz >= 5 && lz <= 6 || lz >= 18 && lz <= 19 || lz >= 31 && lz <= 32;
                boolean bed = lz >= 4 && lz <= 7 || lz >= 17 && lz <= 20 || lz >= 30 && lz <= 33;
                b.set(x, g, z, bed ? mc("gravel") : mc("smooth_stone"));
                if (bed) {
                    for (int y = g + 1; y <= g + 1; y++) b.set(x, y, z, CityBuilder.AIR);
                    b.set(x, g - 1, z, mc("stone"));
                }
                if (track) b.set(x, g + 1, z, mc("rail[shape=east_west]"));
                else if (!bed && lz % 13 == 11 && x % 8 == 2) b.set(x, g + 1, z, mc("oak_slab")); // a bench
                // yellow lines at the platform edges
                if (!bed && (lz == 3 || lz == 8 || lz == 16 || lz == 21 || lz == 29)) b.set(x, g, z, mc("yellow_concrete"));
            }
        }
        // the arched roof: iron ribs every 6, glass between
        for (int x = ax; x <= bx; x++) {
            for (int z = bz + 1; z <= Z + 63; z++) {
                double u = (z - (bz + 1)) / (double) (Z + 63 - bz - 1) * 2 - 1;
                int y = g + 9 + (int) Math.round(6 * (1 - u * u));
                b.set(x, y, z, (x - ax) % 6 == 0 ? mc("iron_block") : mc("glass"));
            }
            if ((x - ax) % 12 == 0) for (int z : new int[]{bz + 1, Z + 63}) for (int y = g + 1; y <= g + 9; y++) b.set(x, y, z, mc("iron_bars"));
        }
    }

    /** The bank: stone columns, a gold vault behind a heavy door. */
    private static void bank(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 6, az = Z + 34, bx = X + 60, bz = Z + 60;
        int top = shell(b, ax, az, bx, bz, g, 2, 6, mc("smooth_stone"), mc("glass_pane"), mc("polished_andesite"));
        // the columns along the front (south)
        for (int x = ax + 2; x <= bx - 2; x += 5) for (int y = g + 1; y <= top; y++) b.set(x, y, bz + 2, mc("quartz_pillar"));
        for (int x = ax; x <= bx; x++) for (int z = bz; z <= bz + 3; z++) b.set(x, top + 1, z, mc("smooth_quartz"));
        for (int x = ax; x <= bx; x++) for (int z = bz + 1; z <= bz + 3; z++) b.set(x, g, z, mc("polished_diorite"));
        door(b, (ax + bx) / 2, bz, g, true);
        Districts.sign(b, "BANK", (ax + bx) / 2, top + 7, bz + 4, Direction.SOUTH, 1, mc("gold_block"));
        for (int x = (ax + bx) / 2 - 9; x <= (ax + bx) / 2 + 9; x++) for (int y = top + 2; y <= top + 8; y++) b.set(x, y, bz + 3, mc("smooth_quartz"));
        // the counter
        for (int x = ax + 4; x <= bx - 4; x++) b.set(x, g + 1, bz - 8, x % 6 == 0 ? CityBuilder.AIR : mc("polished_blackstone"));
        // the vault at the back: iron walls, gold inside
        int vx = (ax + bx) / 2 - 6, vz = az + 2;
        for (int y = g + 1; y <= g + 5; y++) Districts.walls(b, vx, y, vz, vx + 12, y, vz + 8, mc("iron_block"));
        for (int x = vx + 1; x < vx + 12; x++) for (int z = vz + 1; z < vz + 8; z++) b.set(x, g + 6, z, mc("iron_block"));
        for (int x = vx + 1; x < vx + 12; x++) for (int z = vz + 1; z <= vz + 3; z++) for (int y = g + 1; y <= g + (x % 3 == 0 ? 2 : 1); y++) b.set(x, y, z, mc("gold_block"));
        b.set(vx + 6, g + 1, vz + 8, mc("iron_door[half=lower,facing=south]"));
        b.set(vx + 6, g + 2, vz + 8, mc("iron_door[half=upper,facing=south]"));
    }

    /** The school: two floors of classrooms, a playground and a basketball court. */
    private static void school(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 2, az = Z + 2, bx = X + 63, bz = Z + 22;
        shell(b, ax, az, bx, bz, g, 2, 5, mc("bricks"), mc("glass_pane"), mc("oak_planks"));
        door(b, (ax + bx) / 2, az, g, true);
        // classrooms: walls every 12 with a door, desks in rows, a blackboard
        for (int k = 1; k < 5; k++) {
            int wx = ax + k * 12;
            for (int fl = 0; fl < 2; fl++) for (int z = az + 1; z < bz; z++) for (int y = g + fl * 5 + 1; y < g + fl * 5 + 5; y++)
                b.set(wx, y, z, z >= bz - 4 && z <= bz - 3 && y <= g + fl * 5 + 2 ? CityBuilder.AIR : mc("white_terracotta"));
        }
        for (int k = 0; k < 5; k++) for (int fl = 0; fl < 2; fl++) {
            int rx = ax + 1 + k * 12, base = g + fl * 5;
            for (int x = rx + 2; x <= rx + 9; x++) for (int y = base + 2; y <= base + 3; y++) b.set(x, y, az + 1, mc("black_concrete"));
            for (int x = rx + 2; x <= rx + 9; x += 2) for (int z = az + 5; z <= az + 12; z += 3) b.set(x, base + 1, z, mc("oak_fence"));
        }
        stairs(b, bx - 10, bz - 3, g, 2, 5);
        Districts.sign(b, "SCHOOL", (ax + bx) / 2, g + 15, az - 1, Direction.NORTH, 1, mc("yellow_concrete"));
        for (int x = (ax + bx) / 2 - 13; x <= (ax + bx) / 2 + 13; x++) for (int y = g + 10; y <= g + 16; y++) b.set(x, y, az, mc("white_concrete"));
        // the basketball court and the playground, between the school and the church and library
        for (int x = ax; x <= bx; x++) for (int z = bz + 1; z <= bz + 8; z++) b.set(x, g, z, x < ax + 30 ? mc("orange_terracotta") : mc("grass_block"));
        for (int z = bz + 1; z <= bz + 8; z++) b.set(ax + 15, g, z, mc("white_concrete"));
        for (int s : new int[]{ax + 2, ax + 28}) {
            for (int y = g + 1; y <= g + 4; y++) b.set(s, y, bz + 4, mc("iron_bars"));
            b.set(s + (s == ax + 2 ? 1 : -1), g + 4, bz + 4, mc("orange_concrete"));
        }
        // swings: a frame with chains
        int sx = ax + 40;
        for (int y = g + 1; y <= g + 4; y++) {
            b.set(sx, y, bz + 3, mc("oak_fence"));
            b.set(sx + 8, y, bz + 3, mc("oak_fence"));
        }
        for (int x = sx; x <= sx + 8; x++) b.set(x, g + 5, bz + 3, mc("oak_planks"));
        for (int x = sx + 2; x <= sx + 6; x += 4) {
            b.set(x, g + 4, bz + 3, mc("iron_chain"));
            b.set(x, g + 3, bz + 3, mc("iron_chain"));
            b.set(x, g + 2, bz + 3, mc("oak_slab"));
        }
        b.set(sx + 12, g + 1, bz + 5, mc("sand"));
        b.set(sx + 13, g + 1, bz + 5, mc("sand"));
    }

    /** The church: stone with a tall steeple, a bell, and a stained-glass window over the door. */
    private static void church(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 3, az = Z + 33, bx = X + 27, bz = Z + 62;
        for (int y = g + 1; y <= g + 12; y++) Districts.walls(b, ax, y, az, bx, y, bz, mc("stone_bricks"));
        // tall windows down both sides
        for (int z = az + 3; z < bz - 2; z += 5) for (int y = g + 4; y <= g + 9; y++) {
            b.set(ax, y, z, mc("purple_stained_glass_pane"));
            b.set(bx, y, z, mc("blue_stained_glass_pane"));
        }
        // a pitched roof
        int half = (bx - ax) / 2;
        for (int k = 0; k <= half; k++) for (int z = az - 1; z <= bz + 1; z++) {
            b.set(ax + k, g + 13 + k, z, mc("dark_oak_planks"));
            b.set(bx - k, g + 13 + k, z, mc("dark_oak_planks"));
        }
        // fill the gable ends
        for (int k = 0; k <= half; k++) for (int x = ax + k; x <= bx - k; x++) {
            b.set(x, g + 13 + k, az, mc("stone_bricks"));
            b.set(x, g + 13 + k, bz, mc("stone_bricks"));
        }
        for (int x = ax + 1; x < bx; x++) for (int z = az + 1; z < bz; z++) b.set(x, g, z, mc("polished_andesite"));
        // pews, the aisle down the middle, and the altar at the far end
        int mid = (ax + bx) / 2;
        for (int z = az + 8; z < bz - 3; z += 2) for (int x = ax + 2; x < bx - 1; x++) if (Math.abs(x - mid) > 1) b.set(x, g + 1, z, mc("spruce_stairs[facing=south]"));
        for (int z = az + 8; z < bz - 1; z++) for (int dx = -1; dx <= 1; dx++) b.set(mid + dx, g, z, mc("red_wool"));
        for (int x = mid - 3; x <= mid + 3; x++) b.set(x, g + 1, az + 3, mc("quartz_block"));
        b.set(mid, g + 2, az + 3, mc("candle[lit=true,candles=3]"));
        // the round window and the door on the south (street) end
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) if (Math.hypot(dx, dy) <= 3.2) b.set(mid + dx, g + 15 + dy, bz, (dx + dy) % 2 == 0 ? mc("red_stained_glass") : mc("yellow_stained_glass"));
        for (int x = mid - 1; x <= mid + 1; x++) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, bz, CityBuilder.AIR);
        // the steeple over the door end
        int sx = mid - 2, sz = bz - 6;
        for (int y = g + 13; y <= g + 30; y++) Districts.walls(b, sx, y, sz, sx + 4, y, sz + 4, (y - g) >= 24 && (y - g) <= 27 ? CityBuilder.AIR : mc("stone_bricks"));
        for (int y = g + 24; y <= g + 27; y++) for (int[] c : new int[][]{{0, 0}, {4, 0}, {0, 4}, {4, 4}}) b.set(sx + c[0], y, sz + c[1], mc("stone_bricks"));
        for (int x = sx; x <= sx + 4; x++) for (int z = sz; z <= sz + 4; z++) b.set(x, g + 28, z, mc("stone_bricks"));
        b.set(sx + 2, g + 27, sz + 2, mc("bell[attachment=ceiling]"));
        for (int k = 0; k < 8; k++) b.set(sx + 2, g + 31 + k, sz + 2, mc("stone_brick_wall"));
        b.set(sx + 2, g + 36, sz + 1, mc("stone_brick_wall"));
        b.set(sx + 2, g + 36, sz + 3, mc("stone_brick_wall"));
    }

    /** The library: columns, a reading room full of shelves, and a dome of glass. */
    private static void library(BuildQueue.Builder b, int X, int Z, int g) {
        int ax = X + 33, az = Z + 33, bx = X + 63, bz = Z + 62;
        int top = shell(b, ax, az, bx, bz, g, 2, 6, mc("smooth_quartz"), mc("glass_pane"), mc("oak_planks"));
        for (int x = ax + 1; x < bx; x++) for (int z = az + 1; z < bz; z++) b.set(x, g + 6, z, (x - ax) > 6 && (bx - x) > 6 && (z - az) > 6 && (bz - z) > 6 ? CityBuilder.AIR : mc("oak_planks"));
        // shelves in rows on the ground floor and round the gallery upstairs
        for (int x = ax + 3; x < bx - 2; x += 4) for (int z = az + 8; z < bz - 7; z++) for (int y = g + 1; y <= g + 3; y++) if (z != (az + bz) / 2) b.set(x, y, z, mc("bookshelf"));
        for (int x = ax + 1; x < bx; x++) for (int y = g + 7; y <= g + 9; y++) b.set(x, y, az + 1, mc("bookshelf"));
        for (int x = ax + 1; x < bx; x++) for (int y = g + 7; y <= g + 9; y++) if ((x - ax) % 5 != 0) b.set(x, y, bz - 1, mc("bookshelf"));
        // reading tables with lamps
        for (int x = ax + 5; x < bx - 4; x += 8) {
            b.set(x, g + 1, az + 4, mc("dark_oak_planks"));
            b.set(x + 1, g + 1, az + 4, mc("dark_oak_planks"));
            b.set(x, g + 2, az + 4, mc("lantern"));
        }
        // a glass dome over the middle
        int cx = (ax + bx) / 2, cz = (az + bz) / 2;
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 8.4) continue;
            int h = (int) Math.round(Math.sqrt(Math.max(0, 64 - r * r)) * 0.7);
            for (int y = r >= 6 ? 1 : h; y <= h; y++) b.set(cx + dx, top + y, cz + dz, mc("glass"));
            if (r < 7.5) b.set(cx + dx, top, cz + dz, CityBuilder.AIR);
        }
        for (int x = ax; x <= bx; x += 4) for (int y = g + 1; y <= top; y++) b.set(x, y, az - 2, mc("quartz_pillar"));
        for (int x = ax; x <= bx; x++) for (int z = az - 3; z <= az; z++) b.set(x, top + 1, z, mc("smooth_quartz"));
        door(b, cx, az, g, true);
        Districts.sign(b, "LIBRARY", cx, top + 7, az - 4, Direction.NORTH, 1, mc("dark_oak_planks"));
        for (int x = cx - 15; x <= cx + 15; x++) for (int y = top + 2; y <= top + 8; y++) b.set(x, y, az - 3, mc("smooth_quartz"));
    }

    // ---------------------------------------------------------------- after the blocks are in

    private static int cars(ServerLevel level, int x0, int z0, int g) {
        int n = 0;
        // police cars in the station's lot, nose in
        for (int k = 0; k < 5; k++) {
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
            car.snapTo(x0 + bx(0) + 6.5 + k * 5, g + 1, z0 + bx(0) + 38.5, 180, 0);
            car.setColor(DyeColor.WHITE);
            car.setPolice(true);
            if (level.addFreshEntity(car)) n++;
        }
        // red vans in the fire station's bays
        for (int k = 0; k < 3; k++) {
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, level);
            car.snapTo(x0 + bx(2) + 13 + k * 12, g + 1, z0 + bx(0) + 26.5, 0, 0);
            car.setColor(DyeColor.RED);
            if (level.addFreshEntity(car)) n++;
        }
        // a white van at the hospital's ambulance bay
        CarEntity amb = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, level);
        amb.snapTo(x0 + bx(1) + 51.5, g + 1, z0 + bx(0) + 41.5, 0, 0);
        amb.setColor(DyeColor.WHITE);
        if (level.addFreshEntity(amb)) n++;
        // a few cars along the kerbs
        Random r = new Random(x0 * 7L + z0);
        for (int k = 0; k < 10; k++) {
            int s = (k % 4) * (BLOCK + STREET) + 1;
            int along = STREET + 6 + r.nextInt(BLOCK - 12) + (k / 4) * (BLOCK + STREET);
            CarEntity car = new CarEntity(r.nextBoolean() ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, level);
            car.snapTo(x0 + s + 0.5, g + 1, z0 + Math.min(D - 2, along) + 0.5, 180, 0);
            car.setColor(DyeColor.values()[r.nextInt(DyeColor.values().length)]);
            if (level.addFreshEntity(car)) n++;
        }
        return n;
    }

    /** Mod furniture: the hotel lobby and roof, the mall's arcade, the hospital waiting room, the library. */
    private static void furnish(ServerLevel level, ServerPlayer p, int x0, int z0, int g) {
        Districts.Kit kit = new Districts.Kit();
        int hx = x0 + bx(2), hz = z0 + bx(1);
        kit.add(hx + 22, g + 1, hz + 30, Direction.SOUTH, "piano");
        kit.add(hx + 20, g + 1, hz + 33, Direction.SOUTH, "big_plant");
        kit.add(hx + 44, g + 1, hz + 33, Direction.SOUTH, "big_plant");
        int roof = g + 14 * 4 + 1;
        for (int k = 0; k < 4; k++) kit.add(hx + 22 + k * 5, roof, hz + 12, Direction.SOUTH, "pool_lounger");
        int mx = x0 + bx(0), mz = z0 + bx(1);
        for (int k = 0; k < 4; k++) kit.add(mx + 8 + k * 2, g + 1, mz + 24, Direction.EAST, "arcade_cabinet");
        kit.add(mx + 52, g + 1, mz + 24, Direction.WEST, "photo_booth");
        int sx = x0 + bx(1), sz = z0 + bx(0);
        for (int k = 0; k < 3; k++) kit.add(sx + 20 + k * 3, g + 1, sz + 33, Direction.NORTH, "potted_plant");
        int lx = x0 + bx(2), lz = z0 + bx(2);
        kit.add(lx + 48, g + 1, lz + 58, Direction.NORTH, "potted_plant");
        furnished = Districts.furnish(level, p, kit.spots, kit.ids);
    }
}
