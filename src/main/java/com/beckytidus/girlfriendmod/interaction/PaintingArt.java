package com.beckytidus.girlfriendmod.interaction;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;

/** Her paintings: little procedural pictures drawn in map colours (128x128). */
public final class PaintingArt {
    private PaintingArt() {
    }

    private static byte c(MapColor color, int shade) {
        Brightness b = switch (shade) {
            case 0 -> Brightness.LOWEST;
            case 1 -> Brightness.LOW;
            case 3 -> Brightness.HIGH;
            default -> Brightness.NORMAL;
        };
        return color.getPackedId(b);
    }

    private static boolean inHeart(double x, double y, double cx, double cy, double size) {
        double u = (x - cx) / size, v = -(y - cy) / size;
        double a = u * u + v * v - 1;
        return a * a * a - u * u * v * v * v <= 0;
    }

    public static byte[] paint(int kind, RandomSource r) {
        byte[] px = new byte[128 * 128];
        switch (kind) {
            case 0 -> { // sunset over our home
                MapColor[] sky = {MapColor.COLOR_PURPLE, MapColor.COLOR_MAGENTA, MapColor.COLOR_PINK, MapColor.COLOR_ORANGE, MapColor.COLOR_YELLOW};
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    int band = Math.min(4, y / 18);
                    byte col = c(sky[band], (x + y) % 7 == 0 ? 1 : 2);
                    double dx = x - 64, dy = y - 82;
                    if (dx * dx + dy * dy < 18 * 18) col = c(MapColor.GOLD, 3);
                    double hill = 92 + Math.sin(x / 14.0) * 6;
                    if (y > hill) col = c(MapColor.GRASS, y > 110 ? 1 : 2);
                    if (x > 78 && x < 106 && y > 74 && y < hill + 4 && y > 74) col = c(MapColor.WOOD, 1);
                    if (y <= 74 && y > 60 && Math.abs(x - 92) < (y - 60) * 1.1) col = c(MapColor.COLOR_RED, 1);
                    if (x > 86 && x < 92 && y > 88 && y < hill + 4) col = c(MapColor.COLOR_BROWN, 0);
                    if (x > 96 && x < 102 && y > 79 && y < 85) col = c(MapColor.GOLD, 3);
                    px[x + y * 128] = col;
                }
            }
            case 1 -> { // starry night for two
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_BLUE, y < 40 ? 0 : 1);
                    if (r.nextInt(70) == 0 && y < 90) col = c(MapColor.SNOW, 3);
                    double dx = x - 96, dy = y - 26;
                    if (dx * dx + dy * dy < 12 * 12 && (dx + 5) * (dx + 5) + dy * dy > 11 * 11) col = c(MapColor.SNOW, 2);
                    if (y > 100) col = c(MapColor.COLOR_GREEN, 0);
                    if (inHeart(x, y, 46, 50, 10)) col = c(MapColor.COLOR_PINK, 3);
                    px[x + y * 128] = col;
                }
                for (int[] f : new int[][]{{40, 84}, {54, 84}}) for (int y = f[1]; y < 101; y++) for (int x = f[0] - 3; x <= f[0] + 3; x++)
                    px[x + y * 128] = c(MapColor.COLOR_BLACK, y < f[1] + 6 ? 2 : 1);
            }
            case 2 -> { // flower field
                MapColor[] petals = {MapColor.COLOR_PINK, MapColor.COLOR_YELLOW, MapColor.COLOR_RED, MapColor.SNOW, MapColor.COLOR_PURPLE, MapColor.COLOR_LIGHT_BLUE};
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++)
                    px[x + y * 128] = y < 46 ? c(MapColor.COLOR_LIGHT_BLUE, y < 20 ? 2 : 3) : c(MapColor.PLANT, (x * 3 + y) % 5 == 0 ? 1 : 2);
                for (int i = 0; i < 160; i++) {
                    int fx = r.nextInt(124) + 2, fy = 50 + r.nextInt(76);
                    byte col = c(petals[r.nextInt(petals.length)], 3);
                    for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int xx = fx + d[0], yy = fy + d[1];
                        if (xx >= 0 && xx < 128 && yy < 128) px[xx + yy * 128] = col;
                    }
                }
            }
            case 3 -> { // my heart
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_PINK, ((x / 8) + (y / 8)) % 2 == 0 ? 2 : 3);
                    if (inHeart(x, y, 64, 66, 40)) col = c(MapColor.COLOR_RED, inHeart(x, y, 56, 56, 12) ? 3 : 2);
                    px[x + y * 128] = col;
                }
            }
            case 4 -> { // us, holding hands under a heart
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = y < 96 ? c(MapColor.COLOR_LIGHT_BLUE, 3) : c(MapColor.GRASS, 2);
                    if (inHeart(x, y, 64, 30, 16)) col = c(MapColor.COLOR_RED, 2);
                    px[x + y * 128] = col;
                }
                int[][] people = {{44, MapColor.COLOR_BLUE.id}, {84, MapColor.COLOR_PINK.id}};
                for (int[] pp : people) {
                    int cx = pp[0];
                    MapColor shirt = MapColor.byId(pp[1]);
                    for (int y = 52; y < 64; y++) for (int x = cx - 6; x <= cx + 6; x++) px[x + y * 128] = c(MapColor.TERRACOTTA_WHITE, 3); // head
                    for (int y = 50; y < 54; y++) for (int x = cx - 7; x <= cx + 7; x++) px[x + y * 128] = c(cx > 64 ? MapColor.COLOR_BROWN : MapColor.COLOR_BLACK, 1); // hair
                    for (int y = 64; y < 84; y++) for (int x = cx - 7; x <= cx + 7; x++) px[x + y * 128] = c(shirt, 2);
                    for (int y = 84; y < 98; y++) for (int x = cx - 6; x <= cx + 6; x++) if (Math.abs(x - cx) > 1) px[x + y * 128] = c(MapColor.COLOR_GRAY, 1);
                }
                for (int x = 51; x <= 77; x++) for (int y = 70; y < 73; y++) px[x + y * 128] = c(MapColor.TERRACOTTA_WHITE, 3); // holding hands
            }
            case 6 -> { // a red kiss on pink
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_PINK, (x * 7 + y * 3) % 11 == 0 ? 3 : 2);
                    double u = (x - 64) / 34.0, v = (y - 66) / 16.0;
                    double upper = v < 0 ? (u * u + (v + 0.55 - 0.35 * Math.cos(u * Math.PI * 1.1)) * (v + 0.55 - 0.35 * Math.cos(u * Math.PI * 1.1)) * 4) : 99;
                    double lower = v >= 0 ? (u * u + v * v * 1.3) : 99;
                    if ((upper < 1 || lower < 1) && Math.abs(v) > 0.06) col = c(MapColor.COLOR_RED, v < 0 ? 2 : 1);
                    if (lower < 0.25 && v > 0.3 && u > -0.3 && u < 0.1) col = c(MapColor.COLOR_RED, 3); // shine
                    px[x + y * 128] = col;
                }
            }
            case 7 -> { // a single red rose
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_BLACK, y % 9 == 0 ? 1 : 0);
                    if (Math.abs(x - 64 - Math.sin(y / 10.0) * 3) < 2 && y > 56 && y < 120) col = c(MapColor.PLANT, 1);
                    double dx = x - 64, dy = y - 42;
                    double rr = Math.sqrt(dx * dx + dy * dy), ang = Math.atan2(dy, dx);
                    if (rr < 22 + Math.sin(ang * 5) * 3) col = c(MapColor.COLOR_RED, ((int) (rr + ang * 4) % 7 < 2) ? 1 : 2);
                    if (rr < 6) col = c(MapColor.COLOR_RED, 0);
                    for (int[] leaf : new int[][]{{54, 80}, {74, 94}}) {
                        double lx = (x - leaf[0]) / 9.0, ly = (y - leaf[1]) / 4.0;
                        if (lx * lx + ly * ly < 1) col = c(MapColor.PLANT, 2);
                    }
                    px[x + y * 128] = col;
                }
                for (int i = 0; i < 6; i++) px[(48 + i * 5) + (30 + (i * 7) % 20) * 128] = c(MapColor.SNOW, 3); // dew
            }
            case 8 -> { // a kiss under the moon
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_PURPLE, y < 64 ? 0 : 1);
                    if (r.nextInt(90) == 0 && y < 70) col = c(MapColor.SNOW, 3);
                    double dx = x - 64, dy = y - 52;
                    if (dx * dx + dy * dy < 38 * 38) col = c(MapColor.COLOR_PINK, dx * dx + dy * dy < 34 * 34 ? 3 : 2);
                    // two silhouettes leaning in, noses almost touching
                    double h1x = (x - 50) / 10.0, h1y = (y - 54) / 11.0, h2x = (x - 77) / 10.0, h2y = (y - 56) / 11.0;
                    if (h1x * h1x + h1y * h1y < 1 || h2x * h2x + h2y * h2y < 1) col = c(MapColor.COLOR_BLACK, 0);
                    if (y > 64 && y < 128 && ((x > 38 && x < 60 && x - 38 > (y - 64) * -0.2) || (x > 68 && x < 92))) col = c(MapColor.COLOR_BLACK, 0);
                    if (y > 112) col = c(MapColor.COLOR_BLACK, 1);
                    px[x + y * 128] = col;
                }
                for (int y = 46; y < 62; y++) for (int x = 58; x < 70; x++) if (inHeart(x, y, 64, 50, 4)) px[x + y * 128] = c(MapColor.COLOR_RED, 3);
            }
            case 9 -> { // candlelit dinner for two
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_RED, y < 70 ? 0 : 1);
                    if (y > 78) col = c(MapColor.SNOW, (x + y) % 9 == 0 ? 1 : 2); // tablecloth
                    for (int cx : new int[]{50, 78}) {
                        if (Math.abs(x - cx) < 3 && y > 50 && y < 80) col = c(MapColor.SNOW, 3);
                        double fx = (x - cx) / 3.0, fy = (y - 45) / 6.0;
                        if (fx * fx + fy * fy < 1) col = c(MapColor.GOLD, fy < 0 ? 3 : 2);
                        double gx = (x - cx) / 18.0, gy = (y - 45) / 18.0;
                        if (gx * gx + gy * gy < 1 && col == c(MapColor.COLOR_RED, 0)) col = c(MapColor.COLOR_ORANGE, 0); // glow
                    }
                    for (int gx : new int[]{30, 98}) {
                        if (Math.abs(x - gx) < 6 && y > 66 && y < 74) col = c(MapColor.COLOR_RED, 2);         // wine
                        if (Math.abs(x - gx) < 1 && y >= 74 && y < 84) col = c(MapColor.SNOW, 3);              // stem
                    }
                    if (inHeart(x, y, 64, 98, 9)) col = c(MapColor.COLOR_PINK, 3);
                    px[x + y * 128] = col;
                }
            }
            case 10 -> { // her, in a red dress, by the window at night
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_BLUE, 0);
                    boolean window = x > 14 && x < 114 && y > 10 && y < 118 && Math.abs(x - 64) > 2 && Math.abs(y - 64) > 2;
                    if (window) col = r.nextInt(120) == 0 ? c(MapColor.SNOW, 3) : c(MapColor.COLOR_BLUE, 1);
                    double mx = x - 92, my = y - 30;
                    if (mx * mx + my * my < 10 * 10) col = c(MapColor.SNOW, 2);
                    // her silhouette: head, long hair, an hourglass in a red dress
                    double t = (y - 44) / 70.0;
                    double half = t < 0 ? 0 : t < 0.25 ? 8 + t * 10 : t < 0.45 ? 10.5 - (t - 0.25) * 22 : t < 0.7 ? 6 + (t - 0.45) * 40 : 16 - (t - 0.7) * 6;
                    double hx = (x - 56) / 8.0, hy = (y - 36) / 9.0;
                    if (hx * hx + hy * hy < 1) col = c(MapColor.COLOR_BROWN, 0);
                    if (t >= 0 && t <= 1 && Math.abs(x - 56) < half) col = c(MapColor.COLOR_RED, t < 0.45 ? 1 : 2);
                    if (t >= 0 && t < 0.35 && x > 56 - half - 4 && x < 56 - half + 1) col = c(MapColor.COLOR_BROWN, 0); // hair down her back
                    px[x + y * 128] = col;
                }
            }
            case 11 -> { // our love lock at sunset
                MapColor[] sky = {MapColor.COLOR_PURPLE, MapColor.COLOR_MAGENTA, MapColor.COLOR_ORANGE, MapColor.COLOR_YELLOW};
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(sky[Math.min(3, y / 22)], 2);
                    if (y > 88) col = c(MapColor.WATER, (x + y) % 5 == 0 ? 3 : 1);
                    if (y > 70 && y < 76) col = c(MapColor.COLOR_BLACK, 1); // the bridge rail
                    if (y >= 76 && y < 88 && x % 12 < 2) col = c(MapColor.COLOR_BLACK, 1);
                    if (inHeart(x, y, 64, 86, 10)) col = c(MapColor.GOLD, 3);
                    double sx = (x - 64) / 7.0, sy = (y - 70) / 7.0;
                    if (sy < 0 && sx * sx + sy * sy < 1 && sx * sx + sy * sy > 0.45) col = c(MapColor.GOLD, 2); // the shackle
                    px[x + y * 128] = col;
                }
            }
            case 12 -> { // a rainy-day kiss under one umbrella
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = c(MapColor.COLOR_GRAY, y < 90 ? 2 : 1);
                    if ((x * 5 + y * 3) % 23 == 0 && y < 110) col = c(MapColor.COLOR_LIGHT_BLUE, 3); // rain
                    double ux = (x - 64) / 34.0, uy = (y - 46) / 22.0;
                    if (uy < 0 && ux * ux + uy * uy < 1) col = c(MapColor.COLOR_PINK, uy < -0.5 ? 3 : 2);
                    if (Math.abs(x - 64) < 1 && y >= 46 && y < 66) col = c(MapColor.COLOR_BLACK, 1);
                    double a1x = (x - 54) / 7.0, a1y = (y - 60) / 8.0, a2x = (x - 74) / 7.0, a2y = (y - 61) / 8.0;
                    if (a1x * a1x + a1y * a1y < 1 || a2x * a2x + a2y * a2y < 1) col = c(MapColor.COLOR_BLACK, 0);
                    if (y > 68 && y < 112 && (Math.abs(x - 54) < 7 || Math.abs(x - 75) < 8)) col = c(x < 64 ? MapColor.COLOR_BLUE : MapColor.COLOR_RED, 1);
                    if (y >= 112) col = c(MapColor.WATER, 1);
                    px[x + y * 128] = col;
                }
            }
            case 13 -> { // rose petals in a heart, on our bed
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = y < 30 ? c(MapColor.WOOD, 1) : c(MapColor.SNOW, ((x / 4 + y / 4) % 2 == 0) ? 2 : 3);
                    if (y > 30 && y < 40 && x > 20 && x < 108) col = c(MapColor.SNOW, 3); // pillows
                    px[x + y * 128] = col;
                }
                for (int i = 0; i < 700; i++) {
                    int x = 20 + r.nextInt(88), y = 44 + r.nextInt(70);
                    if (inHeart(x, y, 64, 74, 26) && !inHeart(x, y, 64, 74, 17)) {
                        px[x + y * 128] = c(MapColor.COLOR_RED, 1 + r.nextInt(3));
                        if (x + 1 < 128) px[x + 1 + y * 128] = c(MapColor.COLOR_RED, 2);
                    }
                }
            }
            default -> { // the ocean
                for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                    byte col = y < 50 ? c(MapColor.COLOR_LIGHT_BLUE, 3) : c(MapColor.WATER, ((int) (y + Math.sin(x / 6.0 + y / 9.0) * 3)) % 6 == 0 ? 3 : y > 90 ? 1 : 2);
                    double dx = x - 30, dy = y - 28;
                    if (dx * dx + dy * dy < 10 * 10) col = c(MapColor.COLOR_YELLOW, 3);
                    if (y > 112) col = c(MapColor.SAND, 2);
                    px[x + y * 128] = col;
                }
            }
        }
        return px;
    }
}
