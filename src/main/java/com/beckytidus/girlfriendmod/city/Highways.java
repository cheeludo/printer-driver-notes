package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The spread-out world map and the highways between its places.
 * <p>
 * The layout: the city (with its airport, beach, club and garage) in the middle, the districts on a ring 1600 out,
 * the first eight World Tour cities on a ring 3600 out and the rest on a ring 6000 out.
 * <p>
 * The highways: two lanes each way with a barrier down the middle, joining the places up. First the shortest set of
 * highways that reaches every place (no two of those ever cross), then extra links where they save a long way round
 * (a beltway round the districts, links between the World Tour cities), and expressways straight from the city out
 * to the World Tour. Where an extra link crosses another highway it
 * climbs over it on a bridge (ramps of 120 blocks, 10 up, pillars kept out of the lanes below). Each end leaves its
 * place by the middle of the side facing where it's going, and has a green sign with the name of the place.
 */
public final class Highways {
    /** Deck width, how high a bridge is, the length of a ramp, how far out of a place its slip road runs, and the flat bit at each end. */
    public static final int W = 19, UP = 10, RAMP = 120, OUT = 40, END_FLAT = 40;
    /**
     * The rings, round the (big) city: the districts, the countryside towns, then the World Tour (the first eight on
     * the inner ring, the rest and Neon City on the outer one).
     */
    public static final int R_DISTRICTS = 2300, R_TOWNS = 3300, R_INNER = 4400, R_OUTER = 6400, INNER_COUNT = 8;
    /** Extra links on top of the ones that reach everything. */
    public static final int MAX_EXTRAS = 60, MAX_EXPRESS = 8;
    /** Places this close to the city's middle are part of it (joined by its own streets, not highways). */
    public static final int METRO_R = 1300;
    /** Every place gets at least this many highways (so the network's woven together, not a tree with loose ends). */
    public static final int MIN_LINKS = 2;

    private Highways() {
    }

    /** A point on the map (x, z). */
    public record P(double x, double z) {
        public double dist(P o) {
            return Math.hypot(x - o.x, z - o.z);
        }
    }

    /**
     * One highway between places a and b: a's door (where it meets the place), the end of a's slip road, the end of
     * b's slip road and b's door. The main run is between the two slip ends; bumps are bridges along it (where along
     * from a's end, and half the length of the flat top).
     */
    public record Road(String a, String b, P inA, P outA, P outB, P inB, boolean extra, List<double[]> bumps) {
        public double length() {
            return outA.dist(outB);
        }

        public double dx() {
            return (outB.x - outA.x) / length();
        }

        public double dz() {
            return (outB.z - outA.z) / length();
        }

        /** The point s along the main run. */
        public P at(double s) {
            return new P(outA.x + dx() * s, outA.z + dz() * s);
        }

        /** How high above the ground the road is, s along the main run (0 on the ground, UP on a bridge). */
        public double height(double s) {
            double h = 0;
            for (double[] bump : bumps) {
                double d = Math.abs(s - bump[0]), half = bump[1];
                if (d <= half) return UP;
                if (d >= half + RAMP) continue;
                double t = 1 - (d - half) / RAMP;
                h = Math.max(h, UP * t * t * (3 - 2 * t));
            }
            return h;
        }

        /** Every straight piece: a's slip road, the main run, b's slip road. */
        public P[][] pieces() {
            return new P[][]{{inA, outA}, {outA, outB}, {outB, inB}};
        }
    }

    /** Where two highways cross: the one on the bridge, the one underneath, the spot and the angle (degrees, 0-90). */
    public record Cross(int upper, int lower, P at, double angle) {
    }

    /** The whole plan: the places joined (by id), the highways, the bridges, and any place no highway could reach. */
    public record Plan(List<String> nodes, List<Road> roads, List<Cross> crossings, List<String> unreached) {
        public double length() {
            double n = 0;
            for (Road r : roads) n += r.length() + r.inA.dist(r.outA) + r.outB.dist(r.inB);
            return n;
        }
    }

    // ---------------------------------------------------------------- the layout

