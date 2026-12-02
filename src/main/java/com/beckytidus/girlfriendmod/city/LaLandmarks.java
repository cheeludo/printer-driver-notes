package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Los Angeles' buildings: downtown's skyline (the tallest tower with its round stepped crown, the one with the sail on
 * top and its spire, a pair of dark octagonal towers, the hotel of five glass cylinders), City Hall's white tower with
 * its pyramid top, the concert hall's curving steel sails, the arena with its screens, Union Station's white walls,
 * red tile roofs and clock tower; Hollywood's round record tower; the giant donut on its shop, the burger stand under
 * crossed palms; the mansions; and a plain box building with windows for everywhere else.
 */
final class LaLandmarks {
    /** Downtown's landmarks: their footprints {x0, z0, x1, z1} (local to Los Angeles' corner). */
    static final int[][] TAKEN = {
        {1080, 420, 1120, 460},  // the tallest tower (round crown)
        {1200, 420, 1240, 460},  // the sail-topped tower
        {1080, 580, 1110, 610}, {1120, 580, 1150, 610},  // the twin octagons
        {1210, 580, 1270, 640},  // the hotel of five cylinders
        {1220, 480, 1270, 540},  // City Hall
        {1080, 490, 1150, 540},  // the concert hall
        {1080, 660, 1170, 760},  // the arena
        {1200, 670, 1260, 720},  // a park (the square with its fountain)
    };

    private LaLandmarks() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    static boolean taken(int lx, int lz) {
        for (int[] t : TAKEN) if (lx >= t[0] - 6 && lx <= t[2] + 6 && lz >= t[1] - 6 && lz <= t[3] + 6) return true;
        return false;
    }

    // ---------------------------------------------------------------- a plain building

    /**
     * A box building, 4 high a floor: walls with a grid of windows (style 0: a glass curtain wall with thin mullions;
     * 1: punched windows with a cornice; 2: big industrial windows), a flat roof with a parapet, lights on the ceilings.
     */
    static void box(BuildQueue.Builder b, int x0, int z0, int w, int d, int g, int floors, BlockState wall, BlockState glass, int style) {
        int top = g + floors * 4;
        for (int x = x0; x < x0 + w; x++)
            for (int z = z0; z < z0 + d; z++) {
                boolean ex = x == x0 || x == x0 + w - 1, ez = z == z0 || z == z0 + d - 1;
                b.set(x, g, z, mc("smooth_stone"));
                if (!ex && !ez) {
                    for (int f = 1; f < floors; f++) b.set(x, g + f * 4, z, mc("smooth_stone"));
                    if ((x + z) % 7 == 0) for (int f = 0; f < floors; f++) b.set(x, g + f * 4 + 3, z, mc("sea_lantern"));
                    b.set(x, top + 1, z, mc("smooth_stone"));
                    continue;
                }
                int c = ex ? z - z0 : x - x0;
                for (int y = g + 1; y <= top; y++) {
                    int dy = (y - g - 1) % 4;
                    boolean win = switch (style) {
                        case 0 -> c % 3 != 0 && !(ex && ez);
                        case 2 -> dy > 0 && c % 5 != 0 && !(ex && ez);
                        default -> dy == 1 || dy == 2 ? c % 3 == 1 && !(ex && ez) : false;
                    };
                    b.set(x, y, z, win ? glass : wall);
                }
                b.set(x, top + 1, z, wall);
                b.set(x, top + 2, z, style == 1 ? mc("smooth_quartz_slab") : wall);
            }
        // a door in the middle of each long side
        for (int y = g + 1; y <= g + 3; y++) {
            b.set(x0 + w / 2, y, z0 + d - 1, CityBuilder.AIR);
            b.set(x0 + w / 2, y, z0, CityBuilder.AIR);
        }
        // a little roof kit: an air unit, a water tank on the taller ones
        b.set(x0 + 3, top + 2, z0 + 3, mc("iron_block"));
        if (floors > 6) {
            for (int y = top + 2; y <= top + 5; y++) b.set(x0 + w - 4, y, z0 + d - 4, mc(y == top + 5 ? "spruce_slab" : "spruce_planks"));
        }
    }

    // ---------------------------------------------------------------- downtown

