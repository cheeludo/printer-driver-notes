package com.beckytidus.girlfriendmod.ride;

/**
 * How the jet flies, street-game style: arcade controls (point with the mouse, W/S throttle, Space afterburner, A/D
 * rudder) on top of a plane that has weight.
 * <ul>
 * <li>It banks to turn: the wings roll toward where you point first, and the turn comes from the bank (a hard turn is a
 * steep bank), so it sweeps round instead of snapping. A/D adds a little flat rudder.</li>
 * <li>The nose and the bank move at a rate that builds up and settles, not instantly.</li>
 * <li>Energy: climbing bleeds speed, diving builds it. Too slow and it stalls: the nose drops and it sinks until it
 * has speed again.</li>
 * <li>Hit a building or the ground hard and it crashes (see {@link #crash}). A gentle landing is not a crash.</li>
 * </ul>
 * Pure maths, one {@link #step} per tick (blocks, ticks, degrees; Minecraft pitch: negative is nose up).
 */
public final class Flight {
    private Flight() {}

    public static final double MAX_SPEED = 2.4, BURNER_SPEED = 3.6, TAKEOFF = 1.0, STALL = 0.75;
    /** Most bank, how fast it rolls (deg/tick), and the turn a bank gives: yaw rate = TURN_G * tan(bank) / speed. */
    public static final float MAX_BANK = 75, ROLL_RATE = 7, TURN_G = 0.05f;
    /** The fastest it turns and pitches (deg/tick) at good speed, and how quickly the pitch rate builds. */
    public static final float MAX_YAW_RATE = 4.0f, MAX_PITCH_RATE = 3.2f, PITCH_ACCEL = 0.6f;
    /** Speed lost climbing / gained diving per tick, per unit of sin(climb angle). */
    public static final double GRAVITY_ALONG = 0.05;

    public static final class State {
        public double speed;
        public float yaw, pitch, roll;
        /** Degrees a tick it's pitching right now (builds up and settles). */
        public float pitchRate;
        public float yawRate;
        public boolean stalled;
    }

    /**
     * One airborne tick toward where the pilot points (wantYaw/wantPitch), with throttle 0..1, the afterburner and the
     * rudder (-1..1, + is right... A/D like the cars: + is left).
     */
    public static void step(State s, float wantYaw, float wantPitch, float throttle, boolean burner, float rudder) {
        // thrust
        double target = throttle * MAX_SPEED + (burner ? BURNER_SPEED - MAX_SPEED : 0);
        // (the pull fades near the throttle's speed, and drag grows past it: so a climb or a dive settles at a speed)
        if (s.speed < target) s.speed += Math.min(burner ? 0.06 : 0.03, (target - s.speed) * 0.05 + 0.002);
        else s.speed -= Math.min(s.speed - target, 0.015) + (s.speed - target) * 0.02;
        // energy: climbing costs speed, diving gives it
        double climb = Math.sin(Math.toRadians(-s.pitch));
        s.speed -= climb * GRAVITY_ALONG;
        s.speed = Math.max(0.2, s.speed);
        float agility = (float) Math.max(0.3, Math.min(1.0, s.speed / 1.4));
        s.stalled = s.speed < STALL;
        // pitch: the rate builds toward what you ask, capped; a stall drops the nose whatever you do
        float wantP = Math.max(-80, Math.min(80, wantPitch));
        if (s.stalled) wantP = Math.max(wantP, 25);
        float wantRate = Math.max(-MAX_PITCH_RATE * agility, Math.min(MAX_PITCH_RATE * agility, (wantP - s.pitch) * 0.35f));
        s.pitchRate += Math.max(-PITCH_ACCEL, Math.min(PITCH_ACCEL, wantRate - s.pitchRate));
        s.pitch += s.pitchRate;
        // bank toward the turn, then the bank turns the plane
        float err = wrap(wantYaw - s.yaw);
        float wantBank = Math.max(-MAX_BANK, Math.min(MAX_BANK, err * 4f)) - rudder * 10f;
        s.roll += Math.max(-ROLL_RATE, Math.min(ROLL_RATE, wantBank - s.roll));
        double bank = Math.toRadians(Math.max(-80, Math.min(80, s.roll)));
        float turn = (float) Math.toDegrees(TURN_G * Math.tan(bank) / Math.max(0.6, s.speed));
        turn = Math.max(-MAX_YAW_RATE * agility, Math.min(MAX_YAW_RATE * agility, turn));
        // (don't fly past the heading you pointed at)
        if (Math.abs(turn) > Math.abs(err) && Math.signum(turn) == Math.signum(err)) turn = err;
        s.yawRate = turn - rudder * 0.8f;
        s.yaw += s.yawRate;
    }

    /** Sinking when it's too slow (blocks a tick, down), on top of flying along the nose. */
    public static double sink(State s) {
        return sink(s.speed);
    }

    public static double sink(double speed) {
        return speed < STALL ? (STALL - speed) * 0.7 : 0;
    }

    /**
     * A crash: into a wall at more than a crawl, or into the ground nose-down. Coming down flat (however fast) is a
     * landing, a rough one if it's quick.
     */
    public static boolean crash(double speed, boolean hitWall, boolean hitGround, float pitch) {
        if (hitWall && speed > 0.9) return true;
        return hitGround && pitch > 15 && speed > 0.5;
    }

    /** A landing (not a crash): it rolls along the ground from here. */
    public static boolean landing(double speed, boolean hitGround, float pitch) {
        return hitGround && !crash(speed, false, true, pitch);
    }

    static float wrap(float d) {
        d %= 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
