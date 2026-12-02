package com.beckytidus.girlfriendmod.city;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Ships on the sea, built of blocks: a luxury yacht, a mega yacht and a cruise ship (and little sailboats), each
 * drawn along its length (u, from the stern to the bow) and across (v), with the water line at {@code g}.
 */
public final class Ships {
    /** Where blocks go (a build step, or one chunk of the land being drawn). */
    public interface Put {
        void set(int x, int y, int z, BlockState st);
    }

    private Ships() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** A ship's frame: its corner, length and width, which way it lies and points, and the water line. */
    record Frame(Put p, int x0, int z0, int len, int wid, boolean alongX, boolean bowPositive, int g) {
        void at(int u, int y, int v, BlockState st) {
            if (u < 0 || u >= len || v < 0 || v >= wid) return;
            int a = bowPositive ? u : len - 1 - u;
            if (alongX) p.set(x0 + a, y, z0 + v, st);
            else p.set(x0 + v, y, z0 + a, st);
        }

        /** Half the hull's width at u: full along the middle, narrowing to a point at the bow. */
        double half(int u) {
            double bow = wid * 1.7;
            double h = wid / 2.0;
            if (u > len - 1 - bow) h *= Math.sqrt(Math.max(0, (len - 1 - u) / bow));
            if (u < 2) h -= (2 - u) * 0.5; // (a rounded stern)
            return h;
        }

        boolean inHull(int u, int v) {
            return Math.abs(v + 0.5 - wid / 2.0) <= half(u);
        }

        boolean edge(int u, int v) {
            return inHull(u, v) && (!inHull(u, v - 1) || !inHull(u, v + 1) || !inHull(u + 1, v) || !inHull(u - 1, v));
        }
    }

    /** The hull: below the water dark, a stripe, white sides up to the deck, a teak deck, a rail round it. */
    static void hull(Frame f, int top, String side, String below, String stripe, String deck) {
        for (int u = 0; u < f.len; u++)
            for (int v = 0; v < f.wid; v++) {
                if (!f.inHull(u, v)) continue;
                boolean edge = f.edge(u, v);
                for (int y = f.g - 2; y < f.g + top; y++) {
                    if (!edge && y > f.g - 2) {
                        f.at(u, y, v, CityBuilder.AIR);
                        continue;
                    }
                    String b = y <= f.g ? below : y == f.g + 1 ? stripe : side;
                    f.at(u, y, v, mc(b));
                }
                f.at(u, f.g + top, v, mc(deck));
                if (edge) f.at(u, f.g + top + 1, v, mc("white_stained_glass_pane"));
            }
    }

    /** A deck house from u0 to u1, inset from the sides, h high: white with a dark band of windows, a flat white roof. */
    static void house(Frame f, int base, int u0, int u1, int inset, int h, String glass) {
        for (int u = u0; u <= u1; u++)
            for (int v = 0; v < f.wid; v++) {
                if (!f.inHull(u, v)) continue;
                double c = Math.abs(v + 0.5 - f.wid / 2.0);
                double lim = Math.min(f.half(u), f.half(u1)) - inset;
                if (c > lim) continue;
                boolean edge = c > lim - 1 || u == u0 || u == u1;
                for (int y = base + 1; y <= base + h; y++) {
                    boolean band = y >= base + 2 && y <= base + h - 1;
                    f.at(u, y, v, edge ? mc(band ? glass : "white_concrete") : CityBuilder.AIR);
                }
                f.at(u, base + h + 1, v, mc("white_concrete"));
            }
    }

