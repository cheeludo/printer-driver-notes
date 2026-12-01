package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Date days in the other cities: on days that aren't gym days, she picks one of the places that's built (Coral Bay, the
 * Luxe Mall, Snowpeak, Neon City, the theme park, the hills, the museum, Vegas, the sports park, the suburbs, downtown, New York, the farm, the bridge, the drift park) and, at the right time of day for it, asks if you want to go. Yes: a
 * fade, you're both there, she's dressed for it, and the date starts. At most one ask a day.
 */
public final class DateDay {
    /**
     * One date out: the district, the date she starts there, the hours (day ticks: 0 is 6am, 6000 noon, 12000 6pm),
     * what she wears for it ("" = the date dresses her itself), what the bar says on the way, and how she asks.
     */
    public record Spot(String place, String date, int from, int to, String outfit, String going, String[] asks) {
    }

    public static final List<Spot> SPOTS = List.of(
        new Spot("coralbay", "beach_yoga", 0, 4000, "", "🌅 Off to Coral Bay~", new String[]{
            "Sunrise yoga on the beach at Coral Bay? The water's so pretty this early~",
            "Beach yoga! Come on, sleepyhead. Sand, sun, stretching... smoothies after?",
            "*holds up a yoga mat* Coral Bay. Sunrise. You and me. Yes?"}),
        new Spot("mall", "fashion_show", 4000, 10000, "", "🛍 Off to the Luxe Mall~", new String[]{
            "The Luxe Mall has new arrivals... fashion show? You can be my judge~",
            "I want to try on EVERYTHING at the mall today. Come be my audience?",
            "Shopping date! I'll model, you clap. Deal?"}),
        new Spot("snowpeak", "snow_angels", 4000, 11000, "puffer_leggings_set:E9E3DA:E9E3DA:solid;snow_boots:B08968:B08968:solid", "🏔 Off to Snowpeak~", new String[]{
            "Snow day! Let's go up to Snowpeak and make snow angels~",
            "I want to see snow. Snowpeak? I'll wear my puffy jacket~",
            "Hot cocoa weather... but first, snow angels at Snowpeak. Please?"}),
        new Spot("neon", "slow_dance", 13000, 18000, "midnight_slip_dress:1F2A4A:1F2A4A:solid;strappy_stilettos:F5E6CC:F5E6CC:solid", "🌃 Off to Neon City~", new String[]{
            "Take me out tonight? Neon City, all the lights... and a slow dance~",
            "I'm putting on my nice dress. Neon City. You're dancing with me.",
            "Night out? Neon City is so pretty after dark~"}),
        new Spot("themepark", "twirl", 5000, 11000, "denim_jacket_skirt:1D1B22:1D1B22:solid;platform_boots:2E3440:2E3440:solid", "🎢 Off to the theme park~", new String[]{
            "Theme park day! Rides, cotton candy, and you spinning me round by the carousel~",
            "I want cotton candy and a ride on the big wheel. Theme park? Pretty please?",
            "*shakes your arm* Roller coasters. Today. Let's go!"}),
        new Spot("hills", "date_picnic", 5000, 10000, "floral_sundress:F6BD60:F6BD60:solid;ballet_flats:E5989B:E5989B:solid", "🧺 Off to the hills~", new String[]{
            "I packed a picnic! Up in the hills, on the grass, just us~",
            "Sandwiches, strawberries, a blanket... picnic in the hills?",
            "It's such a nice day. Picnic date? I'll wear my sundress~"}),
        new Spot("museum", "date_walk", 3000, 9000, "off_shoulder_knit_dress:C9A98E:C9A98E:solid;ballet_flats:E5989B:E5989B:solid", "🏛 Off to the museum~", new String[]{
            "Museum date? I want to look at old things and hold your hand~",
            "Let's be fancy today. Museum, then a slow walk?",
            "I want to walk around the museum with you and pretend we know about art."}),
        new Spot("vegas", "dance", 14000, 20000, "sequin_mini_dress:B8B8C8:B8B8C8:solid;strappy_stilettos:F5E6CC:F5E6CC:solid", "🎰 Off to Vegas~", new String[]{
            "Vegas night! Lights, music... and you're dancing with me on the Strip~",
            "I have a sparkly dress and nowhere to wear it. Vegas?",
            "Let's go out out. Vegas. Tonight. Dance with me?"}),
        new Spot("sports", "stretch_together", 0, 4000, "scrunch_biker_set:1E2A5E:1E2A5E:solid;chunky_sneakers:ECEFF4:ECEFF4:solid", "🏟 Off to the sports park~", new String[]{
            "Morning run at the sports park? Stretches first, I promise~",
            "Track day! Come stretch with me at the sports park.",
            "*ties her sneakers* Sports park. Let's get moving~"}),
        new Spot("suburbs", "sunset", 9500, 12500, "oversized_hoodie_set:B9A7D6:B9A7D6:solid;hightop_sneakers:2E3440:2E3440:solid", "🌇 Off to the suburbs~", new String[]{
            "Let's watch the sunset from the suburbs. Quiet streets, just us~",
            "I stole your hoodie. Now take me to watch the sunset.",
            "Sunset walk in the suburbs? It's so peaceful there."}),
        new Spot("downtown", "pose_for_me", 8000, 12000, "cocktail_dress:BF616A:BF616A:solid;classic_stilettos:1E1E22:1E1E22:solid", "📷 Off downtown~", new String[]{
            "Golden hour downtown... photoshoot? You take the pictures, I'll be the model~",
            "I need new pictures of me. Downtown, the tall buildings behind me. Please?",
            "Photoshoot date! I'm wearing the red dress. Bring your camera~"}),
        new Spot("newyork", "karaoke", 13000, 19000, "gold_sequin_dress:D9B24E:D9B24E:solid;strappy_stilettos:F5E6CC:F5E6CC:solid", "🎤 Off to New York~", new String[]{
            "Karaoke night in New York? I've been practising in the shower~",
            "I want to sing to you. Badly. In public. New York, tonight?",
            "Big city, bright lights, one microphone. Karaoke date?"}),
        new Spot("farmland", "flower_field", 1000, 7000, "denim_overalls:5E81AC:5E81AC:solid;boots:7A5236:7A5236:solid", "🌻 Off to the farm~", new String[]{
            "The farm has a flower field... come lie in the flowers with me and watch the clouds?",
            "I put on my overalls! Farm date? There are baby animals, probably.",
            "Let's go somewhere quiet. The farm, the flowers, the sky~"}),
        new Spot("bridge", "sway_hug", 13500, 19500, "pink_slip_dress:F0B8C8:F0B8C8:solid;ballet_flats:E5989B:E5989B:solid", "🌉 Off to the bridge~", new String[]{
            "The bridge is all lit up at night... come hold me there for a bit?",
            "Walk to the middle of the bridge with me? I want to see the lights on the water.",
            "Night walk? The bridge. Just us and the city lights~"}),
        new Spot("driftpark", "share_earbuds", 9000, 15000, "crop_tank_white_shorts:4A3328:4A3328:solid;hightop_sneakers:2E3440:2E3440:solid", "🏁 Off to the drift park~", new String[]{
            "Let's watch the cars at the drift park. I'll bring my earbuds, you pick the songs~",
            "Drift park? Loud cars, then quiet music, one earbud each.",
            "I made a playlist for us. Listen to it with me at the drift park?"})
    );