    /** Where each district and World Tour city goes, round a city whose middle is (cx, cz): id → {x0, z0} (the corner). */
    public static Map<String, int[]> spread(int cx, int cz) {
        Map<String, int[]> out = new LinkedHashMap<>();
        Districts.Kind[] ring1 = java.util.Arrays.copyOf(Districts.ALL, Districts.ALL.length + Districts.EXTRA.length);
        System.arraycopy(Districts.EXTRA, 0, ring1, Districts.ALL.length, Districts.EXTRA.length);
        ring(out, ring1, cx, cz, R_DISTRICTS);
        Districts.Kind[] ring2 = java.util.Arrays.copyOf(Districts.TOWNS, Districts.TOWNS.length + 2 + Districts.MORE.length);
        ring2[Districts.TOWNS.length] = Districts.CORAL;
        ring2[Districts.TOWNS.length + 1] = Districts.SNOW;
        // the newer places go round the same ring, each between two older ones (so the ring stays mixed)
        for (int i = 0; i < Districts.MORE.length; i++) ring2[Districts.TOWNS.length + 2 + i] = Districts.MORE[i];
        ring2 = interleave(ring2, Districts.TOWNS.length + 2);
        ring(out, ring2, cx, cz, R_TOWNS);
        Districts.Kind[] tour = Districts.TOUR;
        int ni = Math.min(INNER_COUNT, tour.length);
        ring(out, java.util.Arrays.copyOfRange(tour, 0, ni), cx, cz, R_INNER);
        Districts.Kind[] ring4 = java.util.Arrays.copyOf(java.util.Arrays.copyOfRange(tour, ni, tour.length), tour.length - ni + 1 + Districts.MORE_FAR.length);
        ring4[tour.length - ni] = Districts.NEON;
        for (int i = 0; i < Districts.MORE_FAR.length; i++) ring4[tour.length - ni + 1 + i] = Districts.MORE_FAR[i];
        ring4 = interleave(ring4, tour.length - ni + 1);
        ring(out, ring4, cx, cz, R_OUTER);
        // the coast: the shore places astride the coastline, the island towns out at sea
        for (Districts.Kind k : Districts.COAST) {
            double[] c = Coast.placeCentre(k.id(), k.w(), k.d());
            if (c != null) out.put(k.id(), new int[]{(int) Math.round(cx + c[0]) - k.w() / 2, (int) Math.round(cz + c[1]) - k.d() / 2});
        }
        return out;
    }

    /** The first n places with the rest dealt in between them, one after every so many (so new ones spread round). */
    static Districts.Kind[] interleave(Districts.Kind[] ks, int n) {
        int extra = ks.length - n;
        if (extra <= 0) return ks;
        java.util.List<Districts.Kind> out = new java.util.ArrayList<>();
        int e = 0;
        for (int i = 0; i < n; i++) {
            out.add(ks[i]);
            // after the i-th old place, as many new ones as bring the count up to (i + 1) * extra / n
            while (e < extra && e < (long) (i + 1) * extra / n) out.add(ks[n + e++]);
        }
        while (e < extra) out.add(ks[n + e++]);
        return out.toArray(new Districts.Kind[0]);
    }

    /**
     * Places round a ring, packed by their widths with equal gaps between, leaving the railway's gap free (to the
     * north: the lanes it goes out and comes back in by, with room for its wide turns either side).
     */
    private static void ring(Map<String, int[]> out, Districts.Kind[] ks, int cx, int cz, int r) {
        double inner = r - 520; // (about where the railway passes inside them)
        double east = Math.asin(Railway.LANE_C / inner) + Railway.GAP_MARGIN / inner, west = Math.asin(Railway.LANE_D / inner) + Railway.GAP_MARGIN / inner;
        double from = Math.toRadians(Railway.GAP_ANGLE) + east, to = Math.toRadians(Railway.GAP_ANGLE) + 2 * Math.PI - west;
        double[] half = new double[ks.length];
        double total = 0;
        for (int i = 0; i < ks.length; i++) {
            half[i] = Math.hypot(ks[i].w(), ks[i].d()) / 2.0 / r; // (as wide as it could be, whichever way it faces)
            total += 2 * half[i];
        }
        double gap = ks.length > 1 ? Math.max(0, (to - from - total) / (ks.length - 1)) : 0;
        double a = from + (ks.length == 1 ? (to - from) / 2 - half[0] : 0);
        for (int i = 0; i < ks.length; i++) {
            a += half[i];
            int x = (int) Math.round(cx + Math.cos(a) * r) - ks[i].w() / 2, z = (int) Math.round(cz + Math.sin(a) * r) - ks[i].d() / 2;
            out.put(ks[i].id(), new int[]{x, z});
            a += half[i] + gap;
        }
    }

    // ---------------------------------------------------------------- the plan

