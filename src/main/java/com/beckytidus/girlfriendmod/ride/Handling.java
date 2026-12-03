package com.beckytidus.girlfriendmod.ride;

/**
 * How the cars drive: grippy and weighty, between a racing game and a street game. Not a simulator, and not ice: the
 * tyres hold the car up to a limit (a corner taken too fast washes wide, a little), the handbrake or a big lift-and-
 * turn breaks the back loose on purpose, and it gathers itself up again when you straighten out.
 * <ul>
 * <li>Steering is speed-sensitive (lots of lock when parking, a few degrees at top speed) and the wheel turns
 * smoothly toward the key you hold instead of snapping, so the car leans into a corner.</li>
 * <li>The car turns like a car: yaw rate = speed / wheelbase * tan(steering angle), so slow means tight, fast means
 * wide.</li>
 * <li>Sideways speed is soaked up by the tyres up to their grip each tick. Under the limit it doesn't slide at all;
 * over it, it slides, and only the grip's worth comes off each tick. The handbrake drops the rear grip and swings the
 * tail round; full power mid-corner in the rear-drive muscle car steps the tail out too.</li>
 * <li>Power fades as you get near top speed, air drag grows with the square of speed, it coasts down slowly off the
 * throttle, and braking is strong.</li>
 * </ul>
 * Pure maths (no Minecraft): one {@link #step} per game tick, units are blocks and ticks. Tested in LogicTest.
 */
public final class Handling {
    private Handling() {}

    /** One car's numbers. */
    public record Spec(String name, double top, double accelLow, double accelHigh, double brake, double grip, double wheelbase, double lockLow, double lockHigh,
                       boolean rearDrive, double handbrakeGrip) {
    }

    // blocks/tick: 1.0 = 20 blocks a second = 72 km/h on the speedometer
    public static final Spec CONVERTIBLE = new Spec("convertible", 1.15, 0.032, 0.020, 0.050, 0.055, 2.8, 34, 7, false, 0.35);
    public static final Spec SPORTS = new Spec("sports", 1.70, 0.045, 0.030, 0.060, 0.070, 2.7, 33, 6, false, 0.35);
    public static final Spec MUSCLE = new Spec("muscle", 1.55, 0.050, 0.032, 0.055, 0.060, 3.0, 32, 6, true, 0.30);
    public static final Spec GT = new Spec("gt", 1.95, 0.050, 0.036, 0.065, 0.080, 2.8, 30, 5, true, 0.35);
    public static final Spec WIDEBODY = new Spec("widebody", 1.75, 0.048, 0.032, 0.060, 0.070, 2.5, 32, 6, true, 0.32);
    public static final Spec FORMULA = new Spec("formula", 2.15, 0.060, 0.042, 0.080, 0.095, 3.0, 28, 5, true, 0.40);

    /** The car's motion: forward and sideways speed (blocks/tick, in the car's frame), heading (degrees), the wheel. */
    public static final class State {
        public double vf, vs;
        public float yaw;
        /** -1..1: where the steering wheel is now (it moves toward the key held). */
        public float wheel;
        /** How much it slid this tick (sideways speed after the tyres), for smoke and the drift score. */
        public float slip;
    }

    /** Coasting: rolling resistance (blocks/tick each tick) and air drag (times speed squared). */
    public static final double ROLLING = 0.0015, DRAG = 0.0012;
    /** How much of the grip the steering can use before the nose runs wide. */
    public static final double UNDERSTEER = 0.95;
    /** A sliding tyre's grip, as a share of a rolling one's. */
    public static final double SLIDING = 0.6;

    /** How fast the wheel turns toward the key held, per tick (full lock in about 6 ticks; back to centre quicker). */
    public static final float WHEEL_IN = 0.17f, WHEEL_OUT = 0.25f;