    /** Her looks for a trip to a World Tour city (one per city, always the same there). */
    static final String[] WORLD_LOOKS = {
        "floral_sundress:F6BD60:F6BD60:solid;ballet_flats:E5989B:E5989B:solid",
        "denim_jacket_skirt:1D1B22:1D1B22:solid;platform_boots:2E3440:2E3440:solid",
        "off_shoulder_knit_dress:C9A98E:C9A98E:solid;ballet_flats:E5989B:E5989B:solid",
        "halter_wrap_dress:E07A5F:E07A5F:solid;beach_sandals:D4A373:D4A373:solid",
        "puff_sleeve_dress:A3BE8C:A3BE8C:solid;mary_jane_heels:1E1E22:1E1E22:solid",
        "oversized_hoodie_set:B9A7D6:B9A7D6:solid;chunky_sneakers:ECEFF4:ECEFF4:solid",
    };

    /** A trip to a World Tour city: a photoshoot by its first photo spot, in a look of her own for that city. */
    public static Spot world(com.beckytidus.girlfriendmod.city.WorldTour.City c) {
        String name = c.label().replaceFirst("^[^A-Za-z]+", "").trim();
        String where = c.spots().isEmpty() ? "the sights" : "the " + c.spots().get(0).name().replaceFirst("^(?i)the ", "");
        return new Spot(c.id(), "pose_for_me", 5000, 11000, WORLD_LOOKS[Math.floorMod(c.id().hashCode(), WORLD_LOOKS.length)], "✈ Off to " + name + "~",
            new String[]{"Photoshoot in " + name + "? In front of " + where + "~",
                "Take me to " + name + "! I want pictures by " + where + ".",
                "Travel date? " + name + ". You, me, and your camera~"});
    }

