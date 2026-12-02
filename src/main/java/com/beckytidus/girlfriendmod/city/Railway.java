package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The railway: one main line through every place on the map, two tracks side by side on a viaduct: the regional
 * train on one, the high-speed train on the other, running opposite ways. From Central Station (by the edge of the
 * city) it runs out and round each ring of places in turn (the districts, the countryside towns, the World Tour
 * cities near and far), weaving to pass close by each place, out from one ring to the next through a gap left free
 * for it, and at the end straight back home through that gap, so it never crosses itself. Every place has two
 * stations, one on each side: the regional platform by its track, the high-speed platform by the other.
 * <p>
 * Curves are long and gentle everywhere (every corner of the route is a true circular sweep, as wide as the straights
 * either side allow), the deck keeps one height above the countryside on legs all the way along, and the line goes
 * round places instead of over them. Trains (see ride.Trains) run round on a timetable; the high-speed ones faster.
 * <p>
 * The plan is pure geometry and tested on its own; the heights come from the world as it's built.
 */
public final class Railway {
    /** The deck's height over the ground in the countryside, the room above buildings, the steepest climb, the cap. */
    public static final int UP = 20, CLEAR = 7, MAX_UP = 150, HALF = 3, PILLAR_EVERY = 16, LAMP_EVERY = 40, FILLET = 45, PLATFORM = 26;
    public static final double GRADE = 1.0 / 8;
    /** The longest a curve may reach back along the track before a stop (so a sharp turn, like into the city, still passes right by it). */
    public static final double MAX_TURN = 80;
    /** The two lines (by the track they run on) and their colours: teal for the regional, red for the high-speed. */
    public static final String[] LINE_NAMES = {"Regional", "High-Speed"};
    public static final int[] LINE_COLOURS = {0x1EC8C8, 0xE23B3B};
    /** Centre to centre of the two tracks; how far inside a place's near edge the line passes; the gentlest-curve cap. */
    public static final double TRACK_GAP = 7, PASS_BY = 70, R_CAP = 9000, CITY_GAP = 120;
    /** The lanes through the gap (how far either side of the gap's middle): out of the city, back in, and between rings. */
    public static final double LANE_A = 330, LANE_C = 650, LANE_D = 450;
    /** The gap the line uses to go out and come back: this way from the city (degrees; -90 = north). */
    public static final double GAP_ANGLE = -90;
    /** How far round a ring (blocks) a place must be from the gap's lanes, so the turns either side can be wide. */
    public static final double GAP_MARGIN = 650;
    /** For tests and the world check. */
    public static volatile int stationsBuilt, piecesBuilt;

    private Railway() {
    }

    public record P(double x, double z) {
    }

    /** A line: its name, the places it stops at (ids, in the order it reaches them), and where each station is. */
    public record Line(String name, List<String> stops, List<P> via) {
    }

    /** The plan: the city's middle, the two lines and their tracks, and the tightest curve anywhere (blocks). */
    public record Plan(P centre, List<Line> lines, List<Path> paths, double tightest) {
        public int stations() {
            int n = 0;
            for (Line l : lines) n += l.stops.size();
            return n;
        }
    }

    // ---------------------------------------------------------------- the plan

    static P centre(WorldMap.Box b) {
        return new P((b.x0() + b.x1()) / 2.0, (b.z0() + b.z1()) / 2.0);
    }

    /** How far a box reaches from its middle in direction (dx, dz) (a unit vector). */
    static double reach(WorldMap.Box b, double dx, double dz) {
        return Math.abs(dx) * (b.x1() - b.x0()) / 2.0 + Math.abs(dz) * (b.z1() - b.z0()) / 2.0;
    }

    /** Places far enough out to have stations of their own, in rings (by how far out they are), inner first. */
    static List<List<WorldMap.Box>> rings(List<WorldMap.Box> places, WorldMap.Box city, P cc) {
        List<WorldMap.Box> far = new ArrayList<>();
        for (WorldMap.Box b : places) {
            if (b == city) continue;
            P p = centre(b);
            if (city != null && Math.hypot(p.x - cc.x, p.z - cc.z) <= Highways.METRO_R) continue; // (the city's neighbours share Central Station)
            far.add(b);
        }
        far.sort(Comparator.comparingDouble(b -> Math.hypot(centre(b).x - cc.x, centre(b).z - cc.z)));
        List<List<WorldMap.Box>> rings = new ArrayList<>();
        List<WorldMap.Box> cur = new ArrayList<>();
        double last = -1;
        for (WorldMap.Box b : far) {
            double r = Math.hypot(centre(b).x - cc.x, centre(b).z - cc.z);
            if (!cur.isEmpty() && r > last * 1.25) {
                rings.add(cur);
                cur = new ArrayList<>();
            }
            cur.add(b);
            last = r;
        }
        if (!cur.isEmpty()) rings.add(cur);
        return rings;
    }

