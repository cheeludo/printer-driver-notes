package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Everything in one world: the city, the airport, the beach, every district and every World Tour city, built one
 * after another round the city, then joined up with roads (a ring road round the lot, a grid between the World Tour
 * cities, and a road from each place out to the nearest one). {@code /girlfriend everything}.
 */
public final class WorldMap {
    /** A place on the map: its corners (x from x0 to x1, z from z0 to z1, exclusive) and a name. */
    public record Box(String id, int x0, int z0, int x1, int z1) {
        public boolean hits(int ax0, int az0, int ax1, int az1, int pad) {
            return ax0 < x1 + pad && x0 - pad < ax1 && az0 < z1 + pad && z0 - pad < az1;
        }
    }

    /** A straight road along x (z fixed) or along z (x fixed), from a to b. */
    public record Line(boolean alongX, int fixed, int a, int b) {
        public int lo() {
            return Math.min(a, b);
        }

        public int hi() {
            return Math.max(a, b);
        }
    }

    public static final int ROAD_W = 9, RING_PAD = 60;
    /** For tests: what the last run did. */
    public static volatile String lastResult = "";
    public static final List<Line> lastLines = new ArrayList<>();

    private static final List<String> QUEUE = new ArrayList<>();
    private static ServerPlayer who;
    private static boolean roadsQueued;

    private WorldMap() {
    }

    // ---------------------------------------------------------------- building everything, one at a time

    /** Starts building whatever isn't built yet (in the background, one thing after another), then the roads. */
    public static String start(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        if (!QUEUE.isEmpty()) return "Already building everything: " + QUEUE.size() + " places to go.";
        QUEUE.clear();
        var place = CityLife.place(server);
        if (place == null || place.span() <= 0) QUEUE.add("city 8");
        QUEUE.add("airport");
        QUEUE.add("beach");
        for (Districts.Kind k : Districts.everything()) QUEUE.add(k.id());
        QUEUE.add("@club");
        QUEUE.add("@garage");
        QUEUE.add("#roads");
        who = p;
        roadsQueued = false;
        return "Building everything in this world, one place after another (" + QUEUE.size() + " steps): the city, the airport, the beach, "
            + Districts.ALL.length + " districts and " + Districts.TOUR.length + " World Tour cities, then the roads between them. Places you already have are kept.";
    }

    public static boolean busy() {
        return !QUEUE.isEmpty();
    }

