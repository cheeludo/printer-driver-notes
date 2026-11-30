package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The World Tour: mini cities with famous landmarks built big (Mini Paris, Mini Hollywood, Mini London and more),
 * each with scenic photo spots: a square to stand on and a camera on a tripod with a bell. Ring it and you two get a
 * postcard picture with the landmark behind you (see {@link Sightseeing}).
 *
 * <p>Each city is a district (in the travel menu, K). With a city of your own they sit in a grid far to the east;
 * without one, each goes next to whatever you've already built.
 */
public final class WorldTour {
    /** A photo spot: where you two stand (local x, z, and how high above the ground), and the landmark behind you. */
    public record Spot(String name, int x, int z, int dy, int lx, int lz) {
        /** Which way you face for the picture: away from the landmark, toward the camera. */
        public float yaw() {
            double dx = x - lx, dz = z - lz;
            return (float) Math.toDegrees(Math.atan2(-dx, dz));
        }

        /** The camera's spot on the ground, {@code dist} in front of you. */
        public int[] camera(int dist) {
            double r = Math.toRadians(yaw());
            return new int[]{(int) Math.round(x - Math.sin(r) * dist), (int) Math.round(z + Math.cos(r) * dist)};
        }
    }

    /** One mini city. */
    public record City(String id, String label, int w, int d, String about, String place, List<Spot> spots, Plan plan) {
    }

    /** A piece of a landmark the tests look for: a block of this kind within {@code r} of (x, ground + y, z). */
    public record Mark(String what, int x, int y, int z, int r, String block) {
    }

    /** The marks for a city (tests: each must be there on the server and in your game). */
    public static List<Mark> marks(String id) {
        return WorldTourCities.marks(id);
    }

    @FunctionalInterface
    public interface Plan {
        void steps(List<Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g);
    }

    public static final int CAMERA_DIST = 8;
    public static final List<City> CITIES = new ArrayList<>();

    static Spot spot(String name, int x, int z, int lx, int lz) {
        return new Spot(name, x, z, 0, lx, lz);
    }

    static Spot spot(String name, int x, int z, int dy, int lx, int lz) {
        return new Spot(name, x, z, dy, lx, lz);
    }

    static {
        WorldTourCities.register(CITIES);
    }

    private WorldTour() {
    }

    public static City city(String id) {
        for (City c : CITIES) if (c.id.equals(id)) return c;
        return null;
    }

    public static int spotCount() {
        int n = 0;
        for (City c : CITIES) n += c.spots.size();
        return n;
    }

    /** Block names (or "name[key=value]" settings) a landmark asked for that this Minecraft doesn't have: they'd come out as stone. The tests want this empty. */
    public static final java.util.Set<String> UNKNOWN = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Map<String, BlockState> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    static BlockState mc(String n) {
        return CACHE.computeIfAbsent(n, WorldTour::resolve);
    }

    private static BlockState resolve(String n) {
        int i = n.indexOf('[');
        String base = i < 0 ? n : n.substring(0, i);
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(base));
        if (block == net.minecraft.world.level.block.Blocks.AIR && !base.equals("air")) UNKNOWN.add(base);
        else if (i >= 0) for (String kv : n.substring(i + 1, n.length() - 1).split(",")) {
            String[] p = kv.split("=");
            var prop = p.length == 2 ? block.getStateDefinition().getProperty(p[0]) : null;
            if (prop == null || prop.getValue(p[1]).isEmpty()) UNKNOWN.add(n);
        }
        return Districts.state(n);
    }

    /** Where a city goes when you have a city of your own: a grid of 600 x 600 cells past everything else, to the east. */
    public static BlockPos slotFor(int x0, int z0, int span, int g, String id) {
        return slot(x0, z0, span, g, id);
    }

    static BlockPos slot(int x0, int z0, int span, int g, String id) {
        int i = 0;
        for (City c : CITIES) {
            if (c.id.equals(id)) break;
            i++;
        }
        int col = i % 4, row = i / 4;
        return new BlockPos(x0 + span + 1700 + col * 600, g, z0 - 900 + row * 600);
    }

    public static void build(ServerLevel level, ServerPlayer p, City c, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, c.w, c.d);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, c.w, c.d, g, 70, mc(c.id.equals("egypt") ? "sand" : "grass_block"));
        // a solid floor under the whole city, so water, sand and gravel never drain or fall into caves below
        for (int sx = 0; sx < c.w; sx += 60) {
            int a = sx;
            steps.add(b -> {
                for (int x = x0 + a; x < x0 + Math.min(c.w, a + 60); x++) for (int z = z0; z < z0 + c.d; z++) {
                    b.set(x, g - 4, z, mc("stone"));
                    b.set(x, g - 5, z, mc("stone"));
                }
            });
        }
        c.plan.steps(steps, x0, z0, g);
        steps.add(b -> spots(b, c, x0, z0, g));
        BlockPos o = new BlockPos(x0, g, z0);
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Sightseeing.forgetAll();
            Spot first = c.spots.get(0);
            int[] cam = first.camera(CAMERA_DIST + 3);
            Districts.save(level, c.id, new BlockPos(x0 + cam[0], g + first.dy + 1, z0 + cam[1]), first.yaw() + 180, o);
            if (done != null) done.run();
        };
    }

    /** The World Tour menu's data: one "id|label|built|stamps|spots|about" line per city. */
    public static String menu(ServerPlayer p) {
        java.util.Set<String> have = Sightseeing.stamps(p);
        StringBuilder sb = new StringBuilder();
        for (City c : CITIES) {
            int n = 0;
            for (Spot s : c.spots) if (have.contains(c.id + "/" + s.name())) n++;
            boolean built = Districts.origin(p.level().getServer(), c.id) != null;
            if (sb.length() > 0) sb.append('\n');
            sb.append(c.id).append('|').append(c.label).append('|').append(built ? 1 : 0).append('|').append(n).append('|').append(c.spots.size()).append('|')
                .append(c.about.replace('|', ' ').replace('\n', ' '));
        }
        return sb.toString();
    }

    /** The photo spots: a little square to stand on, and the camera (a tripod with a bell) in front of it. */
    static void spots(BuildQueue.Builder b, City c, int x0, int z0, int g) {
        for (Spot s : c.spots) {
            int y = g + s.dy;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                b.set(x0 + s.x + dx, y, z0 + s.z + dz, dx == 0 && dz == 0 ? mc("gold_block") : mc("smooth_quartz"));
                for (int k = 1; k <= 3; k++) b.set(x0 + s.x + dx, y + k, z0 + s.z + dz, CityBuilder.AIR);
            }
            int[] cam = s.camera(CAMERA_DIST);
            int cx = x0 + cam[0], cz = z0 + cam[1];
            b.set(cx, y, cz, mc("polished_andesite"));
            for (int yy = g + 1; yy < y; yy++) b.set(cx, yy, cz, mc("polished_andesite")); // (a raised spot's camera stands on a post)
            b.set(cx, y + 1, cz, mc("spruce_fence"));
            b.set(cx, y + 2, cz, mc("spruce_fence"));
            b.set(cx, y + 3, cz, mc("bell[attachment=floor,facing=north]"));
            for (int k = 4; k <= 5; k++) b.set(cx, y + k, cz, CityBuilder.AIR);
            // clear the line between the camera and you
            for (int dd = 2; dd < CAMERA_DIST; dd++) {
                int[] mid = s.camera(dd);
                for (int k = 1; k <= 3; k++) b.set(x0 + mid[0], y + k, z0 + mid[1], CityBuilder.AIR);
            }
        }
    }
}
