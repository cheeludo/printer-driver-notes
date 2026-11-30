package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.command.GirlFriendCommand;
import com.beckytidus.girlfriendmod.command.Travel;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Date night: /girlfriend date (or the travel menu, or she asks you herself some evenings). She picks the place for the
 * time of day (the beach at sunset, the club or the penthouse at night, the casino bar...) and pins it on your map;
 * when you both get there the date starts: she talks about the place, little hearts, and when it's over she's very
 * happy with you. With nothing built yet it's stargazing right where you are.
 */
public final class DateNight {
    static final class Date {
        final String venue, label;
        final Vec3 at;
        boolean there;
        long started;
        int lines;
        /** Who the date is with (the one you asked: not whichever girl happens to be nearest later). */
        UUID girl;

        Date(String venue, String label, Vec3 at) {
            this.venue = venue;
            this.label = label;
            this.at = at;
        }
    }

    private static final Map<UUID, Date> DATES = new HashMap<>();
    /** How long a date lasts once you're there (ticks). Tests shorten it. */
    public static int length = 1800;
    /** For tests. */
    public static int started, finished, fireworks;
    public static String lastVenue = "";
    /** For the tests: who the last date was with (when you arrived, and when it ended) and her hearts then. */
    public static java.util.UUID arrivedWith, finishedWith;
    public static int heartsArrived = -1, heartsFinished = -1;

    private DateNight() {
    }

    public static void forgetAll() {
        DATES.clear();
    }

    public static boolean on(ServerPlayer p) {
        return DATES.containsKey(p.getUUID());
    }

    public static boolean there(ServerPlayer p) {
        Date d = DATES.get(p.getUUID());
        return d != null && d.there;
    }

    /** For tests: where she picked. */
    public static Vec3 where(ServerPlayer p) {
        Date d = DATES.get(p.getUUID());
        return d == null ? null : d.at;
    }

    /** Plans one (or calls it off). Returns what to tell you. */
    public static String start(ServerPlayer p) {
        if (DATES.remove(p.getUUID()) != null) {
            send(p, null, "");
            return "Date night called off.";
        }
        GirlFriendEntity g = GirlFriendCommand.findMine(p);
        if (g == null) return "She needs to be here for a date.";
        long t = p.level().getOverworldClockTime() % 24000L;
        // what's built, and what suits the hour
        Map<String, Travel.Spot> built = new HashMap<>();
        for (Travel.Spot s : Travel.spots(p)) if (s.ready() && !Double.isNaN(s.x())) built.put(s.command(), s);
        List<String> pick = new ArrayList<>();
        boolean sunset = t >= 11500 && t < 13500, night = t >= 13500 && t < 23000;
        if (sunset) pick.addAll(List.of("beach", "penthouse", "bridge", "hills", "farmland"));
        else if (night) pick.addAll(List.of("club", "penthouse", "casino", "vegas", "newyork", "driftpark", "sports"));
        else pick.addAll(List.of("beach", "casino", "penthouse", "museum", "hills", "downtown", "themepark", "mall", "sports"));
        pick.removeIf(v -> !built.containsKey(v));
        if (pick.isEmpty()) for (String v : List.of("beach", "club", "penthouse", "casino", "vegas", "museum", "hills", "newyork", "bridge", "downtown", "driftpark", "themepark", "mall", "sports", "farmland")) if (built.containsKey(v)) pick.add(v);
        Date d;
        if (pick.isEmpty()) {
            d = new Date("stars", "Stargazing", p.position());
        } else {
            String v = pick.get(p.getRandom().nextInt(pick.size()));
            Travel.Spot s = built.get(v);
            d = new Date(v, s.label().replaceAll("^[^A-Za-z]+", ""), new Vec3(s.x(), p.getY(), s.z()));
        }
        d.girl = g.getUUID();
        DATES.put(p.getUUID(), d);
        lastVenue = d.venue;
        g.say(switch (d.venue) {
            case "beach" -> g.pick("Date night! The beach, for the sunset. I already picked my towel~", "Take me to the beach? I want to watch the sun go down with you.");
            case "club" -> g.pick("Date night! We're going dancing. Wear something nice~", "The club! I've been practising my moves.");
            case "penthouse" -> g.pick("Date night at the penthouse. City lights, just us~", "Let's go up to the penthouse and look at the city.");
            case "casino" -> g.pick("Date night at the casino! Feeling lucky?", "Casino date! You can buy me a fancy drink at the bar~");
            case "vegas" -> g.pick("Vegas, baby! Lights, fountains... and a little chapel. Just saying~", "Let's hit the strip tonight!");
            case "museum" -> g.pick("Museum date! I want to see the dinosaur.", "Let's go be cultured. You can explain the art to me~");
            case "hills" -> g.pick("Let's go see the big sign! Movie stars, that's us.", "Walk of stars, then a movie? Perfect date.");
            case "newyork" -> g.pick("New York at night. All those screens! Let's go.", "The city that never sleeps... like me when I'm excited.");
            case "bridge" -> g.pick("The bridge at sunset. Trust me on this one.", "Let's walk out to the middle of the bridge and watch the sun go down.");
            case "downtown" -> g.pick("Downtown date! The mall, then the hotel roof. I want to see the pool.", "Let's go shopping downtown. You're carrying the bags~");
            case "themepark" -> g.pick("Theme park date! Coaster first, then the carousel, then cotton candy. That's the rule.", "Let's go to the fun park! I want to scream on the big drop with you.");
            case "driftpark" -> g.pick("Take me to the drift park! I want to see you slide under the lights.", "Drift park tonight. I'll be in the stands cheering. Loudly.");
            case "mall" -> g.pick("Date at the Luxe! Just looking, okay? No buying me things. ...Okay, one thing.", "Mall date: the fountain, the food court, and the cinema on the top floor.");
            case "sports" -> g.pick("Sports park date! Ice skating, then you show off on the court.", "Let's go to the sports park. Hold my hand on the ice?");
            case "farmland" -> g.pick("Sunset at the farm. Hay bales, cows, a big orange sky.", "Let's drive out to Harvest Hollow and watch the sun go down over the fields.");
            default -> g.pick("Date night... right here. Look up, the stars are out.", "Let's just lie back and look at the sky together.");
        });
        if (d.venue.equals("stars")) return "♥ Date night: stargazing right here. Stay close to her.";
        send(p, d.at, d.label);
        return "♥ Date night: " + d.label + ". It's pinned on your map; bring her along.";
    }

