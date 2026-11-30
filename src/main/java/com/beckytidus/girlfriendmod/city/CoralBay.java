package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Coral Bay: a tropical resort town on a turquoise lagoon. A promenade of pastel beach houses and little shops (made-up
 * names) along the top, then the white beach with umbrellas, loungers and palms, then the lagoon: a long boardwalk
 * pier out to a row of overwater bungalows on stilts (glass floors, thatched roofs, a deck with steps down into the
 * water each), a lighthouse on the point and a Ferris wheel at the end of the pier, lit up at night.
 * <p>
 * Layout from the corner (x east, z south): the promenade z 0..60, the beach 60..120, the lagoon 120..320 (sand rim
 * round it), the pier down the middle (x 196..203), bungalows either side of it at z 170..290.
 */
public final class CoralBay {
    public static final int W = 400, D = 320, BEACH = 60, LAGOON = 120, PIER_X = 196;
    /** For tests: what the last build put up. */
    public static BlockPos lastOrigin;
    public static int lastGround, bungalows, umbrellas, houses;

    private static final String[][] PASTELS = {{"pink_terracotta", "white_concrete"}, {"light_blue_terracotta", "white_concrete"}, {"yellow_terracotta", "white_concrete"},
        {"lime_terracotta", "white_concrete"}, {"white_terracotta", "cyan_terracotta"}, {"orange_terracotta", "white_concrete"}};
    private static final String[] SHOPS = {"SEASHELL", "TIKI BAR", "SURF", "GELATO", "CORAL CAFE", "PALMS", "LAGOON", "SUNSET"};

