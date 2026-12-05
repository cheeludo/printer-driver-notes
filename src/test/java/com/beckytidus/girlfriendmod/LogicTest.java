package com.beckytidus.girlfriendmod;

import com.beckytidus.girlfriendmod.city.LuxeMall;
import com.beckytidus.girlfriendmod.city.Sports;
import com.beckytidus.girlfriendmod.city.SportsPark;
import com.beckytidus.girlfriendmod.city.StreetTraffic;
import com.beckytidus.girlfriendmod.city.WorldTour;
import com.beckytidus.girlfriendmod.city.WorldMap;
import com.beckytidus.girlfriendmod.city.Districts;
import com.beckytidus.girlfriendmod.city.Highways;
import com.beckytidus.girlfriendmod.shop.Shop;
import com.beckytidus.girlfriendmod.shop.ShopServer;
import com.beckytidus.girlfriendmod.talk.Topics;
import com.beckytidus.girlfriendmod.talk.Understand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fast checks of the mod's own logic, no game needed (they run on every build, in seconds): the sports park is
 * built to real sizes, the mall's shops line up, traffic lights never show green both ways, and she answers the
 * right topic.
 */
class LogicTest {
    private static final BlockPos O = new BlockPos(1000, -60, -2000);

    // ---------------------------------------------------------------- sports park: real sizes

    @Test
    void trackIsFourHundredMetres() {
        // a lap of lane 1, run 0.3 m from the kerb, is 400 m
        double lap = 2 * (2 * SportsPark.TRACK_L) + 2 * Math.PI * (SportsPark.TRACK_R + 0.3);
        assertEquals(400.0, lap, 0.5);
        // and the shape: on the straights the lane starts 36.5 m from the middle; round the bends too
        assertEquals(0.0, SportsPark.trackOffset(SportsPark.SCX + 0.5, SportsPark.SCZ + 0.5 + SportsPark.TRACK_R), 1e-9);
        assertEquals(0.0, SportsPark.trackOffset(SportsPark.SCX + 0.5 + SportsPark.TRACK_L + SportsPark.TRACK_R, SportsPark.SCZ + 0.5), 1e-9);
        assertTrue(SportsPark.trackOffset(SportsPark.SCX, SportsPark.SCZ) < 0, "the middle is infield");
    }

    @Test
    void fieldsAreRealSize() {
        assertEquals(105, SportsPark.PX1 - SportsPark.PX0 + 1, "football pitch length");
        assertEquals(68, SportsPark.PZ1 - SportsPark.PZ0 + 1, "football pitch width");
        assertEquals(110, SportsPark.FX1 - SportsPark.FX0 + 1, "American football: 120 yards");
        assertEquals(49, SportsPark.FZ1 - SportsPark.FZ0 + 1, "American football: 53 1/3 yards");
        assertEquals(27.43, SportsPark.BASE, 0.01, "90 ft bases");
        assertEquals(18.44, SportsPark.MOUND, 0.01, "60 ft 6 in to the mound");
        assertEquals(60, SportsPark.RINK_X1 - SportsPark.RINK_X0 + 1, "rink length");
        assertEquals(30, SportsPark.RINK_Z1 - SportsPark.RINK_Z0 + 1, "rink width");
        assertEquals(50, SportsPark.POOL_W, "Olympic pool");
        // the pitch fits inside the track's infield, and everything inside the park
        assertTrue(SportsPark.trackOffset(SportsPark.PX0, SportsPark.PZ0) < 0 && SportsPark.trackOffset(SportsPark.PX1 + 1, SportsPark.PZ1 + 1) < 0);
        assertTrue(SportsPark.RINK_X1 < SportsPark.ARENA_X1 && SportsPark.RINK_Z1 < SportsPark.ARENA_Z1);
        assertTrue(SportsPark.ARCH_X + 81 < SportsPark.W && SportsPark.HX + SportsPark.FENCE < SportsPark.W);
    }

    @Test
    void everyTargetIsInsideThePark() {
        List<Sports.Target> ts = SportsPark.targets(O);
        assertEquals(15, ts.size());
        AABB park = SportsPark.bounds(O);
        Set<String> sports = new HashSet<>();
        for (Sports.Target t : ts) {
            assertTrue(park.contains(t.box().getCenter()), t.sport() + " target outside the park");
            assertTrue(t.box().getXsize() > 0 && t.box().getYsize() > 0 && t.box().getZsize() > 0, t.sport() + " target has no size");
            sports.add(t.sport());
        }
        assertEquals(Set.of("soccer", "basketball", "hockey", "football", "baseball"), sports);
        // no two targets overlap (a ball can't count twice)
        for (int i = 0; i < ts.size(); i++) for (int j = i + 1; j < ts.size(); j++)
            assertFalse(ts.get(i).box().intersects(ts.get(j).box()), "targets " + i + " and " + j + " overlap");
    }

    // ---------------------------------------------------------------- the mall

    @Test
    void mallUnitsLineUp() {
        List<LuxeMall.Unit> us = LuxeMall.units();
        assertEquals(48, us.size(), "3 floors x 2 sides x 8");
        assertEquals(2, us.stream().filter(u -> u.store().equals("entrance")).count());
        Set<String> spots = new HashSet<>();
        for (LuxeMall.Unit u : us) assertTrue(spots.add(u.floor() + "/" + u.side() + "/" + u.slot()), "two units in one spot");
        // every shop the mall sells from exists, and every store in the catalog has a counter somewhere
        Set<String> withCounters = new HashSet<>();
        for (ShopServer.Counter c : LuxeMall.counters(O)) {
            assertNotNull(Shop.store(c.store()), "counter for unknown store " + c.store());
            withCounters.add(c.store());
            assertTrue(c.min().getX() <= c.max().getX() && c.min().getZ() <= c.max().getZ() && c.min().getY() <= c.max().getY());
        }
        for (Shop.Store s : Shop.STORES) assertTrue(withCounters.contains(s.id()), s.id() + " has nowhere to buy it");
        // counters never overlap (ringing a bell opens one shop)
        List<ShopServer.Counter> cs = LuxeMall.counters(O);
        for (int i = 0; i < cs.size(); i++) for (int j = i + 1; j < cs.size(); j++) {
            var a = cs.get(i);
            var b = cs.get(j);
            boolean overlap = a.min().getX() <= b.max().getX() && b.min().getX() <= a.max().getX() && a.min().getY() <= b.max().getY() && b.min().getY() <= a.max().getY()
                && a.min().getZ() <= b.max().getZ() && b.min().getZ() <= a.max().getZ();
            assertFalse(overlap, "counters " + a.store() + " and " + b.store() + " overlap");
        }
    }

    @Test
    void themesAreValidColours() {
        assertEquals(8, Shop.THEMES.length);
        Set<String> names = new HashSet<>();
        for (String[] t : Shop.THEMES) {
            assertTrue(t[1].matches("[0-9A-Fa-f]{6}"), t[0] + " colour " + t[1]);
            assertTrue(names.add(t[0]));
        }
        assertTrue(names.contains("Rose") && names.contains("Classic"), "the free ones");
    }

    // ---------------------------------------------------------------- traffic lights

    @Test
    void lightsNeverGreenBothWays() {
        var net = new StreetTraffic.Net("test", List.of(), 2.5, 5, 0, true);
        for (int[] at : new int[][]{{0, 0}, {78, 6}, {-311, 904}, {12345, -678}}) {
            var j = new StreetTraffic.Junction(net, at[0], at[1]);
            int greens = 0;
            for (long t = 0; t < StreetTraffic.CYCLE * 2L; t++) {
                int a = StreetTraffic.light(j, t, 0), b = StreetTraffic.light(j, t, 1);
                assertFalse(a > 0 && b > 0, "both ways open at t=" + t);
                if (a == 2) greens++;
            }
            assertEquals(StreetTraffic.GREEN * 2, greens, "green time per two cycles");
        }
    }

    // ---------------------------------------------------------------- what she talks about

    @Test
    void topicsMatch() {
        String[][] cases = {{"wanna go ice skating", "ice_skating"}, {"lets go to the luxe mall", "mall"}, {"i scored a touchdown", "american_football"},
            {"the semi truck is huge", "semi_truck"}, {"i stopped at the stop sign", "traffic"}, {"lets drive the tractor", "tractor"},
            {"i hurt myself", "self_harm"}, {"my phone died", "phone_dead"}, {"i want to shoot hoops", "basketball"},
            {"lets do the world tour", "world_tour"}, {"take me to the eiffel tower", "eiffel"}, {"the taj mahal is beautiful", "wonders"}};
        for (String[] c : cases) assertEquals(c[1], Topics.match(Understand.normalise(c[0])), "\"" + c[0] + "\"");
    }

    @Test
    void safetyTopicsWinOverEverything() {
        // these must never be taken by a fun topic, whatever else is in the sentence
        for (String s : new String[]{"i hurt myself at the skate park", "i want to hurt myself", "i hurt myself at the mall"})
            assertEquals("self_harm", Topics.match(Understand.normalise(s)), s);
    }

    // ---------------------------------------------------------------- the World Tour

    @Test
    void worldTourHasAHundredPhotoSpots() {
        assertTrue(WorldTour.CITIES.size() >= 15, "cities: " + WorldTour.CITIES.size());
        assertTrue(WorldTour.spotCount() >= 100, "photo spots: " + WorldTour.spotCount());
        Set<String> ids = new HashSet<>();
        for (WorldTour.City c : WorldTour.CITIES) {
            assertTrue(ids.add(c.id()), "two cities called " + c.id());
            assertTrue(c.label().contains("Mini "), c.label());
            assertTrue(c.spots().size() >= 3, c.id() + " has only " + c.spots().size() + " spots");
            Set<String> names = new HashSet<>();
            for (WorldTour.Spot s : c.spots()) assertTrue(names.add(s.name()), c.id() + ": two spots called " + s.name());
        }
        // and none clash with a district
        for (Districts.Kind k : Districts.ALL) assertFalse(ids.contains(k.id()), k.id());
    }

    @Test
    void everyPhotoSpotFitsItsCity() {
        for (WorldTour.City c : WorldTour.CITIES) {
            List<WorldTour.Spot> spots = c.spots();
            for (WorldTour.Spot s : spots) {
                String what = c.id() + " / " + s.name();
                // the square, the tripod, the lens and the landmark are all inside the city
                assertTrue(s.x() >= 2 && s.x() <= c.w() - 3 && s.z() >= 2 && s.z() <= c.d() - 3, what + ": the square is off the edge");
                int[] cam = s.camera(WorldTour.CAMERA_DIST);
                assertTrue(cam[0] >= 1 && cam[0] <= c.w() - 2 && cam[1] >= 1 && cam[1] <= c.d() - 2, what + ": the camera is off the edge " + cam[0] + "," + cam[1]);
                assertTrue(s.lx() >= 0 && s.lx() < c.w() && s.lz() >= 0 && s.lz() < c.d(), what + ": the landmark is outside the city");
                // the landmark is behind you, far enough to be in the picture
                assertTrue(Math.hypot(s.x() - s.lx(), s.z() - s.lz()) >= 10, what + ": the landmark is right on top of the spot");
                // the camera really is on the other side from the landmark
                double toCam = Math.hypot(cam[0] - s.lx(), cam[1] - s.lz()), toSpot = Math.hypot(s.x() - s.lx(), s.z() - s.lz());
                assertTrue(toCam > toSpot + WorldTour.CAMERA_DIST - 1, what + ": the camera isn't in front of you");
                // no two spots share ground: squares and tripods at least 4 apart
                for (WorldTour.Spot o : spots) {
                    if (o == s) continue;
                    int[] oc = o.camera(WorldTour.CAMERA_DIST);
                    assertTrue(Math.hypot(s.x() - o.x(), s.z() - o.z()) >= 4, what + " and " + o.name() + " overlap");
                    assertTrue(Math.hypot(cam[0] - oc[0], cam[1] - oc[1]) >= 3, what + " and " + o.name() + ": tripods on top of each other");
                    assertTrue(Math.hypot(cam[0] - o.x(), cam[1] - o.z()) >= 3, what + ": its tripod stands on " + o.name());
                }
            }
        }
    }

    @Test
    void everyCityHasLandmarksToCheck() {
        for (WorldTour.City c : WorldTour.CITIES) {
            var marks = WorldTour.marks(c.id());
            assertTrue(marks.size() >= 2, c.id() + " has " + marks.size() + " landmark marks");
            for (var m : marks) assertTrue(m.x() >= 0 && m.x() < c.w() && m.z() >= 0 && m.z() < c.d() && m.y() >= 0, c.id() + ": " + m.what() + " is outside the city");
        }
    }

    @Test
    void worldTourCitiesNeverOverlap() {
        // with a city: their grid starts past the far-east districts (the sports park ends 1500 past the city's edge)
        int span = 300;
        List<WorldTour.City> all = WorldTour.CITIES;
        for (int i = 0; i < all.size(); i++) {
            WorldTour.City a = all.get(i);
            BlockPos pa = WorldTour.slotFor(0, 0, span, 64, a.id());
            assertTrue(pa.getX() >= span + 1500 + 60, a.id() + " is on top of the sports park");
            for (int j = i + 1; j < all.size(); j++) {
                WorldTour.City b = all.get(j);
                BlockPos pb = WorldTour.slotFor(0, 0, span, 64, b.id());
                boolean clash = pa.getX() < pb.getX() + b.w() + 40 && pb.getX() < pa.getX() + a.w() + 40 && pa.getZ() < pb.getZ() + b.d() + 40 && pb.getZ() < pa.getZ() + a.d() + 40;
                assertFalse(clash, a.id() + " and " + b.id() + " overlap");
            }
        }
    }

    // ---------------------------------------------------------------- the world map's roads

    @Test
    void everyPlaceGetsARoadThatCrossesNothingElse() {
        // a city with places round it like the real slots, and the World Tour's grid to the east
        List<WorldMap.Box> all = new java.util.ArrayList<>();
        all.add(new WorldMap.Box("city", 0, 0, 300, 300));
        all.add(new WorldMap.Box("airport", -50, 350, 350, 502));
        all.add(new WorldMap.Box("vegas", -10, 532, 290, 832));
        all.add(new WorldMap.Box("hills", -10, -260, 290, -40));
        all.add(new WorldMap.Box("newyork", -250, 50, -50, 250));
        all.add(new WorldMap.Box("museum", 340, -78, 404, -30));
        all.add(new WorldMap.Box("industrial", 740, -200, 1120, 120));
        all.add(new WorldMap.Box("sports", 1180, -200, 1800, 150));
        for (int i = 0; i < WorldTour.CITIES.size(); i++) {
            var c = WorldTour.CITIES.get(i);
            BlockPos at = WorldTour.slotFor(0, 0, 300, 64, c.id());
            all.add(new WorldMap.Box(c.id(), at.getX(), at.getZ(), at.getX() + c.w(), at.getZ() + c.d()));
        }
        List<WorldMap.Line> lines = WorldMap.plan(all);
        for (WorldMap.Box b : all) {
            boolean reached = false;
            for (WorldMap.Line l : lines) {
                // a road that starts just inside one of this place's sides
                boolean onSpan = l.alongX() ? l.fixed() > b.z0() && l.fixed() < b.z1() : l.fixed() > b.x0() && l.fixed() < b.x1();
                int start = l.a();
                if (onSpan && (l.alongX() ? (start == b.x0() + 2 || start == b.x1() - 2) : (start == b.z0() + 2 || start == b.z1() - 2))) reached = true;
            }
            assertTrue(reached, b.id() + " has no road out");
        }
        // no road runs through a place it doesn't belong to (a road's first few blocks are inside its own place)
        for (WorldMap.Line l : lines) {
            for (WorldMap.Box b : all) {
                int lo = l.lo() + 4, hi = l.hi() - 4;
                if (hi <= lo) continue;
                boolean inside = l.alongX() ? (l.fixed() > b.z0() && l.fixed() < b.z1() && lo < b.x1() && hi > b.x0())
                    : (l.fixed() > b.x0() && l.fixed() < b.x1() && lo < b.z1() && hi > b.z0());
                assertFalse(inside, "a road " + l + " runs through " + b.id());
            }
        }
    }

    // ---------------------------------------------------------------- the spread-out world and its highways

    /** The places of a spread-out world round a city at (0, 0)-(330, 330) with its airport south of it. */
    static List<WorldMap.Box> spreadPlaces() {
        List<WorldMap.Box> out = new java.util.ArrayList<>();
        for (WorldMap.Box b : allSpreadPlaces()) if (!coastIds().contains(b.id())) out.add(b);
        return out;
    }

    static Set<String> coastIds() {
        Set<String> ids = new HashSet<>();
        for (Districts.Kind k : Districts.COAST) ids.add(k.id());
        return ids;
    }

    /** Every place, the coast's too. */
    static List<WorldMap.Box> allSpreadPlaces() {
        List<WorldMap.Box> out = new java.util.ArrayList<>();
        var at = Highways.spread(165, 165);
        for (Districts.Kind k : Districts.everything()) {
            int[] o = at.get(k.id());
            assertNotNull(o, k.id() + " has no place in the spread-out world");
            out.add(new WorldMap.Box(k.id(), o[0], o[1], o[0] + k.w(), o[1] + k.d()));
        }
        return out;
    }

    /** The places on the coast: the shore places and the island towns. */
    static List<WorldMap.Box> coastPlaces() {
        List<WorldMap.Box> out = new java.util.ArrayList<>();
        for (WorldMap.Box b : allSpreadPlaces()) if (coastIds().contains(b.id())) out.add(b);
        return out;
    }

    /** How far inland a spot is (negative: at sea) in the spread-out world round (165, 165). */
    static double inlandAt(double x, double z) {
        return com.beckytidus.girlfriendmod.city.Coast.inland(x - 165, z - 165);
    }

    /** Points round a box's edge, every {@code step}. */
    static List<double[]> edge(WorldMap.Box b, int step) {
        List<double[]> out = new java.util.ArrayList<>();
        for (int x = b.x0(); x <= b.x1(); x += step) {
            out.add(new double[]{x, b.z0()});
            out.add(new double[]{x, b.z1()});
        }
        for (int z = b.z0(); z <= b.z1(); z += step) {
            out.add(new double[]{b.x0(), z});
            out.add(new double[]{b.x1(), z});
        }
        return out;
    }

    // ---------------------------------------------------------------- the coast

    @Test
    void theCoastlineIsImperfectSmoothAndClearOfEverythingInland() {
        var C = com.beckytidus.girlfriendmod.city.Coast.class;
        double lo = 1e9, hi = -1e9, prev = com.beckytidus.girlfriendmod.city.Coast.radius(0), maxStep = 0;
        int turns = 0;
        double lastD = 0;
        for (int i = 1; i <= 7200; i++) {
            double r = com.beckytidus.girlfriendmod.city.Coast.radius(2 * Math.PI * i / 7200);
            lo = Math.min(lo, r);
            hi = Math.max(hi, r);
            maxStep = Math.max(maxStep, Math.abs(r - prev));
            double d = r - prev;
            if (d * lastD < 0) turns++;
            if (d != 0) lastD = d;
            prev = r;
        }
        // not a circle: big bays and headlands, and coves and points along it
        assertTrue(hi - lo > 700, "the coast is nearly round: it only swings " + (int) (hi - lo));
        assertTrue(turns > 40, "hardly any coves: " + turns);
        // but no cliffs in it (one step round, 7 blocks of shore, moves it less than 12)
        assertTrue(maxStep < 12, "a jump of " + maxStep + " in the coastline");
        // every place inland (the city's neighbours, the districts, the towns, the World Tour) at least 300 from the sea
        for (WorldMap.Box b : railPlaces())
            for (double[] q : edge(b, 20)) assertTrue(inlandAt(q[0], q[1]) >= 300, b.id() + " is only " + (int) inlandAt(q[0], q[1]) + " from the sea");
        // the railway too
        var rail = com.beckytidus.girlfriendmod.city.Railway.plan(railPlaces());
        for (var p : rail.paths()) for (int i = 0; i < p.n; i += 10) assertTrue(inlandAt(p.x[i], p.z[i]) >= 300, "the railway runs " + (int) inlandAt(p.x[i], p.z[i]) + " from the sea at " + (int) p.x[i] + "," + (int) p.z[i]);
        // and the highways: the ones between inland places 300 from the sea, the shore places' own on land the whole way
        Highways.Plan plan = Highways.plan(spreadPlaces(), spreadMetro());
        List<WorldMap.Box> shore = new java.util.ArrayList<>();
        for (WorldMap.Box b : coastPlaces()) if (!Double.isNaN(com.beckytidus.girlfriendmod.city.Coast.shoreAngle(b.id()))) shore.add(b);
        assertEquals(2, shore.size(), "two places on the shore");
        Highways.addShore(plan, spreadPlaces(), spreadMetro(), shore);
        for (Highways.Road r : plan.roads()) {
            boolean spur = r.a().equals("sunsetshores") || r.a().equals("harbor") || r.b().equals("sunsetshores") || r.b().equals("harbor");
            for (Highways.P[] piece : r.pieces()) {
                double len = piece[0].dist(piece[1]);
                for (double t = 0; t <= len; t += 20) {
                    double x = piece[0].x() + (piece[1].x() - piece[0].x()) * t / Math.max(1, len), z = piece[0].z() + (piece[1].z() - piece[0].z()) * t / Math.max(1, len);
                    double s = inlandAt(x, z);
                    assertTrue(spur ? s >= 60 : s >= 300, r.a() + " to " + r.b() + " runs " + (int) s + " from the sea at " + (int) x + "," + (int) z);
                }
            }
        }
    }

