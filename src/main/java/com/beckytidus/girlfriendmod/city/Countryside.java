package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The land between the places of the world map, so it isn't a flat world: rolling hills, forests, meadows of flowers,
 * huge patchwork fields of crops with hedgerows, ponds, rocky mountains with snow on top, here and there a farmstead or
 * a cabin in the woods; and the coast all round: the beach, the sea past it with the ships at anchor, the islands.
 * Every place, every highway, every street, every roadside detail and the railway keep a flat margin round them, and
 * the land rises gently away from them.
 * <p>
 * It's one fixed design (the same every time: a fixed pattern, no dice), and it's built into the world with everything
 * else, before you ever play in it: nothing is drawn while you play. All of it, out to the coast and {@link #BAND} out
 * to sea past it, a stretch at a time. Only untouched ground is built on (anything built is left alone).
 * <p>
 * The shape of the land ({@link Land}) is pure arithmetic and tested on its own.
 */
public final class Countryside {
    /** The flat margin round a place or a road, then how far the land takes to rise to its full height. */
    public static final int PAD = 10, RAMP = 80;
    /** Mountains only start this far from anything. */
    public static final int MOUNTAIN_FROM = 220, MOUNTAIN_RAMP = 260;
    /** How far out to sea the coast is built (past it you'd never see from the shore). */
    public static final int BAND = 420;
    /** One ship (or bunch of boats) at most per sea square this big. */
    public static final int SEA_CELL = 400;
    /** Chunks built in one step of the world map (each its own build, so the game lets go of them between). */
    public static final int STRETCH = 2000;
    /** One farmstead or cabin at most per cell this big; trees on a grid this fine. */
    public static final int CELL = 384, TREE = 7;

    private Countryside() {
    }

    // ================================================================ the shape of the land (pure)

    /** Something the land keeps flat round: a box (place) or a segment (road, rail) with its half width. */
    public record Feature(boolean seg, double x0, double z0, double x1, double z1, double half) {
        double dist(double x, double z) {
            if (!seg) {
                double dx = Math.max(Math.max(x0 - x, 0), x - x1), dz = Math.max(Math.max(z0 - z, 0), z - z1);
                return Math.hypot(dx, dz);
            }
            double vx = x1 - x0, vz = z1 - z0, l2 = vx * vx + vz * vz;
            double t = l2 == 0 ? 0 : Math.clamp(((x - x0) * vx + (z - z0) * vz) / l2, 0, 1);
            return Math.max(0, Math.hypot(x - (x0 + vx * t), z - (z0 + vz * t)) - half);
        }

        boolean near(double ax0, double az0, double ax1, double az1, double m) {
            double lx = Math.min(x0, x1) - half, hx = Math.max(x0, x1) + half, lz = Math.min(z0, z1) - half, hz = Math.max(z0, z1) + half;
            return lx < ax1 + m && hx > ax0 - m && lz < az1 + m && hz > az0 - m;
        }
    }

    /** A farmstead (in the fields) or a cabin (in the woods): its corner, size, the height it sits at. */
    public record Spot(int kind, int x, int z, int w, int d, int y) {
        public static final int FARMSTEAD = 0, CABIN = 1;
    }

    /** What the land is like at a spot. */
    public static final int MEADOW = 0, FOREST = 1, FIELDS = 2, MOUNTAIN = 3, SEA = 4, BEACH = 5;

    /** Something out on the water: its kind, its corner and size, which way it lies and which way its bow points. */
    public record Ship(int kind, int x, int z, int w, int d, boolean alongX, boolean bowPositive) {
        public static final int BOATS = 0, YACHT = 1, MEGA = 2, CRUISE = 3, KINDS = 4;
    }

    /** The land round a set of places and roads, at ground level {@code g}. */
    public static final class Land {
        public final List<Feature> features;
        public final int g;
        private List<Feature> near = List.of();
        private double nx0 = 1, nz0 = 1, nx1 = 0, nz1 = 0;

        /** The coast's middle (the city's middle), or NaN for land with no sea; the places on the shore (they build their own). */
        public double coastX = Double.NaN, coastZ = Double.NaN;
        public final List<double[]> shore = new ArrayList<>();

        public Land(List<Feature> features, int g) {
            this.features = features;
            this.g = g;
        }

        /** The same, with the sea round it. */
        public Land(List<Feature> features, int g, double coastX, double coastZ) {
            this(features, g);
            this.coastX = coastX;
            this.coastZ = coastZ;
        }

        /** How far inland a spot is (negative: out at sea); a long way inland for land with no coast. */
        public double coast(int x, int z) {
            return Double.isNaN(coastX) ? 1e9 : Coast.inland(x - coastX, z - coastZ);
        }

        /** Whether a spot is in one of the places on the shore. */
        public boolean inShore(int x, int z) {
            for (double[] b : shore) if (x >= b[0] && x < b[2] && z >= b[1] && z < b[3]) return true;
            return false;
        }


        /** Only look at what's near this area (a chunk and its surroundings): much quicker. */
        public void focus(double x0, double z0, double x1, double z1) {
            // (looked up within m of the area; anything that matters to a spot there is within m + the cap of it)
            double m = MOUNTAIN_FROM + MOUNTAIN_RAMP + CELL;
            List<Feature> out = new ArrayList<>();
            for (Feature f : features) if (f.near(x0, z0, x1, z1, 2 * m)) out.add(f);
            near = out;
            nx0 = x0 - m + 1;
            nz0 = z0 - m + 1;
            nx1 = x1 + m - 1;
            nz1 = z1 + m - 1;
        }

        /** How far to the nearest place or road (capped: past the mountains it doesn't matter). */
        public double distance(double x, double z) {
            List<Feature> list = x >= nx0 && x <= nx1 && z >= nz0 && z <= nz1 ? near : features;
            double best = MOUNTAIN_FROM + MOUNTAIN_RAMP + 100;
            for (Feature f : list) best = Math.min(best, f.dist(x, z));
            return best;
        }

        /** 0 flat (by a place or road) to 1 (the full lie of the land). */
        public double fade(double d) {
            return smooth((d - PAD) / RAMP);
        }

        /** How much of the fields there are here (0 to 1): big farming country, gentle and open. */
        public static double fieldness(int x, int z) {
            return smooth((noise(x / 760.0 + 41.3, z / 760.0 - 17.9) - 0.05) / 0.3);
        }

        /** How much forest (0 to 1). */
        public static double forestness(int x, int z) {
            return smooth((noise(x / 420.0 - 83.1, z / 420.0 + 29.4) - 0.08) / 0.25) * (1 - fieldness(x, z));
        }

        /** How mountainous it may be (0 to 1), before the distance from roads. */
        public static double mountains(int x, int z) {
            return smooth((noise(x / 1150.0 + 301.7, z / 1150.0 - 211.2) - 0.18) / 0.3) * (1 - 0.8 * fieldness(x, z));
        }

        /** How pond-like (above 0: water). */
        static double pond(int x, int z) {
            return noise(x / 140.0 + 1009.5, z / 140.0 + 77.7) - 0.58;
        }

        /** The height of the land itself, ignoring farmsteads and cabins: blocks above ground (negative: a pond that deep). */
        public double raw(int x, int z) {
            double sea = coast(x, z);
            // the places on the shore lie flat (they build their own beach and sea, from the same coastline)
            if (inShore(x, z)) return sea < 0 ? -Coast.depth(sea) : 0;
            double d = distance(x, z), f = fade(d);
            // the sea (a road or the railway running out across a bay stays on its causeway)
            if (sea < 0) return d < PAD ? 0 : -Coast.depth(sea);
            if (sea < Coast.BEACH) return 0; // the beach: flat sand down to the water
            if (f <= 0) return 0;
            // the land comes down gently to the beach
            f *= smooth((sea - Coast.BEACH) / 220);
            double hills = (fbm(x / 260.0, z / 260.0, 4) * 0.5 + 0.5);
            hills = Math.pow(Math.clamp(hills, 0, 1), 1.4) * 18;
            hills *= 1 - 0.75 * fieldness(x, z);
            double detail = fbm(x / 38.0 + 7.1, z / 38.0 - 3.3, 2) * 1.6;
            double mm = mountains(x, z) * smooth((d - MOUNTAIN_FROM) / MOUNTAIN_RAMP);
            double ridge = 1 - Math.abs(fbm(x / 210.0 - 55.5, z / 210.0 + 12.2, 4));
            double mtn = mm * 62 * ridge * ridge * smooth((sea - Coast.BEACH) / 400);
            double h = f * (hills + detail) + mtn;
            // ponds: the land slopes down to them, then water two deep (not by the sea)
            double p = pond(x, z);
            if (p > -0.08 && mm < 0.05 && sea > 300) {
                double t = smooth((p + 0.08) / 0.08);
                h *= 1 - t;
                if (p > 0 && f > 0.95) h = -Math.min(2, 1 + p / 0.04);
            }
            return Math.max(-2, h);
        }

        /** A ship at anchor (or boats tied together) in the sea square holding (x, z), or null. */
        public Ship ship(int x, int z) {
            int cx = Math.floorDiv(x, SEA_CELL), cz = Math.floorDiv(z, SEA_CELL);
            long h = hash(cx * 4243L - 91, cz * 6173L + 17);
            if (Double.isNaN(coastX) || h % 5 == 0) return null;
            int px = cx * SEA_CELL + 150 + (int) ((h >>> 9) % (SEA_CELL - 300)), pz = cz * SEA_CELL + 150 + (int) ((h >>> 27) % (SEA_CELL - 300));
            double s0 = coast(px, pz);
            if (s0 > -160 || s0 < -BAND + 60) return null; // (off the coast, inside the band that's built)
            int roll = (int) ((h >>> 40) % 100);
            int kind = roll < 35 ? Ship.BOATS : roll < 65 ? Ship.YACHT : roll < 85 ? Ship.MEGA : Ship.CRUISE;
            int len = switch (kind) {
                case Ship.YACHT -> 44;
                case Ship.MEGA -> 110;
                case Ship.CRUISE -> 260;
                default -> 20;
            }, wid = switch (kind) {
                case Ship.YACHT -> 10;
                case Ship.MEGA -> 20;
                case Ship.CRUISE -> 40;
                default -> 20;
            };
            // lying along the coast
            double a = Math.atan2(pz - coastZ, px - coastX);
            boolean alongX = Math.abs(Math.sin(a)) > Math.abs(Math.cos(a));
            boolean bowPositive = ((h >>> 50) & 1) == 0;
            int w = alongX ? len : wid, d = alongX ? wid : len;
            int x0 = px - w / 2, z0 = pz - d / 2;
            for (int[] c : new int[][]{{x0 - 8, z0 - 8}, {x0 + w + 8, z0 - 8}, {x0 - 8, z0 + d + 8}, {x0 + w + 8, z0 + d + 8}, {px, pz}}) {
                double s = coast(c[0], c[1]);
                if (s > -90 || s < -BAND + 10 || inShore(c[0], c[1])) return null;
            }
            return new Ship(kind, x0, z0, w, d, alongX, bowPositive);
        }

        /**
         * Every chunk to build: all the land inside the coast and the sea out to the band's edge (round the islands
         * too), a region at a time (so each stretch is all in one place): {chunk x, chunk z} each.
         */
        public List<int[]> chunks() {
            double reach = Coast.R + Coast.LOBES + Coast.COVES + BAND + 64;
            for (Coast.Isle i : Coast.ISLES) reach = Math.max(reach, Math.hypot(i.x(), i.z()) + i.r() * 1.3 + BAND + 64);
            int c0x = (int) Math.floor((coastX - reach) / 16), c1x = (int) Math.floor((coastX + reach) / 16);
            int c0z = (int) Math.floor((coastZ - reach) / 16), c1z = (int) Math.floor((coastZ + reach) / 16);
            List<int[]> out = new ArrayList<>();
            // region by region (32 chunks square), back and forth, so one stretch is never spread round the map
            for (int rz = Math.floorDiv(c0z, 32); rz <= Math.floorDiv(c1z, 32); rz++) {
                boolean back = (rz & 1) == 1;
                for (int k = 0, nx = Math.floorDiv(c1x, 32) - Math.floorDiv(c0x, 32); k <= nx; k++) {
                    int rx = back ? Math.floorDiv(c1x, 32) - k : Math.floorDiv(c0x, 32) + k;
                    for (int cx = rx * 32; cx < rx * 32 + 32; cx++)
                        for (int cz = rz * 32; cz < rz * 32 + 32; cz++) {
                            if (cx < c0x || cx > c1x || cz < c0z || cz > c1z) continue;
                            double s = Coast.inland(cx * 16 + 8 - coastX, cz * 16 + 8 - coastZ);
                            if (s > -BAND - 12) out.add(new int[]{cx, cz});
                        }
                }
            }
            return out;
        }

        private final java.util.Map<Long, Spot[]> spots = new java.util.LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<Long, Spot[]> e) {
                return size() > 256;
            }
        };

        /** A farmstead or cabin in the cell holding this spot, or null. */
        public Spot spot(int x, int z) {
            int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
            Spot[] got = spots.get(key);
            if (got == null) {
                got = new Spot[]{findSpot(cx, cz)};
                spots.put(key, got);
            }
            return got[0];
        }

        private Spot findSpot(int cx, int cz) {
            long h = hash(cx * 7919L + 13, cz * 104729L - 7);
            if ((h & 3) == 0) return null; // (three cells in four have one)
            int px = cx * CELL + 70 + (int) ((h >>> 8) % (CELL - 180)), pz = cz * CELL + 70 + (int) ((h >>> 24) % (CELL - 180));
            double fields = fieldness(px, pz), forest = forestness(px, pz);
            int kind = fields > 0.6 ? Spot.FARMSTEAD : forest > 0.5 ? Spot.CABIN : -1;
            if (kind < 0) return null;
            int w = kind == Spot.FARMSTEAD ? 40 : 16, d = kind == Spot.FARMSTEAD ? 30 : 14;
            // clear of everything and on gentle ground
            for (int[] c : new int[][]{{px - 12, pz - 12}, {px + w + 12, pz - 12}, {px - 12, pz + d + 12}, {px + w + 12, pz + d + 12}, {px + w / 2, pz + d / 2}})
                if (fade(distance(c[0], c[1])) < 0.999 || coast(c[0], c[1]) < 300 || inShore(c[0], c[1]) || mountains(c[0], c[1]) * smooth((distance(c[0], c[1]) - MOUNTAIN_FROM) / MOUNTAIN_RAMP) > 0.05 || pond(c[0], c[1]) > -0.1)
                    return null;
            int y = (int) Math.round(Math.max(0, raw(px + w / 2, pz + d / 2)));
            return new Spot(kind, px, pz, w, d, y);
        }

        /** The height of the ground here (blocks above ground level; negative: a pond). */
        public int height(int x, int z) {
            double h = raw(x, z);
            Spot s = spot(x, z);
            if (s != null) {
                double dx = Math.max(Math.max(s.x() - 2 - x, 0), x - (s.x() + s.w() + 1)), dz = Math.max(Math.max(s.z() - 2 - z, 0), z - (s.z() + s.d() + 1));
                double t = smooth(Math.hypot(dx, dz) / 12);
                h = s.y() + (h - s.y()) * t;
            }
            return (int) Math.round(h);
        }

        /** What the land's like here. */
        public int zone(int x, int z, int h) {
            double sea = coast(x, z);
            if (sea < 0 || h < 0) return SEA;
            if (sea < Coast.BEACH && !inShore(x, z)) return BEACH;
            if (h >= 30) return MOUNTAIN;
            if (fieldness(x, z) > 0.55) return FIELDS;
            if (forestness(x, z) > 0.45) return FOREST;
            return MEADOW;
        }

        /**
         * The tree whose trunk is in the grid square holding (x, z), or null: {x, z, kind, height}. Kinds: 0 oak, 1 birch,
         * 2 spruce, 3 dark oak, 4 a big oak.
         */
        public int[] tree(int x, int z) {
            int cx = Math.floorDiv(x, TREE), cz = Math.floorDiv(z, TREE);
            long h = hash(cx * 31337L + 5, cz * 271828L + 3);
            int tx = cx * TREE + 1 + (int) ((h >>> 4) % (TREE - 2)), tz = cz * TREE + 1 + (int) ((h >>> 12) % (TREE - 2));
            double d = distance(tx, tz);
            if (fade(d) < 0.35 || coast(tx, tz) < Coast.BEACH + 30 || inShore(tx, tz)) return null;
            int ht = height(tx, tz);
            if (ht < 0 || pond(tx, tz) > -0.03) return null;
            Spot s = spot(tx, tz);
            if (s != null && tx > s.x() - 6 && tx < s.x() + s.w() + 6 && tz > s.z() - 6 && tz < s.z() + s.d() + 6) return null;
            int zone = zone(tx, tz, ht);
            double chance = switch (zone) {
                case FOREST -> 0.55 + 0.35 * forestness(tx, tz);
                case MOUNTAIN -> ht > 46 ? 0 : 0.35;
                case FIELDS -> 0;
                default -> 0.06;
            };
            if (((h >>> 20) & 1023) / 1024.0 >= chance) return null;
            // steep slopes: no trees
            if (Math.abs(height(tx + 2, tz) - height(tx - 2, tz)) > 3 || Math.abs(height(tx, tz + 2) - height(tx, tz - 2)) > 3) return null;
            int kind;
            double mix = noise(tx / 90.0 + 5.5, tz / 90.0 - 9.1);
            if (zone == MOUNTAIN || ht > 22) kind = 2;
            else if (zone == FOREST) kind = mix > 0.25 ? 3 : mix > -0.05 ? 0 : mix > -0.3 ? 1 : 2;
            else kind = ((h >>> 30) & 7) == 0 ? 4 : 0;
            int tall = (int) (4 + ((h >>> 34) % 4)) + (kind == 2 ? 3 : kind == 4 ? 2 : 0);
            return new int[]{tx, tz, kind, tall};
        }

        /** The field plot holding (x, z) in farming country: its crop (0..7), or -1 on a hedgerow / track / not a field. */
        public int crop(int x, int z) {
            int pw = 72, pd = 54;
            // rows of plots, each row shifted, so it reads as a patchwork
            int row = Math.floorDiv(z, pd), sx = Math.floorMod(row * 29, pw);
            int col = Math.floorDiv(x + sx, pw);
            int lx = Math.floorMod(x + sx, pw), lz = Math.floorMod(z, pd);
            if (lx < 2 || lz < 2) return -1;
            long h = hash(col * 6007L + 1, row * 9001L + 2);
            return (int) ((h >>> 5) % 8);
        }

        /** Whether this spot is a field (farming country, gentle, away from the roads). */
        public boolean field(int x, int z) {
            return fieldness(x, z) > 0.55 && fade(distance(x, z)) > 0.6 && pond(x, z) < -0.06;
        }
    }

    // ---------------------------------------------------------------- noise (a fixed pattern)

    private static final int[] PERM = new int[512];

    static {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;
        java.util.Random r = new java.util.Random(0x6A11_5EEDL); // (fixed: the same land every time)
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1), t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) PERM[i] = p[i & 255];
    }

    static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double grad(int h, double x, double y) {
        return switch (h & 7) {
            case 0 -> x + y;
            case 1 -> -x + y;
            case 2 -> x - y;
            case 3 -> -x - y;
            case 4 -> x;
            case 5 -> -x;
            case 6 -> y;
            default -> -y;
        };
    }

    /** Gradient noise, about -1 to 1. */
    public static double noise(double x, double y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double xf = x - xi, yf = y - yi;
        int X = xi & 255, Y = yi & 255;
        double u = xf * xf * xf * (xf * (xf * 6 - 15) + 10), v = yf * yf * yf * (yf * (yf * 6 - 15) + 10);
        int aa = PERM[PERM[X] + Y], ab = PERM[PERM[X] + Y + 1], ba = PERM[PERM[X + 1] + Y], bb = PERM[PERM[X + 1] + Y + 1];
        double x1 = grad(aa, xf, yf) + u * (grad(ba, xf - 1, yf) - grad(aa, xf, yf));
        double x2 = grad(ab, xf, yf - 1) + u * (grad(bb, xf - 1, yf - 1) - grad(ab, xf, yf - 1));
        return Math.clamp((x1 + v * (x2 - x1)) * 0.9, -1, 1);
    }

    static double fbm(double x, double y, int octaves) {
        double sum = 0, amp = 1, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y);
            norm += amp;
            amp *= 0.5;
            x = x * 2 + 17.3;
            y = y * 2 - 9.7;
        }
        return sum / norm;
    }

    static long hash(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L ^ (b + 0x632BE59BD9B4E019L) * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 29;
        return h & Long.MAX_VALUE;
    }

    // ================================================================ what the world map built

    /** What the world map built: every place (not the shore's: they're listed apart), its streets, the highways, the roadside details and the railway. */
    public static List<Feature> features(MinecraftServer server) {
        List<Feature> out = new ArrayList<>();
        for (WorldMap.Box b : WorldMap.boxes(server))
            if (Double.isNaN(Coast.shoreAngle(b.id()))) out.add(new Feature(false, b.x0(), b.z0(), b.x1(), b.z1(), 0));
        for (Roadside.Detail d : WorldMap.lastDetails)
            if (d.kind() != Roadside.TREE) out.add(new Feature(false, d.x(), d.z(), d.x() + d.w(), d.z() + d.d(), 0));
        for (WorldMap.Line l : WorldMap.lastLines)
            out.add(l.alongX() ? new Feature(true, l.lo(), l.fixed(), l.hi(), l.fixed(), WorldMap.ROAD_W / 2.0 + 2)
                : new Feature(true, l.fixed(), l.lo(), l.fixed(), l.hi(), WorldMap.ROAD_W / 2.0 + 2));
        var plan = WorldMap.lastPlan;
        if (plan != null) for (Highways.Road r : plan.roads())
            for (Highways.P[] piece : r.pieces()) out.add(new Feature(true, piece[0].x(), piece[0].z(), piece[1].x(), piece[1].z(), Highways.W / 2.0 + 3));
        var rail = Railway.built(server);
        if (rail != null) for (Railway.Path p : rail.paths())
            for (int i = 0; i + 1 < p.n; i += 12) {
                int j = Math.min(p.n - 1, i + 12);
                out.add(new Feature(true, p.x[i], p.z[i], p.x[j], p.z[j], Railway.HALF + 4));
            }
        return out;
    }

    // ================================================================ drawing it, a chunk at a time

    /** For tests: chunks drawn, columns raised, trees, farmsteads and cabins, ships drawn. */
    public static volatile int chunksDrawn, columnsRaised, treesDrawn, spotsDrawn, shipsDrawn, liftedOut;

    /** Steps that build these chunks (16 chunks a step). */
    public static List<Consumer<BuildQueue.Builder>> steps(ServerLevel level, Land l, List<int[]> chunks) {
        List<Consumer<BuildQueue.Builder>> out = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i += 16) {
            List<int[]> part = chunks.subList(i, Math.min(chunks.size(), i + 16));
            out.add(b -> {
                for (int[] c : part) draw(level, level.getChunk(c[0], c[1]), l);
            });
        }
        return out;
    }

    /** Builds the land in an area right now (tests, and pictures). */
    public static void drawArea(ServerLevel level, Land l, int x0, int z0, int x1, int z1) {
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) draw(level, level.getChunk(cx, cz), l);
    }

    /** Where blocks go while drawing one chunk: only into it, and only onto columns that were untouched. */
    private static final class Sink {
        final ServerLevel level;
        final int x0, z0, g;
        final boolean[] ok = new boolean[256];
        final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

        Sink(ServerLevel level, int x0, int z0, int g) {
            this.level = level;
            this.x0 = x0;
            this.z0 = z0;
            this.g = g;
        }

        boolean mine(int x, int z) {
            int lx = x - x0, lz = z - z0;
            return lx >= 0 && lx < 16 && lz >= 0 && lz < 16 && ok[lx * 16 + lz];
        }

        void set(int x, int y, int z, BlockState st) {
            if (!mine(x, z)) return;
            level.setBlock(m.set(x, y, z), st, 2 | 16);
        }

        /** Only into air (leaves don't cut into a neighbour's trunk, a crown into the hillside). */
        void soft(int x, int y, int z, BlockState st) {
            if (!mine(x, z)) return;
            if (level.getBlockState(m.set(x, y, z)).isAir()) level.setBlock(m, st, 2 | 16);
        }
    }

    static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : CityBuilder.mc(n);
    }

    private static BlockState leaf(String n) {
        return CityBuilder.leaves(n);
    }

    /** Draws one chunk's land. */
    static void draw(ServerLevel level, LevelChunk chunk, Land l) {
        if (l == null) return;
        ChunkPos cp = chunk.getPos();
        int x0 = cp.x() << 4, z0 = cp.z() << 4, g = l.g, minY = chunk.getMinY();
        chunksDrawn++;
        l.focus(x0, z0, x0 + 16, z0 + 16);
        Sink s = new Sink(level, x0, z0, g);
        // which columns are untouched superflat ground (grass on dirt at ground level, nothing above)
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                int x = x0 + lx, z = z0 + lz;
                boolean pristine = chunk.getBlockState(m.set(x, g, z)).is(Blocks.GRASS_BLOCK) && chunk.getBlockState(m.set(x, g - 1, z)).is(Blocks.DIRT)
                    && chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, lx, lz) <= g + 1;
                s.ok[lx * 16 + lz] = pristine;
                any |= pristine;
            }
        if (!any) return;
        // keep clear of anything built in this chunk (three columns round it)
        boolean[] keep = s.ok.clone();
        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                if (keep[lx * 16 + lz]) continue;
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                    int ax = lx + dx, az = lz + dz;
                    if (ax >= 0 && ax < 16 && az >= 0 && az < 16) s.ok[ax * 16 + az] = false;
                }
            }
        int[] hs = new int[18 * 18];
        for (int dx = -1; dx <= 16; dx++) for (int dz = -1; dz <= 16; dz++) hs[(dx + 1) * 18 + dz + 1] = l.height(x0 + dx, z0 + dz);
        // the ground
        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                if (!s.ok[lx * 16 + lz]) continue;
                int x = x0 + lx, z = z0 + lz, h = hs[(lx + 1) * 18 + lz + 1];
                int slope = 0;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) slope = Math.max(slope, Math.abs(hs[(lx + 1 + d[0]) * 18 + lz + 1 + d[1]] - h));
                column(s, l, x, z, h, slope);
            }
        // farmsteads and cabins that reach into this chunk
        for (int cx = Math.floorDiv(x0 - 8, CELL); cx <= Math.floorDiv(x0 + 24, CELL); cx++)
            for (int cz = Math.floorDiv(z0 - 8, CELL); cz <= Math.floorDiv(z0 + 24, CELL); cz++) {
                Spot sp = l.spot(cx * CELL, cz * CELL);
                if (sp == null || sp.x() > x0 + 16 + 4 || sp.x() + sp.w() < x0 - 4 || sp.z() > z0 + 16 + 4 || sp.z() + sp.d() < z0 - 4) continue;
                if (sp.kind() == Spot.FARMSTEAD) farmstead(s, sp, g);
                else cabin(s, sp, g);
                spotsDrawn++;
            }
        // trees whose crowns reach into this chunk
        for (int tx = Math.floorDiv(x0 - 4, TREE); tx <= Math.floorDiv(x0 + 19, TREE); tx++)
            for (int tz = Math.floorDiv(z0 - 4, TREE); tz <= Math.floorDiv(z0 + 19, TREE); tz++) {
                int[] t = l.tree(tx * TREE, tz * TREE);
                if (t == null || t[0] < x0 - 4 || t[0] > x0 + 19 || t[1] < z0 - 4 || t[1] > z0 + 19) continue;
                tree(s, t, g + l.height(t[0], t[1]) + 1);
                if (s.mine(t[0], t[1])) treesDrawn++;
            }
        // ships at anchor off the coast that reach into this chunk
        if (!Double.isNaN(l.coastX))
            for (int cx = Math.floorDiv(x0 - 300, SEA_CELL); cx <= Math.floorDiv(x0 + 316, SEA_CELL); cx++)
                for (int cz = Math.floorDiv(z0 - 300, SEA_CELL); cz <= Math.floorDiv(z0 + 316, SEA_CELL); cz++) {
                    Ship sh = l.ship(cx * SEA_CELL, cz * SEA_CELL);
                    if (sh == null || sh.x() > x0 + 16 || sh.x() + sh.w() < x0 || sh.z() > z0 + 16 || sh.z() + sh.d() < z0) continue;
                    ship(s, sh, g);
                    shipsDrawn++;
                }
        // anyone standing here when the ground rose (you, her, an animal): lifted out onto the top, never buried
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(x0, minY, z0, x0 + 16, level.getMaxY(), z0 + 16))) {
            BlockPos feet = e.blockPosition();
            if (level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()) continue;
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ());
            if (top > feet.getY()) e.teleportTo(e.getX(), top, e.getZ());
            liftedOut++;
        }
    }

    /** One ship (or a cluster of sailboats) at anchor, the part of it in this chunk. */
    static void ship(Sink s, Ship sh, int g) {
        Ships.Put p = s::set;
        int len = sh.alongX() ? sh.w() : sh.d(), wid = sh.alongX() ? sh.d() : sh.w();
        switch (sh.kind()) {
            case Ship.YACHT -> Ships.yacht(p, sh.x(), sh.z(), len, wid, sh.alongX(), sh.bowPositive(), g);
            case Ship.MEGA -> Ships.megaYacht(p, sh.x(), sh.z(), len, wid, sh.alongX(), sh.bowPositive(), g);
            case Ship.CRUISE -> Ships.cruiseShip(p, sh.x(), sh.z(), len, wid, sh.alongX(), sh.bowPositive(), g);
            default -> {
                Ships.sailboat(p, sh.x() + 2, sh.z() + 2, sh.alongX(), g);
                Ships.sailboat(p, sh.x() + 11, sh.z() + 6, sh.alongX(), g);
                Ships.sailboat(p, sh.x() + 4, sh.z() + 13, !sh.alongX(), g);
            }
        }
    }

    private static final String[] FLOWERS = {"dandelion", "poppy", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "red_tulip", "white_tulip", "orange_tulip", "pink_tulip"};
    private static final String[] CROPS = {"wheat[age=7]", "wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]", "wheat[age=5]", "hay", "pumpkins"};

    /** One column: fill up to its height, the right top for what the land's like, and what grows on it. */
    private static void column(Sink s, Land l, int x, int z, int h, int slope) {
        int g = l.g;
        long r = hash(x * 92821L + 7, z * 68917L + 3);
        if (h < 0 && l.coast(x, z) < 0) {
            // the sea: water to ground level over sand and gravel; seagrass and kelp swaying on the bottom
            for (int y = g + h + 1; y <= g; y++) s.set(x, y, z, mc("water"));
            if (g + h > s.level.getMinY()) s.set(x, g + h, z, mc(h == -1 ? "sand" : (r & 7) == 0 ? "gravel" : (r & 7) == 1 ? "clay" : "sand"));
            if (h <= -2 && (r >>> 6) % 9 == 0) s.set(x, g + h + 1, z, mc("seagrass"));
            else if (h == -3 && (r >>> 6) % 31 == 1) {
                s.set(x, g + h + 1, z, mc("kelp_plant"));
                s.set(x, g + h + 2, z, mc("kelp"));
            }
            return;
        }
        if (h < 0) {
            // a pond: water to ground level, clay and sand on the bottom, lily pads here and there
            for (int y = g + h + 1; y <= g; y++) s.set(x, y, z, mc("water"));
            s.set(x, g + h, z, mc((r & 3) == 0 ? "sand" : "clay"));
            if (h == -2 && (r >>> 5) % 23 == 0) s.set(x, g + 1, z, mc("lily_pad"));
            return;
        }
        int zone = l.zone(x, z, h);
        if (zone == BEACH) {
            // the beach: sand, darker wet sand at the water, rocky stretches here and there, drift and dry grass at the back
            double sea = l.coast(x, z);
            double a = Math.atan2(z - l.coastZ, x - l.coastX);
            boolean rocky = noise(Math.cos(a) * 40 + 3.3, Math.sin(a) * 40 - 8.8) > 0.38;
            String surface = rocky ? ((r & 3) == 0 ? "gravel" : (r & 3) == 1 ? "andesite" : "stone") : sea < 5 ? "sandstone" : "sand";
            s.set(x, g, z, mc(surface));
            if (rocky && (r >>> 8) % 11 == 0) s.set(x, g + 1, z, mc((r & 1) == 0 ? "mossy_cobblestone" : "stone"));
            else if (!rocky && sea > 22 && (r >>> 8) % 5 == 0) s.set(x, g + 1, z, mc((r >>> 12) % 3 == 0 ? "tall_dry_grass" : "short_dry_grass"));
            else if (!rocky && sea > 8 && (r >>> 8) % 97 == 0) s.set(x, g + 1, z, mc("dead_bush"));
            else if (!rocky && sea < 8 && (r >>> 8) % 211 == 0) s.set(x, g + 1, z, mc("dead_brain_coral_fan[waterlogged=false]"));
            return;
        }
        boolean field = zone == FIELDS && l.field(x, z) && slope <= 1;
        int top = g + h;
        boolean rock = slope >= 3 || (zone == MOUNTAIN && (slope >= 2 || h > 50 && (r & 3) == 0));
        boolean shore = h <= 1 && Land.pond(x, z) > -0.02;
        for (int y = g + 1; y < top; y++) s.set(x, y, z, top - y <= 3 && !rock ? mc("dirt") : mc((y + x + z) % 5 == 0 ? "andesite" : "stone"));
        String surface;
        if (rock) surface = h > 52 ? "snow_block" : (r & 7) == 0 ? "gravel" : (r & 7) == 1 ? "andesite" : (r & 7) == 2 ? "cobblestone" : "stone";
        else if (shore) surface = (r & 1) == 0 ? "sand" : "grass_block";
        else if (h > 52) surface = "snow_block";
        else if (zone == FOREST && noise(x / 9.0, z / 9.0) > 0.45) surface = (r & 1) == 0 ? "podzol" : "coarse_dirt";
        else if (field) surface = l.crop(x, z) < 0 ? "grass_block" : CROPS[l.crop(x, z)].startsWith("hay") || CROPS[l.crop(x, z)].startsWith("pump") ? "grass_block" : "farmland[moisture=7]";
        else surface = "grass_block";
        s.set(x, top, z, mc(surface));
        // what grows on it
        if (top == g && surface.equals("grass_block") && h == 0 && !field) return; // (the flat margin by roads: plain grass)
        int up = top + 1;
        if (rock) {
            if (h > 52 && (r & 1) == 0) s.set(x, up, z, mc("snow[layers=1]"));
            return;
        }
        if (h > 52) {
            s.set(x, up, z, mc("snow[layers=" + (1 + (r >>> 3) % 3) + "]"));
            return;
        }
        if (shore) {
            if (surface.equals("sand") && (r >>> 7) % 5 == 0) for (int y = up; y < up + 2 + (int) ((r >>> 9) % 2); y++) s.set(x, y, z, mc("sugar_cane"));
            return;
        }
        if (field) {
            int c = l.crop(x, z);
            if (c < 0) {
                // hedgerows round the fields, with a gap for a farm track
                boolean track = Math.floorMod(x, 72) < 2 && Math.floorMod(z, 54) > 24 && Math.floorMod(z, 54) < 30
                    || Math.floorMod(z, 54) < 2 && Math.floorMod(x, 72) > 30 && Math.floorMod(x, 72) < 36;
                if (track) s.set(x, top, z, mc("dirt_path"));
                else s.set(x, up, z, leaf("oak_leaves"));
                return;
            }
            String crop = CROPS[c];
            if (crop.equals("hay")) {
                if ((r >>> 4) % 37 == 0) s.set(x, up, z, mc("hay_block"));
                else if ((r >>> 4) % 3 == 0) s.set(x, up, z, mc("short_grass"));
            } else if (crop.equals("pumpkins")) {
                s.set(x, top, z, mc((Math.floorMod(x, 3) == 0) ? "farmland[moisture=7]" : "grass_block"));
                if (Math.floorMod(x, 3) == 0) s.set(x, up, z, mc("attached_pumpkin_stem"));
                else if ((r >>> 4) % 4 == 0) s.set(x, up, z, mc("pumpkin"));
            } else s.set(x, up, z, mc(crop));
            return;
        }
        double flowers = noise(x / 24.0 + 400, z / 24.0 - 300);
        int pick = (int) ((r >>> 11) % 1000);
        if (zone == FOREST) {
            if (pick < 120) s.set(x, up, z, mc("fern"));
            else if (pick < 300) s.set(x, up, z, mc("short_grass"));
            else if (pick < 306) s.set(x, up, z, mc((r & 1) == 0 ? "brown_mushroom" : "red_mushroom"));
            else if (pick < 330 && surface.equals("grass_block")) s.set(x, up, z, mc("moss_carpet"));
            else if (pick < 334) {
                s.set(x, up, z, mc("tall_grass[half=lower]"));
                s.set(x, up + 1, z, mc("tall_grass[half=upper]"));
            }
        } else {
            if (flowers > 0.35 && pick < 380) s.set(x, up, z, mc(FLOWERS[(int) ((Math.floorMod((int) (flowers * 1000), 7) + (r >>> 21) % 3) % FLOWERS.length)]));
            else if (pick < 420) s.set(x, up, z, mc("short_grass"));
            else if (pick < 432) {
                s.set(x, up, z, mc("tall_grass[half=lower]"));
                s.set(x, up + 1, z, mc("tall_grass[half=upper]"));
            } else if (pick < 434 && zone == MEADOW) {
                // a mossy boulder
                s.set(x, up, z, mc((r & 1) == 0 ? "mossy_cobblestone" : "andesite"));
            } else if (pick < 438) s.set(x, up, z, leaf("oak_leaves")); // (a little bush)
        }
        if (h > 0) columnsRaised++;
    }

    // ---------------------------------------------------------------- trees

    private static void tree(Sink s, int[] t, int y0) {
        int x = t[0], z = t[1], kind = t[2], h = t[3];
        String log = switch (kind) {
            case 1 -> "birch_log";
            case 2 -> "spruce_log";
            case 3 -> "dark_oak_log";
            default -> "oak_log";
        };
        String lv = switch (kind) {
            case 1 -> "birch_leaves";
            case 2 -> "spruce_leaves";
            case 3 -> "dark_oak_leaves";
            default -> "oak_leaves";
        };
        BlockState L = leaf(lv);
        for (int y = y0; y < y0 + h; y++) s.set(x, y, z, mc(log));
        if (kind == 2) {
            // a cone, layer by layer
            for (int y = 2; y <= h + 1; y++) {
                int rr = Math.max(0, (h + 2 - y) / 2);
                if (y % 2 == 1 && rr > 0) rr--;
                for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++)
                    if (dx * dx + dz * dz <= rr * rr + 1 && (dx != 0 || dz != 0 || y >= h)) s.soft(x + dx, y0 + y, z + dz, L);
            }
            s.soft(x, y0 + h + 1, z, L);
            return;
        }
        int r = kind == 4 ? 4 : kind == 3 ? 3 : 2;
        int cy = y0 + h - (kind == 4 ? 1 : 0);
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            double d2 = dx * dx + dy * dy * (kind == 1 ? 0.6 : 1.4) + dz * dz;
            if (d2 > r * r + 1) continue;
            if (dy < -1 && (dx * dx + dz * dz) < 2) continue;
            // ragged edges
            if (d2 > r * r - 1 && (hash(x + dx * 3L, z + dz * 5L + dy * 7L) & 3) == 0) continue;
            s.soft(x + dx, cy + dy, z + dz, L);
        }
        if (kind == 4 || kind == 3) {
            // a thicker trunk at the bottom, and branches
            for (int[] d : new int[][]{{1, 0}, {0, 1}, {1, 1}}) for (int y = y0; y < y0 + (kind == 3 ? h : 3); y++) s.set(x + d[0], y, z + d[1], mc(log));
        }
    }

    // ---------------------------------------------------------------- farmsteads and cabins

    /** A farmstead: a white farmhouse with a porch, a big red barn, a silo, a fenced paddock with a couple of hay bales, a gravel yard. */
    private static void farmstead(Sink s, Spot sp, int g) {
        int x = sp.x(), z = sp.z(), y = g + sp.y();
        // the yard
        for (int dx = 0; dx < sp.w(); dx++) for (int dz = 0; dz < sp.d(); dz++) {
            boolean yard = dx > 12 && dx < 20 || dz > 18;
            s.set(x + dx, y, z + dz, mc(yard ? ((dx + dz) % 5 == 0 ? "coarse_dirt" : "gravel") : "grass_block"));
            for (int up = 1; up <= 12; up++) s.set(x + dx, y + up, z + dz, CityBuilder.AIR);
        }
        // the farmhouse (west): white walls, a dark roof, a porch on the south
        int hx = x + 1, hz = z + 2, hw = 11, hd = 9;
        for (int dx = 0; dx < hw; dx++) for (int dz = 0; dz < hd; dz++) {
            boolean edge = dx == 0 || dx == hw - 1 || dz == 0 || dz == hd - 1;
            s.set(hx + dx, y, hz + dz, mc("spruce_planks"));
            for (int up = 1; up <= 4; up++) {
                boolean window = edge && up == 2 && (dx % 3 == 1 || dz % 3 == 1) && !(dx == 0 && dz == 0);
                boolean corner = (dx == 0 || dx == hw - 1) && (dz == 0 || dz == hd - 1);
                s.set(hx + dx, y + up, hz + dz, edge ? mc(corner ? "stripped_spruce_log" : window ? "glass_pane" : "white_terracotta") : CityBuilder.AIR);
            }
        }
        for (int k = 0; k <= hd / 2 + 1; k++) for (int dx = -1; dx <= hw; dx++) {
            s.set(hx + dx, y + 5 + k, hz - 1 + k, mc("dark_oak_stairs[facing=south]"));
            s.set(hx + dx, y + 5 + k, hz + hd - k, mc("dark_oak_stairs[facing=north]"));
        }
        s.set(hx + 5, y + 1, hz + hd - 1, mc("spruce_door[half=lower,facing=south]"));
        s.set(hx + 5, y + 2, hz + hd - 1, mc("spruce_door[half=upper,facing=south]"));
        for (int dx = 0; dx < hw; dx++) s.set(hx + dx, y, hz + hd, mc("spruce_slab[type=top]"));
        for (int dx : new int[]{0, hw - 1}) for (int up = 1; up <= 3; up++) s.set(hx + dx, y + up, hz + hd, mc("spruce_fence"));
        s.set(hx + 2, y + 1, hz + hd, mc("potted_red_tulip"));
        s.set(hx + 5, y + 4, hz + 4, mc("lantern[hanging=true]"));
        s.set(hx + 8, y + 9, hz + 4, mc("bricks"));
        s.set(hx + 8, y + 10, hz + 4, mc("brick_wall"));
        // the red barn (east): tall walls, white trim, a big door, a gambrel roof
        int bx = x + 21, bz = z + 1, bw = 15, bd = 17;
        for (int dx = 0; dx < bw; dx++) for (int dz = 0; dz < bd; dz++) {
            boolean edge = dx == 0 || dx == bw - 1 || dz == 0 || dz == bd - 1;
            s.set(bx + dx, y, bz + dz, mc("stripped_oak_wood"));
            for (int up = 1; up <= 6; up++) {
                boolean trim = (dx == 0 || dx == bw - 1) && (dz == 0 || dz == bd - 1);
                s.set(bx + dx, y + up, bz + dz, edge ? mc(trim ? "white_concrete" : "red_terracotta") : CityBuilder.AIR);
            }
        }
        for (int dx = 5; dx <= 9; dx++) for (int up = 1; up <= 5; up++) s.set(bx + dx, y + up, bz + bd - 1, up == 5 || dx == 5 || dx == 9 ? mc("white_concrete") : mc("dark_oak_planks"));
        for (int dx = 6; dx <= 8; dx++) s.set(bx + dx, y + 1, bz + bd - 1, CityBuilder.AIR);
        for (int dx = 6; dx <= 8; dx++) s.set(bx + dx, y + 2, bz + bd - 1, CityBuilder.AIR);
        for (int dz = -1; dz <= bd; dz++) {
            for (int k = 0; k < 3; k++) {
                s.set(bx - 1 + k, y + 7 + k * 2, bz + dz, mc("red_nether_bricks"));
                s.set(bx - 1 + k, y + 8 + k * 2, bz + dz, mc("red_nether_bricks"));
                s.set(bx + bw - k, y + 7 + k * 2, bz + dz, mc("red_nether_bricks"));
                s.set(bx + bw - k, y + 8 + k * 2, bz + dz, mc("red_nether_bricks"));
            }
            for (int k = 2; k < bw - 2; k++) s.set(bx + k, y + 12 + (k > 3 && k < bw - 4 ? 1 : 0), bz + dz, mc("red_nether_bricks"));
        }
        for (int dz : new int[]{0, bd - 1}) for (int k = 0; k < bw; k++) for (int up = 7; up <= 12; up++) {
            boolean inside = up < 7 + 2 * Math.min(k, bw - 1 - k) + 1;
            if (inside) s.set(bx + k, y + up, bz + dz, mc("red_terracotta"));
        }
        for (int dx = 4; dx < bw - 4; dx += 2) for (int dz = 2; dz < bd - 2; dz += 3) s.set(bx + dx, y + 1, bz + dz, mc("hay_block"));
        // the silo
        Sink f = s;
        int sx = bx + bw + 2, sz = bz + 3;
        for (int up = 1; up <= 16; up++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (dx * dx + dz * dz <= 5 && dx * dx + dz * dz >= 2) f.set(sx + dx, y + up, sz + dz, mc(up % 4 == 0 ? "light_gray_concrete" : "white_terracotta"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (dx * dx + dz * dz <= 5) f.set(sx + dx, y + 17, sz + dz, mc("iron_block"));
        f.set(sx, y + 18, sz, mc("iron_block"));
        // the paddock, south of the barn
        for (int dx = 0; dx <= 18; dx++) for (int dz = 0; dz <= 9; dz++) {
            boolean edge = dx == 0 || dx == 18 || dz == 0 || dz == 9;
            if (edge && !(dz == 0 && dx >= 7 && dx <= 9)) s.set(bx - 2 + dx, y + 1, bz + bd + 1 + dz, mc("oak_fence"));
        }
        s.set(bx + 4, y + 1, bz + bd + 5, mc("hay_block"));
        s.set(bx + 11, y + 1, bz + bd + 7, mc("hay_block"));
        s.set(bx + 12, y + 1, bz + bd + 3, mc("water_cauldron[level=3]"));
        // a mailbox and a lamp by the drive
        s.set(x + 16, y + 1, z + sp.d() - 1, mc("oak_fence"));
        s.set(x + 16, y + 2, z + sp.d() - 1, mc("red_concrete"));
    }

    /** A log cabin in the woods: dark logs, a stone chimney, a porch with a rocking chair, a woodpile, a fire pit. */
    private static void cabin(Sink s, Spot sp, int g) {
        int x = sp.x(), z = sp.z(), y = g + sp.y();
        for (int dx = -1; dx <= sp.w(); dx++) for (int dz = -1; dz <= sp.d(); dz++) {
            s.set(x + dx, y, z + dz, mc((dx + dz) % 4 == 0 ? "coarse_dirt" : "podzol"));
            for (int up = 1; up <= 10; up++) s.set(x + dx, y + up, z + dz, CityBuilder.AIR);
        }
        int cx = x + 2, cz = z + 2, w = 10, d = 7;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < d; dz++) {
            boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
            s.set(cx + dx, y, cz + dz, mc("spruce_planks"));
            for (int up = 1; up <= 3; up++) {
                boolean window = edge && up == 2 && (dx == 3 || dx == 6 || dz == 3) && !(dx == 0 && dz == 0);
                s.set(cx + dx, y + up, cz + dz, edge ? (window ? mc("glass_pane") : (dx == 0 || dx == w - 1) ? mc("spruce_log") : mc("spruce_log[axis=x]")) : CityBuilder.AIR);
            }
        }
        for (int k = 0; k <= d / 2; k++) for (int dx = -1; dx <= w; dx++) {
            s.set(cx + dx, y + 4 + k, cz - 1 + k, mc("spruce_stairs[facing=south]"));
            s.set(cx + dx, y + 4 + k, cz + d - k, mc("spruce_stairs[facing=north]"));
        }
        for (int dx = -1; dx <= w; dx++) s.set(cx + dx, y + 4 + d / 2 + 1, cz + d / 2, mc("spruce_slab"));
        for (int up = 0; up <= 8; up++) s.set(cx + w, y + up, cz + 3, mc(up == 8 ? "cobblestone_wall" : "cobblestone"));
        s.set(cx + w - 1, y + 1, cz + 3, mc("campfire[lit=false]"));
        s.set(cx + 4, y + 1, cz + d - 1, mc("spruce_door[half=lower,facing=south]"));
        s.set(cx + 4, y + 2, cz + d - 1, mc("spruce_door[half=upper,facing=south]"));
        for (int dx = 0; dx < w; dx++) s.set(cx + dx, y, cz + d, mc("spruce_slab[type=top]"));
        s.set(cx + 1, y + 1, cz + d, mc("spruce_stairs[facing=north]"));
        s.set(cx + 7, y + 1, cz + d, mc("spruce_stairs[facing=north]"));
        s.set(cx + 4, y + 3, cz + d, mc("lantern[hanging=false]"));
        s.set(cx + 2, y + 1, cz + 2, mc("red_bed[part=foot,facing=east]"));
        s.set(cx + 3, y + 1, cz + 2, mc("red_bed[part=head,facing=east]"));
        s.set(cx + 6, y + 1, cz + 2, mc("crafting_table"));
        // a woodpile and a fire pit with log seats
        for (int dz = 0; dz < 3; dz++) for (int up = 1; up <= 2; up++) s.set(cx - 2, y + up, cz + dz + 1, mc("oak_log[axis=z]"));
        int fx = x + sp.w() - 2, fz = z + sp.d() - 1;
        s.set(fx, y + 1, fz, mc("campfire"));
        s.set(fx - 2, y + 1, fz, mc("stripped_oak_log[axis=z]"));
        s.set(fx + 2, y + 1, fz, mc("stripped_oak_log[axis=z]"));
    }
}
