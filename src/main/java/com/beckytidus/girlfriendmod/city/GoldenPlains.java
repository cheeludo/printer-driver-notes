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
 * Golden Plains: farm country as far as you can see. Dirt roads cut it into sixteen big parcels: fields of wheat in
 * long rows with irrigation channels, sunflowers, pumpkins, melons, carrots, potatoes and beetroot, an apple orchard,
 * a hay meadow with bales, a pasture with a pond and cows, sheep and horses; three farmsteads (a white farmhouse, a big
 * red barn, silos and grain bins, a machine shed); a Dutch windmill; the grain elevator by the crossroads; tractors.
 * <p>
 * From the corner (x east, z south): roads along z = 130, 260, 390 and x = 160, 320, 480 (six wide), parcels between.
 */
public final class GoldenPlains {
    public static final int W = 640, D = 520;
    static final int[] RX = {160, 320, 480}, RZ = {130, 260, 390};
    /** What's on each parcel (by column then row of the 4 x 4). */
    static final String[][] PARCELS = {
        {"farmstead", "wheat", "pasture", "wheat"},
        {"pumpkins", "elevator", "carrots", "farmstead"},
        {"windmill", "wheat", "orchard", "potatoes"},
        {"sunflowers", "farmstead", "beetroot", "hay"}};
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int crops, farmsteads, animals, tractors, trees;

