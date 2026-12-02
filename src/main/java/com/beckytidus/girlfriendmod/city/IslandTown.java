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
 * The island towns, out at sea in the middle of their own islands (the land draws the island round them: hills, trees
 * and a beach all round). Two of them, each its own look:
 * <ul>
 * <li>Isla Azure: a whitewashed Mediterranean town. White cube houses with blue doors and shutters, some with blue
 * domes, flowers spilling over the walls, a white church with a big blue dome and a bell tower on the square, and a
 * row of round white windmills on the hill.</li>
 * <li>Palm Cay: a tropical town in pastel colours. Painted houses with tin roofs and porches, palms everywhere, the
 * Palm Cay Resort on the square with its pool and a tiki bar.</li>
 * </ul>
 * Both: a grid of lanes (a ring round the edge and two each way), eight blocks of houses round gardens, the square in
 * the middle with a fountain and cafe tables, the name at the way in.
 */
public final class IslandTown {
    public static final int W = 420, D = 360;
    /** The lanes: where each starts (x, then z), 6 wide. */
    public static final int[] XS = {10, 137, 277, 404}, ZS = {10, 117, 237, 344};
    public static final int LANE = 6;
    public static BlockPos lastOrigin;
    public static int houses, domes, windmills, palms, landmarks;

    private IslandTown() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    public static String title(String id) {
        return id.equals("isla_azure") ? "ISLA AZURE" : "PALM CAY";
    }

