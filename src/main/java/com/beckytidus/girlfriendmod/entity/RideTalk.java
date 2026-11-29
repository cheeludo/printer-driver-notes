package com.beckytidus.girlfriendmod.entity;

import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * What she says from the passenger seat: taking off, landing, the afterburner, a missile hit, sliding the muscle car
 * sideways, flooring it, bumping into things, and the odd thought on a long drive or flight. Never more than one line
 * every few seconds.
 */
public final class RideTalk {
    private static final class State {
        long lastLine = -100000, lastIdle;
        boolean airborne, burner, drifting, fast, high, seen;
        double x, y, z;
        int offGround;
        /** Night driving, in 5-tick steps; and whether she's nodded off in the passenger seat (and since when stopped). */
        int nightSteps, stoppedSteps;
        boolean asleep;
    }

    /** How long a calm night drive takes before she dozes off (ticks). Tests shorten it. */
    public static int dozeTicks = 2400;
    /** For tests. */
    public static int dozes, wakes;
    public static String lastDebug = "";

    public static boolean asleep(Entity vehicle) {
        State s = STATES.get(vehicle);
        return s != null && s.asleep;
    }

    /** Wakes her (a honk, a bump, stopping a while, getting out). */
    static void wake(Entity v, State s, String... lines) {
        if (!s.asleep) return;
        s.asleep = false;
        s.nightSteps = 0;
        wakes++;
        GirlFriendEntity g = her(v);
        if (g == null) return;
        g.setExpression(GirlFriendEntity.FACE_NONE, 1);
        if (lines.length > 0) {
            s.lastLine = v.level().getGameTime();
            g.say(lines[v.getRandom().nextInt(lines.length)]);
        }
    }

    /** The horn: wakes her up if she was sleeping. */
    public static void honked(Entity v) {
        State s = STATES.get(v);
        if (s != null) wake(v, s, "Huh?! I'm up! I'm up... was that the horn? Meanie~", "*jolts awake* Wha- are we there?", "Hmph. I was having such a nice dream.");
    }

    private static final Map<Entity, State> STATES = new WeakHashMap<>();
    /** For tests: the last thing she said in a vehicle, and why. */
    public static String lastEvent = "", lastLine = "";
    public static final java.util.Set<String> HEARD = new java.util.HashSet<>();

    private RideTalk() {
    }

    private static GirlFriendEntity her(Entity vehicle) {
        for (Entity e : vehicle.getPassengers()) if (e instanceof GirlFriendEntity g && !(e instanceof FriendEntity)) return g;
        return null;
    }

    private static State state(Entity v) {
        return STATES.computeIfAbsent(v, k -> {
            State s = new State();
            s.lastIdle = k.level().getGameTime();
            return s;
        });
    }

    /** Something happened ("takeoff", "land", "burner", "hit", "high", "drift", "fast", "bump"): she may say something. */
    public static void event(Entity vehicle, String what) {
        GirlFriendEntity g = her(vehicle);
        if (g == null || vehicle.getControllingPassenger() == null) return;
        State s = state(vehicle);
        if (s.asleep) {
            if (!what.equals("bump") && !what.equals("drift")) return; // sound asleep
            wake(vehicle, s, "Eep! I'm awake! What happened?", "*wakes with a start* ...Were we sliding?!");
            return;
        }
        long now = vehicle.level().getGameTime();
        int gap = what.equals("hit") || what.equals("takeoff") || what.equals("land") ? 60 : 160;
        if (now - s.lastLine < gap) return;
        String line = switch (what) {
            case "takeoff" -> g.pick("We're flying!! We're actually flying!", "Wheee! Okay, okay, I'm not scared.", "Up, up, up~!", "Goodbye ground! Hi clouds!");
            case "land" -> g.pick("We made it~ Can we go again?", "Smooth landing, captain.", "*lets out a breath* That was amazing.", "Touchdown! You're so good at this.");
            case "burner" -> g.pick("Too fast, too fast! ...Don't slow down.", "Afterburner!! Eeee!", "I can feel it in my stomach~", "GO GO GO!");
            case "hit" -> g.pick("Got 'em!", "Direct hit! Nice shot, babe.", "Boom! Ha, you're so good.", "Bullseye~");
            case "high" -> g.pick("Look how small everything is!", "We're above the clouds... it's so pretty up here.", "Is that our city down there?");
            case "drift" -> g.pick("Wheee!", "Do that again!", "My hair!!", "Sideways! We're going sideways! I love it!", "Okay that was SO cool.");
            case "fast" -> g.pick("Floor it!", "Faster~!", "We're flying down this road!", "Don't get us a ticket, mister.");
            case "bump" -> g.pick("Ow! Who put that there?", "Eep! You okay?", "*grabs your arm* Careful!");
            default -> null;
        };
        if (line == null) return;
        s.lastLine = now;
        s.lastIdle = now;
        lastEvent = what;
        lastLine = line;
        HEARD.add(what);
        g.say(line);
    }

    /** How far it went since the last look (every 5 ticks), per tick. Works whoever is steering it (client or server). */
    private static double moved(Entity v, State s) {
        double d = s.seen ? Math.sqrt((v.getX() - s.x) * (v.getX() - s.x) + (v.getZ() - s.z) * (v.getZ() - s.z)) / 5.0 : 0;
        s.seen = true;
        s.x = v.getX();
        s.y = v.getY();
        s.z = v.getZ();
        return d;
    }