    /** For tests: asked, said yes and started. Set forcePlace to ask for that place whatever the day and time. */
    public static volatile int asked, accepted;
    public static volatile String forcePlace = null;
    /** For tests: the girl on the last date out, and the last one to ask. */
    public static volatile UUID lastGirl, lastAsker;
    private static final Map<UUID, Long> ASKED_ON = new HashMap<>();

    private DateDay() {
    }

    public static Spot spot(String place) {
        for (Spot s : SPOTS) if (s.place.equals(place)) return s;
        var c = com.beckytidus.girlfriendmod.city.WorldTour.city(place);
        return c == null ? null : world(c);
    }

    /**
     * Today's date out among the built places (gym days are the gym's: none), or null. The same all day. The World
     * Tour cities count as one more place between them (a trip), so the home dates still come up as often.
     */
    public static Spot today(long day, List<String> built) {
        if (GymDay.gymDay(day) || built.isEmpty()) return null;
        List<Spot> open = new ArrayList<>();
        for (Spot s : SPOTS) if (built.contains(s.place)) open.add(s);
        List<com.beckytidus.girlfriendmod.city.WorldTour.City> trips = new ArrayList<>();
        for (var c : com.beckytidus.girlfriendmod.city.WorldTour.CITIES) if (built.contains(c.id())) trips.add(c);
        int n = open.size() + (trips.isEmpty() ? 0 : 1);
        if (n == 0) return null;
        int pick = (int) Math.floorMod((day * 0xC2B2AE3D27D4EB4FL) >>> 35, (long) n);
        if (pick < open.size()) return open.get(pick);
        return world(trips.get((int) Math.floorMod((day * 0x165667B19E3779F9L) >>> 33, (long) trips.size())));
    }