    /** A luxury yacht, 44 long: a sleek white hull, two decks of dark glass, a flybridge, a swim platform, a mast. */
    public static void yacht(Put p, int x0, int z0, int len, int wid, boolean alongX, boolean bow, int g) {
        Frame f = new Frame(p, x0, z0, len, wid, alongX, bow, g);
        hull(f, 3, "white_concrete", "light_gray_concrete", "blue_concrete", "stripped_oak_wood");
        house(f, g + 3, 8, 32, 1, 3, "black_stained_glass");
        house(f, g + 7, 13, 27, 2, 2, "black_stained_glass");
        for (int y = g + 11; y <= g + 15; y++) f.at(20, y, wid / 2, mc("iron_bars"));
        f.at(20, g + 16, wid / 2, mc("white_concrete"));
        for (int v = 1; v < wid - 1; v++) f.at(0, g + 1, v, mc("stripped_oak_wood")); // (the swim platform)
        for (int v = 2; v < wid - 2; v += 2) f.at(3, g + 4, v, mc("white_carpet")); // (sun loungers on the aft deck)
    }

    /**
     * A mega yacht, 110 long: a towering white hull with a navy stripe, four decks stepping back with bands of dark
     * glass, a helipad on the bow, a pool at the stern, a mast with a radar dome.
     */
    public static void megaYacht(Put p, int x0, int z0, int len, int wid, boolean alongX, boolean bow, int g) {
        Frame f = new Frame(p, x0, z0, len, wid, alongX, bow, g);
        hull(f, 5, "white_concrete", "gray_concrete", "blue_concrete", "stripped_oak_wood");
        int y = g + 5;
        int[][] decks = {{8, 78, 1}, {14, 72, 2}, {20, 64, 3}, {28, 54, 4}};
        for (int[] d : decks) {
            house(f, y, d[0], d[1], d[2], 3, d[2] % 2 == 0 ? "gray_stained_glass" : "black_stained_glass");
            y += 4;
        }
        // the helipad on the bow: a dark circle, a yellow ring, an H
        int hu = 90, hv = wid / 2;
        for (int u = hu - 7; u <= hu + 7; u++) for (int v = 0; v < wid; v++) {
            double r = Math.hypot(u - hu, v + 0.5 - wid / 2.0);
            if (r <= 7 && f.inHull(u, v)) f.at(u, g + 5, v, mc(r > 6 ? "yellow_concrete" : "gray_concrete"));
        }
        for (int k = -3; k <= 3; k++) {
            f.at(hu + k, g + 5, hv - 2, mc("white_concrete"));
            f.at(hu + k, g + 5, hv + 2, mc("white_concrete"));
        }
        for (int k = -1; k <= 1; k++) f.at(hu, g + 5, hv + k, mc("white_concrete"));
        // the pool on the stern deck, loungers by it
        for (int u = 2; u <= 7; u++) for (int v = wid / 2 - 3; v <= wid / 2 + 2; v++) f.at(u, g + 5, v, mc("water"));
        for (int v = wid / 2 - 3; v <= wid / 2 + 2; v += 2) f.at(1, g + 6, v, mc("white_carpet"));
        // the mast and the radar dome
        for (int yy = y; yy <= y + 8; yy++) f.at(42, yy, wid / 2, mc("white_concrete"));
        f.at(42, y + 9, wid / 2, mc("white_concrete"));
        f.at(42, y + 9, wid / 2 - 1, mc("white_concrete"));
        f.at(42, y + 9, wid / 2 + 1, mc("white_concrete"));
        f.at(42, y + 10, wid / 2, mc("white_concrete"));
    }

