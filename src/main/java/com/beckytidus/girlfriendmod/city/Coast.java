package com.beckytidus.girlfriendmod.city;

import java.util.List;

/**
 * The coast: the land of the world map is one big island, and past its coastline the ocean goes on for ever. The
 * coastline runs round the city's middle about {@link #R} out, never a circle: big lobes and bays, smaller coves and
 * points on top. Out to sea, a couple of islands with towns of their own.
 * <p>
 * Pure arithmetic (offsets from the middle of the city), tested on its own. The land (Countryside) draws the sea, the
 * beaches and the islands from it; the places on the shore draw their own stretch from it too, so the two meet.
 */
public final class Coast {
    /** How far out the coast is on average, how far it swings in and out (the big lobes, then the coves). */
    public static final double R = 8400, LOBES = 650, COVES = 170;
    /** The sand along the shore (blocks), and the shallows (one block deep, then two, then three). */
    public static final double BEACH = 36, SHALLOW = 10, MIDDLE = 40;

    /** An island: its middle (offset from the city's middle) and its size. */
    public record Isle(String id, double x, double z, double r) {
    }

    /** The islands: south-west and south-east, well out to sea, each with a town in the middle. */
    public static final List<Isle> ISLES = List.of(
        isle("isla_azure", 140, R + 2300, 560),
        isle("palmcay", 38, R + 2100, 520));

    private static Isle isle(String id, double deg, double dist, double r) {
        double a = Math.toRadians(deg);
        return new Isle(id, Math.cos(a) * dist, Math.sin(a) * dist, r);
    }

    private Coast() {
    }

    /** The places on the shore (by id): where each sits, the coast runs nearly straight across it. */
    static final String[] SHORE = {"sunsetshores", "harbor"};
    /** Either side of a shore place (radians): straight this far, then blending back into the wild coast over BLEND. */
    static final double STRAIGHT = 0.078, BLEND = 0.06;

    /**
     * The coast's distance from the middle, in the direction {@code ang} (radians; 0 = east, pi/2 = south): big lobes
     * and bays, coves and points on top; and where a place sits on the shore, a nearly straight stretch across it (a
     * gentle wiggle left in), easing back into the wild coast either side.
     */
    public static double radius(double ang) {
        double r = natural(ang);
        for (String id : SHORE) {
            double a0 = shoreAngle(id), d = Math.abs(Math.IEEEremainder(ang - a0, 2 * Math.PI));
            if (d >= STRAIGHT + BLEND) continue;
            double line = natural(a0) / Math.cos(d) + 10 * Countryside.noise(Math.cos(ang) * 60 + 7.7, Math.sin(ang) * 60 - 3.1);
            double t = Countryside.smooth((d - STRAIGHT) / BLEND);
            r = line + (r - line) * t;
        }
        return r;
    }

    /** The wild coast: lobes and bays, coves and points. */
    static double natural(double ang) {
        double cx = Math.cos(ang), sz = Math.sin(ang);
        double lobes = Countryside.fbm(cx * 2.2 + 31.7, sz * 2.2 - 12.9, 3);
        double coves = Countryside.noise(cx * 11 + 5.3, sz * 11 + 77.1) * 0.7 + Countryside.noise(cx * 29 - 3.1, sz * 29 + 41.9) * 0.3;
        return R + LOBES * Math.clamp(lobes / 0.6, -1, 1) + COVES * coves;
    }

    /** How far inland a spot is from the mainland's coast (negative: out at sea), offsets from the city's middle. */
    public static double mainland(double dx, double dz) {
        double d = Math.hypot(dx, dz);
        return radius(Math.atan2(dz, dx)) - d;
    }

    /** How far inland a spot is on the nearest island (negative: at sea). */
    public static double island(double dx, double dz) {
        double best = -1e9;
        for (Isle i : ISLES) {
            double ox = dx - i.x(), oz = dz - i.z(), d = Math.hypot(ox, oz);
            if (d > i.r() * 1.6 + 200) continue;
            double a = Math.atan2(oz, ox);
            double r = i.r() * (1 + 0.16 * Countryside.noise(Math.cos(a) * 3 + i.x() / 997.0, Math.sin(a) * 3 + i.z() / 991.0)
                + 0.06 * Countryside.noise(Math.cos(a) * 13 - 7.7, Math.sin(a) * 13 + 2.2));
            best = Math.max(best, r - d);
        }
        return best;
    }

    /** How far inland (on the mainland or an island) a spot is; negative: how far out at sea. */
    public static double inland(double dx, double dz) {
        return Math.max(mainland(dx, dz), island(dx, dz));
    }

    /** How deep the sea is here (0 on land): 1 in the shallows, 2, then 3 out to sea. */
    public static int depth(double s) {
        if (s >= 0) return 0;
        return s > -SHALLOW ? 1 : s > -MIDDLE ? 2 : 3;
    }

    /** The direction (radians) a place on the shore sits in, by its id; NaN for anywhere else. */
    public static double shoreAngle(String id) {
        return switch (id) {
            case "sunsetshores" -> Math.toRadians(-82);
            case "harbor" -> Math.toRadians(182);
            default -> Double.NaN;
        };
    }

    /** How much of a shore place's depth (toward the sea) is land: the rest is its own stretch of sea. */
    public static final double LAND = 0.6;

    /**
     * Where a place on the coast goes (its middle, as offsets from the city's middle), or null for anywhere else: a
     * shore place straddles the coastline in its direction, {@link #LAND} of it on land; an island town sits in the
     * middle of its island.
     */
    public static double[] placeCentre(String id, int w, int d) {
        Isle i = isle(id);
        if (i != null) return new double[]{i.x(), i.z()};
        double a = shoreAngle(id);
        if (Double.isNaN(a)) return null;
        double half = seaAlongZ(id) ? d / 2.0 : w / 2.0;
        double r = radius(a) - (2 * half * LAND - half);
        return new double[]{Math.cos(a) * r, Math.sin(a) * r};
    }

    /** Whether a shore place's sea is to its north or south (else east or west). */
    public static boolean seaAlongZ(String id) {
        double a = shoreAngle(id);
        return Math.abs(Math.sin(a)) > Math.abs(Math.cos(a));
    }

    /** Whether a place is out on an island (no highway or railway reaches it: boats, or the travel menu). */
    public static boolean onIsland(String id) {
        for (Isle i : ISLES) if (i.id().equals(id)) return true;
        return false;
    }

    public static Isle isle(String id) {
        for (Isle i : ISLES) if (i.id().equals(id)) return i;
        return null;
    }
}