    public static void build(ServerLevel level, ServerPlayer p, String id, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        houses = domes = windmills = palms = landmarks = 0;
        boolean azure = id.equals("isla_azure");
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> lanes(b, x0, z0, g, azure));
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++) {
                if (i == 1 && j == 1) continue;
                int bi = i, bj = j;
                steps.add(b -> block(b, x0, z0, g, azure, bi, bj));
            }
        steps.add(b -> square(b, x0, z0, g, azure));
        steps.add(b -> gate(b, x0, z0, g, id));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + W / 2, g + 1, z0 + 228);
            Districts.save(level, id, spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    static boolean lane(int lx, int lz) {
        for (int x : XS) if (lx >= x && lx < x + LANE && lz >= ZS[0] && lz < ZS[3] + LANE) return true;
        for (int z : ZS) if (lz >= z && lz < z + LANE && lx >= XS[0] && lx < XS[3] + LANE) return true;
        return false;
    }

    /** The lanes: whitewashed stone edged in white (Azure), or sandy paths edged in coral stone (Palm Cay). */
    static void lanes(BuildQueue.Builder b, int x0, int z0, int g, boolean azure) {
        for (int lx = 0; lx < W; lx++)
            for (int lz = 0; lz < D; lz++) {
                if (!lane(lx, lz)) continue;
                boolean edge = !lane(lx - 1, lz) || !lane(lx + 1, lz) || !lane(lx, lz - 1) || !lane(lx, lz + 1);
                long h = Countryside.hash(lx * 13L, lz * 7L);
                String top = azure ? (edge ? "white_concrete" : h % 5 == 0 ? "stone" : "smooth_stone") : (edge ? "cut_sandstone" : h % 6 == 0 ? "sand" : "smooth_sandstone");
                b.set(x0 + lx, g, z0 + lz, mc(top));
            }
    }

    /** One block of houses: a row facing each lane round it, a garden in the middle with trees (and a pool or two). */
    static void block(BuildQueue.Builder b, int x0, int z0, int g, boolean azure, int i, int j) {
        int bx0 = XS[i] + LANE + 1, bx1 = XS[i + 1] - 2, bz0 = ZS[j] + LANE + 1, bz1 = ZS[j + 1] - 2;
        int lot = 15, d = 12;
        for (int x = bx0; x + 13 <= bx1; x += lot) {
            house(b, x0 + x, z0 + bz0, g, 13, d, Direction.NORTH, azure);
            house(b, x0 + x, z0 + bz1 - d + 1, g, 13, d, Direction.SOUTH, azure);
        }
        for (int z = bz0 + lot; z + 13 <= bz1 - lot; z += lot) {
            house(b, x0 + bx0, z0 + z, g, d, 13, Direction.WEST, azure);
            house(b, x0 + bx1 - d + 1, z0 + z, g, d, 13, Direction.EAST, azure);
        }
        // the garden: trees, a little pool in some
        int gx0 = bx0 + d + 3, gx1 = bx1 - d - 3, gz0 = bz0 + d + 3, gz1 = bz1 - d - 3;
        if (azure && i == 0 && j == 0) {
            windmills(b, x0, z0, g); // (on the hill at the north-west, in this block's garden)
            return;
        }
        for (int x = gx0 + 4; x < gx1 - 2; x += 11)
            for (int z = gz0 + 4; z < gz1 - 2; z += 11) {
                long h = Countryside.hash(x * 5L + i, z * 3L + j);
                if (azure) Shapes.tree(b, x0 + x, g + 1, z0 + z, 4 + (int) (h % 3), h % 2 == 0 ? "oak_leaves" : "azalea_leaves", "oak_log");
                else {
                    Shapes.palm(b, x0 + x, g + 1, z0 + z, 8 + (int) (h % 4));
                    palms++;
                }
            }
        if ((i + j) % 2 == 0) Estates.pool(b, x0 + (gx0 + gx1) / 2 - 8, z0 + (gz0 + gz1) / 2 - 3, g, 16, 6, azure ? "white_concrete" : "smooth_sandstone");
    }

    /**
     * A house facing a lane. Azure: a white cube (one floor or two), blue door and shutters, a flat roof with a low wall,
     * now and then a blue dome, flowers spilling over the top. Palm Cay: a painted house with white trim, a porch, a tin
     * hip roof.
     */
    static void house(BuildQueue.Builder b, int x, int z, int g, int w, int d, Direction face, boolean azure) {
        long h = Countryside.hash(x * 11L, z * 17L);
        int floors = h % 3 == 0 ? 2 : 1, top = g + floors * 5;
        if (azure) {
            Estates.storey(b, x, z, g, w, d, 5, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_stone"), 3);
            if (floors == 2) Estates.storey(b, x, z, g + 5, w, d, 5, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_stone"), 3);
            Districts.box(b, x, top, z, x + w - 1, top, z + d - 1, mc("white_concrete"));
            for (int dx = 0; dx < w; dx++) {
                b.set(x + dx, top + 1, z, mc("white_concrete"));
                b.set(x + dx, top + 1, z + d - 1, mc("white_concrete"));
            }
            for (int dz = 0; dz < d; dz++) {
                b.set(x, top + 1, z + dz, mc("white_concrete"));
                b.set(x + w - 1, top + 1, z + dz, mc("white_concrete"));
            }
            if (h % 5 == 0) {
                Shapes.dome(b, x + w / 2, top + 1, z + d / 2, 3, 1.1, mc("blue_concrete"));
                domes++;
            }
            if (h % 4 == 1) for (int k = 0; k < Math.min(w, d); k++) {
                int[] at = along(x, z, w, d, face, k);
                b.set(at[0], top + 1, at[1], CityBuilder.leaves("flowering_azalea_leaves"));
                if (k % 2 == 0) b.set(at[0], top, at[1], CityBuilder.leaves("flowering_azalea_leaves"));
            }
        } else {
            String[] paints = {"pink_concrete", "light_blue_concrete", "yellow_concrete", "lime_concrete", "cyan_concrete", "orange_concrete", "white_concrete", "magenta_concrete"};
            String paint = paints[(int) ((h >>> 5) % paints.length)];
            Estates.storey(b, x, z, g, w, d, 5, mc(paint), mc("glass_pane"), mc("birch_planks"), 3);
            if (floors == 2) Estates.storey(b, x, z, g + 5, w, d, 5, mc(paint), mc("glass_pane"), mc("birch_planks"), 3);
            String[] roofs = {"cyan_terracotta", "red_terracotta", "white_terracotta", "light_gray_terracotta"};
            Estates.hip(b, x, z, top, w, d, mc(roofs[(int) ((h >>> 9) % roofs.length)]));
            // the porch: a white rail on posts along the front
            for (int k = 0; k < Math.max(w, d); k++) {
                int[] at = along(x, z, w, d, face, k);
                int ox = face.getStepX(), oz = face.getStepZ();
                if (k % 4 == 0) b.set(at[0] + ox, g + 1, at[1] + oz, mc("white_concrete"));
                else b.set(at[0] + ox, g + 1, at[1] + oz, mc("birch_fence"));
            }
        }
        // the door, in the middle of the front, a lantern by it
        int[] mid = along(x, z, w, d, face, (face.getAxis() == Direction.Axis.Z ? w : d) / 2);
        b.set(mid[0], g + 1, mid[1], CityBuilder.AIR);
        b.set(mid[0], g + 2, mid[1], CityBuilder.AIR);
        b.set(mid[0] + face.getStepX(), g + 3, mid[1] + face.getStepZ(), mc("lantern"));
        if (azure) b.set(mid[0], g + 3, mid[1], mc("blue_concrete"));
        houses++;
    }

    /** The k-th block along a house's front wall. */
    static int[] along(int x, int z, int w, int d, Direction face, int k) {
        return switch (face) {
            case NORTH -> new int[]{x + Math.min(k, w - 1), z};
            case SOUTH -> new int[]{x + Math.min(k, w - 1), z + d - 1};
            case WEST -> new int[]{x, z + Math.min(k, d - 1)};
            default -> new int[]{x + w - 1, z + Math.min(k, d - 1)};
        };
    }

    /** The square: paved, a fountain in the middle, cafe tables, and the town's landmark on the north side. */
    static void square(BuildQueue.Builder b, int x0, int z0, int g, boolean azure) {
        int sx0 = XS[1] + LANE, sx1 = XS[2] - 1, sz0 = ZS[1] + LANE, sz1 = ZS[2] - 1;
        for (int lx = sx0; lx <= sx1; lx++)
            for (int lz = sz0; lz <= sz1; lz++) {
                boolean band = (lx - sx0) % 10 == 0 || (lz - sz0) % 10 == 0;
                b.set(x0 + lx, g, z0 + lz, mc(azure ? (band ? "light_blue_terracotta" : "white_concrete") : (band ? "cut_sandstone" : "smooth_sandstone")));
            }
        int cx = x0 + W / 2, cz = z0 + 200;
        Shapes.disc(b, cx, g + 1, cz, 7, mc(azure ? "white_concrete" : "smooth_sandstone"));
        Shapes.disc(b, cx, g + 1, cz, 6, mc("water"));
        for (int y = g + 2; y <= g + 4; y++) b.set(cx, y, cz, mc(azure ? "white_concrete" : "smooth_sandstone"));
        b.set(cx, g + 5, cz, mc("water"));
        // cafe tables round the edges under umbrellas
        for (int k = 0; k < 6; k++) {
            int ux = x0 + sx0 + 12 + k * 20, uz = z0 + sz1 - 12;
            CoralBay.umbrella(b, ux, g, uz, azure ? (k % 2 == 0 ? "blue_wool" : "white_wool") : (k % 2 == 0 ? "orange_wool" : "lime_wool"));
        }
        if (azure) church(b, x0 + W / 2, z0 + sz0 + 6, g);
        else resort(b, x0 + W / 2, z0 + sz0 + 4, g);
        landmarks++;
    }

    /** Azure's church: white walls, a tall drum under a big blue dome with a cross, a bell tower with its own little dome. */
    static void church(BuildQueue.Builder b, int cx, int z, int g) {
        int w = 26, d = 34, x = cx - w / 2;
        Estates.storey(b, x, z, g, w, d, 12, mc("white_concrete"), mc("light_blue_stained_glass"), mc("smooth_quartz"), 4);
        Districts.box(b, x, g + 12, z, x + w - 1, g + 12, z + d - 1, mc("white_concrete"));
        Shapes.cylinder(b, cx, g + 13, z + d / 2, 8, 5, mc("white_concrete"), true);
        Shapes.dome(b, cx, g + 18, z + d / 2, 8, 1.05, mc("blue_concrete"));
        for (int y = g + 27; y <= g + 30; y++) b.set(cx, y, z + d / 2, mc("gold_block"));
        b.set(cx - 1, g + 29, z + d / 2, mc("gold_block"));
        b.set(cx + 1, g + 29, z + d / 2, mc("gold_block"));
        // the bell tower at the front corner
        int tx = x + w + 1, tz = z + d - 8;
        Estates.storey(b, tx, tz, g, 7, 7, 22, mc("white_concrete"), CityBuilder.AIR, mc("smooth_quartz"), 2);
        b.set(tx + 3, g + 21, tz + 3, mc("bell[attachment=ceiling]"));
        Districts.box(b, tx, g + 22, tz, tx + 6, g + 22, tz + 6, mc("white_concrete"));
        Shapes.dome(b, tx + 3, g + 23, tz + 3, 3, 1.2, mc("blue_concrete"));
        // the doors, facing the square
        Districts.box(b, cx - 1, g + 1, z + d - 1, cx + 1, g + 5, z + d - 1, CityBuilder.AIR);
        domes += 2;
    }

    /** Palm Cay Resort: five pastel floors with balconies, a pool on the square in front with loungers, palms, the tiki bar. */
    static void resort(BuildQueue.Builder b, int cx, int z, int g) {
        int w = 80, d = 26, x = cx - w / 2;
        for (int f = 0; f < 5; f++) Estates.storey(b, x, z, g + f * 5, w, d, 5, mc(f % 2 == 0 ? "light_blue_concrete" : "white_concrete"), mc("glass"), mc("birch_planks"), 4);
        Districts.box(b, x, g + 25, z, x + w - 1, g + 25, z + d - 1, mc("white_concrete"));
        for (int f = 1; f < 5; f++) for (int dx = 0; dx < w; dx++) {
            b.set(x + dx, g + f * 5, z + d, mc("smooth_quartz_slab"));
            b.set(x + dx, g + f * 5 + 1, z + d, mc("white_stained_glass_pane"));
        }
        for (int dx = 8; dx < w - 8; dx++) for (int y = g + 26; y <= g + 32; y++) b.set(x + dx, y, z + d - 2, mc("white_concrete"));
        Districts.sign(b, "PALM CAY RESORT", cx, g + 31, z + d - 1, Direction.SOUTH, 1, mc("orange_concrete"));
        Districts.box(b, cx - 2, g + 1, z + d - 1, cx + 1, g + 4, z + d - 1, CityBuilder.AIR);
        Estates.pool(b, cx - 20, z + d + 8, g, 18, 8, "smooth_sandstone");
        for (int k = 0; k < 6; k++) {
            Shapes.palm(b, cx - 34 + k * 14, g + 1, z + d + 4, 9 + k % 3);
            palms++;
        }
        SandyPoint.snackBar(b, cx + 6, z + d + 14, g - 1, "TIKI BAR", "orange_concrete", "yellow_concrete");
    }

    /** Azure's windmills on the hill at the north-west: round white towers, conical roofs, four sails each. */
    static void windmills(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int k = 0; k < 3; k++) {
            int cx = x0 + 40 + k * 32, cz = z0 + 60;
            Shapes.cylinder(b, cx, g + 1, cz, 4, 11, mc("white_concrete"), true);
            Shapes.cone(b, cx, g + 12, cz, 5, 5, mc("spruce_planks"), 1);
            Districts.box(b, cx, g + 1, cz + 4, cx, g + 3, cz + 4, CityBuilder.AIR);
            int hy = g + 10, hz = cz + 5;
            b.set(cx, hy, hz, mc("oak_log"));
            for (int s = 0; s < 4; s++) {
                double a = Math.toRadians(s * 90 + 20 * k);
                Shapes.line(b, cx, hy, hz, cx + Math.cos(a) * 9, hy + Math.sin(a) * 9, hz, 1, mc("oak_fence"));
                for (double t = 3; t <= 9; t += 0.5) {
                    double px = cx + Math.cos(a) * t, py = hy + Math.sin(a) * t;
                    double ox = -Math.sin(a) * 1.4, oy = Math.cos(a) * 1.4;
                    b.set((int) Math.floor(px + ox), (int) Math.floor(py + oy), hz, mc("white_wool"));
                }
            }
            windmills++;
        }
    }

    /** The way in from the south: two white pillars and the town's name over the lane. */
    static void gate(BuildQueue.Builder b, int x0, int z0, int g, String id) {
        int cx = x0 + W / 2, z = z0 + D - 2;
        String name = title(id);
        int half = Districts.textWidth(name, 1) / 2 + 3;
        for (int s : new int[]{-half, half}) for (int y = g + 1; y <= g + 12; y++) b.set(cx + s, y, z, mc(id.equals("isla_azure") ? "white_concrete" : "smooth_sandstone"));
        for (int x = cx - half; x <= cx + half; x++) for (int y = g + 9; y <= g + 15; y++) b.set(x, y, z, mc("white_concrete"));
        Districts.sign(b, name, cx, g + 14, z + 1, Direction.SOUTH, 1, mc(id.equals("isla_azure") ? "blue_concrete" : "orange_concrete"));
        // a lane from the gate up to the ring lane
        for (int lz = ZS[3] + LANE; lz < D; lz++) for (int dx = -3; dx <= 3; dx++) b.set(cx + dx, g, z0 + lz, mc(Math.abs(dx) == 3 ? "white_concrete" : "smooth_stone"));
    }
}