    private static void send(ServerPlayer p, Vec3 at, String label) {
        String data = at == null ? "" : at.x + "|" + at.z + "|♥ " + label;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__gps__", "", "", data));
    }

    private static String line(GirlFriendEntity g, String venue) {
        return switch (venue) {
            case "beach" -> g.pick("The sunset's so pretty from here...", "Listen to the waves. I could stay all night.", "Race you to the end of the pier!",
                "*leans on your shoulder* This is perfect.", "Can we come back here every week?");
            case "club" -> g.pick("Dance with me!", "This song! Come on!", "Buy me a drink? Something pink.", "Everyone's looking at us. Good~",
                "*spins* Am I a good dancer? Be honest. ...Be nice.");
            case "penthouse" -> g.pick("Look at all the city lights.", "Just us and the skyline...", "This view never gets old.", "Our own little castle in the sky~",
                "*rests her head on you* I'm happy. Really happy.");
            case "casino" -> g.pick("Blow on my dice for luck~", "One more hand, then dessert?", "We're a lucky couple, I can feel it.", "If we win big, I'm buying shoes.",
                "*clinks glasses* To us.");
            case "vegas" -> g.pick("Look at the fountains dance!", "Spin the big wheel with me? I mean ride it. Whatever.", "The chapel's open 24 hours... *coughs* I'm just reading the sign.",
                "Everything glows here. Like me around you.", "What happens in Vegas... I'm telling everyone anyway.");
            case "museum" -> g.pick("The dinosaur! Take a picture of me with it.", "Which gem would you get me?", "I want to go to space with you.",
                "Shh, it's a museum. *whispers* You're cute.", "The art in here's nice, but I've got the best view.");
            case "hills" -> g.pick("Find my star on the walk! ...I don't have one yet. You can give me one.", "The sign looks so big from here!",
                "Popcorn and a movie with you. Perfect.", "Act natural, the cameras love us.", "Searchlights! It's a premiere. Our premiere.");
            case "newyork" -> g.pick("All the screens! It's like daytime at midnight.", "Let's sit on the red steps and people-watch.", "Look how tall that tower is!",
                "Hail us a taxi, handsome~", "I could get used to big city life with you.");
            case "bridge" -> g.pick("Look at the water from up here...", "The cables go all the way up there. Wow.", "*leans on the railing* Best view in California.",
                "Let's stay till the lamps come on.", "Hold my hand, it's windy up here~");
            case "downtown" -> g.pick("The mall has a fountain inside! Toss a coin with me.", "Up on the hotel roof the whole city's lit up.", "Ooh, the stadium. Is there a game on?",
                "The library's so pretty inside. Quiet date?", "Window shopping with you is my favourite thing.");
            case "themepark" -> g.pick("Coaster! Hold my hand on the big drop!", "Win me something at the booths. The big one.", "The haunted house... you go first.",
                "Carousel! I'm picking the pink horse.", "Splash me and you're going in the pool too.");
            case "driftpark" -> g.pick("Do a slide round the skidpad for me!", "The tyre smoke! That was so cool.", "I'm cheering from the grandstand, did you hear me?",
                "Go over the bridge bit fast! ...Not too fast.", "Okay, my turn to drive. Kidding. Maybe.");
            case "mall" -> g.pick("Toss a coin in the fountain with me.", "Pretzels on the balcony? We can watch everyone go up the escalators.", "The flower shop smells so good...",
                "Don't look at the jewellery store. Don't. ...Okay, look.", "Movie at the top? I'll get the popcorn.", "*swings your hand* Mall dates are the best dates.");
            case "sports" -> g.pick("Skate with me! Slowly!", "Shoot a hoop for me. Then another one.", "I'll cheer from the stands. Very loudly.",
                "Race you round the track! ...You win. I'm walking.", "Pool? The water's so blue.", "You're so sporty. I like it.");
            case "farmland" -> g.pick("Listen. Nothing but the wind and the cows.", "The fields are gold in this light.", "Let's sit on the fence and watch the tractor go by.",
                "I want a little house out here someday.", "The windmills look like they're waving at us.");
            default -> g.pick("Look, a shooting star! Make a wish.", "Just you, me, and the sky.", "I could stay out here all night.", "That one's our star now.",
                "*holds your hand* It's so quiet. I love it.");
        };
    }