    /**
     * Plans the highways between the places (and the city's ring road, {@code metro}, if there is one: the city
     * counts as one place, joined at its ring road).
     */
    public static Plan plan(List<WorldMap.Box> places, WorldMap.Box metro) {
        List<WorldMap.Box> nodes = new ArrayList<>();
        if (metro != null) nodes.add(metro);
        nodes.addAll(places);
        int n = nodes.size();
        List<String> ids = new ArrayList<>();
        for (WorldMap.Box b : nodes) ids.add(b.id());
        // every pair that can be joined in a straight line without going near anything else
        List<Road> cand = new ArrayList<>();
        for (int i = 0; i < n; i++)
            for (int j = i + 1; j < n; j++) {
                Road r = road(nodes.get(i), nodes.get(j), metro);
                if (r != null && clearOfPlaces(r, nodes)) cand.add(r);
            }
        cand.sort(java.util.Comparator.comparingDouble(Road::length));
        // the shortest set that reaches everything
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        List<Road> roads = new ArrayList<>();
        List<Cross> crossings = new ArrayList<>();
        List<Road> rest = new ArrayList<>();
        for (Road r : cand) {
            int a = find(parent, ids.indexOf(r.a())), b = find(parent, ids.indexOf(r.b()));
            if (a == b) {
                rest.add(r);
                continue;
            }
            // (straight lines between neighbours almost never cross, but the slip roads can make them: then a bridge)
            Road placed = withBridges(r, roads, crossings, false, false, false);
            if (placed == null) {
                rest.add(r);
                continue;
            }
            parent[a] = b;
            roads.add(placed);
        }
        // expressways: straight out of the city to the World Tour, over the beltway round the districts
        int expressways = 0;
        if (metro != null) {
            P mc = centre(metro);
            for (Road r : new ArrayList<>(rest)) {
                if (expressways >= MAX_EXPRESS) break;
                if (!r.a().equals(metro.id()) && !r.b().equals(metro.id())) continue;
                WorldMap.Box other = nodes.get(ids.indexOf(r.a().equals(metro.id()) ? r.b() : r.a()));
                if (centre(other).dist(mc) < R_DISTRICTS + 900) continue;
                if (!spreadOut(r, roads, 15)) continue;
                Road placed = withBridges(r, roads, crossings, true, true, true);
                if (placed == null) continue;
                roads.add(placed);
                rest.remove(r);
                expressways++;
            }
        }
        // extra links where the network goes a long way round
        int extras = 0;
        for (Road r : rest) {
            if (extras >= MAX_EXTRAS) break;
            if (find(parent, ids.indexOf(r.a())) != find(parent, ids.indexOf(r.b()))) {
                // (two parts the first pass couldn't join: join them, even if it means a bridge)
                Road placed = withBridges(r, roads, crossings, true, false, false);
                if (placed != null) {
                    parent[find(parent, ids.indexOf(r.a()))] = find(parent, ids.indexOf(r.b()));
                    roads.add(placed);
                }
                continue;
            }
            double around = network(ids, roads, r.a(), r.b());
            if (around < 1.35 * (r.length() + 2 * OUT)) continue;
            if (!spreadOut(r, roads, 22)) continue;
            Road placed = withBridges(r, roads, crossings, true, true, false);
            if (placed == null) continue;
            roads.add(placed);
            extras++;
        }
        // every place at least MIN_LINKS highways: the shortest more for any with fewer (bridges where they cross)
        for (int pass = 0; pass < MIN_LINKS; pass++)
            for (String id : ids) {
                if (links(roads, id) >= MIN_LINKS) continue;
                for (Road r : rest) {
                    if (roads.contains(r) || !(r.a().equals(id) || r.b().equals(id))) continue;
                    boolean dup = false;
                    for (Road o : roads) if ((o.a().equals(r.a()) && o.b().equals(r.b())) || (o.a().equals(r.b()) && o.b().equals(r.a()))) dup = true;
                    if (dup || !spreadOut(r, roads, 20)) continue;
                    Road placed = withBridges(r, roads, crossings, true, true, false);
                    if (placed == null) continue;
                    roads.add(placed);
                    break;
                }
            }
        List<String> unreached = new ArrayList<>();
        int root = n == 0 ? 0 : find(parent, 0);
        for (int i = 0; i < n; i++) if (find(parent, i) != root) unreached.add(ids.get(i));
        return new Plan(ids, roads, crossings, unreached);
    }

    /**
     * The shore places' highways, added to a plan already made (so nothing else moves): from the middle of each one's
     * land side (never its sea side) to the two nearest places it can reach tidily, over bridges where it crosses.
     */
    public static void addShore(Plan plan, List<WorldMap.Box> nodes, WorldMap.Box metro, List<WorldMap.Box> shore) {
        List<WorldMap.Box> all = new ArrayList<>(nodes);
        if (metro != null) all.add(metro);
        all.addAll(shore);
        for (WorldMap.Box c : shore) {
            P[] cd = landDoor(c);
            List<Road> cand = new ArrayList<>();
            List<WorldMap.Box> others = new ArrayList<>(nodes);
            if (metro != null) others.add(metro);
            for (WorldMap.Box o : others) {
                P[] od = door(o, cd[1], o == metro);
                Road r = new Road(c.id(), o.id(), cd[0], cd[1], od[1], od[0], true, new ArrayList<>());
                if (r.length() < 2 * END_FLAT + 40 || !clearOfPlaces(r, all)) continue;
                // (heading inland: never back along the shore past the place's own sides)
                if ((r.outB().x() - r.outA().x()) * (cd[1].x() - cd[0].x()) + (r.outB().z() - r.outA().z()) * (cd[1].z() - cd[0].z()) <= 0) continue;
                cand.add(r);
            }
            cand.sort(java.util.Comparator.comparingDouble(Road::length));
            int added = 0;
            for (Road r : cand) {
                if (added >= MIN_LINKS) break;
                if (!spreadOut(r, plan.roads(), 20)) continue;
                Road placed = withBridges(r, plan.roads(), plan.crossings(), true, true, false);
                if (placed == null) continue;
                plan.roads().add(placed);
                added++;
            }
            plan.nodes().add(c.id());
            if (added == 0) plan.unreached().add(c.id());
        }
    }

