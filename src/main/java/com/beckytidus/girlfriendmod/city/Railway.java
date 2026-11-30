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
 * The railway: loops of elevated track across the whole map, one for each ring of places (the districts, the inner
 * World Tour cities, the outer ones), every loop running through each of its places and in through the city to
 * Central Station, where they all meet. The track rides on a viaduct (high enough to clear the highways) and climbs
 * over the cities it runs through, high enough to clear their buildings, with ramps either side. Each place has a
 * station: a platform with a canopy and the place's name. Trains (see ride.Trains) run round each loop on a timetable.
 * <p>
 * The plan (which places, in which order) is pure geometry and tested on its own; the heights come from the world
 * as it's built.
 */
public final class Railway {
    /** The deck's height over the ground in the countryside, the room above buildings, the steepest climb, the cap. */
    public static final int UP = 20, CLEAR = 7, MAX_UP = 150, HALF = 3, PILLAR_EVERY = 16, LAMP_EVERY = 40, FILLET = 45, PLATFORM = 26;
    public static final double GRADE = 1.0 / 8;
    /** The longest a curve may reach back along the track before a stop (so a sharp turn, like into the city, still passes right by it). */
    public static final double MAX_TURN = 80;
    public static final String[] LINE_NAMES = {"District Loop", "Tour Loop", "Grand Loop", "Far Loop"};
    /** Line colours (for the map and the trains' stripes): teal, violet, gold, coral. */
    public static final int[] LINE_COLOURS = {0x1EC8C8, 0x8A5CFF, 0xE2BA5C, 0xFF7A6A};
    /** For tests and the world check. */
    public static volatile int stationsBuilt, piecesBuilt;

    private Railway() {
    }

    public record P(double x, double z) {
    }

    /** A loop: its name, the places it stops at (ids, in order), and where it passes each one. */
    public record Line(String name, List<String> stops, List<P> via) {
    }

    public record Plan(P centre, List<Line> lines) {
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

    /**
     * The loops. Places further out than the city's surroundings are grouped into rings by how far out they are (a new
     * ring where the distance jumps by more than a third); each ring of three or more is a loop in compass order,
     * and each loop also goes in to the city (between the two of its places that face a different way for each loop).
     */
    public static Plan plan(List<WorldMap.Box> places) {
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
        final P cc = c;
        List<WorldMap.Box> far = new ArrayList<>();
        for (WorldMap.Box b : places) {
            if (b.id().equals("city")) continue;
            P p = centre(b);
            if (city != null && Math.hypot(p.x - cc.x, p.z - cc.z) <= Highways.METRO_R) continue; // (the city's neighbours share Central Station)
            far.add(b);
        }
        far.sort(Comparator.comparingDouble(b -> Math.hypot(centre(b).x - cc.x, centre(b).z - cc.z)));
        // rings
        List<List<WorldMap.Box>> rings = new ArrayList<>();
        List<WorldMap.Box> cur = new ArrayList<>();
        double last = -1;
        for (WorldMap.Box b : far) {
            double r = Math.hypot(centre(b).x - cc.x, centre(b).z - cc.z);
            if (!cur.isEmpty() && r > last * 1.33) {
                rings.add(cur);
                cur = new ArrayList<>();
            }
            cur.add(b);
            last = r;
        }
        if (!cur.isEmpty()) rings.add(cur);
        // a ring too small for a loop joins the one inside it (or the next)
        for (int i = 0; i < rings.size(); i++) {
            if (rings.size() > 1 && rings.get(i).size() < 3) {
                int into = i > 0 ? i - 1 : i + 1;
                rings.get(into).addAll(rings.get(i));
                rings.remove(i);
                i = -1;
            }
        }
        List<Line> lines = new ArrayList<>();
        for (int k = 0; k < rings.size(); k++) {
            List<WorldMap.Box> ring = rings.get(k);
            if (ring.size() < 2 && city == null) continue;
            ring.sort(Comparator.comparingDouble(b -> angle(cc, centre(b))));
            List<String> stops = new ArrayList<>();
            List<P> via = new ArrayList<>();
            for (WorldMap.Box b : ring) {
                stops.add(b.id());
                via.add(centre(b));
            }
            if (city != null) {
                // in to Central Station between the two neighbours facing this loop's own direction
                double want = Math.toRadians(30 + k * 120);
                int best = 0;
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < via.size(); i++) {
                    P a = via.get(i), b = via.get((i + 1) % via.size());
                    double mid = Math.atan2((a.z + b.z) / 2 - cc.z, (a.x + b.x) / 2 - cc.x);
                    double d = Math.abs(Math.atan2(Math.sin(mid - want), Math.cos(mid - want)));
                    if (d < bd) {
                        bd = d;
                        best = i;
                    }
                }
                double off = 34, oa = Math.toRadians(90 + k * 120);
                stops.add(best + 1, "city");
                via.add(best + 1, new P(cc.x + Math.cos(oa) * off, cc.z + Math.sin(oa) * off));
            }
            if (via.size() >= 3) lines.add(new Line(LINE_NAMES[Math.min(k, LINE_NAMES.length - 1)], stops, via));
        }
        return new Plan(cc, lines);
    }

    static double angle(P c, P p) {
        return Math.atan2(p.z - c.z, p.x - c.x);
    }

    // ---------------------------------------------------------------- the path a train follows

    /** A loop as points one block apart along the track: x, z, and the deck's height (filled in when it's built). */
    public static final class Path {
        public final float[] x, z, y;
        public final int n;
        /** Where along the path each stop is (index into the points), in the line's order. */
        public final int[] stopAt;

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
        List<Path> paths = new ArrayList<>();
        for (Line l : plan.lines()) {
            Path p = path(l.via());
            heights(p, g, i -> tallest(level, p, i, places, g));
            paths.add(p);
        }
        Built b = new Built(plan.lines(), paths);
        save(level.getServer(), b);
        return b;
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** The track's blocks for points [from, to) of a line, as build steps (the station platforms with them). */
    public static List<Consumer<BuildQueue.Builder>> steps(Built built, int line, int g, List<WorldMap.Box> places, Map<String, String> names) {
        Path p = built.paths().get(line);
        Line l = built.lines().get(line);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        for (int a = 0; a < p.n; a += 160) {
            int from = a, to = Math.min(p.n, a + 160);
            steps.add(b -> {
                track(b, p, from, to, g, places);
                piecesBuilt++;
            });
        }
        for (int s = 0; s < l.stops().size(); s++) {
            int at = p.stopAt[s];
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
            default -> "orange_concrete";
        };
    }
}
