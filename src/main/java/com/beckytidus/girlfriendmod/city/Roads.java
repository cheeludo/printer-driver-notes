package com.beckytidus.girlfriendmod.city;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Laying roads along any path: straight, curved, climbing or level. A path is a list of centre points (with heights)
 * about a block apart; a road is painted across it at each point. Roads off the ground stand on pillars that stop at
 * the ground or at whatever road is underneath, so highways can cross over each other at different levels.
 */
final class Roads {
    private Roads() {
    }

    /** How a road looks. */
    static final class Style {
        BlockState surface = Districts.mc("black_concrete"), centre = Districts.mc("yellow_concrete"), lane = Districts.mc("white_concrete"),
            edge = Districts.mc("polished_andesite"), rail = Districts.mc("polished_andesite_wall"), under = Districts.mc("smooth_stone"),
            pillar = Districts.mc("stone_bricks"), lamp = Districts.mc("sea_lantern");
        /** Lanes each way (the lines go between them), and whether there's a median barrier instead of a yellow line. */
        int lanesEachWay = 1;
        boolean median, rails = true, kerbs;
        int pillarEvery = 14, lampEvery = 18;
    }

    /** Points along a straight line, about one a block, with the height given by {@code y} of the distance along. */
    static List<Vec3> line(double x0, double z0, double x1, double z1, DoubleUnaryOperator y) {
        List<Vec3> out = new ArrayList<>();
        double len = Math.hypot(x1 - x0, z1 - z0);
        int n = Math.max(1, (int) Math.ceil(len * 2));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            out.add(new Vec3(x0 + (x1 - x0) * t, y.applyAsDouble(t * len), z0 + (z1 - z0) * t));
        }
        return out;
    }

    /** Points round part of a circle (angles in degrees, 0 = +x, 90 = +z), the height going from y0 to y1. */
    static List<Vec3> arc(double cx, double cz, double r, double a0, double a1, double y0, double y1) {
        List<Vec3> out = new ArrayList<>();
        double len = Math.abs(Math.toRadians(a1 - a0)) * r;
        int n = Math.max(2, (int) Math.ceil(len * 2));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, a = Math.toRadians(a0 + (a1 - a0) * t);
            // ease the climb in and out so the ends meet level roads smoothly
            double e = t * t * (3 - 2 * t);
            out.add(new Vec3(cx + Math.cos(a) * r, y0 + (y1 - y0) * e, cz + Math.sin(a) * r));
        }
        return out;
    }

    /** Lays the road along the path (heights are the road surface's block y). Returns the blocks it covered (x, z, y). */
    static List<int[]> lay(BuildQueue.Builder b, List<Vec3> path, double width, Style st) {
        List<int[]> deck = new ArrayList<>();
        double half = width / 2;
        int lanes = st.lanesEachWay * 2;
        double laneW = width / lanes;
        for (int i = 0; i < path.size(); i++) {
            Vec3 p = path.get(i);
            Vec3 d = path.get(Math.min(path.size() - 1, i + 1)).subtract(path.get(Math.max(0, i - 1)));
            d = new Vec3(d.x, 0, d.z);
            if (d.lengthSqr() < 1e-9) continue;
            d = d.normalize();
            Vec3 side = new Vec3(-d.z, 0, d.x);
            int y = (int) Math.floor(p.y + 0.5);
            for (double o = -half - 1; o <= half + 1; o += 0.4) {
                int x = (int) Math.floor(p.x + side.x * o), z = (int) Math.floor(p.z + side.z * o);
                double ao = Math.abs(o);
                BlockState s;
                boolean edgeZone = ao > half;
                if (edgeZone) {
                    // the shoulder: a kerb (red and white on a track) and a rail or a low wall
                    s = st.kerbs ? ((i / 6) % 2 == 0 ? Districts.mc("red_concrete") : Districts.mc("white_concrete")) : st.edge;
                    b.set(x, y, z, s);
                    if (st.rails && ao > half + 0.6) b.set(x, y + 1, z, st.rail);
                    continue;
                }
                s = st.surface;
                // markings: the middle (a yellow line, or a barrier), and dashed lines between lanes
                if (ao < 0.35) s = st.median ? st.edge : st.centre;
                else if (lanes > 2) {
                    double inLane = (o + half) / laneW;
                    double frac = inLane - Math.floor(inLane);
                    if ((frac < 0.06 || frac > 0.94) && (i / 6) % 2 == 0 && ao > 0.6) s = st.lane;
                }
                b.set(x, y, z, s);
                if (st.median && ao < 0.35) b.set(x, y + 1, z, st.rail);
                deck.add(new int[]{x, z, y});
            }
            // a beam under the deck (so it reads as a bridge from below)
            if (y > 0) for (double o = -half; o <= half; o += 0.5) {
                int x = (int) Math.floor(p.x + side.x * o), z = (int) Math.floor(p.z + side.z * o);
                if (b.get(x, y - 1, z) == null) b.set(x, y - 1, z, st.under);
            }
            // lamps on the right-hand shoulder
            if (st.lampEvery > 0 && i % (st.lampEvery * 2) == st.lampEvery) {
                int x = (int) Math.floor(p.x + side.x * (half + 0.8)), z = (int) Math.floor(p.z + side.z * (half + 0.8));
                for (int k = 1; k <= 4; k++) b.set(x, y + k, z, st.rail);
                b.set(x, y + 5, z, st.lamp);
            }
        }
        return deck;
    }

    /**
     * Pillars under a raised road, every so often along both edges, down to the ground (g); none where another road (or
     * anything) is underneath, so the lanes below stay clear. Call after laying every road, so it can see them.
     */
    static void pillars(BuildQueue.Builder b, List<Vec3> path, double width, int g, Style st) {
        pillars(b, path, width, g, st, (x, z) -> false);
    }

    /** The same, keeping pillars off the spots {@code keepClear} says (streets running underneath). */
    static void pillars(BuildQueue.Builder b, List<Vec3> path, double width, int g, Style st, java.util.function.BiPredicate<Integer, Integer> keepClear) {
        for (int i = 0; i < path.size(); i += st.pillarEvery * 2) {
            Vec3 p = path.get(i);
            int y = (int) Math.floor(p.y + 0.5);
            if (y - g < 4) continue; // low enough to sit on an embankment instead
            Vec3 d = path.get(Math.min(path.size() - 1, i + 1)).subtract(path.get(Math.max(0, i - 1)));
            d = new Vec3(d.x, 0, d.z);
            if (d.lengthSqr() < 1e-9) continue;
            d = d.normalize();
            Vec3 side = new Vec3(-d.z, 0, d.x);
            for (double o : new double[]{-width / 2 + 1, width / 2 - 1}) {
                int x = (int) Math.floor(p.x + side.x * o), z = (int) Math.floor(p.z + side.z * o);
                if (keepClear.test(x, z) || keepClear.test(x + 1, z + 1)) continue;
                // a road (or anything else) underneath: no pillar here, it would stand in the lanes below
                boolean blocked = false;
                for (int yy = y - 2; yy > g && !blocked; yy--)
                    for (int[] c : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) {
                        BlockState under = b.get(x + c[0], yy, z + c[1]);
                        if (under != null && !under.isAir() && under != st.pillar) blocked = true;
                    }
                if (blocked) continue;
                for (int yy = y - 2; yy > g; yy--) {
                    b.set(x, yy, z, st.pillar);
                    b.set(x + 1, yy, z, st.pillar);
                    b.set(x, yy, z + 1, st.pillar);
                    b.set(x + 1, yy, z + 1, st.pillar);
                }
            }
        }
    }

    /** Fills under a low road down to the ground (an embankment), where it's only a few blocks up. */
    static void embank(BuildQueue.Builder b, List<int[]> deck, int g, BlockState fill) {
        for (int[] c : deck) {
            if (c[2] - g >= 4 || c[2] <= g) continue;
            for (int yy = c[2] - 1; yy > g; yy--) if (b.get(c[0], yy, c[1]) == null) b.set(c[0], yy, c[1], fill);
        }
    }
}