    /** Every tick: when the last build is done, the next. */
    public static void tick(MinecraftServer server) {
        if (QUEUE.isEmpty() || BuildQueue.busy()) return;
        if (who == null || who.isRemoved()) {
            QUEUE.clear();
            return;
        }
        step(server, QUEUE.remove(0));
        if (QUEUE.isEmpty()) {
            BlockPos home = Districts.load(server, "downtown");
            var place = CityLife.place(server);
            if (place != null && place.span() > 0) {
                ServerLevel lvl = server.overworld();
                who.teleportTo(lvl, place.x0() + place.span() / 2.0, place.ground() + 1, place.z0() - 6, java.util.Set.of(), 180, 0, true);
            } else if (home != null) who.teleportTo(server.overworld(), home.getX() + 0.5, home.getY(), home.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
            who.sendSystemMessage(Component.literal("🗺 Everything's built and joined by roads. " + lastResult).withColor(0xFF8FD3FF));
        }
    }

    /** For tests: the whole lot right now (each build finished before the next starts). */
    public static void runNow(MinecraftServer server) {
        while (!QUEUE.isEmpty()) {
            step(server, QUEUE.remove(0));
            BuildQueue.finishAll(server);
        }
    }

    /** For tests: one step right now (its build finished). Returns how many are left. */
    public static int stepNow(MinecraftServer server) {
        if (QUEUE.isEmpty()) return 0;
        step(server, QUEUE.remove(0));
        BuildQueue.finishAll(server);
        return QUEUE.size();
    }

    public static String nextStep() {
        return QUEUE.isEmpty() ? "" : QUEUE.get(0);
    }

    private static boolean built(MinecraftServer server, String cmd) {
        if (cmd.startsWith("city")) {
            var place = CityLife.place(server);
            return place != null && place.span() > 0;
        }
        return switch (cmd) {
            case "airport" -> AirportBuilder.load(server) != null;
            case "beach" -> Marina.load(server) != null;
            case "@club" -> Club.load(server) != null;
            case "@garage" -> Garage.load(server) != null;
            default -> Districts.kind(cmd) != null && Districts.origin(server, cmd) != null;
        };
    }

    private static void step(MinecraftServer server, String cmd) {
        if (cmd.equals("#roads")) {
            lastResult = roads(server.overworld());
            GirlfriendMod.LOGGER.info("[world map] roads: {}", lastResult);
            return;
        }
        if (built(server, cmd)) return;
        ServerLevel lvl = server.overworld();
        if (cmd.startsWith("@")) {
            // built where you stand: first walk you to a clear spot by the others
            BlockPos at = freeSpot(server, 80, 80);
            if (at == null) return;
            who.teleportTo(lvl, at.getX() + 40.5, at.getY() + 1, at.getZ() + 20.5, java.util.Set.of(), 0, 0, true);
            cmd = cmd.substring(1);
        }
        GirlfriendMod.LOGGER.info("[world map] building {}", cmd);
        server.getCommands().performPrefixedCommand(who.createCommandSourceStack(), "girlfriend " + cmd);
    }

    // ---------------------------------------------------------------- where everything is

    /** Every place built in this world. */
    public static List<Box> boxes(MinecraftServer server) {
        List<Box> out = new ArrayList<>();
        var place = CityLife.place(server);
        if (place != null && place.span() > 0) out.add(new Box("city", place.x0(), place.z0(), place.x0() + place.span(), place.z0() + place.span()));
        for (Districts.Kind k : Districts.everything()) {
            BlockPos o = Districts.origin(server, k.id());
            if (o != null) out.add(new Box(k.id(), o.getX(), o.getZ(), o.getX() + k.w(), o.getZ() + k.d()));
        }
        if (AirportBuilder.load(server) != null && AirportBuilder.lastOrigin != null) {
            BlockPos a = AirportBuilder.lastOrigin;
            out.add(new Box("airport", a.getX(), a.getZ(), a.getX() + AirportBuilder.W, a.getZ() + AirportBuilder.D));
        }
        BlockPos m = Marina.load(server);
        if (m != null) out.add(new Box("beach", m.getX() - Marina.W, m.getZ() - Marina.D, m.getX() + Marina.W, m.getZ() + Marina.D));
        BlockPos c = Club.load(server);
        if (c != null) out.add(new Box("club", c.getX() - 40, c.getZ() - 60, c.getX() + 40, c.getZ() + 4));
        BlockPos gar = Garage.load(server);
        if (gar != null) out.add(new Box("garage", gar.getX() - 40, gar.getZ() - 50, gar.getX() + 40, gar.getZ() + 10));
        return out;
    }

    /** A clear square (w by d, 40 from anything) near the city, walking outward; its corner, or null. */
    static BlockPos freeSpot(MinecraftServer server, int w, int d) {
        List<Box> all = boxes(server);
        var place = CityLife.place(server);
        int cx = place != null ? place.x0() + place.span() / 2 : who.blockPosition().getX(), cz = place != null ? place.z0() + place.span() / 2 : who.blockPosition().getZ();
        int g = place != null ? place.ground() : who.blockPosition().getY() - 1;
        for (int r = 200; r < 6000; r += 100)
            for (int a = 0; a < 360; a += 15) {
                int x = cx + (int) Math.round(Math.cos(Math.toRadians(a)) * r) - w / 2, z = cz + (int) Math.round(Math.sin(Math.toRadians(a)) * r) - d / 2;
                boolean ok = true;
                for (Box b : all) if (b.hits(x, z, x + w, z + d, 50)) {
                    ok = false;
                    break;
                }
                if (ok) return new BlockPos(x, g, z);
            }
        return null;
    }

    // ---------------------------------------------------------------- roads

    /** Plans and lays every road. Returns a summary. */
    public static String roads(ServerLevel level) {
        MinecraftServer server = level.getServer();
        List<Box> all = boxes(server);
        if (all.size() < 2) return "nothing to join";
        var place = CityLife.place(server);
        int g = place != null ? place.ground() : Districts.origin(server, all.get(0).id()) != null ? Districts.origin(server, all.get(0).id()).getY() : level.getSeaLevel();
        List<Line> lines = plan(all);
        lastLines.clear();
        lastLines.addAll(lines);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 24;
        long length = 0;
        for (Line l : lines) {
            length += l.hi() - l.lo();
            // in pieces of 200, so it never all sits in memory at once
            for (int s = l.lo(); s < l.hi(); s += 200) {
                int a = s, b = Math.min(l.hi(), s + 200);
                steps.add(bb -> {
                    List<Vec3> path = l.alongX() ? Roads.line(a, l.fixed() + 0.5, b, l.fixed() + 0.5, t -> g) : Roads.line(l.fixed() + 0.5, a, l.fixed() + 0.5, b, t -> g);
                    // the ground under the road made solid, and room above it (into a place: through its hedge or fence)
                    for (Vec3 p : path) for (int o = -ROAD_W / 2 - 1; o <= ROAD_W / 2 + 1; o++) {
                        int x = (int) Math.floor(p.x + (l.alongX() ? 0 : o)), z = (int) Math.floor(p.z + (l.alongX() ? o : 0));
                        bb.set(x, g - 1, z, Districts.mc("stone"));
                        for (int y = g + 1; y <= g + 4; y++) bb.set(x, y, z, CityBuilder.AIR);
                    }
                    Roads.lay(bb, path, ROAD_W, st);
                });
            }
        }
        BuildQueue.submit(level, steps, null, null);
        return lines.size() + " roads, " + length + " blocks long, joining " + all.size() + " places";
    }

    /**
     * The road plan: a ring round everything; a grid through the World Tour's block of cities; then from every place
     * the shortest straight road out of one of its sides to a road already planned, that crosses no other place.
     */
    public static List<Line> plan(List<Box> all) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Box b : all) {
            minX = Math.min(minX, b.x0());
            minZ = Math.min(minZ, b.z0());
            maxX = Math.max(maxX, b.x1());
            maxZ = Math.max(maxZ, b.z1());
        }
        int rx0 = minX - RING_PAD, rz0 = minZ - RING_PAD, rx1 = maxX + RING_PAD, rz1 = maxZ + RING_PAD;
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(true, rz0, rx0, rx1));
        lines.add(new Line(true, rz1, rx0, rx1));
        lines.add(new Line(false, rx0, rz0, rz1));
        lines.add(new Line(false, rx1, rz0, rz1));
        // the World Tour block: roads down the middle of every gap between its cities, out to the ring
        List<Box> tour = new ArrayList<>();
        for (Box b : all) if (WorldTour.city(b.id()) != null) tour.add(b);
        if (tour.size() >= 4) {
            java.util.TreeSet<Integer> xs = new java.util.TreeSet<>(), zs = new java.util.TreeSet<>();
            for (Box b : tour) {
                xs.add(b.x0() - 30);
                zs.add(b.z0() - 30);
            }
            int tx0 = Integer.MAX_VALUE, tx1 = Integer.MIN_VALUE, tz0 = Integer.MAX_VALUE, tz1 = Integer.MIN_VALUE;
            for (Box b : tour) {
                tx0 = Math.min(tx0, b.x0());
                tx1 = Math.max(tx1, b.x1());
                tz0 = Math.min(tz0, b.z0());
                tz1 = Math.max(tz1, b.z1());
            }
            // only where the line is clear of every place (gaps between cities, not through them)
            for (int x : xs) if (clear(all, null, x - ROAD_W, rz0, x + ROAD_W, rz1)) lines.add(new Line(false, x, rz0, rz1));
            for (int z : zs) if (clear(all, null, tx0 - 30 - ROAD_W, z - ROAD_W, rx1, z + ROAD_W)) lines.add(new Line(true, z, tx0 - 30, rx1));
        }
        // the city's own edge is a street: other roads may end on it
        Box city = null;
        for (Box b : all) if (b.id().equals("city")) city = b;
        List<Line> targets = new ArrayList<>(lines);
        if (city != null) {
            targets.add(new Line(true, city.z0(), city.x0(), city.x1()));
            targets.add(new Line(true, city.z1() - 1, city.x0(), city.x1()));
            targets.add(new Line(false, city.x0(), city.z0(), city.z1()));
            targets.add(new Line(false, city.x1() - 1, city.z0(), city.z1()));
        }
        // each place: a road out of the side nearest a road (into the place a little, through its edge)
        List<Box> order = new ArrayList<>(all);
        order.sort(java.util.Comparator.comparingInt(b -> b.id().equals("city") ? 0 : 1));
        for (Box b : order) {
            Line best = null;
            int bestLen = Integer.MAX_VALUE;
            int mx = (b.x0() + b.x1()) / 2, mz = (b.z0() + b.z1()) / 2;
            for (int side = 0; side < 4; side++) {
                boolean alongX = side >= 2; // sides 0,1: north/south (the road runs along z); 2,3: west/east (along x)
                int dir = side % 2 == 0 ? -1 : 1;
                int edge = alongX ? (dir < 0 ? b.x0() : b.x1()) : (dir < 0 ? b.z0() : b.z1());
                int start = edge - dir * 2; // (a couple of blocks in, through whatever hedge or fence is on the edge)
                int fixed = alongX ? mz : mx;
                Integer hit = null;
                for (Line t : targets) {
                    if (t.alongX() == alongX) continue; // only roads crossing ours
                    if (fixed < t.lo() || fixed > t.hi()) continue;
                    int at = t.fixed();
                    if ((at - edge) * dir <= 0) continue; // (beyond this place's own edge)
                    if (hit == null || Math.abs(at - start) < Math.abs(hit - start)) hit = at;
                }
                if (hit == null) continue;
                int len = Math.abs(hit - start);
                int a0 = Math.min(edge + dir * 3, hit), a1 = Math.max(edge + dir * 3, hit);
                boolean ok = alongX ? clear(all, b, a0, fixed - ROAD_W, a1, fixed + ROAD_W) : clear(all, b, fixed - ROAD_W, a0, fixed + ROAD_W, a1);
                if (ok && len < bestLen) {
                    bestLen = len;
                    best = new Line(alongX, fixed, start, hit);
                }
            }
            if (best != null) {
                lines.add(best);
                targets.add(best);
            } else GirlfriendMod.LOGGER.warn("[world map] no clear road out of {}", b.id());
        }
        return lines;
    }

    private static boolean clear(List<Box> all, Box except, int x0, int z0, int x1, int z1) {
        for (Box o : all) if (o != except && o.hits(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), 3)) return false;
        return true;
    }
}
