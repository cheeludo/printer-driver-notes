package com.beckytidus.girlfriendmod.city;

import net.minecraft.server.MinecraftServer;

/**
 * The coastline as a place on the shore sees it. In the world map's world the coast is round the city's middle (the
 * same one the land draws, so the two meet); anywhere else (built in front of you) the place brings a stretch of coast
 * of its own, as if the city were where it would be.
 */
public final class Shore {
    /** The coast's middle (the city's middle, or a stand-in). */
    public final double cx, cz;

    private Shore(double cx, double cz) {
        this.cx = cx;
        this.cz = cz;
    }

    /** For a place with this id and box: the real coast if the box straddles it, else a stand-in that puts it there. */
    public static Shore of(MinecraftServer server, String id, int x0, int z0, int w, int d) {
        var place = server == null ? null : CityLife.place(server);
        if (place != null && place.span() > 0) {
            Shore real = new Shore(place.x0() + place.span() / 2, place.z0() + place.span() / 2);
            if (real.straddles(x0, z0, w, d)) return real;
        }
        return stand(id, x0, z0, w, d);
    }

    /** The stand-in: the city's middle where it would be if this box were in its spread-out spot. */
    public static Shore stand(String id, int x0, int z0, int w, int d) {
        double[] c = Coast.placeCentre(id, w, d);
        if (c == null) c = new double[]{0, 0};
        // the place's middle, less its offset from the city's middle (the same arithmetic as the spread, so it lands the same)
        return new Shore(Math.round(x0 + w / 2.0 - Math.round(c[0])), Math.round(z0 + d / 2.0 - Math.round(c[1])));
    }

    /** How far inland a spot is (negative: out at sea). */
    public double inland(double x, double z) {
        return Coast.inland(x - cx, z - cz);
    }

    /** Whether some of the box is sea and some land (the middle of each side checked, and its corners). */
    public boolean straddles(int x0, int z0, int w, int d) {
        boolean land = false, sea = false;
        for (int i = 0; i <= 4; i++)
            for (int j = 0; j <= 4; j++) {
                double s = inland(x0 + w * i / 4.0, z0 + d * j / 4.0);
                land |= s > 0;
                sea |= s < 0;
            }
        return land && sea;
    }

    /**
     * Along each row of a place whose sea is west (or each column, sea north), where the water starts: the first spot
     * from the sea side that's land, as an offset into the box (0 = the sea-side edge). {@code n}: how many rows,
     * {@code depth}: how far across.
     */
    public int[] waterline(int x0, int z0, int n, int depth, boolean seaNorth) {
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            int t = 0;
            while (t < depth && (seaNorth ? inland(x0 + i + 0.5, z0 + t + 0.5) : inland(x0 + t + 0.5, z0 + i + 0.5)) < 0) t++;
            out[i] = t;
        }
        return out;
    }

    /** A line smoothed by averaging over {@code r} either side (roads and rows of houses follow it without jagged steps). */
    public static int[] smooth(int[] line, int r) {
        int[] out = new int[line.length];
        for (int i = 0; i < line.length; i++) {
            double sum = 0;
            int n = 0;
            for (int k = Math.max(0, i - r); k <= Math.min(line.length - 1, i + r); k++) {
                sum += line[k];
                n++;
            }
            out[i] = (int) Math.round(sum / n);
        }
        return out;
    }
}