    /** A shore place's door: the middle of its land side (the sea's to the north or west), the slip road heading inland. */
    static P[] landDoor(WorldMap.Box b) {
        boolean seaNorth = Coast.seaAlongZ(b.id());
        double a = Coast.shoreAngle(b.id());
        P c = centre(b);
        if (seaNorth) {
            double nz = Math.sin(a) < 0 ? 1 : -1; // (sea to the north: out of the south side)
            double z = nz > 0 ? b.z1() : b.z0();
            return new P[]{new P(Math.floor(c.x()) + 0.5, z - nz * 2), new P(Math.floor(c.x()) + 0.5, z + nz * OUT)};
        }
        double nx = Math.cos(a) < 0 ? 1 : -1; // (sea to the west: out of the east side)
        double x = nx > 0 ? b.x1() : b.x0();
        return new P[]{new P(x - nx * 2, Math.floor(c.z()) + 0.5), new P(x + nx * OUT, Math.floor(c.z()) + 0.5)};
    }

    static int links(List<Road> roads, String id) {
        int n = 0;
        for (Road r : roads) if (r.a().equals(id) || r.b().equals(id)) n++;
        return n;
    }

    private static int find(int[] p, int i) {
        while (p[i] != i) {
            p[i] = p[p[i]];
            i = p[i];
        }
        return i;
    }

    /** A highway from a to b (no bridges yet), or null if they're too close to need one. */
    static Road road(WorldMap.Box a, WorldMap.Box b, WorldMap.Box metro) {
        P ca = centre(a), cb = centre(b);
        P[] da = door(a, cb, a == metro), db = door(b, ca, b == metro);
        Road r = new Road(a.id(), b.id(), da[0], da[1], db[1], db[0], false, new ArrayList<>());
        if (r.length() < 2 * END_FLAT + 40) return null;
        return r;
    }

    static P centre(WorldMap.Box b) {
        return new P((b.x0() + b.x1()) / 2.0, (b.z0() + b.z1()) / 2.0);
    }

    /**
     * Where a highway toward {@code to} leaves a place: {where it meets the place, the end of its slip road}. A
     * place's door is the middle of the side facing that way; the city's is where the line out of its middle crosses
     * its ring road (it joins the ring road from outside).
     */
    static P[] door(WorldMap.Box b, P to, boolean metro) {
        P c = centre(b);
        double dx = to.x() - c.x(), dz = to.z() - c.z();
        double hw = (b.x1() - b.x0()) / 2.0, hd = (b.z1() - b.z0()) / 2.0;
        if (metro) {
            double tx = dx == 0 ? Double.MAX_VALUE : hw / Math.abs(dx), tz = dz == 0 ? Double.MAX_VALUE : hd / Math.abs(dz);
            double t = Math.min(tx, tz);
            P at = new P(c.x() + dx * t, c.z() + dz * t);
            double nx = tx <= tz ? Math.signum(dx) : 0, nz = tx <= tz ? 0 : Math.signum(dz);
            // (beside the ring road, which is WorldMap.ROAD_W wide down the box's edge)
            int edge = WorldMap.ROAD_W / 2 + 1;
            return new P[]{new P(at.x() + nx * edge, at.z() + nz * edge), new P(at.x() + nx * (edge + OUT), at.z() + nz * (edge + OUT))};
        }
        double nx, nz;
        P at;
        if (Math.abs(dx) * hd >= Math.abs(dz) * hw) { // through the east or west side
            nx = Math.signum(dx);
            nz = 0;
            at = new P(nx > 0 ? b.x1() : b.x0(), Math.floor(c.z()) + 0.5);
        } else {
            nx = 0;
            nz = Math.signum(dz);
            at = new P(Math.floor(c.x()) + 0.5, nz > 0 ? b.z1() : b.z0());
        }
        return new P[]{new P(at.x() - nx * 2, at.z() - nz * 2), new P(at.x() + nx * OUT, at.z() + nz * OUT)};
    }

    /** The main run keeps well off every place (its own two as well: it mustn't cut back across a corner). */
    static boolean clearOfPlaces(Road r, List<WorldMap.Box> nodes) {
        for (WorldMap.Box b : nodes) {
            boolean own = b.id().equals(r.a()) || b.id().equals(r.b());
            double need = own ? W / 2.0 + 3 : W / 2.0 + 30;
            if (segBox(r.outA(), r.outB(), b) < need) return false;
            // the slip roads too (a little room: they start inside their own place)
            if (!own && (segBox(r.inA(), r.outA(), b) < W / 2.0 + 10 || segBox(r.outB(), r.inB(), b) < W / 2.0 + 10)) return false;
        }
        return true;
    }

    /** An extra link mustn't leave a place almost alongside another highway from there (so many degrees apart at least). */
    static boolean spreadOut(Road r, List<Road> roads, double degrees) {
        for (Road o : roads) {
            for (int e = 0; e < 2; e++) {
                String id = e == 0 ? r.a() : r.b();
                double rx = e == 0 ? r.dx() : -r.dx(), rz = e == 0 ? r.dz() : -r.dz();
                double ox, oz;
                if (o.a().equals(id)) {
                    ox = o.dx();
                    oz = o.dz();
                } else if (o.b().equals(id)) {
                    ox = -o.dx();
                    oz = -o.dz();
                } else continue;
                if (rx * ox + rz * oz > Math.cos(Math.toRadians(degrees))) return false;
            }
        }
        return true;
    }

