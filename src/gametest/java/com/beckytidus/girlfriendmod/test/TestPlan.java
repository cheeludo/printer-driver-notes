package com.beckytidus.girlfriendmod.test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which tests this run does. Two settings, both from the environment:
 * <ul>
 * <li>GF_SCENES=a,b: only these (by name). A test that needs another one first gets it too (the city tests need
 * the city built).</li>
 * <li>GF_SHARD=k/n: the full run split across n machines at once; this one does part k. The stage scenes are dealt
 * out between the first two parts, the city tests (which build on each other) stay together in one part, and the
 * districts and the rest go to the others, the World Tour to a fifth, the places added on 2 December to a sixth and
 * Los Angeles to a seventh.</li>
 * </ul>
 */
final class TestPlan {
    /** Tests that build on the city (in this order), so they always run together, after city_build. */
    static final List<String> CITY = List.of("city_build", "city_casino", "city_airport", "vehicle_jet", "vehicle_muscle", "qol_travel", "fast_travel", "bar_drinks",
        "city_traffic", "car_customs", "heli_fly", "city_club", "chauffeur", "limo", "private_jet", "train", "street_race", "city_beach", "city_police", "city_courier", "city_date",
        "city_properties", "night_drive", "city_map", "city_districts", "city_streaming", "city_roads");
    /** The districts and their features: each builds its own. */
    static final List<String> DISTRICTS = List.of("new_places", "countryside", "coast", "ocean", "neon_city", "fitness_club", "coral_bay", "snowpeak", "drift_park", "downtown", "sky_planes", "theme_park", "suburbs", "makeout", "big_rigs", "street_signals",
        "industry_farms", "city_talk", "luxe_mall", "phone_apps", "sports_park", "civic_help", "real_input", "save_reload", "date_days");

    /** The places added on 2 December (big builds): a part of their own, and Los Angeles (the biggest) another. */
    static final List<String> NEW_PLACES = List.of("outlet_mall", "raceway", "new_towns");
    static final List<String> BIG = List.of("los_angeles");
    /** Her hands and feet (shaped, nail polish): small, with the 2 December places (that part has room). */
    static final List<String> HER = List.of("hands_feet", "set_up", "city_life", "arrival_curtain", "monkey");

    /** The World Tour: every mini city built and every photo spot's postcard taken (big: a part of its own). */
    static final List<String> TOUR = List.of("world_tour");

    private static final Set<String> ONLY = parseOnly();
    private static final int K, N;

    static {
        int k = 0, n = 1;
        String s = System.getenv("GF_SHARD");
        if (s != null && s.matches("\\d+/\\d+")) {
            k = Integer.parseInt(s.split("/")[0]);
            n = Math.max(1, Integer.parseInt(s.split("/")[1]));
        }
        K = k;
        N = n;
    }

    private TestPlan() {
    }

    private static Set<String> parseOnly() {
        String only = System.getenv("GF_SCENES");
        if (only == null || only.isBlank()) return Set.of();
        return Arrays.stream(only.split(",")).map(String::trim).filter(x -> !x.isEmpty()).collect(Collectors.toSet());
    }

    static boolean filtered() {
        return !ONLY.isEmpty();
    }

    /** Which part a named test belongs to when the run is split. */
    static int shardOf(String name) {
        if (N == 1) return 0;
        if (CITY.contains(name)) return 2 % N;
        if (DISTRICTS.contains(name)) return 3 % N;
        if (TOUR.contains(name)) return 4 % N;
        if (NEW_PLACES.contains(name) || HER.contains(name)) return (N >= 7 ? 5 : 3) % N;
        if (BIG.contains(name)) return (N >= 7 ? 6 : 3) % N;
        return (N >= 4 ? 2 : 1) % N; // the UI and life checks: small, they go with the city part
    }

    /** Should the named test run? */
    static boolean want(String name) {
        if (!ONLY.isEmpty()) {
            if (ONLY.contains(name)) return true;
            // the city tests need the city; "world_tour_paris" runs the World Tour for just that city
            if (name.equals("world_tour") && !tourOnly().isEmpty()) return true;
            return name.equals("city_build") && ONLY.stream().anyMatch(CITY::contains);
        }
        return shardOf(name) == K;
    }

    /** Should the stage scene at this position (in the list of all of them) run? */
    static boolean wantStage(String id, int index) {
        if (!ONLY.isEmpty()) return ONLY.contains(id);
        if (N == 1) return true;
        return index % Math.min(2, N) == K; // parts 0 and 1 share the stage scenes
    }

    /** The World Tour cities asked for by name ("world_tour_paris" gives "paris"), or none (all of them). */
    static Set<String> tourOnly() {
        return ONLY.stream().filter(x -> x.startsWith("world_tour_")).map(x -> x.substring("world_tour_".length())).collect(Collectors.toSet());
    }

    /** Names in the list that start with this ("monkey_44" asks for the random player with seed 44 only). */
    static java.util.List<String> namedLike(String prefix) {
        return ONLY.stream().filter(x -> x.startsWith(prefix)).map(x -> x.substring(prefix.length())).sorted().toList();
    }

    /** "debug_render" in the list: pictures are taken twice, the second after the renderer rebuilds everything. */
    static boolean debugRender() {
        return ONLY.contains("debug_render");
    }

    /** "world_export" alone: build everything into one world and save it as a zip (the world-map workflow), nothing else. */
    static boolean exportOnly() {
        return ONLY.equals(Set.of("world_export"));
    }

    static int part() {
        return K;
    }

    static String describe() {
        return (ONLY.isEmpty() ? "all" : "only " + ONLY) + ", part " + K + "/" + N;
    }
}