    public static void tick(MinecraftServer server) {
        if (DATES.isEmpty() || server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            Date d = DATES.get(p.getUUID());
            if (d == null || !(p.level() instanceof ServerLevel level)) continue;
            GirlFriendEntity found = d.girl != null && level.getEntity(d.girl) instanceof GirlFriendEntity mine ? mine : null;
            if (found == null) found = GirlFriendCommand.findMine(p); // (she's not loaded right now: whoever's with you)
            final GirlFriendEntity g = found;
            if (g == null || g.level() != level || level != server.overworld() && !d.venue.equals("stars")) continue;
            long now = level.getGameTime();
            double you = Math.hypot(p.getX() - d.at.x, p.getZ() - d.at.z), herD = g.distanceTo(p);
            if (!d.there) {
                if (you < 16 && herD < 20) {
                    d.there = true;
                    d.started = now;
                    started++;
                    send(p, null, "");
                    p.sendSystemMessage(Component.literal("♥ Date night: " + d.label).withColor(0xFF7EB6), true);
                    level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
                    arrivedWith = g.getUUID();
                    heartsArrived = g.getAffection();
                    g.addAffection(2);
                    g.say(line(g, d.venue));
                    d.lines = 1;
                }
                continue;
            }
            if (you > 60) {
                DATES.remove(p.getUUID());
                g.say(g.pick("Wait, where are you going? ...Okay. Rain check on our date?", "Date over already? Hmph. You owe me one."));
                continue;
            }
            if (now % 40 == 0) level.sendParticles(ParticleTypes.HEART, g.getX(), g.getY() + 2.1, g.getZ(), 1, 0.2, 0.1, 0.2, 0);
            long in = now - d.started;
            if (in >= (long) d.lines * Math.max(100, length / 5) && in < length) {
                d.lines++;
                g.say(line(g, d.venue));
            }
            if (in >= length) {
                DATES.remove(p.getUUID());
                finished++;
                g.addAffection(8);
                finishedWith = g.getUUID();
                heartsFinished = g.getAffection();
                g.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
                g.say(g.pick("Best. Date. Ever. Thank you for tonight.", "That was perfect. Same time next week?", "*kisses your cheek* I had the best time with you.",
                    "I'm going to remember tonight. Thank you.", "You planned all that for me? ...good boy. *kisses you*", "Perfect date. You're such a good boy~"));
                p.sendSystemMessage(Component.literal("♥ Date night over: she loved it (+affection).").withColor(0xFF7EB6), true);
                level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.5f);
                level.sendParticles(ParticleTypes.HEART, g.getX(), g.getY() + 2, g.getZ(), 8, 0.6, 0.4, 0.6, 0);
                // under the night sky: a little fireworks show to finish
                long tod = level.getOverworldClockTime() % 24000L;
                if (tod > 13000 && tod < 23000 && !d.venue.equals("club") && !d.venue.equals("casino") && !d.venue.equals("museum") && level.canSeeSky(p.blockPosition().above())) {
                    com.beckytidus.girlfriendmod.util.Fireworks.show(level, p);
                    fireworks++;
                }
                com.beckytidus.girlfriendmod.phone.PhoneServer.postFromHer(g, p, switch (d.venue) {
                    case "beach" -> "Sunset at the beach with my favourite person 🌅";
                    case "club" -> "Danced all night 💃 my feet hurt and I don't care";
                    case "penthouse" -> "City lights, just us 🌃";
                    case "casino" -> "Lucky night at the casino 🎰 (the luck is him)";
                    case "vegas" -> "Vegas lights with my favourite person ✨🎲";
                    case "museum" -> "Museum date 🦖 he let me pose with the dinosaur";
                    case "hills" -> "Walk of stars 🌟 found mine (it's him)";
                    case "newyork" -> "Big city night 🗽";
                    case "bridge" -> "Sunset on the bridge 🌉";
                    case "downtown" -> "Shopping and the rooftop pool downtown 🏙";
                    case "themepark" -> "Coaster, carousel, cotton candy 🎢🎠 best day";
                    case "driftpark" -> "He drifted the whole figure eight for me 🏁";
                    case "mall" -> "Mall date at the Luxe 🛍 I said no presents. He did not listen.";
                    case "sports" -> "Ice skating date ⛸ he didn't let me fall once";
                    case "farmland" -> "Sunset over the fields 🌾";
                    default -> "Stargazing date ✨ we found our star";
                });
            }
        }
    }
}