    /** A downtown block that isn't a landmark: office towers of different heights and looks. */
    static void downtownBlock(BuildQueue.Builder b, int x0, int z0, int g, int ax, int az, int ex, int ez, Random r) {
        String[][] looks = {{"light_gray_concrete", "light_blue_stained_glass"}, {"gray_concrete", "gray_stained_glass"}, {"white_concrete", "cyan_stained_glass"},
            {"black_concrete", "black_stained_glass"}, {"smooth_sandstone", "glass"}, {"polished_andesite", "blue_stained_glass"}};
        for (int lx = ax; lx + 24 <= ex; lx += 32)
            for (int lz = az; lz + 24 <= ez; lz += 32) {
                if (taken(lx + 12, lz + 12) || LosAngeles.reserved(lx + 12, lz + 12)) continue;
                String[] look = looks[r.nextInt(looks.length)];
                int floors = 14 + r.nextInt(26);
                box(b, x0 + lx, z0 + lz, 24, 24, g, floors, mc(look[0]), mc(look[1]), r.nextInt(3) == 0 ? 1 : 0);
                LosAngeles.towers++;
                LosAngeles.tallest = Math.max(LosAngeles.tallest, floors * 4);
            }
    }

    static void downtown(BuildQueue.Builder b, int x0, int z0, int g) {
        roundCrownTower(b, x0 + 1100, z0 + 440, g);
        sailTower(b, x0 + 1220, z0 + 440, g);
        octagon(b, x0 + 1095, z0 + 595, g, 7, 120);
        octagon(b, x0 + 1135, z0 + 595, g, 7, 120);
        cylinders(b, x0 + 1240, z0 + 610, g);
        cityHall(b, x0 + 1245, z0 + 510, g);
        concertHall(b, x0 + 1080, z0 + 490, g);
        arena(b, x0 + 1125, z0 + 710, g);
        square(b, x0 + 1230, z0 + 695, g);
        LosAngeles.landmarks |= 32;
    }

