package com.beckytidus.girlfriendmod.anim;

/**
 * How a flowing skirt moves, worked out round its hem: SPOKES points, each with how far it swings out from hanging
 * straight down (radians). Spoke 0 is her front, going round toward her left (spoke 4 is her left side, 8 her back).
 * <p>
 * Each spoke is a little spring pulled toward where the cloth wants to be right now: a gentle A-line at rest, flared
 * out all round when she twirls (more the faster she spins, up to about 60 degrees), blown out on the side the wind
 * (or the air she's moving through) blows toward and pressed in on the side it comes from, fluttering a little in a
 * breeze, and billowing when she falls. Neighbouring spokes pull on each other like cloth. It never flips up: the
 * flare is capped. No Minecraft classes, so it can be tested on its own.
 */
public final class SkirtMotion {
    public static final int SPOKES = 16;
    /** The most a skirt ever flares (radians): about 60 degrees, a full twirl. Wind alone stays well under that. */
    public static final float MAX_FLARE = 1.05f, MAX_WIND_FLARE = 0.7f;

    public final float[] flare = new float[SPOKES];
    public final float[] vel = new float[SPOKES];
    /** How far the skirt lags behind her as she turns (degrees, + = toward her left). */
    public float twist, twistVel;

    /** Where it hangs at rest (radians out from straight down). */
    public static float rest(float fullness) {
        return 0.06f + 0.06f * fullness;
    }

    /**
     * Where spoke {@code j} wants to be. spin: how fast she's turning (degrees a tick); airLeft, airForward: the air
     * blowing past her (blocks a tick, in her own directions: + = toward her left / toward her front); fall: how fast
     * she's falling (blocks a tick, + = down); time in ticks (for the flutter).
     */
    public static float target(int j, float fullness, float spin, float airLeft, float airForward, float fall, float time) {
        double th = Math.toRadians(j * 360.0 / SPOKES);
        float base = rest(fullness);
        float s = Math.min(1.2f, Math.abs(spin) / 18f);
        float twirl = (0.55f + 0.25f * fullness) * s * s;
        // the air pushes the cloth the way it's blowing: out on that side, in on the other
        float d = (float) (airLeft * Math.sin(th) + airForward * Math.cos(th));
        float air = (float) Math.hypot(airLeft, airForward);
        float wind = Math.min(MAX_WIND_FLARE, 0.7f * Math.max(0, d)) - 0.25f * Math.max(0, -d);
        float flutter = Math.min(0.15f, air * (0.12f * (float) Math.sin(time * 0.9f + j * 1.3f) + 0.05f * (float) Math.sin(time * 2.1f + j * 2.7f)) * (0.5f + 0.5f * fullness));
        float billow = 0.5f * Math.min(1f, Math.max(0, fall - 0.25f) * 2f);
        float t = base + twirl + wind + flutter + billow;
        return Math.max(-0.05f, Math.min(MAX_FLARE, t));
    }

    /** Moves it on by dt ticks. */
    public void step(float fullness, float spin, float airLeft, float airForward, float fall, float time, float dt) {
        float left = Math.min(dt, 6f);
        float twistTarget = Math.max(-25f, Math.min(25f, -spin * 0.9f));
        while (left > 0) {
            float h = Math.min(0.25f, left);
            left -= h;
            for (int j = 0; j < SPOKES; j++) {
                float tg = target(j, fullness, spin, airLeft, airForward, fall, time);
                vel[j] += (0.35f * (tg - flare[j]) - 0.3f * vel[j]) * h;
            }
            for (int j = 0; j < SPOKES; j++) flare[j] += vel[j] * h;
            // cloth: each spoke drawn toward its neighbours
            float[] was = flare.clone();
            for (int j = 0; j < SPOKES; j++) {
                float avg = (was[(j + SPOKES - 1) % SPOKES] + was[(j + 1) % SPOKES]) / 2;
                flare[j] += 0.15f * (avg - was[j]) * h;
                flare[j] = Math.max(-0.05f, Math.min(MAX_FLARE, flare[j]));
                if (Float.isNaN(flare[j])) {
                    flare[j] = rest(fullness);
                    vel[j] = 0;
                }
            }
            twistVel += (0.3f * (twistTarget - twist) - 0.35f * twistVel) * h;
            twist += twistVel * h;
            twist = Math.max(-30f, Math.min(30f, twist));
        }
    }

    /** Straight to rest (no swinging in from nowhere when she first appears). */
    public void settle(float fullness) {
        for (int j = 0; j < SPOKES; j++) {
            flare[j] = rest(fullness);
            vel[j] = 0;
        }
        twist = twistVel = 0;
    }

    /** The biggest and smallest flare now. */
    public float max() {
        float m = -1;
        for (float f : flare) m = Math.max(m, f);
        return m;
    }

    public float min() {
        float m = 9;
        for (float f : flare) m = Math.min(m, f);
        return m;
    }
}