    @Test
    void theShorePlacesSitAstrideTheCoastWithTheSeaOnTheirOpenSide() {
        for (WorldMap.Box b : coastPlaces()) {
            double a = com.beckytidus.girlfriendmod.city.Coast.shoreAngle(b.id());
            if (Double.isNaN(a)) continue;
            int w = b.x1() - b.x0(), d = b.z1() - b.z0();
            boolean north = com.beckytidus.girlfriendmod.city.Coast.seaAlongZ(b.id());
            // the north shore's to the north, the harbour's to the west (east and south kept clear for later)
            if (b.id().equals("sunsetshores")) assertTrue(north && Math.sin(a) < -0.9, "Sunset Shores isn't on the north coast");
            else assertTrue(!north && Math.cos(a) < -0.9, b.id() + " isn't on the west coast");
            // the coast it draws is the land's own (its stand-in is the city's middle exactly)
            var sh = com.beckytidus.girlfriendmod.city.Shore.stand(b.id(), b.x0(), b.z0(), w, d);
            assertEquals(165, sh.cx, 0.01, b.id() + "'s coast");
            assertEquals(165, sh.cz, 0.01, b.id() + "'s coast");
            assertTrue(sh.straddles(b.x0(), b.z0(), w, d), b.id() + " isn't on the coast");
            int n = north ? w : d, depth = north ? d : w;
            int[] wl = sh.waterline(b.x0(), b.z0(), n, depth, north);
            // the water starts about two fifths of the way across, all along (never all sea or all land)
            int in = 0;
            for (int v : wl) if (v > depth * 0.15 && v < depth * 0.65) in++;
            assertTrue(in > n * 0.95, b.id() + ": the shore wanders off the place (" + in + " of " + n + ")");
            assertTrue(Math.abs(wl[n / 2] - depth * (1 - com.beckytidus.girlfriendmod.city.Coast.LAND)) < 40, b.id() + ": the shore at the middle is " + wl[n / 2]);
            // and it isn't ruled straight: it wanders a little
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int v : wl) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            assertTrue(hi - lo >= 6, b.id() + ": a dead straight shore");
            // built anywhere else (a world with no city), it brings the same stretch of coast along
            var away = com.beckytidus.girlfriendmod.city.Shore.stand(b.id(), 7000, -9000, w, d);
            assertArrayEquals(wl, away.waterline(7000, -9000, n, depth, north), b.id() + "'s coast built elsewhere");
        }
    }

    @Test
    void theIslandsAreOutAtSeaWithTheirTownsOnDryLand() {
        var isles = com.beckytidus.girlfriendmod.city.Coast.ISLES;
        assertEquals(2, isles.size());
        for (var i : isles) {
            assertTrue(com.beckytidus.girlfriendmod.city.Coast.mainland(i.x(), i.z()) < -1500, i.id() + " is too close to the mainland");
            assertTrue(com.beckytidus.girlfriendmod.city.Coast.inland(i.x(), i.z()) > 300, i.id() + " is hardly an island");
            for (var j : isles) if (j != i) assertTrue(Math.hypot(i.x() - j.x(), i.z() - j.z()) > i.r() + j.r() + 1000, "the islands run together");
        }
        for (WorldMap.Box b : coastPlaces()) {
            if (!com.beckytidus.girlfriendmod.city.Coast.onIsland(b.id())) continue;
            for (double[] q : edge(b, 10)) assertTrue(inlandAt(q[0], q[1]) >= 80, b.id() + " runs down to " + (int) inlandAt(q[0], q[1]) + " from the sea");
        }
        // no road or railway out to them (boats and the travel menu)
        List<WorldMap.Box> all = allSpreadPlaces();
        for (WorldMap.Box b : WorldMap.connected(all)) assertFalse(com.beckytidus.girlfriendmod.city.Coast.onIsland(b.id()), b.id() + " joined by road");
        for (WorldMap.Box b : WorldMap.inland(all)) assertTrue(!coastIds().contains(b.id()), b.id() + " on the railway");
        assertEquals(2, WorldMap.onShore(all).size());
    }

    @Test
    void shipsAnchorOnlyOutAtSeaAndAreTheirRealSizes() {
        var land = new com.beckytidus.girlfriendmod.city.Countryside.Land(List.of(), -61, 0, 0);
        // a stretch of shore that's a place's own: no ship lies in front of it
        land.shore.add(new double[]{-500, -9300, 500, -8000});
        int[] count = new int[com.beckytidus.girlfriendmod.city.Countryside.Ship.KINDS];
        int cell = com.beckytidus.girlfriendmod.city.Countryside.SEA_CELL;
        int band = com.beckytidus.girlfriendmod.city.Countryside.BAND;
        for (int cx = -28; cx <= 28; cx++)
            for (int cz = -28; cz <= 28; cz++) {
                var sh = land.ship(cx * cell + 3, cz * cell + 3);
                if (sh == null) continue;
                count[sh.kind()]++;
                // inside its own sea square (so two never overlap)
                assertTrue(sh.x() >= cx * cell && sh.x() + sh.w() <= (cx + 1) * cell && sh.z() >= cz * cell && sh.z() + sh.d() <= (cz + 1) * cell, "a ship off its square");
                // the size it really is
                int len = Math.max(sh.w(), sh.d()), wid = Math.min(sh.w(), sh.d());
                switch (sh.kind()) {
                    case 1 -> assertTrue(len == 44 && wid == 10, "a yacht " + len + " by " + wid);
                    case 2 -> assertTrue(len == 110 && wid == 20, "a mega yacht " + len + " by " + wid);
                    case 3 -> assertTrue(len == 260 && wid == 40, "a cruise ship " + len + " by " + wid);
                    default -> assertEquals(20, len);
                }
                // all of it out at sea, clear of the shore and its places
                for (int x = sh.x() - 4; x <= sh.x() + sh.w() + 4; x += 4)
                    for (int z = sh.z() - 4; z <= sh.z() + sh.d() + 4; z += 4) {
                        assertTrue(land.coast(x, z) < -60, "a ship " + (int) land.coast(x, z) + " from the shore at " + x + "," + z);
                        assertTrue(land.coast(x, z) > -band, "a ship out past the sea that's built, at " + x + "," + z);
                        assertFalse(land.inShore(x, z), "a ship in front of a shore place");
                    }
                // lying along the coast (its length across the way out)
                double ax = sh.x() + sh.w() / 2.0, az = sh.z() + sh.d() / 2.0, out = Math.atan2(az, ax);
                double along = sh.alongX() ? Math.abs(Math.sin(out)) : Math.abs(Math.cos(out));
                assertTrue(along >= Math.sqrt(0.5) - 1e-9, "a ship pointing out to sea");
            }
        // plenty of each, cruise ships the rarest
        assertTrue(count[0] >= 5 && count[1] >= 5 && count[2] >= 3 && count[3] >= 2, "ships: " + java.util.Arrays.toString(count));
        assertTrue(count[3] <= count[1], "more cruise ships than yachts");
    }

    @Test
    void theWholeLandAndTheSeaRoundItAreBuiltAStretchAtATime() {
        var land = new com.beckytidus.girlfriendmod.city.Countryside.Land(List.of(), -61, 165, 165);
        var chunks = land.chunks();
        Set<Long> seen = new HashSet<>();
        for (int[] c : chunks) assertTrue(seen.add(((long) c[0] << 32) ^ (c[1] & 0xffffffffL)), "a chunk built twice: " + c[0] + "," + c[1]);
        // every bit of land, the beach and the sea out to the band's edge (round the islands too)
        int band = com.beckytidus.girlfriendmod.city.Countryside.BAND;
        for (int x = -11000; x <= 11000; x += 97)
            for (int z = -11000; z <= 11000; z += 89) {
                double s = com.beckytidus.girlfriendmod.city.Coast.inland(x - 165, z - 165);
                if (s < -band + 20) continue;
                long k = ((long) Math.floorDiv(x, 16) << 32) ^ (Math.floorDiv(z, 16) & 0xffffffffL);
                assertTrue(seen.contains(k), "not built at " + x + "," + z + " (" + (int) s + " from the shore)");
            }
        // and nothing further out
        for (int[] c : chunks) assertTrue(com.beckytidus.girlfriendmod.city.Coast.inland(c[0] * 16 + 8 - 165, c[1] * 16 + 8 - 165) > -band - 13, "built far out at sea");
        // each stretch all in one place (a band of regions, not spread round the map)
        int st = com.beckytidus.girlfriendmod.city.Countryside.STRETCH;
        for (int i = 0; i < chunks.size(); i += st) {
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int j = i; j < Math.min(chunks.size(), i + st); j++) {
                lo = Math.min(lo, chunks.get(j)[1]);
                hi = Math.max(hi, chunks.get(j)[1]);
            }
            assertTrue(hi - lo < 64, "a stretch spread over " + (hi - lo) + " chunks");
        }
        // the same every time
        var again = new com.beckytidus.girlfriendmod.city.Countryside.Land(List.of(), -61, 165, 165).chunks();
        assertEquals(chunks.size(), again.size());
        for (int i = 0; i < chunks.size(); i += 101) assertArrayEquals(chunks.get(i), again.get(i));
    }

    @Test
    void theRoadsideDetailsLineTheHighwaysAndNeverLandOnAnything() {
        Highways.Plan plan = Highways.plan(spreadPlaces(), spreadMetro());
        List<WorldMap.Box> shore = new java.util.ArrayList<>();
        for (WorldMap.Box b : coastPlaces()) if (!Double.isNaN(com.beckytidus.girlfriendmod.city.Coast.shoreAngle(b.id()))) shore.add(b);
        Highways.addShore(plan, spreadPlaces(), spreadMetro(), shore);
        List<WorldMap.Box> places = new java.util.ArrayList<>(railPlaces());
        places.addAll(coastPlaces());
        var rail = com.beckytidus.girlfriendmod.city.Railway.plan(railPlaces()).paths();
        var ds = com.beckytidus.girlfriendmod.city.Roadside.plan(plan, places, rail, 165, 165);
        int[] n = new int[com.beckytidus.girlfriendmod.city.Roadside.KINDS.length];
        for (var d : ds) n[d.kind()]++;
        String counts = com.beckytidus.girlfriendmod.city.Roadside.summary(ds);
        assertTrue(n[0] >= 2000 && n[1] >= 20 && n[2] >= 5 && n[3] >= 5 && n[4] >= 3, "roadside: " + counts);
        // the small things all round: bus stops, picnic spots, power poles (wired up), homesteads, hay fields, campsites,
        // chapels, old wrecks and wind turbines
        assertTrue(n[5] >= 15 && n[6] >= 10 && n[7] >= 800 && n[8] >= 8 && n[9] >= 5 && n[10] >= 3 && n[11] >= 2 && n[12] >= 6 && n[13] >= 2, "the smaller things: " + counts);
        int wired = 0;
        for (var d : ds) if (d.kind() == com.beckytidus.girlfriendmod.city.Roadside.POWER && !Double.isNaN(d.ax())) {
            wired++;
            assertTrue(Math.hypot(d.ax() - d.x() - 1, d.az() - d.z() - 1) <= com.beckytidus.girlfriendmod.city.Roadside.POLE_EVERY + 2, "a wire longer than the gap between poles");
        }
        assertTrue(wired >= n[7] * 7 / 10, "most poles are wired to the one before: " + wired + " of " + n[7]);
        for (int i = 0; i < ds.size(); i++) {
            var d = ds.get(i);
            int pad = d.kind() == 0 ? 10 : 18;
            for (WorldMap.Box p : places) assertFalse(p.hits(d.x(), d.z(), d.x() + d.w(), d.z() + d.d(), pad), KIND(d) + " in " + p.id() + " at " + d.x() + "," + d.z());
            WorldMap.Box b = new WorldMap.Box("d", d.x(), d.z(), d.x() + d.w(), d.z() + d.d());
            for (Highways.Road r : plan.roads())
                for (Highways.P[] piece : r.pieces()) {
                    double gap = com.beckytidus.girlfriendmod.city.Roadside.pointBoxForTests(piece[0], piece[1], b);
                    assertTrue(gap >= Highways.W / 2.0 + 3, KIND(d) + " on a highway at " + d.x() + "," + d.z());
                }
            for (var p : rail)
                for (int k = 0; k < p.n; k += 3) {
                    if (Math.abs(p.x[k] - d.x()) > 200 || Math.abs(p.z[k] - d.z()) > 200) continue;
                    double dx = Math.max(Math.max(d.x() - p.x[k], 0), p.x[k] - (d.x() + d.w())), dz = Math.max(Math.max(d.z() - p.z[k], 0), p.z[k] - (d.z() + d.d()));
                    assertTrue(Math.hypot(dx, dz) >= 9, KIND(d) + " under the railway at " + d.x() + "," + d.z());
                }
            assertTrue(inlandAt(d.x() + d.w() / 2.0, d.z() + d.d() / 2.0) >= 80, KIND(d) + " on the beach");
            if (d.kind() != 0) for (int j = i + 1; j < ds.size(); j++) {
                var o = ds.get(j);
                assertFalse(o.hits(d.x(), d.z(), d.x() + d.w(), d.z() + d.d(), 2), KIND(d) + " and " + KIND(o) + " on top of each other at " + d.x() + "," + d.z());
            }
        }
        // the same every time
        var again = com.beckytidus.girlfriendmod.city.Roadside.plan(plan, places, rail, 165, 165);
        assertEquals(ds, again);
    }

    private static String KIND(com.beckytidus.girlfriendmod.city.Roadside.Detail d) {
        return com.beckytidus.girlfriendmod.city.Roadside.KINDS[d.kind()];
    }

    @Test
    void theSeaLiesBeyondTheCoastWithABeachBetween() {
        var land = new com.beckytidus.girlfriendmod.city.Countryside.Land(List.of(), -61, 0, 0);
        int SEA = com.beckytidus.girlfriendmod.city.Countryside.SEA, BEACH = com.beckytidus.girlfriendmod.city.Countryside.BEACH;
        for (int deg = 0; deg < 360; deg += 7) {
            double a = Math.toRadians(deg), r = com.beckytidus.girlfriendmod.city.Coast.radius(a);
            int[] sea = {(int) Math.round(Math.cos(a) * (r + 90)), (int) Math.round(Math.sin(a) * (r + 90))};
            int[] deep = {(int) Math.round(Math.cos(a) * (r + 300)), (int) Math.round(Math.sin(a) * (r + 300))};
            int[] beach = {(int) Math.round(Math.cos(a) * (r - 15)), (int) Math.round(Math.sin(a) * (r - 15))};
            int[] in = {(int) Math.round(Math.cos(a) * (r - 250)), (int) Math.round(Math.sin(a) * (r - 250))};
            if (com.beckytidus.girlfriendmod.city.Coast.island(sea[0], sea[1]) > -200 || com.beckytidus.girlfriendmod.city.Coast.island(deep[0], deep[1]) > -200) continue;
            int hs = land.height(sea[0], sea[1]), hd = land.height(deep[0], deep[1]), hb = land.height(beach[0], beach[1]), hi = land.height(in[0], in[1]);
            assertTrue(hs < 0 && land.zone(sea[0], sea[1], hs) == SEA, "no sea at " + deg + "°");
            assertEquals(-3, hd, "the open sea's depth at " + deg + "°");
            assertEquals(0, hb, "the beach isn't flat at " + deg + "°");
            assertEquals(BEACH, land.zone(beach[0], beach[1], hb), "no beach at " + deg + "°");
            assertTrue(hi >= 0 && land.zone(in[0], in[1], hi) != SEA && land.zone(in[0], in[1], hi) != BEACH, "inland is sea at " + deg + "°");
        }
        for (var i : com.beckytidus.girlfriendmod.city.Coast.ISLES) {
            int h = land.height((int) i.x(), (int) i.z());
            assertTrue(h >= 0 && land.zone((int) i.x(), (int) i.z(), h) != SEA, i.id() + " drawn as sea");
        }
    }

    static WorldMap.Box spreadMetro() {
        return WorldMap.ring(List.of(new WorldMap.Box("city", -320, -320, 650, 650), new WorldMap.Box("airport", -35, 700, 365, 852),
            new WorldMap.Box("beach", 690, 125, 970, 325), new WorldMap.Box("club", 760, 500, 840, 564), new WorldMap.Box("garage", 700, -200, 780, -140)));
    }

    @Test
    void theSpreadOutWorldKeepsEverythingFarApart() {
        List<WorldMap.Box> all = allSpreadPlaces();
        WorldMap.Box metro = spreadMetro();
        for (int i = 0; i < all.size(); i++) {
            WorldMap.Box a = all.get(i);
            double d = Math.hypot((a.x0() + a.x1()) / 2.0 - 165, (a.z0() + a.z1()) / 2.0 - 165);
            assertTrue(d > Highways.METRO_R + 200, a.id() + " is only " + (int) d + " from the city's middle");
            assertFalse(metro.hits(a.x0(), a.z0(), a.x1(), a.z1(), 400), a.id() + " is on top of the city");
            for (int j = i + 1; j < all.size(); j++) {
                WorldMap.Box b = all.get(j);
                assertFalse(a.hits(b.x0(), b.z0(), b.x1(), b.z1(), 150), a.id() + " and " + b.id() + " are less than 150 apart");
            }
        }
        // way out: the far World Tour cities are thousands of blocks from the city
        double far = 0;
        for (WorldMap.Box a : all) far = Math.max(far, Math.hypot((a.x0() + a.x1()) / 2.0 - 165, (a.z0() + a.z1()) / 2.0 - 165));
        assertTrue(far > 5500, "the furthest place is only " + (int) far + " out");
    }

    @Test
    void highwaysJoinEverythingAndBridgeEveryCrossing() {
        List<WorldMap.Box> all = spreadPlaces();
        WorldMap.Box metro = spreadMetro();
        Highways.Plan plan = Highways.plan(all, metro);
        assertTrue(plan.unreached().isEmpty(), "no highway to " + plan.unreached());
        assertEquals(all.size() + 1, plan.nodes().size());
        // a real network: more than a tree, with loops (the beltway, the rings) and at least one bridge
        assertTrue(plan.roads().size() >= plan.nodes().size() + 10, "only " + plan.roads().size() + " highways");
        assertTrue(plan.roads().stream().filter(Highways.Road::extra).count() >= 10, "hardly any extra links");
        assertTrue(plan.crossings().size() >= 1, "no bridges anywhere");
        assertTrue(plan.length() > 60000, "only " + (int) plan.length() + " blocks of highway");
        java.util.Map<String, Integer> degree = new java.util.HashMap<>();
        for (Highways.Road r : plan.roads()) {
            degree.merge(r.a(), 1, Integer::sum);
            degree.merge(r.b(), 1, Integer::sum);
        }
        // woven together: every place has at least two highways (no dead ends on the map)
        for (String id : plan.nodes()) assertTrue(degree.getOrDefault(id, 0) >= Highways.MIN_LINKS, id + " only has " + degree.getOrDefault(id, 0) + " highway(s)");
        assertTrue(degree.get("city") >= 4, "the city only has " + degree.get("city") + " highways out");
        List<WorldMap.Box> nodes = new java.util.ArrayList<>(all);
        nodes.add(metro);
        for (int i = 0; i < plan.roads().size(); i++) {
            Highways.Road r = plan.roads().get(i);
            double len = r.length();
            // it keeps off every place but its own two
            for (WorldMap.Box b : nodes) {
                if (b.id().equals(r.a()) || b.id().equals(r.b())) continue;
                for (double s = 0; s <= len; s += 5) {
                    Highways.P p = r.at(s);
                    assertFalse(b.hits((int) Math.floor(p.x()), (int) Math.floor(p.z()), (int) Math.floor(p.x()) + 1, (int) Math.floor(p.z()) + 1, Highways.W / 2 + 20),
                        r.a() + "-" + r.b() + " runs through " + b.id());
                }
            }
            // flat at the ends, gentle ramps, never higher than a bridge
            for (double s = 0; s <= len; s += 1) {
                double h = r.height(s);
                assertTrue(h >= 0 && h <= Highways.UP + 1e-9, "height " + h);
                if (s < Highways.END_FLAT + 1 || s > len - Highways.END_FLAT - 1) assertEquals(0.0, h, 1e-9, r.a() + "-" + r.b() + " isn't flat at its end");
                assertTrue(Math.abs(r.height(s + 1) - h) <= 0.15, r.a() + "-" + r.b() + " is too steep at " + s);
            }
            // its slip roads start at its places' doors
            assertTrue(r.inA().dist(r.outA()) >= Highways.OUT - 1 && r.inA().dist(r.outA()) <= Highways.OUT + 3, "slip road length");
            for (int j = i + 1; j < plan.roads().size(); j++) {
                Highways.Road o = plan.roads().get(j);
                boolean shares = o.a().equals(r.a()) || o.a().equals(r.b()) || o.b().equals(r.a()) || o.b().equals(r.b());
                // every crossing of the main runs is a bridge: the later one up, the earlier one down on the ground
                double[] hit = crossing(r.outA(), r.outB(), o.outA(), o.outB());
                // (two from the same place that cross right by its door just meet there)
                if (hit != null && shares) {
                    Highways.P at = r.at(hit[0] * len);
                    for (Highways.P end : new Highways.P[]{r.outA(), r.outB()})
                        if (at.dist(end) < 150 && (end.dist(o.outA()) < 1 || end.dist(o.outB()) < 1)) hit = null;
                }
                if (hit != null) {
                    int ii = i, jj = j;
                    assertTrue(plan.crossings().stream().anyMatch(c -> c.upper() == jj && c.lower() == ii), r.a() + "-" + r.b() + " and " + o.a() + "-" + o.b() + " cross with no bridge");
                    assertEquals(Highways.UP, o.height(hit[1] * o.length()), 1e-9, "the bridge isn't up where it crosses");
                    for (double t = -Highways.W; t <= Highways.W; t += 1) assertEquals(0.0, r.height(hit[0] * len + t), 1e-9, "the road under the bridge isn't on the ground");
                }
                // slip roads cross nothing (but roads from the same door meet there)
                if (shares) continue;
                Highways.P[][] pr = r.pieces(), po = o.pieces();
                for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) {
                    if (x == 1 && y == 1) continue;
                    assertNull(crossing(pr[x][0], pr[x][1], po[y][0], po[y][1]), "a slip road of " + r.a() + "-" + r.b() + " crosses " + o.a() + "-" + o.b());
                }
            }
        }
    }

    static double[] crossing(Highways.P a0, Highways.P a1, Highways.P b0, Highways.P b1) {
        double rx = a1.x() - a0.x(), rz = a1.z() - a0.z(), sx = b1.x() - b0.x(), sz = b1.z() - b0.z();
        double den = rx * sz - rz * sx;
        if (Math.abs(den) < 1e-9) return null;
        double qx = b0.x() - a0.x(), qz = b0.z() - a0.z();
        double t = (qx * sz - qz * sx) / den, u = (qx * rz - qz * rx) / den;
        return t <= 0 || t >= 1 || u <= 0 || u >= 1 ? null : new double[]{t, u};
    }

    @Test
    void highwaySignsSpellThePlace() {
        assertEquals("MINI PARIS", Highways.signName("🗼 Mini Paris"));
        assertEquals("MINI GREECE", Highways.signName("🇬🇷 Mini Greece"));
        assertEquals("CITY CENTRE", Highways.signName("City centre"));
    }

    // ---------------------------------------------------------------- the flowing skirt

    @Test
    void aFlowingSkirtHangsTwirlsSettlesAndBlowsInTheWind() {
        var m = new com.beckytidus.girlfriendmod.anim.SkirtMotion();
        float full = 1.5f, t = 0;
        m.settle(full);
        for (int i = 0; i < 200; i++) m.step(full, 0, 0, 0, 0, t++, 1);
        assertTrue(m.max() < 0.3f && m.min() > 0.02f, "at rest it hangs as a soft A-line: " + m.min() + ".." + m.max());
        // a twirl (as fast as her spin emote): out all round, never past the cap
        float most = 0;
        for (int i = 0; i < 14; i++) {
            m.step(full, 25.7f, 0, 0, 0, t++, 1);
            most = Math.max(most, m.min());
        }
        assertTrue(most > 0.8f, "a twirl flares it out all round: " + most);
        assertTrue(m.max() <= com.beckytidus.girlfriendmod.anim.SkirtMotion.MAX_FLARE + 1e-6f, "it never flips up");
        assertTrue(Math.abs(m.twist) > 10, "it lags behind as she turns");
        for (int i = 0; i < 80; i++) m.step(full, 0, 0, 0, 0, t++, 1);
        assertTrue(m.max() < 0.3f, "it settles when she stops: " + m.max());
        // the wind from her right: blown out on her left (spoke 4), pressed in on her right (spoke 12)
        for (int i = 0; i < 80; i++) m.step(full, 0, 0.9f, 0, 0, t++, 1);
        assertTrue(m.flare[4] - m.flare[12] > 0.3f, "the wind blows it out on one side: " + m.flare[4] + " vs " + m.flare[12]);
        assertTrue(m.flare[4] < 0.9f, "a wind alone doesn't lift it like a twirl: " + m.flare[4]);
        // walking forward through still air: it trails behind, the front pressed to her legs
        for (int i = 0; i < 80; i++) m.step(full, 0, 0, -0.25f, 0, t++, 1);
        assertTrue(m.flare[8] > m.flare[0] + 0.1f, "walking, it trails behind her");
        // big or uneven time steps never blow it up
        for (int i = 0; i < 50; i++) m.step(full, (i % 2) * 60f, 3f, -3f, 2f, t += 6, 6);
        for (float f : m.flare) assertTrue(!Float.isNaN(f) && f >= -0.05f && f <= com.beckytidus.girlfriendmod.anim.SkirtMotion.MAX_FLARE + 1e-6f, "flare " + f);
    }

    @Test
    void theTwirlSkirtFlowsAndIsOnTheSpecialTab() {
        var j = com.google.gson.JsonParser.parseString("{\"name\":\"Twirl Skirt\",\"slot\":\"bottom\",\"texture\":\"twirl_skirt\",\"category\":\"Special/Special Clothing\",\"flow\":1.5}").getAsJsonObject();
        var d = com.beckytidus.girlfriendmod.content.ClothingDef.parse("twirl_skirt", j);
        assertEquals(1.5f, d.flow, 1e-6);
        assertEquals("Special", d.group());
        assertTrue(com.beckytidus.girlfriendmod.content.ClothingDef.GROUPS.contains("Special"));
        // only skirts and dresses can flow
        var shoe = com.google.gson.JsonParser.parseString("{\"name\":\"x\",\"slot\":\"shoes\",\"flow\":1}").getAsJsonObject();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> com.beckytidus.girlfriendmod.content.ClothingDef.parse("x", shoe));
    }

    // ---------------------------------------------------------------- Flutter Val (the handheld's game)

    @Test
    void flutterValCanBeWonLostAndPlayedAgain() {
        for (long seed = 0; seed < 12; seed++) {
            for (double fps : new double[]{30, 60, 144}) {
                var g = new com.beckytidus.girlfriendmod.game.FlutterGame(seed);
                g.flap();
                for (double t = 0; t < 60 && g.state == com.beckytidus.girlfriendmod.game.FlutterGame.State.PLAYING; t += 1 / fps) {
                    g.autopilot();
                    g.step(1 / fps);
                }
                assertEquals(com.beckytidus.girlfriendmod.game.FlutterGame.State.PLAYING, g.state, "a careful player gets through every gap (seed " + seed + ", " + fps + " fps)");
                assertTrue(g.score >= 30, "a minute's play scores: " + g.score);
                assertEquals(g.score, g.best);
            }
        }
        // no fluttering: she falls and it's over within a couple of seconds
        var g = new com.beckytidus.girlfriendmod.game.FlutterGame(3);
        g.flap();
        double t = 0;
        for (; t < 5 && g.state == com.beckytidus.girlfriendmod.game.FlutterGame.State.PLAYING; t += 1 / 60.0) g.step(1 / 60.0);
        assertEquals(com.beckytidus.girlfriendmod.game.FlutterGame.State.OVER, g.state);
        assertTrue(t < 2.5, "fell in " + t + "s");
        // a tap right away doesn't skip the game-over screen; a moment later it plays again from 0
        g.flap();
        assertEquals(com.beckytidus.girlfriendmod.game.FlutterGame.State.OVER, g.state);
        for (int i = 0; i < 4; i++) g.step(0.25);
        g.flap();
        assertEquals(com.beckytidus.girlfriendmod.game.FlutterGame.State.PLAYING, g.state);
        assertEquals(0, g.score);
        // a pillar ends it: straight into one at the gap's height wrong
        var h = new com.beckytidus.girlfriendmod.game.FlutterGame(5);
        h.flap();
        h.pillars.get(0).x = com.beckytidus.girlfriendmod.game.FlutterGame.VAL_X;
        h.y = h.pillars.get(0).gapY - 10;
        h.vy = 0;
        h.step(1 / 60.0);
        assertEquals(com.beckytidus.girlfriendmod.game.FlutterGame.State.OVER, h.state);
    }

    // ---------------------------------------------------------------- rides: the limo (and every scene's animations)

    private static com.google.gson.JsonObject json(String path) throws java.io.IOException {
        return com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(path))).getAsJsonObject();
    }

    @Test
    void everySceneUsesAnimationsAndActionsThatExist() throws Exception {
        String base = "src/main/resources/girlfriend-mod-content/";
        Set<String> anims = new HashSet<>();
        for (var e : json(base + "animations/index.json").getAsJsonArray("files")) {
            anims.add(e.getAsString());
            assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of(base + "animations/" + e.getAsString() + ".json")), "animation file for " + e.getAsString());
        }
        String actionsSrc = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/beckytidus/girlfriendmod/interaction/SceneActions.java"));
        for (var e : json(base + "interactions/index.json").getAsJsonArray("files")) {
            var j = json(base + "interactions/" + e.getAsString() + ".json");
            for (var stEl : j.getAsJsonArray("stages")) {
                var st = stEl.getAsJsonObject();
                for (String k : new String[]{"girlfriend_animation", "player_animation", "love_animation_girlfriend", "love_animation_player"})
                    if (st.has(k)) assertTrue(anims.contains(st.get(k).getAsString()), e.getAsString() + " / " + st.get("id") + ": no animation " + st.get(k));
                if (st.has("events")) for (var evEl : st.getAsJsonArray("events")) {
                    var ev = evEl.getAsJsonObject();
                    if (ev.has("action") && ev.get("action").getAsString().startsWith("nails:")) {
                        // "nails:<colour>": a colour she has (FigureShapes.NAILS), or "surprise"
                        String c = ev.get("action").getAsString().substring(6).replace('_', ' ');
                        assertTrue(c.equals("surprise") || java.util.Arrays.stream(com.beckytidus.girlfriendmod.content.FigureShapes.NAILS).skip(1).anyMatch(c::equalsIgnoreCase),
                            e.getAsString() + ": no such nail colour " + ev.get("action"));
                    } else if (ev.has("action")) assertTrue(actionsSrc.contains("\"" + ev.get("action").getAsString() + "\""), e.getAsString() + ": unknown action " + ev.get("action"));
                }
            }
        }
    }

    @Test
    void theLimoNightIsAWholeEvening() throws Exception {
        var j = json("src/main/resources/girlfriend-mod-content/interactions/limo_night.json");
        assertEquals("limo", j.get("needs_ride").getAsString());
        assertTrue(j.get("in_place").getAsBoolean());
        assertFalse(j.get("move_player").getAsBoolean());
        java.util.Map<String, com.google.gson.JsonObject> stages = new java.util.LinkedHashMap<>();
        for (var el : j.getAsJsonArray("stages")) stages.put(el.getAsJsonObject().get("id").getAsString(), el.getAsJsonObject());
        // every stage can be reached from the first, and every stage can get to the end
        Set<String> seen = new HashSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(List.of("pour"));
        while (!todo.isEmpty()) {
            String id = todo.poll();
            if (!seen.add(id)) continue;
            for (var c : stages.get(id).getAsJsonArray("choices")) {
                String n = c.getAsJsonObject().get("next").getAsString();
                if (!n.equals("end")) {
                    assertTrue(stages.containsKey(n), id + " -> unknown " + n);
                    todo.add(n);
                }
            }
        }
        assertEquals(stages.keySet(), seen, "every part of the night can be reached");
        // the things he asked for: drinking (pop, toast, tipsy), a real conversation, getting closer, a kiss
        String all = j.toString();
        for (String a : new String[]{"\"champagne\"", "\"cheers\"", "\"tipsy\"", "\"hic\"", "\"sit_beside\"", "\"sunroof_open\"", "\"sunroof_close\""}) assertTrue(all.contains(a), a);
        assertTrue(stages.get("talk").getAsJsonArray("choices").size() >= 5, "plenty to talk about");
        assertTrue(stages.containsKey("kiss") && stages.containsKey("tipsy") && stages.containsKey("rough"));
        // she's beside you before the kiss (the kiss animation is the side-by-side one, her on your right)
        assertEquals("makeout_seat_r_gf", stages.get("kiss").get("girlfriend_animation").getAsString());
        assertTrue(stages.get("beside").toString().contains("sit_beside"));
    }

    @Test
    void theLimoCabinFitsAroundItsSeatsAndOpensForTheCamera() {
        var c = com.beckytidus.girlfriendmod.ride.Cabin.limo();
        float y = com.beckytidus.girlfriendmod.ride.Cabin.LIMO_SEAT_Y;
        // everyone sits inside, heads under the ceiling (a seated head is about 1.25 above the seat)
        for (float[] seat : new float[][]{{com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_X, com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_Z},
            {com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HER_X, com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HER_Z}, {com.beckytidus.girlfriendmod.ride.Cabin.LIMO_BESIDE_X, com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_Z}}) {
            assertTrue(c.inside(seat[0], y + 1.0, seat[1]), "seat inside the cabin");
            assertTrue(y + 1.25 < 1.77, "head room");
            // nothing solid where a seated body goes (from the seat up to the head), apart from the seat itself
            for (var p : c.parts)
                if (p.mode() != com.beckytidus.girlfriendmod.ride.Cabin.MOOD && p.mode() != com.beckytidus.girlfriendmod.ride.Cabin.STAR)
                    assertFalse(seat[0] > p.x0() && seat[0] < p.x1() && seat[1] > p.z0() && seat[1] < p.z1() && y + 0.3 > p.y0() && y + 0.3 < p.y1(),
                        "a part cuts through someone sitting at " + seat[0] + "," + seat[1] + ": " + p);
        }
        // across from you, facing you, a couple of blocks apart (a conversation, not a shout)
        double gap = com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HER_Z - com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_Z;
        assertTrue(gap > 2.2 && gap < 3.4, "gap " + gap);
        // the camera: inside sees everything; behind and above opens the back and the roof
        assertEquals(0, c.hidden(0, 1.4, -1));
        int behind = c.hidden(0, 2.4, -7);
        assertTrue((behind & (1 << com.beckytidus.girlfriendmod.ride.Cabin.BACK)) != 0 && (behind & (1 << com.beckytidus.girlfriendmod.ride.Cabin.ROOF)) != 0);
        assertEquals(0, behind & (1 << com.beckytidus.girlfriendmod.ride.Cabin.FRONT));
        int side = c.hidden(5, 1.2, 0);
        assertTrue((side & (1 << com.beckytidus.girlfriendmod.ride.Cabin.LEFT)) != 0 && (side & (1 << com.beckytidus.girlfriendmod.ride.Cabin.RIGHT)) == 0);
        // the sunroof panel goes when it's open, the roof round it stays
        var sun = c.parts.stream().filter(p -> p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.SUNROOF).findFirst().orElseThrow();
        assertTrue(com.beckytidus.girlfriendmod.ride.Cabin.shown(sun, 0, false));
        assertFalse(com.beckytidus.girlfriendmod.ride.Cabin.shown(sun, 0, true));
        assertTrue(c.parts.stream().filter(p -> p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.STAR).count() >= 30, "a starry ceiling");
        // mood lights drift through several colours, not always pink
        Set<Integer> colours = new HashSet<>();
        for (int t = 0; t < 450; t += 30) colours.add(com.beckytidus.girlfriendmod.ride.Cabin.moodColor(t, 0));
        assertTrue(colours.size() >= 8);
        assertTrue(colours.stream().anyMatch(col -> (col & 0xFF) > ((col >> 16) & 0xFF) + 60), "some blue");
    }

    @Test
    void theJetNightIsAWholeEveningToo() throws Exception {
        var j = json("src/main/resources/girlfriend-mod-content/interactions/jet_night.json");
        assertEquals("jet", j.get("needs_ride").getAsString());
        java.util.Map<String, com.google.gson.JsonObject> stages = new java.util.LinkedHashMap<>();
        for (var el : j.getAsJsonArray("stages")) stages.put(el.getAsJsonObject().get("id").getAsString(), el.getAsJsonObject());
        Set<String> seen = new HashSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(List.of("pour"));
        boolean ends = false;
        while (!todo.isEmpty()) {
            String id = todo.poll();
            if (!seen.add(id)) continue;
            for (var c : stages.get(id).getAsJsonArray("choices")) {
                String n = c.getAsJsonObject().get("next").getAsString();
                if (n.equals("end")) ends = true;
                else {
                    assertTrue(stages.containsKey(n), id + " -> unknown " + n);
                    todo.add(n);
                }
            }
        }
        assertTrue(ends);
        assertEquals(stages.keySet(), seen);
        String all = j.toString();
        for (String a : new String[]{"\"champagne\"", "\"cheers\"", "\"tipsy\"", "\"hic\"", "\"sit_beside\""}) assertTrue(all.contains(a), a);
        assertTrue(stages.get("talk").getAsJsonArray("choices").size() >= 5);
        assertFalse(all.toLowerCase(java.util.Locale.ROOT).contains("mile high"), "kept PG");
    }

    @Test
    void theJetLoungeFitsItsSeats() {
        var c = com.beckytidus.girlfriendmod.ride.Cabin.jet();
        float y = com.beckytidus.girlfriendmod.ride.Cabin.JET_SEAT_Y;
        for (float[] seat : new float[][]{{com.beckytidus.girlfriendmod.ride.Cabin.JET_YOU_X, com.beckytidus.girlfriendmod.ride.Cabin.JET_YOU_Z},
            {com.beckytidus.girlfriendmod.ride.Cabin.JET_HER_X, com.beckytidus.girlfriendmod.ride.Cabin.JET_HER_Z}, {com.beckytidus.girlfriendmod.ride.Cabin.JET_BESIDE_X, com.beckytidus.girlfriendmod.ride.Cabin.JET_YOU_Z}}) {
            assertTrue(c.inside(seat[0], y + 1.0, seat[1]), "seat inside");
            assertTrue(y + 1.25 < com.beckytidus.girlfriendmod.ride.Cabin.JET_CEIL - 0.3, "head room");
            boolean onSeat = false;
            for (var p : c.parts) {
                if (p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.MOOD || p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.STAR) continue;
                boolean over = seat[0] > p.x0() && seat[0] < p.x1() && seat[1] > p.z0() && seat[1] < p.z1();
                assertFalse(over && y + 0.3 > p.y0() && y + 0.3 < p.y1(), "a part cuts through someone sitting at " + seat[0] + "," + seat[1] + ": " + p);
                if (over && Math.abs(p.y1() - y) < 0.06) onSeat = true;
            }
            assertTrue(onSeat, "there's a cushion under the seat at " + seat[0] + "," + seat[1]);
        }
        // the windows: glass in both walls, at a seated person's eye height
        long glass = c.parts.stream().filter(p -> p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.GLASS && (p.wall() == com.beckytidus.girlfriendmod.ride.Cabin.LEFT || p.wall() == com.beckytidus.girlfriendmod.ride.Cabin.RIGHT)
            && p.y0() < y + 1.0 && p.y1() > y + 1.0).count();
        assertTrue(glass >= 2, "windows to look out of");
    }

    // ---------------------------------------------------------------- the railway

    /** The world map's places round its big city (about a thousand blocks across, centred on 165, 165) and its neighbours. */
    static List<WorldMap.Box> railPlaces() {
        List<WorldMap.Box> all = new java.util.ArrayList<>(spreadPlaces());
        all.add(new WorldMap.Box("city", -320, -320, 650, 650));
        all.add(new WorldMap.Box("airport", -35, 700, 365, 852));
        all.add(new WorldMap.Box("beach", 690, 125, 970, 325));
        all.add(new WorldMap.Box("club", 760, 500, 840, 564));
        all.add(new WorldMap.Box("garage", 700, -200, 780, -140));
        return all;
    }

    @Test
    void everyInteractionsStagesCanBeReachedAndEveryWayOnIsReal() throws Exception {
        // the game's own rules (InteractionSession / resolveNext): a choice or a stage's "next" with no name goes on to
        // the next stage in the list (or ends after the last); a stage with choices waits, unless it has a choice
        // timeout; "end" and "stop" finish it; a name that isn't a stage would quietly end the scene
        var noEnd = java.util.Set.of("blackjack_beside", "blackjack_hand", "blackjack_lap"); // (you end those by getting up from the table)
        var problems = new java.util.ArrayList<String>();
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions"))) {
            for (var f : files.sorted().toList()) {
                String n = f.getFileName().toString().replace(".json", "");
                if (n.equals("index")) continue;
                var stages = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject().getAsJsonArray("stages");
                var ids = new java.util.ArrayList<String>();
                for (var st : stages) ids.add(st.getAsJsonObject().get("id").getAsString());
                java.util.function.BiFunction<Integer, com.google.gson.JsonElement, String> res = (i, nx) ->
                    nx == null || nx.isJsonNull() ? (i + 1 < ids.size() ? ids.get(i + 1) : "end") : nx.getAsString();
                java.util.function.IntFunction<java.util.List<String>> nexts = i -> {
                    var st = stages.get(i).getAsJsonObject();
                    var out = new java.util.ArrayList<String>();
                    if (st.has("choices") && st.getAsJsonArray("choices").size() > 0) {
                        for (var c : st.getAsJsonArray("choices")) out.add(res.apply(i, c.getAsJsonObject().get("next")));
                        if (st.has("choice_timeout") && st.get("choice_timeout").getAsInt() > 0) out.add(res.apply(i, st.get("timeout_next")));
                    } else out.add(res.apply(i, st.get("next")));
                    return out;
                };
                var seen = new java.util.HashSet<Integer>();
                var todo = new java.util.ArrayDeque<Integer>(java.util.List.of(0));
                boolean ends = false;
                while (!todo.isEmpty()) {
                    int i = todo.poll();
                    if (!seen.add(i)) continue;
                    for (String x : nexts.apply(i)) {
                        if (x.equals("end") || x.equals("stop")) ends = true;
                        else if (ids.contains(x)) todo.add(ids.indexOf(x));
                        else problems.add(n + ": " + ids.get(i) + " goes on to \"" + x + "\", which isn't a stage");
                    }
                }
                for (int i = 0; i < ids.size(); i++) if (!seen.contains(i)) problems.add(n + ": " + ids.get(i) + " can never be reached");
                if (!ends && !noEnd.contains(n)) problems.add(n + ": never ends");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void everyPoseForMePoseTakesAPictureAndEveryPoseCanBeReached() throws Exception {
        var j = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions/pose_for_me.json"))).getAsJsonObject();
        var ids = new java.util.LinkedHashMap<String, com.google.gson.JsonObject>();
        for (var st : j.getAsJsonArray("stages")) ids.put(st.getAsJsonObject().get("id").getAsString(), st.getAsJsonObject());
        var reached = new java.util.HashSet<String>();
        var todo = new java.util.ArrayDeque<String>(java.util.List.of("ready"));
        while (!todo.isEmpty()) {
            String id = todo.poll();
            if (!reached.add(id) || id.equals("end")) continue;
            assertTrue(ids.containsKey(id), "no stage " + id);
            for (var c : ids.get(id).getAsJsonArray("choices")) todo.add(c.getAsJsonObject().get("next").getAsString());
        }
        int poses = 0;
        for (var e : ids.entrySet()) {
            assertTrue(reached.contains(e.getKey()), e.getKey() + " can't be reached");
            if (e.getKey().equals("ready") || e.getKey().equals("review")) continue;
            poses++;
            // a picture of the pose, taken once she's in it, and a way to finish from every pose
            String ev = e.getValue().get("events").toString();
            assertTrue(ev.contains("\"action\":\"photo_of_her\""), e.getKey() + " takes no picture");
            assertTrue(e.getValue().getAsJsonArray("choices").toString().contains("\"next\":\"review\""), e.getKey());
        }
        assertTrue(poses >= 6);
        assertTrue(reached.contains("end"));
        // you stand far enough back for the picture to be taken in front of you
        assertTrue(j.getAsJsonObject("position").get("distance").getAsDouble() >= 2.5);
    }

    @Test
    void dateDaysTakeTheOtherDaysAndVisitEveryCity() throws Exception {
        var D = com.beckytidus.girlfriendmod.interaction.DateDay.class;
        var all = new java.util.ArrayList<String>();
        for (var sp : com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS) all.add(sp.place());
        var count = new java.util.HashMap<String, Integer>();
        int dateDays = 0;
        for (long day = 0; day < 3000; day++) {
            var t = com.beckytidus.girlfriendmod.interaction.DateDay.today(day, all);
            // gym days are the gym's; every other day she has a date out in one of the cities
            assertEquals(com.beckytidus.girlfriendmod.interaction.GymDay.gymDay(day), t == null, "day " + day);
            if (t != null) {
                dateDays++;
                count.merge(t.place(), 1, Integer::sum);
                assertEquals(t, com.beckytidus.girlfriendmod.interaction.DateDay.today(day, all), "the same all day");
            }
        }
        for (String p : all) assertTrue(count.getOrDefault(p, 0) > dateDays / all.size() / 2, p + " hardly ever comes up: " + count);
        // only the places that are built
        for (long day = 0; day < 100; day++) {
            var t = com.beckytidus.girlfriendmod.interaction.DateDay.today(day, java.util.List.of("mall"));
            assertTrue(t == null || t.place().equals("mall"));
        }
        assertNull(com.beckytidus.girlfriendmod.interaction.DateDay.today(1, java.util.List.of()));
        String districts = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/beckytidus/girlfriendmod/city/Districts.java"));
        String cities = "";
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/java/com/beckytidus/girlfriendmod/city"))) {
            for (var f : files.toList()) cities += java.nio.file.Files.readString(f);
        }
        for (var sp : com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS) {
            // a real, saved place; a real date; a sensible time; real clothes; a few ways to ask
            assertTrue(cities.contains("save(level, \"" + sp.place() + "\""), sp.place() + " isn't a place that's saved");
            assertTrue(districts.contains("case \"" + sp.place() + "\""), sp.place());
            assertTrue(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions/index.json")).contains("\"" + sp.date() + "\""), sp.date());
            assertTrue(sp.from() >= 0 && sp.to() <= 24000 && sp.to() - sp.from() >= 3000, sp.place() + " hours");
            // it starts wherever you arrive: no furniture to find (a theme park photo booth date once needed the booth),
            // no ride, no water, and she's at least dating you when she asks
            var date = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions/" + sp.date() + ".json"))).getAsJsonObject();
            assertFalse(date.has("anchor") || date.has("needs_ride") || date.has("needs_water"), sp.date() + " can't start just anywhere");
            String tier = date.has("requires") && date.getAsJsonObject("requires").has("tier") ? date.getAsJsonObject("requires").get("tier").getAsString() : "JUST_MET";
            assertTrue(java.util.List.of("JUST_MET", "CRUSH", "DATING").contains(tier), sp.date() + " needs " + tier);
            assertTrue(sp.asks().length >= 3);
            assertTrue(sp.going().endsWith("~"));
            if (!sp.outfit().isEmpty())
                for (String piece : sp.outfit().split(";")) {
                    String[] p = piece.split(":");
                    assertEquals(4, p.length, piece);
                    assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/clothes/" + p[0] + ".json")), p[0]);
                    assertTrue(p[1].matches("[0-9A-F]{6}") && p[2].matches("[0-9A-F]{6}") && p[3].equals("solid"), piece);
                }
        }
        // trips: with the World Tour cities built too, a trip is one more place among the home dates (it doesn't
        // crowd them out), and over time every city gets a trip
        var withTour = new java.util.ArrayList<String>(all);
        for (var c : com.beckytidus.girlfriendmod.city.WorldTour.CITIES) withTour.add(c.id());
        var tripCities = new java.util.HashSet<String>();
        int trips = 0, homes = 0;
        for (long day = 0; day < 8000; day++) {
            var t = com.beckytidus.girlfriendmod.interaction.DateDay.today(day, withTour);
            if (t == null) continue;
            if (all.contains(t.place())) homes++;
            else {
                trips++;
                tripCities.add(t.place());
                assertEquals("pose_for_me", t.date());
            }
        }
        assertTrue(trips > (trips + homes) / (all.size() + 1) / 2 && trips < (trips + homes) * 2 / (all.size() + 1), "trips " + trips + " of " + (trips + homes));
        assertEquals(com.beckytidus.girlfriendmod.city.WorldTour.CITIES.size(), tripCities.size(), "every World Tour city gets a trip");
        for (var c : com.beckytidus.girlfriendmod.city.WorldTour.CITIES) {
            var w = com.beckytidus.girlfriendmod.interaction.DateDay.spot(c.id());
            assertNotNull(w, c.id());
            assertTrue(w.going().startsWith("✈ Off to ") && !w.going().contains("🗼") && w.going().endsWith("~"), w.going());
            for (String a : w.asks()) assertFalse(a.contains("the the ") || a.contains("  "), a);
            for (String piece : w.outfit().split(";"))
                assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/assets/girlfriend-mod/textures/clothes/" + piece.split(":")[0] + ".png")), piece);
        }
        // her diary names the place the way she'd write it
        assertEquals("Coral Bay", com.beckytidus.girlfriendmod.interaction.DateDay.where(com.beckytidus.girlfriendmod.interaction.DateDay.spot("coralbay")));
        assertEquals("the Luxe Mall", com.beckytidus.girlfriendmod.interaction.DateDay.where(com.beckytidus.girlfriendmod.interaction.DateDay.spot("mall")));
        assertEquals("Mini Paris", com.beckytidus.girlfriendmod.interaction.DateDay.where(com.beckytidus.girlfriendmod.interaction.DateDay.spot("paris")));
        assertEquals("downtown", com.beckytidus.girlfriendmod.interaction.DateDay.where(com.beckytidus.girlfriendmod.interaction.DateDay.spot("downtown")));
        for (var sp : com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS) {
            String w = com.beckytidus.girlfriendmod.interaction.DateDay.where(sp);
            assertFalse(w.isEmpty() || w.contains("~") || w.contains("Off") || !Character.isLetter(w.charAt(0)), sp.place() + ": '" + w + "'");
        }
        // the night out is at night, the snow and the beach by day
        assertTrue(com.beckytidus.girlfriendmod.interaction.DateDay.spot("neon").from() >= 12000);
        assertTrue(com.beckytidus.girlfriendmod.interaction.DateDay.spot("coralbay").to() <= 6000);
        assertTrue(com.beckytidus.girlfriendmod.interaction.DateDay.spot("vegas").from() >= 12000);
        assertTrue(com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS.size() >= 10, "ten cities");
        var places = new java.util.HashSet<String>();
        for (var sp : com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS) assertTrue(places.add(sp.place()), sp.place() + " twice");
        assertNotNull(D);
    }

    @Test
    void theFashionShowLineUpIsRealClothesAndTheShowCanKeepOne() throws Exception {
        // every look in her line-up: an outfit she can wear (and keep: it's a wardrobe piece) with real shoes; no look twice
        var seen = new java.util.HashSet<String>();
        for (String[] look : com.beckytidus.girlfriendmod.interaction.SceneActions.RUNWAY) {
            assertEquals(2, look.length);
            assertTrue(seen.add(look[0]), look[0] + " is in the line-up twice");
            var outfit = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/clothes/" + look[0] + ".json"))).getAsJsonObject();
            var shoes = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/clothes/" + look[1] + ".json"))).getAsJsonObject();
            assertEquals("outfit", outfit.get("slot").getAsString(), look[0]);
            assertEquals("shoes", shoes.get("slot").getAsString(), look[1]);
            assertTrue(outfit.has("default_color"), look[0] + " needs its own colour");
            for (String id : look) assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/assets/girlfriend-mod/textures/clothes/" + id + ".png")), id + " has no picture");
            var tags = outfit.has("tags") ? outfit.get("tags").toString() : "";
            assertFalse(tags.contains("sleep") || tags.contains("swim") || tags.contains("christmas") || tags.contains("costume"), look[0] + " isn't a runway look");
        }
        assertTrue(seen.size() >= 18);
        // the show itself: try-on, keep, and every way out of it
        var j = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions/fashion_show.json"))).getAsJsonObject();
        String all = j.toString();
        assertTrue(all.contains("\"action\":\"try_on_next\"") && all.contains("\"action\":\"keep_outfit\""));
        var show = j.getAsJsonArray("stages").get(1).getAsJsonObject();
        assertEquals("show", show.get("id").getAsString());
        var labels = new java.util.ArrayList<String>();
        for (var c : show.getAsJsonArray("choices")) labels.add(c.getAsJsonObject().get("label").getAsString());
        assertEquals(java.util.List.of("Next one!", "Spin for me", "Keep that one on", "Back to your own clothes"), labels);
        assertTrue(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/interactions/index.json")).contains("\"fashion_show\""));
    }

    @Test
    void leopardPrintLooksLikeLeopard() {
        // over a big patch of a piece: mostly tan ground, dark rosettes and spots, and warmer middles inside the rosettes
        int[] n = new int[3];
        int ringed = 0, middles = 0;
        for (int i = 0; i < 400; i++)
            for (int j = 0; j < 400; j++) {
                double fx = i * 0.125, fy = j * 0.125;
                int t = com.beckytidus.girlfriendmod.item.Clothing.leopardTone(fx, fy);
                n[t]++;
                if (t == 2 && i % 5 == 0 && j % 5 == 0) {
                    // every middle has its rosette's dark ring close round it
                    middles++;
                    boolean dark = false;
                    for (double a = 0; a < Math.PI * 2 && !dark; a += Math.PI / 12)
                        for (double r = 0.1; r <= 1.2 && !dark; r += 0.1)
                            dark = com.beckytidus.girlfriendmod.item.Clothing.leopardTone(fx + Math.cos(a) * r, fy + Math.sin(a) * r) == 1;
                    if (dark) ringed++;
                }
            }
        double all = 400 * 400;
        assertTrue(n[0] / all > 0.45 && n[0] / all < 0.85, "ground " + n[0] / all);
        assertTrue(n[1] / all > 0.12 && n[1] / all < 0.38, "dark " + n[1] / all);
        assertTrue(n[2] / all > 0.04 && n[2] / all < 0.25, "middles " + n[2] / all);
        assertEquals(middles, ringed, "a middle without its ring");
        // choosing it: tan and brown to start with (only when it wasn't leopard already); the other patterns keep colours
        var p = new com.beckytidus.girlfriendmod.item.Clothing.Piece("tube_top", 0xF0569B, 0xFFFFFF, "solid");
        var leo = com.beckytidus.girlfriendmod.item.Clothing.withPattern(p, "leopard");
        assertEquals(com.beckytidus.girlfriendmod.item.Clothing.LEOPARD_BASE, leo.color());
        assertEquals(com.beckytidus.girlfriendmod.item.Clothing.LEOPARD_SPOT, leo.color2());
        assertEquals("leopard", leo.pattern());
        var pink = new com.beckytidus.girlfriendmod.item.Clothing.Piece("tube_top", 0xF0569B, 0x1E1E22, "leopard");
        assertEquals(pink, com.beckytidus.girlfriendmod.item.Clothing.withPattern(pink, "leopard"), "recoloured leopard stays as it is");
        assertEquals(0xF0569B, com.beckytidus.girlfriendmod.item.Clothing.withPattern(p, "dots").color());
        assertTrue(com.beckytidus.girlfriendmod.item.Clothing.PATTERNS.contains("leopard"));
        // a middle's colour sits between the two
        for (int i = 0; i < 400; i++) {
            double fx = i * 0.37, fy = i * 0.21;
            if (com.beckytidus.girlfriendmod.item.Clothing.leopardTone(fx, fy) != 2) continue;
            int c = com.beckytidus.girlfriendmod.item.Clothing.patternColor(leo, fx, fy);
            for (int sh : new int[]{16, 8, 0}) {
                int v = c >> sh & 0xFF, a = leo.color() >> sh & 0xFF, b = leo.color2() >> sh & 0xFF;
                assertTrue(v <= Math.max(a, b) && v >= Math.min(a, b), "middle colour " + Integer.toHexString(c));
            }
        }
    }

    @Test
    void theSeaweedTopsKnotIsRealClothUnderHerBust() throws Exception {
        var KM = com.beckytidus.girlfriendmod.client.parts.KnotModel.class;
        var def = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/clothes/seaweed_tie_front_set.json"))).getAsJsonObject();
        assertTrue(def.get("knot").getAsBoolean(), "the knot isn't switched on");
        assertEquals("Special/Special Clothing", def.get("category").getAsString());
        float[][] pieces = com.beckytidus.girlfriendmod.client.parts.KnotModel.pieces();
        assertEquals(4, pieces.length, "two flaps and two ends");
        for (float bust = 0.5f; bust <= 3.01f; bust += 0.25f)
            for (int shape = 0; shape <= 4; shape++)
                for (boolean round : new boolean[]{false, true}) {
                    float[] painted = com.beckytidus.girlfriendmod.content.FigureShapes.paintedBust(shape);
                    float[] c = com.beckytidus.girlfriendmod.client.parts.KnotModel.centre(bust, painted, round);
                    String at = "bust " + bust + " shape " + shape + (round ? " round" : "");
                    // right under her bust, on the top's hem (rows 4.8..7.2 of her body)
                    assertTrue(c[0] >= 4.8f && c[0] <= 7.2f, at + ": the knot at row " + c[0]);
                    if (!round) {
                        float k = Math.max(0.5f, bust), under = 22.4f + 0.45f * k + painted[2] + (1.3f + 0.5f * k) * painted[1] - 20f;
                        assertTrue(c[0] >= Math.min(7.2f, under) - 0.05f, at + ": the knot rides up onto her bust (" + c[0] + " vs " + under + ")");
                    }
                    // every bit of the cloth in front of her body, and within her width there
                    float kz = c[1] + com.beckytidus.girlfriendmod.client.parts.KnotModel.KNOT[2];
                    assertTrue(kz < -2f, at + ": the knot's middle goes into her (" + kz + ")");
                    for (float[] p : pieces)
                        for (float t = 0; t <= 1.0001f; t += 0.05f) {
                            float u = 1 - t, a = u * u * u, b = 3 * u * u * t, cc = 3 * u * t * t, d = t * t * t;
                            float x = a * p[0] + b * p[3] + cc * p[6] + d * p[9], y = a * p[1] + b * p[4] + cc * p[7] + d * p[10], z = a * p[2] + b * p[5] + cc * p[8] + d * p[11];
                            float depth = (p[14] + (p[15] - p[14]) * t) / 2, width = (p[12] + (p[13] - p[12]) * t) / 2;
                            assertTrue(c[1] + z + depth < -2f + 1e-4f, at + ": the cloth goes into her at t=" + t);
                            float halfHere = com.beckytidus.girlfriendmod.client.parts.FigureModel.width(c[0] + y, new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(1, 1, 1, 1)) / 2;
                            assertTrue(Math.abs(x) + width < halfHere, at + ": the cloth hangs off her side at t=" + t);
                        }
                }
        // flaps fan up and out, ends hang down; the two sides mirror each other
        for (int i = 0; i < 4; i += 2) {
            assertTrue(pieces[i][10] < pieces[i][1] && Math.abs(pieces[i][9]) > Math.abs(pieces[i][0]), "a flap doesn't go up and out");
            assertTrue(pieces[i + 1][10] > pieces[i + 1][1] + 2, "an end doesn't hang down");
        }
        for (int j = 0; j < 16; j++) assertEquals(j % 3 == 0 && j < 12 ? -pieces[2][j] : pieces[2][j], pieces[0][j], 1e-6, "the two flaps aren't mirrored at " + j);
        // its picture: the word on the band all the way round, the swatch the knot's cloth comes from
        var im = javax.imageio.ImageIO.read(new java.io.File("src/main/resources/assets/girlfriend-mod/textures/clothes/seaweed_tie_front_set.png"));
        int ink = 0;
        for (int y = 231; y < 236; y++) for (int x = 128; x < 320; x++) if ((im.getRGB(x, y) & 0xFFFFFF) == 0x18141C) ink++;
        assertTrue(ink > 250, "SEAWEED isn't written round the band (" + ink + " pixels)");
        float[] sw = com.beckytidus.girlfriendmod.client.parts.KnotModel.SWATCH;
        for (int y = (int) (sw[1] * 8); y < sw[3] * 8; y++)
            for (int x = (int) (sw[0] * 8); x < sw[2] * 8; x++) {
                int px = im.getRGB(x, y), r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                assertTrue(((px >>> 24) & 0xFF) == 255 && Math.abs(r - g) < 3 && Math.abs(g - b) < 3 && r > 150, "the knot's swatch isn't plain fabric at " + x + "," + y);
            }
    }

    @Test
    void twoToneHairGoesFromItsRootsToItsEnds() {
        var CT = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.class;
        int roots = 0x1A1618, ends = 0xE0601C;
        // the top of her head the roots' colour, the long strands on her back and shoulders the ends'
        assertEquals(roots, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.twoTone(roots, ends, 40, 2));
        assertEquals(roots, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.twoTone(roots, ends, 0, 9));
        assertEquals(ends, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.twoTone(roots, ends, 20, 40));
        assertEquals(ends, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.twoTone(roots, ends, 0, 15));
        // in between, a smooth blend down the sides of her head (never stepping back)
        int last = -1;
        for (int ty = 8; ty < 16; ty++) {
            int c = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.twoTone(roots, ends, 4, ty), r = (c >> 16) & 0xFF;
            assertTrue(r >= last, "the blend steps back at row " + ty);
            last = r;
        }
        // the look's colour: one colour, two, or none; anything else is dropped
        assertArrayEquals(new int[]{roots, ends}, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.hairColors("1A1618-E0601C"));
        assertArrayEquals(new int[]{roots, -1}, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.hairColors("1A1618"));
        assertArrayEquals(new int[]{-1, -1}, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.hairColors(""));
        assertArrayEquals(new int[]{-1, -1}, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.hairColors("zz"));
        assertEquals("layered=1A1618-E0601C", com.beckytidus.girlfriendmod.content.HairLook.value("layered", "1a1618-e0601c"));
        assertEquals("bob=342C30", com.beckytidus.girlfriendmod.content.HairLook.value("bob", "342C30"));
        assertEquals("bob=", com.beckytidus.girlfriendmod.content.HairLook.value("bob", "1A1618-"));
        assertEquals("", com.beckytidus.girlfriendmod.content.HairLook.value("original", ""));
    }

    @Test
    void theSkimpyPiecesStillCoverHer() throws Exception {
        // revealing, never bare: both cups fully covered, the front of her hips down between her legs, and the middle of
        // her seat (in the game's own 512 picture: her body's front is x 160-224, y 160-256; its back x 256-320)
        var tops = java.util.Set.of("tube_top", "striped_offshoulder_crop", "cropped_moto_jacket", "turtleneck_crop");
        var bottoms = java.util.Set.of("embroidered_bike_shorts", "grommet_belt_shorts");
        for (String id : new String[]{"string_bikini", "micro_string_bikini", "leopard_bikini", "tube_top", "cutout_monokini", "tube_top_micro_shorts", "crop_cami_micro_skirt",
            "striped_offshoulder_crop", "cropped_moto_jacket", "turtleneck_crop", "embroidered_bike_shorts", "grommet_belt_shorts", "courier_crop_uniform",
            "laceup_shorts_crop_tank", "vinyl_corset_set", "corset_vinyl_leggings", "latex_catsuit", "plunge_monokini",
            // (the ones made with Gemini)
            "sling_swimsuit", "leopard_micro_bikini", "cutout_trim_micro_bikini", "plunge_ladder_monokini", "latex_zip_catsuit", "latex_halter_mini_dress",
            "lace_trim_bodysuit", "latex_corset_garter_shorts", "latex_corset_leather_leggings", "crop_tank_laceup_shorts", "delivery_crop_uniform",
            // (from his pictures of 2 December)
            "side_tie_bikini", "halter_crop_biker_set", "laceup_slit_gown", "floral_pajama_romper", "fitted_top_skinny_jeans", "crop_tee_lounge_set",
            // (his second set of 2 December: no brand names or logos, the superhero suits plain bodysuits)
            "seaweed_tie_front_set", "bow_corset_garter_set", "high_neck_bodysuit", "high_neck_sleeveless_bodysuit", "scoop_highcut_bodysuit", "tie_front_crop_set", "zip_long_sleeve_set", "collar_tee_pleated_skirt", "pastel_print_bikini", "striped_micro_bikini", "tricolour_flag_bikini", "banded_bralette_set", "heather_band_set", "floral_underwire_set", "metallic_triangle_bikini", "sparkle_plunge_sling", "coral_lace_garter_set", "oring_halter_lace_set"}) {
            var im = javax.imageio.ImageIO.read(new java.io.File("src/main/resources/assets/girlfriend-mod/textures/clothes/" + id + ".png"));
            assertNotNull(im, id);
            java.util.function.BiPredicate<Integer, Integer> on = (x, y) -> ((im.getRGB(x, y) >>> 24) & 0xFF) == 255;
            if (!bottoms.contains(id))
                for (float[] cup : new float[][]{{178.5f, 193f}, {205.5f, 193f}})
                    for (int y = (int) (cup[1] - 10); y <= cup[1] + 10; y++)
                        for (int x = (int) (cup[0] - 11); x <= cup[0] + 11; x++) {
                            float ex = (x + 0.5f - cup[0]) / 11f, ey = (y + 0.5f - cup[1]) / 10f;
                            if (ex * ex + ey * ey <= 1) assertTrue(on.test(x, y), id + " leaves a cup uncovered at " + x + "," + y);
                        }
            if (tops.contains(id)) continue; // (a top: her bottoms cover the rest)
            for (int y = 244; y < 256; y++)
                for (int x = 186; x < 198; x++) assertTrue(on.test(x, y), id + " leaves the front of her hips bare at " + x + "," + y);
            for (int y = 246; y < 256; y++)
                for (int x = 283; x < 293; x++) assertTrue(on.test(x, y), id + " leaves the middle of her seat bare at " + x + "," + y);
            // and between her legs: the inside top corner of each leg's front
            assertTrue(on.test(62, 161) && on.test(161, 417), id + " leaves the top of a leg bare between her legs");
        }
    }

    @Test
    void noClothesDrawAStrayLineOnTheLayerOutFromHer() throws Exception {
        // bottoms drawn down to y 256 (of 512) also filled that row: the first row of the outer layer, a thin line on her.
        // Every picture: that row is either empty or the piece really goes on under it.
        var bad = new java.util.ArrayList<String>();
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/assets/girlfriend-mod/textures/clothes"))) {
            for (var f : files.filter(p -> p.toString().endsWith(".png")).sorted().toList()) {
                var im = javax.imageio.ImageIO.read(f.toFile());
                if (im == null || im.getWidth() != im.getHeight() || im.getWidth() % 64 != 0) continue;
                int sc = im.getWidth() / 64, y = 32 * sc;
                boolean line = false, under = false;
                for (int x = 16 * sc; x < 40 * sc; x++)
                    if (((im.getRGB(x, y) >>> 24) & 0xFF) > 0) {
                        line = true;
                        if (((im.getRGB(x, y + 1) >>> 24) & 0xFF) > 0) under = true;
                    }
                if (line && !under) bad.add(f.getFileName().toString());
            }
        }
        assertTrue(bad.isEmpty(), "a stray line on the outer layer in " + bad);
    }

    @Test
    void latexIsGlossyAndSkinTight() {
        // the shine: on the front of a black piece in even light, mostly dark, with one broad soft highlight
        int dark = 0, bright = 0, n = 0;
        for (int i = 0; i < 64; i++)
            for (int j = 0; j < 12; j++) {
                double fx = 20 + i / 8.0, fy = 20 + j;
                int c = com.beckytidus.girlfriendmod.item.Clothing.latexShade(0x141418, 200, fx, fy);
                int v = Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF));
                n++;
                if (v < 40) dark++;
                if (v > 150) bright++;
            }
        assertTrue(dark > n * 2 / 5, "mostly dark: " + dark + "/" + n);
        assertTrue(bright > n / 20 && bright < n / 3, "a highlight: " + bright + "/" + n);
        // brightest on her front, fainter on her back, least on her sides (the same spot across each)
        int front = Math.max(com.beckytidus.girlfriendmod.item.Clothing.latexShade(0x141418, 200, 22.6, 21) >> 16 & 0xFF, 0);
        int back = com.beckytidus.girlfriendmod.item.Clothing.latexShade(0x141418, 200, 35.0, 21) >> 16 & 0xFF;
        int side = com.beckytidus.girlfriendmod.item.Clothing.latexShade(0x141418, 200, 18.0, 21) >> 16 & 0xFF;
        assertTrue(front > back && back > side, "front " + front + " back " + back + " side " + side);
        // in shadow (the piece's own shading dark) it goes deeper than plain tinting would
        int red = 0xC8102E, plain = (0xC8 * 90 / 255) << 16 | (0x10 * 90 / 255) << 8 | 0x2E * 90 / 255;
        int sh = com.beckytidus.girlfriendmod.item.Clothing.latexShade(red, 90, 20.1, 25);
        assertTrue((sh >> 16 & 0xFF) < (plain >> 16 & 0xFF), "deeper shadows");
        // a red piece's shine stays warm (red the strongest), not grey
        int best = 0;
        for (int i = 0; i < 64; i++) {
            int c = com.beckytidus.girlfriendmod.item.Clothing.latexShade(red, 220, 20 + i / 8.0, 24);
            if ((c >> 16 & 0xFF) > (best >> 16 & 0xFF)) best = c;
        }
        assertTrue((best >> 16 & 0xFF) > 200 && (best >> 16 & 0xFF) > (best >> 8 & 0xFF) && (best >> 16 & 0xFF) > (best & 0xFF), "warm shine " + Integer.toHexString(best));
        // skin-tight: every bit of the layer out from her body has the spot on her body it's pulled onto, and back
        for (int sy = 0; sy < 64; sy++)
            for (int sx = 0; sx < 64; sx++) {
                int[] o = com.beckytidus.girlfriendmod.item.Clothing.outerOf(sx, sy);
                if (o != null) assertTrue(com.beckytidus.girlfriendmod.item.Clothing.onOuterLayer(o[0], o[1]), sx + "," + sy + " -> " + o[0] + "," + o[1]);
                if (o != null) assertFalse(com.beckytidus.girlfriendmod.item.Clothing.onOuterLayer(sx, sy));
            }
        int pulled = 0;
        for (int sy = 32; sy < 64; sy++)
            for (int sx = 0; sx < 64; sx++)
                if (com.beckytidus.girlfriendmod.item.Clothing.onOuterLayer(sx, sy)) pulled++;
        assertEquals(56 * 16 + 2 * 16 * 16, pulled);
        assertTrue(com.beckytidus.girlfriendmod.item.Clothing.PATTERNS.contains("latex"));
        var p = new com.beckytidus.girlfriendmod.item.Clothing.Piece("latex_zip_catsuit", 0x141418, 0xFFFFFF, "solid");
        assertEquals(0x141418, com.beckytidus.girlfriendmod.item.Clothing.withPattern(p, "latex").color(), "latex keeps her colour");
    }

    @Test
    void herHandsAndFeetAreShapedAndTheNailsSitOnThem() {
        var HF = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class;
        // the foot: the calf slims to the ankle, the foot is wider again, the toes reach ~1.5 forward at the sole
        float[] calf = com.beckytidus.girlfriendmod.client.parts.HandsFeet.foot(7.5f), ankle = com.beckytidus.girlfriendmod.client.parts.HandsFeet.foot(9.6f),
            sole = com.beckytidus.girlfriendmod.client.parts.HandsFeet.foot(11.75f);
        assertTrue(calf[0] < 0.05f && calf[2] == 0, "the calf as it was");
        assertTrue(ankle[0] > 0.3f && ankle[1] > 0.4f, "a slim ankle");
        assertTrue(sole[0] < ankle[0] && sole[2] > 0.9f && sole[2] < 1.1f && sole[3] > 0.3f, "the foot: wider than the ankle, the ball of it forward, rounded");
        // five toes on each foot, side by side (no two overlapping), across the front of the foot, the big toe on the
        // inside, the widest and the longest; four fingers on each hand within its width, the middle one the longest,
        // the index finger next to the thumb
        for (int side : new int[]{-1, 1}) {
            float[][] toes = com.beckytidus.girlfriendmod.client.parts.HandsFeet.toes(side);
            assertEquals(5, toes.length);
            for (int i = 0; i < 5; i++) {
                float[] t = toes[i];
                assertTrue(t[0] >= -2 && t[1] <= 2 && t[1] - t[0] > 0.3f, "toe " + i + " on the foot and not a sliver");
                assertTrue(t[3] < t[2] - 0.6f && t[3] < -2 - sole[2], "toe " + i + " reaches out past the ball of the foot");
                assertTrue(t[4] > 10.5f && t[5] == 12f, "toe " + i + " stands on the ground");
                for (int j = i + 1; j < 5; j++) assertTrue(toes[j][1] <= t[0] || toes[j][0] >= t[1], "toes " + i + " and " + j + " apart");
                if (i > 0) assertTrue(toes[0][1] - toes[0][0] > t[1] - t[0] && toes[0][3] < t[3], "the big toe the widest and longest");
            }
            assertTrue(side < 0 ? toes[0][0] > toes[4][0] : toes[0][0] < toes[4][0], "the big toe on the inside");
            float[][] fingers = com.beckytidus.girlfriendmod.client.parts.HandsFeet.fingers(side);
            assertEquals(4, fingers.length);
            float[] palm = HFarm(8.5f);
            float cx = side < 0 ? -0.5f : 0.5f;
            for (int i = 0; i < 4; i++) {
                float[] f = fingers[i];
                assertTrue(f[0] >= cx - palm[0] - 0.01f && f[1] <= cx + palm[0] + 0.01f && f[1] - f[0] > 0.4f, "finger " + i + " on the hand");
                assertTrue(f[5] > 9.4f && f[5] <= 10.01f, "finger " + i + " a finger's length");
                for (int j = i + 1; j < 4; j++) assertTrue(fingers[j][1] <= f[0] || fingers[j][0] >= f[1], "fingers " + i + " and " + j + " apart");
            }
            assertTrue(fingers[1][5] > fingers[0][5] && fingers[1][5] > fingers[2][5] && fingers[3][5] < fingers[2][5], "middle longest, little finger shortest");
            // slim and round: no finger wider than 0.6, and about as deep as it's wide (they were flat slabs 4x deeper
            // than wide once: "her fingers seem very wide")
            for (float[] f : fingers) {
                float w = f[1] - f[0], d = f[3] - f[2];
                assertTrue(w <= 0.6f && Math.abs(d - w) <= 0.12f, "a slim round finger: " + w + " wide, " + d + " deep");
            }
            float[] palmAt = HFarm(8.2f);
            assertTrue(palmAt[1] < 0.7f && palmAt[0] < 1.25f, "a thin, narrow hand (not a block)");
            float[] tb = thumbBox(side);
            float thumbX = (tb[0] + tb[1]) / 2;
            assertTrue(Math.abs((fingers[0][0] + fingers[0][1]) / 2 - thumbX) < Math.abs((fingers[3][0] + fingers[3][1]) / 2 - thumbX), "the index finger by the thumb");
        }
        // never pulled in so far a side folds over (the leg is 4 wide)
        for (float y = 0.25f; y < 12; y += 0.5f) assertTrue(com.beckytidus.girlfriendmod.client.parts.HandsFeet.foot(y)[0] < 0.85f);
        // slim, not chubby: the ankle under 2.5 wide, the foot under 2.8 wide (the leg is 4)
        assertTrue(4 - 2 * ankle[0] < 2.5f && 4 - 2 * sole[0] < 2.8f, "a slim ankle and foot");
        // the arm: slims to the wrist, a touch wider and flatter across the palm, the fingers taper
        float[] fore = HFarm(3f), wrist = HFarm(7.1f), palm = HFarm(8.3f), tips = HFarm(9.75f);
        assertTrue(wrist[0] < fore[0] && wrist[1] < fore[1], "the wrist is slimmer than the forearm");
        assertTrue(palm[0] > wrist[0] && palm[1] < wrist[1], "the palm wider and flatter than the wrist");
        assertTrue(tips[0] < palm[0] && tips[1] < palm[1] && tips[0] > 0.8f, "the fingers taper (and aren't needles)");
        for (float y = -1.75f; y < 10; y += 0.5f) {
            float[] a = HFarm(y);
            assertTrue(a[2] >= 0 && a[2] <= Math.min(a[0], a[1]), "a corner never cuts past the middle at " + y);
        }
        assertEquals(com.beckytidus.girlfriendmod.content.FigureShapes.NAILS.length, com.beckytidus.girlfriendmod.content.FigureShapes.NAIL_RGB.length);
        assertEquals(0, com.beckytidus.girlfriendmod.content.FigureShapes.clampNails(com.beckytidus.girlfriendmod.content.FigureShapes.NAILS.length));
        assertEquals(1, com.beckytidus.girlfriendmod.content.FigureShapes.clampHands(1));
        // the fingers' and toes' skin from inside one pixel, away from its edges
        try {
            var pf = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class.getDeclaredField("PATCH");
            pf.setAccessible(true);
            float[] patch = (float[]) pf.get(null);
            var lid = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class.getDeclaredField("TOE_LID");
            lid.setAccessible(true);
            assertTrue(lid.getFloat(null) > 0 && lid.getFloat(null) <= 0.2f, "a toe's top is a thin edge, not a flat lid");
            assertTrue(Math.floor(patch[0]) == Math.floor(patch[1]) && patch[0] - Math.floor(patch[0]) >= 0.2f && patch[1] - Math.floor(patch[1]) <= 0.8f && patch[1] > patch[0],
                "the skin for fingers and toes from the middle of a pixel");
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        // the shaped leg is one smooth surface: from row to row (half a pixel) no edge jumps, for her default figure and a
        // full one, both legs; and the sole is where the leg ends (12), the toes in front of the knee's front
        try {
            var lo = com.beckytidus.girlfriendmod.client.parts.FigureModel.class.getDeclaredMethod("legOutline",
                com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape.class, int.class, float.class, float.class);
            lo.setAccessible(true);
            for (var shape : new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape[]{new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(1, 1, 1, 1),
                new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(1.9f, 1.3f, 1.9f, 1.8f)})
                for (int side : new int[]{-1, 1}) {
                    float[] prev = null;
                    for (float y = 0; y <= 12.001f; y += 0.5f) {
                        float[] o = (float[]) lo.invoke(null, shape, side, y, 0f);
                        assertTrue(o[1] - o[0] > 2.2f && o[3] - o[2] > 2.5f && o[4] >= 0 && 2 * o[4] < Math.min(o[1] - o[0], o[3] - o[2]), "a sound outline at " + y);
                        if (prev != null) for (int q = 0; q < 4; q++) assertTrue(Math.abs(o[q] - prev[q]) < 0.8f, "no jump at " + y + " (" + q + ")");
                        prev = o;
                    }
                    float[] knee = (float[]) lo.invoke(null, shape, side, 10f, 0f), soleO = (float[]) lo.invoke(null, shape, side, 12f, 0f);
                    assertTrue(soleO[2] < knee[2] - 0.8f, "the ball of the foot reaches out in front");
                    // on her toes: the heel is lifted, so the sole's back is well in front of the ankle's back
                    float[] ankleO = (float[]) lo.invoke(null, shape, side, 9.6f, 0f);
                    assertTrue(soleO[3] < ankleO[3] - 0.9f, "she stands on her toes (heel lifted)");
                }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        // jewelry: the bracelet round the wrist and the ring round the ring finger, each a little bigger than what it's on
        for (int side : new int[]{-1, 1}) {
            float[] br = (float[]) call("braceletOutline", side), wr = HFarm(6.75f), rg = (float[]) call("ringOutline", side);
            float cx = side < 0 ? -0.5f : 0.5f;
            assertTrue(br[0] < cx - wr[0] && br[1] > cx + wr[0] && br[2] < -wr[1] && br[3] > wr[1], "the bracelet goes round the wrist, side " + side);
            assertTrue(br[0] > cx - wr[0] - 0.4f && br[1] < cx + wr[0] + 0.4f, "and sits close to it");
            float[] f = com.beckytidus.girlfriendmod.client.parts.HandsFeet.fingers(side)[2];
            assertTrue(rg[0] < f[0] && rg[1] > f[1] && rg[1] - rg[0] < (f[1] - f[0]) + 0.3f, "the ring round the ring finger, close");
        }
        // the thumb: on the hand's inner edge (towards her body) for both arms, at the front, touching the hand
        for (int side : new int[]{-1, 1}) {
            float[] t = thumbBox(side);
            float cx = side < 0 ? -0.5f : 0.5f;
            float[] a = HFarm(8f);
            float inner = side < 0 ? cx + a[0] : cx - a[0];
            assertTrue(t[0] < inner && inner < t[1], "the thumb straddles the hand's inner edge, side " + side);
            assertTrue(side < 0 ? t[1] > inner : t[0] < inner, "it sticks out towards her body");
            assertTrue(t[4] < -a[1] && t[5] > -a[1], "at the front of the hand");
        }
    }

    private static float[] HFarm(float y) {
        try {
            var m = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class.getDeclaredMethod("arm", float.class);
            m.setAccessible(true);
            return (float[]) m.invoke(null, y);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Object call(String name, int side) {
        try {
            var m = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class.getDeclaredMethod(name, int.class);
            m.setAccessible(true);
            return m.invoke(null, side);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static float[] thumbBox(int side) {
        try {
            var m = com.beckytidus.girlfriendmod.client.parts.HandsFeet.class.getDeclaredMethod("thumbBox", int.class);
            m.setAccessible(true);
            return (float[]) m.invoke(null, side);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void herDiaryIsAboutYouWhenSheSaysItToYou() {
        // "I was just thinking... Our first real date. I think I'm falling for him." was said to his face (random player)
        assertEquals("Our first real date. I think I'm falling for you.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("Our first real date. I think I'm falling for him."));
        assertEquals("Fell asleep in your arms.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("Fell asleep in his arms."));
        assertEquals("I hope you make me soup.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("I hope he makes me soup."));
        assertEquals("You were sad today. I held you for a long time. I hope you know how loved you are.",
            com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("He was sad today. I held him for a long time. I hope he knows how loved he is."));
        assertEquals("I made it VERY clear you're mine.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("I made it VERY clear he's mine."));
        assertEquals("You always say you love me.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("He always says he loves me."));
        assertEquals("You try so hard and you watch over me.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("He tries so hard and he watches over me."));
        assertEquals("The hen is here. Shelly helped.", com.beckytidus.girlfriendmod.util.GirlfriendText.toYou("The hen is here. Shelly helped."));
    }

    @Test
    void wordsThatGoOnFromAnActionKeepIt() {
        // her actions are played, not typed; but "*sings your name in a silly little tune* ...that's the whole song" came
        // out as "that's the whole song" on its own
        String sing = "*sings your name in a silly little tune* ...that's the whole song. It's a masterpiece.";
        assertTrue(com.beckytidus.girlfriendmod.util.GirlfriendText.spoken(sing, sing.replaceAll("\\*[^*]{1,80}\\*", "")).startsWith("*sings your name"));
        String giggle = "*giggles* You're sweet~";
        assertEquals("You're sweet~", com.beckytidus.girlfriendmod.util.GirlfriendText.spoken(giggle, giggle.replaceAll("\\*[^*]{1,80}\\*", "")));
        String kiss = "...that was our first kiss. *touches her lips* I'm never forgetting today.";
        assertEquals("That was our first kiss. I'm never forgetting today.", com.beckytidus.girlfriendmod.util.GirlfriendText.spoken(kiss, kiss.replaceAll("\\*[^*]{1,80}\\*", "")));
    }

    @Test
    void askingForASelfieTakesOne() {
        // "take a selfie" got a line about scrolling her phone (random player): it takes one of you two now
        var S = com.beckytidus.girlfriendmod.util.GirlfriendText.SELFIE;
        for (String q : new String[]{"take a selfie", "let's take a selfie", "selfie!", "selfie time", "can we take a picture together?", "babe, take a selfie with me", "snap a pic of us"})
            assertTrue(S.matcher(q).matches(), q);
        for (String q : new String[]{"i hate selfies", "that selfie was cute", "where is the selfie stick", "take a picture of the sunset"})
            assertFalse(S.matcher(q).matches(), q);
    }

    @Test
    void aRequestIsntAnAnswerToHerQuestion() {
        // "If we had a song, what would it be?" then "let's go on a date" -> "Ooh, let us go on a date! I'll hum it" (random
        // player): requests, greetings and goodbyes aren't answers; real answers still are
        for (String q : new String[]{"let's go on a date", "can we go home", "hi", "good night", "tell me a joke", "where are we", "take a selfie", "kiss me"})
            assertTrue(com.beckytidus.girlfriendmod.talk.Brain.notAnAnswer(com.beckytidus.girlfriendmod.talk.Understand.read(q)), q);
        for (String q : new String[]{"pizza", "our song would be something slow", "blue", "probably a dog", "Alex"})
            assertFalse(com.beckytidus.girlfriendmod.talk.Brain.notAnAnswer(com.beckytidus.girlfriendmod.talk.Understand.read(q)), q);
    }

    @Test
    void sheKnowsWhereAreWe() {
        // "where are we" got "That's a mystery~" (random player): it's understood now, in its usual forms, and only those
        var W = com.beckytidus.girlfriendmod.util.GirlfriendText.WHERE_ARE_WE;
        for (String q : new String[]{"where are we", "where are we?", "Where are we right now?", "where am i", "babe where are we", "babe, where are we?", "what is this place"})
            assertTrue(W.matcher(q).matches(), q);
        for (String q : new String[]{"where are my diamonds", "where are we having dinner tonight with your mom", "we are here", "where's the car", "where are we going"})
            assertFalse(W.matcher(q).matches(), q);
    }

    @Test
    void sheSaysAnBeforeAVowel() {
        // "Ooh, a Umbrella!" (the random player gave her one): "an Umbrella" now, wherever she names a thing
        assertEquals("an Umbrella", com.beckytidus.girlfriendmod.util.GirlfriendText.a("Umbrella"));
        assertEquals("an apple", com.beckytidus.girlfriendmod.util.GirlfriendText.a("apple"));
        assertEquals("a Rose", com.beckytidus.girlfriendmod.util.GirlfriendText.a("Rose"));
        assertEquals("a Unicorn Plush", com.beckytidus.girlfriendmod.util.GirlfriendText.a("Unicorn Plush"));
        assertEquals("an Hourglass", com.beckytidus.girlfriendmod.util.GirlfriendText.a("Hourglass"));
        assertEquals("a One-Piece", com.beckytidus.girlfriendmod.util.GirlfriendText.a("One-Piece"));
        assertEquals("an Ice Spikes", com.beckytidus.girlfriendmod.util.GirlfriendText.a("Ice Spikes"));
        assertEquals("a ", com.beckytidus.girlfriendmod.util.GirlfriendText.a(""));
        assertEquals("an 8", com.beckytidus.girlfriendmod.util.GirlfriendText.a(8));
        assertEquals("an 11", com.beckytidus.girlfriendmod.util.GirlfriendText.a(11));
        assertEquals("a 10", com.beckytidus.girlfriendmod.util.GirlfriendText.a(10));
        assertEquals("a 1", com.beckytidus.girlfriendmod.util.GirlfriendText.a(1));
        assertEquals("An Apple", com.beckytidus.girlfriendmod.util.GirlfriendText.A("Apple"));
    }

    @Test
    void inARoleSheStillAnswersRealQuestions() {
        // her role's filler line ("Hmm? Tell me more, nya~") only for small talk; questions and things she understands get
        // her real answer (the random player found "where are we" and "tell me a joke" answered with the filler)
        for (String q : new String[]{"where are we", "tell me a joke", "what time is it", "how are you", "what do you want to do?", "are you hungry",
            "do you like pizza", "i'm sad", "good morning", "what's your name", "?", "I'm leaving", "bye", "wait here", "I'm sorry"})
            assertFalse(com.beckytidus.girlfriendmod.interaction.Roleplay.smallTalk(q), q);
        for (String q : new String[]{"lol", "hehe", "yes", "hmm"})
            assertTrue(com.beckytidus.girlfriendmod.interaction.Roleplay.smallTalk(q), q);
    }

    @Test
    void nobodySuffocatesInTheirSeat() {
        // only in-wall hits to someone riding one of the mod's vehicles are ignored; everything else still hurts
        assertFalse(com.beckytidus.girlfriendmod.ride.SeatSafety.ignore(null, true), "nobody there");
        assertFalse(com.beckytidus.girlfriendmod.ride.SeatSafety.ours(null), "not riding");
        int before = com.beckytidus.girlfriendmod.ride.SeatSafety.stopped;
        assertFalse(com.beckytidus.girlfriendmod.ride.SeatSafety.ignore(null, false), "not in a wall");
        assertEquals(before, com.beckytidus.girlfriendmod.ride.SeatSafety.stopped, "nothing counted");
    }

    @Test
    void theJetFliesWithWeightAndCrashesSafely() {
        var F = com.beckytidus.girlfriendmod.ride.Flight.class;
        // crashes: into a wall at speed, into the ground nose-down or very fast. A gentle landing isn't one.
        assertTrue(com.beckytidus.girlfriendmod.ride.Flight.crash(1.0, true, false, 0), "wall at speed");
        assertFalse(com.beckytidus.girlfriendmod.ride.Flight.crash(0.5, true, false, 0), "a scrape at a crawl");
        assertTrue(com.beckytidus.girlfriendmod.ride.Flight.crash(1.2, false, true, 20), "nose-down into the ground");
        assertFalse(com.beckytidus.girlfriendmod.ride.Flight.crash(2.2, false, true, 0), "flat and fast: a rough landing, not a crash");
        assertTrue(com.beckytidus.girlfriendmod.ride.Flight.crash(2.2, false, true, 30), "nose-down and fast");
        assertEquals(0, com.beckytidus.girlfriendmod.ride.Flight.sink(2.0), 1e-9, "no sinking at speed");
        assertFalse(com.beckytidus.girlfriendmod.ride.Flight.crash(1.5, false, true, 5), "a landing");
        assertTrue(com.beckytidus.girlfriendmod.ride.Flight.landing(1.5, true, -5), "nose a little up: a landing");
        assertFalse(com.beckytidus.girlfriendmod.ride.Flight.crash(3.0, false, false, 40), "flying isn't crashing");
        // energy: a long climb bleeds speed, a dive builds it past full throttle
        var climb = new com.beckytidus.girlfriendmod.ride.Flight.State();
        climb.speed = com.beckytidus.girlfriendmod.ride.Flight.MAX_SPEED;
        for (int i = 0; i < 100; i++) com.beckytidus.girlfriendmod.ride.Flight.step(climb, 0, -40, 1, false, 0);
        assertTrue(climb.speed < com.beckytidus.girlfriendmod.ride.Flight.MAX_SPEED - 0.5, "climbing at full throttle slows it: " + climb.speed);
        var dive = new com.beckytidus.girlfriendmod.ride.Flight.State();
        dive.speed = com.beckytidus.girlfriendmod.ride.Flight.MAX_SPEED;
        for (int i = 0; i < 100; i++) com.beckytidus.girlfriendmod.ride.Flight.step(dive, 0, 40, 1, false, 0);
        assertTrue(dive.speed > com.beckytidus.girlfriendmod.ride.Flight.MAX_SPEED + 0.3, "diving builds speed: " + dive.speed);
        // turning: it banks first, the bank turns it, it doesn't snap and doesn't overshoot
        var turn = new com.beckytidus.girlfriendmod.ride.Flight.State();
        turn.speed = 2.0;
        com.beckytidus.girlfriendmod.ride.Flight.step(turn, 90, 0, 0.8f, false, 0);
        assertTrue(turn.roll > 0 && turn.roll <= com.beckytidus.girlfriendmod.ride.Flight.ROLL_RATE + 1e-3, "rolls in at its rate: " + turn.roll);
        com.beckytidus.girlfriendmod.ride.Flight.step(turn, 90, 0, 0.8f, false, 0);
        com.beckytidus.girlfriendmod.ride.Flight.step(turn, 90, 0, 0.8f, false, 0);
        assertTrue(turn.yaw > 0 && turn.yaw < 3, "barely turned while still rolling in: " + turn.yaw);
        float most = 0, fastest = 0;
        for (int i = 0; i < 120; i++) {
            com.beckytidus.girlfriendmod.ride.Flight.step(turn, 90, 0, 0.8f, false, 0);
            most = Math.max(most, turn.yaw);
            fastest = Math.max(fastest, Math.abs(turn.yawRate));
        }
        assertEquals(90, turn.yaw, 2, "it gets there");
        assertTrue(most <= 90.5, "no overshoot: " + most);
        assertTrue(fastest <= com.beckytidus.girlfriendmod.ride.Flight.MAX_YAW_RATE + 1e-3 && fastest > 2, "turn rate " + fastest);
        assertTrue(Math.abs(turn.roll) < 15, "wings level again once it's on heading: " + turn.roll);
        // the other way round is the mirror image
        var left = new com.beckytidus.girlfriendmod.ride.Flight.State();
        left.speed = 2.0;
        for (int i = 0; i < 20; i++) com.beckytidus.girlfriendmod.ride.Flight.step(left, -90, 0, 0.8f, false, 0);
        var right = new com.beckytidus.girlfriendmod.ride.Flight.State();
        right.speed = 2.0;
        for (int i = 0; i < 20; i++) com.beckytidus.girlfriendmod.ride.Flight.step(right, 90, 0, 0.8f, false, 0);
        assertEquals(-right.yaw, left.yaw, 1e-3);
        assertEquals(-right.roll, left.roll, 1e-3);
        // the nose: its rate builds up, it isn't instant
        var nose = new com.beckytidus.girlfriendmod.ride.Flight.State();
        nose.speed = 2.0;
        com.beckytidus.girlfriendmod.ride.Flight.step(nose, 0, -60, 1, false, 0);
        assertTrue(nose.pitch < 0 && nose.pitch >= -com.beckytidus.girlfriendmod.ride.Flight.PITCH_ACCEL - 1e-3, "pitch builds up: " + nose.pitch);
        for (int i = 0; i < 60; i++) com.beckytidus.girlfriendmod.ride.Flight.step(nose, 0, -60, 1, false, 0);
        assertTrue(nose.pitch < -40, "and gets there: " + nose.pitch);
        // a stall: too slow, the nose drops and it sinks, until it has speed again
        var stall = new com.beckytidus.girlfriendmod.ride.Flight.State();
        stall.speed = 0.5;
        stall.pitch = -10;
        boolean sank = false;
        for (int i = 0; i < 40; i++) {
            com.beckytidus.girlfriendmod.ride.Flight.step(stall, 0, -30, 0, false, 0);
            if (com.beckytidus.girlfriendmod.ride.Flight.sink(stall) > 0) sank = true;
        }
        assertTrue(sank, "it sinks in a stall");
        assertTrue(stall.pitch > 0, "the nose drops in a stall: " + stall.pitch);
        // the rudder (A) nudges it left
        var rud = new com.beckytidus.girlfriendmod.ride.Flight.State();
        rud.speed = 2.0;
        for (int i = 0; i < 10; i++) com.beckytidus.girlfriendmod.ride.Flight.step(rud, rud.yaw, 0, 0.8f, false, 1);
        assertTrue(rud.yaw < 0, "A yaws left: " + rud.yaw);
        assertTrue(F != null);
        // the jet uses it, and a crash sets everyone down safe (no blocks broken: no explode() call anywhere)
        try {
            String jet = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/beckytidus/girlfriendmod/entity/JetEntity.java"));
            assertTrue(jet.contains("Flight.step(") && jet.contains("Flight.crash(") && jet.contains("ejectPassengers()") && jet.contains("RESISTANCE"));
            assertFalse(jet.contains(".explode("), "a crash never breaks blocks");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void starsAreHardToGetAndLostByHiding() {
        var W = com.beckytidus.girlfriendmod.city.WantedRules.class;
        // small stuff: nothing unless a police car sees it, and then only one star, however often
        assertEquals(0, com.beckytidus.girlfriendmod.city.WantedRules.afterMinor(0, false));
        assertEquals(1, com.beckytidus.girlfriendmod.city.WantedRules.afterMinor(0, true));
        int s = 0;
        for (int i = 0; i < 50; i++) s = com.beckytidus.girlfriendmod.city.WantedRules.afterMinor(s, true);
        assertEquals(1, s, "fifty red lights in front of the police are still one star");
        // bumping cars with nobody official around: the third inside a minute gets it called in, never more than one star
        assertEquals(0, com.beckytidus.girlfriendmod.city.WantedRules.afterReports(0, 1));
        assertEquals(0, com.beckytidus.girlfriendmod.city.WantedRules.afterReports(0, 2));
        assertEquals(1, com.beckytidus.girlfriendmod.city.WantedRules.afterReports(0, 3));
        assertEquals(1, com.beckytidus.girlfriendmod.city.WantedRules.afterReports(1, 30));
        assertEquals(1200, com.beckytidus.girlfriendmod.city.WantedRules.REPORT_WINDOW, "a minute");
        // the police: two stars for the first ram, then 3 at 4 rams, 4 at 8, 5 at 14 (never down)
        int[] want = {0, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 5, 5};
        for (int rams = 1; rams < want.length; rams++)
            assertEquals(want[rams], com.beckytidus.girlfriendmod.city.WantedRules.afterCopHit(0, rams), rams + " rams");
        assertEquals(4, com.beckytidus.girlfriendmod.city.WantedRules.afterCopHit(4, 1), "never goes down");
        assertEquals(2, com.beckytidus.girlfriendmod.city.WantedRules.afterStealingPoliceCar(0));
        assertEquals(3, com.beckytidus.girlfriendmod.city.WantedRules.afterStealingPoliceCar(3));
        // seeing and searching: more stars, sharper eyes, a bigger search area, longer to shake them
        for (int st = 1; st <= 5; st++) {
            assertTrue(com.beckytidus.girlfriendmod.city.WantedRules.sightRange(st) > com.beckytidus.girlfriendmod.city.WantedRules.sightRange(st - 1));
            assertTrue(com.beckytidus.girlfriendmod.city.WantedRules.searchRadius(st) > com.beckytidus.girlfriendmod.city.WantedRules.searchRadius(st - 1));
            assertTrue(com.beckytidus.girlfriendmod.city.WantedRules.loseTicks(st, 8, 4) > com.beckytidus.girlfriendmod.city.WantedRules.loseTicks(st - 1, 8, 4));
            assertTrue(com.beckytidus.girlfriendmod.city.WantedRules.cops(st) >= com.beckytidus.girlfriendmod.city.WantedRules.cops(st - 1));
            assertTrue(com.beckytidus.girlfriendmod.city.WantedRules.cops(st) <= 5);
        }
        assertEquals(100, com.beckytidus.girlfriendmod.city.WantedRules.searchRadius(1), 1e-9);
        assertEquals(260, com.beckytidus.girlfriendmod.city.WantedRules.searchRadius(5), 1e-9);
        assertEquals(240, com.beckytidus.girlfriendmod.city.WantedRules.loseTicks(1, 8, 4), "one star: 12 seconds hidden");
        assertEquals(560, com.beckytidus.girlfriendmod.city.WantedRules.loseTicks(5, 8, 4), "five stars: 28 seconds hidden");
        // the clock: stopped while seen, full speed outside the search area, a quarter inside it
        assertEquals(0, com.beckytidus.girlfriendmod.city.WantedRules.evadeRate(true, 999, 3), 1e-9);
        assertEquals(1.0, com.beckytidus.girlfriendmod.city.WantedRules.evadeRate(false, 181, 3), 1e-9);
        assertEquals(0.25, com.beckytidus.girlfriendmod.city.WantedRules.evadeRate(false, 179, 3), 1e-9);
        assertEquals(0, com.beckytidus.girlfriendmod.city.WantedRules.cops(0));
        assertTrue(W != null);
        // Wanted itself uses the rules (no stars straight from a bump or a red light any more)
        try {
            String code = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/beckytidus/girlfriendmod/city/Wanted.java"));
            assertFalse(code.contains("add(p, 1, \"hit a car\")"), "a bump is not a star by itself");
            assertFalse(code.contains("add(p, 2, \"rammed the police\")"));
            assertTrue(code.contains("WantedRules.afterMinor") && code.contains("WantedRules.afterReports") && code.contains("WantedRules.afterCopHit")
                && code.contains("WantedRules.evadeRate") && code.contains("WantedRules.loseTicks") && code.contains("clearView"));
            assertTrue(code.contains("public static double redChance = 0;"), "no traffic cameras");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void carsDriveGrippyAndWeightyNotOnIce() {
        // the handling model (ride.Handling), every sliding car, against numbers a driver would feel
        var H = com.beckytidus.girlfriendmod.ride.Handling.class;
        com.beckytidus.girlfriendmod.ride.Handling.Spec[] all = {com.beckytidus.girlfriendmod.ride.Handling.CONVERTIBLE, com.beckytidus.girlfriendmod.ride.Handling.SPORTS,
            com.beckytidus.girlfriendmod.ride.Handling.MUSCLE, com.beckytidus.girlfriendmod.ride.Handling.GT, com.beckytidus.girlfriendmod.ride.Handling.WIDEBODY,
            com.beckytidus.girlfriendmod.ride.Handling.FORMULA};
        double prevTo1 = 99;
        for (var c : all) {
            String n = c.name();
            var s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            int to1 = -1, to97 = -1;
            for (int i = 0; i < 1200; i++) {
                com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 1, 0, false);
                assertTrue(Double.isFinite(s.vf) && Double.isFinite(s.vs), n + " finite");
                if (to1 < 0 && s.vf >= Math.min(1.0, c.top() * 0.85)) to1 = i;
                if (to97 < 0 && s.vf >= 0.97 * c.top()) to97 = i;
            }
            // top speed is the spec's (the engine beats the drag), reached in 3 to 6 seconds, not instantly
            assertEquals(c.top(), s.vf, c.top() * 0.02, n + " top speed");
            assertTrue(to97 >= 60 && to97 <= 120, n + " seconds to top speed: " + to97 / 20.0);
            assertTrue(to1 >= 16 && to1 <= 60, n + " seconds to 20 blocks a second: " + to1 / 20.0);
            assertEquals(0, s.vs, 1e-9, n + " drives straight when you don't steer");
            // braking from top speed: firm, 1 to 2 seconds
            int brake = 0;
            while (s.vf > 0.01 && brake < 400) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, -1, 0, false); brake++; }
            assertTrue(brake >= 20 && brake <= 40, n + " braking time " + brake / 20.0);
            // off the throttle it rolls on (not glued, not ice): 5 seconds from 20 b/s leaves 12 to 18 b/s
            s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            s.vf = 1.0;
            for (int i = 0; i < 100; i++) com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 0, false);
            assertTrue(s.vf > 0.6 && s.vf < 0.9, n + " coasting " + s.vf);
            // the wheel turns smoothly: no full lock in one tick, full lock in 5 to 7, back to the middle in 3 to 5
            s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            s.vf = 0.5;
            int lock = 0;
            while (s.wheel < 0.999f && lock < 50) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 1, false); lock++; }
            assertTrue(lock >= 5 && lock <= 7, n + " ticks to full lock " + lock);
            int centre = 0;
            while (s.wheel > 0.001f && centre < 50) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 0, false); centre++; }
            assertTrue(centre >= 3 && centre <= 5, n + " ticks back to centre " + centre);
            // full lock at a steady speed: it never slides on its own (no ice), it just runs wider the faster you go,
            // and the corner never pulls more than the tyres' grip
            double prevR = 0;
            for (double v : new double[]{0.3, 0.7, 1.0, 1.4}) {
                if (v > c.top()) continue;
                s = new com.beckytidus.girlfriendmod.ride.Handling.State();
                s.vf = v;
                float yaw0 = 0;
                double maxSlip = 0;
                for (int i = 0; i < 80; i++) {
                    if (i == 20) yaw0 = s.yaw;
                    com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 1, false);
                    double m = Math.hypot(s.vf, s.vs);
                    s.vf *= v / m;
                    s.vs *= v / m;
                    if (i > 20) maxSlip = Math.max(maxSlip, s.slip);
                }
                double yawRate = Math.toRadians(Math.abs(s.yaw - yaw0)) / 60, r = v / yawRate;
                assertTrue(maxSlip < 0.01, n + " slides at " + v + " on full lock: " + maxSlip);
                assertTrue(v * yawRate <= c.grip() * 1.01, n + " pulls more than its grip at " + v);
                assertTrue(r > prevR, n + " turns wider at " + v + " (" + r + " vs " + prevR + ")");
                assertTrue(r >= 6 && r <= 60, n + " turning circle at " + v + ": " + r);
                assertTrue(s.yaw < 0, n + " A turns left (yaw goes down)");
                prevR = r;
            }
            // the handbrake mid-corner: the back steps out (a real slide), and when you let go and straighten up it
            // gathers itself in under 1.5 seconds without losing all its speed
            s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            s.vf = Math.min(1.0, c.top() * 0.7);
            double slide = 0;
            for (int i = 0; i < 15; i++) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 1, true); slide = Math.max(slide, s.slip); }
            assertTrue(slide >= 0.25, n + " handbrake slide " + slide);
            int caught = 0;
            while (s.slip > 0.02 && caught < 100) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 0, 0, false); caught++; }
            assertTrue(caught >= 4 && caught <= 30, n + " ticks to catch the slide " + caught);
            assertTrue(Math.hypot(s.vf, s.vs) > 0.25, n + " keeps some speed out of the slide");
            // left is the mirror of right
            var l = new com.beckytidus.girlfriendmod.ride.Handling.State();
            var rt = new com.beckytidus.girlfriendmod.ride.Handling.State();
            l.vf = rt.vf = 0.8;
            for (int i = 0; i < 30; i++) {
                com.beckytidus.girlfriendmod.ride.Handling.step(l, c, 1, 1, false);
                com.beckytidus.girlfriendmod.ride.Handling.step(rt, c, 1, -1, false);
            }
            assertEquals(-l.yaw, rt.yaw, 1e-3, n + " symmetric");
            // reverse: S from a stop backs up (slowly), and steering backs the nose the other way
            s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            for (int i = 0; i < 60; i++) com.beckytidus.girlfriendmod.ride.Handling.step(s, c, -1, 1, false);
            assertTrue(s.vf < -0.2 && s.vf >= -0.35, n + " reverse " + s.vf);
            assertTrue(s.yaw > 0, n + " reversing with A swings the nose right");
            assertTrue(to1 / 20.0 >= 0 && prevTo1 >= 0, "");
        }
        // the quick cars are quicker: the formula car beats the GT beats the convertible off the line
        java.util.function.ToIntFunction<com.beckytidus.girlfriendmod.ride.Handling.Spec> t = c -> {
            var s = new com.beckytidus.girlfriendmod.ride.Handling.State();
            int i = 0;
            while (s.vf < 0.9 && i < 400) { com.beckytidus.girlfriendmod.ride.Handling.step(s, c, 1, 0, false); i++; }
            return i;
        };
        assertTrue(t.applyAsInt(com.beckytidus.girlfriendmod.ride.Handling.FORMULA) < t.applyAsInt(com.beckytidus.girlfriendmod.ride.Handling.GT));
        assertTrue(t.applyAsInt(com.beckytidus.girlfriendmod.ride.Handling.GT) < t.applyAsInt(com.beckytidus.girlfriendmod.ride.Handling.CONVERTIBLE));
        // full power mid-corner in the rear-drive muscle car: the tail steps out a little, it doesn't spin
        var m = new com.beckytidus.girlfriendmod.ride.Handling.State();
        m.vf = com.beckytidus.girlfriendmod.ride.Handling.MUSCLE.top() * 0.45;
        double most = 0;
        for (int i = 0; i < 40; i++) { com.beckytidus.girlfriendmod.ride.Handling.step(m, com.beckytidus.girlfriendmod.ride.Handling.MUSCLE, 1, 1, false); most = Math.max(most, m.slip); }
        assertTrue(most > 0.002 && most < 0.2, "muscle car power oversteer " + most);
        assertTrue(Math.abs(Math.toDegrees(Math.atan2(m.vs, m.vf))) < 30, "muscle car doesn't spin under power");
        // every sliding car kind has numbers; the van, the semi and the tractor don't use this
        for (int k : new int[]{0, 1, 3, 7, 9, 10}) assertTrue(com.beckytidus.girlfriendmod.ride.Handling.forKind(k) != null, "kind " + k);
        for (int k : new int[]{2, 4, 5, 6, 8}) assertTrue(com.beckytidus.girlfriendmod.ride.Handling.forKind(k) == null, "kind " + k);
        assertTrue(H != null);
    }

    @Test
    void inTheCityWorldSheLivesInTheCity() throws java.io.IOException {
        // her lines about places are for real places (a district / the city / airport / beach / club / garage), PG and
        // nothing about survival chores
        for (String id : com.beckytidus.girlfriendmod.city.Here.placeIds())
            assertTrue(java.util.Set.of("city", "airport", "beach", "club", "garage").contains(id) || Districts.kind(id) != null, "no such place: " + id);
        assertTrue(com.beckytidus.girlfriendmod.city.Here.placeIds().size() >= 25, "places she talks about");
        for (String l : com.beckytidus.girlfriendmod.city.Here.aboutLines()) {
            String low = l.toLowerCase(java.util.Locale.ROOT);
            for (String bad : new String[]{"torch", "mining", "beef", "build a", "creeper", "zombie"}) assertFalse(low.contains(bad), l);
        }
        // the survival chores check for the city world: harvesting, picking flowers, torches (two kinds), the dusk
        // "far from home" worry, dinner's shopping list, and her idle talk
        String src = "src/main/java/com/beckytidus/girlfriendmod/";
        java.util.Map<String, Integer> want = java.util.Map.of("interaction/GatherGoal.java", 1, "interaction/Helper.java", 1, "interaction/Extras.java", 2,
            "interaction/Meals.java", 1, "entity/GirlFriendEntity.java", 3);
        for (var e : want.entrySet()) {
            String code = java.nio.file.Files.readString(java.nio.file.Path.of(src + e.getKey()));
            int n = code.split("Here\\.cityWorld\\(", -1).length - 1;
            assertTrue(n >= e.getValue(), e.getKey() + " checks for the city world " + n + " times, want " + e.getValue());
        }
    }

    @Test
    void everySceneThatNeedsFurnitureCanSetItUpAnywhere() throws java.io.IOException {
        // a scene with a couch / beds / a long table... works on a city street too: she sets the furniture up (the right
        // number of pieces in the right shape) and only the pool edge and the hot spring (they need water) can't be
        String base = "src/main/resources/girlfriend-mod-content/";
        int anchored = 0;
        java.util.Set<String> cant = new java.util.TreeSet<>();
        for (var e : json(base + "interactions/index.json").getAsJsonArray("files")) {
            var def = com.beckytidus.girlfriendmod.interaction.InteractionDef.parse(e.getAsString(), json(base + "interactions/" + e.getAsString() + ".json"));
            var a = def.anchor;
            if (a == null) continue;
            anchored++;
            if (!com.beckytidus.girlfriendmod.interaction.SetUp.canSetUp(a)) {
                cant.add(e.getAsString());
                continue;
            }
            String b = a.block;
            boolean known = b.equals("#minecraft:beds") || b.equals("#minecraft:stairs") || b.equals("#minecraft:slabs") || b.startsWith("minecraft:")
                || b.startsWith("girlfriend-mod:") && java.nio.file.Files.exists(java.nio.file.Path.of("src/main/resources/assets/girlfriend-mod/blockstates/" + b.substring(15) + ".json"));
            assertTrue(known, e.getAsString() + ": no block to set up for " + b);
            int[][] pieces = com.beckytidus.girlfriendmod.interaction.SetUp.pieces(a);
            int want = Math.max(a.minLength, a.doubleBed ? 2 : 1) * a.minDepth;
            assertEquals(want, pieces.length, e.getAsString() + " pieces");
            assertArrayEquals(new int[]{0, 0}, pieces[0], e.getAsString() + " starts at the first piece");
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (int[] q : pieces) assertTrue(seen.add(q[0] + "," + q[1]), e.getAsString() + " pieces overlap");
        }
        assertTrue(anchored >= 40, "scenes with furniture: " + anchored);
        assertEquals(java.util.Set.of("hot_spring", "pool_edge"), cant);
        var two = com.beckytidus.girlfriendmod.interaction.InteractionDef.parse("x", com.google.gson.JsonParser.parseString(
            "{\"anchor\":{\"block\":\"girlfriend-mod:picnic_blanket\",\"double\":true,\"min_depth\":2}}").getAsJsonObject());
        assertEquals(4, com.beckytidus.girlfriendmod.interaction.SetUp.pieces(two.anchor).length, "a 2x2 square");
        var table = com.beckytidus.girlfriendmod.interaction.InteractionDef.parse("x", com.google.gson.JsonParser.parseString(
            "{\"anchor\":{\"block\":\"girlfriend-mod:dinner_table\",\"min_length\":3}}").getAsJsonObject());
        assertEquals(3, com.beckytidus.girlfriendmod.interaction.SetUp.pieces(table.anchor).length, "a long table");
    }

    @Test
    void onlyTheSameHerSharesTheProfile() {
        var P = com.beckytidus.girlfriendmod.util.HerProfile.class;
        var tag = new net.minecraft.nbt.CompoundTag();
        var saved = new com.beckytidus.girlfriendmod.util.HerProfile.Saved("soul-a", 5000L, tag);
        // the same her: catches up when the profile is newer, otherwise saves to it
        assertEquals(com.beckytidus.girlfriendmod.util.HerProfile.Step.CATCH_UP, com.beckytidus.girlfriendmod.util.HerProfile.decide(saved, "soul-a", 1000L));
        assertEquals(com.beckytidus.girlfriendmod.util.HerProfile.Step.SAVE, com.beckytidus.girlfriendmod.util.HerProfile.decide(saved, "soul-a", 4000L));
        // another girl (another soul, or one from before profiles with a fresh one): never overwrites it, never becomes it
        assertEquals(com.beckytidus.girlfriendmod.util.HerProfile.Step.LEAVE, com.beckytidus.girlfriendmod.util.HerProfile.decide(saved, "soul-b", 0L));
        // no profile yet: she starts it
        assertEquals(com.beckytidus.girlfriendmod.util.HerProfile.Step.SAVE, com.beckytidus.girlfriendmod.util.HerProfile.decide(null, "soul-b", 0L));
    }

    @Test
    void onASmallMapNoPlaceIsBuiltOnTopOfAnother() {
        // (the newer places once all fell through to the bridge's spot: built over each other, and over the bridge)
        var every = com.beckytidus.girlfriendmod.city.Districts.everything();
        for (int span : new int[]{256, 384, 512}) {
            java.util.List<String> clashes = new java.util.ArrayList<>();
            int[][] box = new int[every.length][];
            for (int i = 0; i < every.length; i++) {
                var k = every[i];
                var o = com.beckytidus.girlfriendmod.city.Districts.nearCity(k.id(), 0, 0, span, 0);
                box[i] = new int[]{o.getX(), o.getZ(), o.getX() + k.w(), o.getZ() + k.d()};
                // not on the city itself either
                if (box[i][0] < span && 0 < box[i][2] && box[i][1] < span && 0 < box[i][3]) clashes.add(k.id() + " on the city");
            }
            for (int i = 0; i < every.length; i++)
                for (int j = i + 1; j < every.length; j++)
                    if (box[i][0] < box[j][2] + 10 && box[j][0] < box[i][2] + 10 && box[i][1] < box[j][3] + 10 && box[j][1] < box[i][3] + 10)
                        clashes.add(every[i].id() + " / " + every[j].id());
            assertTrue(clashes.isEmpty(), "span " + span + ": " + clashes);
        }
    }

    @Test
    void theOutletMallsLoopIsOneShape() {
        var M = com.beckytidus.girlfriendmod.city.OutletMall.class;
        double loop = com.beckytidus.girlfriendmod.city.OutletMall.LOOP;
        // going round the loop and back: every spot's (s, d) gives the spot again
        for (double s = 0; s < loop; s += 3.7)
            for (double d : new double[]{-30, -7, 0, 7, 30, 60}) {
                double[] p = com.beckytidus.girlfriendmod.city.OutletMall.point(s, d);
                double[] sd = com.beckytidus.girlfriendmod.city.OutletMall.loop(p[0], p[1]);
                assertEquals(d, sd[1], 0.01, "d at s=" + s);
                assertEquals(s, sd[0], 0.01, "s at s=" + s + " d=" + d);
                if (d >= -31 && d <= 7 + 1 + 24 + 56 + 6) {
                    assertTrue(p[0] >= 0 && p[0] < com.beckytidus.girlfriendmod.city.OutletMall.W && p[1] >= 0 && p[1] < com.beckytidus.girlfriendmod.city.OutletMall.D, "inside the mall's square: s=" + s + " d=" + d);
                }
            }
        // the anchors and the entrances never overlap, and everything is on the loop
        double[][] an = {{40, 150}, {220, 320}};
        for (double e : new double[]{185, 16}) for (double[] a : an) assertTrue(e + 7 < a[0] || e - 7 > a[1], "entrance " + e + " clear of the anchors");
        // the food court sits inside the loop, clear of the inner shops
        for (int x = 315; x <= 405; x += 5) for (int z = 186; z <= 254; z += 4)
            assertTrue(com.beckytidus.girlfriendmod.city.OutletMall.loop(x, z)[1] < -(7 + 1 + 24), "food court at " + x + "," + z + " is behind the inner shops");
    }

    @Test
    void metallicAndSequinsShine() {
        var C = com.beckytidus.girlfriendmod.item.Clothing.class;
        assertTrue(com.beckytidus.girlfriendmod.item.Clothing.PATTERNS.contains("metallic"));
        assertTrue(com.beckytidus.girlfriendmod.item.Clothing.PATTERNS.contains("sequins"));
        int gold = 0xE0B040;
        // down the front of her body (u 20..28, v 20..32): the sky high up, a dark horizon across the middle, ground below
        int sky = com.beckytidus.girlfriendmod.item.Clothing.metallicShade(gold, 205, 25.0, 21.5);
        int horizon = com.beckytidus.girlfriendmod.item.Clothing.metallicShade(gold, 205, 25.0, 26.3);
        int ground = com.beckytidus.girlfriendmod.item.Clothing.metallicShade(gold, 205, 25.0, 30.5);
        java.util.function.IntUnaryOperator lum = c -> ((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF);
        assertTrue(lum.applyAsInt(sky) > lum.applyAsInt(horizon) * 2, "the sky is far brighter than the horizon line");
        assertTrue(lum.applyAsInt(ground) > lum.applyAsInt(horizon), "the ground is lighter than the horizon");
        // the hard highlight down the front is near white but still gold; everywhere stays gold (red > green > blue)
        int spec = com.beckytidus.girlfriendmod.item.Clothing.metallicShade(gold, 205, 20.0 + 8 * 0.3, 21.5);
        assertTrue(lum.applyAsInt(spec) > lum.applyAsInt(sky), "the highlight is the brightest");
        for (int c : new int[]{sky, horizon, ground, spec})
            assertTrue(((c >> 16) & 0xFF) >= ((c >> 8) & 0xFF) && ((c >> 8) & 0xFF) > (c & 0xFF), Integer.toHexString(c) + " is still gold");
        // sequins: neighbouring discs differ, some flash bright, there's a dark rim
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        int bright = 0, dark = 0;
        for (double fx = 20; fx < 28; fx += 0.5)
            for (double fy = 20; fy < 32; fy += 0.5) {
                int c = com.beckytidus.girlfriendmod.item.Clothing.sequinShade(gold, 205, fx + 0.25, fy + 0.25);
                seen.add(c);
                if (lum.applyAsInt(c) > 600) bright++;
                if (lum.applyAsInt(com.beckytidus.girlfriendmod.item.Clothing.sequinShade(gold, 205, fx + 0.02, fy + 0.25)) < lum.applyAsInt(c)) dark++;
            }
        assertTrue(seen.size() > 40, "sequins catch the light differently: " + seen.size());
        assertTrue(bright >= 4, "a few flash: " + bright);
        assertTrue(dark > 150, "their rims are darker: " + dark);
        var p = new com.beckytidus.girlfriendmod.item.Clothing.Piece("tshirt", gold, 0xFFFFFF, "solid");
        assertEquals(gold, com.beckytidus.girlfriendmod.item.Clothing.withPattern(p, "metallic").color(), "metallic keeps her colour");
    }

    @Test
    void noClothesHaveTheStrayTriangleByHerShoulder() throws Exception {
        // briefs() once drew the left leg's gusset at the top corner of her body's front (y 160 instead of 416): a little
        // triangle of fabric by her shoulder. Find that exact shape in any picture.
        var bad = new java.util.ArrayList<String>();
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/assets/girlfriend-mod/textures/clothes"))) {
            for (var f : files.filter(p -> p.toString().endsWith(".png")).sorted().toList()) {
                var im = javax.imageio.ImageIO.read(f.toFile());
                if (im == null || im.getWidth() != 512) continue;
                java.util.function.BiPredicate<Integer, Integer> on = (x, y) -> ((im.getRGB(x, y) >>> 24) & 0xFF) > 0;
                boolean tri = on.test(161, 160) && on.test(166, 160) && on.test(161, 163) && on.test(163, 161) && on.test(160, 165)
                    && !on.test(174, 160) && !on.test(172, 161) && !on.test(166, 165) && !on.test(165, 166) && !on.test(163, 167);
                if (tri) bad.add(f.getFileName().toString());
            }
        }
        assertTrue(bad.isEmpty(), "stray triangle by her shoulder in " + bad);
    }

    @Test
    void theGymSetsCoverHerAndKeepTheirTrim() throws Exception {
        // (a pair of short shorts once left the round shapes of her rear bare: they take their picture from her low back
        // and the tops of the backs of her legs; and white trim came out tinted, because the game recolours anything grey)
        String[] gym = {"scrunch_dolphin_set", "scrunch_biker_set", "retro_booty_shorts", "seamless_leggings_set", "zip_jacket_gym_set",
            "oversized_hoodie_set", "puffer_leggings_set", "denim_jacket_skirt", "off_shoulder_knit_dress",
            "halter_crop_biker_set", "laceup_slit_gown", "floral_pajama_romper", "fitted_top_skinny_jeans", "zip_long_sleeve_set"};
        for (String id : gym) {
            var im = javax.imageio.ImageIO.read(new java.io.File("src/main/resources/assets/girlfriend-mod/textures/clothes/" + id + ".png"));
            assertNotNull(im, id);
            int k = im.getWidth() / 64;
            // her rear: low back of her torso, the tops of the backs of both legs, every pixel covered
            int[][] rects = {{32, 27, 40, 32}, {12, 20, 16, 25}, {28, 52, 32, 57}};
            for (int[] r : rects)
                for (int y = r[1] * k; y < r[3] * k; y++)
                    for (int x = r[0] * k; x < r[2] * k; x++)
                        assertEquals(255, (im.getRGB(x, y) >>> 24) & 0xFF, id + " leaves her rear bare at " + x + "," + y);
            // her bust: both cups covered, from above them to the band under them
            for (float[] cup : new float[][]{{178.5f, 193f}, {205.5f, 193f}})
                for (int y = (int) (cup[1] - 10); y <= cup[1] + 10; y++)
                    for (int x = (int) (cup[0] - 11); x <= cup[0] + 11; x++) {
                        float ex = (x + 0.5f - cup[0] * k / 8f) / (11f * k / 8f), ey = (y + 0.5f - cup[1] * k / 8f) / (10f * k / 8f);
                        if (ex * ex + ey * ey <= 1) assertEquals(255, (im.getRGB(x * k / 8, y * k / 8) >>> 24) & 0xFF, id + " leaves her bust uncovered at " + x + "," + y);
                    }
        }
        // the white trim stays white: enough bright pixels the game won't tint
        for (String id : new String[]{"scrunch_dolphin_set", "scrunch_biker_set", "zip_jacket_gym_set"}) {
            var im = javax.imageio.ImageIO.read(new java.io.File("src/main/resources/assets/girlfriend-mod/textures/clothes/" + id + ".png"));
            int kept = 0, tinted = 0;
            for (int y = 0; y < im.getHeight(); y++)
                for (int x = 0; x < im.getWidth(); x++) {
                    int p = im.getRGB(x, y), a = (p >>> 24) & 0xFF, r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (a == 0 || r < 170) continue;
                    if (Math.abs(r - g) < 4 && Math.abs(g - b) < 4) tinted++;
                    else kept++;
                }
            assertTrue(kept > 800, id + " white trim kept: " + kept + " (tinted bright pixels: " + tinted + ")");
        }
        // and they're in the wardrobe
        String idx = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/girlfriend-mod-content/clothes/index.json"));
        for (String id : gym) assertTrue(idx.contains("\"" + id + "\""), id + " not in the clothes index");
    }

    @Test
    void gymDaysComeAboutEveryOtherDay() {
        int yes = 0, runs = 0, longest = 0;
        for (long d = 0; d < 1000; d++) {
            boolean g = com.beckytidus.girlfriendmod.interaction.GymDay.gymDay(d);
            assertEquals(g, com.beckytidus.girlfriendmod.interaction.GymDay.gymDay(d)); // the same all day
            if (g) yes++;
            runs = g ? 0 : runs + 1;
            longest = Math.max(longest, runs);
        }
        assertTrue(yes > 400 && yes < 600, "gym days " + yes + "/1000");
        assertTrue(longest < 12, "a gap of " + longest + " days without one");
    }

    @Test
    void herSmoothBellyHasNoCornersAndKeepsHerShape() {
        var FS = com.beckytidus.girlfriendmod.content.FigureShapes.class;
        var nat = new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(1f, 1f, 1f, 1f, 0);
        var smooth = new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(1f, 1f, 1f, 1f, 1);
        // the same at her chest and at her hips (her arms, thighs and clothes still meet her where they did)
        for (float y : new float[]{0f, 2f, 4f, 11.75f, 12f}) assertEquals(com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y, nat),
            com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y, smooth), 0.05f, "y=" + y);
        // a narrow waist, but not narrower than she is now
        float minS = 99, minN = 99, kinkS = 0, kinkN = 0, h = 0.01f;
        float[] prevSlope = {Float.NaN, Float.NaN};
        for (int k = 0; k < 1199; k++) {
            float y = k * h;
            float ws = com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y, smooth), wn = com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y, nat);
            minS = Math.min(minS, ws);
            minN = Math.min(minN, wn);
            float ss = (com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y + h, smooth) - ws) / h, sn = (com.beckytidus.girlfriendmod.client.parts.FigureModel.width(y + h, nat) - wn) / h;
            if (!Float.isNaN(prevSlope[0])) {
                kinkS = Math.max(kinkS, Math.abs(ss - prevSlope[0]));
                kinkN = Math.max(kinkN, Math.abs(sn - prevSlope[1]));
            }
            prevSlope[0] = ss;
            prevSlope[1] = sn;
        }
        assertTrue(minS >= minN - 0.01f && minS < 7f, "waist " + minS + " vs " + minN);
        // no corners: the curve's slope never jumps (as-is has its corners, which is how this test knows the difference)
        assertTrue(kinkS < 0.3f, "smooth waist has a corner: " + kinkS);
        assertTrue(kinkN > 1f, "the as-is waist should still have its corners: " + kinkN);
        // rounded corners: symmetric, her middle untouched, more at the edges; none at her chest, all of it under it
        float[] fr = com.beckytidus.girlfriendmod.content.FigureShapes.FRONT_ROUND, br = com.beckytidus.girlfriendmod.content.FigureShapes.BACK_ROUND;
        assertEquals(8, fr.length);
        assertEquals(8, br.length);
        for (int i = 0; i < 4; i++) {
            assertEquals(fr[i], fr[7 - i], 1e-6);
            assertEquals(br[i], br[7 - i], 1e-6);
            if (i > 0) assertTrue(fr[i - 1] >= fr[i] && br[i - 1] >= br[i]);
        }
        assertEquals(0f, fr[3], 1e-6);
        assertTrue(fr[0] > 0.5f && fr[0] < 1.0f, "corner " + fr[0]);
        assertEquals(0f, com.beckytidus.girlfriendmod.content.FigureShapes.bellyBlend(2.5f), 1e-6);
        assertEquals(1f, com.beckytidus.girlfriendmod.content.FigureShapes.bellyBlend(5f), 1e-6);
        assertEquals(2, com.beckytidus.girlfriendmod.content.FigureShapes.BELLY.length);
        assertEquals(1, com.beckytidus.girlfriendmod.content.FigureShapes.clampBelly(-1));
    }

    @Test
    void stationNameBoardsFitOnTheirPlatforms() {
        // (a board wider than the platform stood on the roof like a black wall)
        String[] names = {"Central Station", "Coral Bay", "Snowpeak", "Neon City", "Old Town", "Maplewood Heights Village", "Supercalifragilisticexpialidocious",
            "  Twin   Pines  ", "  Old   Town  ", "A", "Lakeside Marina and Boardwalk"};
        for (String n : names) {
            String t = com.beckytidus.girlfriendmod.city.Railway.boardText(n);
            assertFalse(t.isBlank(), n);
            int w = com.beckytidus.girlfriendmod.city.Districts.textWidthForTests(t) + 5;
            assertTrue(w <= com.beckytidus.girlfriendmod.city.Railway.BOARD_MAX + 1, n + " -> " + t + " is " + w + " wide");
            assertTrue(com.beckytidus.girlfriendmod.city.Railway.BOARD_MAX < 2 * com.beckytidus.girlfriendmod.city.Railway.PLATFORM);
            assertFalse(t.endsWith(" "), n);
        }
        assertEquals("Central", com.beckytidus.girlfriendmod.city.Railway.boardText("Central Station"));
        assertEquals("Coral Bay", com.beckytidus.girlfriendmod.city.Railway.boardText("Coral Bay"));
        assertEquals("Snowpeak", com.beckytidus.girlfriendmod.city.Railway.boardText("Snowpeak"));
        assertEquals("Old Town", com.beckytidus.girlfriendmod.city.Railway.boardText("  Old   Town  "));
        // a name that fits stays whole
        for (String n : names) {
            String whole = n.trim().replaceAll("\\s+", " ");
            if (com.beckytidus.girlfriendmod.city.Districts.textWidthForTests(whole) + 4 <= com.beckytidus.girlfriendmod.city.Railway.BOARD_MAX)
                assertEquals(whole, com.beckytidus.girlfriendmod.city.Railway.boardText(n));
        }
        // whole words are dropped before any word is cut
        String m = com.beckytidus.girlfriendmod.city.Railway.boardText("Lakeside Marina and Boardwalk");
        assertTrue("Lakeside Marina and Boardwalk".startsWith(m) && (m.length() == 29 || "Lakeside Marina and Boardwalk".charAt(m.length()) == ' '), m);
    }

    // ---------------------------------------------------------------- the countryside

    static com.beckytidus.girlfriendmod.city.Countryside.Land testLand() {
        List<com.beckytidus.girlfriendmod.city.Countryside.Feature> fs = new java.util.ArrayList<>();
        fs.add(new com.beckytidus.girlfriendmod.city.Countryside.Feature(false, 0, 0, 200, 200, 0));
        fs.add(new com.beckytidus.girlfriendmod.city.Countryside.Feature(true, 200, 100, 6000, 100, 12));
        return new com.beckytidus.girlfriendmod.city.Countryside.Land(fs, -61);
    }

    @Test
    void theLandIsFlatByPlacesAndRoadsAndRollsAwayFromThem() {
        var land = testLand();
        int pad = com.beckytidus.girlfriendmod.city.Countryside.PAD;
        // flat in a place, by it, and along the road
        for (int x = -pad + 1; x < 200 + pad; x += 7) for (int z = -pad + 1; z < 200 + pad; z += 7) assertEquals(0, land.height(x, z), "not flat by the place at " + x + "," + z);
        for (int x = 200; x < 6000; x += 13) for (int dz = -(12 + pad) + 1; dz < 12 + pad; dz += 3) assertEquals(0, land.height(x, 100 + dz), "not flat by the road at " + x);
        // away from them: hills, and real variety
        double sum = 0, sum2 = 0;
        int n = 0, most = 0, ponds = 0;
        for (int x = -4000; x < 4000; x += 40) for (int z = 800; z < 5000; z += 40) {
            int h = land.height(x, z);
            sum += h;
            sum2 += h * h;
            n++;
            most = Math.max(most, h);
            if (h < 0) ponds++;
        }
        double sd = Math.sqrt(sum2 / n - (sum / n) * (sum / n));
        assertTrue(sd > 4, "the land is too flat: spread " + sd);
        assertTrue(most > 25, "no real hills or mountains: highest " + most);
        assertTrue(ponds > 0, "no ponds anywhere");
        // the same every time, and looking only at what's near changes nothing
        var again = testLand();
        again.focus(1000, 1000, 1016, 1016);
        for (int x = 900; x < 1100; x += 3) for (int z = 900; z < 1100; z += 5) assertEquals(land.height(x, z), again.height(x, z), "different at " + x + "," + z);
        again.focus(200, 90, 216, 106);
        for (int x = 150; x < 300; x += 2) for (int z = 50; z < 160; z += 2) assertEquals(land.height(x, z), again.height(x, z), "different by the road at " + x + "," + z);
        // gentle where it isn't mountains: no step of more than two blocks between neighbours
        int steep = 0, checked = 0;
        for (int x = -3000; x < 3000; x += 9) for (int z = 400; z < 4000; z += 11) {
            if (com.beckytidus.girlfriendmod.city.Countryside.Land.mountains(x, z) > 0.05) continue;
            checked++;
            int h = land.height(x, z);
            if (Math.abs(land.height(x + 1, z) - h) > 2 || Math.abs(land.height(x, z + 1) - h) > 2) steep++;
        }
        assertTrue(checked > 1000 && steep * 200 < checked, steep + " cliffs out of " + checked);
    }

    @Test
    void theLandHasForestsFieldsFarmsteadsAndCabins() {
        var land = testLand();
        int trees = 0, crops = 0, hedges = 0;
        java.util.Set<String> kinds = new java.util.HashSet<>();
        int[] zones = new int[4];
        for (int x = -6000; x < 6000; x += 23) for (int z = 400; z < 8000; z += 29) {
            int h = land.height(x, z);
            if (h >= 0) zones[land.zone(x, z, h)]++;
            if (land.field(x, z)) {
                int c = land.crop(x, z);
                assertTrue(c >= -1 && c < 8);
                if (c < 0) hedges++;
                else crops++;
            }
        }
        for (int i = 0; i < 4; i++) assertTrue(zones[i] > 20, "hardly any of zone " + i + ": " + java.util.Arrays.toString(zones));
        assertTrue(crops > 100 && hedges > 0, "fields: " + crops + " crops, " + hedges + " hedges");
        // trees: one at most per square of the grid, never on the flat by the road or in a pond
        for (int x = -2000; x < 2000; x += 7) for (int z = 400; z < 3000; z += 7) {
            int[] t = land.tree(x, z);
            if (t == null) continue;
            trees++;
            assertTrue(Math.floorDiv(t[0], 7) == Math.floorDiv(x, 7) && Math.floorDiv(t[1], 7) == Math.floorDiv(z, 7), "a tree outside its square");
            assertTrue(land.height(t[0], t[1]) >= 0, "a tree in a pond");
            assertTrue(Math.abs(t[1] - 100) > 12 + com.beckytidus.girlfriendmod.city.Countryside.PAD, "a tree on the flat by the road");
            assertArrayEquals(t, land.tree(t[0], t[1]), "a tree isn't the same every time");
        }
        assertTrue(trees > 500, "only " + trees + " trees");
        // farmsteads and cabins, each sitting level
        int spots = 0;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int x = -8000; x < 8000; x += 384) for (int z = 400; z < 12000; z += 384) {
            var sp = land.spot(x, z);
            if (sp == null || !seen.add((long) sp.x() * 100000 + sp.z())) continue;
            spots++;
            kinds.add(sp.kind() == 0 ? "farmstead" : "cabin");
            for (int dx = 0; dx < sp.w(); dx += 3) for (int dz = 0; dz < sp.d(); dz += 3)
                assertEquals(sp.y(), land.height(sp.x() + dx, sp.z() + dz), "a " + (sp.kind() == 0 ? "farmstead" : "cabin") + " not on level ground");
        }
        assertTrue(spots >= 6 && kinds.size() == 2, spots + " farmsteads and cabins: " + kinds);
    }

    @Test
    void theRailwayRunsThroughEveryPlaceWithTwoTracksAndTwoStationsEach() {
        var plan = com.beckytidus.girlfriendmod.city.Railway.plan(railPlaces());
        assertEquals(2, plan.lines().size(), "a regional line and a high-speed line");
        assertEquals("Regional", plan.lines().get(0).name());
        assertEquals("High-Speed", plan.lines().get(1).name());
        assertTrue(plan.paths().get(1).speed > 2 * plan.paths().get(0).speed, "the high-speed train is much faster");
        for (var l : plan.lines()) {
            Set<String> seen = new HashSet<>();
            for (String st : l.stops()) assertTrue(seen.add(st), l.name() + " stops at " + st + " twice");
            assertTrue(seen.contains("city"), l.name() + " has no Central Station");
            for (var b : spreadPlaces()) assertTrue(seen.contains(b.id()), l.name() + ": " + b.id() + " has no station");
            assertFalse(seen.contains("airport") || seen.contains("beach") || seen.contains("club"), "the city's neighbours share Central Station");
        }
        assertEquals(2 * (spreadPlaces().size() + 1), plan.stations(), "two stations at every place: one on each track");
    }

    @Test
    void theTrackIsSmoothSideBySideNeverCrossesItselfAndGoesRoundPlaces() {
        var plan = com.beckytidus.girlfriendmod.city.Railway.plan(railPlaces());
        assertTrue(plan.tightest() >= 300, "the tightest curve is only " + (int) plan.tightest() + " blocks round");
        List<WorldMap.Box> places = railPlaces();
        for (int li = 0; li < 2; li++) {
            var l = plan.lines().get(li);
            var p = plan.paths().get(li);
            assertTrue(p.n > 60000, l.name() + ": track across the whole map: " + p.n);
            // a block a step, and gentle everywhere: measured over 20 blocks it never turns tighter than 280 round
            for (int i = 0; i < p.n; i++) {
                int j = (i + 1) % p.n;
                double step = Math.hypot(p.x[j] - p.x[i], p.z[j] - p.z[i]);
                assertTrue(step > 0.9 && step < 1.1, l.name() + ": a step of " + step + " at " + i);
            }
            for (int i = 0; i < p.n; i += 5) {
                int a = Math.floorMod(i - 10, p.n), c = (i + 10) % p.n;
                double ax = p.x[i] - p.x[a], az = p.z[i] - p.z[a], cx = p.x[c] - p.x[i], cz = p.z[c] - p.z[i];
                double turn = Math.abs(Math.atan2(ax * cz - az * cx, ax * cx + az * cz));
                double r = turn < 1e-9 ? 1e9 : 10 / turn;
                assertTrue(r >= 280, l.name() + ": a curve of radius " + (int) r + " at " + (int) p.x[i] + "," + (int) p.z[i]);
            }
            // it goes round every place, never through one
            for (WorldMap.Box b : places)
                for (int i = 0; i < p.n; i += 3) {
                    double dx = Math.max(Math.max(b.x0() - p.x[i], 0), p.x[i] - b.x1()), dz = Math.max(Math.max(b.z0() - p.z[i], 0), p.z[i] - b.z1());
                    assertTrue(Math.hypot(dx, dz) >= 30, l.name() + " runs " + (int) Math.hypot(dx, dz) + " from " + b.id() + " at " + (int) p.x[i] + "," + (int) p.z[i]);
                }
            // each station close by its place (the city's by its edge)
            for (int s = 0; s < l.stops().size(); s++) {
                int at = p.stopAt[s];
                String id = l.stops().get(s);
                var box = places.stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
                double dx = Math.max(Math.max(box.x0() - p.x[at], 0), p.x[at] - box.x1()), dz = Math.max(Math.max(box.z0() - p.z[at], 0), p.z[at] - box.z1());
                assertTrue(Math.hypot(dx, dz) <= 160, l.name() + "'s station for " + id + " is " + (int) Math.hypot(dx, dz) + " away from it");
                if (s > 0) assertTrue(at > p.stopAt[s - 1], l.name() + ": stops out of order");
                if (s > 0) assertTrue(at - p.stopAt[s - 1] > 2 * com.beckytidus.girlfriendmod.city.Railway.PLATFORM + 10, l.name() + ": two stations on top of each other at " + id);
            }
        }
        // the two tracks side by side all the way (the gap between them steady), and the line never comes near itself
        var a = plan.paths().get(0);
        var h = plan.paths().get(1);
        java.util.Map<Long, List<Integer>> grid = new java.util.HashMap<>();
        for (int i = 0; i < h.n; i++) grid.computeIfAbsent(cell(h.x[i], h.z[i]), k -> new java.util.ArrayList<>()).add(i);
        for (int i = 0; i < a.n; i += 7) {
            double best = Double.MAX_VALUE;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                for (int j : grid.getOrDefault(cell(a.x[i] + dx * 40, a.z[i] + dz * 40), List.of())) best = Math.min(best, Math.hypot(a.x[i] - h.x[j], a.z[i] - h.z[j]));
            assertEquals(com.beckytidus.girlfriendmod.city.Railway.TRACK_GAP, best, 1.2, "the tracks aren't side by side at " + (int) a.x[i] + "," + (int) a.z[i]);
        }
        for (int i = 0; i < h.n; i += 4)
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                for (int j : grid.getOrDefault(cell(h.x[i] + dx * 40, h.z[i] + dz * 40), List.of())) {
                    int apart = Math.min(Math.floorMod(i - j, h.n), Math.floorMod(j - i, h.n));
                    if (apart < 400) continue;
                    assertTrue(Math.hypot(h.x[i] - h.x[j], h.z[i] - h.z[j]) >= 60, "the line comes back near itself at " + (int) h.x[i] + "," + (int) h.z[i]);
                }
    }

    private static long cell(double x, double z) {
        return ((long) Math.floorDiv((int) Math.floor(x), 40) << 32) ^ (Math.floorDiv((int) Math.floor(z), 40) & 0xffffffffL);
    }

    @Test
    void theRailwaysGapIsLeftFreeOfPlaces() {
        // the lanes the line goes out and back in by, north of the city: no place within 150 of them
        double cx = 165, cz = 165;
        for (var b : allSpreadPlaces())
            for (double u : new double[]{-com.beckytidus.girlfriendmod.city.Railway.LANE_D, -com.beckytidus.girlfriendmod.city.Railway.LANE_A,
                com.beckytidus.girlfriendmod.city.Railway.LANE_A, com.beckytidus.girlfriendmod.city.Railway.LANE_C})
                for (double v = 600; v < Highways.R_OUTER + 600; v += 20) {
                    double x = cx + u, z = cz - v;
                    double dx = Math.max(Math.max(b.x0() - x, 0), x - b.x1()), dz = Math.max(Math.max(b.z0() - z, 0), z - b.z1());
                    assertTrue(Math.hypot(dx, dz) >= 150, b.id() + " is in the railway's gap");
                }
    }

    @Test
    void theTrackClimbsOverTallThingsGently() {
        var p = com.beckytidus.girlfriendmod.city.Railway.path(List.of(new com.beckytidus.girlfriendmod.city.Railway.P(0, 0), new com.beckytidus.girlfriendmod.city.Railway.P(3000, 0),
            new com.beckytidus.girlfriendmod.city.Railway.P(3000, 3000), new com.beckytidus.girlfriendmod.city.Railway.P(0, 3000)));
        int g = -60;
        // a city with a 60-high tower block on the track, 400 along
        com.beckytidus.girlfriendmod.city.Railway.heights(p, g, i -> i >= 380 && i <= 520 ? g + 60 : Integer.MIN_VALUE);
        for (int i = 380; i <= 520; i++) assertTrue(p.y[i] >= g + 60 + com.beckytidus.girlfriendmod.city.Railway.CLEAR - 1, "clears the tower at " + i + ": " + p.y[i]);
        assertEquals(g + com.beckytidus.girlfriendmod.city.Railway.UP, p.y[2000], 0.01, "back down to the viaduct's height in the country");
        for (int i = 0; i < p.n; i++) {
            float d = Math.abs(p.y[(i + 1) % p.n] - p.y[i]);
            assertTrue(d <= 1, "a step of " + d + " at " + i);
        }
        for (int i = 0; i + 16 < p.n; i++) assertTrue(Math.abs(p.y[i + 16] - p.y[i]) <= 3, "too steep at " + i);
        // nothing ever goes up past the cap
        com.beckytidus.girlfriendmod.city.Railway.heights(p, g, i -> i == 100 ? g + 400 : Integer.MIN_VALUE);
        for (int i = 0; i < p.n; i++) assertTrue(p.y[i] <= g + com.beckytidus.girlfriendmod.city.Railway.MAX_UP);
    }

    @Test
    void trainsKeepTheirTimetable() {
        var p = com.beckytidus.girlfriendmod.city.Railway.path(List.of(new com.beckytidus.girlfriendmod.city.Railway.P(0, 0), new com.beckytidus.girlfriendmod.city.Railway.P(3000, 0),
            new com.beckytidus.girlfriendmod.city.Railway.P(3000, 3000), new com.beckytidus.girlfriendmod.city.Railway.P(0, 3000)));
        // a run from a standstill to a standstill
        for (double d : new double[]{50, 200, 3000}) {
            double t = com.beckytidus.girlfriendmod.ride.Trains.runTime(d);
            assertEquals(d, com.beckytidus.girlfriendmod.ride.Trains.runDistance(d, t), 1e-6);
            double last = 0;
            for (double q = 0; q <= t; q += 1) {
                double x = com.beckytidus.girlfriendmod.ride.Trains.runDistance(d, q);
                assertTrue(x >= last - 1e-9 && x - last <= com.beckytidus.girlfriendmod.ride.Trains.SPEED + 1e-6, "smooth: " + d + " at " + q);
                last = x;
            }
        }
        var tt = com.beckytidus.girlfriendmod.ride.Trains.timetable(p);
        Set<Integer> stoppedAt = new HashSet<>();
        double prev = com.beckytidus.girlfriendmod.ride.Trains.where(p, 0, 0)[0];
        for (long t = 1; t < (long) tt.period() + 10; t++) {
            double[] w = com.beckytidus.girlfriendmod.ride.Trains.where(p, 0, t);
            double moved = ((w[0] - prev) % p.n + p.n) % p.n;
            assertTrue(moved <= com.beckytidus.girlfriendmod.ride.Trains.SPEED + 0.01, "jumped " + moved + " at " + t);
            if (w[1] >= 0) {
                stoppedAt.add((int) w[1]);
                assertEquals(0, w[2], 1e-9);
            }
            prev = w[0];
        }
        assertEquals(4, stoppedAt.size(), "stops at every station each time round");
        // the high-speed train on the same track: the same stops, never more than its top speed a tick, round much quicker
        p.speed = com.beckytidus.girlfriendmod.city.Railway.FAST_SPEED;
        com.beckytidus.girlfriendmod.ride.Trains.forgetTables();
        var fast = com.beckytidus.girlfriendmod.ride.Trains.timetable(p);
        assertTrue(fast.period() < tt.period() * 0.7, "high-speed round in " + fast.period() + " vs " + tt.period());
        double fprev = com.beckytidus.girlfriendmod.ride.Trains.where(p, 0, 0)[0];
        for (long t = 1; t < (long) fast.period(); t++) {
            double[] w = com.beckytidus.girlfriendmod.ride.Trains.where(p, 0, t);
            double moved = ((w[0] - fprev) % p.n + p.n) % p.n;
            assertTrue(moved <= com.beckytidus.girlfriendmod.city.Railway.FAST_SPEED + 0.01, "jumped " + moved + " at " + t);
            fprev = w[0];
        }
        p.speed = com.beckytidus.girlfriendmod.city.Railway.REGIONAL_SPEED;
        com.beckytidus.girlfriendmod.ride.Trains.forgetTables();
        // its trains are spread round the loop
        if (tt.trains() > 1) {
            double a = com.beckytidus.girlfriendmod.ride.Trains.where(p, 0, 5000)[0], b = com.beckytidus.girlfriendmod.ride.Trains.where(p, 1, 5000)[0];
            assertTrue(Math.abs(a - b) > 500);
        }
    }

    @Test
    void theDiningCarHasATableForTwo() throws Exception {
        var c = com.beckytidus.girlfriendmod.ride.Cabin.train();
        float y = com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_SEAT_Y;
        for (float[] seat : new float[][]{{com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_YOU_X, com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_YOU_Z},
            {com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_HER_X, com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_HER_Z}, {com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_BESIDE_X, com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_YOU_Z}}) {
            assertTrue(c.inside(seat[0], y + 1.0, seat[1]), "seat inside");
            assertTrue(y + 1.25 < com.beckytidus.girlfriendmod.ride.Cabin.TRAIN_CEIL - 0.3, "head room");
            boolean onSeat = false;
            for (var p : c.parts) {
                if (p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.MOOD || p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.STAR) continue;
                boolean over = seat[0] > p.x0() && seat[0] < p.x1() && seat[1] > p.z0() && seat[1] < p.z1();
                assertFalse(over && y + 0.3 > p.y0() && y + 0.3 < p.y1(), "a part cuts through someone sitting at " + seat[0] + "," + seat[1] + ": " + p);
                if (over && Math.abs(p.y1() - y) < 0.06) onSeat = true;
            }
            assertTrue(onSeat, "a cushion under " + seat[0] + "," + seat[1]);
        }
        // the table between you, low enough for your knees, high enough to eat at
        assertTrue(c.parts.stream().anyMatch(p -> p.x0() < 0.95 && p.x1() > 0.95 && p.z0() < 0 && p.z1() > 0 && p.y1() > y + 0.25 && p.y1() < y + 0.45), "a table");
        long glass = c.parts.stream().filter(p -> p.mode() == com.beckytidus.girlfriendmod.ride.Cabin.GLASS && (p.wall() == com.beckytidus.girlfriendmod.ride.Cabin.LEFT) && p.y0() < y + 1.0 && p.y1() > y + 1.0).count();
        assertTrue(glass >= 1, "a window by the table");
        // the dinner: everything reachable, the things he asked for
        var j = json("src/main/resources/girlfriend-mod-content/interactions/train_night.json");
        assertEquals("train", j.get("needs_ride").getAsString());
        String all = j.toString();
        for (String a : new String[]{"\"cheers\"", "\"tipsy\"", "\"hic\"", "\"sit_beside\"", "\"dinner\"", "\"feed\""}) assertTrue(all.contains(a), a);
    }

    // ---------------------------------------------------------------- her shapes (bust and rear)

    private static boolean seenBust(int n) {
        Set<String> a = new HashSet<>(), b = new HashSet<>();
        for (int i = 0; i < n; i++)
            if (!a.add(java.util.Arrays.toString(com.beckytidus.girlfriendmod.content.FigureShapes.bust(i))) || !b.add(java.util.Arrays.toString(com.beckytidus.girlfriendmod.content.FigureShapes.paintedBust(i)))) return false;
        return true;
    }

    @Test
    void herShapesAreDifferentAndStayInsideHer() {
        assertEquals(5, com.beckytidus.girlfriendmod.content.FigureShapes.BUST.length);
        assertEquals(4, com.beckytidus.girlfriendmod.content.FigureShapes.REAR.length);
        assertTrue(java.util.Arrays.asList(com.beckytidus.girlfriendmod.content.FigureShapes.REAR).contains("Heart"));
        assertEquals(0, com.beckytidus.girlfriendmod.content.FigureShapes.clampBust(5));
        assertEquals(4, com.beckytidus.girlfriendmod.content.FigureShapes.clampBust(-1));
        // full & forward: out the furthest at the front of them all, and higher than natural
        for (int i = 0; i < 4; i++) assertTrue(com.beckytidus.girlfriendmod.content.FigureShapes.bust(4)[2] > com.beckytidus.girlfriendmod.content.FigureShapes.bust(i)[2]);
        assertTrue(com.beckytidus.girlfriendmod.content.FigureShapes.bust(4)[3] < 0);
        assertTrue(seenBust(5), "bust shapes (and painted ones) all different");
        assertEquals(3, com.beckytidus.girlfriendmod.content.FigureShapes.clampRear(-1));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            assertTrue(seen.add(java.util.Arrays.toString(com.beckytidus.girlfriendmod.content.FigureShapes.bust(i))), "bust shapes all different");
            assertTrue(seen.add("r" + java.util.Arrays.toString(com.beckytidus.girlfriendmod.content.FigureShapes.rear(i))), "rear shapes all different");
            assertTrue(seen.add("p" + java.util.Arrays.toString(com.beckytidus.girlfriendmod.content.FigureShapes.paintedBust(i))), "painted bust shapes all different");
        }
        // round and perky sits higher than the heart, which is fuller low down; a perky bust sits higher than a teardrop
        assertTrue(com.beckytidus.girlfriendmod.content.FigureShapes.rear(1)[3] < com.beckytidus.girlfriendmod.content.FigureShapes.rear(2)[3]);
        assertTrue(com.beckytidus.girlfriendmod.content.FigureShapes.bust(3)[3] < com.beckytidus.girlfriendmod.content.FigureShapes.bust(2)[3]);
        // every rear shape, at every size and hip width, stays within her hips and never comes out of her front
        for (int style = 0; style < 4; style++)
            for (float rear = 0.2f; rear <= 3.0f; rear += 0.4f)
                for (float hips = 0f; hips <= 2.5f; hips += 0.5f) {
                    var shape = new com.beckytidus.girlfriendmod.client.parts.FigureModel.Shape(hips, 1f, rear, 1f);
                    float halfW = com.beckytidus.girlfriendmod.client.parts.FigureModel.width(10.2f, shape) / 2;
                    for (var sp : com.beckytidus.girlfriendmod.client.parts.FigureModel.rearLobes(shape, false, style)) {
                        assertTrue(Math.abs(sp.center()[0]) + sp.radius()[0] <= halfW + 0.35f, "style " + style + " pokes out past her hips");
                        assertTrue(sp.center()[2] - sp.radius()[2] >= -1.45f, "style " + style + " comes through her front");
                    }
                }
    }

    @Test
    void sheStaysOnThePhotoSpotAsLongAsThePictureMayWait() throws Exception {
        // (the postcard waits until everything is drawn, up to MAX_WAIT, twice that while your game catches up with you
        // two being moved there; she must still be on the spot when it's taken)
        var f = com.beckytidus.girlfriendmod.city.Sightseeing.class.getDeclaredField("HOLD_TICKS");
        f.setAccessible(true);
        int hold = f.getInt(null);
        assertTrue(hold >= 2 * com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.MAX_WAIT + 20,
            "she's held " + hold + " ticks, the picture may wait " + 2 * com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.MAX_WAIT);
    }
}
