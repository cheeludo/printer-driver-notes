package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The little things between the places, along every highway, each one placed by hand-made rules (the same every time,
 * built into the world with everything else): rows of trees along both sides (oak, birch, spruce or cherry, a kind for
 * each stretch, with gaps between stretches), a rest stop half way along every long highway (a gas station with its
 * pumps and shop, a diner, parking, picnic tables), billboards for the places on the map, farm stands with a pasture
 * behind, and farms (a farmhouse, a red barn, a silo, a fenced field of crops) set back from the road.
 * <p>
 * Nothing goes on a road, a bridge, a place, under the railway or on the beach: {@link #plan} works it all out (pure
 * arithmetic, tested on its own) and {@link #steps} builds it.
 */
public final class Roadside {
    public static final int TREE = 0, BILLBOARD = 1, REST_STOP = 2, FARM_STAND = 3, FARM = 4;
    public static final String[] KINDS = {"trees", "billboards", "rest stops", "farm stands", "farms"};
    /** Trees: how far apart along the road, how far out from its middle, how long a stretch of one kind is. */
    public static final int TREE_EVERY = 16, TREE_OUT = Highways.W / 2 + 9, STRETCH = 240;
    /** Details built in one step of the world map. */
    public static final int PER_STEP = 400;
    /** The billboards' words (two lines each): the places on the map, and a few roadside things. */
    public static final String[][] ADS = {{"SUNSET PIER", "RIDES & FUN"}, {"SEABREEZE", "CRUISES"}, {"FRESH PIES", "NEXT EXIT"}, {"PALM CAY", "RESORT"},
        {"FISH MARKET", "WEST HARBOR"}, {"FARM FRESH", "EGGS"}, {"THE LUXE", "SHOP & DINE"}, {"NEON CITY", "AFTER DARK"}, {"BUCKLE UP", "DRIVE SAFE"},
        {"ISLA AZURE", "BY BOAT"}, {"BROOKFIELD", "LIBRARY"}, {"SNOWPEAK", "SKI & STAY"}};

    private Roadside() {
    }

    /**
     * One detail: its kind, its footprint (corner and size), the way its front faces (toward the road: 0 north, 1 east,
     * 2 south, 3 west), a variant (the tree's kind, the billboard's words), and the point on the road's edge it's
     * joined to (a drive), if it has one.
     */
    public record Detail(int kind, int x, int z, int w, int d, int face, int variant, double ax, double az) {
        public boolean hits(int ox0, int oz0, int ox1, int oz1, int pad) {
            return x - pad < ox1 && ox0 < x + w + pad && z - pad < oz1 && oz0 < z + d + pad;
        }
    }

    // ---------------------------------------------------------------- the plan

    /** Where everything goes, along every highway of the plan. */
    public static List<Detail> plan(Highways.Plan plan, List<WorldMap.Box> places, List<Railway.Path> rail, double cx, double cz) {
        Grid g = new Grid(places, rail, plan.roads(), cx, cz);
        List<Detail> out = new ArrayList<>();
        List<Highways.Road> roads = plan.roads();
        // the bigger things first, then the trees round them
        for (int i = 0; i < roads.size(); i++) {
            Highways.Road r = roads.get(i);
            double len = r.length();
            int side0 = (Countryside.hash(i * 31L + 7, 11) & 1) == 0 ? 1 : -1;
            if (len > 1600)
                for (int k = 0; k <= 6; k++) {
                    double s = len / 2 + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 90;
                    if (place(g, out, r, i, REST_STOP, s, side0, 72, 50, 5, 0) || place(g, out, r, i, REST_STOP, s, -side0, 72, 50, 5, 0)) break;
                }
            int n = 0;
            for (double s = 320; s < len - 320; s += 650, n++) {
                int v = (int) Math.floorMod(Countryside.hash(i * 977L + n, 3), ADS.length);
                int along = Math.max(Districts.textWidth(ADS[v][0], 1), Districts.textWidth(ADS[v][1], 1)) + 8;
                place(g, out, r, i, BILLBOARD, s, n % 2 == 0 ? side0 : -side0, along, 3, 4, v);
            }
            n = 0;
            for (double s = 950; s < len - 400; s += 1500, n++) place(g, out, r, i, FARM_STAND, s, n % 2 == 0 ? -side0 : side0, 30, 34, 8, 0);
            n = 0;
            for (double s = 1500; s < len - 700; s += 2600, n++) place(g, out, r, i, FARM, s, n % 2 == 0 ? side0 : -side0, 100, 80, 40, n);
        }
        for (int i = 0; i < roads.size(); i++) {
            Highways.Road r = roads.get(i);
            double len = r.length();
            for (int side : new int[]{1, -1})
                for (double s = 70; s < len - 70; s += TREE_EVERY) {
                    int stretch = (int) (s / STRETCH);
                    long h = Countryside.hash(i * 7919L + stretch * 31L + (side > 0 ? 1 : 2), 97);
                    if (h % 3 == 0) continue; // (a gap: open country for a stretch)
                    if (r.height(s) > 0 || r.height(s - 6) > 0 || r.height(s + 6) > 0) continue; // (not by a bridge's ramps)
                    Highways.P p = r.at(s);
                    double nx = -r.dz() * side, nz = r.dx() * side;
                    int tx = (int) Math.floor(p.x() + nx * TREE_OUT), tz = (int) Math.floor(p.z() + nz * TREE_OUT);
                    Detail t = new Detail(TREE, tx - 2, tz - 2, 5, 5, 0, (int) ((h >>> 8) % 4), Double.NaN, Double.NaN);
                    if (g.clear(t, i, 10, 3)) {
                        out.add(t);
                        g.add(t);
                    }
                }
        }
        return out;
    }

    /**
     * Tries to put a building-sized detail beside road i, s along it on one side: its front toward the road, as close
     * as {@code gap} from the road's edge. True if it went in.
     */
    static boolean place(Grid g, List<Detail> out, Highways.Road r, int i, int kind, double s, int side, int along, int depth, int gap, int variant) {
        if (s < 120 || s > r.length() - 120) return false;
        // level road all along it (not by a bridge)
        for (double t = s - along / 2.0 - 40; t <= s + along / 2.0 + 40; t += 10) if (r.height(t) > 0) return false;
        Highways.P p = r.at(s);
        double nx = -r.dz() * side, nz = r.dx() * side;
        // its front toward the road: the way nearest to straight back at it
        int face = Math.abs(nx) > Math.abs(nz) ? (nx > 0 ? 3 : 1) : (nz > 0 ? 0 : 2);
        int w = face == 0 || face == 2 ? along : depth, d = face == 0 || face == 2 ? depth : along;
        double need = Highways.W / 2.0 + gap;
        for (double o = need + Math.min(w, d) / 2.0; o < need + Math.max(w, d) + 10; o += 1) {
            double mx = p.x() + nx * o, mz = p.z() + nz * o;
            int x0 = (int) Math.round(mx - w / 2.0), z0 = (int) Math.round(mz - d / 2.0);
            WorldMap.Box b = new WorldMap.Box("d", x0, z0, x0 + w, z0 + d);
            if (Highways.segBox(r.outA(), r.outB(), b) < need) continue;
            // the edge of the road straight in front of it, for its drive
            Detail det = new Detail(kind, x0, z0, w, d, face, variant, p.x() + nx * (Highways.W / 2.0 + 1), p.z() + nz * (Highways.W / 2.0 + 1));
            if (!g.clear(det, i, 18, 10)) return false;
            out.add(det);
            g.add(det);
            return true;
        }
        return false;
    }

    /** What's already there, for checking a detail doesn't land on anything: places, roads, the railway, the sea, each other. */
    static final class Grid {
        static final int CELL = 64;
        final List<WorldMap.Box> places;
        final List<Highways.Road> roads;
        final double cx, cz;
        final Map<Long, List<float[]>> rail = new HashMap<>();
        final Map<Long, List<Detail>> details = new HashMap<>();

        Grid(List<WorldMap.Box> places, List<Railway.Path> paths, List<Highways.Road> roads, double cx, double cz) {
            this.places = places;
            this.roads = roads;
            this.cx = cx;
            this.cz = cz;
            for (Railway.Path p : paths)
                for (int i = 0; i < p.n; i += 3) rail.computeIfAbsent(key(p.x[i], p.z[i]), k -> new ArrayList<>()).add(new float[]{p.x[i], p.z[i]});
        }

        static long key(double x, double z) {
            return ((long) Math.floorDiv((int) Math.floor(x), CELL) << 32) ^ (Math.floorDiv((int) Math.floor(z), CELL) & 0xffffffffL);
        }

        void add(Detail d) {
            for (int a = Math.floorDiv(d.x(), CELL); a <= Math.floorDiv(d.x() + d.w(), CELL); a++)
                for (int c = Math.floorDiv(d.z(), CELL); c <= Math.floorDiv(d.z() + d.d(), CELL); c++)
                    details.computeIfAbsent(((long) a << 32) ^ (c & 0xffffffffL), k -> new ArrayList<>()).add(d);
        }

        /** Clear of every place (by {@code placePad}), every road (its own main run aside), the railway, the sea and every other detail. */
        boolean clear(Detail d, int own, int placePad, int pad) {
            WorldMap.Box b = new WorldMap.Box("d", d.x(), d.z(), d.x() + d.w(), d.z() + d.d());
            for (WorldMap.Box p : places) if (p.hits(b.x0(), b.z0(), b.x1(), b.z1(), placePad)) return false;
            for (int k = 0; k < roads.size(); k++) {
                Highways.P[][] pieces = roads.get(k).pieces();
                for (int j = 0; j < 3; j++) {
                    if (k == own && j == 1) continue; // (its own road's main run: placed beside it already)
                    if (Highways.segBox(pieces[j][0], pieces[j][1], b) < Highways.W / 2.0 + 6) return false;
                }
                // its own main run: never on it
                if (k == own && Highways.segBox(pieces[1][0], pieces[1][1], b) < Highways.W / 2.0 + 3) return false;
            }
            int railPad = d.kind() == TREE ? 10 : 16;
            for (int a = Math.floorDiv(d.x() - railPad, CELL); a <= Math.floorDiv(d.x() + d.w() + railPad, CELL); a++)
                for (int c = Math.floorDiv(d.z() - railPad, CELL); c <= Math.floorDiv(d.z() + d.d() + railPad, CELL); c++) {
                    List<float[]> pts = rail.get(((long) a << 32) ^ (c & 0xffffffffL));
                    if (pts != null) for (float[] q : pts) if (pointBox(q[0], q[1], b) < railPad) return false;
                    List<Detail> ds = details.get(((long) a << 32) ^ (c & 0xffffffffL));
                    if (ds != null) for (Detail o : ds) if (o.hits(b.x0(), b.z0(), b.x1(), b.z1(), pad)) return false;
                }
            if (!Double.isNaN(cx))
                for (double[] q : new double[][]{{b.x0(), b.z0()}, {b.x1(), b.z0()}, {b.x0(), b.z1()}, {b.x1(), b.z1()}, {(b.x0() + b.x1()) / 2.0, (b.z0() + b.z1()) / 2.0}})
                    if (Coast.inland(q[0] - cx, q[1] - cz) < 80) return false;
            return true;
        }
    }

    /** For the tests: how far a stretch of road (a to b) comes to a box. */
    public static double pointBoxForTests(Highways.P a, Highways.P b, WorldMap.Box box) {
        return Highways.segBox(a, b, box);
    }

    static double pointBox(double x, double z, WorldMap.Box b) {
        double dx = Math.max(Math.max(b.x0() - x, 0), x - b.x1()), dz = Math.max(Math.max(b.z0() - z, 0), z - b.z1());
        return Math.hypot(dx, dz);
    }

    /** How many of each kind: "1234 trees, 20 rest stops, ...". */
    public static String summary(List<Detail> ds) {
        int[] n = new int[KINDS.length];
        for (Detail d : ds) n[d.kind()]++;
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < KINDS.length; k++) b.append(k == 0 ? "" : ", ").append(n[k]).append(' ').append(KINDS[k]);
        return b.toString();
    }

    // ---------------------------------------------------------------- building it

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** Steps that build these details at ground level g (a few at a time). */
    public static List<Consumer<BuildQueue.Builder>> steps(List<Detail> ds, int g) {
        List<Consumer<BuildQueue.Builder>> out = new ArrayList<>();
        List<Detail> trees = new ArrayList<>(), rest = new ArrayList<>();
        for (Detail d : ds) (d.kind() == TREE ? trees : rest).add(d);
        for (int i = 0; i < trees.size(); i += 60) {
            List<Detail> part = trees.subList(i, Math.min(trees.size(), i + 60));
            out.add(b -> {
                for (Detail d : part) tree(b, d.x() + 2, d.z() + 2, g, d.variant(), Countryside.hash(d.x(), d.z()));
            });
        }
        for (Detail d : rest) out.add(b -> build(b, d, g));
        return out;
    }

    static void build(BuildQueue.Builder b, Detail d, int g) {
        Local l = new Local(b, d, g);
        switch (d.kind()) {
            case BILLBOARD -> billboard(l, d);
            case REST_STOP -> restStop(l, d);
            case FARM_STAND -> farmStand(l, d);
            case FARM -> farm(l, d);
            default -> {
            }
        }
    }

    /** A tree: oak, birch, spruce or cherry. */
    static void tree(BuildQueue.Builder b, int x, int z, int g, int kind, long h) {
        int tall = 5 + (int) (h % 2);
        switch (kind) {
            case 1 -> Shapes.tree(b, x, g + 1, z, tall + 1, "birch_leaves", "birch_log");
            case 2 -> {
                for (int y = g + 1; y <= g + 9; y++) b.set(x, y, z, mc("spruce_log"));
                for (int k = 0; k < 7; k++) {
                    int r = k < 2 ? 2 : k < 5 ? 1 : k < 6 ? 1 : 0;
                    for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
                        if (Math.abs(dx) + Math.abs(dz) <= r + (r == 2 ? 1 : 0) && (dx != 0 || dz != 0 || k == 6)) b.set(x + dx, g + 4 + k, z + dz, CityBuilder.leaves("spruce_leaves"));
                }
                b.set(x, g + 11, z, CityBuilder.leaves("spruce_leaves"));
            }
            case 3 -> Shapes.tree(b, x, g + 1, z, tall, "cherry_leaves", "cherry_log");
            default -> Shapes.tree(b, x, g + 1, z, tall, "oak_leaves", "oak_log");
        }
        b.set(x, g, z, mc("grass_block"));
    }

    /**
     * A detail's own frame: u along its front (left to right, looking at it from the road), v back from the front,
     * so each is built the same whichever way it faces.
     */
    static final class Local {
        final BuildQueue.Builder b;
        final Detail d;
        final int g;
        final int along, depth;

        Local(BuildQueue.Builder b, Detail d, int g) {
            this.b = b;
            this.d = d;
            this.g = g;
            this.along = d.face() == 0 || d.face() == 2 ? d.w() : d.d();
            this.depth = d.face() == 0 || d.face() == 2 ? d.d() : d.w();
        }

        int x(int u, int v) {
            return switch (d.face()) {
                case 0 -> d.x() + d.w() - 1 - u; // (front to the north: from the road, left is east)
                case 2 -> d.x() + u;
                case 1 -> d.x() + d.w() - 1 - v;
                default -> d.x() + v;
            };
        }

        int z(int u, int v) {
            return switch (d.face()) {
                case 0 -> d.z() + v;
                case 2 -> d.z() + d.d() - 1 - v;
                case 1 -> d.z() + d.d() - 1 - u;
                default -> d.z() + u;
            };
        }

        void set(int u, int y, int v, BlockState st) {
            b.set(x(u, v), y, z(u, v), st);
        }

        void box(int u0, int y0, int v0, int u1, int y1, int v1, BlockState st) {
            for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
                for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++)
                    for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) set(u, y, v, st);
        }

        /** A rectangle in world terms (for the shared builders that work in x and z): {x, z, w, d}. */
        int[] world(int u0, int v0, int u1, int v1) {
            int ax = x(u0, v0), az = z(u0, v0), bx = x(u1, v1), bz = z(u1, v1);
            return new int[]{Math.min(ax, bx), Math.min(az, bz), Math.abs(bx - ax) + 1, Math.abs(bz - az) + 1};
        }

        Direction facing() {
            return switch (d.face()) {
                case 0 -> Direction.NORTH;
                case 1 -> Direction.EAST;
                case 2 -> Direction.SOUTH;
                default -> Direction.WEST;
            };
        }

        /** Words on a board whose face is row v (reading left to right from the road), centred at u, top row y. */
        void sign(String text, int u, int top, int v, BlockState st) {
            Direction f = facing();
            boolean ns = f.getAxis() == Direction.Axis.Z;
            int centre = ns ? x(u, v) : z(u, v), plane = ns ? z(u, v - 1) : x(u, v - 1);
            Districts.sign(b, text, centre, top, plane, f, 1, st);
        }

        /** A drive from the front at u (width {@code wide}) out to the road's edge. */
        void drive(int u, int wide, String surface) {
            double fx = x(u, 0) + 0.5, fz = z(u, 0) + 0.5, tx = d.ax(), tz = d.az();
            double len = Math.hypot(tx - fx, tz - fz);
            if (len < 1 || len > 80) return;
            double dx = (tx - fx) / len, dz = (tz - fz) / len;
            for (double t = 0; t <= len; t += 0.5)
                for (double o = -wide / 2.0; o <= wide / 2.0; o += 0.5) {
                    int x = (int) Math.floor(fx + dx * t - dz * o), z = (int) Math.floor(fz + dz * t + dx * o);
                    b.set(x, g, z, mc(surface));
                    if (t > len - 3) for (int y = g + 1; y <= g + 2; y++) b.set(x, y, z, CityBuilder.AIR); // (through the road's barrier)
                }
        }
    }

    /** A billboard on two posts, facing the road: a white board in a dark frame, two lines of words, lights under it. */
    static void billboard(Local l, Detail d) {
        int g = l.g, a = l.along;
        String[] ad = ADS[Math.floorMod(d.variant(), ADS.length)];
        for (int y = g + 1; y <= g + 7; y++) {
            l.set(2, y, 1, mc("dark_oak_log"));
            l.set(a - 3, y, 1, mc("dark_oak_log"));
        }
        for (int u = 0; u < a; u++)
            for (int y = g + 7; y <= g + 20; y++) {
                boolean frame = u == 0 || u == a - 1 || y == g + 7 || y == g + 20;
                l.set(u, y, 1, mc(frame ? "black_concrete" : "white_concrete"));
            }
        String[] colours = {"red_concrete", "blue_concrete", "green_concrete", "orange_concrete", "purple_concrete", "cyan_concrete"};
        BlockState ink = mc(colours[Math.floorMod(d.variant(), colours.length)]);
        l.sign(ad[0], a / 2, g + 18, 1, ink);
        l.sign(ad[1], a / 2, g + 12, 1, mc("black_concrete"));
        for (int u = 3; u < a - 3; u += 5) l.set(u, g + 6, 0, mc("lantern[hanging=true]"));
    }

    /**
     * A rest stop: the drive in, a gas station (a canopy over four pumps, the shop beside it), a diner behind, the car
     * park, picnic tables under trees, lamps.
     */
    static void restStop(Local l, Detail d) {
        int g = l.g;
        // the lot
        for (int u = 0; u < l.along; u++)
            for (int v = 0; v < l.depth; v++) {
                boolean bay = v >= 30 && v <= 44 && u >= 3 && u <= 32 && (u - 3) % 5 == 0 && v != 37;
                l.set(u, g, v, mc(bay ? "white_concrete" : "gray_concrete"));
                for (int y = g + 1; y <= g + 3; y++) l.set(u, y, v, CityBuilder.AIR);
            }
        l.drive(18, 9, "gray_concrete");
        // the canopy over the pumps
        for (int u = 6; u <= 30; u++) for (int v = 8; v <= 20; v++) l.set(u, g + 6, v, mc(v == 8 || v == 20 ? "red_concrete" : "white_concrete"));
        for (int[] c : new int[][]{{7, 9}, {29, 9}, {7, 19}, {29, 19}}) for (int y = g + 1; y <= g + 5; y++) l.set(c[0], y, c[1], mc("white_concrete"));
        for (int u = 10; u <= 26; u += 5) {
            l.set(u, g + 1, 14, mc("smooth_stone"));
            l.set(u, g + 2, 14, mc("red_concrete"));
            l.set(u, g + 3, 14, mc("white_concrete"));
            l.set(u, g + 1, 13, mc("smooth_stone_slab"));
            l.set(u, g + 1, 15, mc("smooth_stone_slab"));
        }
        for (int u = 8; u <= 28; u += 4) l.set(u, g + 5, 14, mc("sea_lantern"));
        // the shop: white, glass along the front, its name over it
        for (int u = 36; u <= 58; u++)
            for (int v = 6; v <= 20; v++) {
                boolean edge = u == 36 || u == 58 || v == 6 || v == 20;
                for (int y = g + 1; y <= g + 5; y++) l.set(u, y, v, edge ? mc(v == 6 && y >= g + 2 && y <= g + 4 && u > 37 && u < 57 ? "glass" : "white_concrete") : CityBuilder.AIR);
                l.set(u, g + 6, v, mc("white_concrete"));
            }
        l.box(46, g + 1, 6, 48, g + 3, 6, CityBuilder.AIR);
        l.box(36, g + 7, 6, 58, g + 12, 6, mc("white_concrete"));
        l.sign("FUEL & FOOD", 47, g + 11, 6, mc("red_concrete"));
        for (int u = 39; u <= 55; u += 4) l.set(u, g + 1, 18, mc("barrel"));
        // the diner: a long low building in pale blue with a white band and a red roof edge, its sign on top
        for (int u = 38; u <= 66; u++)
            for (int v = 26; v <= 42; v++) {
                boolean edge = u == 38 || u == 66 || v == 26 || v == 42;
                for (int y = g + 1; y <= g + 5; y++) {
                    BlockState st = !edge ? CityBuilder.AIR : y == g + 3 && v == 26 && u > 39 && u < 65 ? mc("glass") : y == g + 4 ? mc("white_concrete") : mc("light_blue_concrete");
                    l.set(u, y, v, st);
                }
                l.set(u, g + 6, v, mc(edge ? "red_concrete" : "white_concrete"));
            }
        l.box(51, g + 1, 26, 53, g + 3, 26, CityBuilder.AIR);
        for (int u = 42; u <= 62; u += 4) {
            l.set(u, g + 1, 30, mc("red_concrete"));
            l.set(u, g + 2, 30, mc("smooth_quartz_slab"));
        }
        l.box(44, g + 7, 26, 60, g + 12, 26, mc("white_concrete"));
        l.sign("DINER", 52, g + 11, 26, mc("red_concrete"));
        // picnic tables under trees, lamps round the lot
        for (int v = 30; v <= 44; v += 7) {
            l.set(69, g + 1, v, mc("spruce_slab[type=top]"));
            l.set(68, g + 1, v, mc("spruce_stairs[facing=east]"));
            l.set(70, g + 1, v, mc("spruce_stairs[facing=west]"));
        }
        tree(l.b, l.x(69, 26), l.z(69, 26), g, 0, 1);
        tree(l.b, l.x(69, 48), l.z(69, 48), g, 1, 2);
        tree(l.b, l.x(2, 48), l.z(2, 48), g, 0, 3);
        for (int[] c : new int[][]{{1, 24}, {34, 24}, {1, 46}, {34, 46}}) CoralBay.lamp(l.b, l.x(c[0], c[1]), g, l.z(c[0], c[1]));
    }

    /** A farm stand by the road (a counter under an awning, pumpkins, melons, hay), a pasture behind with a shed. */
    static void farmStand(Local l, Detail d) {
        int g = l.g;
        for (int u = 4; u <= 26; u++) for (int v = 0; v <= 7; v++) l.set(u, g, v, mc("gravel"));
        l.drive(15, 7, "gravel");
        for (int u = 10; u <= 19; u++) {
            l.set(u, g + 1, 3, mc("stripped_oak_log[axis=x]"));
            for (int y = g + 1; y <= g + 3; y++) l.set(u, y, 6, mc("oak_planks"));
            for (int v = 2; v <= 6; v++) l.set(u, g + 4, v, mc(u % 2 == 0 ? "red_wool" : "white_wool"));
        }
        for (int v = 3; v <= 6; v++) for (int y = g + 1; y <= g + 3; y++) {
            l.set(10, y, v, mc("oak_planks"));
            l.set(19, y, v, mc("oak_planks"));
        }
        String[] goods = {"pumpkin", "melon", "hay_block", "carved_pumpkin", "barrel"};
        for (int u = 11; u <= 18; u++) l.set(u, g + 2, 3, mc(goods[u % goods.length]));
        for (int u = 5; u <= 8; u++) l.set(u, g + 1, 2, mc(u % 2 == 0 ? "pumpkin" : "hay_block"));
        l.box(11, g + 6, 5, 18, g + 11, 5, mc("white_concrete"));
        l.sign("FRUIT", 15, g + 10, 5, mc("orange_concrete"));
        // the pasture: a fence round it, hay bales, a trough, a little shed in the corner
        for (int u = 1; u <= 28; u++)
            for (int v = 9; v <= 33; v++) {
                boolean edge = u == 1 || u == 28 || v == 9 || v == 33;
                if (edge && !(v == 9 && u >= 13 && u <= 15)) l.set(u, g + 1, v, mc("oak_fence"));
            }
        l.set(14, g + 1, 9, mc("oak_fence_gate"));
        for (int[] h : new int[][]{{6, 15}, {7, 15}, {6, 16}, {22, 20}, {12, 27}}) l.set(h[0], g + 1, h[1], mc("hay_block"));
        l.set(16, g + 1, 18, mc("water_cauldron[level=3]"));
        l.set(17, g + 1, 18, mc("water_cauldron[level=3]"));
        for (int u = 20; u <= 26; u++)
            for (int v = 26; v <= 31; v++) {
                boolean edge = u == 20 || u == 26 || v == 26 || v == 31;
                for (int y = g + 1; y <= g + 3; y++) l.set(u, y, v, edge && !(v == 26 && u == 23 && y < g + 3) ? mc("spruce_planks") : CityBuilder.AIR);
                l.set(u, g + 4, v, mc("spruce_slab"));
            }
    }

    /**
     * A farm set back from the road: the drive up from the road, a white farmhouse with a porch, a red barn with white
     * trim, a silo, a fenced field of crops in rows (wheat, carrots, potatoes, beetroot) with water channels, a mailbox.
     */
    static void farm(Local l, Detail d) {
        int g = l.g;
        // the drive, the yard
        l.drive(50, 5, "dirt_path");
        for (int v = 0; v <= 42; v++) for (int u = 48; u <= 52; u++) l.set(u, g, v, mc("dirt_path"));
        for (int u = 30; u <= 60; u++) for (int v = 36; v <= 44; v++) l.set(u, g, v, mc("coarse_dirt"));
        l.set(45, g + 1, 1, mc("oak_fence"));
        l.set(45, g + 2, 1, mc("red_concrete"));
        // the farmhouse
        int[] h = l.world(10, 18, 29, 31);
        Estates.storey(l.b, h[0], h[1], g, h[2], h[3], 5, mc("white_concrete"), mc("glass_pane"), mc("oak_planks"), 3);
        Estates.storey(l.b, h[0], h[1], g + 5, h[2], h[3], 4, mc("white_concrete"), mc("glass_pane"), mc("oak_planks"), 3);
        Estates.gable(l.b, h[0], h[1], g + 9, h[2], h[3], "dark_oak_stairs", mc("white_concrete"));
        for (int u = 10; u <= 29; u++) {
            l.set(u, g + 1, 17, mc("oak_slab"));
            l.set(u, g + 4, 17, mc("oak_slab[type=top]"));
            if (u % 4 == 2) for (int y = g + 2; y <= g + 3; y++) l.set(u, y, 17, mc("oak_fence"));
        }
        l.box(19, g + 1, 18, 20, g + 3, 18, CityBuilder.AIR);
        // the barn: red with white trim and big doors, a hayloft door, the gable roof
        int[] bn = l.world(62, 14, 86, 38);
        Estates.storey(l.b, bn[0], bn[1], g, bn[2], bn[3], 9, mc("red_terracotta"), mc("red_terracotta"), mc("spruce_planks"), 99);
        Estates.gable(l.b, bn[0], bn[1], g + 9, bn[2], bn[3], "dark_oak_stairs", mc("red_terracotta"));
        l.box(70, g + 1, 14, 78, g + 6, 14, CityBuilder.AIR);
        for (int y = g + 1; y <= g + 7; y++) {
            l.set(69, y, 14, mc("white_concrete"));
            l.set(79, y, 14, mc("white_concrete"));
        }
        for (int u = 69; u <= 79; u++) l.set(u, g + 7, 14, mc("white_concrete"));
        l.box(73, g + 8, 14, 75, g + 9, 14, mc("white_concrete"));
        for (int u = 71; u <= 77; u += 2) l.set(u, g + 1, 18, mc("hay_block"));
        // the silo
        Shapes.cylinder(l.b, l.x(92, 26), g + 1, l.z(92, 26), 4, 18, mc("smooth_stone"), true);
        Shapes.dome(l.b, l.x(92, 26), g + 19, l.z(92, 26), 4, 0.8, mc("iron_block"));
        // the field: rows of crops on farmland, water channels every ninth row, a fence round
        String[] crops = {"wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]"};
        for (int v = 48; v <= 78; v++)
            for (int u = 2; u <= 97; u++) {
                boolean edge = u == 2 || u == 97 || v == 48 || v == 78;
                if (edge) {
                    if (!(v == 48 && u >= 49 && u <= 51)) l.set(u, g + 1, v, mc("oak_fence"));
                    continue;
                }
                if ((v - 49) % 9 == 4) {
                    l.set(u, g, v, mc("water"));
                    continue;
                }
                l.set(u, g, v, mc("farmland[moisture=7]"));
                l.set(u, g + 1, v, mc(crops[Math.floorMod((v - 49) / 9 + d.variant(), crops.length)]));
            }
        for (int u = 49; u <= 51; u++) {
            l.set(u, g, 48, mc("dirt_path"));
            l.set(u, g, 49, mc("dirt_path"));
        }
    }
}
