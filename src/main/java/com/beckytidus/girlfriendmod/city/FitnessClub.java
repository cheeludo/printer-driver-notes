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
 * The fitness club: one big bright hall with a glass front. Cardio (two rows of treadmills facing the windows), the
 * weights floor (dumbbell racks, benches, squat racks, a mirror wall), a yoga studio behind glass (wooden floor,
 * coloured mats, plants), the changing room with lockers, a smoothie bar, and a car park out front with the name over
 * the door. Ask her for a "Workout date" here: she changes into one of her gym sets.
 * <p>
 * Layout from the corner (x east, z south): the hall x 4..115, z 6..78 (front, all glass, on the south side, the door
 * in the middle), the car park z 80..D.
 */
public final class FitnessClub {
    public static final int W = 120, D = 96;
    /** The hall (inside the walls), its zones. */
    public static final int HX0 = 4, HX1 = 115, HZ0 = 6, HZ1 = 78, H = 9;
    /** For tests: what the last build put up. */
    public static BlockPos lastOrigin;
    public static int lastGround, treadmills, benches, racks, mats, stools, lockers;

    private FitnessClub() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        treadmills = benches = racks = mats = stools = lockers = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> hall(b, x0, z0, g));
        steps.add(b -> cardio(b, x0, z0, g));
        steps.add(b -> weights(b, x0, z0, g));
        steps.add(b -> yoga(b, x0, z0, g));
        steps.add(b -> changingRoom(b, x0, z0, g));
        steps.add(b -> smoothieBar(b, x0, z0, g));
        steps.add(b -> outside(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + 60, g + 1, z0 + 86);
            Districts.save(level, "gym", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The shell: floors by zone, white walls, the glass front with black pillars, a lit ceiling, skylights. */
    static void hall(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0 + HX0; x <= x0 + HX1; x++)
            for (int z = z0 + HZ0; z <= z0 + HZ1; z++) {
                int lx = x - x0, lz = z - z0;
                boolean edge = lx == HX0 || lx == HX1 || lz == HZ0 || lz == HZ1;
                // the floor: rubber under the weights, grey under the cardio, wood in the studio, polished stone elsewhere
                String floor = lx < 50 && lz < 48 ? ((lx + lz) % 7 == 0 ? "gray_concrete" : "black_concrete")
                    : lx < 50 ? "light_gray_concrete"
                    : lx > 71 && lz < 48 ? "birch_planks"
                    : (lx + lz) % 2 == 0 ? "polished_andesite" : "smooth_stone";
                b.set(x, g, z, mc(floor));
                for (int y = g + 1; y < g + H; y++) b.set(x, y, z, edge ? mc("white_concrete") : CityBuilder.AIR);
                // the ceiling: lights in a grid, skylights over the middle
                boolean light = lx % 6 == 3 && lz % 6 == 3, sky = lx > 40 && lx < 80 && lz > 20 && lz < 64 && lx % 10 < 4 && lz % 10 < 4;
                b.set(x, g + H, z, mc(edge ? "black_concrete" : light ? "sea_lantern" : sky ? "glass" : "white_concrete"));
            }
        // the front (south): floor-to-ceiling glass between black pillars, the door in the middle
        int zf = z0 + HZ1;
        for (int x = x0 + HX0; x <= x0 + HX1; x++) {
            int lx = x - x0;
            for (int y = g + 1; y < g + H; y++) {
                boolean pillar = (lx - HX0) % 8 == 0;
                b.set(x, y, zf, mc(pillar ? "black_concrete" : "light_blue_stained_glass"));
            }
            if (lx >= 57 && lx <= 63) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, zf, CityBuilder.AIR);
        }
        // a strip of windows along the sides and the back
        for (int z = z0 + HZ0 + 2; z < z0 + HZ1 - 1; z++)
            if ((z - z0) % 6 != 0) for (int y = g + 4; y <= g + 6; y++) {
                b.set(x0 + HX0, y, z, mc("glass"));
                b.set(x0 + HX1, y, z, mc("glass"));
            }
        // the name over the door, on a black band along the top of the front
        for (int x = x0 + 30; x <= x0 + 90; x++) for (int y = g + H + 1; y <= g + H + 7; y++) b.set(x, y, zf, mc(y == g + H + 1 || y == g + H + 7 ? "lime_concrete" : "black_concrete"));
        Districts.sign(b, "FITNESS CLUB", x0 + 60, g + H + 6, zf + 1, Direction.SOUTH, 1, mc("white_concrete"));
        // reception just inside the door
        for (int x = x0 + 54; x <= x0 + 66; x++) b.set(x, g + 1, z0 + 70, mc("quartz_block"));
        for (int x = x0 + 54; x <= x0 + 66; x += 4) b.set(x, g + 2, z0 + 70, mc("lantern"));
        b.set(x0 + 60, g + 2, z0 + 70, mc("bell[attachment=floor,facing=south]"));
    }

    /** Two rows of treadmills facing the windows (south), a water fountain at the end. */
    static void cardio(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int row = 0; row < 2; row++) {
            int zb = z0 + 56 + row * 9;
            for (int x = x0 + 8; x <= x0 + 44; x += 4) {
                treadmill(b, x, g, zb);
                treadmills++;
            }
        }
        b.set(x0 + 46, g + 1, z0 + 52, mc("water_cauldron[level=3]"));
    }

    /** A treadmill: a dark belt three long, rails either side, the console with its screen at the front (south). */
    static void treadmill(BuildQueue.Builder b, int x, int g, int z) {
        for (int dz = 0; dz < 3; dz++) b.set(x, g + 1, z + dz, mc("polished_blackstone_slab"));
        for (int sx : new int[]{x - 1, x + 1}) {
            b.set(sx, g + 1, z + 3, mc("iron_bars"));
            b.set(sx, g + 2, z + 3, mc("iron_bars"));
        }
        b.set(x, g + 2, z + 3, mc("light_gray_concrete"));
        b.set(x, g + 3, z + 3, mc("black_stained_glass"));
    }

    /** The weights floor: dumbbell racks and the mirror along the back, benches, squat racks, a kettlebell row. */
    static void weights(BuildQueue.Builder b, int x0, int z0, int g) {
        // the mirror wall along the back
        for (int x = x0 + HX0 + 1; x < x0 + 49; x++) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, z0 + HZ0 + 1, mc("light_gray_stained_glass"));
        // dumbbell racks in front of it: a dark shelf, the weights on it in pairs
        for (int x = x0 + 8; x <= x0 + 44; x += 9) {
            racks++;
            for (int dx = 0; dx < 6; dx++) {
                b.set(x + dx, g + 1, z0 + 9, mc("dark_oak_slab"));
                b.set(x + dx, g + 2, z0 + 9, mc(dx % 2 == 0 ? "polished_blackstone_wall" : "air"));
            }
        }
        // benches (padded, on a steel frame) and squat racks
        for (int i = 0; i < 4; i++) {
            int bx = x0 + 10 + i * 10, bz = z0 + 18;
            b.set(bx, g + 1, bz, mc("black_wool"));
            b.set(bx, g + 1, bz + 1, mc("black_wool"));
            b.set(bx, g + 1, bz + 2, mc("iron_trapdoor[half=top,open=false]"));
            benches++;
            // the squat rack behind it: two uprights, the bar across, plates on the ends
            int rz = z0 + 30;
            for (int y = g + 1; y <= g + 4; y++) {
                b.set(bx - 1, y, rz, mc("iron_bars"));
                b.set(bx + 1, y, rz, mc("iron_bars"));
            }
            b.set(bx, g + 3, rz, mc("iron_chain[axis=x]"));
            b.set(bx - 2, g + 3, rz, mc("black_concrete"));
            b.set(bx + 2, g + 3, rz, mc("black_concrete"));
            racks++;
        }
        // kettlebells in a row, and a stack of mats
        for (int x = x0 + 8; x <= x0 + 40; x += 2) b.set(x, g + 1, z0 + 40, mc(x % 4 == 0 ? "heavy_core" : "anvil"));
    }

    /** The yoga studio behind glass: wooden floor, mats in rows, plants and soft light. */
    static void yoga(BuildQueue.Builder b, int x0, int z0, int g) {
        int xa = x0 + 72, za = z0 + 47;
        for (int x = xa; x <= x0 + HX1; x++) for (int y = g + 1; y < g + H; y++) b.set(x, y, za, mc("glass"));
        for (int z = z0 + HZ0; z <= za; z++) for (int y = g + 1; y < g + H; y++) b.set(xa, y, z, mc("glass"));
        for (int y = g + 1; y <= g + 3; y++) for (int z = z0 + 38; z <= z0 + 40; z++) b.set(xa, y, z, CityBuilder.AIR); // its door
        String[] cols = {"pink", "purple", "lime", "light_blue", "magenta", "yellow"};
        int i = 0;
        for (int z = z0 + 12; z <= z0 + 38; z += 6)
            for (int x = xa + 5; x <= x0 + HX1 - 6; x += 5) {
                String c = cols[i++ % cols.length];
                for (int dz = 0; dz < 3; dz++) b.set(x, g + 1, z + dz, mc(c + "_carpet"));
                mats++;
            }
        for (int[] o : new int[][]{{2, 2}, {41, 2}, {2, 37}, {41, 37}}) {
            b.set(xa + o[0], g + 1, z0 + HZ0 + o[1], mc("potted_flowering_azalea_bush"));
        }
        for (int x = xa + 6; x <= x0 + HX1 - 4; x += 8) b.set(x, g + H - 1, z0 + 26, mc("lantern[hanging=true]"));
    }

    /** The changing room (between the weights and the studio): lockers along both walls, a bench down the middle. */
    static void changingRoom(BuildQueue.Builder b, int x0, int z0, int g) {
        int xa = x0 + 52, xb = x0 + 68, za = z0 + 10, zb = z0 + 40;
        for (int z = za; z <= zb; z++) for (int y = g + 1; y < g + H; y++) {
            b.set(xa, y, z, mc("white_concrete"));
            b.set(xb, y, z, mc("white_concrete"));
        }
        for (int x = xa; x <= xb; x++) for (int y = g + 1; y < g + H; y++) b.set(x, y, zb, mc(x >= xa + 6 && x <= xa + 10 && y <= g + 3 ? "air" : "white_concrete"));
        for (int z = za + 2; z < zb - 2; z++) {
            for (int y = g + 1; y <= g + 3; y++) {
                b.set(xa + 1, y, z, mc("light_blue_concrete"));
                b.set(xb - 1, y, z, mc("light_blue_concrete"));
            }
            b.set(xa + 2, g + 2, z, mc("iron_trapdoor[facing=east,half=top,open=true]"));
            b.set(xb - 2, g + 2, z, mc("iron_trapdoor[facing=west,half=top,open=true]"));
            lockers += 2;
            b.set((xa + xb) / 2, g + 1, z, mc("spruce_slab"));
        }
        Districts.sign(b, "CHANGING", (xa + xb) / 2, g + 7, zb + 1, Direction.SOUTH, 1, mc("light_blue_concrete"));
    }

    /** The smoothie bar: a white counter, stools, fruit on display, a menu over it. */
    static void smoothieBar(BuildQueue.Builder b, int x0, int z0, int g) {
        int za = z0 + 58, xa = x0 + 78, xb = x0 + 108;
        for (int x = xa; x <= xb; x++) {
            b.set(x, g + 1, za, mc("white_concrete"));
            b.set(x, g + 2, za, mc("smooth_quartz_slab"));
            b.set(x, g + 1, za - 3, mc("white_concrete"));
            b.set(x, g + 2, za - 3, mc(x % 3 == 0 ? "melon" : x % 3 == 1 ? "pumpkin" : "white_concrete"));
        }
        for (int x = xa + 1; x < xb; x += 3) {
            b.set(x, g + 1, za + 2, mc("dark_oak_fence"));
            b.set(x, g + 2, za + 2, mc("lime_carpet"));
            stools++;
        }
        // the menu board: a lime panel wider than the name on it
        for (int x = xa - 6; x <= xb + 6; x++) for (int y = g + 3; y <= g + 8; y++) b.set(x, y, za - 4, mc("lime_concrete"));
        Districts.sign(b, "SMOOTHIES", (xa + xb) / 2, g + 7, za - 3, Direction.SOUTH, 1, mc("white_concrete"));
    }

    /** Out front: the car park with its lines, little trees, lamps along the path to the door. */
    static void outside(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0 + 2; x < x0 + W - 2; x++)
            for (int z = z0 + HZ1 + 2; z < z0 + D - 2; z++) {
                int lx = x - x0;
                boolean path = lx >= 56 && lx <= 64;
                b.set(x, g, z, mc(path ? "smooth_stone" : (lx % 6 == 0 && z < z0 + D - 6 ? "white_concrete" : "gray_concrete")));
            }
        for (int x : new int[]{x0 + 50, x0 + 70}) for (int z = z0 + HZ1 + 4; z < z0 + D - 3; z += 6) {
            for (int y = g + 1; y <= g + 3; y++) b.set(x, y, z, mc("black_concrete"));
            b.set(x, g + 4, z, mc("sea_lantern"));
        }
        for (int x = x0 + 6; x < x0 + W - 6; x += 22) CityBuilder.tree(b, x, z0 + D - 3, g, "birch", 5);
    }
}
