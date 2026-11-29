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
        if (sunset) pick.addAll(List.of("beach", "penthouse"));
        else if (night) pick.addAll(List.of("club", "penthouse", "casino"));
        else pick.addAll(List.of("beach", "casino", "penthouse"));
        pick.removeIf(v -> !built.containsKey(v));
        if (pick.isEmpty()) for (String v : List.of("beach", "club", "penthouse", "casino")) if (built.containsKey(v)) pick.add(v);
        Date d;
        if (pick.isEmpty()) {
            d = new Date("stars", "Stargazing", p.position());
        } else {
            String v = pick.get(p.getRandom().nextInt(pick.size()));
            Travel.Spot s = built.get(v);
            d = new Date(v, s.label().replaceAll("^[^A-Za-z]+", ""), new Vec3(s.x(), p.getY(), s.z()));
        }
        DATES.put(p.getUUID(), d);
        lastVenue = d.venue;
        g.say(switch (d.venue) {
            case "beach" -> g.pick("Date night! The beach, for the sunset. I already picked my towel~", "Take me to the beach? I want to watch the sun go down with you.");
            case "club" -> g.pick("Date night! We're going dancing. Wear something nice~", "The club! I've been practising my moves.");
            case "penthouse" -> g.pick("Date night at the penthouse. City lights, just us~", "Let's go up to the penthouse and look at the city.");
            case "casino" -> g.pick("Date night at the casino! Feeling lucky?", "Casino date! You can buy me a fancy drink at the bar~");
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
            default -> g.pick("Look, a shooting star! Make a wish.", "Just you, me, and the sky.", "I could stay out here all night.", "That one's our star now.",
                "*holds your hand* It's so quiet. I love it.");
        };
    }

    public static void tick(MinecraftServer server) {
        if (DATES.isEmpty() || server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            Date d = DATES.get(p.getUUID());
            if (d == null || !(p.level() instanceof ServerLevel level)) continue;
            GirlFriendEntity g = GirlFriendCommand.findMine(p);
            if (g == null || g.level() != level) continue;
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
                g.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
                g.say(g.pick("Best. Date. Ever. Thank you for tonight.", "That was perfect. Same time next week?", "*kisses your cheek* I had the best time with you.",
                    "I'm going to remember tonight. Thank you."));
                p.sendSystemMessage(Component.literal("♥ Date night over: she loved it (+affection).").withColor(0xFF7EB6), true);
                level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.5f);
                level.sendParticles(ParticleTypes.HEART, g.getX(), g.getY() + 2, g.getZ(), 8, 0.6, 0.4, 0.6, 0);
                // under the night sky: a little fireworks show to finish
                long tod = level.getOverworldClockTime() % 24000L;
                if (tod > 13000 && tod < 23000 && !d.venue.equals("club") && !d.venue.equals("casino") && level.canSeeSky(p.blockPosition().above())) {
                    com.beckytidus.girlfriendmod.util.Fireworks.show(level, p);
                    fireworks++;
                }
                com.beckytidus.girlfriendmod.phone.PhoneServer.postFromHer(g, p, switch (d.venue) {
                    case "beach" -> "Sunset at the beach with my favourite person 🌅";
                    case "club" -> "Danced all night 💃 my feet hurt and I don't care";
                    case "penthouse" -> "City lights, just us 🌃";
                    case "casino" -> "Lucky night at the casino 🎰 (the luck is him)";
                    default -> "Stargazing date ✨ we found our star";
                });
            }
        }
    }
}