    /** The tallest: a round tower stepping in near the top, a ring of glass crowns it (lit at night). */
    static void roundCrownTower(BuildQueue.Builder b, int cx, int cz, int g) {
        int h = 230;
        for (int y = g + 1; y <= g + h; y++) {
            double r = y < g + h - 40 ? 18 : y < g + h - 20 ? 15 : y < g + h - 8 ? 12 : 9;
            for (int dx = -19; dx <= 19; dx++)
                for (int dz = -19; dz <= 19; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.5 || d < r - 0.7) continue;
                    double a = Math.atan2(dz, dx);
                    boolean pier = Math.floorMod((int) Math.round(a * 16 / Math.PI), 4) == 0;
                    boolean crown = y > g + h - 8;
                    b.set(cx + dx, y, cz + dz, crown ? mc("white_stained_glass") : pier ? mc("smooth_sandstone") : (y - g) % 4 == 0 ? mc("smooth_sandstone") : mc("gray_stained_glass"));
                }
        }
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) if (Math.hypot(dx, dz) <= 9) b.set(cx + dx, g + h + 1, cz + dz, mc(Math.hypot(dx, dz) > 7 ? "sea_lantern" : "smooth_stone"));
        LosAngeles.tallest = Math.max(LosAngeles.tallest, h);
        LosAngeles.towers++;
    }

    /** The sail-topped tower: a glass slab whose top sweeps up into a curved sail, a spire above it. */
    static void sailTower(BuildQueue.Builder b, int cx, int cz, int g) {
        int h = 200;
        for (int dx = -16; dx <= 16; dx++)
            for (int dz = -12; dz <= 12; dz++) {
                boolean edge = Math.abs(dx) == 16 || Math.abs(dz) == 12;
                double t = (dx + 16) / 32.0;
                int top = g + h + (int) Math.round(22 * t * t); // the sail: rising toward the east
                for (int y = g + 1; y <= top; y++) {
                    if (!edge && y < top) continue;
                    boolean band = (y - g) % 16 == 0;
                    b.set(cx + dx, y, cz + dz, y > g + h ? mc("light_blue_stained_glass") : band ? mc("white_concrete") : Math.floorMod(dx + dz, 4) == 0 ? mc("light_gray_concrete") : mc("light_blue_stained_glass"));
                }
            }
        for (int y = g + h + 22; y <= g + h + 50; y++) b.set(cx + 15, y, cz, mc(y == g + h + 50 ? "end_rod" : "iron_bars"));
        LosAngeles.tallest = Math.max(LosAngeles.tallest, h + 50);
        LosAngeles.towers++;
    }

    /** A dark octagonal tower with a flat top. */
    static void octagon(BuildQueue.Builder b, int cx, int cz, int g, int r, int h) {
        for (int y = g + 1; y <= g + h; y++)
            for (int dx = -r - 6; dx <= r + 6; dx++)
                for (int dz = -r - 6; dz <= r + 6; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    boolean in = ax <= r + 5 && az <= r + 5 && ax + az <= 2 * r + 4;
                    boolean inIn = ax <= r + 4 && az <= r + 4 && ax + az <= 2 * r + 2;
                    if (!in || inIn && y < g + h) continue;
                    b.set(cx + dx, y, cz + dz, mc((y - g) % 4 == 0 ? "black_concrete" : "black_stained_glass"));
                }
        LosAngeles.towers++;
    }

    /** The hotel of five glass cylinders: one tall in the middle, four round it. */
    static void cylinders(BuildQueue.Builder b, int cx, int cz, int g) {
        int[][] cs = {{0, 0, 9, 110}, {-17, -17, 7, 90}, {17, -17, 7, 90}, {-17, 17, 7, 90}, {17, 17, 7, 90}};
        for (int[] c : cs)
            for (int y = g + 1; y <= g + c[3]; y++)
                for (int dx = -c[2]; dx <= c[2]; dx++)
                    for (int dz = -c[2]; dz <= c[2]; dz++) {
                        double d = Math.hypot(dx, dz);
                        if (d > c[2] + 0.5 || d < c[2] - 0.7 && y < g + c[3]) continue;
                        b.set(cx + c[0] + dx, y, cz + c[1] + dz, mc(y == g + c[3] ? "smooth_stone" : (y - g) % 4 == 0 ? "light_gray_concrete" : "light_blue_stained_glass"));
                    }
        LosAngeles.towers++;
    }

    /** City Hall: a wide white base, the tower stepping in as it rises, a pyramid on top with a beacon. */
    static void cityHall(BuildQueue.Builder b, int cx, int cz, int g) {
        int[][] tiers = {{24, 28}, {12, 80}, {9, 100}, {6, 110}}; // half-width, up to height
        int y0 = g;
        for (int[] t : tiers) {
            for (int y = y0 + 1; y <= g + t[1]; y++)
                for (int dx = -t[0]; dx <= t[0]; dx++)
                    for (int dz = -t[0]; dz <= t[0]; dz++) {
                        boolean edge = Math.abs(dx) == t[0] || Math.abs(dz) == t[0];
                        if (!edge) continue;
                        boolean win = (y - g) % 4 != 0 && Math.floorMod(dx + dz, 3) == 1 && Math.abs(dx) != Math.abs(dz);
                        b.set(cx + dx, y, cz + dz, win ? mc("gray_stained_glass") : mc("smooth_quartz"));
                    }
            for (int dx = -t[0]; dx <= t[0]; dx++) for (int dz = -t[0]; dz <= t[0]; dz++) b.set(cx + dx, g + t[1], cz + dz, mc("smooth_quartz"));
            y0 = g + t[1];
        }
        for (int k = 0; k <= 6; k++) for (int dx = -6 + k; dx <= 6 - k; dx++) for (int dz = -6 + k; dz <= 6 - k; dz++)
            if (Math.abs(dx) == 6 - k || Math.abs(dz) == 6 - k) b.set(cx + dx, g + 111 + k, cz + dz, mc("smooth_quartz"));
        b.set(cx, g + 118, cz, mc("sea_lantern"));
        Districts.sign(b, "CITY HALL", cx, g + 26, cz + 25, Direction.SOUTH, 1, mc("gold_block"));
        LosAngeles.landmarks |= 64;
    }

    /** The concert hall: steel sails curving every way, like a ship's billowing (polished metal and chrome). */
    static void concertHall(BuildQueue.Builder b, int x0, int z0, int g) {
        // a box of a hall inside, and round it, sails: each a curved wall leaning out and bending
        for (int x = x0 + 14; x < x0 + 56; x++) for (int z = z0 + 10; z < z0 + 40; z++) for (int y = g + 1; y <= g + 22; y++)
            if (x == x0 + 14 || x == x0 + 55 || z == z0 + 10 || z == z0 + 39) b.set(x, y, z, mc("light_gray_concrete"));
        double[][] sails = {{0, 0, 1.0, 30}, {1.2, 0.4, 0.8, 26}, {2.6, 0.1, 1.1, 34}, {4.0, 0.6, 0.9, 24}, {5.2, 0.2, 1.0, 30}};
        int cx = x0 + 35, cz = z0 + 25;
        for (double[] s : sails)
            for (double t = 0; t < 1; t += 0.008)
                for (int y = g + 1; y <= g + (int) s[3]; y++) {
                    double hy = (y - g) / s[3];
                    double a = s[0] + t * 1.5 + 0.35 * Math.sin(hy * 3 + s[1] * 5);
                    double r = 24 + 6 * Math.sin(t * Math.PI) * s[2] + 5 * hy * hy;
                    int x = cx + (int) Math.round(Math.cos(a) * r * 1.2), z = cz + (int) Math.round(Math.sin(a) * r * 0.8);
                    b.set(x, y, z, mc(((int) (hy * 10) + (int) (t * 20)) % 5 == 0 ? "light_gray_concrete" : "iron_block"));
                }
        LosAngeles.landmarks |= 128;
    }

    /** The arena: an oval drum with a ribbon of screens round its top, a plaza in front. */
    static void arena(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -46; dx <= 46; dx++)
            for (int dz = -36; dz <= 36; dz++) {
                double rr = Math.hypot(dx / 44.0, dz / 34.0);
                if (rr > 1.04) continue;
                if (rr > 0.96) for (int y = g + 1; y <= g + 26; y++)
                    b.set(cx + dx, y, cz + dz, mc(y >= g + 20 && y <= g + 23 ? (Math.floorMod(dx + dz, 6) < 3 ? "magenta_stained_glass" : "light_blue_stained_glass") : y % 5 == 0 ? "white_concrete" : "glass"));
                int roof = g + 27 + (int) Math.round(6 * (1 - rr * rr));
                b.set(cx + dx, roof, cz + dz, mc(rr > 0.9 ? "white_concrete" : "light_gray_concrete"));
                if (rr < 0.4) b.set(cx + dx, g, cz + dz, mc(Math.floorMod(dx, 4) == 0 ? "black_concrete" : "birch_planks")); // the court
            }
        Districts.sign(b, "ARENA", cx, g + 18, cz + 37, Direction.SOUTH, 2, mc("white_concrete"));
        LosAngeles.landmarks |= 256;
    }

    /** A square with a big fountain, lawns, palms and benches. */
    static void square(BuildQueue.Builder b, int cx, int cz, int g) {
        for (int dx = -28; dx <= 28; dx++) for (int dz = -24; dz <= 24; dz++) b.set(cx + dx, g, cz + dz, mc((Math.abs(dx) < 4 || Math.abs(dz) < 4) ? "smooth_stone" : "grass_block"));
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double d = Math.hypot(dx, dz);
            if (d <= 6.5) b.set(cx + dx, g + 1, cz + dz, mc(d > 5.5 ? "smooth_quartz" : "water"));
        }
        for (int y = g + 2; y <= g + 5; y++) b.set(cx, y, cz, mc(y == g + 5 ? "water" : "quartz_pillar"));
        for (int[] p : new int[][]{{-20, -18}, {20, -18}, {-20, 18}, {20, 18}, {-10, -18}, {10, 18}}) {
            Districts.palm(b, cx + p[0], g, cz + p[1], 14);
            LosAngeles.palms++;
        }
    }

    /** Union Station: long white walls, red tile roofs, arched windows, the clock tower; the tracks behind. */
    static void unionStation(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + 1240, az = z0 + 310, w = 86, d = 34;
        for (int x = ax; x < ax + w; x++)
            for (int z = az; z < az + d; z++) {
                boolean edge = x == ax || x == ax + w - 1 || z == az || z == az + d - 1;
                b.set(x, g, z, mc("terracotta"));
                for (int y = g + 1; y <= g + 10 && edge; y++) {
                    boolean arch = z == az + d - 1 && y <= g + 7 && Math.floorMod(x - ax, 8) >= 2 && Math.floorMod(x - ax, 8) <= 5 && (y <= g + 6 || Math.floorMod(x - ax, 8) == 3 || Math.floorMod(x - ax, 8) == 4);
                    b.set(x, y, z, arch ? mc("glass") : mc("white_terracotta"));
                }
                // the roof: red tiles sloping both ways along its length
                int roof = g + 11 + Math.min(z - az, az + d - 1 - z) / 3;
                b.set(x, roof, z, mc("red_terracotta"));
            }
        // the clock tower
        int tx = ax + 14, tz = az + d - 4;
        for (int y = g + 1; y <= g + 30; y++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            if (Math.abs(dx) == 3 || Math.abs(dz) == 3) b.set(tx + dx, y, tz + dz, mc("white_terracotta"));
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) b.set(tx + dx, g + 25 + dy, tz + 4, mc(dx == 0 && dy == 0 ? "black_concrete" : "white_concrete"));
        for (int k = 0; k <= 3; k++) for (int dx = -3 + k; dx <= 3 - k; dx++) for (int dz = -3 + k; dz <= 3 - k; dz++) b.set(tx + dx, g + 31 + k, tz + dz, mc("red_terracotta"));
        Districts.sign(b, "UNION STATION", ax + w / 2 + 6, g + 9, az + d, Direction.SOUTH, 1, mc("black_concrete"));
        // the tracks behind (north)
        for (int x = ax - 10; x < ax + w + 10 && x < x0 + LosAngeles.RIVER0; x++)
            for (int t = 0; t < 4; t++) {
                int z = az - 4 - t * 5;
                b.set(x, g, z, mc("gravel"));
                b.set(x, g + 1, z, mc("rail[shape=east_west]"));
            }
        LosAngeles.landmarks |= 512;
    }

    // ---------------------------------------------------------------- Hollywood and the corners

    /** The round record tower: a stack of round floors, each with a little sunshade lip, and a needle on top. */
    static void recordTower(BuildQueue.Builder b, int cx, int cz, int g) {
        int floors = 13;
        for (int f = 0; f < floors; f++) {
            int y0 = g + 1 + f * 4;
            for (int dx = -8; dx <= 8; dx++)
                for (int dz = -8; dz <= 8; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d <= 8.4 && d > 7.4) b.set(cx + dx, y0 + 3, cz + dz, mc("white_concrete")); // the lip
                    if (d <= 7.4 && d > 6.4) for (int y = y0; y < y0 + 3; y++) b.set(cx + dx, y, cz + dz, mc("light_blue_stained_glass"));
                }
        }
        int top = g + 1 + floors * 4;
        for (int y = top; y <= top + 14; y++) b.set(cx, y, cz, mc(y == top + 14 ? "redstone_lamp[lit=true]" : "iron_bars"));
        LosAngeles.towers++;
    }

    /** The donut shop: a little drive-up stand with a giant donut standing on its roof. */
    static void donutShop(BuildQueue.Builder b, int x, int z, int g) {
        for (int dx = 0; dx < 14; dx++) for (int dz = 0; dz < 10; dz++) for (int y = g + 1; y <= g + 4; y++)
            if (dx == 0 || dx == 13 || dz == 0 || dz == 9) b.set(x + dx, y, z + dz, mc(y <= g + 3 && dz == 9 && dx > 1 && dx < 12 ? "glass" : "white_concrete"));
        for (int dx = -1; dx <= 14; dx++) for (int dz = -1; dz <= 10; dz++) b.set(x + dx, g + 5, z + dz, mc("smooth_stone_slab"));
        // the donut: a ring standing up, iced pink on top
        int cx = x + 7, cy = g + 14, cz = z + 5;
        for (int dx = -7; dx <= 7; dx++)
            for (int dy = -7; dy <= 7; dy++) {
                double d = Math.hypot(dx, dy);
                if (d > 7.4 || d < 3.2) continue;
                b.set(cx + dx, cy + dy, cz, mc(dy > 0 && d > 4 ? "pink_concrete" : "orange_terracotta"));
                b.set(cx + dx, cy + dy, cz + 1, mc(dy > 0 && d > 4 ? "pink_concrete" : "orange_terracotta"));
            }
        for (int y = g + 6; y < cy - 6; y++) b.set(cx, y, cz, mc("iron_bars"));
        Districts.sign(b, "DONUTS", x + 7, g + 4, z + 10, Direction.SOUTH, 1, mc("brown_concrete"));
    }

    /** The burger stand: white with a red stripe and a yellow arrow, two palms crossed over the drive-through. */
    static void burgerStand(BuildQueue.Builder b, int x, int z, int g) {
        for (int dx = 0; dx < 20; dx++) for (int dz = 0; dz < 12; dz++) for (int y = g + 1; y <= g + 5; y++)
            if (dx == 0 || dx == 19 || dz == 0 || dz == 11) b.set(x + dx, y, z + dz, mc(y == g + 4 ? "red_concrete" : y <= g + 3 && dz == 11 && dx > 1 && dx < 18 ? "glass" : "white_concrete"));
        for (int dx = -1; dx <= 20; dx++) for (int dz = -1; dz <= 12; dz++) b.set(x + dx, g + 6, z + dz, mc("white_concrete"));
        for (int k = 0; k < 6; k++) b.set(x + 21 + k, g + 8 - k / 2, z + 6, mc("yellow_concrete")); // the arrow
        Districts.sign(b, "BURGERS", x + 10, g + 10, z + 12, Direction.SOUTH, 1, mc("red_concrete"));
        for (int dx = 4; dx < 17; dx++) for (int y = g + 7; y <= g + 11; y++) if (y == g + 7 || y == g + 11 || dx == 4 || dx == 16) b.set(x + dx, y, z + 12, mc("white_concrete"));
        // the crossed palms
        Districts.palm(b, x + 23, g, z + 14, 13);
        Districts.palm(b, x + 25, g, z + 16, 13);
    }
}
