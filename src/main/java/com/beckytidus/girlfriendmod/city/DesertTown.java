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
 * Dustwater: an old desert road town. The highway runs straight through the middle; along it the Moonlight Diner
 * (chrome and red), the Stardust Motel round its pool with its neon star, a vintage gas station, the general store,
 * the saloon and the little white mission with its bell; adobe houses behind, rounded and earthy with log ends poking
 * out; the water tower with the town's name, a windpump, and out the back the drive-in theatre's big screen over rows
 * of speaker posts. Red rock buttes round the edges, cactus and tumbleweed everywhere. From the corner: x east, z south.
 */
public final class DesertTown {
    public static final int W = 520, D = 400, ROAD_Z = 200;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int adobes, cacti, buttes, motelRooms, speakers, shops;

    private DesertTown() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** The buttes: {x, z, radius, height} of the red rocks round the edges. */
    static final int[][] BUTTES = {{40, 40, 26, 34}, {470, 50, 30, 42}, {490, 350, 22, 28}, {30, 360, 24, 30}, {250, 18, 16, 22}};

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        adobes = cacti = buttes = motelRooms = speakers = shops = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 50, mc("sand"));
        for (int sx = 0; sx < W; sx += 20) {
            int a = sx;
            steps.add(b -> {
                for (int lx = a; lx < Math.min(W, a + 20); lx++) for (int lz = 0; lz < D; lz++) ground(b, x0, z0, g, lx, lz);
            });
        }
        for (int[] bt : BUTTES) steps.add(b -> butte(b, x0 + bt[0], z0 + bt[1], g, bt[2], bt[3]));
        steps.add(b -> diner(b, x0 + 150, z0 + ROAD_Z - 40, g));
        steps.add(b -> motel(b, x0 + 280, z0 + ROAD_Z + 14, g));
        steps.add(b -> GasStation.build(b, x0 + 210, z0 + ROAD_Z - 38, g));
        steps.add(b -> store(b, x0 + 90, z0 + ROAD_Z + 14, g, "GENERAL STORE", "brown"));
        steps.add(b -> store(b, x0 + 400, z0 + ROAD_Z - 38, g, "SALOON", "red"));
        steps.add(b -> mission(b, x0 + 330, z0 + ROAD_Z - 70, g));
        steps.add(b -> waterTower(b, x0 + 120, z0 + 110, g));
        steps.add(b -> windpump(b, x0 + 440, z0 + 290, g));
        steps.add(b -> driveIn(b, x0 + 150, z0 + 280, g));
        steps.add(b -> adobeHouses(b, x0, z0, g));
        steps.add(b -> desertPlants(b, x0, z0, g));
        steps.add(b -> {
            // the road sign at the west end: an old shield on a post
            for (int y = g + 1; y <= g + 5; y++) b.set(x0 + 12, y, z0 + ROAD_Z - 12, mc("spruce_fence"));
            for (int dz = -3; dz <= 3; dz++) for (int y = g + 6; y <= g + 10; y++) b.set(x0 + 12, y, z0 + ROAD_Z - 12 + dz, mc(y == g + 6 || y == g + 10 || Math.abs(dz) == 3 ? "black_concrete" : "white_concrete"));
            Districts.sign(b, "66", z0 + ROAD_Z - 12, g + 9, x0 + 13, Direction.EAST, 1, mc("black_concrete"));
            Districts.sign(b, "DUSTWATER", z0 + ROAD_Z - 30, g + 7, x0 + 13, Direction.EAST, 1, mc("orange_terracotta"));
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            // old cars at the diner and the motel, a pickup by the store
            Random r = new Random(x0 + z0);
            int[][] spots = {{160, ROAD_Z - 12, 0}, {172, ROAD_Z - 12, 0}, {300, ROAD_Z + 50, 180}, {320, ROAD_Z + 50, 180}, {100, ROAD_Z + 10, 90}};
            DyeColor[] col = {DyeColor.LIGHT_BLUE, DyeColor.RED, DyeColor.MAGENTA, DyeColor.CYAN, DyeColor.WHITE};
            for (int i = 0; i < spots.length; i++) {
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(i == 4 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN : r.nextBoolean()
                    ? com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, level);
                car.snapTo(x0 + spots[i][0] + 0.5, g + 1, z0 + spots[i][1] + 0.5, spots[i][2], 0);
                car.setColor(col[i]);
                level.addFreshEntity(car);
            }
            Districts.save(level, "dustwater", new BlockPos(x0 + 30, g + 1, z0 + ROAD_Z), 270f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The ground: sand and red sand in drifts, the highway (worn tarmac, a faded yellow line), dirt side streets. */
    static void ground(BuildQueue.Builder b, int x0, int z0, int g, int lx, int lz) {
        int x = x0 + lx, z = z0 + lz;
        long h = Countryside.hash(lx + 7, lz + 3);
        int dz = Math.abs(lz - ROAD_Z);
        BlockState st;
        if (dz <= 6) st = mc(dz == 0 && Math.floorMod(lx, 6) < 3 ? "yellow_terracotta" : dz == 6 ? "gray_concrete_powder" : (h % 9 == 0 ? "gray_concrete" : "black_concrete"));
        else if (dz <= 9) st = mc("smooth_sandstone");
        else if (Math.abs(lx - 260) <= 3 || Math.abs(lx - 380) <= 3 && lz > ROAD_Z) st = mc("coarse_dirt");
        else {
            double drift = Math.sin(lx * 0.05 + lz * 0.02) + Math.sin(lz * 0.07 - lx * 0.03);
            st = mc(drift > 0.9 ? "red_sand" : h % 13 == 0 ? "coarse_dirt" : "sand");
        }
        b.set(x, g, z, st);
    }

    /** A red rock butte: layered terracotta, steep sides, a flat top. */
    static void butte(BuildQueue.Builder b, int cx, int cz, int g, int r, int h) {
        String[] layers = {"terracotta", "orange_terracotta", "red_terracotta", "brown_terracotta", "orange_terracotta", "white_terracotta", "red_terracotta"};
        for (int dx = -r - 8; dx <= r + 8; dx++)
            for (int dz = -r - 8; dz <= r + 8; dz++) {
                double d = Math.hypot(dx, dz) + 3 * Math.sin(Math.atan2(dz, dx) * 5);
                int top;
                if (d <= r) top = h;
                else if (d <= r + 8) top = (int) Math.round(h * 0.35 * (1 - (d - r) / 8)); // the scree slope at its foot
                else continue;
                for (int y = 1; y <= top; y++) b.set(cx + dx, g + y, cz + dz, mc(layers[Math.floorMod(y / 3, layers.length)]));
            }
        buttes++;
    }

    /** The diner: a long chrome-and-red box with big windows, the sign on a pole, stools at the counter inside. */
    static void diner(BuildQueue.Builder b, int x, int z, int g) {
        int w = 34, d = 14;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                b.set(x + dx, g, z + dz, mc(Math.floorMod(dx + dz, 2) == 0 ? "black_concrete" : "white_concrete")); // the checkerboard floor
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                for (int y = g + 1; y <= g + 6 && edge; y++) {
                    BlockState st = y == g + 1 || y == g + 6 ? mc("iron_block") : y == g + 5 ? mc("red_concrete") : dz == d - 1 && y <= g + 4 ? mc("glass") : mc("iron_block");
                    if (dz == d - 1 && dx == w / 2 && y <= g + 3) st = CityBuilder.AIR;
                    b.set(x + dx, y, z + dz, st);
                }
                b.set(x + dx, g + 7, z + dz, mc("smooth_stone_slab"));
            }
        for (int dx = 3; dx < w - 3; dx++) {
            b.set(x + dx, g + 1, z + 4, mc("red_terracotta"));
            b.set(x + dx, g + 2, z + 4, mc("smooth_quartz_slab"));
            if (dx % 3 == 0) b.set(x + dx, g + 1, z + 6, mc("red_nether_brick_wall"));
        }
        for (int dx = 2; dx < w - 2; dx += 5) {
            b.set(x + dx, g + 1, z + d - 3, mc("red_concrete"));
            b.set(x + dx + 1, g + 1, z + d - 3, mc("white_concrete"));
        }
        // the sign: on a pole by the road, its name in the middle
        int sx = x + w + 6, sz = z + d + 4;
        for (int y = g + 1; y <= g + 10; y++) b.set(sx, y, sz, mc("iron_bars"));
        for (int dx = -11; dx <= 11; dx++) for (int y = g + 11; y <= g + 17; y++) b.set(sx + dx, y, sz, mc(y == g + 11 || y == g + 17 ? "red_concrete" : "white_concrete"));
        Districts.sign(b, "DINER", sx, g + 16, sz + 1, Direction.SOUTH, 1, mc("red_concrete"));
        Districts.sign(b, "MOONLIGHT", x + w / 2, g + 6, z + d, Direction.SOUTH, 1, mc("white_concrete"));
        shops++;
    }

    /** The motel: rooms in a U round a little pool, doors in colours, the office at the front, the neon star sign. */
    static void motel(BuildQueue.Builder b, int x, int z, int g) {
        String[] doors = {"cyan", "pink", "yellow", "light_blue", "lime", "orange"};
        int[][] wings = {{0, 0, 70, 10}, {0, 10, 10, 50}, {60, 10, 70, 50}}; // x0, z0, x1, z1 (local)
        for (int[] wg : wings)
            for (int dx = wg[0]; dx < wg[2]; dx++)
                for (int dz = wg[1]; dz < wg[3]; dz++) {
                    boolean edge = dx == wg[0] || dx == wg[2] - 1 || dz == wg[1] || dz == wg[3] - 1;
                    b.set(x + dx, g, z + dz, mc("smooth_stone"));
                    for (int y = g + 1; y <= g + 4 && edge; y++) b.set(x + dx, y, z + dz, mc("white_terracotta"));
                    b.set(x + dx, g + 5, z + dz, mc("orange_terracotta"));
                }
        // the room doors face the pool (into the U), each with a little window and a number of colours
        for (int k = 0; k < 6; k++) {
            int dx = 6 + k * 10;
            for (int y = g + 1; y <= g + 2; y++) b.set(x + dx, y, z + 9, mc(doors[k] + "_terracotta"));
            b.set(x + dx + 3, g + 2, z + 9, mc("glass_pane"));
            motelRooms++;
        }
        for (int side = 0; side < 2; side++)
            for (int k = 0; k < 4; k++) {
                int dx = side == 0 ? 9 : 60, dz = 16 + k * 9;
                for (int y = g + 1; y <= g + 2; y++) b.set(x + dx, y, z + dz, mc(doors[(k + side * 2) % doors.length] + "_terracotta"));
                motelRooms++;
            }
        // the pool in the middle, loungers round it
        for (int dx = 22; dx < 48; dx++) for (int dz = 20; dz < 38; dz++) {
            boolean rim = dx == 22 || dx == 47 || dz == 20 || dz == 37;
            b.set(x + dx, g, z + dz, mc(rim ? "smooth_quartz" : "water"));
            if (!rim) b.set(x + dx, g - 1, z + dz, mc("light_blue_concrete"));
        }
        for (int dx = 24; dx < 46; dx += 4) b.set(x + dx, g + 1, z + 40, mc("white_carpet"));
        // the sign: a tall pole, a box with the name, and a star of lights on top
        int sx = x + 80, sz = z + 6;
        for (int y = g + 1; y <= g + 16; y++) b.set(sx, y, sz, mc("iron_bars"));
        for (int dz = -10; dz <= 10; dz++) for (int y = g + 10; y <= g + 15; y++) b.set(sx, y, sz + dz, mc(y == g + 10 || y == g + 15 ? "cyan_concrete" : "white_concrete"));
        Districts.sign(b, "MOTEL", sz, g + 14, sx - 1, Direction.WEST, 1, mc("magenta_concrete"));
        int cy = g + 21;
        for (int k = 0; k < 5; k++) {
            double a = Math.toRadians(90 + k * 72);
            for (int t = 0; t <= 4; t++) b.set(sx, cy + (int) Math.round(Math.sin(a) * t), sz + (int) Math.round(Math.cos(a) * t), mc("glowstone"));
        }
        Districts.sign(b, "STARDUST", x + 35, g + 5, z - 1, Direction.NORTH, 1, mc("magenta_concrete"));
        shops++;
    }

    /** A false-front shop (the old west kind): a tall square front with the name, a porch roof on posts. */
    static void store(BuildQueue.Builder b, int x, int z, int g, String name, String colour) {
        int w = 30, d = 18;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                b.set(x + dx, g, z + dz, mc("spruce_planks"));
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                for (int y = g + 1; y <= g + 6 && edge; y++) b.set(x + dx, y, z + dz, mc(y == g + 2 && dx % 5 == 2 ? "glass_pane" : "stripped_spruce_wood"));
                b.set(x + dx, g + 7, z + dz, mc("spruce_slab"));
            }
        boolean southFacing = z > ROAD_Z; // (the front faces the road)
        int fz = southFacing ? z : z + d - 1;
        for (int dx = 0; dx < w; dx++) for (int y = g + 7; y <= g + 11; y++) b.set(x + dx, y, fz, mc(colour + "_terracotta"));
        Districts.sign(b, name, x + w / 2, g + 10, fz + (southFacing ? -1 : 1), southFacing ? Direction.NORTH : Direction.SOUTH, 1, mc("white_concrete"));
        int pz = southFacing ? fz - 4 : fz + 4;
        for (int dx = 0; dx < w; dx++) b.set(x + dx, g + 5, pz, mc("spruce_slab"));
        for (int dx = 0; dx < w; dx += 6) for (int y = g + 1; y <= g + 4; y++) b.set(x + dx, y, pz, mc("spruce_fence"));
        for (int y = g + 1; y <= g + 3; y++) b.set(x + w / 2, y, fz, CityBuilder.AIR);
        shops++;
    }

    /** The mission: white walls, a curved gable front with the bell up in it, a wooden cross, a little courtyard wall. */
    static void mission(BuildQueue.Builder b, int x, int z, int g) {
        int w = 22, d = 34;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                b.set(x + dx, g, z + dz, mc("terracotta"));
                for (int y = g + 1; y <= g + 9 && edge; y++) b.set(x + dx, y, z + dz, mc(y >= g + 4 && y <= g + 6 && dz % 6 == 3 && (dx == 0 || dx == w - 1) ? "orange_stained_glass" : "white_concrete"));
                b.set(x + dx, g + 10 + Math.min(dx, w - 1 - dx) / 3, z + dz, mc("red_terracotta"));
            }
        // the front: a curved gable above the door with the bell in an arch
        int fz = z + d - 1;
        for (int dx = 0; dx < w; dx++) {
            int top = g + 10 + (int) Math.round(8 * Math.sqrt(Math.max(0, 1 - Math.pow((dx - w / 2.0) / (w / 2.0), 2))));
            for (int y = g + 10; y <= top; y++) b.set(x + dx, y, fz, mc("white_concrete"));
        }
        for (int y = g + 13; y <= g + 15; y++) for (int dx = -1; dx <= 1; dx++) b.set(x + w / 2 + dx, y, fz, CityBuilder.AIR);
        b.set(x + w / 2, g + 15, fz, mc("bell[attachment=ceiling]"));
        for (int y = g + 19; y <= g + 22; y++) b.set(x + w / 2, y, fz, mc("dark_oak_fence"));
        b.set(x + w / 2 - 1, g + 21, fz, mc("dark_oak_fence"));
        b.set(x + w / 2 + 1, g + 21, fz, mc("dark_oak_fence"));
        for (int y = g + 1; y <= g + 4; y++) for (int dx = -1; dx <= 1; dx++) b.set(x + w / 2 + dx, y, fz, y == g + 4 ? mc("white_concrete") : CityBuilder.AIR);
        for (int dz = 0; dz < d - 4; dz += 4) for (int dx = 4; dx < w - 4; dx += 6) b.set(x + dx, g + 1, z + dz + 2, mc("spruce_stairs[facing=south]"));
        shops++;
    }

    /** The water tower: a round tank on four legs with the town's name round it. */
    static void waterTower(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int[] l : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) for (int y = g + 1; y <= g + 20; y++) b.set(cx + l[0], y, cz + l[1], mc("iron_bars"));
        for (int y = g + 20; y <= g + 30; y++)
            for (int dx = -7; dx <= 7; dx++)
                for (int dz = -7; dz <= 7; dz++) {
                    double d = Math.hypot(dx, dz);
                    int r = y > g + 28 ? 7 - (y - g - 28) * 3 : 7;
                    if (d <= r + 0.4 && (d > r - 1 || y == g + 20 || y >= g + 29)) b.set(cx + dx, y, cz + dz, mc("light_gray_concrete"));
                }
        Districts.sign(b, "DUSTWATER", cx, g + 27, cz + 8, Direction.SOUTH, 1, mc("blue_concrete"));
    }

    /** A windpump: a lattice tower with a little wheel of blades and a tail, a trough below. */
    static void windpump(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int y = g + 1; y <= g + 14; y++) {
            int s = Math.max(0, 3 - (y - g) / 5);
            for (int[] c : new int[][]{{-s, -s}, {s, -s}, {-s, s}, {s, s}}) b.set(cx + c[0], y, cz + c[1], mc("iron_bars"));
        }
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6;
            for (int t = 1; t <= 4; t++) b.set(cx + (int) Math.round(Math.cos(a) * t), g + 16 + (int) Math.round(Math.sin(a) * t), cz - 1, mc("iron_trapdoor"));
        }
        for (int t = 1; t <= 5; t++) b.set(cx, g + 16, cz + t, mc(t == 5 ? "red_concrete" : "iron_bars"));
        for (int dx = 2; dx <= 7; dx++) for (int dz = -1; dz <= 1; dz++) b.set(cx + dx, g + 1, cz + dz, mc(dz == 0 && dx > 2 && dx < 7 ? "water" : "spruce_planks"));
    }

    /** The drive-in: the big white screen on its frame, the rows of speaker posts in front, the snack shack. */
    static void driveIn(BuildQueue.Builder b, int x, int z, int g) {
        for (int dx = 0; dx < 70; dx++) for (int y = g + 4; y <= g + 30; y++) b.set(x + dx, y, z + 90, mc(y == g + 4 || y == g + 30 || dx == 0 || dx == 69 ? "gray_concrete" : "white_concrete"));
        for (int dx = 0; dx < 70; dx += 6) for (int y = g + 1; y < g + 30; y++) b.set(x + dx, y, z + 91, mc("spruce_planks"));
        for (int row = 0; row < 6; row++)
            for (int dx = 4; dx < 68; dx += 6) {
                int rz = z + 78 - row * 10;
                b.set(x + dx, g + 1, z + rz - z, mc("iron_bars"));
                b.set(x + dx, g + 2, z + rz - z, mc("black_concrete"));
                speakers++;
            }
        for (int dx = 28; dx < 42; dx++) for (int dz = 6; dz < 14; dz++) for (int y = g + 1; y <= g + 4; y++)
            if (dx == 28 || dx == 41 || dz == 6 || dz == 13) b.set(x + dx, y, z + dz, mc(y == g + 2 && dz == 13 ? "glass" : "yellow_terracotta"));
        Districts.sign(b, "DRIVE-IN", x + 35, g + 28, z + 89, Direction.NORTH, 2, mc("red_concrete"));
    }

    /** Adobe houses in the streets behind the road: rounded walls, a flat roof with a low parapet, log ends, a door. */
    static void adobeHouses(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(9);
        String[] walls = {"terracotta", "white_terracotta", "orange_terracotta", "brown_terracotta"};
        for (int lx = 60; lx < W - 70; lx += 26)
            for (int lz : new int[]{ROAD_Z - 120, ROAD_Z - 90, ROAD_Z + 80, ROAD_Z + 110, ROAD_Z + 140}) {
                if (clearOf(lx, lz, 20)) continue;
                int w = 12 + r.nextInt(6), d = 10 + r.nextInt(4), h = 4 + r.nextInt(2);
                BlockState wall = mc(walls[r.nextInt(walls.length)]);
                for (int dx = 0; dx < w; dx++)
                    for (int dz = 0; dz < d; dz++) {
                        boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                        boolean corner = (dx == 0 || dx == w - 1) && (dz == 0 || dz == d - 1);
                        b.set(x0 + lx + dx, g, z0 + lz + dz, mc("terracotta"));
                        for (int y = g + 1; y <= g + h && edge && !corner; y++) b.set(x0 + lx + dx, y, z0 + lz + dz, y == g + 2 && (dx + dz) % 4 == 2 ? mc("glass_pane") : wall);
                        b.set(x0 + lx + dx, g + h + 1, z0 + lz + dz, edge && !corner ? wall : mc("terracotta"));
                    }
                // the log ends (vigas) poking out under the roof
                for (int dx = 1; dx < w - 1; dx += 2) b.set(x0 + lx + dx, g + h, z0 + lz - 1, mc("stripped_spruce_log[axis=z]"));
                for (int y = g + 1; y <= g + 2; y++) b.set(x0 + lx + w / 2, y, z0 + lz + d - 1, mc("dark_oak_door[half=" + (y == g + 1 ? "lower" : "upper") + ",facing=south]"));
                adobes++;
            }
    }

    /** Is a spot near something already built (the road's buildings, the buttes, the drive-in, the tower)? */
    static boolean clearOf(int lx, int lz, int pad) {
        int[][] taken = {{150, ROAD_Z - 40, 230, ROAD_Z - 10}, {280, ROAD_Z + 14, 370, ROAD_Z + 66}, {210, ROAD_Z - 38, 240, ROAD_Z - 10}, {90, ROAD_Z + 14, 120, ROAD_Z + 32},
            {400, ROAD_Z - 38, 430, ROAD_Z - 20}, {330, ROAD_Z - 70, 352, ROAD_Z - 36}, {110, 100, 130, 120}, {430, 280, 450, 300}, {150, 280, 220, 372}};
        for (int[] t : taken) if (lx + pad > t[0] && lx < t[2] && lz + pad > t[1] && lz < t[3]) return true;
        for (int[] bt : BUTTES) if (Math.hypot(lx + pad / 2.0 - bt[0], lz + pad / 2.0 - bt[1]) < bt[2] + 18) return true;
        return Math.abs(lz - ROAD_Z) < 14 || lz + pad > ROAD_Z - 12 && lz < ROAD_Z + 12;
    }

    /** Cactus, dead bushes and tumbleweeds, scattered wherever's open. */
    static void desertPlants(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 4; lx < W - 4; lx += 9)
            for (int lz = 4; lz < D - 4; lz += 9) {
                long h = Countryside.hash(lx * 3 + 1, lz * 5 + 2);
                int x = lx + (int) (h % 5), z = lz + (int) ((h >>> 4) % 5);
                if (clearOf(x - 2, z - 2, 5)) continue;
                int kind = (int) ((h >>> 9) % 6);
                if (kind < 2) {
                    int tall = 2 + (int) ((h >>> 12) % 3);
                    for (int y = g + 1; y <= g + tall; y++) b.set(x0 + x, y, z0 + z, mc("cactus"));
                    cacti++;
                } else if (kind < 4) b.set(x0 + x, g + 1, z0 + z, mc("dead_bush"));
                else if (kind == 4) b.set(x0 + x, g + 1, z0 + z, CityBuilder.leaves("jungle_leaves")); // (a tumbleweed, sort of)
            }
    }
}