    /**
     * A cruise ship, 260 long: a navy hull, then ten decks of white with rows of balconies, orange lifeboats along
     * the sides, two pools, a twisting water slide and the funnel on the top deck, the bridge across the front, and
     * the line's name down the side.
     */
    public static void cruiseShip(Put p, int x0, int z0, int len, int wid, boolean alongX, boolean bow, int g) {
        Frame f = new Frame(p, x0, z0, len, wid, alongX, bow, g);
        hull(f, 9, "white_concrete", "blue_concrete", "blue_concrete", "smooth_stone");
        // the stacked decks: each three high, the top ones narrower
        int y = g + 9;
        for (int d = 0; d < 10; d++) {
            int inset = d < 6 ? 0 : d - 5, u0 = 16 + (d > 7 ? 20 : 0), u1 = len - 30 - (d > 4 ? (d - 4) * 6 : 0);
            for (int u = u0; u <= u1; u++)
                for (int v = 0; v < wid; v++) {
                    if (!f.inHull(u, v)) continue;
                    double c = Math.abs(v + 0.5 - wid / 2.0), lim = Math.min(f.half(u), f.half(u1)) - inset;
                    if (c > lim) continue;
                    boolean side = c > lim - 1, end = u == u0 || u == u1;
                    for (int k = 1; k <= 3; k++) {
                        BlockState st;
                        if (side) st = k == 3 ? mc("white_concrete") : (u % 3 == 0 ? mc("white_concrete") : k == 1 ? mc("white_stained_glass_pane") : mc("light_blue_stained_glass"));
                        else if (end) st = mc(k == 2 ? "light_blue_stained_glass" : "white_concrete");
                        else st = k == 3 ? mc("white_concrete") : CityBuilder.AIR;
                        f.at(u, y + k, v, st);
                    }
                }
            y += 3;
        }
        int top = y + 1;
        // lifeboats along both sides on the fourth deck
        for (int u = 30; u < len - 60; u += 9)
            for (int v : new int[]{0, wid - 1}) {
                if (!f.inHull(u, v)) continue;
                for (int k = 0; k < 5; k++) f.at(u + k, g + 18, v, mc("orange_concrete"));
                f.at(u + 2, g + 19, v, mc("orange_concrete"));
            }
        // the top deck: two pools, loungers, a water slide, the funnel
        for (int u = 70; u <= 92; u++) for (int v = wid / 2 - 6; v <= wid / 2 + 5; v++) f.at(u, top, v, mc((u == 70 || u == 92 || v == wid / 2 - 6 || v == wid / 2 + 5) ? "light_blue_concrete" : "water"));
        for (int u = 110; u <= 124; u++) for (int v = wid / 2 - 4; v <= wid / 2 + 3; v++) f.at(u, top, v, mc((u == 110 || u == 124 || v == wid / 2 - 4 || v == wid / 2 + 3) ? "light_blue_concrete" : "water"));
        for (int k = 0; k < 40; k++) {
            double a = k * 0.45;
            int u = 100 + (int) Math.round(Math.cos(a) * 5), v = wid / 2 + (int) Math.round(Math.sin(a) * 5);
            f.at(u, top + 12 - k * 12 / 40, v, mc(k % 2 == 0 ? "yellow_concrete" : "lime_concrete"));
        }
        for (int u = 40; u <= 54; u++) for (int v = wid / 2 - 4; v <= wid / 2 + 3; v++) {
            boolean shell = u == 40 || u == 54 || v == wid / 2 - 4 || v == wid / 2 + 3;
            for (int k = 1; k <= 14; k++) if (shell) f.at(u, top + k, v, mc(k > 10 ? "black_concrete" : "red_concrete"));
        }
        // the bridge, a band of windows across the front of the top decks
        int bu = len - 31 - 36;
        for (int v = 0; v < wid; v++) if (f.inHull(bu, v)) for (int k = 1; k <= 2; k++) f.at(bu, top - 3 + k, v, mc("black_stained_glass"));
        // the line's name on both sides, near the bow, reading the right way round from outside on each
        String name = "SEABREEZE";
        int span = name.length() * 4 - 1, start = len - 60 - span;
        int ux = f.alongX ? (f.bowPositive ? 1 : -1) : 0, uz = f.alongX ? 0 : (f.bowPositive ? 1 : -1);
        for (int side = 0; side < 2; side++) {
            // the side's outward way (v = 0 faces -z when lying along x, -x otherwise), and a reader's right facing it
            int nx = f.alongX ? 0 : (side == 0 ? -1 : 1), nz = f.alongX ? (side == 0 ? -1 : 1) : 0;
            int rx = nz, rz = -nx; // (facing (-nx, -nz): right is (-(-nz), -nx) = (nz, -nx))
            boolean forward = rx * ux + rz * uz > 0;
            for (int i = 0; i < name.length(); i++) {
                int[][] glyph = glyph(name.charAt(i));
                for (int gy = 0; gy < 5; gy++)
                    for (int gx = 0; gx < 3; gx++) {
                        if (glyph[gy][gx] != 1) continue;
                        int k = i * 4 + gx, u = forward ? start + k : start + span - 1 - k;
                        for (int v = 0; v < wid; v++) {
                            int vv = side == 0 ? v : wid - 1 - v;
                            if (f.inHull(u, vv)) {
                                f.at(u, g + 7 - gy, vv, mc("blue_concrete"));
                                break;
                            }
                        }
                    }
            }
        }
    }