    /**
     * The route's corners, round the loop in the direction the high-speed train runs: along Central Station, out of the
     * city through the gap, round the first ring, out to the next, round it the other way, and so on, then straight
     * back in. Coordinates: u across the gap (positive to the east of its middle when it's north), v out along it.
     */
    public static List<P> route(List<WorldMap.Box> places) {
        WorldMap.Box city = null;
        for (WorldMap.Box b : places) if (b.id().equals("city")) city = b;
        P c;
        if (city != null) c = centre(city);
        else {
            double sx = 0, sz = 0;
            for (WorldMap.Box b : places) {
                sx += centre(b).x;
                sz += centre(b).z;
            }
            c = new P(sx / Math.max(1, places.size()), sz / Math.max(1, places.size()));
        }
        double ga = Math.toRadians(GAP_ANGLE);
        double dx = Math.cos(ga), dz = Math.sin(ga), px = -dz, pz = dx; // (out along the gap; across it)
        List<List<WorldMap.Box>> rings = rings(places, city, c);
        if (rings.isEmpty()) return List.of();
        // each ring: its places' corners (inside each place, by PASS_BY), and how near the city it comes
        int K = rings.size();
        List<List<double[]>> ringPts = new ArrayList<>(); // {psi, r}
        double rMin0 = Double.MAX_VALUE;
        for (List<WorldMap.Box> ring : rings) {
            List<double[]> pts = new ArrayList<>();
            for (WorldMap.Box b : ring) {
                P q = centre(b);
                double ox = q.x - c.x, oz = q.z - c.z, R = Math.hypot(ox, oz);
                double u = ox * px + oz * pz, v = ox * dx + oz * dz;
                double psi = Math.atan2(-u, v);
                double r = R - reach(b, ox / R, oz / R) - PASS_BY;
                pts.add(new double[]{psi, r});
            }
            ringPts.add(pts);
        }
        for (double[] q : ringPts.get(0)) rMin0 = Math.min(rMin0, q[1]);
        // the lanes, narrower for a small map
        double a = Math.min(LANE_A, 0.2 * rMin0), lc = Math.min(LANE_C, 0.4 * rMin0), ld = Math.min(LANE_D, 0.28 * rMin0);
        double vs = (city == null ? 0 : reach(city, dx, dz)) + CITY_GAP;
        List<double[]> uv = new ArrayList<>();
        // Central Station: along the city's edge, east to west
        uv.add(new double[]{a, vs});
        uv.add(new double[]{-a, vs});
        double start = -a;
        for (int k = 0; k < K; k++) {
            boolean west = k % 2 == 0; // (round the ring with psi rising: to the west first)
            double end = k == K - 1 ? a : west ? lc : -ld;
            List<double[]> pts = ringPts.get(k);
            double rr = Double.MAX_VALUE;
            for (double[] q : pts) rr = Math.min(rr, q[1]);
            double psS = Math.asin(Math.clamp(-start / rr, -1, 1)), psE = Math.asin(Math.clamp(-end / rr, -1, 1));
            psE += west ? 2 * Math.PI : -2 * Math.PI;
            // the places, in order round from the start
            List<double[]> ord = new ArrayList<>();
            for (double[] q : pts) {
                double p = q[0];
                if (west) {
                    while (p < psS) p += 2 * Math.PI;
                    while (p >= psS + 2 * Math.PI) p -= 2 * Math.PI;
                } else {
                    while (p > psS) p -= 2 * Math.PI;
                    while (p <= psS - 2 * Math.PI) p += 2 * Math.PI;
                }
                ord.add(new double[]{p, q[1]});
            }
            ord.sort((x, y) -> west ? Double.compare(x[0], y[0]) : Double.compare(y[0], x[0]));
            // the corners: the start, then round (a corner at least every 12 degrees, none within the margin of either end), the end
            List<double[]> arc = new ArrayList<>();
            arc.add(new double[]{psS, rr});
            arc.addAll(ord);
            arc.add(new double[]{psE, rr});
            uv.add(new double[]{-rr * Math.sin(psS), rr * Math.cos(psS)});
            double margin = Math.min(GAP_MARGIN / rr, Math.abs(psE - psS) / 6);
            for (int i = 0; i + 1 < arc.size(); i++) {
                double[] p0 = arc.get(i), p1 = arc.get(i + 1);
                int steps = Math.max(1, (int) Math.ceil(Math.abs(p1[0] - p0[0]) / Math.toRadians(12)));
                for (int q = 1; q <= steps; q++) {
                    double t = q / (double) steps;
                    double psi = p0[0] + (p1[0] - p0[0]) * t, r = p0[1] + (p1[1] - p0[1]) * t;
                    if (i + 1 == arc.size() - 1 && q == steps) break; // (the end is added below)
                    if (Math.abs(psi - psS) < margin || Math.abs(psi - psE) < margin) continue;
                    uv.add(new double[]{-r * Math.sin(psi), r * Math.cos(psi)});
                }
            }
            uv.add(new double[]{-rr * Math.sin(psE), rr * Math.cos(psE)});
            start = end;
        }
        // and back in to Central Station (the last ring ended in the return lane, u = a)
        List<P> out = new ArrayList<>();
        for (double[] q : uv) out.add(new P(c.x + dx * q[1] + px * q[0], c.z + dz * q[1] + pz * q[0]));
        // (no two corners on top of each other)
        for (int i = out.size() - 1; i > 0; i--) if (Math.hypot(out.get(i).x - out.get(i - 1).x, out.get(i).z - out.get(i - 1).z) < 1) out.remove(i);
        return out;
    }