    private CoralBay() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        bungalows = umbrellas = houses = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("smooth_sandstone"));
        // the ground: the promenade (paved), the beach (sand), the lagoon (two deep, turquoise over pale sand) inside a sand rim
        for (int sx = 0; sx < W; sx += 40) {
            int a = sx;
            steps.add(b -> {
                for (int x = x0 + a; x < x0 + Math.min(W, a + 40); x++)
                    for (int z = z0; z < z0 + D; z++) {
                        int lz = z - z0, lx = x - x0;
                        boolean rim = lz >= D - 3 || lx < 3 || lx >= W - 3;
                        if (lz < BEACH) b.set(x, g, z, mc((lx / 4 + lz / 4) % 2 == 0 ? "smooth_sandstone" : "cut_sandstone"));
                        else if (lz < LAGOON || rim) b.set(x, g, z, mc("sand"));
                        else {
                            b.set(x, g - 2, z, mc("sand"));
                            b.set(x, g - 1, z, mc("water"));
                            b.set(x, g, z, mc("water"));
                        }
                    }
            });
        }
        // the promenade: pastel houses and shops facing the sea, lamps between
        Random r = new Random(origin.asLong() ^ 0xC0A1BAL);
        for (int i = 0; i < 12; i++) {
            int hx = 8 + i * 32, pal = r.nextInt(PASTELS.length), floors = 2 + r.nextInt(2);
            String shop = SHOPS[i % SHOPS.length];
            if (hx > PIER_X - 24 && hx < PIER_X + 12) continue; // (the plaza where you arrive, at the top of the pier)
            steps.add(b -> house(b, x0 + hx, z0 + 10, g, 22, 18, floors, PASTELS[pal], shop));
        }
        steps.add(b -> {
            for (int lx = 4; lx < W - 4; lx += 16) lamp(b, x0 + lx, g, z0 + 44);
            // the plaza: a fountain, palms, a welcome arch
            int cx = x0 + PIER_X + 3, cz = z0 + 30;
            Districts.box(b, cx - 5, g + 1, cz - 5, cx + 5, g + 1, cz + 5, mc("prismarine_bricks"));
            Districts.box(b, cx - 4, g + 1, cz - 4, cx + 4, g + 1, cz + 4, mc("water"));
            Districts.box(b, cx, g + 1, cz, cx, g + 4, cz, mc("prismarine_bricks"));
            b.set(cx, g + 5, cz, mc("sea_lantern"));
            for (int[] o : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) Districts.palm(b, cx + o[0], g, cz + o[1], 7);
            for (int y = 1; y <= 9; y++) {
                b.set(cx - 9, g + y, z0 + 50, mc("white_concrete"));
                b.set(cx + 9, g + y, z0 + 50, mc("white_concrete"));
            }
            for (int x = cx - 9; x <= cx + 9; x++) b.set(x, g + 10, z0 + 50, mc("light_blue_concrete"));
            Districts.sign(b, "CORAL BAY", cx, g + 15, z0 + 49, Direction.NORTH, 1, mc("cyan_concrete"));
        });
        // the beach: umbrellas in rows, loungers under them, palms
        steps.add(b -> {
            String[] cols = {"red_wool", "white_wool", "light_blue_wool", "yellow_wool", "pink_wool", "lime_wool"};
            for (int lx = 10; lx < W - 10; lx += 14) {
                if (Math.abs(lx - PIER_X) < 12) continue;
                for (int lz : new int[]{BEACH + 14, BEACH + 36}) {
                    umbrella(b, x0 + lx, g, z0 + lz, cols[(lx / 14 + lz) % cols.length]);
                    umbrellas++;
                }
                Districts.palm(b, x0 + lx + 7, g, z0 + BEACH + 4, 6 + (lx / 14) % 3);
            }
        });
        // the pier, out over the lagoon to the Ferris wheel, and the bungalows either side on their own walkways
        steps.add(b -> pier(b, x0, z0, g));
        for (int i = 0; i < 4; i++) {
            int bz = 175 + i * 32;
            steps.add(b -> {
                bungalow(b, x0 + PIER_X - 30, z0 + bz, g, false);
                bungalow(b, x0 + PIER_X + 22, z0 + bz, g, true);
            });
        }
        steps.add(b -> ferrisWheel(b, x0 + PIER_X + 3, z0 + D - 26, g));
        steps.add(b -> lighthouse(b, x0 + W - 30, z0 + D - 34, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + PIER_X + 3, g + 1, z0 + 40);
            Districts.save(level, "coralbay", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** A pastel house: shop window and a striped awning downstairs, balconies above, a flat roof terrace, its name in lights. */
    static void house(BuildQueue.Builder b, int x, int z, int g, int w, int d, int floors, String[] pal, String shop) {
        houses++;
        BlockState wall = mc(pal[0]), trim = mc(pal[1]), glass = mc("light_blue_stained_glass");
        int top = g + floors * 5;
        Districts.box(b, x, g + 1, z, x + w - 1, top, z + d - 1, wall);
        Districts.box(b, x + 1, g + 1, z + 1, x + w - 2, top - 1, z + d - 2, CityBuilder.AIR);
        for (int f = 0; f < floors; f++) Districts.box(b, x + 1, g + f * 5, z + 1, x + w - 2, g + f * 5, z + d - 2, mc("birch_planks"));
        // windows on the sea side (south), white trim
        int front = z + d - 1;
        for (int f = 0; f < floors; f++) {
            int y = g + 2 + f * 5;
            for (int wx = x + 2; wx < x + w - 2; wx += 4) {
                Districts.box(b, wx, y, front, wx + 1, y + 2, front, f == 0 ? glass : glass);
                b.set(wx - 1, y + 3, front, trim);
                b.set(wx + 2, y + 3, front, trim);
            }
            if (f > 0) for (int bx = x + 1; bx < x + w - 1; bx++) {
                b.set(bx, y - 1, front + 1, mc("birch_slab"));
                b.set(bx, y, front + 2, mc("white_stained_glass_pane"));
            }
        }
        // the door and an awning in stripes
        Districts.box(b, x + w / 2 - 1, g + 1, front, x + w / 2, g + 3, front, CityBuilder.AIR);
        for (int ax = x; ax < x + w; ax++) {
            b.set(ax, g + 4, front + 1, mc(ax % 2 == 0 ? "white_wool" : pal[0].replace("terracotta", "wool")));
            b.set(ax, g + 4, front + 2, mc(ax % 2 == 0 ? "white_wool" : pal[0].replace("terracotta", "wool")));
        }
        // a roof terrace with a rail and a string of lights
        for (int ax = x; ax < x + w; ax++) {
            b.set(ax, top + 1, z, trim);
            b.set(ax, top + 1, z + d - 1, trim);
        }
        for (int az = z; az < z + d; az++) {
            b.set(x, top + 1, az, trim);
            b.set(x + w - 1, top + 1, az, trim);
        }
        for (int ax = x + 1; ax < x + w - 1; ax += 3) b.set(ax, top + 2, z + d - 1, mc("pearlescent_froglight"));
        // the shop's name over the awning
        Districts.sign(b, shop, x + w / 2, top + 7, front, Direction.SOUTH, 1, mc("sea_lantern"));
    }

    static void lamp(BuildQueue.Builder b, int x, int g, int z) {
        for (int y = 1; y <= 4; y++) b.set(x, g + y, z, mc("white_concrete"));
        b.set(x, g + 5, z, mc("sea_lantern"));
    }

    /** A beach umbrella (a pole and a canopy of stripes) over two loungers. */
    static void umbrella(BuildQueue.Builder b, int x, int g, int z, String colour) {
        for (int y = 1; y <= 4; y++) b.set(x, g + y, z, mc("birch_fence"));
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 3) continue;
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                b.set(x + dx, g + (edge ? 4 : 5), z + dz, mc((dx + dz) % 2 == 0 ? colour : "white_wool"));
            }
        for (int side : new int[]{-1, 1}) {
            b.set(x + side * 2, g + 1, z, mc("white_concrete"));
            b.set(x + side * 2, g + 1, z + 1, mc("smooth_quartz_slab"));
            b.set(x + side * 2, g + 1, z - 1, mc("white_concrete"));
        }
    }

    /** The pier: a wide boardwalk from the beach out across the lagoon, rails and lamps, a T at the end for the wheel. */
    static void pier(BuildQueue.Builder b, int x0, int z0, int g) {
        int deck = g + 2;
        for (int z = z0 + BEACH + 40; z < z0 + D - 10; z++) {
            for (int x = x0 + PIER_X - 2; x <= x0 + PIER_X + 9; x++) b.set(x, deck, z, mc("spruce_planks"));
            b.set(x0 + PIER_X - 3, deck + 1, z, mc("spruce_fence"));
            b.set(x0 + PIER_X + 10, deck + 1, z, mc("spruce_fence"));
            if ((z - z0) % 6 == 0) for (int x : new int[]{x0 + PIER_X - 2, x0 + PIER_X + 9}) for (int y = g - 1; y < deck; y++) b.set(x, y, z, mc("stripped_spruce_log"));
            if ((z - z0) % 16 == 0) {
                for (int y = 2; y <= 4; y++) b.set(x0 + PIER_X - 3, deck + y, z, mc("spruce_fence"));
                b.set(x0 + PIER_X - 3, deck + 5, z, mc("lantern"));
            }
        }
        // the steps up from the beach
        for (int s = 0; s < 3; s++) for (int x = x0 + PIER_X - 2; x <= x0 + PIER_X + 9; x++) b.set(x, g + s, z0 + BEACH + 37 + s, mc("spruce_planks"));
        // the T at the end
        for (int z = z0 + D - 36; z < z0 + D - 10; z++) for (int x = x0 + PIER_X - 14; x <= x0 + PIER_X + 21; x++) b.set(x, deck, z, mc("spruce_planks"));
    }

    /**
     * An overwater bungalow on stilts: a deck all round, white walls with big windows, a thatched hip roof, a glass
     * panel in the floor over the water, a hammock on the deck and steps down into the lagoon. Joined to the pier by
     * its own little boardwalk. {@code east}: on the pier's east side.
     */
    static void bungalow(BuildQueue.Builder b, int x, int z, int g, boolean east) {
        bungalows++;
        int deck = g + 2, w = 12, d = 12;
        // stilts
        for (int sx : new int[]{x, x + w - 1}) for (int sz : new int[]{z, z + d - 1}) for (int y = g - 1; y < deck; y++) b.set(sx, y, sz, mc("stripped_spruce_log"));
        Districts.box(b, x, deck, z, x + w - 1, deck, z + d - 1, mc("spruce_planks"));
        // the walkway to the pier
        int wz = z + d / 2;
        if (east) for (int ax = x - 15; ax < x; ax++) {
            b.set(ax, deck, wz, mc("spruce_planks"));
            b.set(ax, deck, wz + 1, mc("spruce_planks"));
        }
        else for (int ax = x + w; ax <= x + w + 14; ax++) {
            b.set(ax, deck, wz, mc("spruce_planks"));
            b.set(ax, deck, wz + 1, mc("spruce_planks"));
        }
        // the hut, set back from the lagoon side so there's a deck in front
        int hx0 = x + 2, hx1 = x + w - 3, hz0 = z + 1, hz1 = z + d - 5;
        Districts.walls(b, hx0, deck + 1, hz0, hx1, deck + 4, hz1, mc("white_concrete"));
        for (int ax = hx0 + 1; ax < hx1; ax += 2) Districts.box(b, ax, deck + 2, hz1, ax, deck + 3, hz1, mc("glass_pane"));
        Districts.box(b, (hx0 + hx1) / 2, deck + 1, east ? hz0 : hz0, (hx0 + hx1) / 2, deck + 2, hz0, CityBuilder.AIR);
        Districts.box(b, (hx0 + hx1) / 2, deck + 1, hz1, (hx0 + hx1) / 2 + 1, deck + 3, hz1, CityBuilder.AIR);
        // the glass floor panel inside
        Districts.box(b, hx0 + 2, deck, hz0 + 2, hx1 - 2, deck, hz0 + 3, mc("glass"));
        // a thatched hip roof
        for (int k = 0; k <= 4; k++) Districts.box(b, hx0 - 1 + k, deck + 5 + k, hz0 - 1 + k, hx1 + 1 - k, deck + 5 + k, hz1 + 1 - k, mc(k == 4 ? "hay_block" : "hay_block"));
        // a light inside, a bed corner, a hammock and loungers on the front deck, steps into the water
        b.set((hx0 + hx1) / 2, deck + 4, (hz0 + hz1) / 2, mc("lantern"));
        Districts.box(b, hx0 + 1, deck + 1, hz0 + 1, hx0 + 2, deck + 1, hz0 + 2, mc("white_wool"));
        b.set(x + 2, deck + 1, z + d - 2, mc("white_concrete"));
        b.set(x + 3, deck + 1, z + d - 2, mc("smooth_quartz_slab"));
        b.set(x + w - 3, deck + 1, z + d - 2, mc("white_concrete"));
        b.set(x + w - 4, deck + 1, z + d - 2, mc("smooth_quartz_slab"));
        for (int s = 0; s < 2; s++) b.set(x + w / 2, deck - 1 - s, z + d + s, mc("spruce_slab"));
        // a lantern on each corner post, so they glow over the water at night
        for (int sx : new int[]{x, x + w - 1}) for (int sz : new int[]{z, z + d - 1}) {
            b.set(sx, deck + 1, sz, mc("spruce_fence"));
            b.set(sx, deck + 2, sz, mc("lantern"));
        }
    }

    /** A Ferris wheel at the end of the pier: a ring of spokes on two legs, coloured cabins round it, lights round the rim. */
    static void ferrisWheel(BuildQueue.Builder b, int cx, int cz, int g) {
        int deck = g + 2, r = 16, hub = deck + r + 3;
        for (int y = deck + 1; y < hub; y++) {
            int spread = (hub - y) / 3;
            b.set(cx - spread, y, cz - 3, mc("white_concrete"));
            b.set(cx + spread, y, cz - 3, mc("white_concrete"));
            b.set(cx - spread, y, cz + 3, mc("white_concrete"));
            b.set(cx + spread, y, cz + 3, mc("white_concrete"));
        }
        for (int dz = -3; dz <= 3; dz++) b.set(cx, hub, cz + dz, mc("iron_block"));
        String[] cabins = {"pink_concrete", "light_blue_concrete", "yellow_concrete", "lime_concrete", "orange_concrete", "magenta_concrete"};
        for (int k = 0; k < 360; k += 2) {
            double a = Math.toRadians(k);
            int x = cx + (int) Math.round(Math.cos(a) * r), y = hub + (int) Math.round(Math.sin(a) * r);
            b.set(x, y, cz, mc(k % 30 == 0 ? "sea_lantern" : "white_concrete"));
        }
        for (int s = 0; s < 12; s++) {
            double a = Math.toRadians(s * 30);
            for (int t = 1; t < r; t++) b.set(cx + (int) Math.round(Math.cos(a) * t), hub + (int) Math.round(Math.sin(a) * t), cz, mc("white_concrete"));
            int x = cx + (int) Math.round(Math.cos(a) * (r + 1)), y = hub + (int) Math.round(Math.sin(a) * (r + 1)) - 2;
            Districts.box(b, x - 1, y, cz - 1, x + 1, y + 1, cz + 1, mc(cabins[s % cabins.length]));
        }
    }

    /** The lighthouse on the point: a round tower in red and white stripes, a gallery, a glowing lamp room. */
    static void lighthouse(BuildQueue.Builder b, int cx, int cz, int g) {
        int base = g;
        for (int y = base - 1; y <= base + 1; y++) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++)
            if (dx * dx + dz * dz <= 49) b.set(cx + dx, y, cz + dz, mc(y == base + 1 ? "smooth_stone" : "stone_bricks"));
        int h = 34;
        for (int y = base + 2; y < base + h; y++) {
            double rr = 4.5 - (y - base) * 0.04;
            String c = ((y - base) / 5) % 2 == 0 ? "red_concrete" : "white_concrete";
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= rr && d > rr - 1.2) b.set(cx + dx, y, cz + dz, mc(c));
            }
        }
        int top = base + h;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) if (dx * dx + dz * dz <= 25) b.set(cx + dx, top, cz + dz, mc("smooth_stone"));
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) if (dx * dx + dz * dz <= 25 && dx * dx + dz * dz > 16) b.set(cx + dx, top + 1, cz + dz, mc("iron_bars"));
        for (int y = top + 1; y <= top + 4; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (Math.abs(dx) == 2 || Math.abs(dz) == 2) b.set(cx + dx, y, cz + dz, mc("glass"));
        Districts.box(b, cx - 1, top + 1, cz - 1, cx + 1, top + 3, cz + 1, mc("sea_lantern"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) b.set(cx + dx, top + 5, cz + dz, mc("red_concrete"));
        b.set(cx, top + 6, cz, mc("red_concrete"));
    }
}
