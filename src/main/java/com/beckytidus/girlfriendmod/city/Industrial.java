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
 * The industrial park: a grid of wide truck streets with traffic lights, and on its blocks two big warehouses with
 * loading docks (semis backed up to them, racks of goods inside), the container yard with its gantry cranes, the
 * factory with three smoking chimneys, the tank farm and its rail spur, the police station, the fire station, the
 * water tower and the power substation, the hospital, and the truck stop with its diner.
 *
 * <p>From the corner (x east, z south): streets 14 wide along x = 7, 132, 257, 372 and z = 7, 112, 217, 312; the blocks
 * between them start at x 15, 140, 265 and z 15, 120, 225.
 */
public final class Industrial {
    public static final int W = 380, D = 320;
    static final int[] SX = {7, 132, 257, 372}, SZ = {7, 112, 217, 312};
    static final int[] BX = {15, 140, 265}, BZ = {15, 120, 225};
    public static BlockPos lastOrigin;
    public static int lastGround, parked;

    private Industrial() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    public static StreetTraffic.Net net(BlockPos o) {
        List<StreetTraffic.Line> lines = new ArrayList<>();
        for (int z : SZ) lines.add(new StreetTraffic.Line(true, o.getZ() + z, o.getX(), o.getX() + W - 1));
        for (int x : SX) lines.add(new StreetTraffic.Line(false, o.getX() + x, o.getZ(), o.getZ() + D - 1));
        return new StreetTraffic.Net("industrial", lines, 3, 6, o.getY(), true);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("gray_concrete"));
        steps.add(b -> streets(b, x0, z0, g));
        steps.add(b -> warehouse(b, x0 + BX[0] + 2, z0 + BZ[0] + 25, 104, 62, g, "WAREHOUSE"));
        steps.add(b -> containerYard(b, x0 + BX[1], z0 + BZ[0], g));
        steps.add(b -> factory(b, x0 + BX[2], z0 + BZ[0], g));
        steps.add(b -> tankFarm(b, x0 + BX[0], z0 + BZ[1], g));
        steps.add(b -> Downtown.police(b, x0 + BX[1] + 20, z0 + BZ[1] + 10, g));
        steps.add(b -> Downtown.fireStation(b, x0 + BX[2] + 16, z0 + BZ[1] + 12, g));
        steps.add(b -> waterAndPower(b, x0 + BX[0], z0 + BZ[2], g));
        steps.add(b -> Downtown.hospital(b, x0 + BX[1] + 20, z0 + BZ[2] + 6, g));
        steps.add(b -> truckStop(b, x0 + BX[2], z0 + BZ[2], g));
        steps.add(b -> StreetTraffic.hardware(b, net(new BlockPos(x0, g, z0))));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            parked = vehicles(level, x0, z0, g);
            BlockPos spawn = new BlockPos(x0 + SX[1] + 3, g + 1, z0 + 60);
            Districts.save(level, "industrial", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void streets(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 14;
        st.edge = mc("smooth_stone");
        for (int z : SZ) Roads.lay(b, Roads.line(x0, z0 + z, x0 + W - 1, z0 + z, d -> g), 12, st);
        for (int x : SX) Roads.lay(b, Roads.line(x0 + x, z0, x0 + x, z0 + D - 1, d -> g), 12, st);
        // the way in: a billboard in the warehouse yard, facing the street
        for (int y = g + 1; y <= g + 10; y++) for (int x : new int[]{x0 + 30, x0 + 76}) b.set(x, y, z0 + 17, mc("gray_concrete"));
        for (int x = x0 + 26; x <= x0 + 80; x++) for (int y = g + 4; y <= g + 10; y++) b.set(x, y, z0 + 16, mc("black_concrete"));
        Districts.sign(b, "INDUSTRIAL", x0 + 53, g + 9, z0 + 15, Direction.NORTH, 1, mc("yellow_concrete"));
    }

    // ---------------------------------------------------------------- warehouses

    /** A big shed: ribbed walls, skylights, loading docks along the north side (the street), racks of goods inside. */
    static void warehouse(BuildQueue.Builder b, int x, int z, int w, int d, int g, String name) {
        int h = 13, x1 = x + w - 1, z1 = z + d - 1;
        for (int xx = x; xx <= x1; xx++) for (int zz = z; zz <= z1; zz++) {
            b.set(xx, g, zz, mc("smooth_stone"));
            boolean sky = (xx - x) % 10 >= 4 && (xx - x) % 10 <= 5 && zz > z + 3 && zz < z1 - 3;
            b.set(xx, g + h, zz, sky ? mc("glass") : mc("light_gray_concrete"));
        }
        for (int y = g + 1; y < g + h; y++) {
            for (int xx = x; xx <= x1; xx++) {
                BlockState rib = (xx - x) % 4 == 0 ? mc("gray_concrete") : mc("light_gray_concrete");
                b.set(xx, y, z, rib);
                b.set(xx, y, z1, rib);
            }
            for (int zz = z; zz <= z1; zz++) {
                BlockState rib = (zz - z) % 4 == 0 ? mc("gray_concrete") : mc("light_gray_concrete");
                b.set(x, y, zz, rib);
                b.set(x1, y, zz, rib);
            }
        }
        // a blue band along the top, and the name
        for (int xx = x; xx <= x1; xx++) {
            b.set(xx, g + h - 1, z, mc("blue_concrete"));
            b.set(xx, g + h - 2, z, mc("blue_concrete"));
        }
        Districts.sign(b, name, x + w / 2, g + h - 3, z - 1, Direction.NORTH, 1, mc("blue_concrete"));
        // the docks: a raised apron along the front, roll-up doors every 10 with striped bumpers
        for (int k = 0; k < w / 10; k++) {
            int dx = x + 4 + k * 10;
            for (int xx = dx; xx < dx + 5; xx++) {
                for (int y = g + 1; y <= g + 5; y++) b.set(xx, y, z, CityBuilder.AIR);
                b.set(xx, g + 6, z, mc("yellow_concrete"));
                b.set(xx, g + 1, z - 1, (xx & 1) == 0 ? mc("yellow_concrete") : mc("black_concrete"));
            }
            b.set(dx - 1, g + 2, z - 1, mc("black_wool"));
            b.set(dx + 5, g + 2, z - 1, mc("black_wool"));
            b.set(dx + 2, g + 6, z - 1, mc("sea_lantern"));
        }
        // racks: rows of uprights and shelves with goods on three levels
        Random r = new Random(x * 31L + z);
        String[] goods = {"barrel", "chest", "hay_block", "oak_planks", "spruce_planks", "white_wool", "brown_wool", "dried_kelp_block", "bookshelf", "target"};
        for (int row = z + 8; row < z1 - 3; row += 6) {
            for (int xx = x + 4; xx < x1 - 3; xx++) {
                if ((xx - x) % 22 >= 19) continue; // aisles across
                boolean upright = (xx - x) % 4 == 0;
                for (int dz = 0; dz < 2; dz++) {
                    for (int lvl = 0; lvl < 3; lvl++) {
                        int y = g + 1 + lvl * 3;
                        b.set(xx, y + 2, row + dz, upright ? mc("orange_concrete") : mc("spruce_slab[type=top]"));
                        if (upright) {
                            b.set(xx, y, row + dz, mc("orange_concrete"));
                            b.set(xx, y + 1, row + dz, mc("orange_concrete"));
                        } else if (r.nextInt(5) > 0) b.set(xx, y, row + dz, mc(goods[r.nextInt(goods.length)]));
                    }
                }
            }
        }
        for (int xx = x + 6; xx < x1; xx += 10) for (int zz = z + 6; zz < z1; zz += 10) b.set(xx, g + h - 1, zz, mc("sea_lantern"));
        // the office in a corner, with windows
        for (int y = g + 1; y <= g + 4; y++) for (int xx = x1 - 12; xx < x1; xx++) b.set(xx, y, z1 - 8, y == g + 3 ? mc("glass") : mc("white_concrete"));
        for (int y = g + 1; y <= g + 4; y++) for (int zz = z1 - 8; zz < z1; zz++) b.set(x1 - 12, y, zz, y == g + 3 ? mc("glass") : mc("white_concrete"));
        b.set(x1 - 12, g + 1, z1 - 4, CityBuilder.AIR);
        b.set(x1 - 12, g + 2, z1 - 4, CityBuilder.AIR);
        for (int xx = x1 - 11; xx < x1; xx++) for (int zz = z1 - 7; zz < z1; zz++) b.set(xx, g + 5, zz, mc("white_concrete"));
        for (int xx = x1 - 10; xx < x1 - 1; xx += 3) b.set(xx, g + 1, z1 - 2, mc("spruce_slab[type=top]"));
    }

    // ---------------------------------------------------------------- the container yard

    private static final String[] BOX = {"red", "blue", "green", "orange", "gray", "white", "cyan", "brown", "light_blue", "yellow"};

    static void containerYard(BuildQueue.Builder b, int x, int z, int g) {
        Random r = new Random(x * 7L + z * 3L);
        for (int xx = x; xx < x + 110; xx++) for (int zz = z; zz < z + 90; zz++) b.set(xx, g, zz, (xx - x) % 9 == 0 || (zz - z) % 14 == 0 ? mc("yellow_concrete") : mc("gray_concrete"));
        // rows of boxes, stacked one to four high: each 7 long, 3 wide, 3 tall, with doors on the end
        for (int row = 0; row < 5; row++) {
            int rz = z + 4 + row * 17;
            for (int col = 0; col < 12; col++) {
                int cx = x + 4 + col * 8;
                int high = 1 + r.nextInt(4);
                for (int k = 0; k < high; k++) {
                    String c = BOX[r.nextInt(BOX.length)];
                    container(b, cx, g + 1 + k * 3, rz, c);
                    container(b, cx, g + 1 + (high - 1 - k) * 3, rz + 4, BOX[r.nextInt(BOX.length)]);
                }
            }
        }
        // two gantry cranes straddling rows, with a hook hanging
        for (int k = 0; k < 2; k++) {
            int gx = x + 20 + k * 52, gz0 = z + 1, gz1 = z + 88;
            for (int y = g + 1; y <= g + 18; y++) for (int dx = 0; dx < 2; dx++) {
                b.set(gx + dx, y, gz0, mc("yellow_concrete"));
                b.set(gx + dx, y, gz1, mc("yellow_concrete"));
                b.set(gx + 14 + dx, y, gz0, mc("yellow_concrete"));
                b.set(gx + 14 + dx, y, gz1, mc("yellow_concrete"));
            }
            for (int zz = gz0; zz <= gz1; zz++) for (int dx = 0; dx <= 15; dx += 15) {
                b.set(gx + dx, g + 19, zz, mc("yellow_concrete"));
                b.set(gx + dx, g + 20, zz, (zz & 3) == 0 ? mc("yellow_concrete") : mc("iron_bars"));
            }
            for (int dx = 0; dx <= 15; dx++) for (int zz : new int[]{gz0, gz1, (gz0 + gz1) / 2}) b.set(gx + dx, g + 19, zz, mc("yellow_concrete"));
            int tz = z + 30 + k * 17;
            for (int dx = 1; dx <= 14; dx++) for (int dz = 0; dz < 3; dz++) b.set(gx + dx, g + 20, tz + dz, mc("orange_concrete"));
            for (int y = g + 13; y < g + 20; y++) b.set(gx + 7, y, tz + 1, mc("iron_chain"));
            container(b, gx + 4, g + 10, tz, BOX[k * 3]);
            for (int dx = 4; dx < 11; dx++) b.set(gx + dx, g + 13, tz + 1, mc("iron_chain"));
        }
    }

    private static void container(BuildQueue.Builder b, int x, int y, int z, String colour) {
        for (int dx = 0; dx < 7; dx++) for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++) {
            boolean shell = dx == 0 || dx == 6 || dy == 0 || dy == 2 || dz == 0 || dz == 2;
            if (!shell) continue;
            BlockState s = dx == 6 ? mc("iron_block") : (dz == 0 || dz == 2) && (dx & 1) == 1 ? mc(colour + "_terracotta") : mc(colour + "_concrete");
            b.set(x + dx, y + dy, z + dz, s);
        }
    }