    /** Called every 5 ticks by the jet (server side). */
    public static void jet(JetEntity jet) {
        if (her(jet) == null) return;
        State s = state(jet);
        double speed = Math.max(moved(jet, s), jet.speed);
        s.offGround = jet.onGround() ? 0 : s.offGround + 1;
        boolean air = jet.airborne || s.offGround >= 3 && speed > 0.6;
        if (air != s.airborne) {
            s.airborne = air;
            event(jet, air ? "takeoff" : "land");
        }
        boolean burn = speed > 2.6;
        if (burn && !s.burner) event(jet, "burner");
        s.burner = burn;
        boolean high = jet.getY() > 200;
        if (high && !s.high) event(jet, "high");
        s.high = high;
        if (air) idle(jet, s, "The city looks so pretty from up here.", "Do a barrel roll! ...Or don't. Okay, do one.", "Holding on tight~",
            "I could fly with you all day.", "Wingman reporting for duty~", "Can we fly over the beach next?");
    }

    /** Called every 5 ticks by the car (server side). Sliding is read from how sideways it's moving compared to where it points. */
    public static void car(CarEntity car, float slip, boolean bumped) {
        if (her(car) == null) {
            State gone = STATES.get(car);
            if (gone != null) {
                gone.asleep = false; // she got out
                gone.nightSteps = 0;
            }
            return;
        }
        State s = state(car);
        double px = s.x, pz = s.z;
        boolean had = s.seen;
        double speed = moved(car, s);
        float side = 0;
        if (had && speed > 0.05) {
            net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(0, car.getYRot());
            double dx = car.getX() - px, dz = car.getZ() - pz, len = Math.sqrt(dx * dx + dz * dz);
            side = (float) (Math.abs(dx * look.z - dz * look.x) / len);
        }
        slip = Math.max(slip, side);
        boolean drifting = slip > 0.35f && speed > 0.4;
        if (drifting && !s.drifting) event(car, "drift");
        s.drifting = drifting;
        boolean fast = speed > (car.kind == 3 ? 1.3 : 1.0);
        if (fast && !s.fast) event(car, "fast");
        s.fast = fast;
        if (bumped && speed > 0.6) event(car, "bump");
        // a long calm drive at night: she nods off in the passenger seat
        long tod = car.level().getOverworldClockTime() % 24000L;
        boolean night = tod > 13000 && tod < 23000;
        if (s.asleep) {
            GirlFriendEntity g = her(car);
            if (g != null && car.tickCount % 40 == 0) g.setExpression(GirlFriendEntity.FACE_SLEEPY, 60);
            if (g != null && car.level() instanceof net.minecraft.server.level.ServerLevel sl && car.tickCount % 60 == 0)
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, g.getX(), g.getEyeY() + 0.5, g.getZ(), 1, 0.05, 0.05, 0.05, 0.002);
            s.stoppedSteps = speed < 0.02 ? s.stoppedSteps + 1 : 0;
            if (s.stoppedSteps > 120 || !night) wake(car, s, "*stretches* Mm... are we home?", "*yawns* Did I fall asleep? Sorry~", "Mmh... five more minutes...");
            else if (g != null && car.getRandom().nextInt(400) == 0) g.say(g.pick("*mumbles your name in her sleep*", "*snuggles into the seat* ...mm... warm...", "*sleepy giggle* ...no, you're cuter..."));
            return;
        }
        lastDebug = String.format(java.util.Locale.ROOT, "tod=%d v=%.2f steps=%d", tod, speed, s.nightSteps);
        if (night && speed > 0.2 && speed < 1.0 && !drifting) s.nightSteps++;
        else if (!night || speed < 0.05) s.nightSteps = Math.max(0, s.nightSteps - 2);
        if (s.nightSteps * 5 >= dozeTicks) {
            GirlFriendEntity g = her(car);
            s.asleep = true;
            s.stoppedSteps = 0;
            dozes++;
            if (g != null) {
                g.setExpression(GirlFriendEntity.FACE_SLEEPY, 60);
                s.lastLine = car.level().getGameTime();
                g.say(g.pick("*yawns* The road's so quiet... wake me when we're there~", "*leans her head on the window* Just resting my eyes...", "Mm... you drive, I'll... *falls asleep*"));
            }
            return;
        }
        if (speed > 0.2) idle(car, s, "Windows down, music up~", "Where are we going? Anywhere's fine with you.", "I love road trips with you.",
            "Can we get milkshakes after?", "*rests her hand on yours on the gearshift*", "This car is SO you.");
    }

    private static void idle(Entity v, State s, String... lines) {
        long now = v.level().getGameTime();
        if (now - s.lastIdle < 1800) return;
        s.lastIdle = now - v.getRandom().nextInt(600); // every 1-1.5 minutes or so
        GirlFriendEntity g = her(v);
        if (g == null || now - s.lastLine < 200) return;
        s.lastLine = now;
        lastEvent = "idle";
        lastLine = lines[v.getRandom().nextInt(lines.length)];
        g.say(lastLine);
    }
}