    private GoldenPlains() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** A parcel's corner and size (x0, z0, w, d), inside the roads. */
    static int[] parcel(int col, int row) {
        int[] xs = {0, RX[0] + 4, RX[1] + 4, RX[2] + 4, W}, zs = {0, RZ[0] + 4, RZ[1] + 4, RZ[2] + 4, D};
        int px0 = xs[col] + (col == 0 ? 4 : 0), pz0 = zs[row] + (row == 0 ? 4 : 0);
        int px1 = (col == 3 ? W - 4 : RX[col] - 4), pz1 = (row == 3 ? D - 4 : RZ[row] - 4);
        return new int[]{px0, pz0, px1 - px0, pz1 - pz0};
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        crops = farmsteads = trees = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 50, mc("grass_block"));
        steps.add(b -> roads(b, x0, z0, g));
        for (int col = 0; col < 4; col++)
            for (int row = 0; row < 4; row++) {
                int[] pc = parcel(col, row);
                String what = PARCELS[col][row];
                int px = x0 + pc[0], pz = z0 + pc[1], pw = pc[2], pd = pc[3];
                steps.add(b -> {
                    switch (what) {
                        case "farmstead" -> {
                            field(b, px, pz + 60, pw, pd - 60, g, "wheat[age=7]");
                            farmstead(b, px + 10, pz + 6, g);
                            farmsteads++;
                        }
                        case "elevator" -> {
                            field(b, px, pz, pw - 60, pd, g, "carrots[age=7]");
                            elevator(b, px + pw - 50, pz + pd - 60, g);
                        }
                        case "windmill" -> {
                            field(b, px, pz + 50, pw, pd - 50, g, "wheat[age=7]");
                            windmill(b, px + pw / 2, pz + 24, g);
                        }
                        case "pasture" -> pasture(b, px, pz, pw, pd, g);
                        case "orchard" -> orchard(b, px, pz, pw, pd, g);
                        case "hay" -> hay(b, px, pz, pw, pd, g);
                        case "sunflowers" -> sunflowers(b, px, pz, pw, pd, g);
                        case "pumpkins" -> gourds(b, px, pz, pw, pd, g);
                        case "carrots" -> field(b, px, pz, pw, pd, g, "carrots[age=7]");
                        case "potatoes" -> field(b, px, pz, pw, pd, g, "potatoes[age=7]");
                        case "beetroot" -> field(b, px, pz, pw, pd, g, "beetroots[age=3]");
                        default -> field(b, px, pz, pw, pd, g, "wheat[age=7]");
                    }
                });
            }
        steps.add(b -> {
            for (int x = x0 + W / 2 - 40; x <= x0 + W / 2 + 40; x++) for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z0 + D - 2, mc(y == g + 1 || y == g + 7 ? "oak_log[axis=x]" : "yellow_terracotta"));
            Districts.sign(b, "GOLDEN PLAINS", x0 + W / 2, g + 6, z0 + D - 1, Direction.SOUTH, 1, mc("brown_concrete"));
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            life(level, x0, z0, g);
            Districts.save(level, "plains", new BlockPos(x0 + RX[1] + 8, g + 1, z0 + D - 6), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Dirt roads (packed, worn down the middle) with fence posts along them, and the ways in from each side. */
    static void roads(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + W; x++) for (int z : RZ) for (int dz = -3; dz <= 3; dz++) b.set(x, g, z0 + z + dz, mc(Math.abs(dz) == 1 ? "coarse_dirt" : "dirt_path"));
        for (int z = z0; z < z0 + D; z++) for (int x : RX) for (int dx = -3; dx <= 3; dx++) b.set(x0 + x + dx, g, z, mc(Math.abs(dx) == 1 ? "coarse_dirt" : "dirt_path"));
        for (int x = x0; x < x0 + W; x += 6) for (int z : RZ) for (int side : new int[]{-4, 4}) b.set(x, g + 1, z0 + z + side, mc("oak_fence"));
        for (int z = z0; z < z0 + D; z += 6) for (int x : RX) for (int side : new int[]{-4, 4}) b.set(x0 + x + side, g + 1, z, mc("oak_fence"));
    }

    /** A field: rows of a crop on farmland, a water channel every ninth row, a scarecrow in the middle. */
    static void field(BuildQueue.Builder b, int x, int z, int w, int d, int g, String crop) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            if (dz % 9 == 4) {
                b.set(x + dx, g, z + dz, mc("water"));
                continue;
            }
            b.set(x + dx, g, z + dz, mc("farmland[moisture=7]"));
            b.set(x + dx, g + 1, z + dz, mc(crop));
            crops++;
        }
        int cx = x + w / 2, cz = z + d / 2 + (d / 2 % 9 == 4 ? 1 : 0);
        b.set(cx, g, cz, mc("dirt"));
        b.set(cx, g + 1, cz, mc("oak_fence"));
        b.set(cx, g + 2, cz, mc("hay_block"));
        b.set(cx - 1, g + 2, cz, mc("oak_fence"));
        b.set(cx + 1, g + 2, cz, mc("oak_fence"));
        b.set(cx, g + 3, cz, mc("carved_pumpkin[facing=south]"));
    }

    static void sunflowers(BuildQueue.Builder b, int x, int z, int w, int d, int g) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean row = dz % 3 != 2;
            b.set(x + dx, g, z + dz, mc(row ? "grass_block" : "coarse_dirt"));
            if (row) {
                b.set(x + dx, g + 1, z + dz, mc("sunflower[half=lower]"));
                b.set(x + dx, g + 2, z + dz, mc("sunflower[half=upper]"));
                crops++;
            }
        }
    }

    /** Pumpkins on one half, melons on the other: stems in rows on farmland, the fruit on the grass beside them. */
    static void gourds(BuildQueue.Builder b, int x, int z, int w, int d, int g) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean melon = dx >= w / 2;
            int k = dz % 4;
            if (k == 0) {
                b.set(x + dx, g, z + dz, mc("water"));
                continue;
            }
            if (k == 1) {
                b.set(x + dx, g, z + dz, mc("farmland[moisture=7]"));
                b.set(x + dx, g + 1, z + dz, mc(melon ? "melon_stem[age=7]" : "pumpkin_stem[age=7]"));
                continue;
            }
            b.set(x + dx, g, z + dz, mc("grass_block"));
            if ((Countryside.hash(x + dx, z + dz) & 3) == 0) {
                b.set(x + dx, g + 1, z + dz, mc(melon ? "melon" : "pumpkin"));
                crops++;
            }
        }
    }

    /** An apple orchard: rows of small round trees, blossom among the leaves, a ladder and baskets. */
    static void orchard(BuildQueue.Builder b, int x, int z, int w, int d, int g) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) b.set(x + dx, g, z + dz, mc((dx % 8 == 4) ? "dirt_path" : "grass_block"));
        for (int dx = 4; dx < w - 3; dx += 8)
            for (int dz = 4; dz < d - 3; dz += 7) {
                int tx = x + dx, tz = z + dz;
                for (int y = g + 1; y <= g + 3; y++) b.set(tx, y, tz, mc("oak_log"));
                for (int ox = -2; ox <= 2; ox++) for (int oy = 0; oy <= 2; oy++) for (int oz = -2; oz <= 2; oz++) {
                    if (ox * ox + oz * oz + (oy - 1) * (oy - 1) * 2 > 6) continue;
                    if (ox == 0 && oz == 0 && oy < 1) continue;
                    long h = Countryside.hash(tx + ox * 7L, tz + oz * 13L + oy);
                    b.set(tx + ox, g + 3 + oy, tz + oz, CityBuilder.leaves(h % 4 == 0 ? "flowering_azalea_leaves" : "oak_leaves"));
                }
                trees++;
            }
        for (int dz = 6; dz < d - 6; dz += 21) {
            b.set(x + 8, g + 1, z + dz, mc("barrel[facing=up]"));
            b.set(x + 9, g + 1, z + dz, mc("composter"));
        }
    }

    /** The hay meadow: long grass, rows of round bales. */
    static void hay(BuildQueue.Builder b, int x, int z, int w, int d, int g) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            long h = Countryside.hash(x + dx, z + dz);
            b.set(x + dx, g, z + dz, mc("grass_block"));
            if (dx % 14 == 7 && dz % 10 == 5) b.set(x + dx, g + 1, z + dz, mc("hay_block"));
            else if (h % 3 == 0) b.set(x + dx, g + 1, z + dz, mc("short_grass"));
            else if (h % 29 == 0) {
                b.set(x + dx, g + 1, z + dz, mc("tall_grass[half=lower]"));
                b.set(x + dx, g + 2, z + dz, mc("tall_grass[half=upper]"));
            }
        }
    }

    /** The pasture: fenced grass, a pond with reeds, a water trough and a shelter. */
    static void pasture(BuildQueue.Builder b, int x, int z, int w, int d, int g) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("grass_block"));
            if (edge && !(dz == d - 1 && dx > w / 2 - 3 && dx < w / 2 + 3)) b.set(x + dx, g + 1, z + dz, mc("oak_fence"));
            else if (Countryside.hash(x + dx, z + dz) % 5 == 0) b.set(x + dx, g + 1, z + dz, mc("short_grass"));
        }
        int cx = x + w / 3, cz = z + d / 2;
        for (int dx = -12; dx <= 12; dx++) for (int dz = -8; dz <= 8; dz++) {
            double e = dx * dx / 144.0 + dz * dz / 64.0;
            if (e < 1) {
                b.set(cx + dx, g - 1, cz + dz, mc("clay"));
                b.set(cx + dx, g, cz + dz, mc("water"));
                b.set(cx + dx, g + 1, cz + dz, CityBuilder.AIR);
            } else if (e < 1.3 && Countryside.hash(cx + dx, cz + dz) % 4 == 0) {
                b.set(cx + dx, g + 1, cz + dz, mc("sugar_cane"));
                b.set(cx + dx, g + 2, cz + dz, mc("sugar_cane"));
            }
        }
        for (int k = 0; k < 5; k++) b.set(x + w - 20 + k, g + 1, z + 10, mc("water_cauldron[level=3]"));
        int sx = x + w - 30, sz = z + d - 24;
        for (int dx = 0; dx < 12; dx++) for (int dz = 0; dz < 8; dz++) {
            boolean post = (dx == 0 || dx == 11) && (dz == 0 || dz == 7);
            if (post) for (int y = g + 1; y <= g + 3; y++) b.set(sx + dx, y, sz + dz, mc("spruce_log"));
            b.set(sx + dx, g + 4, sz + dz, mc("spruce_slab"));
        }
    }

    /**
     * A farmstead (90 by 50): the white farmhouse with its porch, the big red barn with a gambrel roof, two silos, a
     * row of round grain bins, the machine shed, a gravel yard between.
     */
    static void farmstead(BuildQueue.Builder b, int x, int z, int g) {
        for (int dx = 0; dx < 120; dx++) for (int dz = 0; dz < 50; dz++) b.set(x + dx, g, z + dz, mc(dx > 26 && dx < 40 || dz > 40 ? "gravel" : "grass_block"));
        // the farmhouse
        int hx = x + 2, hz = z + 6, w = 22, d = 14;
        Estates.storey(b, hx, hz, g, w, d, 5, mc("white_terracotta"), mc("glass_pane"), mc("oak_planks"), 4);
        Estates.storey(b, hx, hz, g + 5, w, d, 4, mc("white_terracotta"), mc("glass_pane"), mc("oak_planks"), 4);
        Estates.gable(b, hx, hz, g + 9, w, d, "dark_oak_stairs", mc("white_terracotta"));
        for (int dx = 0; dx < w; dx++) for (int k = 1; k <= 3; k++) b.set(hx + dx, g, hz + d - 1 + k, mc("spruce_planks"));
        for (int dx = 0; dx < w; dx += 5) for (int y = g + 1; y <= g + 4; y++) b.set(hx + dx, y, hz + d + 2, mc("white_concrete"));
        for (int dx = 0; dx < w; dx++) b.set(hx + dx, g + 5, hz + d + 2, mc("dark_oak_slab"));
        b.set(hx + w / 2, g + 1, hz + d - 1, mc("oak_door[half=lower,facing=south]"));
        b.set(hx + w / 2, g + 2, hz + d - 1, mc("oak_door[half=upper,facing=south]"));
        for (int y = g + 9; y <= g + 16; y++) b.set(hx + 4, y, hz + d / 2, mc("bricks"));
        // the red barn
        int bx = x + 42, bz = z + 2, bw = 26, bd = 34;
        for (int dx = 0; dx < bw; dx++) for (int dz = 0; dz < bd; dz++) {
            boolean edge = dx == 0 || dx == bw - 1 || dz == 0 || dz == bd - 1;
            b.set(bx + dx, g, bz + dz, mc("stripped_oak_wood"));
            for (int y = g + 1; y <= g + 8; y++) b.set(bx + dx, y, bz + dz, edge ? mc((dx == 0 || dx == bw - 1) && (dz == 0 || dz == bd - 1) ? "white_concrete" : "red_terracotta") : CityBuilder.AIR);
        }
        for (int dz = -1; dz <= bd; dz++) {
            for (int k = 0; k < 4; k++) {
                b.set(bx - 1 + k, g + 9 + k * 2, bz + dz, mc("red_nether_bricks"));
                b.set(bx - 1 + k, g + 10 + k * 2, bz + dz, mc("red_nether_bricks"));
                b.set(bx + bw - k, g + 9 + k * 2, bz + dz, mc("red_nether_bricks"));
                b.set(bx + bw - k, g + 10 + k * 2, bz + dz, mc("red_nether_bricks"));
            }
            for (int k = 3; k < bw - 3; k++) b.set(bx + k, g + 16 + (k > 5 && k < bw - 6 ? 1 : 0), bz + dz, mc("red_nether_bricks"));
        }
        for (int dz : new int[]{0, bd - 1}) for (int k = 0; k < bw; k++) for (int y = g + 9; y <= g + 16; y++)
            if (y < g + 9 + 2 * Math.min(k, bw - 1 - k) + 1) b.set(bx + k, y, bz + dz, mc("red_terracotta"));
        for (int dx = 8; dx < 18; dx++) for (int y = g + 1; y <= g + 7; y++) b.set(bx + dx, y, bz + bd - 1, y <= g + 6 ? CityBuilder.AIR : mc("white_concrete"));
        for (int dx = 7; dx < 19; dx++) b.set(bx + dx, g + 7, bz + bd - 1, mc("white_concrete"));
        for (int dx = 3; dx < bw - 3; dx += 3) for (int dz = 3; dz < bd - 3; dz += 5) b.set(bx + dx, g + 1, bz + dz, mc("hay_block"));
        // two silos and the grain bins
        for (int[] s : new int[][]{{bx + bw + 5, bz + 6}, {bx + bw + 5, bz + 17}}) {
            Shapes.cylinder(b, s[0], g + 1, s[1], 4, 24, mc("light_gray_concrete"), true);
            Shapes.dome(b, s[0], g + 25, s[1], 4, 0.8, mc("iron_block"));
        }
        for (int i = 0; i < 3; i++) {
            int cx = bx + bw + 18 + i * 10, cz = bz + 12;
            Shapes.cylinder(b, cx, g + 1, cz, 4, 8, mc("iron_block"), true);
            Shapes.cone(b, cx, g + 9, cz, 4.5, 3, mc("light_gray_concrete"), 1);
        }
        // the machine shed, open-fronted
        int mx = x + 84, mz = z + 26;
        for (int dx = 0; dx < 30; dx++) for (int dz = 0; dz < 14; dz++) {
            boolean back = dz == 0, side = dx == 0 || dx == 29;
            for (int y = g + 1; y <= g + 6; y++) if (back || side) b.set(mx + dx, y, mz + dz, mc("light_gray_terracotta"));
            b.set(mx + dx, g + 7, mz + dz, mc("iron_block"));
        }
    }

    /** A Dutch windmill: a tapering brick tower, a gallery round it, a thatched cap and four big lattice sails. */
    static void windmill(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int y = 0; y < 22; y++) {
            double r = 7 - y * 0.16;
            Shapes.ring(b, cx, g + 1 + y, cz, r, mc(y < 6 ? "stone_bricks" : "bricks"));
        }
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double d = Math.hypot(dx, dz);
            if (d <= 9 && d > 5) b.set(cx + dx, g + 8, cz + dz, mc("spruce_slab[type=top]"));
            if (d <= 9 && d > 8.2) b.set(cx + dx, g + 9, cz + dz, mc("spruce_fence"));
        }
        Shapes.cone(b, cx, g + 23, cz, 5, 7, mc("hay_block"), 1);
        b.set(cx, g + 3, cz + 7, CityBuilder.AIR);
        b.set(cx, g + 2, cz + 7, CityBuilder.AIR);
        // the sails on the south face, an X of lattice arms
        int hz = cz + 7, hy = g + 20;
        b.set(cx, hy, hz, mc("dark_oak_log[axis=z]"));
        b.set(cx, hy, hz + 1, mc("dark_oak_log[axis=z]"));
        for (int arm = 0; arm < 4; arm++) {
            double a = Math.toRadians(45 + arm * 90);
            for (int k = 1; k <= 14; k++) {
                int px = cx + (int) Math.round(Math.cos(a) * k), py = hy + (int) Math.round(Math.sin(a) * k);
                b.set(px, py, hz + 1, mc("dark_oak_fence"));
                if (k > 3) {
                    double nx = -Math.sin(a), ny = Math.cos(a);
                    for (int s = 1; s <= 3; s++) {
                        int qx = cx + (int) Math.round(Math.cos(a) * k + nx * s), qy = hy + (int) Math.round(Math.sin(a) * k + ny * s);
                        b.set(qx, qy, hz + 1, mc(k % 3 == 0 || s == 3 ? "dark_oak_fence" : "white_wool"));
                    }
                }
            }
        }
    }

    /** The grain elevator: a row of tall concrete silos, the headhouse tower above them, a loading shed with a truck bay. */
    static void elevator(BuildQueue.Builder b, int x, int z, int g) {
        for (int i = 0; i < 4; i++) for (int j = 0; j < 2; j++) {
            int cx = x + 6 + i * 9, cz = z + 6 + j * 9;
            Shapes.cylinder(b, cx, g + 1, cz, 4.5, 34, mc("white_concrete"), true);
            Shapes.disc(b, cx, g + 35, cz, 4.5, mc("light_gray_concrete"));
        }
        Districts.box(b, x + 14, g + 35, z + 4, x + 24, g + 46, z + 14, mc("light_gray_concrete"));
        for (int y = g + 38; y <= g + 44; y += 3) for (int dx = x + 15; dx <= x + 23; dx += 2) b.set(dx, y, z + 3, mc("glass"));
        Districts.sign(b, "GRAIN", x + 19, g + 33, z + 1, Direction.SOUTH, 1, mc("red_concrete"));
        for (int dx = 0; dx < 40; dx++) for (int dz = 22; dz < 40; dz++) b.set(x + dx, g, z + dz, mc("gray_concrete"));
        for (int dx = 4; dx < 22; dx++) for (int dz = 24; dz < 34; dz++) {
            boolean post = (dx == 4 || dx == 21) && (dz == 24 || dz == 33);
            if (post) for (int y = g + 1; y <= g + 6; y++) b.set(x + dx, y, z + dz, mc("iron_block"));
            b.set(x + dx, g + 7, z + dz, mc("iron_block"));
        }
    }

    private static void life(ServerLevel level, int x0, int z0, int g) {
        Random r = new Random(x0 * 7L + z0);
        animals = 0;
        int[] pc = parcel(0, 2);
        Object[][] herds = {{EntityTypes.COW, 10}, {EntityTypes.SHEEP, 8}, {EntityTypes.HORSE, 4}, {EntityTypes.CHICKEN, 6}};
        for (Object[] h : herds) {
            @SuppressWarnings("unchecked")
            EntityType<? extends net.minecraft.world.entity.Mob> type = (EntityType<? extends net.minecraft.world.entity.Mob>) h[0];
            for (int i = 0; i < (int) h[1]; i++) {
                var m = type.create(level, EntitySpawnReason.STRUCTURE);
                if (m == null) continue;
                m.snapTo(x0 + pc[0] + pc[2] / 2.0 + 20 + r.nextInt(pc[2] / 2 - 25), g + 1, z0 + pc[1] + 10 + r.nextInt(pc[3] - 20), r.nextFloat() * 360, 0);
                m.setPersistenceRequired();
                if (level.addFreshEntity(m)) animals++;
            }
        }
        tractors = 0;
        int[][] at = {{RX[0] + 8, 60}, {RX[1] - 8, 200}, {RX[2] + 8, 330}, {RX[1] + 8, 470}};
        for (int[] t : at) {
            CarEntity c = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR, level);
            c.snapTo(x0 + t[0] + 0.5, g + 1, z0 + t[1] + 0.5, r.nextInt(4) * 90, 0);
            c.setColor(r.nextBoolean() ? DyeColor.GREEN : DyeColor.RED);
            if (level.addFreshEntity(c)) tractors++;
        }
    }
}
