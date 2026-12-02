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
 * Sandy Point Beach: a man-made beach on a lagoon, made to look like the real thing. From the land side: the car park,
 * the boardwalk with the snack bar and the surf shack, palms, then dunes of soft sand with dry beach grass and sand
 * fences, paths through them, then a wide beach curving along a wavy shoreline: dry sand, darker wet sand at the
 * water's edge, shells and driftwood. The water gets deeper gradually (a sandy bottom, then seagrass), with a line
 * of buoys marking the swimming area. Out on the beach: umbrellas and towels, two lifeguard towers, a volleyball net, a
 * sandcastle; a rock jetty and a wooden pier out over the water; and a rock breakwater all round the lagoon's far side.
 * <p>
 * From the corner (x east, z south): the car park z 0..33, the boardwalk 34..44, the dunes to 80, the beach to the
 * shoreline (about z 150, see {@link #shore}), the water to the breakwater at the south.
 */
public final class SandyPoint {
    public static final int W = 360, D = 260, BREAK = 14;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int umbrellas, lifeguards, buoys, shells;

    private SandyPoint() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** Where the water starts (local z) at local x: a gently wavy shoreline. */
    public static int shore(int lx) {
        return (int) Math.round(150 + 8 * Math.sin(lx / 37.0) + 4 * Math.sin(lx / 13.0 + 1));
    }

    /** How deep the water is (0 on land) at a local spot: 1 at the edge, 2 further out, 3 in the middle of the lagoon. */
    public static int depth(int lx, int lz) {
        int t = lz - shore(lx);
        if (t < 0 || lz >= D - BREAK || lx < 8 || lx >= W - 8) return 0;
        return t < 7 ? 1 : t < 22 ? 2 : 3;
    }

    /** The dunes' height at a spot (blocks of sand above the beach). */
    static int dune(int x, int z, int lz) {
        if (lz < 46 || lz > 84) return 0;
        double edge = Math.min(lz - 46, 84 - lz) / 12.0;
        double n = Countryside.noise(x / 14.0 + 3.3, z / 9.0 - 1.7) * 0.6 + 0.6;
        return (int) Math.floor(Math.max(0, Math.min(1, edge)) * n * 3.2);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        umbrellas = lifeguards = buoys = shells = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("sand"));
        for (int sx = 0; sx < W; sx += 30) {
            int a = sx;
            steps.add(b -> ground(b, x0, z0, g, a, Math.min(W, a + 30)));
        }
        steps.add(b -> breakwater(b, x0, z0, g));
        steps.add(b -> front(b, x0, z0, g));
        steps.add(b -> beachLife(b, x0, z0, g));
        steps.add(b -> jettyAndPier(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            // kayaks pulled up on the sand
            for (int i = 0; i < 4; i++) {
                var boat = net.minecraft.world.entity.EntityTypes.BIRCH_BOAT.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
                if (boat == null) continue;
                int lx = 300 + i * 4;
                boat.snapTo(x0 + lx + 0.5, g + 1, z0 + shore(lx) - 6 + 0.5, 0, 0);
                level.addFreshEntity(boat);
            }
            Districts.save(level, "sandypoint", new BlockPos(x0 + W / 2, g + 2, z0 + 40), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The sand, dunes, wet sand and the water with its bottom. */
    static void ground(BuildQueue.Builder b, int x0, int z0, int g, int a, int e) {
        for (int lx = a; lx < e; lx++)
            for (int lz = 34; lz < D; lz++) {
                int x = x0 + lx, z = z0 + lz;
                long h = Countryside.hash(x, z);
                int dp = depth(lx, lz), s = shore(lx);
                if (dp > 0) {
                    String floor = dp == 1 ? "sand" : dp == 2 ? (h % 5 == 0 ? "gravel" : "sand") : (h % 4 == 0 ? "clay" : h % 4 == 1 ? "gravel" : "sand");
                    b.set(x, g - dp, z, mc(floor));
                    for (int y = g - dp + 1; y <= g; y++) b.set(x, y, z, mc("water"));
                    if (dp == 3 && h % 7 == 0) b.set(x, g - 2, z, mc("seagrass"));
                    else if (dp == 3 && h % 23 == 0) {
                        b.set(x, g - 2, z, mc("tall_seagrass[half=lower]"));
                        b.set(x, g - 1, z, mc("tall_seagrass[half=upper]"));
                    }
                    continue;
                }
                if (lz >= D - BREAK || lx < 8 || lx >= W - 8) continue; // (the breakwater's)
                // the beach: wet sand by the water, dry above; the dunes behind
                int t = s - lz;
                b.set(x, g, z, mc(t >= 0 && t <= 4 ? "sandstone" : "sand"));
                int du = dune(x, z, lz);
                for (int y = g + 1; y <= g + du; y++) b.set(x, y, z, mc("sand"));
                int top = g + du;
                if (lz >= 46 && lz <= 84) {
                    // beach grass on the dunes (thick on top, thinning out), the odd dry bush
                    if (h % 3 == 0 && du > 0) b.set(x, top + 1, z, mc(h % 2 == 0 ? "short_dry_grass" : "tall_dry_grass"));
                    else if (h % 41 == 0) b.set(x, top + 1, z, mc("dead_bush"));
                } else if (t > 0 && t < 7 && h % 37 == 0) {
                    b.set(x, g + 1, z, mc(h % 3 == 0 ? "dead_brain_coral_fan[waterlogged=false]" : h % 3 == 1 ? "dead_tube_coral_fan[waterlogged=false]" : "dead_fire_coral_fan[waterlogged=false]"));
                    shells++;
                }
            }
    }

    /** Rocks all round the lagoon's far side and its ends: a rough heap of stone, cobbles and mossy boulders. */
    static void breakwater(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 0; lx < W; lx++)
            for (int lz = 100; lz < D; lz++) {
                boolean south = lz >= D - BREAK, side = lx < 8 || lx >= W - 8;
                if (!south && !side) continue;
                if (side && lz < shore(lx) - 6) continue;
                int x = x0 + lx, z = z0 + lz;
                long h = Countryside.hash(x * 3L, z * 5L);
                double inward = south ? (lz - (D - BREAK)) / (double) BREAK : (lx < 8 ? (8 - lx) / 8.0 : (lx - (W - 9)) / 8.0);
                int hi = (int) Math.round(-2 + inward * 5 + (h % 3) - 1);
                for (int y = g - 3; y <= g + Math.max(-1, hi); y++) {
                    String r = h % 6 == 0 ? "mossy_cobblestone" : h % 6 == 1 ? "andesite" : h % 6 == 2 ? "cobblestone" : h % 6 == 3 ? "tuff" : "stone";
                    b.set(x, y, z, mc(r));
                }
                if (hi < 0) for (int y = g + hi + 1; y <= g; y++) b.set(x, y, z, mc("water"));
            }
    }

    /** The car park, the boardwalk with its shops and palms, the paths through the dunes, showers, the name. */
    static void front(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = 0; lx < W; lx++) for (int lz = 0; lz < 34; lz++)
            b.set(x0 + lx, g, z0 + lz, mc(lz < 2 ? "smooth_stone" : (lx % 6 == 0 && lz > 6 && lz < 28 && lz != 17) ? "white_concrete" : "gray_concrete"));
        // the boardwalk: a raised deck the length of the beach
        for (int lx = 0; lx < W; lx++) for (int lz = 34; lz < 45; lz++) {
            b.set(x0 + lx, g + 1, z0 + lz, mc("spruce_slab"));
            if (lz == 44 && lx % 30 != 15 && (lx < 86 || lx > 94) && (lx < 266 || lx > 274)) b.set(x0 + lx, g + 2, z0 + lz, mc("spruce_fence"));
            if (lz == 34 && lx % 12 == 0) {
                for (int y = g + 2; y <= g + 4; y++) b.set(x0 + lx, y, z0 + lz, mc("dark_oak_fence"));
                b.set(x0 + lx, g + 5, z0 + lz, mc("lantern"));
            }
        }
        for (int lx = 15; lx < W; lx += 30) {
            b.set(x0 + lx - 1, g + 2, z0 + 40, mc("spruce_stairs[facing=south]"));
            b.set(x0 + lx + 1, g + 2, z0 + 40, mc("spruce_stairs[facing=south]"));
        }
        // the snack bar and the surf shack on the boardwalk
        snackBar(b, x0 + 140, z0 + 22, g, "SNACKS", "yellow_concrete", "white_concrete");
        snackBar(b, x0 + 200, z0 + 22, g, "SURF", "cyan_concrete", "white_concrete");
        for (int lx = 8; lx < W - 8; lx += 22) Districts.palm(b, x0 + lx, g, z0 + 46, 9 + (lx / 22) % 4);
        // the paths through the dunes to the sand (boards on the sand) and a shower at the bottom of each
        for (int px : new int[]{90, 270}) {
            for (int lz = 45; lz < 92; lz++) for (int dx = -2; dx <= 2; dx++) {
                for (int y = g + 1; y <= g + 4; y++) b.set(x0 + px + dx, y, z0 + lz, CityBuilder.AIR);
                b.set(x0 + px + dx, g, z0 + lz, mc(Math.abs(dx) == 2 ? "sand" : "spruce_planks"));
            }
            for (int y = g + 1; y <= g + 3; y++) b.set(x0 + px + 4, y, z0 + 92, mc("iron_bars"));
            b.set(x0 + px + 4, g + 4, z0 + 92, mc("lightning_rod[facing=down]"));
        }
        // sand fences along the dunes: weathered posts in a line
        for (int lx = 4; lx < W - 4; lx += 2) {
            if (Math.abs(lx - 90) < 5 || Math.abs(lx - 270) < 5) continue;
            int lz = 86 + (int) Math.round(2 * Math.sin(lx / 11.0));
            b.set(x0 + lx, g + 1, z0 + lz, mc("stripped_spruce_wood"));
        }
        for (int x = x0 + W / 2 - 44; x <= x0 + W / 2 + 44; x++) for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z0 + 1, mc(y == g + 1 || y == g + 8 ? "white_concrete" : "light_blue_concrete"));
        Districts.sign(b, "SANDY POINT", x0 + W / 2, g + 7, z0, Direction.NORTH, 1, mc("yellow_concrete"));
    }

    /** A little beach shop: a counter under a striped awning, a sign on the roof. */
    static void snackBar(BuildQueue.Builder b, int x, int z, int g, String name, String colour, String stripe) {
        for (int dx = 0; dx < 20; dx++) for (int dz = 0; dz < 11; dz++) {
            boolean edge = dx == 0 || dx == 19 || dz == 0 || dz == 10;
            b.set(x + dx, g + 1, z + dz, mc("spruce_planks"));
            for (int y = g + 2; y <= g + 5; y++) b.set(x + dx, y, z + dz, edge ? (dz == 10 && y >= g + 3 && y <= g + 4 && dx > 1 && dx < 18 ? CityBuilder.AIR : mc("white_concrete")) : CityBuilder.AIR);
            b.set(x + dx, g + 6, z + dz, mc("spruce_planks"));
        }
        for (int dx = 1; dx < 19; dx++) b.set(x + dx, g + 2, z + 10, mc("smooth_quartz"));
        b.set(x + 10, g + 3, z + 10, mc("bell[attachment=floor,facing=south]"));
        for (int dx = -1; dx <= 20; dx++) b.set(x + dx, g + 5, z + 11, mc(dx % 2 == 0 ? colour : stripe));
        for (int dx = -1; dx <= 20; dx++) b.set(x + dx, g + 5, z + 12, mc(dx % 2 == 0 ? colour : stripe));
        Districts.sign(b, name, x + 10, g + 11, z + 5, Direction.SOUTH, 1, mc(colour));
        for (int dx = 10 - Districts.textWidth(name, 1) / 2 - 1; dx <= 10 + Districts.textWidth(name, 1) / 2 + 1; dx++)
            for (int y = g + 7; y <= g + 12; y++) b.set(x + dx, y, z + 4, mc("white_concrete"));
    }

    /** Umbrellas and towels in loose rows, beach chairs, two lifeguard towers, the volleyball court, a sandcastle, driftwood. */
    static void beachLife(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] canopies = {"red_wool", "yellow_wool", "light_blue_wool", "orange_wool", "lime_wool", "pink_wool", "white_wool"};
        String[] towels = {"red_carpet", "blue_carpet", "yellow_carpet", "pink_carpet", "cyan_carpet", "lime_carpet", "orange_carpet", "purple_carpet"};
        for (int lx = 20; lx < W - 20; lx += 13) {
            if (Math.abs(lx - 180) < 16) continue; // (the volleyball court)
            long h = Countryside.hash(lx, 77);
            int lz = 100 + (int) (h % 14), x = x0 + lx, z = z0 + lz;
            for (int y = g + 1; y <= g + 3; y++) b.set(x, y, z, mc("birch_fence"));
            String c = canopies[(int) ((h >>> 5) % canopies.length)];
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 <= 5) b.set(x + dx, g + (d2 <= 1 ? 5 : 4), z + dz, mc(((dx + dz) & 1) == 0 ? c : "white_wool"));
            }
            umbrellas++;
            // a towel or two beside it, a chair facing the water
            String t = towels[(int) ((h >>> 9) % towels.length)];
            b.set(x + 2, g + 1, z + 1, mc(t));
            b.set(x + 2, g + 1, z + 2, mc(t));
            if ((h & 1) == 0) {
                b.set(x - 2, g + 1, z + 1, mc(towels[(int) ((h >>> 13) % towels.length)]));
                b.set(x - 2, g + 1, z + 2, mc(towels[(int) ((h >>> 13) % towels.length)]));
            }
            b.set(x, g + 1, z + 2, mc("birch_stairs[facing=north]"));
        }
        // lifeguard towers near the water
        for (int lx : new int[]{110, 250}) lifeguard(b, x0 + lx, z0 + shore(lx) - 14, g);
        // the volleyball court
        int vx = x0 + 168, vz = z0 + 92;
        for (int dx = 0; dx <= 24; dx++) for (int dz = 0; dz <= 14; dz++) if (dx == 0 || dx == 24 || dz == 0 || dz == 14) b.set(vx + dx, g + 1, vz + dz, mc("white_carpet"));
        for (int dz = 0; dz <= 14; dz++) for (int y = g + 2; y <= g + 3; y++) b.set(vx + 12, y, vz + dz, mc("white_stained_glass_pane"));
        for (int dz : new int[]{-1, 15}) for (int y = g + 1; y <= g + 3; y++) b.set(vx + 12, y, vz + dz, mc("birch_fence"));
        // a sandcastle by the water: walls, four towers, a gate
        int sx = x0 + 40, sz = z0 + shore(40) - 10;
        for (int dx = 0; dx < 7; dx++) for (int dz = 0; dz < 7; dz++) if (dx == 0 || dx == 6 || dz == 0 || dz == 6) b.set(sx + dx, g + 1, sz + dz, mc("sandstone_wall"));
        for (int[] t : new int[][]{{0, 0}, {6, 0}, {0, 6}, {6, 6}}) {
            b.set(sx + t[0], g + 1, sz + t[1], mc("sandstone"));
            b.set(sx + t[0], g + 2, sz + t[1], mc("cut_sandstone_slab"));
        }
        b.set(sx + 3, g + 1, sz + 6, CityBuilder.AIR);
        b.set(sx + 8, g + 1, sz + 3, mc("cauldron"));
        // driftwood
        for (int lx = 30; lx < W - 30; lx += 47) {
            int lz = shore(lx) - 3;
            for (int k = 0; k < 4; k++) b.set(x0 + lx + k, g + 1, z0 + lz, mc("stripped_oak_log[axis=x]"));
        }
        // the swimming area's buoys: a line of red and white floats
        for (int lx = 40; lx < W - 40; lx += 6) {
            int lz = shore(lx) + 26;
            if (depth(lx, lz) == 0) continue;
            b.set(x0 + lx, g, z0 + lz, mc(((lx / 6) & 1) == 0 ? "red_concrete" : "white_concrete"));
            buoys++;
        }
    }

    /** A lifeguard tower: four white legs, a hut with a red cross, a ramp, a flag. */
    static void lifeguard(BuildQueue.Builder b, int x, int z, int g) {
        for (int[] c : new int[][]{{0, 0}, {4, 0}, {0, 4}, {4, 4}}) for (int y = g + 1; y <= g + 4; y++) b.set(x + c[0], y, z + c[1], mc("white_concrete"));
        for (int dx = -1; dx <= 5; dx++) for (int dz = -1; dz <= 5; dz++) b.set(x + dx, g + 5, z + dz, mc("smooth_quartz"));
        for (int dx = 0; dx <= 4; dx++) for (int dz = 0; dz <= 4; dz++) {
            boolean edge = dx == 0 || dx == 4 || dz == 0 || dz == 4;
            for (int y = g + 6; y <= g + 8; y++) if (edge && !(dz == 4 && y > g + 6)) b.set(x + dx, y, z + dz, mc("white_concrete"));
            b.set(x + dx, g + 9, z + dz, mc("red_concrete"));
        }
        b.set(x + 2, g + 7, z, mc("red_concrete"));
        b.set(x + 1, g + 7, z, mc("red_concrete"));
        b.set(x + 3, g + 7, z, mc("red_concrete"));
        b.set(x + 2, g + 6, z, mc("red_concrete"));
        b.set(x + 2, g + 8, z, mc("red_concrete"));
        for (int k = 1; k <= 4; k++) b.set(x + 2, g + 5 - k + 1, z - k, mc("smooth_quartz_slab"));
        for (int y = g + 10; y <= g + 13; y++) b.set(x + 4, y, z + 4, mc("white_concrete"));
        b.set(x + 4, g + 13, z + 5, mc("red_wool"));
        b.set(x + 4, g + 12, z + 5, mc("yellow_wool"));
        lifeguards++;
    }

    /** A rock jetty out into the water at the west end, and a wooden pier with benches, lamps and a beacon at the east. */
    static void jettyAndPier(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lz = shore(62) - 4; lz < D - BREAK; lz++) for (int dx = -3; dx <= 3; dx++) {
            int x = x0 + 62 + dx, z = z0 + lz;
            long h = Countryside.hash(x * 7L, z * 11L);
            int hi = (Math.abs(dx) == 3 ? 0 : 1) + (int) (h % 2);
            for (int y = g - 3; y <= g + hi; y++) b.set(x, y, z, mc(h % 4 == 0 ? "mossy_cobblestone" : h % 4 == 1 ? "andesite" : "stone"));
        }
        int px = x0 + 272;
        for (int lz = shore(272) - 6; lz < D - BREAK - 6; lz++) {
            int z = z0 + lz;
            for (int dx = -3; dx <= 3; dx++) {
                b.set(px + dx, g + 2, z, mc("spruce_planks"));
                if (Math.abs(dx) == 3) b.set(px + dx, g + 3, z, mc("spruce_fence"));
            }
            if ((lz % 8) == 0) for (int dx : new int[]{-3, 3}) {
                for (int y = g - 3; y <= g + 1; y++) b.set(px + dx, y, z, mc("spruce_log"));
                b.set(px + dx, g + 4, z, mc("lantern"));
            }
            if ((lz % 16) == 4) {
                b.set(px - 2, g + 3, z, mc("spruce_stairs[facing=east]"));
                b.set(px + 2, g + 3, z, mc("spruce_stairs[facing=west]"));
            }
        }
        int bz = z0 + D - BREAK - 7;
        for (int y = g + 3; y <= g + 10; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (dx != 0 || dz != 0) b.set(px + dx, y, bz + dz, mc(((y - g) / 2) % 2 == 0 ? "red_concrete" : "white_concrete"));
        b.set(px, g + 11, bz, mc("sea_lantern"));
        b.set(px, g + 12, bz, mc("red_concrete"));
    }
}