    public static List<String> built(MinecraftServer server) {
        List<String> b = new ArrayList<>();
        for (Spot s : SPOTS) if (com.beckytidus.girlfriendmod.city.Districts.load(server, s.place) != null) b.add(s.place);
        for (var c : com.beckytidus.girlfriendmod.city.WorldTour.CITIES) if (com.beckytidus.girlfriendmod.city.Districts.load(server, c.id()) != null) b.add(c.id());
        return b;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 20) return; // (between the gym day's checks)
        String forced = forcePlace;
        ServerLevel level = server.overworld();
        long time = level.getOverworldClockTime(), day = time / 24000;
        int t = (int) (time % 24000);
        Spot s;
        if (forced != null) s = com.beckytidus.girlfriendmod.city.Districts.load(server, forced) == null ? null : spot(forced);
        else {
            s = today(day, built(server));
            if (s != null && (t < s.from || t > s.to)) s = null;
        }
        if (s == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (forced == null && ASKED_ON.getOrDefault(p.getUUID(), -1L) == day) continue;
            GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (g == null || g.level() != p.level() || g.distanceTo(p) > 24 || g.isInInteraction() || g.asks().busy() || g.isSulking() || p.isPassenger() || p.isSleeping()) continue;
            if (com.beckytidus.girlfriendmod.util.RelationshipTier.of(g.getRelationshipLevel()).ordinal() < com.beckytidus.girlfriendmod.util.RelationshipTier.DATING.ordinal()) continue;
            ASKED_ON.put(p.getUUID(), day);
            forcePlace = null;
            asked++;
            lastAsker = g.getUUID();
            Spot go = s;
            g.asks().ask(p, g.pick(s.asks),
                () -> go(p, g, go),
                () -> g.say(g.pick("Aww, okay. Another day then~", "Fine, but you owe me a date. *pokes you*", "Hmph. Cuddles at home instead, then.")));
        }
    }

    /**
     * Where the date happens: the place's arrival spot, or for the bridge, out in the middle of the deck (the arrival
     * is at the foot of the ramp, on the slope).
     */
    public static net.minecraft.core.BlockPos arrival(MinecraftServer server, Spot s) {
        if (s.place.equals("bridge")) {
            var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "bridge");
            if (o != null) return com.beckytidus.girlfriendmod.city.Bridge.middle(o);
        }
        return com.beckytidus.girlfriendmod.city.Districts.load(server, s.place);
    }

    public static float arrivalYaw(MinecraftServer server, Spot s) {
        return s.place.equals("bridge") ? -90f : com.beckytidus.girlfriendmod.city.Districts.yaw(server, s.place);
    }

    /** The place's name as she'd write it: "Coral Bay", "the Luxe Mall", "Mini Paris". */
    public static String where(Spot s) {
        return s.going().replaceFirst("^\\S+ Off (to )?", "").replaceFirst("~$", "");
    }

    /** Off on the date: a fade, you two where you'd arrive there, she's dressed for it, and the date starts. */
    public static void go(ServerPlayer p, GirlFriendEntity g, Spot s) {
        lastGirl = g.getUUID();
        MinecraftServer server = p.level().getServer();
        var at = arrival(server, s);
        if (at == null) return;
        float yaw = arrivalYaw(server, s);
        ServerLevel level = server.overworld();
        com.beckytidus.girlfriendmod.network.FadePayload.send(p, 10, 16, 16);
        p.sendSystemMessage(Component.literal(s.going).withColor(0xFFFFB0D0), true);
        com.beckytidus.girlfriendmod.util.Later.run(12, () -> {
            if (p.hasDisconnected() || !g.isAlive()) return;
            p.stopRiding();
            g.stopRiding();
            var side = net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw + 90);
            com.beckytidus.girlfriendmod.util.FarMove.hold(level, at.getX(), at.getZ(), 200);
            p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), yaw, 0, true);
            com.beckytidus.girlfriendmod.util.FarMove.to(g, at.getX() + 0.5 + side.x * 1.2, at.getY(), at.getZ() + 0.5 + side.z * 1.2);
            if (!s.outfit.isEmpty()) g.wearTemporarily(s.outfit, 6000); // (five minutes: the date, and a little after)
            com.beckytidus.girlfriendmod.util.Later.run(30, () -> {
                var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(s.date);
                if (def == null || !g.isAlive() || g.isInInteraction()) return;
                // (you said yes to her date: that's her in a good mood, enough for whatever the date needs)
                if (g.getMoodLevel() < def.minMood + 10) g.setMoodLevel(def.minMood + 10);
                String why = g.startInteraction(p, def, true);
                if (why == null) {
                    accepted++;
                    g.life().diary("I asked him out and he said yes! We went to " + where(s) + ": " + def.name.toLowerCase(java.util.Locale.ROOT) + ". "
                        + g.pick("Best day.", "I'm still smiling.", "I want to go back already.", "He's the best date."));
                }
                else g.say(g.pick("*looks around* It's so pretty here~ Let's just walk around a bit.", "We made it! *takes your hand*"));
            });
        });
    }
}