    /** The shortest way from a to b along the highways so far (infinity if there's none). */
    static double network(List<String> ids, List<Road> roads, String a, String b) {
        Map<String, Double> dist = new java.util.HashMap<>();
        java.util.PriorityQueue<Object[]> pq = new java.util.PriorityQueue<>(java.util.Comparator.comparingDouble(e -> (Double) e[0]));
        dist.put(a, 0.0);
        pq.add(new Object[]{0.0, a});
        while (!pq.isEmpty()) {
            Object[] e = pq.poll();
            double d = (Double) e[0];
            String at = (String) e[1];
            if (at.equals(b)) return d;
            if (d > dist.getOrDefault(at, Double.MAX_VALUE)) continue;
            for (Road r : roads) {
                String to = r.a().equals(at) ? r.b() : r.b().equals(at) ? r.a() : null;
                if (to == null) continue;
                double nd = d + r.length() + 2 * OUT;
                if (nd < dist.getOrDefault(to, Double.MAX_VALUE)) {
                    dist.put(to, nd);
                    pq.add(new Object[]{nd, to});
                }
            }
        }
        return Double.MAX_VALUE;
    }

    /**
     * The road with a bridge over every highway it crosses, or null if it can't be done tidily: it crosses a slip road,
     * runs close alongside another highway, crosses at a shallow angle, too near an end for the ramps, or where the
     * other one is up on a bridge itself. A skyway is up on pillars the whole way (down only at its ends), so it can
     * cross anything on the ground along its middle. The crossings are added to {@code crossings} (only if it's
     * accepted). Two highways out of the same place that cross right by its door just meet there.
     */
    static Road withBridges(Road r, List<Road> roads, List<Cross> crossings, boolean bridgesAllowed, boolean extra, boolean skyway) {
        List<double[]> bumps = new ArrayList<>();
        double len = r.length();
        if (skyway) {
            double half = len / 2 - END_FLAT - RAMP - 10;
            if (half < 100) return null;
            bumps.add(new double[]{len / 2, half});
        }
        Road shaped = new Road(r.a(), r.b(), r.inA(), r.outA(), r.outB(), r.inB(), extra, bumps);
        List<Cross> found = new ArrayList<>();
        int me = roads.size();
        for (int k = 0; k < roads.size(); k++) {
            Road o = roads.get(k);
            boolean sharesEnd = o.a().equals(r.a()) || o.a().equals(r.b()) || o.b().equals(r.a()) || o.b().equals(r.b());
            // slip roads: never crossed (they're down at a place's door)
            P[][] mine = r.pieces(), theirs = o.pieces();
            if (!sharesEnd)
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++) {
                        if (i == 1 && j == 1) continue;
                        if (cross(mine[i][0], mine[i][1], theirs[j][0], theirs[j][1]) != null) return null;
                    }
            double[] hit = cross(r.outA(), r.outB(), o.outA(), o.outB());
            if (hit != null && sharesEnd && nearShared(r, o, r.at(hit[0] * len))) hit = null; // (they meet at the door)
            if (hit == null) {
                // not crossing: then not running close alongside either (away from a shared end, and unless one's up above the other)
                if (segSeg(shaped, o, sharesEnd) < W + 6) return null;
                continue;
            }
            if (!bridgesAllowed) return null;
            double s = hit[0] * len, so = hit[1] * o.length();
            double cos = Math.abs(r.dx() * o.dx() + r.dz() * o.dz());
            double angle = Math.toDegrees(Math.acos(Math.min(1, cos)));
            if (angle < (skyway ? 20 : 35)) return null;
            double sin = Math.sin(Math.toRadians(angle));
            double half = (W / 2.0 + 3) / sin + (W / 2.0 + 1) * cos / sin + 4;
            if (skyway) {
                // up the whole way across
                if (shaped.height(s - half) < UP - 1e-9 || shaped.height(s + half) < UP - 1e-9) return null;
            } else {
                if (s < END_FLAT + RAMP + half || s > len - END_FLAT - RAMP - half) return null;
                bumps.add(new double[]{s, half});
            }
            // the one underneath has to be on the ground there (and well away from its own ends)
            if (so < END_FLAT + W || so > o.length() - END_FLAT - W) return null;
            double reach = (W / 2.0 + 3) / sin + W;
            for (double t = so - reach; t <= so + reach; t += 2) if (o.height(t) > 0.01) return null;
            found.add(new Cross(me, k, r.at(s), angle));
        }
        crossings.addAll(found);
        return new Road(r.a(), r.b(), r.inA(), r.outA(), r.outB(), r.inB(), extra, bumps);
    }

    /** Whether p is right by the end two highways share (within 150 of its slip road's end). */
    private static boolean nearShared(Road r, Road o, P p) {
        for (P e : new P[]{o.outA(), o.outB()})
            for (P f : new P[]{r.outA(), r.outB()})
                if (e.dist(f) < 1 && p.dist(e) < 150) return true;
        return false;
    }

    /** Where segments a0-a1 and b0-b1 cross: {how far along a (0-1), how far along b}, or null. */
    static double[] cross(P a0, P a1, P b0, P b1) {
        double rx = a1.x() - a0.x(), rz = a1.z() - a0.z(), sx = b1.x() - b0.x(), sz = b1.z() - b0.z();
        double den = rx * sz - rz * sx;
        if (Math.abs(den) < 1e-9) return null;
        double qx = b0.x() - a0.x(), qz = b0.z() - a0.z();
        double t = (qx * sz - qz * sx) / den, u = (qx * rz - qz * rx) / den;
        if (t <= 0 || t >= 1 || u <= 0 || u >= 1) return null;
        return new double[]{t, u};
    }

    /** How close two main runs come (leaving out the first and last 150 blocks next to a shared place). */
    static double segSeg(Road r, Road o, boolean sharesEnd) {
        double best = Double.MAX_VALUE;
        double skip = sharesEnd ? 150 : 0;
        for (double s = skip; s <= r.length() - skip; s += 8) {
            if (r.height(s) >= UP - 1e-9) continue; // (up on a skyway: over whatever's below)
            P p = r.at(s);
            boolean nearShared = false;
            if (sharesEnd) for (P end : new P[]{o.outA(), o.outB()}) if (p.dist(end) < 150) nearShared = true;
            if (nearShared) continue;
            best = Math.min(best, pointSeg(p, o.outA(), o.outB()));
        }
        return best;
    }

    static double pointSeg(P p, P a, P b) {
        double vx = b.x() - a.x(), vz = b.z() - a.z(), len2 = vx * vx + vz * vz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((p.x() - a.x()) * vx + (p.z() - a.z()) * vz) / len2));
        return Math.hypot(p.x() - a.x() - vx * t, p.z() - a.z() - vz * t);
    }

    /** How close a segment comes to a box (0 if it goes through it). */
    static double segBox(P a, P b, WorldMap.Box box) {
        if (inBox(a, box) || inBox(b, box)) return 0;
        P[] c = {new P(box.x0(), box.z0()), new P(box.x1(), box.z0()), new P(box.x1(), box.z1()), new P(box.x0(), box.z1())};
        for (int i = 0; i < 4; i++) if (cross(a, b, c[i], c[(i + 1) % 4]) != null) return 0;
        double best = Double.MAX_VALUE;
        for (P q : c) best = Math.min(best, pointSeg(q, a, b));
        best = Math.min(best, pointBox(a, box));
        best = Math.min(best, pointBox(b, box));
        return best;
    }

    private static boolean inBox(P p, WorldMap.Box b) {
        return p.x() > b.x0() && p.x() < b.x1() && p.z() > b.z0() && p.z() < b.z1();
    }

    private static double pointBox(P p, WorldMap.Box b) {
        double dx = Math.max(Math.max(b.x0() - p.x(), 0), p.x() - b.x1()), dz = Math.max(Math.max(b.z0() - p.z(), 0), p.z() - b.z1());
        return Math.hypot(dx, dz);
    }

    /** Whether (x, z) is on (or right beside) any highway but number {@code except}: kept clear of pillars and digging. */
    static boolean onOther(List<Road> roads, int except, double x, double z) {
        P p = new P(x + 0.5, z + 0.5);
        for (int k = 0; k < roads.size(); k++) {
            if (k == except) continue;
            for (P[] seg : roads.get(k).pieces()) if (pointSeg(p, seg[0], seg[1]) < W / 2.0 + 2.5) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- laying it

    /** A place's name for its sign: just the letters (no picture at the front), in capitals. */
    public static String signName(String label) {
        String s = label.replaceAll("[^A-Za-z0-9 ]", "").trim().replaceAll(" +", " ").toUpperCase(java.util.Locale.ROOT);
        return s.isEmpty() ? "CITY" : s;
    }

    /** The build steps for highway number {@code i} of the plan (ground at g); {@code names} gives each place's sign. */
    public static List<Consumer<BuildQueue.Builder>> steps(Plan plan, int i, int g, Map<String, String> names) {
        Road r = plan.roads().get(i);
        List<Road> all = plan.roads();
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        // the bits of other highways near this one, so it never digs through or stands a pillar on them
        List<Road> near = new ArrayList<>();
        double[] box = bounds(r, 60);
        for (int k = 0; k < all.size(); k++) {
            if (k == i) continue;
            double[] o = bounds(all.get(k), 0);
            if (o[0] < box[2] && box[0] < o[2] && o[1] < box[3] && box[1] < o[3]) near.add(all.get(k));
        }
        double len = r.length();
        // the two corners where the slip roads meet the main run: a round patch of road
        for (P corner : new P[]{r.outA(), r.outB()}) steps.add(b -> {
            int rad = W / 2 + 1;
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad; dz++) {
                    if (dx * dx + dz * dz > rad * rad) continue;
                    int x = (int) Math.floor(corner.x()) + dx, z = (int) Math.floor(corner.z()) + dz;
                    b.set(x, g - 1, z, Districts.mc("stone"));
                    if (!onOther(near, -1, x, z)) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, z, CityBuilder.AIR);
                    b.set(x, g, z, Districts.mc("black_concrete"));
                }
        });
        // the slip roads (no barrier, so you can turn in)
        steps.add(b -> slip(b, r.inA(), r.outA(), g, near));
        steps.add(b -> slip(b, r.outB(), r.inB(), g, near));
        // the main run, in pieces of 200
        for (double s0 = 0; s0 < len; s0 += 200) {
            double a = s0, z1 = Math.min(len, s0 + 200);
            steps.add(b -> main(b, r, a, z1, g, near));
        }
        // the signs: just after leaving each end, on the right, saying where this highway goes
        steps.add(b -> {
            signAt(b, r, 90, true, names.getOrDefault(r.b(), r.b()), g, near);
            signAt(b, r, len - 90, false, names.getOrDefault(r.a(), r.a()), g, near);
        });
        return steps;
    }

    /** A road's extent (min x, min z, max x, max z), padded. */
    static double[] bounds(Road r, double pad) {
        double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
        for (P[] seg : r.pieces())
            for (P p : seg) {
                x0 = Math.min(x0, p.x());
                z0 = Math.min(z0, p.z());
                x1 = Math.max(x1, p.x());
                z1 = Math.max(z1, p.z());
            }
        return new double[]{x0 - pad, z0 - pad, x1 + pad, z1 + pad};
    }

    private static Roads.Style style(boolean median, boolean rails) {
        Roads.Style st = new Roads.Style();
        st.lanesEachWay = 2;
        st.median = median;
        st.rails = rails;
        st.lampEvery = 30;
        st.pillarEvery = 12;
        return st;
    }

    private static List<Vec3> path(P a, P b, double s0, double s1, java.util.function.DoubleUnaryOperator y) {
        double len = a.dist(b), dx = (b.x() - a.x()) / len, dz = (b.z() - a.z()) / len;
        List<Vec3> out = new ArrayList<>();
        int n = Math.max(1, (int) Math.ceil((s1 - s0) * 2));
        for (int k = 0; k <= n; k++) {
            double s = s0 + (s1 - s0) * k / n;
            out.add(new Vec3(a.x() + dx * s, y.applyAsDouble(s), a.z() + dz * s));
        }
        return out;
    }

    /** Ground made solid under the road and room above it (not where another highway is). */
    private static void prepare(BuildQueue.Builder b, List<Vec3> path, int g, List<Road> near) {
        java.util.Set<Long> done = new java.util.HashSet<>();
        for (int k = 0; k < path.size(); k++) {
            Vec3 p = path.get(k);
            Vec3 d = path.get(Math.min(path.size() - 1, k + 1)).subtract(path.get(Math.max(0, k - 1)));
            d = new Vec3(d.x, 0, d.z).normalize();
            int y = (int) Math.floor(p.y + 0.5);
            for (double o = -W / 2.0 - 1.5; o <= W / 2.0 + 1.5; o += 0.5) {
                int x = (int) Math.floor(p.x - d.z * o), z = (int) Math.floor(p.z + d.x * o);
                if (!done.add(((long) x << 32) ^ (z & 0xFFFFFFFFL))) continue;
                if (onOther(near, -1, x, z)) continue;
                if (y <= g) b.set(x, g - 1, z, Districts.mc("stone"));
                for (int yy = Math.max(g + 1, y + 1); yy <= y + 4; yy++) b.set(x, yy, z, CityBuilder.AIR);
                // a low ramp sits on a bank of earth
                if (y > g && y - g < 4) for (int yy = g + 1; yy < y; yy++) b.set(x, yy, z, Districts.mc("dirt"));
            }
        }
    }

    private static void slip(BuildQueue.Builder b, P from, P to, int g, List<Road> near) {
        List<Vec3> p = path(from, to, 0, from.dist(to), s -> g);
        prepare(b, p, g, near);
        Roads.lay(b, p, W, style(false, false));
    }

    private static void main(BuildQueue.Builder b, Road r, double s0, double s1, int g, List<Road> near) {
        java.util.function.DoubleUnaryOperator y = s -> g + r.height(s);
        prepare(b, path(r.outA(), r.outB(), s0, s1, y), g, near);
        // in runs that look the same: the barrier down the middle (not at the ends, where you turn in), rails when it's up
        double len = r.length();
        double a = s0;
        while (a < s1 - 0.01) {
            boolean median = a >= END_FLAT - 0.01 && a < len - END_FLAT - 0.01, up = r.height(a + 0.25) >= 2;
            double e = a;
            while (e < s1 - 0.01) {
                double next = Math.min(s1, e + 0.5);
                boolean m2 = next - 0.25 >= END_FLAT - 0.01 && next - 0.25 < len - END_FLAT - 0.01, u2 = r.height(next - 0.25) >= 2;
                if (m2 != median || u2 != up) break;
                e = next;
            }
            if (e <= a) e = Math.min(s1, a + 0.5);
            List<Vec3> run = path(r.outA(), r.outB(), a, e, y);
            Roads.Style st = style(median, up);
            List<int[]> deck = Roads.lay(b, run, W, st);
            if (up) {
                // a beam under the deck, and pillars (never in the lanes of the highway below)
                for (int[] c : deck) if (c[2] - g >= 4) b.set(c[0], c[2] - 1, c[1], Districts.mc("smooth_stone"));
                Roads.pillars(b, run, W, g, st, (px, pz) -> onOther(near, -1, px, pz));
            }
            a = e;
        }
    }

    /** A green sign beside the road s along it, for traffic heading to b ({@code toB}) or to a, with a place's name. */
    static boolean signAt(BuildQueue.Builder b, Road r, double s, boolean toB, String name, int g, List<Road> near) {
        if (s < 0 || s > r.length()) return false;
        double hx = toB ? r.dx() : -r.dx(), hz = toB ? r.dz() : -r.dz();
        P p = r.at(s);
        // it faces the oncoming traffic, square to the nearest compass direction
        Direction facing = Math.abs(hx) >= Math.abs(hz) ? (hx > 0 ? Direction.WEST : Direction.EAST) : (hz > 0 ? Direction.NORTH : Direction.SOUTH);
        String text = signName(name);
        int tw = Districts.textWidth(text, 1);
        int half = tw / 2 + 3, top = g + 13, bottom = top - 8;
        boolean ns = facing.getAxis() == Direction.Axis.Z;
        // on the right of the traffic, past the shoulder: as close as it fits clear of every road
        for (double off = W / 2.0 + 8; off <= W / 2.0 + 60; off += 4) {
            int cx = (int) Math.floor(p.x() - hz * off), cz = (int) Math.floor(p.z() + hx * off);
            boolean clear = true;
            for (int t = -half - 1; t <= half + 1 && clear; t++) {
                int x = ns ? cx + t : cx, z = ns ? cz : cz + t;
                if (onOther(near, -1, x, z) || pointSegAll(r, x, z) < W / 2.0 + 3) clear = false;
            }
            if (!clear) continue;
            BlockState board = Districts.mc("green_concrete"), post = Districts.mc("polished_andesite"), white = Districts.mc("white_concrete");
            for (int t = -half; t <= half; t++)
                for (int y = bottom; y <= top + 1; y++) b.set(ns ? cx + t : cx, y, ns ? cz : cz + t, board);
            // a white border, then the name, a block in front
            int fx = facing.getStepX(), fz = facing.getStepZ();
            for (int t = -half; t <= half; t++) {
                int x = (ns ? cx + t : cx) + fx, z = (ns ? cz : cz + t) + fz;
                b.set(x, top + 1, z, white);
                b.set(x, bottom, z, white);
            }
            Districts.sign(b, text, ns ? cx : cz, top - 1, ns ? cz + fz : cx + fx, facing, 1, white);
            for (int t : new int[]{-half + 1, half - 1})
                for (int y = g + 1; y < bottom; y++) b.set(ns ? cx + t : cx, y, ns ? cz : cz + t, post);
            return true;
        }
        return false;
    }

    private static double pointSegAll(Road r, int x, int z) {
        double best = Double.MAX_VALUE;
        for (P[] seg : r.pieces()) best = Math.min(best, pointSeg(new P(x + 0.5, z + 0.5), seg[0], seg[1]));
        return best;
    }

    /** The surface blocks a highway is made of (for checks). */
    public static final java.util.Set<String> SURFACE = java.util.Set.of("black_concrete", "yellow_concrete", "white_concrete", "polished_andesite");

    /** For checks: points along every highway (x, deck y above the ground, z), every {@code every} blocks, plus each slip road's middle. */
    public static List<double[]> samples(Plan plan, double every) {
        List<double[]> out = new ArrayList<>();
        for (Road r : plan.roads()) {
            for (double s = 20; s < r.length() - 20; s += every) {
                P p = r.at(s);
                // (off the barrier down the middle: a lane)
                double ox = -r.dz() * 4, oz = r.dx() * 4;
                out.add(new double[]{p.x() + ox, Math.floor(r.height(s) + 0.5), p.z() + oz});
            }
            for (P[] slip : new P[][]{{r.inA(), r.outA()}, {r.outB(), r.inB()}}) {
                double mx = (slip[0].x() + slip[1].x()) / 2, mz = (slip[0].z() + slip[1].z()) / 2;
                double len = slip[0].dist(slip[1]);
                double ox = -(slip[1].z() - slip[0].z()) / len * 4, oz = (slip[1].x() - slip[0].x()) / len * 4;
                out.add(new double[]{mx + ox, 0, mz + oz});
            }
        }
        return out;
    }

    /** Lays every highway in the plan right away (one queued build each). */
    public static void submitAll(ServerLevel level, Plan plan, int g, Map<String, String> names) {
        for (int i = 0; i < plan.roads().size(); i++) BuildQueue.submit(level, steps(plan, i, g, names), null, null);
    }
}
