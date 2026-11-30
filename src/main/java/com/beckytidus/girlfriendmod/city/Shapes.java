package com.beckytidus.girlfriendmod.city;

import net.minecraft.world.level.block.state.BlockState;

/** Round and slanted shapes for the landmarks: cylinders, cones, domes, pyramids, rings and straight lines in 3D. */
final class Shapes {
    private Shapes() {
    }

    /** A cylinder standing on y0, h high. Hollow: only the wall (1 thick). */
    static void cylinder(BuildQueue.Builder b, int cx, int y0, int cz, double r, int h, BlockState st, boolean hollow) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > r + 0.5) continue;
            if (hollow && d < r - 0.5) continue;
            for (int y = y0; y < y0 + h; y++) b.set(cx + dx, y, cz + dz, st);
        }
    }

    /** A flat disc. */
    static void disc(BuildQueue.Builder b, int cx, int y, int cz, double r, BlockState st) {
        cylinder(b, cx, y, cz, r, 1, st, false);
    }

    /** A ring (a circle's edge). */
    static void ring(BuildQueue.Builder b, int cx, int y, int cz, double r, BlockState st) {
        cylinder(b, cx, y, cz, r, 1, st, true);
    }

    /** A cone from radius r0 at y0 to a point h higher: a shell {@code shell} thick (0 = solid). */
    static void cone(BuildQueue.Builder b, int cx, int y0, int cz, double r0, int h, BlockState st, int shell) {
        for (int y = 0; y < h; y++) {
            double r = r0 * (1 - (double) y / h);
            int ri = (int) Math.ceil(r);
            for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > r + 0.5) continue;
                if (shell > 0 && d < r - shell - 0.5 && y < h - 2) continue;
                b.set(cx + dx, y0 + y, cz + dz, st);
            }
        }
    }

    /** A dome (half a sphere, squashed by {@code squash} upward), a shell. */
    static void dome(BuildQueue.Builder b, int cx, int y0, int cz, double r, double squash, BlockState st) {
        int ri = (int) Math.ceil(r), top = (int) Math.ceil(r * squash);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) for (int y = 0; y <= top; y++) {
            double d = Math.sqrt(dx * dx + dz * dz + (y / squash) * (y / squash));
            if (d <= r + 0.5 && d >= r - 1.2) b.set(cx + dx, y0 + y, cz + dz, st);
        }
    }

    /** An onion dome (the Taj's): a bulb wider than its base, then a point. */
    static void onion(BuildQueue.Builder b, int cx, int y0, int cz, double r, BlockState st) {
        int h = (int) (r * 2.6);
        for (int y = 0; y <= h; y++) {
            double t = (double) y / h;
            double rr = t < 0.45 ? r * (0.85 + 0.3 * Math.sin(t / 0.45 * Math.PI / 2)) : r * 1.15 * Math.cos((t - 0.45) / 0.55 * Math.PI / 2);
            ring(b, cx, y0 + y, cz, Math.max(0.4, rr), st);
            if (y == 0) disc(b, cx, y0, cz, rr, st);
        }
    }

    /** A pyramid: a square base {@code base} wide from (x0, z0), stepped, a shell {@code shell} thick. */
    static void pyramid(BuildQueue.Builder b, int x0, int y0, int z0, int base, BlockState st, int shell) {
        for (int y = 0; y < (base + 1) / 2; y++) {
            int a = x0 + y, c = x0 + base - 1 - y, e = z0 + y, f = z0 + base - 1 - y;
            for (int x = a; x <= c; x++) for (int z = e; z <= f; z++) {
                boolean edge = x - a < shell || c - x < shell || z - e < shell || f - z < shell;
                if (shell == 0 || edge) b.set(x, y0 + y, z, st);
            }
        }
    }

    /** A straight line between two points, {@code t} thick (a cube of that size at each step). */
    static void line(BuildQueue.Builder b, double x0, double y0, double z0, double x1, double y1, double z1, int t, BlockState st) {
        double len = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        int n = Math.max(1, (int) Math.ceil(len * 2));
        for (int i = 0; i <= n; i++) {
            double k = (double) i / n;
            int x = (int) Math.floor(x0 + (x1 - x0) * k), y = (int) Math.floor(y0 + (y1 - y0) * k), z = (int) Math.floor(z0 + (z1 - z0) * k);
            for (int a = 0; a < t; a++) for (int c = 0; c < t; c++) for (int e = 0; e < t; e++) b.set(x + a, y + c, z + e, st);
        }
    }

    /** A semicircular arch in the x (alongX) or z plane: the curve from one foot to the other, {@code thick} deep. */
    static void arch(BuildQueue.Builder b, int cx, int y0, int cz, double r, boolean alongX, int thick, BlockState st) {
        for (double a = 0; a <= Math.PI; a += 0.02) {
            int u = (int) Math.round(Math.cos(a) * r), v = (int) Math.round(Math.sin(a) * r);
            for (int k = 0; k < thick; k++) {
                if (alongX) b.set(cx + u, y0 + v, cz + k, st);
                else b.set(cx + k, y0 + v, cz + u, st);
            }
        }
    }

    /** A tree: a trunk and a round crown (for parks and avenues). */
    static void tree(BuildQueue.Builder b, int x, int y0, int z, int h, String leaves, String log) {
        for (int y = y0; y < y0 + h; y++) b.set(x, y, z, WorldTour.mc(log));
        int r = Math.max(2, h / 3);
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++)
            if (dx * dx + dy * dy + dz * dz <= r * r + 1) b.set(x + dx, y0 + h + dy, z + dz, leaves(leaves));
    }

    /** A palm: a curved trunk and fronds. */
    static void palm(BuildQueue.Builder b, int x, int y0, int z, int h) {
        for (int y = 0; y < h; y++) b.set(x + (y > h * 2 / 3 ? 1 : 0), y0 + y, z, WorldTour.mc("stripped_jungle_log"));
        int tx = x + 1, ty = y0 + h;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}})
            for (int k = 1; k <= 3; k++) b.set(tx + d[0] * k, ty - (k == 3 ? 1 : 0), z + d[1] * k, leaves("jungle_leaves"));
        b.set(tx, ty, z, leaves("jungle_leaves"));
    }

    static BlockState leaves(String name) {
        WorldTour.mc(name); // (checked)
        return CityBuilder.leaves(name);
    }
}