    /**
     * The route as a smooth closed curve: each corner rounded off by a true circular sweep, as wide as it can be (up to
     * {@link #R_CAP}) sharing each straight between the corners at its two ends by how much each one turns. Returns the
     * points (about a block apart) and, in {@code tightest[0]}, the smallest radius of any sweep.
     */
    public static List<double[]> smooth(List<P> v, double[] tightest) {
        int m = v.size();
        double[] want = new double[m], theta = new double[m], len = new double[m];
        for (int i = 0; i < m; i++) {
            P a = v.get((i - 1 + m) % m), b = v.get(i), c = v.get((i + 1) % m);
            double l1 = Math.hypot(b.x - a.x, b.z - a.z), l2 = Math.hypot(c.x - b.x, c.z - b.z);
            len[i] = l2;
            double cos = ((b.x - a.x) * (c.x - b.x) + (b.z - a.z) * (c.z - b.z)) / Math.max(1e-9, l1 * l2);
            theta[i] = Math.acos(Math.clamp(cos, -1, 1));
            want[i] = theta[i] < 1e-4 ? 0 : R_CAP * Math.tan(Math.min(theta[i], 3.0) / 2);
        }
        double[] t = new double[m];
        for (int i = 0; i < m; i++) {
            int p = (i - 1 + m) % m;
            double before = want[i] + want[p] <= 0 ? 0 : len[p] * want[i] / (want[i] + want[p]);
            double after = want[i] + want[(i + 1) % m] <= 0 ? 0 : len[i] * want[i] / (want[i] + want[(i + 1) % m]);
            t[i] = Math.min(want[i], Math.min(before, after));
        }
        double tight = Double.MAX_VALUE;
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            P a = v.get((i - 1 + m) % m), b = v.get(i), c = v.get((i + 1) % m);
            double l1 = Math.hypot(b.x - a.x, b.z - a.z), l2 = Math.hypot(c.x - b.x, c.z - b.z);
            double d1x = (b.x - a.x) / l1, d1z = (b.z - a.z) / l1, d2x = (c.x - b.x) / l2, d2z = (c.z - b.z) / l2;
            if (t[i] < 1e-6) {
                pts.add(new double[]{b.x, b.z});
                continue;
            }
            double r = t[i] / Math.tan(theta[i] / 2);
            tight = Math.min(tight, r);
            double sx = b.x - d1x * t[i], sz = b.z - d1z * t[i];
            double turn = Math.signum(d1x * d2z - d1z * d2x);
            if (turn == 0) turn = 1;
            double nx = turn > 0 ? -d1z : d1z, nz = turn > 0 ? d1x : -d1x;
            double cx = sx + nx * r, cz = sz + nz * r;
            double a0 = Math.atan2(sz - cz, sx - cx);
            int k = Math.max(2, (int) Math.ceil(r * theta[i] / 2));
            for (int q = 0; q <= k; q++) {
                double ang = a0 + turn * theta[i] * q / k;
                pts.add(new double[]{cx + Math.cos(ang) * r, cz + Math.sin(ang) * r});
            }
        }
        if (tightest != null) tightest[0] = tight;
        return pts;
    }

    /** Points measured out a block apart round a closed curve. */
    static float[][] even(List<double[]> pts) {
        int np = pts.size();
        double total = 0;
        double[] cum = new double[np + 1];
        for (int i = 0; i < np; i++) {
            double[] a = pts.get(i), b = pts.get((i + 1) % np);
            total += Math.hypot(b[0] - a[0], b[1] - a[1]);
            cum[i + 1] = total;
        }
        int steps = Math.max(3, (int) Math.round(total));
        double step = total / steps;
        float[] xs = new float[steps], zs = new float[steps];
        int seg = 0;
        for (int q = 0; q < steps; q++) {
            double d = q * step;
            while (seg < np - 1 && cum[seg + 1] < d) seg++;
            double[] a = pts.get(seg), b = pts.get((seg + 1) % np);
            double l = cum[seg + 1] - cum[seg], f = l < 1e-9 ? 0 : (d - cum[seg]) / l;
            xs[q] = (float) (a[0] + (b[0] - a[0]) * f);
            zs[q] = (float) (a[1] + (b[1] - a[1]) * f);
        }
        return new float[][]{xs, zs};
    }

    /** One track: the route moved sideways by {@code off} (to the right of the way the route runs), run forwards or backwards. */
    static Path offsetTrack(List<double[]> curve, double off, boolean backwards) {
        int n = curve.size();
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double[] a = curve.get((i - 1 + n) % n), b = curve.get((i + 1) % n), p = curve.get(i);
            double tx = b[0] - a[0], tz = b[1] - a[1], l = Math.hypot(tx, tz);
            if (l < 1e-9) continue;
            pts.add(new double[]{p[0] - tz / l * off, p[1] + tx / l * off});
        }
        if (backwards) java.util.Collections.reverse(pts);
        float[][] e = even(pts);
        return new Path(e[0], e[1], new int[0]);
    }

    /** How far a point is from a box (0 inside). */
    static double toBox(WorldMap.Box b, double x, double z) {
        double ddx = Math.max(Math.max(b.x0() - x, 0), x - b.x1()), ddz = Math.max(Math.max(b.z0() - z, 0), z - b.z1());
        return Math.hypot(ddx, ddz);
    }

    /** The plan: the route, smoothed, its two tracks, and a station on each for every place (the city's at Central Station). */
    public static Plan plan(List<WorldMap.Box> places) {
        List<P> corners = route(places);
        WorldMap.Box city = null;
        for (WorldMap.Box b : places) if (b.id().equals("city")) city = b;
        P c = city != null ? centre(city) : new P(0, 0);
        if (corners.size() < 3) return new Plan(c, List.of(), List.of(), 0);
        double[] tight = new double[1];
        List<double[]> curve = smooth(corners, tight);
        // who gets a station: every place far enough out, and the city
        List<WorldMap.Box> served = new ArrayList<>();
        if (city != null) served.add(city);
        for (List<WorldMap.Box> ring : rings(places, city, city != null ? c : centreOf(places))) served.addAll(ring);
        List<Line> lines = new ArrayList<>();
        List<Path> paths = new ArrayList<>();
        for (int line = 0; line < 2; line++) {
            // the regional on the left of the route, run backwards; the high-speed on the right, run forwards: each
            // one's platforms on its own outer side
            Path p = offsetTrack(curve, line == 0 ? -TRACK_GAP / 2 : TRACK_GAP / 2, line == 0);
            p.speed = line == 0 ? REGIONAL_SPEED : FAST_SPEED;
            List<Object[]> st = new ArrayList<>();
            for (WorldMap.Box b : served) {
                P q = centre(b);
                int best = 0;
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < p.n; i++) {
                    double d = toBox(b, p.x[i], p.z[i]) * 1000 + Math.hypot(p.x[i] - q.x, p.z[i] - q.z);
                    if (d < bd) {
                        bd = d;
                        best = i;
                    }
                }
                st.add(new Object[]{b.id(), best});
            }
            st.sort(Comparator.comparingInt(o -> (Integer) o[1]));
            List<String> stops = new ArrayList<>();
            List<P> via = new ArrayList<>();
            int[] at = new int[st.size()];
            for (int i = 0; i < st.size(); i++) {
                stops.add((String) st.get(i)[0]);
                at[i] = (Integer) st.get(i)[1];
                via.add(new P(p.x[at[i]], p.z[at[i]]));
            }
            Path withStops = new Path(p.x, p.z, at);
            withStops.speed = p.speed;
            lines.add(new Line(LINE_NAMES[line], stops, via));
            paths.add(withStops);
        }
        return new Plan(c, lines, paths, tight[0]);
    }

    private static P centreOf(List<WorldMap.Box> places) {
        double sx = 0, sz = 0;
        for (WorldMap.Box b : places) {
            sx += centre(b).x;
            sz += centre(b).z;
        }
        return new P(sx / Math.max(1, places.size()), sz / Math.max(1, places.size()));
    }

    /** Top speeds (blocks a tick): the regional, and the high-speed (about 230 km/h). */
    public static final double REGIONAL_SPEED = 1.4, FAST_SPEED = 3.2;

    static double speedOf(String line) {
        return line.equals(LINE_NAMES[1]) ? FAST_SPEED : REGIONAL_SPEED;
    }

    // ---------------------------------------------------------------- the path a train follows

    /** A loop as points one block apart along the track: x, z, and the deck's height (filled in when it's built). */
    public static final class Path {
        public final float[] x, z, y;
        public final int n;
        /** Where along the path each stop is (index into the points), in the line's order. */
        public final int[] stopAt;
        /** The trains' top speed on it (blocks a tick). */
        public double speed = REGIONAL_SPEED;

        Path(float[] x, float[] z, int[] stopAt) {
            this.x = x;
            this.z = z;
            this.n = x.length;
            this.y = new float[n];
            this.stopAt = stopAt;
        }

        public double length() {
            return n;
        }

        private int wrap(int i) {
            return Math.floorMod(i, n);
        }

        /** A point on the track (s in blocks along it, wrapping round the loop). */
        public double[] at(double s) {
            s = ((s % n) + n) % n;
            int i = (int) Math.floor(s), j = wrap(i + 1);
            double f = s - i;
            return new double[]{x[i] + (x[j] - x[i]) * f, y[i] + (y[j] - y[i]) * f, z[i] + (z[j] - z[i]) * f};
        }

        /** The way the track runs there, as a Minecraft yaw (degrees; 0 = +z). */
        public float yaw(double s) {
            int i = (int) Math.floor(((s % n) + n) % n);
            int a = wrap(i - 2), b = wrap(i + 2);
            return (float) Math.toDegrees(Math.atan2(-(x[b] - x[a]), z[b] - z[a]));
        }

        /** How steep it is there (rise per block). */
        public double slope(double s) {
            int i = (int) Math.floor(((s % n) + n) % n);
            return (y[wrap(i + 2)] - y[wrap(i - 2)]) / 4.0;
        }
    }

    /**
     * The track through the via points, round the loop: straight between them, curving round each one (a sweep of
     * radius {@link #FILLET}, smaller where the legs are short), then measured out a block at a time.
     */
    public static Path path(List<P> via) {
        int m = via.size();
        List<double[]> pts = new ArrayList<>();
        List<Integer> viaIdx = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            P a = via.get((i - 1 + m) % m), b = via.get(i), c = via.get((i + 1) % m);
            double l1 = Math.hypot(b.x - a.x, b.z - a.z), l2 = Math.hypot(c.x - b.x, c.z - b.z);
            double d1x = (b.x - a.x) / l1, d1z = (b.z - a.z) / l1, d2x = (c.x - b.x) / l2, d2z = (c.z - b.z) / l2;
            double cos = Math.max(-1, Math.min(1, d1x * d2x + d1z * d2z));
            double theta = Math.acos(cos); // how much it turns
            double t = Math.min(Math.min(FILLET * Math.tan(theta / 2), MAX_TURN), Math.min(l1, l2) * 0.42);
            if (theta < 1e-3) t = 0;
            double sx = b.x - d1x * t, sz = b.z - d1z * t;
            viaIdx.add(pts.size());
            if (t < 1e-6) {
                pts.add(new double[]{b.x, b.z});
                continue;
            }
            // a true circular sweep from the start of the turn to its end
            double r = t / Math.tan(theta / 2);
            double turnSign = Math.signum(d1x * d2z - d1z * d2x);
            if (turnSign == 0) turnSign = 1; // (straight back the way it came: round to the left)
            double nx = turnSign > 0 ? -d1z : d1z, nz = turnSign > 0 ? d1x : -d1x;
            double cx = sx + nx * r, cz = sz + nz * r;
            double a0 = Math.atan2(sz - cz, sx - cx);
            int k = Math.max(2, (int) Math.ceil(r * theta));
            for (int q = 0; q <= k; q++) {
                double ang = a0 + turnSign * theta * q / k;
                pts.add(new double[]{cx + Math.cos(ang) * r, cz + Math.sin(ang) * r});
            }
        }
        // measure it out in equal steps of (very nearly) a block, all the way round and back to the start
        int np = pts.size();
        double total = 0;
        double[] cum = new double[np + 1];
        for (int i = 0; i < np; i++) {
            double[] a = pts.get(i), b = pts.get((i + 1) % np);
            total += Math.hypot(b[0] - a[0], b[1] - a[1]);
            cum[i + 1] = total;
        }
        int steps = Math.max(3, (int) Math.round(total));
        double step = total / steps;
        List<float[]> out = new ArrayList<>();
        int[] stopAt = new int[m];
        int seg = 0;
        for (int q = 0; q < steps; q++) {
            double d = q * step;
            while (seg < np - 1 && cum[seg + 1] < d) seg++;
            double[] a = pts.get(seg), b = pts.get((seg + 1) % np);
            double len = cum[seg + 1] - cum[seg], f = len < 1e-9 ? 0 : (d - cum[seg]) / len;
            out.add(new float[]{(float) (a[0] + (b[0] - a[0]) * f), (float) (a[1] + (b[1] - a[1]) * f)});
        }
        float[] xs = new float[out.size()], zs = new float[out.size()];
        for (int i = 0; i < out.size(); i++) {
            xs[i] = out.get(i)[0];
            zs[i] = out.get(i)[1];
        }
        // each stop: the point nearest its via spot
        for (int v = 0; v < m; v++) {
            P p = via.get(v);
            int best = 0;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < xs.length; i++) {
                double d = (xs[i] - p.x) * (xs[i] - p.x) + (zs[i] - p.z) * (zs[i] - p.z);
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            stopAt[v] = best;
        }
        return new Path(xs, zs, stopAt);
    }

    /**
     * The deck's height all the way round: {@code UP} over the ground, or {@code CLEAR} over the tallest thing under
     * the track where it crosses something tall, with ramps no steeper than {@link #GRADE} up to it and down after
     * (capped at {@link #MAX_UP}). {@code tallest(i)} gives the highest solid block across the track at point i, or
     * Integer.MIN_VALUE where there's nothing to look at.
     */
    public static void heights(Path p, int g, java.util.function.IntUnaryOperator tallest) {
        int n = p.n;
        double[] req = new double[n];
        double cap = g + MAX_UP;
        for (int i = 0; i < n; i++) {
            int t = tallest.applyAsInt(i);
            req[i] = Math.min(cap, Math.max(g + UP, t == Integer.MIN_VALUE ? g + UP : t + CLEAR));
        }
        double[] y = req.clone();
        // ramps: twice round each way, so it settles across the loop's start
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) y[i] = Math.max(y[i], y[Math.floorMod(i - 1, n)] - GRADE);
            for (int i = n - 1; i >= 0; i--) y[i] = Math.max(y[i], y[(i + 1) % n] - GRADE);
        }
        for (int i = 0; i < n; i++) p.y[i] = (float) Math.floor(y[i]);
        // (whole blocks, so the deck is laid in steps; trains glide up them)
    }

    // ---------------------------------------------------------------- saved: the lines the trains run on

    public static java.nio.file.Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_railway.bin");
    }

    /** The built lines (with heights), as the trains need them. */
    public record Built(List<Line> lines, List<Path> paths) {
    }

    private static Built loaded;
    private static MinecraftServer loadedFor;

    public static Built built(MinecraftServer server) {
        if (loadedFor == server && loaded != null) return loaded;
        loadedFor = server;
        loaded = null;
        var f = file(server);
        if (!java.nio.file.Files.exists(f)) return null;
        try (var in = new java.io.DataInputStream(new java.io.BufferedInputStream(java.nio.file.Files.newInputStream(f)))) {
            int nl = in.readInt();
            List<Line> lines = new ArrayList<>();
            List<Path> paths = new ArrayList<>();
            for (int l = 0; l < nl; l++) {
                String name = in.readUTF();
                int ns = in.readInt();
                List<String> stops = new ArrayList<>();
                List<P> via = new ArrayList<>();
                int[] stopAt = new int[ns];
                for (int s = 0; s < ns; s++) {
                    stops.add(in.readUTF());
                    via.add(new P(in.readDouble(), in.readDouble()));
                    stopAt[s] = in.readInt();
                }
                int n = in.readInt();
                float[] x = new float[n], z = new float[n];
                Path p = new Path(x, z, stopAt);
                for (int i = 0; i < n; i++) {
                    x[i] = in.readFloat();
                    z[i] = in.readFloat();
                    p.y[i] = in.readFloat();
                }
                p.speed = speedOf(name);
                lines.add(new Line(name, stops, via));
                paths.add(p);
            }
            loaded = new Built(lines, paths);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[railway] couldn't read the railway", e);
        }
        return loaded;
    }

    static void save(MinecraftServer server, Built b) {
        try (var out = new java.io.DataOutputStream(new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(file(server))))) {
            out.writeInt(b.lines.size());
            for (int l = 0; l < b.lines.size(); l++) {
                Line line = b.lines.get(l);
                Path p = b.paths.get(l);
                out.writeUTF(line.name);
                out.writeInt(line.stops.size());
                for (int s = 0; s < line.stops.size(); s++) {
                    out.writeUTF(line.stops.get(s));
                    out.writeDouble(line.via.get(s).x);
                    out.writeDouble(line.via.get(s).z);
                    out.writeInt(p.stopAt[s]);
                }
                out.writeInt(p.n);
                for (int i = 0; i < p.n; i++) {
                    out.writeFloat(p.x[i]);
                    out.writeFloat(p.z[i]);
                    out.writeFloat(p.y[i]);
                }
            }
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[railway] couldn't save the railway", e);
        }
        loaded = b;
        loadedFor = server;
    }

    /** For tests: forget what's loaded. */
    public static void forget() {
        loaded = null;
        loadedFor = null;
    }

    // ---------------------------------------------------------------- building it

    /** The tallest solid block across the track at point i (only looked at inside places, where buildings are). */
    static int tallest(net.minecraft.server.level.ServerLevel level, Path p, int i, List<WorldMap.Box> places, int g) {
        double x = p.x[i], z = p.z[i];
        boolean in = false;
        for (WorldMap.Box b : places) if (x >= b.x0() - 24 && x <= b.x1() + 24 && z >= b.z0() - 24 && z <= b.z1() + 24) in = true;
        if (!in) return Integer.MIN_VALUE;
        int j = Math.floorMod(i + 1, p.n);
        double tx = p.x[j] - x, tz = p.z[j] - z, l = Math.max(1e-6, Math.hypot(tx, tz));
        double nx = -tz / l, nz = tx / l;
        int best = Integer.MIN_VALUE;
        for (int o = -HALF - 2; o <= HALF + 10; o++) { // (the platform side too)
            int bx = (int) Math.floor(x + nx * o), bz = (int) Math.floor(z + nz * o);
            level.getChunk(bx >> 4, bz >> 4);
            best = Math.max(best, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1);
        }
        return best <= g ? Integer.MIN_VALUE : best;
    }

    /** Plans the railway for what's built, works out its heights from the world, saves it. Returns a summary (or null if there's nothing to join). */
    public static Built prepare(net.minecraft.server.level.ServerLevel level, List<WorldMap.Box> places, int g) {
        Plan plan = plan(places);
        if (plan.lines().isEmpty()) return null;
        for (Path p : plan.paths()) heights(p, g, i -> tallest(level, p, i, places, g));
        Built b = new Built(plan.lines(), plan.paths());
        save(level.getServer(), b);
        return b;
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** The track's blocks for points [from, to) of a line, as build steps (the station platforms with them). */
    public static List<Consumer<BuildQueue.Builder>> steps(Built built, int line, int g, List<WorldMap.Box> places, Map<String, String> names) {
        return steps(built, line, g, places, names, 0, Integer.MAX_VALUE);
    }

    /** How many points of track go in one build of the world map (so the ground it crosses can be let go of between them). */
    public static final int PART = 6000;

    /** The same for points [start, end) of a line only (and the stations in that stretch). */
    public static List<Consumer<BuildQueue.Builder>> steps(Built built, int line, int g, List<WorldMap.Box> places, Map<String, String> names, int start, int end) {
        Path p = built.paths().get(line);
        Line l = built.lines().get(line);
        int stop = Math.min(p.n, end);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        for (int a = Math.max(0, start); a < stop; a += 160) {
            int from = a, to = Math.min(stop, a + 160);
            steps.add(b -> {
                track(b, p, from, to, g, places);
                piecesBuilt++;
            });
        }
        for (int s = 0; s < l.stops().size(); s++) {
            int at = p.stopAt[s];
            if (at < start || at >= stop) continue;
            String name = names.getOrDefault(l.stops().get(s), l.stops().get(s));
            String title = l.stops().get(s).equals("city") ? "Central Station" : Highways.signName(name);
            int colour = LINE_COLOURS[Math.min(line, LINE_COLOURS.length - 1)];
            steps.add(b -> {
                station(b, p, at, title, colour);
                stationsBuilt++;
            });
        }
        return steps;
    }

    private static boolean inPlace(List<WorldMap.Box> places, int x, int z) {
        for (WorldMap.Box b : places) if (x >= b.x0() && x <= b.x1() && z >= b.z0() && z <= b.z1()) return true;
        return false;
    }

    /** Is it safe to put track here (nothing of a place's in the way)? */
    private static boolean free(BuildQueue.Builder b, int x, int y, int z, boolean inPlace) {
        if (!inPlace) return true;
        var st = b.level().getBlockState(new net.minecraft.core.BlockPos(x, y, z));
        return st.isAir() || st.canBeReplaced() || isOurs(st);
    }

    static boolean isOurs(BlockState st) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        return TRACK.contains(id);
    }

    /** What the track is made of (for checks). */
    public static final java.util.Set<String> TRACK = java.util.Set.of("iron_block", "dark_oak_planks", "andesite", "smooth_stone", "stone_bricks", "stone_brick_wall", "lantern");

    static void track(BuildQueue.Builder b, Path p, int from, int to, int g, List<WorldMap.Box> places) {
        // each block across the track, from the samples nearest the middle
        Map<Long, double[]> cells = new HashMap<>(); // {|offset|, y, along}
        for (int i = from; i < to; i++) {
            for (double half = 0; half < 1; half += 0.5) {
                double s = i + half;
                double[] at = p.at(s), ahead = p.at(s + 1);
                double tx = ahead[0] - at[0], tz = ahead[2] - at[2], l = Math.max(1e-6, Math.hypot(tx, tz));
                double nx = -tz / l, nz = tx / l;
                for (double o = -HALF - 0.5; o <= HALF + 0.5; o += 0.5) {
                    int bx = (int) Math.floor(at[0] + nx * o), bz = (int) Math.floor(at[2] + nz * o);
                    long k = net.minecraft.core.BlockPos.asLong(bx, 0, bz);
                    double[] c = cells.get(k);
                    if (c == null || Math.abs(o) < c[0]) cells.put(k, new double[]{Math.abs(o), p.y[i], i});
                }
            }
        }
        BlockState rail = mc("iron_block"), sleeper = mc("dark_oak_planks"), ballast = mc("andesite"), edge = mc("smooth_stone"), under = mc("stone_bricks"),
            wall = mc("stone_brick_wall"), lamp = mc("lantern"), air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (var e : cells.entrySet()) {
            int bx = net.minecraft.core.BlockPos.getX(e.getKey()), bz = net.minecraft.core.BlockPos.getZ(e.getKey());
            double o = e.getValue()[0];
            int y = (int) e.getValue()[1], along = (int) e.getValue()[2];
            boolean in = inPlace(places, bx, bz);
            if (!free(b, bx, y, bz, in) || !free(b, bx, y - 1, bz, in)) continue; // (a tower too tall to clear: the track leaves it standing)
            BlockState top;
            if (o <= 0.75) top = along % 3 == 0 ? sleeper : ballast;
            else if (o <= 1.5) top = rail;
            else if (o <= 2.5) top = along % 3 == 0 ? sleeper : edge;
            else top = under;
            b.set(bx, y, bz, top);
            b.set(bx, y - 1, bz, under);
            if (o > 2.5) {
                if (free(b, bx, y + 1, bz, in)) b.set(bx, y + 1, bz, wall);
                if (along % LAMP_EVERY == 0 && free(b, bx, y + 2, bz, in)) b.set(bx, y + 2, bz, lamp);
            } else for (int h = 1; h <= 5; h++) if (free(b, bx, y + h, bz, in) && !in) b.set(bx, y + h, bz, air);
        }
        // pillars down to the ground (not onto roads or into places)
        for (int i = from; i < to; i++) {
            if (i % PILLAR_EVERY != 0) continue;
            int x0 = (int) Math.floor(p.x[i]), z0 = (int) Math.floor(p.z[i]), y = (int) p.y[i];
            boolean ok = true;
            for (int dx = 0; dx <= 1 && ok; dx++)
                for (int dz = 0; dz <= 1 && ok; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    if (inPlace(places, x, z)) ok = false;
                    else {
                        var ground = b.level().getBlockState(new net.minecraft.core.BlockPos(x, g, z));
                        String gid = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ground.getBlock()).getPath();
                        if (Highways.SURFACE.contains(gid)) ok = false;
                        for (int h = g + 1; h < y - 1 && ok; h++) {
                            var st = b.level().getBlockState(new net.minecraft.core.BlockPos(x, h, z));
                            if (!st.isAir() && !st.canBeReplaced()) ok = false;
                        }
                    }
                }
            if (!ok) continue;
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++)
                    for (int h = g; h < y - 1; h++) b.set(x0 + dx, h, z0 + dz, under);
        }
    }

    /** A station by the track at point i: a platform on the right with a yellow edge, a canopy, benches, lamps, the name. */
    static void station(BuildQueue.Builder b, Path p, int i, String title, int colour) {
        double[] at = p.at(i), ahead = p.at(i + 1);
        double tx = ahead[0] - at[0], tz = ahead[2] - at[2], l = Math.max(1e-6, Math.hypot(tx, tz));
        tx /= l;
        tz /= l;
        double nx = -tz, nz = tx;
        int y = (int) p.y[Math.floorMod(i, p.n)];
        BlockState floor = mc("smooth_quartz"), line = mc("yellow_concrete"), roof = mc("white_concrete"), post = mc("iron_block"), bench = mc("dark_oak_slab"),
            light = mc("sea_lantern"), stripe = mc(stripeBlock(colour));
        for (int s = -PLATFORM; s <= PLATFORM; s++) {
            for (double o = HALF + 0.5; o <= HALF + 6.5; o += 0.5) {
                int bx = (int) Math.floor(at[0] + tx * s + nx * o), bz = (int) Math.floor(at[2] + tz * s + nz * o);
                b.set(bx, y, bz, o < HALF + 1.5 ? line : floor);
                b.set(bx, y - 1, bz, mc("stone_bricks"));
                for (int h = 1; h <= 4; h++) b.set(bx, y + h, bz, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                b.set(bx, y + 5, bz, o > HALF + 5.5 ? stripe : roof);
                if (o >= HALF + 6 && Math.abs(s) % 8 == 0) for (int h = 1; h <= 4; h++) b.set(bx, y + h, bz, post);
                if (Math.abs(o - (HALF + 5)) < 0.3 && Math.abs(s) % 8 == 4) b.set(bx, y + 1, bz, bench);
                if (Math.abs(o - (HALF + 3)) < 0.3 && Math.abs(s) % 6 == 0) b.set(bx, y + 4, bz, light);
            }
        }
        // the name, on a board along the back of the platform roof, facing the track: no wider than the platform,
        // dark with the line's colour round its edge, white letters on both sides
        int[] f = boardFront(p, i);
        Direction facing = Direction.from2DDataValue(f[6]);
        boolean ns = facing.getAxis() == Direction.Axis.Z;
        String text = boardText(title);
        int half = Districts.textWidth(text, 1) / 2 + 2;
        int cx = f[7], cz = f[8];
        lastBoardWidth = 2 * half + 1;
        for (int t = -half; t <= half; t++)
            for (int h = y + 6; h <= y + 12; h++) {
                boolean edge = h == y + 6 || h == y + 12 || Math.abs(t) == half;
                b.set(ns ? cx + t : cx, h, ns ? cz : cz + t, edge ? stripe : mc("black_concrete"));
            }
        Districts.sign(b, text, ns ? cx : cz, y + 11, ns ? cz + facing.getStepZ() : cx + facing.getStepX(), facing, 1, mc("white_concrete"));
        // and on the back, for anyone looking up at it from the street
        Direction back = facing.getOpposite();
        Districts.sign(b, text, ns ? cx : cz, y + 11, ns ? cz + back.getStepZ() : cx + back.getStepX(), back, 1, mc("white_concrete"));
    }

    /** The widest a station's name board gets (blocks): well inside the platform. */
    public static final int BOARD_MAX = 2 * PLATFORM - 8;
    public static int lastBoardWidth;

    /** A station's name as it fits on its board: whole words while they fit, cut short only if one word is too long. */
    public static String boardText(String title) {
        String text = title == null ? "" : title.trim().replaceAll("\\s+", " ");
        while (Districts.textWidth(text, 1) + 4 > BOARD_MAX && text.contains(" ")) text = text.substring(0, text.lastIndexOf(' '));
        while (Districts.textWidth(text, 1) + 4 > BOARD_MAX && text.length() > 1) text = text.substring(0, text.length() - 1);
        return text;
    }

    /**
     * Where the name board's letters are, for station i of a path: {x0, z0, x1, z1, yLow, yHigh, facing (2D value), boardX, boardZ}.
     * The letters sit one block in front of the board, toward the track.
     */
    public static int[] boardFront(Path p, int i) {
        double[] at = p.at(i), ahead = p.at(i + 1);
        double tx = ahead[0] - at[0], tz = ahead[2] - at[2], l = Math.max(1e-6, Math.hypot(tx, tz));
        double nx = -tz / l, nz = tx / l;
        int y = (int) p.y[Math.floorMod(i, p.n)];
        double ox = at[0] + nx * (HALF + 7), oz = at[2] + nz * (HALF + 7);
        Direction facing = Math.abs(nx) >= Math.abs(nz) ? (nx > 0 ? Direction.WEST : Direction.EAST) : (nz > 0 ? Direction.NORTH : Direction.SOUTH);
        boolean ns = facing.getAxis() == Direction.Axis.Z;
        int cx = (int) Math.floor(ox), cz = (int) Math.floor(oz);
        int fx = cx + facing.getStepX(), fz = cz + facing.getStepZ();
        int r = BOARD_MAX / 2 + 1;
        return new int[]{ns ? fx - r : fx, ns ? fz : fz - r, ns ? fx + r : fx, ns ? fz : fz + r, y + 6, y + 12, facing.get2DDataValue(), cx, cz};
    }

    static String stripeBlock(int colour) {
        return switch (colour) {
            case 0x1EC8C8 -> "cyan_concrete";
            case 0x8A5CFF -> "purple_concrete";
            case 0xE2BA5C -> "yellow_concrete";
            case 0xE23B3B -> "red_concrete";
            default -> "orange_concrete";
        };
    }
}
