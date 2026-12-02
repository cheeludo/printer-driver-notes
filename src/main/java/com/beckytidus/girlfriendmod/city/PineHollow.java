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
 * Pine Hollow: cabins in the pines round a lake. Log cabins and A-frames on the shore, each with a dock out into the
 * water (canoes tied at some), a trail all the way round, a campfire circle with log seats, picnic tables, the Pine
 * Hollow Trading Post by the way in, and the fire lookout tower on the hill of trees to the north-west.
 * <p>
 * From the corner (x east, z south): the lake's middle at (160, 130), the trading post at the south, the way in up the
 * middle from the south edge.
 */
public final class PineHollow {
    public static final int W = 320, D = 280, LX = 160, LZ = 130, RX = 84, RZ = 58;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int cabins, docks, pines, canoes;

    private PineHollow() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** How far out of the lake a spot is (below 1: in the water). */
    public static double lake(int lx, int lz) {
        double dx = (lx - LX) / (double) RX, dz = (lz - LZ) / (double) RZ;
        return Math.sqrt(dx * dx + dz * dz) + 0.05 * Math.sin(lx * 0.21) * Math.cos(lz * 0.17);
    }

    /** The cabins: where round the lake (degrees, 0 = east), and whether an A-frame. */
    static final int[] CABIN_ANGLES = {200, 225, 250, 290, 315, 340, 20, 45, 160};

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        cabins = docks = pines = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        for (int sx = 0; sx < W; sx += 40) {
            int a = sx;
            steps.add(b -> ground(b, x0, z0, g, a, Math.min(W, a + 40)));
        }
        List<int[]> spots = new ArrayList<>();
        for (int i = 0; i < CABIN_ANGLES.length; i++) {
            double a = Math.toRadians(CABIN_ANGLES[i]);
            int cx = LX + (int) Math.round(Math.cos(a) * (RX + 26)), cz = LZ + (int) Math.round(Math.sin(a) * (RZ + 24));
            spots.add(new int[]{cx, cz, i});
        }
        for (int[] s : spots) {
            int cx = x0 + s[0], cz = z0 + s[1], i = s[2];
            double a = Math.toRadians(CABIN_ANGLES[i]);
            steps.add(b -> {
                if (i % 3 == 1) aFrame(b, cx, cz, g, a);
                else logCabin(b, cx, cz, g, a);
                dock(b, x0, z0, g, a);
                cabins++;
            });
        }
        steps.add(b -> tradingPost(b, x0 + 130, z0 + 226, g));
        steps.add(b -> lookout(b, x0 + 36, z0 + 30, g));
        steps.add(b -> campfire(b, x0 + 280, z0 + 130, g));
        steps.add(b -> {
            // the pines everywhere else
            for (int lx = 3; lx < W - 3; lx += 7)
                for (int lz = 3; lz < D - 3; lz += 7) {
                    long h = Countryside.hash(lx + x0, lz + z0);
                    int tx = lx + (int) (h % 5) - 2, tz = lz + (int) ((h >>> 8) % 5) - 2;
                    if (!clear(tx, tz, spots)) continue;
                    pine(b, x0 + tx, g, z0 + tz, 7 + (int) ((h >>> 16) % 6));
                    pines++;
                }
        });
        steps.add(b -> {
            for (int x = x0 + 128; x <= x0 + 192; x++) for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z0 + D - 4, mc(y == g + 1 || y == g + 7 ? "spruce_log[axis=x]" : "spruce_planks"));
            Districts.sign(b, "PINE HOLLOW", x0 + 160, g + 6, z0 + D - 3, Direction.SOUTH, 1, mc("white_concrete"));
            for (int x : new int[]{x0 + 128, x0 + 192}) for (int y = g + 1; y <= g + 9; y++) b.set(x, y, z0 + D - 4, mc("spruce_log"));
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            canoes = 0;
            for (int i = 0; i < CABIN_ANGLES.length; i += 2) {
                double a = Math.toRadians(CABIN_ANGLES[i]);
                double bx = x0 + LX + Math.cos(a) * (RX - 12), bz = z0 + LZ + Math.sin(a) * (RZ - 9);
                var boat = net.minecraft.world.entity.EntityTypes.SPRUCE_BOAT.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
                if (boat == null) continue;
                boat.snapTo(bx + 2, g + 0.5, bz + 2, (float) Math.toDegrees(a), 0);
                if (level.addFreshEntity(boat)) canoes++;
            }
            Districts.save(level, "pinehollow", new BlockPos(x0 + 160, g + 1, z0 + D - 12), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Where a tree may go (not in the lake, on the shore, on a trail, by a cabin or the other buildings, or on the way in). */
    static boolean clear(int lx, int lz, List<int[]> cabins) {
        double l = lake(lx, lz);
        if (l < 1.32) return false;
        if (Math.abs(l - 1.45) < 0.05) return false;
        for (int[] c : cabins) if (Math.abs(lx - c[0]) < 14 && Math.abs(lz - c[1]) < 14) return false;
        if (lx > 118 && lx < 202 && lz > 210) return false; // the trading post and the way in
        if (Math.abs(lx - 160) < 7 && lz > 180) return false;
        if (lx < 58 && lz < 52) return false; // the lookout
        if (Math.abs(lx - 280) < 18 && Math.abs(lz - 130) < 18) return false; // the campfire
        return true;
    }

    /** The ground: the lake (two deep, sand and clay on the bottom, lily pads), its shore, the trail round it, the way in, needles under the trees. */
    static void ground(BuildQueue.Builder b, int x0, int z0, int g, int a, int e) {
        for (int lx = a; lx < e; lx++)
            for (int lz = 0; lz < D; lz++) {
                int x = x0 + lx, z = z0 + lz;
                double l = lake(lx, lz);
                long h = Countryside.hash(x, z);
                if (l < 1) {
                    b.set(x, g - 2, z, mc(h % 3 == 0 ? "clay" : h % 3 == 1 ? "sand" : "gravel"));
                    b.set(x, g - 1, z, mc("water"));
                    b.set(x, g, z, mc("water"));
                    if (l < 0.97 && l > 0.6 && h % 41 == 0) b.set(x, g + 1, z, mc("lily_pad"));
                } else if (l < 1.08) {
                    b.set(x, g, z, mc(h % 4 == 0 ? "gravel" : "sand"));
                    if (h % 9 == 0 && l < 1.04) {
                        b.set(x, g + 1, z, mc("sugar_cane"));
                        b.set(x, g + 2, z, mc("sugar_cane"));
                    }
                } else if (Math.abs(l - 1.45) < 0.035 || (Math.abs(lx - 160) < 3 && lz > 186)) b.set(x, g, z, mc("dirt_path"));
                else {
                    b.set(x, g, z, mc(h % 7 == 0 ? "podzol" : h % 11 == 0 ? "coarse_dirt" : "grass_block"));
                    if (h % 13 == 0) b.set(x, g + 1, z, mc("fern"));
                    else if (h % 17 == 0) b.set(x, g + 1, z, mc("short_grass"));
                    else if (h % 151 == 0) b.set(x, g + 1, z, mc("brown_mushroom"));
                }
            }
    }

    /** A pine: a spruce trunk, rings of needles getting smaller to a point. */
    static void pine(BuildQueue.Builder b, int x, int g, int z, int h) {
        BlockState log = mc("spruce_log"), leaf = CityBuilder.leaves("spruce_leaves");
        for (int y = 1; y <= h; y++) b.set(x, g + y, z, log);
        for (int y = 3; y <= h + 1; y++) {
            int rr = Math.max(0, (h + 2 - y) / 2);
            if (y % 2 == 0 && rr > 1) rr--;
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++)
                if (dx * dx + dz * dz <= rr * rr + 1 && (dx != 0 || dz != 0 || y > h)) b.set(x + dx, g + y, z + dz, leaf);
        }
        b.set(x, g + h + 2, z, leaf);
    }

    /** A log cabin facing the lake: a stone base, round logs, a porch with chairs, a stone chimney, a lantern. */
    static void logCabin(BuildQueue.Builder b, int cx, int cz, int g, double toLake) {
        int w = 12, d = 9, x = cx - w / 2, z = cz - d / 2;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("cobblestone"));
            b.set(x + dx, g + 1, z + dz, edge ? mc("cobblestone") : mc("spruce_planks"));
            for (int y = g + 2; y <= g + 4; y++) {
                boolean window = edge && y == g + 3 && ((dz == 0 || dz == d - 1) ? dx % 4 == 2 : dz == d / 2);
                b.set(x + dx, y, z + dz, edge ? (window ? mc("glass_pane") : (dx == 0 || dx == w - 1) && (dz == 0 || dz == d - 1) ? mc("stripped_spruce_log") : mc(dz == 0 || dz == d - 1 ? "spruce_log[axis=x]" : "spruce_log[axis=z]")) : CityBuilder.AIR);
            }
        }
        Estates.gable(b, x, z, g + 5, w, d, "spruce_stairs", mc("spruce_planks"));
        // the door and porch on the lake side (whichever side faces it most)
        boolean south = Math.sin(toLake) < 0; // (the lake's to the north of a cabin south of it)
        int fz = south ? z : z + d - 1, out = south ? -1 : 1;
        String face = south ? "north" : "south";
        b.set(x + w / 2, g + 2, fz, mc("spruce_door[half=lower,facing=" + face + "]"));
        b.set(x + w / 2, g + 3, fz, mc("spruce_door[half=upper,facing=" + face + "]"));
        for (int dx = 0; dx < w; dx++) for (int k = 1; k <= 3; k++) b.set(x + dx, g + 1, fz + out * k, mc("spruce_slab[type=top]"));
        b.set(x + 2, g + 2, fz + out * 2, mc("spruce_stairs[facing=" + (south ? "south" : "north") + "]"));
        b.set(x + w - 3, g + 2, fz + out * 2, mc("spruce_stairs[facing=" + (south ? "south" : "north") + "]"));
        b.set(x + w / 2 + 2, g + 4, fz + out, mc("lantern[hanging=false]"));
        for (int y = g + 1; y <= g + 10; y++) b.set(x - 1, y, z + d / 2, mc(y == g + 10 ? "cobblestone_wall" : "cobblestone"));
        b.set(x + 2, g + 2, z + 2, mc("red_bed[part=foot,facing=east]"));
        b.set(x + 3, g + 2, z + 2, mc("red_bed[part=head,facing=east]"));
        b.set(x + w - 3, g + 2, z + 2, mc("furnace[facing=south]"));
        b.set(x + w - 4, g + 2, z + 2, mc("crafting_table"));
    }

    /** An A-frame: a steep roof down to the ground on both sides, a glass front to the lake, a deck. */
    static void aFrame(BuildQueue.Builder b, int cx, int cz, int g, double toLake) {
        int w = 10, d = 12, x = cx - w / 2, z = cz - d / 2;
        boolean south = Math.sin(toLake) < 0;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) b.set(x + dx, g + 1, z + dz, mc("spruce_planks"));
        for (int k = 0; k <= w / 2; k++) for (int dz = -1; dz <= d; dz++) {
            b.set(x + k, g + 2 + k * 2, z + dz, mc("dark_oak_stairs[facing=east]"));
            b.set(x + k, g + 3 + k * 2, z + dz, mc("dark_oak_planks"));
            b.set(x + w - 1 - k, g + 2 + k * 2, z + dz, mc("dark_oak_stairs[facing=west]"));
            b.set(x + w - 1 - k, g + 3 + k * 2, z + dz, mc("dark_oak_planks"));
        }
        int fz = south ? z : z + d - 1, bz = south ? z + d - 1 : z;
        for (int k = 1; k < w / 2; k++) for (int dx = k; dx < w - k; dx++) for (int y = g + 2 + (k - 1) * 2; y <= g + 3 + (k - 1) * 2; y++) {
            b.set(x + dx, y, fz, mc("glass"));
            b.set(x + dx, y, bz, mc("spruce_planks"));
        }
        b.set(x + w / 2, g + 2, fz, mc("spruce_door[half=lower,facing=" + (south ? "north" : "south") + "]"));
        b.set(x + w / 2, g + 3, fz, mc("spruce_door[half=upper,facing=" + (south ? "north" : "south") + "]"));
        int out = south ? -1 : 1;
        for (int dx = -1; dx <= w; dx++) for (int k = 1; k <= 4; k++) b.set(x + dx, g + 1, fz + out * k, mc("spruce_slab[type=top]"));
        for (int dx = -1; dx <= w; dx++) b.set(x + dx, g + 2, fz + out * 4, mc("spruce_fence"));
        b.set(x + w / 2, g + 2, fz + out * 4, CityBuilder.AIR);
    }

    /** A dock from the shore out into the lake, toward the middle: planks on posts, a bench and a lantern at the end. */
    static void dock(BuildQueue.Builder b, int x0, int z0, int g, double a) {
        double sx = x0 + LX + Math.cos(a) * (RX + 2), sz = z0 + LZ + Math.sin(a) * (RZ + 2);
        double ex = x0 + LX + Math.cos(a) * (RX - 14), ez = z0 + LZ + Math.sin(a) * (RZ - 10);
        double len = Math.hypot(ex - sx, ez - sz);
        for (double t = 0; t <= len; t += 0.5) {
            double px = sx + (ex - sx) * t / len, pz = sz + (ez - sz) * t / len;
            double nx = -(ez - sz) / len, nz = (ex - sx) / len;
            for (double o = -1.5; o <= 1.5; o += 0.5) {
                int bx = (int) Math.floor(px + nx * o), bz = (int) Math.floor(pz + nz * o);
                b.set(bx, g + 1, bz, mc("spruce_slab"));
                if (((int) t) % 4 == 0 && Math.abs(o) == 1.5) {
                    b.set(bx, g, bz, mc("spruce_log"));
                    b.set(bx, g - 1, bz, mc("spruce_log"));
                }
            }
        }
        b.set((int) Math.floor(ex), g + 2, (int) Math.floor(ez), mc("lantern"));
        docks++;
    }

    /** The trading post: a long log store with a porch along the front, barrels and crates, a sign, a parking lot in front. */
    static void tradingPost(BuildQueue.Builder b, int x, int z, int g) {
        int w = 60, d = 18;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            b.set(x + dx, g, z + dz, mc("spruce_planks"));
            for (int y = g + 1; y <= g + 5; y++) {
                boolean window = edge && dz == d - 1 && y >= g + 2 && y <= g + 3 && dx % 6 >= 2 && dx % 6 <= 3;
                b.set(x + dx, y, z + dz, edge ? (window ? mc("glass_pane") : mc(dz == 0 || dz == d - 1 ? "spruce_log[axis=x]" : "spruce_log[axis=z]")) : CityBuilder.AIR);
            }
        }
        Estates.gable(b, x, z, g + 6, w, d, "spruce_stairs", mc("spruce_planks"));
        for (int dx = w / 2 - 1; dx <= w / 2; dx++) for (int y = g + 1; y <= g + 3; y++) b.set(x + dx, y, z + d - 1, CityBuilder.AIR);
        for (int dx = 0; dx < w; dx++) for (int k = 0; k < 4; k++) b.set(x + dx, g, z + d + k, mc("spruce_planks"));
        for (int dx = 0; dx < w; dx += 6) for (int y = g + 1; y <= g + 5; y++) b.set(x + dx, y, z + d + 3, mc("spruce_fence"));
        for (int dx = 0; dx < w; dx++) b.set(x + dx, g + 6, z + d + 3, mc("spruce_slab"));
        for (int dx = 3; dx < w - 3; dx += 7) {
            b.set(x + dx, g + 1, z + d + 1, mc("barrel[facing=up]"));
            b.set(x + dx + 1, g + 1, z + d + 1, mc("hay_block"));
        }
        for (int dx = w / 2 - 22; dx <= w / 2 + 22; dx++) for (int y = g + 7; y <= g + 12; y++) b.set(x + dx, y, z + d + 4, mc(y == g + 7 || y == g + 12 ? "spruce_log[axis=x]" : "dark_oak_planks"));
        Districts.sign(b, "TRADING POST", x + w / 2, g + 11, z + d + 5, Direction.SOUTH, 1, mc("white_concrete"));
        for (int dx = 4; dx < w - 4; dx += 8) b.set(x + dx, g + 1, z + 2, mc("bell[attachment=floor,facing=south]"));
    }

    /** The fire lookout: a little cabin with windows all round, high on four log legs with cross bracing and a ladder of stairs. */
    static void lookout(BuildQueue.Builder b, int x, int z, int g) {
        int top = g + 26;
        for (int[] c : new int[][]{{0, 0}, {8, 0}, {0, 8}, {8, 8}}) for (int y = g + 1; y < top; y++) b.set(x + c[0], y, z + c[1], mc("spruce_log"));
        for (int y = g + 4; y < top; y += 6) for (int k = 1; k < 8; k++) {
            b.set(x + k, y, z, mc("spruce_fence"));
            b.set(x + k, y, z + 8, mc("spruce_fence"));
            b.set(x, y, z + k, mc("spruce_fence"));
            b.set(x + 8, y, z + k, mc("spruce_fence"));
        }
        for (int dx = -1; dx <= 9; dx++) for (int dz = -1; dz <= 9; dz++) {
            boolean edge = dx == -1 || dx == 9 || dz == -1 || dz == 9;
            b.set(x + dx, top, z + dz, mc("spruce_planks"));
            if (edge) b.set(x + dx, top + 1, z + dz, mc("spruce_fence"));
        }
        for (int dx = 1; dx <= 7; dx++) for (int dz = 1; dz <= 7; dz++) {
            boolean edge = dx == 1 || dx == 7 || dz == 1 || dz == 7;
            for (int y = top + 1; y <= top + 3; y++) if (edge) b.set(x + dx, y, z + dz, y == top + 1 ? mc("spruce_planks") : mc("glass_pane"));
        }
        Estates.hip(b, x + 1, z + 1, top + 4, 7, 7, mc("dark_oak_planks"));
        b.set(x + 4, top + 1, z + 7, CityBuilder.AIR);
        b.set(x + 4, top + 2, z + 7, CityBuilder.AIR);
        // a zig-zag stair up one side
        for (int s = 0; s < top - g - 1; s++) {
            int k = s % 14, zz = (s / 14) % 2 == 0 ? k : 13 - k;
            b.set(x + 10, g + 1 + s, z - 3 + zz, mc("spruce_planks"));
        }
    }

    /** The campfire circle: a fire in a ring of stones, log seats round it, a stack of firewood. */
    static void campfire(BuildQueue.Builder b, int cx, int cz, int g) {
        Shapes.disc(b, cx, g, cz, 9, mc("coarse_dirt"));
        Shapes.ring(b, cx, g + 1, cz, 2, mc("cobblestone_slab"));
        b.set(cx, g + 1, cz, mc("campfire"));
        for (int a = 0; a < 8; a++) {
            double r = Math.toRadians(a * 45);
            int sx = cx + (int) Math.round(Math.cos(r) * 6), sz = cz + (int) Math.round(Math.sin(r) * 6);
            b.set(sx, g + 1, sz, mc(Math.abs(Math.cos(r)) > 0.7 ? "stripped_oak_log[axis=z]" : "stripped_oak_log[axis=x]"));
        }
        for (int k = 0; k < 4; k++) for (int y = g + 1; y <= g + 2; y++) b.set(cx + 10, y, cz - 2 + k, mc("oak_log[axis=x]"));
    }
}
