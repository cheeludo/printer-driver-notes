package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Her sense of where she is in a built world (the city, the districts, the towns, the World Tour): she talks about the
 * place you're in and the places you could go, and leaves the survival chores (torches, harvesting, picking the
 * flowers out of the planters, asking for raw beef) to survival worlds.
 */
public final class Here {
    private Here() {}

    /** A world with the city (or at least three built places) in it. */
    public static boolean cityWorld(Level level) {
        if (!(level instanceof ServerLevel sl) || !level.dimension().equals(Level.OVERWORLD)) return false;
        return cityWorld(sl.getServer());
    }

    private static Path cachedRoot;
    private static long cachedAt;
    private static boolean cached;
    /** For tests: make every world count as a city world (or not), null for the real answer. */
    public static Boolean forceForTest;

    public static boolean cityWorld(MinecraftServer server) {
        if (forceForTest != null) return forceForTest;
        Path root = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        long now = System.currentTimeMillis();
        if (!root.equals(cachedRoot) || now - cachedAt > 30_000) {
            cachedRoot = root;
            cachedAt = now;
            cached = CityLife.place(server) != null || WorldMap.boxes(server).size() >= 3;
        }
        return cached;
    }

    /** The id of the place at a spot ("city", "mall", "losangeles", "beach"...), or null out in the open. */
    public static String placeAt(MinecraftServer server, BlockPos p) {
        String best = null;
        int bestArea = Integer.MAX_VALUE;
        for (WorldMap.Box b : WorldMap.boxes(server)) {
            if (!b.hits(p.getX(), p.getZ(), p.getX() + 1, p.getZ() + 1, 12)) continue;
            int area = (b.x1() - b.x0()) * (b.z1() - b.z0());
            if (area < bestArea) { // the smallest one (the club inside the city is the club)
                bestArea = area;
                best = b.id();
            }
        }
        return best;
    }

    /** What she calls a place ("the Luxe mall", "the city"). */
    public static String nameOf(String id) {
        if (id == null) return "here";
        return switch (id) {
            case "city" -> "the city";
            case "airport" -> "the airport";
            case "beach" -> "the beach";
            case "club" -> "the club";
            case "garage" -> "the garage";
            default -> {
                Districts.Kind k = Districts.kind(id);
                yield k != null ? k.building() : id.replace('_', ' ');
            }
        };
    }