    /**
     * One tick. throttle 1 = W, -1 = S (brake, then reverse); steer 1 = A (left), -1 = D; handbrake = Space.
     * Returns the change of heading this tick (degrees, + is left like Minecraft's yaw going down... see CarEntity).
     */
    public static float step(State s, Spec c, int throttle, float steer, boolean handbrake) {
        // the wheel: smoothly toward the key
        float want = Math.max(-1, Math.min(1, steer));
        float rate = Math.abs(want) < Math.abs(s.wheel) || Math.signum(want) != Math.signum(s.wheel) ? WHEEL_OUT : WHEEL_IN;
        s.wheel += Math.max(-rate, Math.min(rate, want - s.wheel));
        double speedFrac = Math.min(1, Math.abs(s.vf) / c.top);
        // engine, brakes, drag
        if (throttle > 0) {
            double a = (s.vf < 0.6 ? c.accelLow : c.accelHigh) * (1 - Math.pow(speedFrac, 3)) + DRAG * s.vf * Math.abs(s.vf);
            if (s.vf < 0) a = c.brake; // pressing forward while rolling back: brake first
            s.vf += a;
        } else if (throttle < 0) {
            if (s.vf > 0.02) s.vf = Math.max(0, s.vf - c.brake);
            else s.vf = Math.max(-0.35, s.vf - 0.025);
        } else {
            s.vf -= Math.signum(s.vf) * Math.min(Math.abs(s.vf), ROLLING); // rolling resistance
        }
        s.vf -= s.vf * Math.abs(s.vf) * DRAG; // air drag (the engine makes up for it under power, so top speed is the spec's)
        if (handbrake) s.vf -= Math.signum(s.vf) * Math.min(Math.abs(s.vf), 0.02);
        speedFrac = Math.min(1, Math.abs(s.vf) / c.top);
        // steering: the lock shrinks with speed; the car yaws like a car (speed / wheelbase * tan(angle))
        double lock = c.lockLow + (c.lockHigh - c.lockLow) * Math.sqrt(speedFrac);
        double angle = Math.toRadians(lock * s.wheel);
        double yawRate = s.vf / c.wheelbase * Math.tan(angle); // radians a tick
        boolean power = c.rearDrive && throttle > 0 && Math.abs(s.wheel) > 0.5 && speedFrac > 0.2 && speedFrac < 0.75;
        if (handbrake && Math.abs(s.vf) > 0.25) yawRate *= 1.9; // the tail swings round
        else if (Math.abs(s.vf) > 0.05) {
            // the front tyres can only turn the car as hard as they grip: ask for more and it runs wide (understeer),
            // it doesn't spin. Full power in a rear-drive car lets the tail come round a bit past that.
            double cap = c.grip * UNDERSTEER / Math.abs(s.vf) * (power ? 1.1 : 1.0);
            // already sliding: the nose can't keep pulling in (you'd be counter-steering), so a slide settles, it doesn't spin
            cap *= 1 - Math.min(0.8, Math.abs(s.vs) / (2 * c.grip));
            yawRate = Math.max(-cap, Math.min(cap, yawRate));
        }
        // the turn rotates the car, but the motion lags: that difference is sideways speed for the tyres to deal with
        double turn = yawRate;
        double cos = Math.cos(turn), sin = Math.sin(turn);
        double vf = s.vf * cos + s.vs * sin, vs = -s.vf * sin + s.vs * cos;
        // the tyres: they take out up to their grip of sideways speed each tick
        double grip = c.grip;
        if (handbrake) grip *= c.handbrakeGrip;
        else if (power) grip *= 0.92; // power oversteer
        if (throttle < 0 && s.vf > 0.3) grip *= 1.1; // braking: weight on the nose, more bite
        // past the limit the tyres are sliding, and a sliding tyre grips less than a rolling one: a slide carries on a
        // moment and has to be caught (that's what makes it feel like a slide rather than ice or rails)
        if (Math.abs(vs) > grip) grip *= SLIDING;
        double take = Math.min(Math.abs(vs), grip);
        double before = Math.hypot(vf, vs);
        vs -= Math.signum(vs) * take;
        // the tyres bend the motion round rather than throwing it away (a car keeps its speed through a bend)...
        if (Math.abs(vf) > 1e-6) vf = Math.signum(vf) * Math.sqrt(Math.max(0, before * before - vs * vs));
        // ...but a slide scrubs speed
        vf -= Math.signum(vf) * Math.min(Math.abs(vf), Math.abs(vs) * 0.05);
        s.vf = vf;
        s.vs = vs;
        s.slip = (float) Math.abs(vs);
        float dYaw = (float) Math.toDegrees(turn);
        s.yaw -= dYaw;
        return dYaw;
    }

    /** The car kinds that drive this way (the van, the semi and the tractor keep their simple truck handling). */
    public static Spec forKind(int kind) {
        return switch (kind) {
            case 0 -> CONVERTIBLE;
            case 1 -> SPORTS;
            case 3 -> MUSCLE;
            case 7 -> GT;
            case 9 -> WIDEBODY;
            case 10 -> FORMULA;
            default -> null;
        };
    }
}
