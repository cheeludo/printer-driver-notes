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
import java.util.function.Consumer;

/**
 * The theme park: a real roller coaster (ride it in a minecart: a lift hill, a big drop and camel-back hills all the way
 * round, powered rails keeping it going), a carousel, a drop tower, a water slide into a pool, the haunted house,
 * bumper cars on ice, game booths and snack stands, and the big gate with the name over it.
 *
 * <p>From the corner (x east, z south): the coaster in the north-west (its station on the south side of the track at
 * x 30..43, z 70), the gate in the middle of the south edge, the avenue running north from it.
 */
public final class ThemePark {
    public static final int W = 200, D = 160;
    public static BlockPos lastOrigin;
    public static int lastGround, rails, carts;

    private ThemePark() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    // ---------------------------------------------------------------- the coaster's track

    /** One piece of track: where (local x, height above ground, local z), and whether it's a powered rail. */
    public record Cell(int x, int y, int z, boolean powered) {
    }

    /** The whole loop, in order from the station. */
    public static List<Cell> track() {
        List<int[]> c = new ArrayList<>();
        int[] at = {30, 1, 70};
        c.add(at.clone());
        // east from the station: the platform, the lift hill, the big drop, a camel-back, flat to the corner
        int[][] east = {{13, 0}, {20, 1}, {3, 0}, {18, -1}, {4, 0}, {8, 1}, {2, 0}, {8, -1}, {7, 0}};
        int[][] north = {{4, 0}, {8, 1}, {2, 0}, {8, -1}, {8, 0}};
        int[][] west = {{6, 0}, {10, 1}, {3, 0}, {12, -1}, {62, 0}};
        int[][] south = {{30, 0}};
        int[][] back = {{9, 0}};
        for (int[][] leg : new int[][][]{east, north, west, south, back}) {
            int dx = leg == east || leg == back ? 1 : leg == west ? -1 : 0, dz = leg == north ? -1 : leg == south ? 1 : 0;
            for (int[] run : leg) for (int i = 0; i < run[0]; i++) {
                at = new int[]{at[0] + dx, at[1] + run[1], at[2] + dz};
                c.add(at.clone());
            }
        }
        // (the last cell is the one just before the start: the loop closes there)
        List<Cell> out = new ArrayList<>();
        int flat = 0;
        for (int i = 0; i < c.size(); i++) {
            int[] p = c.get(i), n = c.get((i + 1) % c.size()), q = c.get((i - 1 + c.size()) % c.size());
            boolean up = n[1] > p[1], straight = (n[0] - p[0]) == (p[0] - q[0]) && (n[2] - p[2]) == (p[2] - q[2]);
            boolean station = p[2] == 70 && p[0] >= 36 && p[0] <= 43;
            boolean powered = straight && (up || station || n[1] == p[1] && q[1] == p[1] && ++flat % 6 == 0);
            out.add(new Cell(p[0], p[1], p[2], powered));
        }
        return out;
    }

    /** The rail's shape at cell i: up a slope toward the next or the last, straight, or a curve. */
    static String shape(List<Cell> t, int i) {
        Cell p = t.get(i), n = t.get((i + 1) % t.size()), q = t.get((i - 1 + t.size()) % t.size());
        if (n.y() > p.y()) return "ascending_" + dir(n.x() - p.x(), n.z() - p.z());
        if (q.y() > p.y()) return "ascending_" + dir(q.x() - p.x(), q.z() - p.z());
        String a = dir(n.x() - p.x(), n.z() - p.z()), b = dir(q.x() - p.x(), q.z() - p.z());
        if (a.equals(opposite(b))) return a.equals("east") || a.equals("west") ? "east_west" : "north_south";
        // a curve: named north/south first, then east/west
        String ns = a.equals("north") || a.equals("south") ? a : b, ew = a.equals("east") || a.equals("west") ? a : b;
        return ns + "_" + ew;
    }

    private static String dir(int dx, int dz) {
        return dx > 0 ? "east" : dx < 0 ? "west" : dz > 0 ? "south" : "north";
    }

