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
    /** The world map's city: blocks of streets each way (a big one, about a thousand blocks across). */
    public static final int CITY_SIZE = 26;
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
        if (place == null || place.span() <= 0) QUEUE.add("city " + CITY_SIZE);
        QUEUE.add("airport");
        QUEUE.add("beach");
        for (Districts.Kind k : Districts.everything()) QUEUE.add(k.id());
        QUEUE.add("@club");
        QUEUE.add("@garage");
        QUEUE.add("#roads");
        QUEUE.add("#rails");
        QUEUE.add("#details");
        QUEUE.add("#land");
        who = p;
        roadsQueued = false;
        // from now on this world's places are spread out wide (the districts on a ring 1600 out, the World Tour further)
        try {
            java.nio.file.Files.writeString(spreadFile(server), "spread out, joined by highways\n");
        } catch (java.io.IOException e) {
            GirlfriendMod.LOGGER.warn("[world map] couldn't save the layout", e);
        }
        return "Building everything in this world, one place after another: the city, the airport, the beach, "
            + Districts.ALL.length + " districts and " + Districts.TOUR.length + " World Tour cities, spread out over " + 2 * Highways.R_OUTER / 1000
            + " thousand blocks, then the streets and the highways between them. Places you already have are kept.";
    }

    private static java.nio.file.Path spreadFile(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_spread.txt");
    }

    /**
     * Where a district or World Tour city goes in a spread-out world (one {@code /girlfriend everything} has been run
     * in): on its ring round the city. Null if this world isn't spread out, there's no city, or something's already
     * built there.
     */
    public static BlockPos spreadOrigin(MinecraftServer server, Districts.Kind k) {
        if (!java.nio.file.Files.exists(spreadFile(server))) return null;
        var place = CityLife.place(server);
        if (place == null || place.span() <= 0) return null;
        int[] at = Highways.spread(place.x0() + place.span() / 2, place.z0() + place.span() / 2).get(k.id());
        if (at == null) return null;
        for (Box b : boxes(server)) if (!b.id().equals(k.id()) && b.hits(at[0], at[1], at[0] + k.w(), at[1] + k.d(), 60)) return null;
        return new BlockPos(at[0], place.ground(), at[1]);
    }

    public static boolean busy() {
        return !QUEUE.isEmpty();
    }

    /** Every tick: when the last build is done, the next. */
    public static void tick(MinecraftServer server) {
        if (manual || QUEUE.isEmpty() || BuildQueue.busy()) return;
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
    /** Tests step through by hand (the tick leaves the queue alone). */
    public static volatile boolean manual;

    public static int stepNow(MinecraftServer server) {
        manual = true;
        BuildQueue.finishAll(server);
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
            // then each highway as a build of its own (so the ground it crosses is let go of between them)
            if (lastPlan != null) for (int i = lastPlan.roads().size() - 1; i >= 0; i--) QUEUE.add(0, "#hw " + i);
            return;
        }
        if (cmd.equals("#rails")) {
            lastRail = Railway.prepare(server.overworld(), inland(boxes(server)), lastGround != 0 ? lastGround : groundOf(server));
            GirlfriendMod.LOGGER.info("[world map] railway: {}", railSummary());
            // each line in stretches, each a build of its own (a whole line at once held every chunk it crossed: out of memory)
            if (lastRail != null) for (int i = lastRail.lines().size() - 1; i >= 0; i--)
                for (int k = (lastRail.paths().get(i).n - 1) / Railway.PART; k >= 0; k--) QUEUE.add(0, "#rail " + i + " " + k);
            return;
        }
        if (cmd.equals("#land")) {
            // the land between and the coast round it, built in stretches: the hills, forests, fields, mountains,
            // farmsteads and cabins, the beach, the sea out past it and the ships, round the islands too
            lastLand = coastLand(server);
            lastCoast = lastLand == null ? List.of() : lastLand.chunks();
            GirlfriendMod.LOGGER.info("[world map] land: {} chunks to build, {} places, roads and details kept flat round", lastCoast.size(), lastLand == null ? 0 : lastLand.features.size());
            for (int k = (lastCoast.size() - 1) / Countryside.STRETCH; k >= 0 && !lastCoast.isEmpty(); k--) QUEUE.add(0, "#land " + k);
            return;
        }
        if (cmd.startsWith("#land ")) {
            int k = Integer.parseInt(cmd.substring(6).trim());
            if (lastLand == null || k * Countryside.STRETCH >= lastCoast.size()) return;
            List<int[]> part = lastCoast.subList(k * Countryside.STRETCH, Math.min(lastCoast.size(), (k + 1) * Countryside.STRETCH));
            GirlfriendMod.LOGGER.info("[world map] land stretch {} of {}", k + 1, (lastCoast.size() - 1) / Countryside.STRETCH + 1);
            BuildQueue.submit(server.overworld(), Countryside.steps(server.overworld(), lastLand, part), null, null);
            return;
        }
        if (cmd.equals("#details")) {
            // the little things between the places, along the highways: tree rows, rest stops, billboards, farms
            var rail = Railway.built(server);
            var place = CityLife.place(server);
            lastDetails = lastPlan == null ? List.of() : Roadside.plan(lastPlan, boxes(server), rail == null ? List.of() : rail.paths(),
                place == null ? Double.NaN : place.x0() + place.span() / 2, place == null ? Double.NaN : place.z0() + place.span() / 2);
            GirlfriendMod.LOGGER.info("[world map] roadside: {}", Roadside.summary(lastDetails));
            for (int k = (lastDetails.size() - 1) / Roadside.PER_STEP; k >= 0 && !lastDetails.isEmpty(); k--) QUEUE.add(0, "#details " + k);
            return;
        }
        if (cmd.startsWith("#details ")) {
            int k = Integer.parseInt(cmd.substring(9).trim());
            if (k * Roadside.PER_STEP >= lastDetails.size()) return;
            int g = lastGround != 0 ? lastGround : groundOf(server);
            BuildQueue.submit(server.overworld(), Roadside.steps(lastDetails.subList(k * Roadside.PER_STEP, Math.min(lastDetails.size(), (k + 1) * Roadside.PER_STEP)), g), null, null);
            return;
        }
        if (cmd.startsWith("#rail ")) {
            String[] a = cmd.substring(6).trim().split(" ");
            int i = Integer.parseInt(a[0]), k = a.length > 1 ? Integer.parseInt(a[1]) : -1;
            if (lastRail == null || i >= lastRail.lines().size()) return;
            int from = k < 0 ? 0 : k * Railway.PART, to = k < 0 ? Integer.MAX_VALUE : (k + 1) * Railway.PART;
            GirlfriendMod.LOGGER.info("[world map] railway line {} of {}: {} ({} blocks, {} stations), stretch {}", i + 1, lastRail.lines().size(), lastRail.lines().get(i).name(), lastRail.paths().get(i).n,
                lastRail.lines().get(i).stops().size(), k < 0 ? "all" : k);
            BuildQueue.submit(server.overworld(), Railway.steps(lastRail, i, lastGround != 0 ? lastGround : groundOf(server), boxes(server), names(), from, to), null, null);
            return;
        }
        if (cmd.startsWith("#hw ")) {
            int i = Integer.parseInt(cmd.substring(4).trim());
            if (lastPlan == null || i >= lastPlan.roads().size()) return;
            var r = lastPlan.roads().get(i);
            GirlfriendMod.LOGGER.info("[world map] highway {} of {}: {} to {} ({} blocks, {} bridges)", i + 1, lastPlan.roads().size(), r.a(), r.b(), (int) r.length(), r.bumps().size());
            BuildQueue.submit(server.overworld(), Highways.steps(lastPlan, i, lastGround, names()), null, null);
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
                if (a > 220 && a < 320) continue; // (north of the city: the railway's way out)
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

    /** The land built last (its shape and the chunks it's built in), and the roadside details. */
    public static volatile Countryside.Land lastLand;
    public static volatile List<int[]> lastCoast = List.of();
    public static volatile List<Roadside.Detail> lastDetails = List.of();

    /** This world's land: kept flat round everything built, the coast round the city's middle, the shore places building their own stretch. */
    public static Countryside.Land coastLand(MinecraftServer server) {
        var place = CityLife.place(server);
        if (place == null || place.span() <= 0) return null;
        Countryside.Land l = new Countryside.Land(Countryside.features(server), lastGround != 0 ? lastGround : groundOf(server), place.x0() + place.span() / 2, place.z0() + place.span() / 2);
        for (Box b : boxes(server)) if (!Double.isNaN(Coast.shoreAngle(b.id()))) l.shore.add(new double[]{b.x0(), b.z0(), b.x1(), b.z1()});
        return l;
    }

    /** The railway laid last. */
    public static volatile Railway.Built lastRail;

    static String railSummary() {
        if (lastRail == null) return "no railway (too few places)";
        StringBuilder b = new StringBuilder();
        long len = 0;
        int st = 0;
        for (int i = 0; i < lastRail.lines().size(); i++) {
            len += lastRail.paths().get(i).n;
            st += lastRail.lines().get(i).stops().size();
            b.append(i == 0 ? "" : ", ").append(lastRail.lines().get(i).name()).append(" (").append(lastRail.lines().get(i).stops().size()).append(" stops)");
        }
        return lastRail.lines().size() + " lines, " + len + " blocks of track, " + st + " stations: " + b;
    }

    static int groundOf(MinecraftServer server) {
        var place = CityLife.place(server);
        if (place != null) return place.ground();
        for (Box b : boxes(server)) {
            BlockPos o = Districts.origin(server, b.id());
            if (o != null) return o.getY();
        }
        return server.overworld().getSeaLevel();
    }

    /** /girlfriend rails: lays the railway between everything built in this world (again, if it's there already). */
    public static String rails(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        List<Box> every = inland(boxes(server));
        if (every.size() < 4) return "Build a few places first (the railway joins them): /girlfriend everything builds them all.";
        int g = groundOf(server);
        lastGround = g;
        lastRail = Railway.prepare(server.overworld(), every, g);
        if (lastRail == null) return "Not enough places far enough apart for a railway yet.";
        for (int i = 0; i < lastRail.lines().size(); i++) BuildQueue.submit(server.overworld(), Railway.steps(lastRail, i, g, every, names()), null, null);
        com.beckytidus.girlfriendmod.ride.Trains.forget();
        return "🚆 Laying the railway: " + railSummary() + ". Trains start running as soon as it's down (a Train Pass puts you on one).";
    }

    /** The highways planned last (laid one after another as steps of their own). */
    public static volatile Highways.Plan lastPlan;
    public static volatile int lastGround;

    /** Each place's name, for the highway signs. */
    static java.util.Map<String, String> names() {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (Districts.Kind k : Districts.everything()) m.put(k.id(), k.label());
        m.put("city", "City centre");
        return m;
    }

    /** The city and what's round it (the airport, the beach, the club...): everything within METRO_R of its middle. */
    public static List<Box> metro(List<Box> all) {
        Box city = null;
        for (Box b : all) if (b.id().equals("city")) city = b;
        if (city == null) return new ArrayList<>(all);
        double cx = (city.x0() + city.x1()) / 2.0, cz = (city.z0() + city.z1()) / 2.0;
        List<Box> out = new ArrayList<>();
        for (Box b : all) if (Math.hypot((b.x0() + b.x1()) / 2.0 - cx, (b.z0() + b.z1()) / 2.0 - cz) <= Highways.METRO_R) out.add(b);
        return out;
    }

    /** The places inland: all but the islands and the places on the shore (the railway's, and the highways' first plan). */
    public static List<Box> inland(List<Box> all) {
        List<Box> out = new ArrayList<>();
        for (Box b : all) if (!Coast.onIsland(b.id()) && Double.isNaN(Coast.shoreAngle(b.id()))) out.add(b);
        return out;
    }

    /** The places on the shore (each joined by highways of its own, added on after the rest). */
    public static List<Box> onShore(List<Box> all) {
        List<Box> out = new ArrayList<>();
        for (Box b : all) if (!Double.isNaN(Coast.shoreAngle(b.id()))) out.add(b);
        return out;
    }

    /** The places roads and the railway reach: all but the islands (boats, or the travel menu, for those). */
    public static List<Box> connected(List<Box> all) {
        List<Box> out = new ArrayList<>();
        for (Box b : all) if (!Coast.onIsland(b.id())) out.add(b);
        return out;
    }

    /** The ring road round some places (the box it runs along). */
    public static Box ring(List<Box> some) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Box b : some) {
            minX = Math.min(minX, b.x0());
            minZ = Math.min(minZ, b.z0());
            maxX = Math.max(maxX, b.x1());
            maxZ = Math.max(maxZ, b.z1());
        }
        return new Box("city", minX - RING_PAD, minZ - RING_PAD, maxX + RING_PAD, maxZ + RING_PAD);
    }

    /** Plans every road: the city's own streets now, the highways as steps after. Returns a summary. */
    public static String roads(ServerLevel level) {
        MinecraftServer server = level.getServer();
        List<Box> every = inland(boxes(server)), shore = onShore(boxes(server));
        if (every.size() < 2) return "nothing to join";
        var place = CityLife.place(server);
        int g = place != null ? place.ground() : Districts.origin(server, every.get(0).id()) != null ? Districts.origin(server, every.get(0).id()).getY() : level.getSeaLevel();
        // the city and what's round it get streets; everything further out gets highways
        List<Box> all = metro(every);
        List<Box> far = new ArrayList<>(every);
        far.removeAll(all);
        lastGround = g;
        lastPlan = far.isEmpty() ? null : Highways.plan(far, all.isEmpty() ? null : ring(all));
        if (lastPlan != null && !shore.isEmpty()) Highways.addShore(lastPlan, far, all.isEmpty() ? null : ring(all), shore);
        List<Line> lines = all.size() < 2 ? new ArrayList<>() : plan(all);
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
        String out = lines.size() + " streets, " + length + " blocks long, joining " + all.size() + " places";
        if (lastPlan != null) {
            long extras = lastPlan.roads().stream().filter(Highways.Road::extra).count();
            out += "; " + lastPlan.roads().size() + " highways (" + extras + " extra links), " + (int) lastPlan.length() + " blocks long, "
                + lastPlan.crossings().size() + " bridges, joining " + lastPlan.nodes().size() + " places" + (lastPlan.unreached().isEmpty() ? "" : ", not reached: " + lastPlan.unreached());
        }
        return out;
    }

    /**
     * The road plan: a ring road round everything, then from each place (the city first) the cheapest way out of a
     * side, through the gaps between places, to a road already planned: worked out on a grid of 8-block squares that
     * keeps 5 blocks from every place, preferring straight runs (a turn costs as much as 12 squares of road).
     */
    public static List<Line> plan(List<Box> all) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Box b : all) {
            minX = Math.min(minX, b.x0());
            minZ = Math.min(minZ, b.z0());
            maxX = Math.max(maxX, b.x1());
            maxZ = Math.max(maxZ, b.z1());
        }
        final int C = 8;
        int rx0 = minX - RING_PAD, rz0 = minZ - RING_PAD, rx1 = maxX + RING_PAD, rz1 = maxZ + RING_PAD;
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(true, rz0, rx0, rx1));
        lines.add(new Line(true, rz1, rx0, rx1));
        lines.add(new Line(false, rx0, rz0, rz1));
        lines.add(new Line(false, rx1, rz0, rz1));
        // the grid: square (i, j) is centred on (rx0 + i*C, rz0 + j*C)
        int ni = (rx1 - rx0) / C + 1, nj = (rz1 - rz0) / C + 1;
        boolean[] blocked = new boolean[ni * nj], road = new boolean[ni * nj];
        for (Box b : all) {
            int i0 = Math.max(0, (b.x0() - 5 - ROAD_W / 2 - rx0) / C), i1 = Math.min(ni - 1, (b.x1() + 5 + ROAD_W / 2 - rx0) / C + 1);
            int j0 = Math.max(0, (b.z0() - 5 - ROAD_W / 2 - rz0) / C), j1 = Math.min(nj - 1, (b.z1() + 5 + ROAD_W / 2 - rz0) / C + 1);
            for (int i = i0; i <= i1; i++) for (int j = j0; j <= j1; j++) {
                int x = rx0 + i * C, z = rz0 + j * C;
                if (b.hits(x, z, x + 1, z + 1, 5 + ROAD_W / 2)) blocked[i + j * ni] = true;
            }
        }
        for (int i = 0; i < ni; i++) {
            road[i] = true;
            road[i + (nj - 1) * ni] = true;
        }
        for (int j = 0; j < nj; j++) {
            road[j * ni] = true;
            road[ni - 1 + j * ni] = true;
        }
        List<Box> order = new ArrayList<>(all);
        order.sort(java.util.Comparator.comparingInt(b -> b.id().equals("city") ? 0 : 1));
        int[] di = {0, 0, -1, 1}, dj = {-1, 1, 0, 0}; // north, south, west, east
        for (Box b : order) {
            // the doors: the middle of each side, and the first free square straight out from it
            int mx = (b.x0() + b.x1()) / 2, mz = (b.z0() + b.z1()) / 2;
            int[][] door = {{mx, b.z0()}, {mx, b.z1()}, {b.x0(), mz}, {b.x1(), mz}};
            int[] dist = new int[ni * nj * 4];
            int[] from = new int[ni * nj * 4];
            java.util.Arrays.fill(dist, Integer.MAX_VALUE);
            java.util.PriorityQueue<long[]> pq = new java.util.PriorityQueue<>(java.util.Comparator.comparingLong(e -> e[0]));
            int[] doorSquare = new int[4];
            for (int d = 0; d < 4; d++) {
                int i = Math.floorDiv(door[d][0] - rx0 + C / 2, C), j = Math.floorDiv(door[d][1] - rz0 + C / 2, C);
                while (i >= 0 && j >= 0 && i < ni && j < nj && blocked[i + j * ni]) {
                    i += di[d];
                    j += dj[d];
                }
                doorSquare[d] = -1;
                if (i < 0 || j < 0 || i >= ni || j >= nj) continue;
                int k = i + j * ni;
                doorSquare[d] = k;
                dist[k * 4 + d] = 0;
                from[k * 4 + d] = -1 - d; // (came out of door d)
                pq.add(new long[]{0, k * 4L + d});
            }
            int reached = -1;
            while (!pq.isEmpty()) {
                long[] e = pq.poll();
                int st = (int) e[1], k = st / 4, d = st % 4;
                if (e[0] > dist[st]) continue;
                if (road[k]) {
                    reached = st;
                    break;
                }
                int i = k % ni, j = k / ni;
                for (int nd = 0; nd < 4; nd++) {
                    int a2 = i + di[nd], b2 = j + dj[nd];
                    if (a2 < 0 || b2 < 0 || a2 >= ni || b2 >= nj) continue;
                    int k2 = a2 + b2 * ni;
                    if (blocked[k2]) continue;
                    int cost = dist[st] + 1 + (nd == d ? 0 : 12);
                    if (cost < dist[k2 * 4 + nd]) {
                        dist[k2 * 4 + nd] = cost;
                        from[k2 * 4 + nd] = st;
                        pq.add(new long[]{cost, k2 * 4L + nd});
                    }
                }
            }
            if (reached < 0) {
                GirlfriendMod.LOGGER.warn("[world map] no way out of {}", b.id());
                continue;
            }
            // walk back to the door, marking the way as road, and turn it into straight runs
            List<int[]> path = new ArrayList<>(); // squares (i, j), from the road back to the door
            int st = reached, doorUsed = 0;
            while (true) {
                int k = st / 4;
                path.add(new int[]{k % ni, k / ni});
                road[k] = true;
                int f = from[st];
                if (f < 0) {
                    doorUsed = -1 - f;
                    break;
                }
                st = f;
            }
            java.util.Collections.reverse(path); // door first
            // the stub from just inside the place out to its door square
            int[] first = path.get(0);
            int fx = rx0 + first[0] * C, fz = rz0 + first[1] * C;
            switch (doorUsed) {
                case 0 -> lines.add(new Line(false, fx, b.z0() + 2, fz));
                case 1 -> lines.add(new Line(false, fx, b.z1() - 2, fz));
                case 2 -> lines.add(new Line(true, fz, b.x0() + 2, fx));
                default -> lines.add(new Line(true, fz, b.x1() - 2, fx));
            }
            // straight runs along the way
            int s0 = 0;
            for (int t = 2; t <= path.size(); t++) {
                if (t < path.size()) {
                    int[] r0 = path.get(s0), r1 = path.get(s0 + 1), p1 = path.get(t - 1), p2 = path.get(t);
                    if (p2[0] - p1[0] == r1[0] - r0[0] && p2[1] - p1[1] == r1[1] - r0[1]) continue;
                }
                int[] a1 = path.get(s0), b1 = path.get(t - 1);
                if (a1[1] == b1[1]) lines.add(new Line(true, rz0 + a1[1] * C, rx0 + a1[0] * C, rx0 + b1[0] * C));
                else lines.add(new Line(false, rx0 + a1[0] * C, rz0 + a1[1] * C, rz0 + b1[1] * C));
                s0 = t - 1;
            }
        }
        return lines;
    }

    private static boolean clear(List<Box> all, Box except, int x0, int z0, int x1, int z1) {
        for (Box o : all) if (o != except && o.hits(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), 3)) return false;
        return true;
    }
}