    /** Things she says about a place while you're there. */
    static final Map<String, List<String>> ABOUT = Map.ofEntries(
        Map.entry("city", List.of("I love the city at night~ all the lights.", "Let's get coffee somewhere downtown?", "So many places to go... take me somewhere fun?",
            "Wanna go up to the penthouse later? The view's the best.", "Hold my hand? I don't want to lose you in the crowd~")),
        Map.entry("airport", List.of("Where are we flying? Somewhere warm, please~", "I love airports. Everyone's going somewhere.", "Window seat's mine~")),
        Map.entry("beach", List.of("Sun, sand and you~ perfect.", "Race you to the water!", "Put some sunscreen on my back?")),
        Map.entry("club", List.of("Dance with me!", "The music's so loud~ *leans close* I said you look good tonight!", "One more song, then we go?")),
        Map.entry("garage", List.of("Which car are we taking today?", "Your cars are so pretty... almost as pretty as me~", "Let's go for a drive~")),
        Map.entry("mall", List.of("Shopping!! Carry my bags? ♥", "Ooh, that boutique... just a peek?", "Let's get something matching~")),
        Map.entry("outlets", List.of("Outlet deals~ I'm going to find so much.", "The food court's calling us.", "Hold this? *hands you three bags*")),
        Map.entry("vegas", List.of("Feeling lucky? I am~", "The fountains are so pretty at night.", "That little chapel's cute... just saying~")),
        Map.entry("losangeles", List.of("Palm trees everywhere~ I love it here.", "Let's drive down the boulevard with the windows down.", "Sunset at the pier later?")),
        Map.entry("hills", List.of("Take my picture by the big sign!", "Find my star on the walk~ (there isn't one yet)", "Movie night at the palace?")),
        Map.entry("newyork", List.of("The screens are so bright!", "A taxi ride with you~", "Let's see the statue up close.")),
        Map.entry("raceway", List.of("Go fast! But come back to me~", "I'll be in the stands cheering for you!", "Take me for a lap? Please?")),
        Map.entry("driftpark", List.of("Sideways again? I love it!", "Show me a big drift~", "*covers her ears* So loud! Do it again!")),
        Map.entry("themepark", List.of("Rollercoaster first!", "Win me a plushie?", "The ferris wheel at the end. That's our ride~")),
        Map.entry("museum", List.of("The dinosaurs are huge!", "The gem hall is so sparkly~", "Walk me round slowly? I want to see everything.")),
        Map.entry("sports", List.of("Let's play something! I'll go easy on you~", "Wanna shoot some hoops?", "I'll cheer, you play~")),
        Map.entry("gym", List.of("Spot me?", "Workout date~ then smoothies.", "*stretches* Okay, I'm ready. Are you?")),
        Map.entry("neon", List.of("Everything glows here~", "Neon looks good on you.", "Let's get noodles from a stall?")),
        Map.entry("coralbay", List.of("The water's so clear here~", "Snorkel with me?", "I could stay on this island forever.")),
        Map.entry("snowpeak", List.of("It's cold! Hold me~", "Hot cocoa by the fire?", "Snowball fight! *already throwing*")),
        Map.entry("sunsetshores", List.of("The boardwalk at sunset~ perfect.", "Ride the big wheel with me!", "Ice cream on the pier?")),
        Map.entry("harbor", List.of("Look at all the boats~", "Let's watch the ships come in.", "Fresh fish at the market?")),
        Map.entry("downtown", List.of("Coffee date downtown?", "So many tall buildings~", "Let's people-watch for a bit.")),
        Map.entry("suburbs", List.of("Cute houses here~ which one would be ours?", "It's so quiet. I like it.", "Walk me round the block?")),
        Map.entry("altenburg", List.of("It's like a fairytale town~", "Walk the wall with me?", "Let's find a little bakery.")),
        Map.entry("oakridge", List.of("A college town~ study date?", "I'd be the cutest student here.", "Library, then the cafe?")),
        Map.entry("dustwater", List.of("It's so hot out here~", "Cowboy date? Yeehaw~", "Look how far you can see.")),
        Map.entry("farmland", List.of("Fresh air~ and cows!", "Let's pick some strawberries.", "Tractor ride? Please?"))
    );

    /** The places she has her own lines for. */
    public static java.util.Set<String> placeIds() {
        return ABOUT.keySet();
    }

    /** Every line she has about the places. */
    public static List<String> aboutLines() {
        List<String> all = new java.util.ArrayList<>(ANYWHERE);
        ABOUT.values().forEach(all::addAll);
        return all;
    }

    /** Out and about in the city world (no particular place). */
    static final List<String> ANYWHERE = List.of("Let's go out tonight~ just the two of us.", "Take me somewhere fun in town?", "Drive me somewhere pretty?",
        "Want to grab food somewhere? I'm craving something sweet~", "I like exploring this place with you.");

    /** Something she'd say right where you are (null when there's nothing special here). */
    public static String lineHere(MinecraftServer server, BlockPos p, RandomSource r) {
        String id = placeAt(server, p);
        if (id == null) return null;
        List<String> about = ABOUT.get(id);
        if (about != null && r.nextInt(3) > 0) return about.get(r.nextInt(about.size()));
        return suggestion(server, id, r);
    }

    /** "We should go to ..." a place in this world other than where you are. */
    public static String suggestion(MinecraftServer server, String notHere, RandomSource r) {
        List<WorldMap.Box> boxes = WorldMap.boxes(server).stream().filter(b -> !b.id().equals(notHere)).toList();
        if (boxes.isEmpty()) return ANYWHERE.get(r.nextInt(ANYWHERE.size()));
        String there = nameOf(boxes.get(r.nextInt(boxes.size())).id());
        String[] lines = {"We should go to " + there + " sometime~", "Take me to " + there + "? Pretty please?", "I keep thinking about " + there + "... date?",
            "What's at " + there + "? Let's go find out~"};
        return lines[r.nextInt(lines.length)];
    }
}
