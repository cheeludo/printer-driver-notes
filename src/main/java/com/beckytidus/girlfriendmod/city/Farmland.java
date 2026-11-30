package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * The farmland: country roads with stop signs at the crossroads, and around them a red-barn farm with a farmhouse,
 * silos, a pasture of cows and a windpump; a horse ranch with a stable and a pond; big crop fields in rows with water
 * channels, scarecrows and tractors; a solar farm; a wind farm of turbines; water tanks; and the little farm town of
 * Harvest Hollow (general store, diner, feed store, grain elevator, the sheriff's office, a clinic, the fire station, a
 * church and a gas station).
 *
 * <p>From the corner (x east, z south): roads along z = 100 and 300, and x = 160 and 340 (ten wide).
 */
public final class Farmland {
    public static final int W = 480, D = 400;
    static final int[] RX = {160, 340}, RZ = {100, 300};
    public static BlockPos lastOrigin;
    public static int lastGround, animals, tractors;

    private Farmland() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    public static StreetTraffic.Net net(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int z : RZ) lines.add(new StreetTraffic.Line(true, o.getZ() + z, o.getX(), o.getX() + W - 1));
        for (int x : RX) lines.add(new StreetTraffic.Line(false, o.getX() + x, o.getZ(), o.getZ() + D - 1));
        return new StreetTraffic.Net("farmland", lines, 2.5, 5, o.getY(), false);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> roads(b, x0, z0, g));
        steps.add(b -> redBarnFarm(b, x0 + 8, z0 + 8, g));
        steps.add(b -> ranch(b, x0 + 172, z0 + 8, g));
        for (int k = 0; k < 4; k++) {
            int fk = k;
            steps.add(b -> fields(b, x0 + 8 + (fk % 2) * 72, z0 + 112 + (fk / 2) * 90, g, fk));
        }
        steps.add(b -> solarFarm(b, x0 + 172, z0 + 112, g));
        steps.add(b -> windFarm(b, x0 + 352, z0 + 8, g));
        steps.add(b -> town(b, x0, z0 + 312, g));
        steps.add(b -> StreetTraffic.hardware(b, net(new BlockPos(x0, g, z0))));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            life(level, x0, z0, g);
            BlockPos spawn = new BlockPos(x0 + RX[0] + 3, g + 1, z0 + 60);
            Districts.save(level, "farmland", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void roads(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 0;
        st.edge = mc("coarse_dirt");
        for (int z : RZ) Roads.lay(b, Roads.line(x0, z0 + z, x0 + W - 1, z0 + z, d -> g), 10, st);
        for (int x : RX) Roads.lay(b, Roads.line(x0 + x, z0, x0 + x, z0 + D - 1, d -> g), 10, st);
        // wooden fences along the roadsides, telephone poles with wires
        for (int x = 0; x < W; x++) for (int z : RZ) for (int s : new int[]{-8, 8}) {
            if (near(x, RX, 9)) continue;
            b.set(x0 + x, g + 1, z0 + z + s, mc("oak_fence"));
            if (x % 24 == 0 && s > 0) {
                for (int y = 1; y <= 9; y++) b.set(x0 + x, g + y, z0 + z + s + 1, mc("spruce_log"));
                b.set(x0 + x, g + 9, z0 + z + s, mc("spruce_fence"));
                b.set(x0 + x, g + 9, z0 + z + s + 2, mc("spruce_fence"));
            }
        }
        for (int z = 0; z < D; z++) for (int x : RX) for (int s : new int[]{-8, 8}) {
            if (near(z, RZ, 9)) continue;
            b.set(x0 + x + s, g + 1, z0 + z, mc("oak_fence"));
        }
    }

    private static boolean near(int v, int[] at, int r) {
        for (int a : at) if (Math.abs(v - a) <= r) return true;
        return false;
    }

    // ---------------------------------------------------------------- the red barn farm

    static void redBarnFarm(BuildQueue.Builder b, int x, int z, int g) {
        // the barn: red walls with white trim, a gambrel roof, big doors, a hayloft
        int bx = x + 6, bz = z + 6, bw = 26, bd = 40;
        for (int y = g + 1; y <= g + 8; y++) for (int dx = 0; dx < bw; dx++) for (int dz = 0; dz < bd; dz++) {
            boolean edge = dx == 0 || dx == bw - 1 || dz == 0 || dz == bd - 1;
            if (!edge) continue;
            boolean corner = (dx == 0 || dx == bw - 1) && (dz == 0 || dz == bd - 1);
            b.set(bx + dx, y, bz + dz, corner || y == g + 8 ? mc("white_concrete") : mc("red_terracotta"));
        }
        for (int dx = 1; dx < bw - 1; dx++) for (int dz = 1; dz < bd - 1; dz++) {
            b.set(bx + dx, g, bz + dz, mc("coarse_dirt"));
            b.set(bx + dx, g + 5, bz + dz, dz < 10 || dz > bd - 11 ? mc("spruce_planks") : CityBuilder.AIR); // the hayloft at each end
        }
        // gambrel roof: steep then shallow, along z
        int[] prof = {0, 1, 2, 3, 4, 5, 6, 7, 7, 8, 8, 9, 9, 9};
        for (int dx = -1; dx <= bw; dx++) {
            int k = Math.min(dx + 1, bw - dx);
            int y = g + 9 + (k < prof.length ? prof[k] : 9);
            for (int dz = -1; dz <= bd; dz++) b.set(bx + dx, y, bz + dz, mc("dark_oak_planks"));
        }
        for (int dz : new int[]{0, bd - 1}) for (int dx = 0; dx < bw; dx++) {
            int k = Math.min(dx + 1, bw - dx);
            int top = g + 9 + (k < prof.length ? prof[k] : 9);
            for (int y = g + 9; y < top; y++) b.set(bx + dx, y, bz + dz, mc("red_terracotta"));
        }
        // the big doors on both ends (an X of white trim on red), hay inside, a few stalls
        for (int dz : new int[]{0, bd - 1}) {
            for (int dx = 9; dx <= 16; dx++) for (int y = g + 1; y <= g + 6; y++) b.set(bx + dx, y, bz + dz, CityBuilder.AIR);
            for (int dx = 8; dx <= 17; dx++) b.set(bx + dx, g + 7, bz + dz, mc("white_concrete"));
            b.set(bx + 12, g + 10, bz + dz, mc("white_concrete"));
            b.set(bx + 13, g + 10, bz + dz, mc("white_concrete"));
        }
        java.util.Random r = new java.util.Random(x + z);
        for (int dx = 1; dx < bw - 1; dx++) for (int dz = 1; dz < 9; dz++) if (r.nextInt(3) > 0) for (int y = g + 6; y <= g + 6 + r.nextInt(3); y++) b.set(bx + dx, y, bz + dz, mc("hay_block"));
        for (int k = 0; k < 4; k++) {
            int sz = bz + 12 + k * 4;
            for (int dx = 1; dx <= 6; dx++) b.set(bx + dx, g + 1, sz, mc("oak_fence"));
            for (int dx = bw - 7; dx < bw - 1; dx++) b.set(bx + dx, g + 1, sz, mc("oak_fence"));
            b.set(bx + 2, g + 1, sz + 2, mc("hay_block"));
            b.set(bx + bw - 3, g + 1, sz + 2, mc("composter"));
        }
        // two silos beside it with domed tops
        for (int k = 0; k < 2; k++) {
            int sx = bx + bw + 5, sz = bz + 6 + k * 12;
            for (int y = g + 1; y <= g + 24; y++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                double rr = Math.hypot(dx, dz);
                if (rr <= 4.4 && rr > 3.4) b.set(sx + dx, y, sz + dz, (y - g) % 6 == 0 ? mc("light_gray_concrete") : mc("white_terracotta"));
            }
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                double rr = Math.hypot(dx, dz);
                if (rr <= 4.4) b.set(sx + dx, g + 25 + (int) Math.round(Math.max(0, 3 - rr)), sz + dz, mc("light_gray_concrete"));
            }
        }
        // the farmhouse: white clapboard, a porch, a green roof
        int hx = x + 76, hz = z + 10;
        for (int y = g + 1; y <= g + 8; y++) for (int dx = 0; dx < 18; dx++) for (int dz = 0; dz < 14; dz++) {
            boolean edge = dx == 0 || dx == 17 || dz == 0 || dz == 13;
            if (!edge) continue;
            boolean win = (y - g) % 4 == 2 || (y - g) % 4 == 3;
            b.set(hx + dx, y, hz + dz, win && dx % 4 == 2 && (dz == 0 || dz == 13) ? mc("glass_pane") : mc("birch_planks"));
        }
        for (int dx = 1; dx < 17; dx++) for (int dz = 1; dz < 13; dz++) {
            b.set(hx + dx, g, hz + dz, mc("oak_planks"));
            b.set(hx + dx, g + 4, hz + dz, mc("oak_planks"));
        }
        for (int k = 0; k <= 7; k++) for (int dx = -1; dx <= 18; dx++) {
            b.set(hx + dx, g + 9 + k, hz - 1 + k, mc("green_terracotta"));
            b.set(hx + dx, g + 9 + k, hz + 14 - k, mc("green_terracotta"));
        }
        for (int k = 0; k <= 7; k++) for (int dz = k; dz <= 13 - k; dz++) {
            b.set(hx, g + 9 + k, hz + dz, mc("birch_planks"));
            b.set(hx + 17, g + 9 + k, hz + dz, mc("birch_planks"));
        }
        for (int dx = -1; dx <= 18; dx++) for (int dz = 14; dz <= 17; dz++) {
            b.set(hx + dx, g, hz + dz, mc("spruce_planks"));
            b.set(hx + dx, g + 4, hz + dz, mc("spruce_slab"));
        }
        for (int dx = -1; dx <= 18; dx += 4) for (int y = g + 1; y <= g + 3; y++) b.set(hx + dx, y, hz + 17, mc("birch_fence"));
        b.set(hx + 8, g + 1, hz + 13, mc("oak_door[half=lower,facing=south]"));
        b.set(hx + 8, g + 2, hz + 13, mc("oak_door[half=upper,facing=south]"));
        b.set(hx + 3, g + 1, hz + 16, mc("spruce_stairs[facing=north]"));
        b.set(hx + 4, g + 1, hz + 16, mc("spruce_stairs[facing=north]"));
        // the pasture with a pond, a trough and the windpump
        int px0 = x + 2, pz0 = z + 52, px1 = x + 100, pz1 = z + 84;
        for (int xx = px0; xx <= px1; xx++) for (int zz = pz0; zz <= pz1; zz++) if (xx == px0 || xx == px1 || zz == pz0 || zz == pz1) b.set(xx, g + 1, zz, mc("oak_fence"));
        b.set(px0 + 50, g + 1, pz0, mc("oak_fence_gate"));
        for (int dx = -5; dx <= 5; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx / 5.0, dz / 3.0) <= 1) b.set(x + 80 + dx, g, z + 72 + dz, mc("water"));
        for (int dx = 0; dx < 4; dx++) b.set(x + 30 + dx, g + 1, z + 60, mc("cauldron"));
        windpump(b, x + 60, z + 62, g);
        waterTank(b, x + 70, z + 38, g);
    }

    /** A farm windpump: a lattice tower with a fan of blades and a tail vane. */
    static void windpump(BuildQueue.Builder b, int x, int z, int g) {
        for (int y = g + 1; y <= g + 14; y++) {
            int s = Math.max(0, 2 - (y - g) / 6);
            for (int[] c : new int[][]{{-s, -s}, {s, -s}, {-s, s}, {s, s}}) b.set(x + c[0], y, z + c[1], mc("iron_bars"));
        }
        for (int y = g + 1; y <= g + 15; y++) b.set(x, y, z, mc("iron_chain"));
        // the wheel of blades facing south
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            for (double r = 1; r <= 3.6; r += 0.5) b.set(x + (int) Math.round(Math.cos(a) * r), g + 16 + (int) Math.round(Math.sin(a) * r), z + 1, mc("white_concrete"));
        }
        b.set(x, g + 16, z + 1, mc("iron_block"));
        b.set(x, g + 16, z, mc("iron_block"));
        for (int dz = -1; dz >= -4; dz--) b.set(x, g + 16, z + dz, mc("iron_bars"));
        for (int y = g + 15; y <= g + 18; y++) b.set(x, y, z - 5, mc("red_concrete"));
    }

    /** A wooden water tank on legs. */
    static void waterTank(BuildQueue.Builder b, int x, int z, int g) {
        for (int[] l : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) for (int y = g + 1; y <= g + 10; y++) b.set(x + l[0], y, z + l[1], mc("spruce_log"));
        for (int y = g + 11; y <= g + 17; y++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr <= 4.4 && (rr > 3.4 || y == g + 11)) b.set(x + dx, y, z + dz, (y - g) % 3 == 0 ? mc("iron_block") : mc("spruce_planks"));
        }
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (Math.hypot(dx, dz) <= 4.4) b.set(x + dx, g + 18, z + dz, mc("spruce_slab"));
        for (int y = g + 1; y <= g + 17; y++) b.set(x, y, z + 5, mc("ladder[facing=south]"));
        for (int y = g + 1; y <= g + 10; y++) b.set(x, y, z + 4, mc("spruce_planks"));
    }

    // ---------------------------------------------------------------- the ranch

    static void ranch(BuildQueue.Builder b, int x, int z, int g) {
        // the stable: a long low building of stalls
        int sx = x + 10, sz = z + 8;
        for (int y = g + 1; y <= g + 5; y++) for (int dx = 0; dx < 50; dx++) for (int dz = 0; dz < 12; dz++) {
            boolean edge = dx == 0 || dx == 49 || dz == 0 || dz == 11;
            if (edge) b.set(sx + dx, y, sz + dz, dz == 11 && dx % 6 >= 2 && dx % 6 <= 4 && y <= g + 3 ? (y == g + 1 ? mc("spruce_fence_gate[facing=south]") : CityBuilder.AIR) : mc("stripped_spruce_log[axis=y]"));
        }
        for (int dx = -1; dx <= 50; dx++) for (int dz = -1; dz <= 12; dz++) b.set(sx + dx, g + 6 + (dz < 6 ? dz / 2 : (11 - dz) / 2), sz + dz, mc("spruce_planks"));
        for (int dx = 6; dx < 49; dx += 6) for (int dz = 1; dz < 11; dz++) for (int y = g + 1; y <= g + 3; y++) b.set(sx + dx, y, sz + dz, mc("spruce_fence"));
        for (int dx = 2; dx < 49; dx += 6) b.set(sx + dx, g + 1, sz + 2, mc("hay_block"));
        // the paddock and a riding ring
        for (int xx = x + 6; xx <= x + 150; xx++) for (int zz = z + 26; zz <= z + 82; zz++) {
            boolean edge = xx == x + 6 || xx == x + 150 || zz == z + 26 || zz == z + 82;
            if (edge) b.set(xx, g + 1, zz, mc("dark_oak_fence"));
        }
        for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr <= 14.4) b.set(x + 110 + dx, g, z + 54 + dz, mc("coarse_dirt"));
            if (rr <= 14.4 && rr > 13.4) b.set(x + 110 + dx, g + 1, z + 54 + dz, mc("birch_fence"));
        }
        // jumps in the ring
        for (int k = 0; k < 3; k++) for (int dx = -2; dx <= 2; dx++) b.set(x + 104 + k * 6 + 0, g + 1, z + 50 + dx, mc("red_concrete"));
        // a pond with lily pads
        for (int dx = -9; dx <= 9; dx++) for (int dz = -6; dz <= 6; dz++) {
            double e = Math.hypot(dx / 9.0, dz / 6.0);
            if (e < 1) {
                b.set(x + 40 + dx, g, z + 60 + dz, mc("water"));
                b.set(x + 40 + dx, g - 1, z + 60 + dz, mc("water"));
                if ((dx * 7 + dz * 3) % 11 == 0) b.set(x + 40 + dx, g + 1, z + 60 + dz, mc("lily_pad"));
            } else if (e < 1.2) b.set(x + 40 + dx, g, z + 60 + dz, mc("sand"));
        }
        waterTank(b, x + 140, z + 12, g);
    }

    // ---------------------------------------------------------------- fields

    /** A field of crops in rows, a water channel every few rows, a scarecrow, a fence round it. */
    static void fields(BuildQueue.Builder b, int x, int z, int g, int kind) {
        String[] crops = {"wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]"};
        int w = 64, d = 80;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            if (edge) {
                b.set(x + dx, g + 1, z + dz, dz == 0 && dx >= 30 && dx <= 33 ? CityBuilder.AIR : mc("oak_fence"));
                continue;
            }
            if (dx % 9 == 4) {
                b.set(x + dx, g, z + dz, mc("water"));
                continue;
            }
            b.set(x + dx, g, z + dz, mc("farmland[moisture=7]"));
            String crop = crops[Math.floorMod(kind + (dx / 9), crops.length)];
            b.set(x + dx, g + 1, z + dz, mc(crop));
        }
        // a scarecrow in the middle
        int cx = x + w / 2 + 2, cz = z + d / 2;
        b.set(cx, g, cz, mc("dirt"));
        b.set(cx, g + 1, cz, mc("oak_fence"));
        b.set(cx, g + 2, cz, mc("hay_block"));
        b.set(cx - 1, g + 2, cz, mc("oak_fence"));
        b.set(cx + 1, g + 2, cz, mc("oak_fence"));
        b.set(cx, g + 3, cz, mc("carved_pumpkin[facing=south]"));
        // hay bales stacked by the gate
        for (int k = 0; k < 5; k++) b.set(x + 26 + k, g + 1, z - 2, mc("hay_block"));
        b.set(x + 28, g + 2, z - 2, mc("hay_block"));
    }

    // ---------------------------------------------------------------- energy

    /** Rows of tilted panels (daylight sensors on steel frames) with inverter boxes, fenced in. */
    static void solarFarm(BuildQueue.Builder b, int x, int z, int g) {
        int w = 156, d = 172;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("gravel"));
            if (edge) {
                b.set(x + dx, g + 1, z + dz, dz == 0 && dx >= 70 && dx <= 74 ? CityBuilder.AIR : mc("iron_bars"));
                b.set(x + dx, g + 2, z + dz, dz == 0 && dx >= 70 && dx <= 74 ? CityBuilder.AIR : mc("iron_bars"));
            }
        }
        for (int row = 0; row < 15; row++) {
            int rz = z + 8 + row * 11;
            if (rz + 4 > z + d - 4) break;
            for (int dx = 6; dx < w - 6; dx++) {
                if ((dx - 6) % 37 >= 34) continue; // gaps to walk through
                // the panel: three rows of sensors stepping up toward the north (facing the sun in the south)
                for (int k = 0; k < 3; k++) {
                    b.set(x + dx, g + 1 + k, rz + k, mc("daylight_detector"));
                    b.set(x + dx, g + k, rz + k, k == 0 ? mc("gravel") : mc("light_blue_stained_glass"));
                }
                if (dx % 6 == 0) for (int y = g + 1; y <= g + 2; y++) b.set(x + dx, y, rz + 2, mc("iron_bars"));
            }
            for (int k = 0; k < 4; k++) {
                int ix = x + 40 + k * 37, iz = rz + 6;
                b.set(ix, g + 1, iz, mc("light_gray_concrete"));
                b.set(ix + 1, g + 1, iz, mc("light_gray_concrete"));
                b.set(ix, g + 2, iz, mc("lime_concrete"));
            }
        }
        Districts.sign(b, "SOLAR", x + 72, g + 9, z - 1, Direction.NORTH, 1, mc("white_concrete"));
        for (int dx = 58; dx <= 86; dx++) for (int y = g + 3; y <= g + 10; y++) b.set(x + dx, y, z, mc("blue_concrete"));
    }

    /** Wind turbines: tall white towers, a nacelle, three long blades. */
    static void windFarm(BuildQueue.Builder b, int x, int z, int g) {
        int[][] at = {{20, 20}, {80, 20}, {20, 100}, {80, 100}, {20, 180}, {80, 180}, {50, 260}};
        int n = 0;
        for (int[] a : at) {
            int tx = x + a[0], tz = z + a[1];
            for (int y = g + 1; y <= g + 46; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if (y < g + 30 || (dx == 0 || dz == 0)) b.set(tx + dx, y, tz + dz, mc("white_concrete"));
            for (int dz = -2; dz <= 3; dz++) for (int dx = -1; dx <= 1; dx++) for (int y = g + 46; y <= g + 48; y++) b.set(tx + dx, y, tz + dz, mc("white_concrete"));
            b.set(tx, g + 47, tz + 4, mc("light_gray_concrete"));
            // three blades in a plane facing south, each turbine turned a bit differently
            double turn = n++ * 0.7;
            for (int k = 0; k < 3; k++) {
                double a0 = turn + k * Math.PI * 2 / 3;
                for (double r = 1; r <= 20; r += 0.5) {
                    int bx = tx + (int) Math.round(Math.cos(a0) * r), by = g + 47 + (int) Math.round(Math.sin(a0) * r);
                    b.set(bx, by, tz + 4, mc(r > 17 ? "red_concrete" : "white_concrete"));
                }
            }
            b.set(tx, g + 48, tz, mc("redstone_lamp"));
        }
        waterTank(b, x + 110, z + 250, g);
    }

    // ---------------------------------------------------------------- Harvest Hollow

    /** The farm town along the south road: shops on one side, the civic buildings and church across the road. */
    static void town(BuildQueue.Builder b, int x, int z, int g) {
        // the welcome sign
        for (int y = g + 1; y <= g + 3; y++) {
            b.set(x + 4, y, z + 2, mc("dark_oak_log"));
            b.set(x + 30, y, z + 2, mc("dark_oak_log"));
        }
        for (int xx = x + 4; xx <= x + 30; xx++) for (int y = g + 4; y <= g + 9; y++) b.set(xx, y, z + 2, mc("spruce_planks"));
        Districts.sign(b, "HARVEST", x + 17, g + 8, z + 1, Direction.NORTH, 1, mc("yellow_concrete"));
        // shops along the road (their fronts face north, to the road)
        String[][] shops = {{"STORE", "green"}, {"DINER", "red"}, {"FEED", "brown"}, {"BANK", "gray"}, {"BAKERY", "pink"}};
        for (int k = 0; k < shops.length; k++) {
            int sx = x + 20 + k * 26;
            shop(b, sx, z + 6, g, shops[k][0], shops[k][1]);
        }
        // the civic row: the sheriff's office, the clinic and the fire station, and the church
        civic(b, x + 180, z + 6, g, "SHERIFF", "brown", "light_blue");
        civic(b, x + 212, z + 6, g, "CLINIC", "white", "red");
        fireHouse(b, x + 248, z + 6, g);
        church(b, x + 290, z + 4, g);
        // the grain elevator past the town, tall and grey, with the rail line beside it
        int ex = x + 360, ez = z + 8;
        for (int y = g + 1; y <= g + 40; y++) for (int dx = 0; dx < 12; dx++) for (int dz = 0; dz < 10; dz++) {
            boolean edge = dx == 0 || dx == 11 || dz == 0 || dz == 9;
            if (edge || y == g + 40) b.set(ex + dx, y, ez + dz, y > g + 32 ? mc("light_gray_concrete") : mc("smooth_stone"));
        }
        for (int dx = 2; dx <= 9; dx++) for (int y = g + 44; y <= g + 48; y++) b.set(ex + dx, y, ez + 5, y == g + 48 ? mc("light_gray_concrete") : mc("smooth_stone"));
        Districts.sign(b, "GRAIN", ex + 6, g + 37, ez - 1, Direction.NORTH, 1, mc("red_concrete"));
        for (int xx = x; xx < x + W; xx++) {
            b.set(xx, g, z + 78, mc("gravel"));
            b.set(xx, g + 1, z + 78, mc("rail[shape=east_west]"));
        }
        // the gas station by the crossroads
        int gx = x + 420, gz = z + 12;
        for (int dx = 0; dx < 30; dx++) for (int dz = 0; dz < 24; dz++) b.set(gx + dx, g, gz + dz, mc("gray_concrete"));
        for (int dx = 2; dx < 28; dx++) for (int dz = 2; dz < 14; dz++) b.set(gx + dx, g + 6, gz + dz, dz == 2 || dz == 13 ? mc("orange_concrete") : mc("white_concrete"));
        for (int[] c : new int[][]{{3, 3}, {26, 3}, {3, 12}, {26, 12}}) for (int y = g + 1; y <= g + 5; y++) b.set(gx + c[0], y, gz + c[1], mc("white_concrete"));
        for (int dx = 9; dx <= 20; dx += 11) {
            b.set(gx + dx, g + 1, gz + 8, mc("iron_block"));
            b.set(gx + dx, g + 2, gz + 8, mc("orange_concrete"));
        }
    }

    private static void shop(BuildQueue.Builder b, int x, int z, int g, String name, String colour) {
        for (int y = g + 1; y <= g + 7; y++) for (int dx = 0; dx < 22; dx++) for (int dz = 0; dz < 16; dz++) {
            boolean edge = dx == 0 || dx == 21 || dz == 0 || dz == 15;
            if (!edge) continue;
            boolean window = dz == 0 && y <= g + 4 && y >= g + 2 && dx > 1 && dx < 20 && (dx < 9 || dx > 12);
            boolean door = dz == 0 && dx >= 10 && dx <= 11 && y <= g + 3;
            b.set(x + dx, y, z + dz, door ? CityBuilder.AIR : window ? mc("glass") : mc(colour.equals("pink") ? "pink_terracotta" : "bricks"));
        }
        for (int dx = 0; dx < 22; dx++) for (int dz = 0; dz < 16; dz++) {
            b.set(x + dx, g + 8, z + dz, mc("dark_oak_planks"));
            if (dx > 0 && dx < 21 && dz > 0 && dz < 15) b.set(x + dx, g, z + dz, mc("oak_planks"));
        }
        // a striped awning and the name above it
        for (int dx = 0; dx < 22; dx++) {
            b.set(x + dx, g + 5, z - 1, (dx & 1) == 0 ? mc(colour + "_wool") : mc("white_wool"));
            b.set(x + dx, g + 5, z - 2, (dx & 1) == 0 ? mc(colour + "_wool") : mc("white_wool"));
        }
        for (int dx = 0; dx < 22; dx++) for (int y = g + 6; y <= g + 12; y++) b.set(x + dx, y, z, mc("white_concrete"));
        Districts.sign(b, name, x + 11, g + 11, z - 1, Direction.NORTH, 1, mc(colour + "_concrete"));
        // shelves and a counter
        for (int dx = 2; dx < 20; dx += 4) for (int dz = 5; dz < 13; dz++) b.set(x + dx, g + 1, z + dz, mc("barrel"));
        for (int dx = 14; dx < 20; dx++) b.set(x + dx, g + 1, z + 3, mc("spruce_planks"));
        b.set(x + 6, g + 7, z + 8, mc("lantern[hanging=true]"));
        b.set(x + 15, g + 7, z + 8, mc("lantern[hanging=true]"));
    }

    private static void civic(BuildQueue.Builder b, int x, int z, int g, String name, String wall, String trim) {
        String w = wall.equals("white") ? "white_concrete" : wall.equals("brown") ? "brown_terracotta" : wall + "_concrete";
        for (int y = g + 1; y <= g + 8; y++) for (int dx = 0; dx < 28; dx++) for (int dz = 0; dz < 20; dz++) {
            boolean edge = dx == 0 || dx == 27 || dz == 0 || dz == 19;
            if (!edge) continue;
            boolean window = (y == g + 3 || y == g + 4 || y == g + 7) && dx % 4 == 2;
            boolean door = dz == 0 && dx >= 13 && dx <= 14 && y <= g + 3;
            b.set(x + dx, y, z + dz, door ? CityBuilder.AIR : window ? mc("glass") : y == g + 8 ? mc(trim + "_concrete") : mc(w));
        }
        for (int dx = 0; dx < 28; dx++) for (int dz = 0; dz < 20; dz++) {
            b.set(x + dx, g + 9, z + dz, mc("gray_concrete"));
            if (dx > 0 && dx < 27 && dz > 0 && dz < 19) {
                b.set(x + dx, g, z + dz, mc("polished_andesite"));
                b.set(x + dx, g + 5, z + dz, mc("polished_andesite"));
            }
        }
        for (int s = 0; s < 4; s++) b.set(x + 22 + s, g + 1 + s, z + 15, mc("stone_brick_stairs[facing=east]"));
        for (int dx = 22; dx <= 25; dx++) b.set(x + dx, g + 5, z + 15, CityBuilder.AIR);
        Districts.sign(b, name, x + 14, g + 13, z - 1, Direction.NORTH, 1, mc(trim + "_concrete"));
        for (int dx = 0; dx < 28; dx++) for (int y = g + 10; y <= g + 14; y++) b.set(x + dx, y, z, mc("white_concrete"));
        if (name.equals("CLINIC")) for (int d = -2; d <= 2; d++) {
            b.set(x + 4 + d, g + 12, z - 1, mc("red_concrete"));
            b.set(x + 4, g + 12 + d, z - 1, mc("red_concrete"));
        }
        for (int dx = 4; dx < 26; dx += 6) b.set(x + dx, g + 4, z + 10, mc("sea_lantern"));
    }

    private static void fireHouse(BuildQueue.Builder b, int x, int z, int g) {
        for (int y = g + 1; y <= g + 9; y++) for (int dx = 0; dx < 34; dx++) for (int dz = 0; dz < 22; dz++) {
            boolean edge = dx == 0 || dx == 33 || dz == 0 || dz == 21;
            if (!edge) continue;
            boolean bay = dz == 0 && y <= g + 6 && ((dx >= 3 && dx <= 10) || (dx >= 13 && dx <= 20) || (dx >= 23 && dx <= 30));
            b.set(x + dx, y, z + dz, bay ? CityBuilder.AIR : y == g + 7 ? mc("white_concrete") : mc("red_terracotta"));
        }
        for (int dx = 0; dx < 34; dx++) for (int dz = 0; dz < 22; dz++) {
            b.set(x + dx, g + 10, z + dz, mc("gray_concrete"));
            if (dx > 0 && dx < 33 && dz > 0 && dz < 21) b.set(x + dx, g, z + dz, mc("polished_andesite"));
        }
        for (int dx = 0; dx < 34; dx++) for (int y = g + 11; y <= g + 15; y++) b.set(x + dx, y, z, mc("red_concrete"));
        Districts.sign(b, "FIRE", x + 17, g + 14, z - 1, Direction.NORTH, 1, mc("white_concrete"));
        for (int y = g + 1; y <= g + 20; y++) Districts.walls(b, x + 34, y, z + 14, x + 38, y, z + 18, (y - g) % 5 == 3 ? mc("glass") : mc("red_terracotta"));
        b.set(x + 36, g + 21, z + 16, mc("bell"));
        for (int dx = 34; dx <= 38; dx++) for (int dz = 14; dz <= 18; dz++) if (b.get(x + dx, g + 21, z + dz) == null) b.set(x + dx, g + 21, z + dz, mc("red_concrete"));
    }

    private static void church(BuildQueue.Builder b, int x, int z, int g) {
        for (int y = g + 1; y <= g + 10; y++) for (int dx = 0; dx < 18; dx++) for (int dz = 0; dz < 30; dz++) {
            boolean edge = dx == 0 || dx == 17 || dz == 0 || dz == 29;
            if (!edge) continue;
            boolean window = (dx == 0 || dx == 17) && dz % 5 == 2 && y >= g + 3 && y <= g + 7;
            boolean door = dz == 0 && dx >= 8 && dx <= 9 && y <= g + 3;
            b.set(x + dx, y, z + dz, door ? CityBuilder.AIR : window ? mc("yellow_stained_glass_pane") : mc("white_concrete"));
        }
        for (int k = 0; k <= 9; k++) for (int dz = -1; dz <= 30; dz++) {
            b.set(x + k, g + 11 + k, z + dz, mc("gray_concrete"));
            b.set(x + 17 - k, g + 11 + k, z + dz, mc("gray_concrete"));
        }
        for (int k = 0; k <= 8; k++) for (int dx = k; dx <= 17 - k; dx++) {
            b.set(x + dx, g + 11 + k, z, mc("white_concrete"));
            b.set(x + dx, g + 11 + k, z + 29, mc("white_concrete"));
        }
        // the steeple at the front
        for (int y = g + 11; y <= g + 26; y++) Districts.walls(b, x + 6, y, z - 4, x + 11, y, z + 1, mc("white_concrete"));
        for (int k = 0; k < 6; k++) for (int dx = 6 + k / 2; dx <= 11 - k / 2; dx++) for (int dz = -4 + k / 2; dz <= 1 - k / 2; dz++) b.set(x + dx, g + 27 + k, z + dz, mc("gray_concrete"));
        b.set(x + 8, g + 22, z - 2, mc("bell[attachment=ceiling]"));
        for (int y = g + 33; y <= g + 36; y++) b.set(x + 8, y, z - 2, mc("gold_block"));
        for (int dz = 4; dz < 26; dz += 2) for (int dx = 2; dx < 16; dx++) if (dx != 8 && dx != 9) b.set(x + dx, g + 1, z + dz, mc("oak_stairs[facing=south]"));
        for (int dx = 0; dx < 18; dx++) for (int dz = 0; dz < 30; dz++) if (dx > 0 && dx < 17 && dz > 0 && dz < 29) b.set(x + dx, g, z + dz, mc("oak_planks"));
    }

    // ---------------------------------------------------------------- animals and machines

    private static void life(ServerLevel level, int x0, int z0, int g) {
        Random r = new Random(x0 * 7L + z0);
        animals = 0;
        Object[][] herds = {{EntityTypes.COW, 8, 30, 60, 60, 20}, {EntityTypes.SHEEP, 6, 60, 60, 30, 20}, {EntityTypes.PIG, 4, 12, 62, 14, 10},
            {EntityTypes.CHICKEN, 6, 84, 40, 10, 8}, {EntityTypes.HORSE, 5, 190, 40, 120, 40}};
        for (Object[] h : herds) {
            @SuppressWarnings("unchecked")
            EntityType<? extends net.minecraft.world.entity.Mob> type = (EntityType<? extends net.minecraft.world.entity.Mob>) h[0];
            for (int i = 0; i < (int) h[1]; i++) {
                var m = type.create(level, EntitySpawnReason.STRUCTURE);
                if (m == null) continue;
                m.snapTo(x0 + (int) h[2] + r.nextInt((int) h[4]) + 0.5, g + 1, z0 + (int) h[3] + r.nextInt((int) h[5]) + 0.5, r.nextFloat() * 360, 0);
                m.setPersistenceRequired();
                if (level.addFreshEntity(m)) animals++;
            }
        }
        tractors = 0;
        int[][] at = {{40, 196}, {112, 196}, {40, 287}, {60, 57}};
        for (int[] t : at) {
            CarEntity c = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR, level);
            c.snapTo(x0 + t[0] + 0.5, g + 1, z0 + t[1] + 0.5, r.nextInt(4) * 90, 0);
            c.setColor(r.nextBoolean() ? DyeColor.GREEN : DyeColor.RED);
            if (level.addFreshEntity(c)) tractors++;
        }
        // a pickup-ish car by the farmhouse, a police car at the sheriff's, a white van at the clinic, a red van at the fire house
        put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, x0 + 110.5, g + 1, z0 + 26.5, 90, DyeColor.BROWN);
        CarEntity cop = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
        cop.snapTo(x0 + 194.5, g + 1, z0 + 312 + 30.5, 0, 0);
        cop.setColor(DyeColor.WHITE);
        cop.setPolice(true);
        level.addFreshEntity(cop);
        put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, x0 + 226.5, g + 1, z0 + 312 + 30.5, 0, DyeColor.WHITE);
        put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, x0 + 255.5, g + 1, z0 + 312 + 10.5, 0, DyeColor.RED);
    }

    private static void put(ServerLevel level, EntityType<CarEntity> type, double x, double y, double z, float yaw, DyeColor c) {
        CarEntity car = new CarEntity(type, level);
        car.snapTo(x, y, z, yaw, 0);
        car.setColor(c);
        level.addFreshEntity(car);
    }
}