    private static String opposite(String d) {
        return switch (d) {
            case "east" -> "west";
            case "west" -> "east";
            case "north" -> "south";
            default -> "north";
        };
    }

    // ---------------------------------------------------------------- building it

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> paths(b, x0, z0, g));
        steps.add(b -> coasterFrame(b, x0, z0, g));
        steps.add(b -> station(b, x0, z0, g));
        steps.add(b -> carousel(b, x0 + 55, z0 + 125, g));
        steps.add(b -> dropTower(b, x0 + 182, z0 + 70, g));
        steps.add(b -> waterSlide(b, x0, z0, g));
        steps.add(b -> hauntedHouse(b, x0 + 135, z0 + 15, g));
        steps.add(b -> bumperCars(b, x0 + 120, z0 + 120, g));
        steps.add(b -> booths(b, x0, z0, g));
        steps.add(b -> gate(b, x0 + 100, z0 + D - 1, g));
        // the rails go down last, in order round the loop, once everything under them is in
        steps.add(b -> coasterRails(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            carts = 0;
            for (int k = 0; k < 2; k++) {
                var cart = net.minecraft.world.entity.EntityTypes.MINECART.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (cart == null) continue;
                cart.snapTo(x0 + 32.5 + k * 4, g + 1.1, z0 + 70.5, -90, 0);
                if (level.addFreshEntity(cart)) carts++;
            }
            bumperCarsIn(level, x0 + 120, z0 + 120, g);
            BlockPos spawn = new BlockPos(x0 + 100, g + 1, z0 + 150);
            Districts.save(level, "themepark", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void paths(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState path = mc("smooth_sandstone"), edge = mc("cut_red_sandstone");
        // the avenue north from the gate, the cross path, the way to the coaster station
        for (int z = 78; z < D; z++) for (int x = 96; x <= 104; x++) b.set(x0 + x, g, z0 + z, x == 96 || x == 104 ? edge : path);
        for (int x = 4; x < W - 4; x++) for (int z = 99; z <= 105; z++) b.set(x0 + x, g, z0 + z, z == 99 || z == 105 ? edge : path);
        for (int x = 28; x <= 104; x++) for (int z = 75; z <= 79; z++) b.set(x0 + x, g, z0 + z, path);
        // lamps and benches along the avenue and the cross path
        for (int z = 82; z < D - 4; z += 10) for (int x : new int[]{95, 105}) lamp(b, x0 + x, g, z0 + z);
        for (int x = 10; x < W - 8; x += 14) for (int z : new int[]{98, 106}) lamp(b, x0 + x, g, z0 + z);
        // flower beds and trees here and there on the grass
        java.util.Random r = new java.util.Random(x0 * 13L + z0);
        for (int i = 0; i < 40; i++) {
            int x = 4 + r.nextInt(W - 8), z = 4 + r.nextInt(D - 8);
            if (busy(x, z)) continue;
            if (i % 3 == 0) {
                for (int y = 1; y <= 4; y++) b.set(x0 + x, g + y, z0 + z, mc("birch_log"));
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 4; y <= 6; y++)
                    if (Math.abs(dx) + Math.abs(dz) + (y - 4) < 4 && b.get(x0 + x + dx, g + y, z0 + z + dz) == null) b.set(x0 + x + dx, g + y, z0 + z + dz, CityBuilder.leaves("birch_leaves"));
            } else {
                String[] f = {"poppy", "dandelion", "allium", "pink_tulip", "cornflower", "oxeye_daisy"};
                for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 2; dz++) b.set(x0 + x + dx, g + 1, z0 + z + dz, mc(f[Math.floorMod(i + dx + dz, f.length)]));
            }
        }
    }

    /** Where the rides and paths are (no trees there). */
    private static boolean busy(int x, int z) {
        return x >= 14 && x <= 120 && z >= 34 && z <= 80 || x >= 92 && x <= 108 || z >= 95 && z <= 110 || x >= 130 && z <= 45
            || x >= 140 && x <= 162 && z >= 45 && z <= 92 || x >= 170 && z >= 58 && z <= 82 || x >= 36 && x <= 74 && z >= 105 && z <= 140
            || x >= 115 && x <= 155 && z >= 112 && z <= 146 || z >= 140;
    }

    private static void lamp(BuildQueue.Builder b, int x, int g, int z) {
        for (int y = 1; y <= 3; y++) b.set(x, g + y, z, mc("dark_oak_fence"));
        b.set(x, g + 4, z, mc("lantern"));
    }

    /** Under the track: a support block, and legs down to the ground every few blocks once it's off the ground. */
    private static void coasterFrame(BuildQueue.Builder b, int x0, int z0, int g) {
        List<Cell> t = track();
        for (int i = 0; i < t.size(); i++) {
            Cell c = t.get(i);
            int x = x0 + c.x(), z = z0 + c.z(), y = g + c.y();
            b.set(x, y - 1, z, c.powered() ? mc("redstone_block") : mc("white_concrete"));
            if (c.y() >= 3 && i % 3 == 0) for (int yy = g + 1; yy < y - 1; yy++) b.set(x, yy, z, mc("polished_diorite_wall"));
            // clear the space the cart and its rider need
            for (int yy = y + 1; yy <= y + 3; yy++) b.set(x, yy, z, CityBuilder.AIR);
        }
    }

    private static void coasterRails(BuildQueue.Builder b, int x0, int z0, int g) {
        List<Cell> t = track();
        for (int i = 0; i < t.size(); i++) {
            Cell c = t.get(i);
            String sh = shape(t, i);
            b.set(x0 + c.x(), g + c.y(), z0 + c.z(), c.powered() ? mc("powered_rail[shape=" + sh + ",powered=true]") : mc("rail[shape=" + sh + "]"));
        }
        rails = t.size();
    }

    /** The station: a platform along the track with a striped roof and the name, and a queue rail. */
    private static void station(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = 28; x <= 45; x++) {
            for (int z = 71; z <= 74; z++) b.set(x0 + x, g + 1, z0 + z, mc("smooth_quartz_slab"));
            for (int z = 66; z <= 74; z++) b.set(x0 + x, g + 6, z0 + z, (x / 2) % 2 == 0 ? mc("red_concrete") : mc("white_concrete"));
            b.set(x0 + x, g + 2, z0 + 74, (x % 4 == 0) ? mc("oak_fence") : CityBuilder.AIR);
        }
        for (int x : new int[]{28, 36, 45}) for (int z : new int[]{66, 74}) for (int y = g + 1; y <= g + 5; y++) if (z == 74 || x != 36) b.set(x0 + x, y, z0 + z, mc("oak_fence"));
        for (int x = 29; x <= 44; x++) for (int y = g + 7; y <= g + 13; y++) b.set(x0 + x, y, z0 + 70, mc("black_concrete"));
        Districts.sign(b, "COASTER", x0 + 37, g + 12, z0 + 71, Direction.SOUTH, 1, mc("yellow_concrete"));
    }

    /** The carousel: a round platform under a striped tent roof, horses on poles, lights round the edge. */
    private static void carousel(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 9.4) continue;
            b.set(cx + dx, g + 1, cz + dz, r > 8.4 ? mc("gold_block") : (Math.round(Math.toDegrees(Math.atan2(dz, dx)) / 30) & 1) == 0 ? mc("pink_concrete") : mc("white_concrete"));
            // the roof: a cone of red and white stripes
            int h = (int) Math.round((9.4 - r) * 0.6);
            b.set(cx + dx, g + 7 + h, cz + dz, (Math.round(Math.toDegrees(Math.atan2(dz, dx)) / 20) & 1) == 0 ? mc("red_concrete") : mc("white_concrete"));
            if (r > 8.4) b.set(cx + dx, g + 6, cz + dz, mc("glowstone"));
        }
        for (int y = g + 2; y <= g + 12; y++) b.set(cx, y, cz, mc("gold_block"));
        // brass posts round the edge holding up the roof
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45 + 22.5);
            int px = cx + (int) Math.round(Math.cos(a) * 8.6), pz = cz + (int) Math.round(Math.sin(a) * 8.6);
            for (int y = g + 2; y <= g + 7; y++) b.set(px, y, pz, mc("gold_block"));
        }
        b.set(cx, g + 13, cz, mc("lightning_rod"));
        // horses: a pole, the body, a head, round the ring
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45);
            int hx = cx + (int) Math.round(Math.cos(a) * 6), hz = cz + (int) Math.round(Math.sin(a) * 6);
            for (int y = g + 2; y <= g + 6; y++) b.set(hx, y, hz, mc("iron_chain"));
            b.set(hx, g + 3 + (k % 2), hz, k % 3 == 0 ? mc("white_wool") : k % 3 == 1 ? mc("brown_wool") : mc("pink_wool"));
            b.set(hx + (Math.abs(Math.cos(a)) > 0.5 ? 0 : 1), g + 4 + (k % 2), hz + (Math.abs(Math.cos(a)) > 0.5 ? 1 : 0), mc("quartz_slab"));
        }
        Districts.sign(b, "CAROUSEL", cx, g + 19, cz + 10, Direction.SOUTH, 1, mc("pink_concrete"));
        for (int x = cx - 16; x <= cx + 16; x++) for (int y = g + 14; y <= g + 20; y++) b.set(x, y, cz + 9, mc("white_concrete"));
        for (int y = g + 2; y <= g + 13; y++) {
            b.set(cx - 15, y, cz + 9, mc("white_concrete"));
            b.set(cx + 15, y, cz + 9, mc("white_concrete"));
        }
    }

    /** The drop tower: a tall lit column with a ring of seats near the top. */
    private static void dropTower(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) b.set(cx + dx, g, cz + dz, Math.abs(dx) == 4 || Math.abs(dz) == 4 ? mc("yellow_concrete") : mc("polished_andesite"));
        for (int y = g + 1; y <= g + 44; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            b.set(cx + dx, y, cz + dz, (dx == 0 && dz == 0) ? mc("iron_block") : (y - g) % 6 == 0 ? mc("sea_lantern") : mc("light_blue_concrete"));
        // the ring of seats, up high
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
            b.set(cx + dx, g + 36, cz + dz, mc("red_concrete"));
            if (Math.abs(dx) == 3 || Math.abs(dz) == 3) b.set(cx + dx, g + 37, cz + dz, mc("red_stained_glass_pane"));
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) b.set(cx + dx, g + 45, cz + dz, mc("red_concrete"));
        b.set(cx, g + 46, cz, mc("beacon"));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(cx + dx, g + 44, cz + dz, mc("iron_block"));
        // a ladder up the side to the seats
        for (int y = g + 1; y <= g + 36; y++) b.set(cx, y, cz + 2, mc("ladder[facing=south]"));
        for (int dx = -4; dx <= 4; dx++) b.set(cx + dx, g + 1, cz + 4, dx == 0 ? CityBuilder.AIR : mc("iron_bars"));
    }

    /** A tower with a long slide down into a pool: water pours down a glass channel. */
    private static void waterSlide(BuildQueue.Builder b, int x0, int z0, int g) {
        int tx = x0 + 150, tz = z0 + 50, top = g + 14;
        for (int y = g + 1; y <= top; y++) Districts.walls(b, tx - 1, y, tz - 1, tx + 2, y, tz + 2, y == top ? mc("cyan_concrete") : mc("white_concrete"));
        for (int x = tx; x <= tx + 1; x++) for (int z = tz; z <= tz + 1; z++) b.set(x, top, z, mc("cyan_concrete"));
        for (int y = g + 1; y <= top; y++) b.set(tx, y, tz + 1, mc("ladder[facing=north]"));
        // the way in: a door on the west side
        b.set(tx - 1, g + 1, tz, CityBuilder.AIR);
        b.set(tx - 1, g + 2, tz, CityBuilder.AIR);
        // the channel: two wide, down one block every two, glass sides
        int y = top;
        for (int k = 0; k < 24; k++) {
            int z = tz + 3 + k;
            if (k > 0 && k % 2 == 0) y--;
            for (int x = tx; x <= tx + 1; x++) {
                b.set(x, y, z, mc("light_blue_concrete"));
                for (int yy = y + 1; yy <= y + 3; yy++) b.set(x, yy, z, CityBuilder.AIR);
            }
            for (int x : new int[]{tx - 1, tx + 2}) {
                b.set(x, y + 1, z, mc("light_blue_stained_glass"));
                b.set(x, y, z, mc("light_blue_concrete"));
            }
        }
        // water at the top (it pours down the channel) and the pool at the bottom
        b.set(tx, top + 1, tz + 3, mc("water"));
        b.set(tx + 1, top + 1, tz + 3, mc("water"));
        for (int x = tx - 6; x <= tx + 7; x++) for (int z = tz + 27; z <= tz + 38; z++) {
            boolean rim = x == tx - 6 || x == tx + 7 || z == tz + 27 || z == tz + 38;
            b.set(x, g, z, rim ? mc("smooth_quartz") : mc("water"));
            if (!rim) {
                b.set(x, g - 1, z, mc("water"));
                b.set(x, g - 2, z, mc("light_blue_concrete"));
            }
        }
        for (int x = tx; x <= tx + 1; x++) b.set(x, g, tz + 27, mc("water"));
        Districts.sign(b, "SPLASH", tx + 1, top + 8, tz - 2, Direction.NORTH, 1, mc("cyan_concrete"));
        for (int x = tx - 10; x <= tx + 12; x++) for (int yy = top + 2; yy <= top + 9; yy++) b.set(x, yy, tz - 1, mc("white_concrete"));
    }

    /** The haunted house: a crooked dark manor with cobwebs, pumpkins and soul lanterns. */
    private static void hauntedHouse(BuildQueue.Builder b, int x, int z, int g) {
        int x1 = x + 28, z1 = z + 22;
        for (int yy = g + 1; yy <= g + 12; yy++) Districts.walls(b, x, yy, z, x1, yy, z1, mc("deepslate_bricks"));
        // narrow windows, two floors of them, purple glass
        for (int yy : new int[]{g + 3, g + 4, g + 9, g + 10}) {
            for (int xx = x + 3; xx < x1 - 1; xx += 5) {
                b.set(xx, yy, z, mc("purple_stained_glass"));
                if (Math.abs(xx - (x + 14)) > 3) b.set(xx, yy, z1, mc("purple_stained_glass"));
            }
            for (int zz = z + 3; zz < z1 - 1; zz += 5) {
                b.set(x, yy, zz, mc("purple_stained_glass"));
                b.set(x1, yy, zz, mc("purple_stained_glass"));
            }
        }
        for (int xx = x + 1; xx < x1; xx++) for (int zz = z + 1; zz < z1; zz++) {
            b.set(xx, g, zz, mc("dark_oak_planks"));
            b.set(xx, g + 6, zz, mc("dark_oak_planks"));
            b.set(xx, g + 13, zz, mc("deepslate_tiles"));
        }
        // towers on the corners with pointed roofs
        for (int[] c : new int[][]{{x, z}, {x1, z}, {x, z1}, {x1, z1}}) {
            for (int yy = g + 1; yy <= g + 18; yy++) Districts.walls(b, c[0] - 1, yy, c[1] - 1, c[0] + 1, yy, c[1] + 1, mc("deepslate_bricks"));
            for (int k = 0; k < 3; k++) for (int dx = -1 + k / 2; dx <= 1 - k / 2; dx++) for (int dz = -1 + k / 2; dz <= 1 - k / 2; dz++) b.set(c[0] + dx, g + 19 + k, c[1] + dz, mc("purple_terracotta"));
            b.set(c[0], g + 22, c[1], mc("soul_lantern"));
        }
        // the door (south), pumpkins by it, cobwebs and lanterns inside
        for (int dx = 0; dx < 3; dx++) for (int yy = g + 1; yy <= g + 4; yy++) b.set(x + 13 + dx, yy, z1, CityBuilder.AIR);
        b.set(x + 11, g + 1, z1 + 1, mc("jack_o_lantern[facing=south]"));
        b.set(x + 17, g + 1, z1 + 1, mc("jack_o_lantern[facing=south]"));
        java.util.Random r = new java.util.Random(x * 31L + z);
        for (int i = 0; i < 30; i++) {
            int xx = x + 1 + r.nextInt(27), zz = z + 1 + r.nextInt(21), yy = g + (i % 2 == 0 ? 5 : 12);
            b.set(xx, yy, zz, mc("cobweb"));
        }
        for (int xx = x + 4; xx < x1; xx += 6) for (int zz = z + 4; zz < z1; zz += 6) b.set(xx, g + 5, zz, mc("soul_lantern[hanging=true]"));
        for (int i = 0; i < 6; i++) b.set(x + 3 + i * 4, g + 1, z + 3 + (i % 2) * 14, mc("carved_pumpkin"));
        // stairs up to the attic floor
        for (int s = 0; s < 6; s++) for (int dz = 0; dz < 2; dz++) {
            b.set(x + 2 + s, g + 1 + s, z + 18 + dz, mc("dark_oak_stairs[facing=east]"));
            b.set(x + 2 + s, g + 6, z + 18 + dz, s < 5 ? CityBuilder.AIR : mc("dark_oak_planks"));
        }
        Districts.sign(b, "HAUNTED", x + 14, g + 17, z1 + 1, Direction.SOUTH, 1, mc("purple_concrete"));
        for (int xx = x + 2; xx <= x1 - 2; xx++) for (int yy = g + 12; yy <= g + 18; yy++) b.set(xx, yy, z1, mc("black_concrete"));
    }

    /** Bumper cars: an ice floor (they slide), a padded wall round it, a roof of lights. */
    private static void bumperCars(BuildQueue.Builder b, int x, int z, int g) {
        int x1 = x + 32, z1 = z + 22;
        for (int xx = x; xx <= x1; xx++) for (int zz = z; zz <= z1; zz++) {
            boolean edge = xx == x || xx == x1 || zz == z || zz == z1;
            b.set(xx, g, zz, edge ? mc("black_concrete") : mc("packed_ice"));
            if (edge) {
                b.set(xx, g + 1, zz, (xx + zz) % 2 == 0 ? mc("yellow_concrete") : mc("black_concrete"));
                b.set(xx, g + 2, zz, (xx + zz) % 2 == 0 ? mc("black_concrete") : mc("yellow_concrete"));
            }
            b.set(xx, g + 8, zz, (xx - x) % 4 == 2 && (zz - z) % 4 == 2 ? mc("glowstone") : mc("gray_concrete"));
        }
        // the way in (south) and the posts holding the roof
        for (int xx = x + 14; xx <= x + 18; xx++) for (int yy = g + 1; yy <= g + 2; yy++) b.set(xx, yy, z1, CityBuilder.AIR);
        for (int[] c : new int[][]{{x, z}, {x1, z}, {x, z1}, {x1, z1}, {x + 16, z}}) for (int yy = g + 1; yy < g + 8; yy++) b.set(c[0], yy, c[1], mc("polished_blackstone"));
        Districts.sign(b, "BUMPER CARS", x + 16, g + 14, z1, Direction.SOUTH, 1, mc("orange_concrete"));
        for (int xx = x + 16 - 24; xx <= x + 16 + 24; xx++) for (int yy = g + 9; yy <= g + 15; yy++) b.set(xx, yy, z1 - 1, mc("black_concrete"));
    }

    private static void bumperCarsIn(ServerLevel level, int x, int z, int g) {
        DyeColor[] cols = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.LIME, DyeColor.PINK, DyeColor.ORANGE};
        for (int k = 0; k < cols.length; k++) {
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
            car.snapTo(x + 5.5 + (k % 3) * 10, g + 1, z + 6.5 + (k / 3) * 9, k * 60, 0);
            car.setColor(cols[k]);
            level.addFreshEntity(car);
        }
    }

    /** Game booths and snack stands along the cross path. */
    private static void booths(BuildQueue.Builder b, int x0, int z0, int g) {
        String[][] kinds = {{"red", "target"}, {"blue", "target"}, {"pink", "cake"}, {"yellow", "hay_block"}, {"lime", "melon"}, {"orange", "pumpkin"}, {"purple", "target"},
            {"cyan", "cake"}};
        for (int k = 0; k < kinds.length; k++) {
            int bx = x0 + 8 + k * 23 + (k >= 4 ? 12 : 0), bz = z0 + 107;
            if (bx - x0 > 90 && bx - x0 < 110) bx += 14; // (not across the avenue)
            String col = kinds[k][0];
            for (int dx = 0; dx < 8; dx++) {
                for (int dz = 0; dz < 5; dz++) b.set(bx + dx, g, bz + dz, mc("oak_planks"));
                // the counter at the front, the striped awning, the back wall
                b.set(bx + dx, g + 1, bz, mc("stripped_oak_log[axis=x]"));
                b.set(bx + dx, g + 5, bz - 1, (dx & 1) == 0 ? mc(col + "_wool") : mc("white_wool"));
                for (int dz = 0; dz < 5; dz++) b.set(bx + dx, g + 4, bz + dz, (dx & 1) == 0 ? mc(col + "_wool") : mc("white_wool"));
                for (int y = g + 1; y <= g + 3; y++) b.set(bx + dx, y, bz + 4, mc("oak_planks"));
            }
            for (int y = g + 1; y <= g + 3; y++) for (int dz = 0; dz < 5; dz++) {
                b.set(bx, y, bz + dz, dz == 0 && y > g + 1 ? CityBuilder.AIR : mc("oak_planks"));
                b.set(bx + 7, y, bz + dz, dz == 0 && y > g + 1 ? CityBuilder.AIR : mc("oak_planks"));
            }
            // the prizes or the targets on the back wall
            String thing = kinds[k][1];
            for (int dx = 1; dx < 7; dx += 2) b.set(bx + dx, g + (thing.equals("target") ? 2 : 1), bz + 3, mc(thing));
            b.set(bx + 3, g + 2, bz, mc("lantern"));
        }
    }

    /** The gate: two towers with an arch over the avenue and the name on it, facing out (south). */
    private static void gate(BuildQueue.Builder b, int cx, int z, int g) {
        for (int s : new int[]{-1, 1}) {
            int tx = cx + s * 9;
            for (int y = g + 1; y <= g + 16; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 0; dz++)
                b.set(tx + dx, y, z + dz, (y - g) % 5 == 0 ? mc("pink_concrete") : mc("white_concrete"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 0; dz++) b.set(tx + dx, g + 17, z + dz, mc("gold_block"));
            b.set(tx, g + 18, z - 1, mc("sea_lantern"));
            // a ticket booth beside each tower
            int bx = tx + s * 6;
            for (int y = g + 1; y <= g + 3; y++) Districts.walls(b, bx - 1, y, z - 3, bx + 1, y, z - 1, y == g + 2 ? mc("glass") : mc("pink_concrete"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -4; dz <= 0; dz++) b.set(bx + dx, g + 4, z + dz, mc("white_concrete"));
        }
        // the arch over the avenue with the name on it
        for (int x = cx - 17; x <= cx + 17; x++) for (int y = g + 11; y <= g + 17; y++) b.set(x, y, z - 1, mc("white_concrete"));
        Districts.sign(b, "FUN PARK", cx, g + 16, z, Direction.SOUTH, 1, mc("pink_concrete"));
        for (int x = cx - 17; x <= cx + 17; x += 2) b.set(x, g + 10, z - 1, mc("glowstone"));
    }
}