    /** A little 3 x 5 letter (enough for the cruise line's name). */
    static int[][] glyph(char c) {
        return switch (c) {
            case 'S' -> new int[][]{{1, 1, 1}, {1, 0, 0}, {1, 1, 1}, {0, 0, 1}, {1, 1, 1}};
            case 'E' -> new int[][]{{1, 1, 1}, {1, 0, 0}, {1, 1, 0}, {1, 0, 0}, {1, 1, 1}};
            case 'A' -> new int[][]{{0, 1, 0}, {1, 0, 1}, {1, 1, 1}, {1, 0, 1}, {1, 0, 1}};
            case 'B' -> new int[][]{{1, 1, 0}, {1, 0, 1}, {1, 1, 0}, {1, 0, 1}, {1, 1, 0}};
            case 'R' -> new int[][]{{1, 1, 0}, {1, 0, 1}, {1, 1, 0}, {1, 0, 1}, {1, 0, 1}};
            case 'Z' -> new int[][]{{1, 1, 1}, {0, 0, 1}, {0, 1, 0}, {1, 0, 0}, {1, 1, 1}};
            default -> new int[][]{{0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}};
        };
    }

    /**
     * A fishing boat, 16 long: a painted hull with a white stripe, the wheelhouse at the back, a mast and boom over the
     * fore deck, nets and barrels, a light on the roof.
     */
    public static void fishingBoat(Put p, int x0, int z0, boolean alongX, boolean bow, int g, String colour) {
        int len = 16, wid = 6;
        Frame f = new Frame(p, x0, z0, len, wid, alongX, bow, g);
        hull(f, 3, colour, colour, "white_concrete", "spruce_planks");
        house(f, g + 3, 2, 6, 0, 3, "glass_pane");
        f.at(4, g + 8, wid / 2, mc("lantern"));
        for (int y = g + 4; y <= g + 11; y++) f.at(10, y, wid / 2, mc("spruce_fence"));
        for (int u = 10; u <= 14; u++) f.at(u, g + 10, wid / 2, mc("spruce_fence"));
        for (int u = 8; u <= 12; u++) for (int v = 1; v < wid - 1; v++) if ((u + v) % 3 != 0) f.at(u, g + 4, v, mc(u % 2 == 0 ? "brown_carpet" : "green_carpet"));
        f.at(13, g + 4, 1, mc("barrel"));
        f.at(13, g + 4, wid - 2, mc("barrel"));
    }

    /** A little sailboat: a white hull five long, a mast, a white sail. */
    public static void sailboat(Put p, int x, int z, boolean alongX, int g) {
        Frame f = new Frame(p, x, z, 7, 3, alongX, true, g);
        for (int u = 0; u < 7; u++) for (int v = 0; v < 3; v++) {
            if (u == 6 && v != 1) continue;
            f.at(u, g, v, mc(v == 1 && u > 0 && u < 6 ? "spruce_slab[type=top]" : "white_concrete"));
        }
        for (int y = g + 1; y <= g + 7; y++) f.at(3, y, 1, mc("spruce_fence"));
        for (int y = g + 2; y <= g + 7; y++) for (int u = 4; u <= 4 + (g + 7 - y) / 2; u++) f.at(u, y, 1, mc("white_wool"));
    }
}