    // ---------------------------------------------------------------- the factory

    static void factory(BuildQueue.Builder b, int x, int z, int g) {
        int x1 = x + 96, z1 = z + 60;
        for (int xx = x; xx <= x1; xx++) for (int zz = z; zz <= z1; zz++) b.set(xx, g, zz, mc("polished_andesite"));
        int hx0 = x + 4, hx1 = x + 74, hz0 = z + 4, hz1 = z + 50, h = 14;
        for (int y = g + 1; y <= g + h; y++) {
            boolean win = (y - g) % 5 == 3 || (y - g) % 5 == 4;
            for (int xx = hx0; xx <= hx1; xx++) {
                b.set(xx, y, hz0, win && (xx - hx0) % 4 != 0 ? mc("glass_pane") : mc("bricks"));
                b.set(xx, y, hz1, win && (xx - hx0) % 4 != 0 ? mc("glass_pane") : mc("bricks"));
            }
            for (int zz = hz0; zz <= hz1; zz++) {
                b.set(hx0, y, zz, mc("bricks"));
                b.set(hx1, y, zz, mc("bricks"));
            }
        }
        // a sawtooth roof: rows of sloped glass and dark steps
        for (int zz = hz0; zz <= hz1; zz++) {
            int k = (zz - hz0) % 6;
            for (int xx = hx0; xx <= hx1; xx++) {
                for (int y = g + h + 1; y <= g + h + k; y++) if (y == g + h + k) b.set(xx, y, zz, k == 5 ? mc("glass") : mc("dark_prismarine"));
                b.set(xx, g + h, zz, mc("gray_concrete"));
            }
        }
        // inside: machines (furnaces, blast furnaces, anvils) in rows, a conveyor, hanging lamps
        for (int xx = hx0 + 4; xx < hx1 - 2; xx += 6) for (int zz = hz0 + 6; zz < hz1 - 4; zz += 10) {
            b.set(xx, g + 1, zz, mc("blast_furnace"));
            b.set(xx + 1, g + 1, zz, mc("furnace"));
            b.set(xx, g + 2, zz, mc("iron_block"));
            b.set(xx + 1, g + 2, zz, mc("hopper"));
            b.set(xx + 2, g + 1, zz, mc("anvil"));
        }
        for (int xx = hx0 + 2; xx < hx1 - 1; xx++) b.set(xx, g + 1, (hz0 + hz1) / 2, mc("black_carpet"));
        for (int xx = hx0 + 5; xx < hx1; xx += 8) for (int zz = hz0 + 5; zz < hz1; zz += 8) b.set(xx, g + h - 1, zz, mc("lantern[hanging=true]"));
        for (int xx = hx0 + 20; xx <= hx0 + 26; xx++) for (int y = g + 1; y <= g + 6; y++) b.set(xx, y, hz0, CityBuilder.AIR);
        Districts.sign(b, "FACTORY", (hx0 + hx1) / 2, g + 12, hz0 - 1, Direction.NORTH, 1, mc("white_concrete"));
        // three chimneys with smoke, banded red and white at the top
        for (int k = 0; k < 3; k++) {
            int cx = hx1 + 10, cz = hz0 + 6 + k * 16;
            for (int y = g + 1; y <= g + 46; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 3) continue;
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2 || Math.abs(dx) + Math.abs(dz) == 3;
                if (wall) b.set(cx + dx, y, cz + dz, y > g + 36 ? ((y - g) / 3 % 2 == 0 ? mc("red_concrete") : mc("white_concrete")) : mc("bricks"));
            }
            b.set(cx, g + 45, cz, mc("hay_block"));
            b.set(cx, g + 46, cz, mc("campfire[lit=true,signal_fire=true]"));
        }
        // silos and pipes to the hall
        for (int k = 0; k < 2; k++) {
            int sx = hx1 + 20, sz = hz0 + 44 + k * 0;
            for (int y = g + 1; y <= g + 20; y++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                double rr = Math.hypot(dx, dz);
                if (rr <= 3.4 && rr > 2.4) b.set(sx + dx - k * 9, y, sz + dz, mc("iron_block"));
            }
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) b.set(sx + dx - k * 9, g + 21, sz + dz, mc("iron_block"));
        }
        for (int xx = hx1 + 1; xx <= hx1 + 12; xx++) b.set(xx, g + 10, hz0 + 40, mc("polished_andesite_wall"));
    }

    // ---------------------------------------------------------------- tanks and the railway

    static void tankFarm(BuildQueue.Builder b, int x, int z, int g) {
        for (int xx = x; xx < x + 110; xx++) for (int zz = z; zz < z + 90; zz++) b.set(xx, g, zz, mc("gravel"));
        int[][] at = {{20, 22}, {50, 22}, {20, 60}, {50, 60}};
        for (int[] t : at) {
            int cx = x + t[0], cz = z + t[1];
            // the bund wall round it
            for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) if (Math.abs(dx) == 12 || Math.abs(dz) == 12) b.set(cx + dx, g + 1, cz + dz, mc("stone_brick_wall"));
            for (int y = g + 1; y <= g + 12; y++) for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
                double rr = Math.hypot(dx, dz);
                if (rr <= 9.4 && rr > 8.4) b.set(cx + dx, y, cz + dz, (y - g) == 6 ? mc("red_concrete") : mc("white_concrete"));
            }
            for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
                double rr = Math.hypot(dx, dz);
                if (rr <= 9.4) b.set(cx + dx, g + 13 + (rr < 4 ? 1 : 0), cz + dz, mc("light_gray_concrete"));
            }
            // a ladder up the side with a cage
            for (int y = g + 1; y <= g + 13; y++) b.set(cx, y, cz + 10, mc("ladder[facing=south]"));
            for (int y = g + 1; y <= g + 13; y++) b.set(cx, y, cz + 9, mc("white_concrete"));
        }
        // pipes between the tanks
        for (int xx = x + 30; xx <= x + 40; xx++) for (int zz : new int[]{z + 22, z + 60}) b.set(xx, g + 3, zz, mc("polished_andesite_wall"));
        // the rail spur: a track along the east side with freight wagons
        for (int zz = z; zz < z + 90; zz++) {
            for (int xx = x + 80; xx <= x + 82; xx++) b.set(xx, g, zz, mc("gravel"));
            b.set(x + 81, g + 1, zz, mc("rail[shape=north_south]"));
        }
        for (int k = 0; k < 4; k++) for (int dz = 0; dz < 6; dz++) for (int y = g + 2; y <= g + 4; y++) {
            int zz = z + 10 + k * 9 + dz;
            for (int xx = x + 80; xx <= x + 82; xx++) b.set(xx, y, zz, mc(k % 2 == 0 ? "brown_terracotta" : "black_concrete"));
        }
        for (int k = 0; k < 4; k++) b.set(x + 81, g + 5, z + 12 + k * 9, mc("iron_trapdoor[half=bottom]"));
    }

    // ---------------------------------------------------------------- the water tower and the substation

    static void waterAndPower(BuildQueue.Builder b, int x, int z, int g) {
        int cx = x + 28, cz = z + 35;
        for (int xx = x; xx < x + 110; xx++) for (int zz = z; zz < z + 80; zz++) b.set(xx, g, zz, mc("grass_block"));
        // the water tower: four legs, cross braces, a round tank, a ladder
        for (int[] l : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) for (int y = g + 1; y <= g + 24; y++) b.set(cx + l[0], y, cz + l[1], mc("iron_block"));
        for (int y = g + 6; y <= g + 22; y += 8) for (int k = -5; k <= 5; k++) {
            b.set(cx + k, y, cz - 5, mc("iron_bars"));
            b.set(cx + k, y, cz + 5, mc("iron_bars"));
            b.set(cx - 5, y, cz + k, mc("iron_bars"));
            b.set(cx + 5, y, cz + k, mc("iron_bars"));
        }
        for (int y = g + 25; y <= g + 34; y++) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr <= 7.4 && (rr > 6.4 || y == g + 25)) b.set(cx + dx, y, cz + dz, mc("light_blue_concrete"));
        }
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr <= 7.4) b.set(cx + dx, g + 35 + (rr < 3 ? 1 : 0), cz + dz, mc("light_blue_concrete"));
        }
        for (int y = g + 1; y <= g + 24; y++) b.set(cx, y, cz + 6, mc("ladder[facing=south]"));
        for (int y = g + 1; y <= g + 24; y++) b.set(cx, y, cz + 5, mc("iron_block"));
        Districts.sign(b, "WATER", cx, g + 32, cz + 8, Direction.SOUTH, 1, mc("white_concrete"));
        // the substation: a fenced yard of transformers and lines
        int sx = x + 55, sz = z + 10;
        for (int xx = sx; xx <= sx + 48; xx++) for (int zz = sz; zz <= sz + 60; zz++) {
            boolean edge = xx == sx || xx == sx + 48 || zz == sz || zz == sz + 60;
            b.set(xx, g, zz, mc("gravel"));
            if (edge) {
                b.set(xx, g + 1, zz, mc("iron_bars"));
                b.set(xx, g + 2, zz, mc("iron_bars"));
            }
        }
        for (int k = 0; k < 6; k++) {
            int tx = sx + 6 + (k % 3) * 14, tz = sz + 10 + (k / 3) * 26;
            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) for (int y = g + 1; y <= g + 3; y++) b.set(tx + dx, y, tz + dz, mc("gray_concrete"));
            for (int dx = 0; dx < 4; dx += 3) b.set(tx + dx, g + 4, tz + 1, mc("lightning_rod"));
            b.set(tx + 1, g + 4, tz + 1, mc("lightning_rod"));
            for (int dz = -1; dz <= 4; dz += 5) for (int dx = 0; dx < 4; dx++) b.set(tx + dx, g + 1, tz + dz, mc("yellow_concrete"));
        }
        // pylons along the yard with lines between
        for (int k = 0; k < 4; k++) {
            int px = sx + 4 + k * 13;
            for (int y = g + 1; y <= g + 14; y++) b.set(px, y, sz + 30, mc("iron_bars"));
            for (int dz = -3; dz <= 3; dz++) b.set(px, g + 14, sz + 30 + dz, mc("iron_bars"));
            if (k < 3) for (int dx = 1; dx < 13; dx++) for (int dz : new int[]{-3, 0, 3}) b.set(px + dx, g + 14, sz + 30 + dz, mc("iron_chain[axis=x]"));
        }
    }

    // ---------------------------------------------------------------- the truck stop

    static void truckStop(BuildQueue.Builder b, int x, int z, int g) {
        for (int xx = x; xx < x + 100; xx++) for (int zz = z; zz < z + 80; zz++) b.set(xx, g, zz, (xx - x) % 12 == 0 && zz > z + 40 ? mc("white_concrete") : mc("gray_concrete"));
        // the fuel canopy: tall enough for semis, four lanes of pumps
        for (int xx = x + 4; xx <= x + 60; xx++) for (int zz = z + 6; zz <= z + 30; zz++)
            b.set(xx, g + 7, zz, zz == z + 6 || zz == z + 30 ? mc("red_concrete") : mc("white_concrete"));
        for (int xx = x + 6; xx <= x + 58; xx += 13) for (int zz : new int[]{z + 9, z + 27}) for (int y = g + 1; y <= g + 6; y++) b.set(xx, y, zz, mc("white_concrete"));
        for (int xx = x + 12; xx <= x + 52; xx += 13) for (int zz = z + 12; zz <= z + 24; zz += 6) {
            b.set(xx, g + 1, zz, mc("iron_block"));
            b.set(xx, g + 2, zz, mc("red_concrete"));
            b.set(xx, g + 3, zz, mc("sea_lantern"));
        }
        for (int xx = x + 10; xx <= x + 54; xx += 4) b.set(xx, g + 6, z + 18, mc("sea_lantern"));
        Districts.sign(b, "FUEL", x + 32, g + 12, z + 5, Direction.NORTH, 1, mc("red_concrete"));
        for (int xx = x + 22; xx <= x + 42; xx++) for (int y = g + 8; y <= g + 13; y++) b.set(xx, y, z + 6, mc("white_concrete"));
        // the diner: chrome and red, booths and a counter
        int dx0 = x + 68, dz0 = z + 6, dx1 = x + 96, dz1 = z + 30;
        for (int y = g + 1; y <= g + 5; y++) Districts.walls(b, dx0, y, dz0, dx1, y, dz1, y == g + 3 || y == g + 2 ? mc("glass") : y == g + 1 ? mc("red_concrete") : mc("iron_block"));
        for (int xx = dx0; xx <= dx1; xx++) for (int zz = dz0; zz <= dz1; zz++) {
            b.set(xx, g + 6, zz, mc("iron_block"));
            if (xx > dx0 && xx < dx1 && zz > dz0 && zz < dz1) b.set(xx, g, zz, (xx + zz) % 2 == 0 ? mc("white_concrete") : mc("black_concrete"));
        }
        for (int xx = dx0 + 3; xx < dx1 - 2; xx++) b.set(xx, g + 1, dz1 - 6, mc("red_terracotta"));
        for (int xx = dx0 + 3; xx < dx1 - 2; xx += 4) {
            b.set(xx, g + 1, dz0 + 3, mc("red_wool"));
            b.set(xx + 1, g + 1, dz0 + 3, mc("white_concrete"));
            b.set(xx + 2, g + 1, dz0 + 3, mc("red_wool"));
        }
        for (int y = g + 1; y <= g + 3; y++) b.set((dx0 + dx1) / 2, y, dz0, y == g + 3 ? mc("glass") : CityBuilder.AIR);
        Districts.sign(b, "DINER", (dx0 + dx1) / 2, g + 11, dz0 - 1, Direction.NORTH, 1, mc("red_concrete"));
        for (int xx = dx0 + 2; xx <= dx1 - 2; xx++) for (int y = g + 7; y <= g + 12; y++) b.set(xx, y, dz0, mc("white_concrete"));
    }

    // ---------------------------------------------------------------- after the blocks

    private static int vehicles(ServerLevel level, int x0, int z0, int g) {
        int n = 0;
        Random r = new Random(x0 * 13L + z0);
        DyeColor[] cab = {DyeColor.RED, DyeColor.BLUE, DyeColor.WHITE, DyeColor.BLACK, DyeColor.GREEN, DyeColor.ORANGE, DyeColor.GRAY};
        // semis backed up to the warehouse docks (cab out in the yard)
        for (int k = 0; k < 10; k += 2) {
            double x = x0 + BX[0] + 2 + 4 + k * 10 + 2.5, z = z0 + BZ[0] + 25 - 7.9;
            n += put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI, x, g + 1, z, 180, cab[r.nextInt(cab.length)]) ? 1 : 0;
        }
        // trucks at the truck stop
        for (int k = 0; k < 4; k++) n += put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI, x0 + BX[2] + 12 + k * 22, g + 1, z0 + BZ[2] + 62, 0, cab[r.nextInt(cab.length)]) ? 1 : 0;
        // police cars at the station, fire trucks (red vans) at the fire station, an ambulance at the hospital
        for (int k = 0; k < 4; k++) {
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
            car.snapTo(x0 + BX[1] + 26.5 + k * 5, g + 1, z0 + BZ[1] + 48.5, 180, 0);
            car.setColor(DyeColor.WHITE);
            car.setPolice(true);
            if (level.addFreshEntity(car)) n++;
        }
        for (int k = 0; k < 3; k++) n += put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, x0 + BX[2] + 16 + 13 + k * 12, g + 1, z0 + BZ[1] + 12 + 20.5, 0, DyeColor.RED) ? 1 : 0;
        n += put(level, com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN, x0 + BX[1] + 20 + 51.5, g + 1, z0 + BZ[2] + 6 + 41.5, 0, DyeColor.WHITE) ? 1 : 0;
        return n;
    }

    private static boolean put(ServerLevel level, net.minecraft.world.entity.EntityType<CarEntity> type, double x, double y, double z, float yaw, DyeColor c) {
        CarEntity car = new CarEntity(type, level);
        car.snapTo(x, y, z, yaw, 0);
        car.setColor(c);
        return level.addFreshEntity(car);
    }
}
