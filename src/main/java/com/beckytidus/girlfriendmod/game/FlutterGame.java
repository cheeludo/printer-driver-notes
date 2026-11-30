package com.beckytidus.girlfriendmod.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Flutter Val: a little Valerie with fairy wings flutters through gaps between neon heart pillars over a night city.
 * Tap to flutter up, gravity pulls her down; every pillar passed is a point; touch a pillar or the ground and it's over.
 * The screen is 160 by 120 pixels. No Minecraft classes, so it can be tested on its own.
 */
public final class FlutterGame {
    public static final int W = 160, H = 120, GROUND = 104, VAL_X = 40, VAL_W = 12, VAL_H = 14, PILLAR_W = 18;
    public static final double GRAVITY = 400, FLAP = -115, SPEED = 52, GAP = 42, SPACING = 74;

    public enum State { TITLE, PLAYING, OVER }

    /** A pillar: its left edge and where its gap starts (the gap is GAP high). */
    public static final class Pillar {
        public double x;
        public final double gapY;
        public boolean passed;

        Pillar(double x, double gapY) {
            this.x = x;
            this.gapY = gapY;
        }
    }

    public State state = State.TITLE;
    public double y = 50, vy, time, scroll;
    public int score, best, flaps;
    public final List<Pillar> pillars = new ArrayList<>();
    private final Random rnd;

    public FlutterGame(long seed) {
        rnd = new Random(seed);
    }

    /** Tap: start, flutter up, or (after a moment) play again. */
    public void flap() {
        switch (state) {
            case TITLE -> start();
            case PLAYING -> {
                vy = FLAP;
                flaps++;
            }
            case OVER -> {
                if (time > 0.6) start();
            }
        }
    }

    private void start() {
        state = State.PLAYING;
        y = 50;
        vy = FLAP;
        score = 0;
        time = 0;
        pillars.clear();
        for (int i = 0; i < 3; i++) addPillar(W + 30 + i * SPACING);
    }

    private void addPillar(double x) {
        pillars.add(new Pillar(x, 14 + rnd.nextDouble() * (GROUND - GAP - 28)));
    }

    /** On by dt seconds (in small steps, so it plays the same at any frame rate). */
    public void step(double dt) {
        double left = Math.min(dt, 0.25);
        while (left > 0) {
            double h = Math.min(1 / 120.0, left);
            left -= h;
            tick(h);
        }
    }

    private void tick(double h) {
        time += h;
        scroll += h * (state == State.PLAYING ? SPEED : 20);
        if (state == State.TITLE) {
            y = 50 + Math.sin(time * 3) * 6; // bobbing on the title screen
            return;
        }
        if (state == State.OVER) {
            // falls to the ground
            if (y + VAL_H < GROUND) {
                vy += GRAVITY * h;
                y = Math.min(GROUND - VAL_H, y + vy * h);
            }
            return;
        }
        vy = Math.min(220, vy + GRAVITY * h);
        y += vy * h;
        if (y < -4) {
            y = -4;
            vy = 0;
        }
        for (Pillar p : pillars) {
            p.x -= SPEED * h;
            if (!p.passed && p.x + PILLAR_W < VAL_X) {
                p.passed = true;
                score++;
                if (score > best) best = score;
            }
        }
        if (!pillars.isEmpty() && pillars.get(0).x + PILLAR_W < -2) {
            pillars.remove(0);
            addPillar(pillars.get(pillars.size() - 1).x + SPACING);
        }
        if (hit()) {
            state = State.OVER;
            time = 0;
            vy = Math.min(vy, 0);
        }
    }

    /** Touching a pillar or the ground (a little forgiving: her outline, not her square). */
    public boolean hit() {
        double x0 = VAL_X + 2, x1 = VAL_X + VAL_W - 2, y0 = y + 2, y1 = y + VAL_H - 1;
        if (y1 >= GROUND) return true;
        for (Pillar p : pillars)
            if (x1 > p.x && x0 < p.x + PILLAR_W && (y0 < p.gapY || y1 > p.gapY + GAP)) return true;
        return false;
    }

    /** The pillar coming up next (the first she hasn't passed), or null. */
    public Pillar next() {
        for (Pillar p : pillars) if (p.x + PILLAR_W >= VAL_X) return p;
        return null;
    }

    /** For tests and the demo: flutter whenever she's sinking below the middle of the next gap. */
    public void autopilot() {
        if (state != State.PLAYING) return;
        Pillar p = next();
        double target = p == null ? 50 : p.gapY + GAP / 2 - VAL_H / 2.0;
        if (y > target + 4 && vy > 0) flap();
    }
}
