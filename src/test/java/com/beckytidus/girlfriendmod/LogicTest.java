package com.beckytidus.girlfriendmod;

import com.beckytidus.girlfriendmod.city.LuxeMall;
import com.beckytidus.girlfriendmod.city.Sports;
import com.beckytidus.girlfriendmod.city.SportsPark;
import com.beckytidus.girlfriendmod.city.StreetTraffic;
import com.beckytidus.girlfriendmod.city.WorldTour;
import com.beckytidus.girlfriendmod.city.WorldMap;
import com.beckytidus.girlfriendmod.city.Districts;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
                // a road that starts just inside this place's edge, at the middle of a side
                int mid = l.alongX() ? (b.z0() + b.z1()) / 2 : (b.x0() + b.x1()) / 2;
                if (l.fixed() != mid) continue;
                int start = l.a();
                if (l.alongX() ? (start == b.x0() + 2 || start == b.x1() - 2) : (start == b.z0() + 2 || start == b.z1() - 2)) reached = true;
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
}
