package com.beckytidus.girlfriendmod.ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The inside of a ride (the limo, the private jet, a train carriage), drawn around you while you ride. Outside, the
 * vehicle is a small model; inside, you get the full cabin, and its windows are open to the real world going by (the
 * vehicle really is moving, so what you see through the glass is the actual city, sky or countryside).
 * <p>
 * Everything is in the vehicle's own space (it faces +z, +x is its left, y up from its base). Each part belongs to a
 * wall (or none): when the camera is outside the cabin (third person, or a scene camera), the walls on the camera's
 * side are left out so you look in like a doll's house instead of at a black box.
 */
public final class Cabin {
    public static final int NONE = 0, LEFT = 1, RIGHT = 2, FRONT = 3, BACK = 4, ROOF = 5;
    /** How a part is drawn: plain, always lit, see-through glass, a mood-light strip (slowly changing colour), a twinkling star, the sunroof panel (gone when it's open). */
    public static final int SOLID = 0, GLOW = 1, GLASS = 2, MOOD = 3, STAR = 4, SUNROOF = 5;

    /** A box of the cabin: which wall it's part of, its texture (a vanilla block name, or "mod:name" for one of ours), how it's drawn. */
    public record Part(int wall, String tex, int mode, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
    }

    /** The inside bounds (the camera inside these sees the whole cabin) and the parts. */
    public final float x0, y0, z0, x1, y1, z1;
    public final List<Part> parts;

    Cabin(float x0, float y0, float z0, float x1, float y1, float z1, List<Part> parts) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.x1 = x1;
        this.y1 = y1;
        this.z1 = z1;
        this.parts = Collections.unmodifiableList(parts);
    }

    /** The walls to leave out for a camera at this spot (in the vehicle's space): a bit per wall, 1 &lt;&lt; wall. */
    public int hidden(double cx, double cy, double cz) {
        int h = 0;
        if (cx > x1) h |= 1 << LEFT;
        if (cx < x0) h |= 1 << RIGHT;
        if (cz > z1) h |= 1 << FRONT;
        if (cz < z0) h |= 1 << BACK;
        if (cy > y1) h |= 1 << ROOF;
        return h;
    }

    public boolean inside(double cx, double cy, double cz) {
        return hidden(cx, cy, cz) == 0 && cy >= y0;
    }

    /** Is this part drawn, for a camera that hides these walls, with the sunroof open or shut? */
    public static boolean shown(Part p, int hidden, boolean sunroofOpen) {
        if (p.mode == SUNROOF && sunroofOpen) return false;
        return p.wall == NONE || (hidden & (1 << p.wall)) == 0;
    }

    /** Mood lighting: slowly drifts through violet, blue, teal and rose (not always pink). */
    public static int moodColor(float time, int shift) {
        int[] cols = {0x8A5CFF, 0x3D7BFF, 0x1EC8C8, 0xFF5AA8, 0xB04CFF};
        float t = (time / 90f + shift * 0.37f) % cols.length;
        if (t < 0) t += cols.length;
        int i = (int) t, j = (i + 1) % cols.length;
        float f = t - i;
        int a = cols[i], b = cols[j];
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f), g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f),
            bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // ---------------------------------------------------------------- building them

    private static final class B {
        final List<Part> parts = new ArrayList<>();

        B box(int wall, String tex, int mode, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
            parts.add(new Part(wall, tex, mode, color, Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)));
            return this;
        }

        B solid(int wall, String tex, float x0, float y0, float z0, float x1, float y1, float z1) {
            return box(wall, tex, SOLID, -1, x0, y0, z0, x1, y1, z1);
        }

        B tinted(int wall, String tex, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
            return box(wall, tex, SOLID, color, x0, y0, z0, x1, y1, z1);
        }

        /** A side wall running along z at x (inner face at x, outer at x + t*sign), with windows between posts. */
        B sideWall(int wall, float xIn, float xOut, float yLow, float yWinLow, float yWinHigh, float yTop, float z0, float z1, float[] posts, float postW, String panel, String glass) {
            solid(wall, panel, xIn, yLow, z0, xOut, yWinLow, z1);
            solid(wall, panel, xIn, yWinHigh, z0, xOut, yTop, z1);
            for (float pz : posts) solid(wall, panel, xIn, yWinLow, pz - postW / 2, xOut, yWinHigh, pz + postW / 2);
            float mid = (xIn + xOut) / 2;
            box(wall, glass, GLASS, -1, mid - 0.004f, yWinLow, z0, mid + 0.004f, yWinHigh, z1);
            return this;
        }

        /** Deterministic little stars over a stretch of ceiling. */
        B stars(int n, float x0, float x1, float y, float z0, float z1, long seed) {
            java.util.Random r = new java.util.Random(seed);
            for (int i = 0; i < n; i++) {
                float x = x0 + r.nextFloat() * (x1 - x0), z = z0 + r.nextFloat() * (z1 - z0), s = 0.012f + r.nextFloat() * 0.012f;
                box(ROOF, "white_concrete", STAR, i, x - s, y - 0.006f, z - s, x + s, y, z + s);
            }
            return this;
        }
    }

    // ---------------------------------------------------------------- the limo

    /** Where everyone sits in the limo (car space): you on the back seat, her across from you or beside you, the driver. */
    public static final float LIMO_SEAT_Y = 0.45f, LIMO_YOU_X = 0.28f, LIMO_YOU_Z = -2.45f, LIMO_HER_X = -0.08f, LIMO_HER_Z = 0.62f, LIMO_BESIDE_X = -0.42f;
    public static final float LIMO_HALF_W = 1.0f, LIMO_HALF_L = 3.8f, LIMO_ROOF = 1.86f;
    /** The sunroof opening, over where she sits across from you. */
    public static final float SUNROOF_X = 0.46f, SUNROOF_Z0 = 0.05f, SUNROOF_Z1 = 1.0f;

    private static Cabin limo;

    public static Cabin limo() {
        if (limo != null) return limo;
        B b = new B();
        String cream = "white_concrete", leatherTone = "white_terracotta", wood = "dark_oak_planks", trim = "black_concrete", stone = "polished_blackstone";
        int creamTint = 0xFFF4E9D6;
        float wIn = 0.92f, wOut = 0.98f, back = -2.95f, part = 1.15f;
        // floor: deep carpet in the back, rubber mat up front
        b.tinted(NONE, "gray_wool", 0xFF2A2630, -wOut, 0.08f, back, wOut, 0.14f, part);
        b.solid(NONE, "black_concrete", -wOut, 0.08f, part, wOut, 0.14f, 2.6f);
        // the back wall with its little rear window
        b.solid(BACK, trim, -wOut, 0.14f, back - 0.07f, wOut, 0.95f, back);
        b.solid(BACK, trim, -wOut, 0.95f, back - 0.07f, -0.5f, 1.5f, back);
        b.solid(BACK, trim, 0.5f, 0.95f, back - 0.07f, wOut, 1.5f, back);
        b.solid(BACK, trim, -wOut, 1.5f, back - 0.07f, wOut, 1.8f, back);
        b.box(BACK, "gray_stained_glass", GLASS, -1, -0.5f, 0.95f, back - 0.04f, 0.5f, 1.5f, back - 0.03f);
        // the sides: long windows (tinted from outside, clear enough from in here)
        float[] posts = {back + 0.12f, -1.05f, part + 0.06f, 2.42f};
        b.sideWall(LEFT, wIn, wOut, 0.14f, 0.88f, 1.48f, 1.8f, back - 0.07f, 2.45f, posts, 0.2f, trim, "gray_stained_glass");
        b.sideWall(RIGHT, -wIn, -wOut, 0.14f, 0.88f, 1.48f, 1.8f, back - 0.07f, 2.45f, posts, 0.2f, trim, "gray_stained_glass");
        // the roof, with the sunroof over her seat
        b.solid(ROOF, trim, -wOut, 1.8f, back - 0.07f, wOut, LIMO_ROOF, SUNROOF_Z0);
        b.solid(ROOF, trim, -wOut, 1.8f, SUNROOF_Z1, wOut, LIMO_ROOF, 2.45f);
        b.solid(ROOF, trim, -wOut, 1.8f, SUNROOF_Z0, -SUNROOF_X, LIMO_ROOF, SUNROOF_Z1);
        b.solid(ROOF, trim, SUNROOF_X, 1.8f, SUNROOF_Z0, wOut, LIMO_ROOF, SUNROOF_Z1);
        b.box(ROOF, "black_stained_glass", SUNROOF, -1, -SUNROOF_X, 1.81f, SUNROOF_Z0, SUNROOF_X, 1.83f, SUNROOF_Z1);
        // a starry headliner, and mood light along the roof edges and the floor
        b.tinted(ROOF, "black_wool", 0xFF141019, -wIn, 1.77f, back, wIn, 1.8f, SUNROOF_Z0);
        b.tinted(ROOF, "black_wool", 0xFF141019, -wIn, 1.77f, SUNROOF_Z1, wIn, 1.8f, part);
        b.stars(46, -0.85f, 0.85f, 1.77f, back + 0.1f, SUNROOF_Z0 - 0.05f, 7);
        b.box(ROOF, "white_concrete", MOOD, 0, wIn - 0.05f, 1.72f, back, wIn, 1.77f, part);
        b.box(ROOF, "white_concrete", MOOD, 0, -wIn, 1.72f, back, -wIn + 0.05f, 1.77f, part);
        // the partition: wood below, smoked glass so you can just make out the driver and the road ahead
        b.solid(FRONT, wood, -wIn, 0.14f, part, wIn, 0.95f, part + 0.07f);
        b.box(FRONT, "black_stained_glass", GLASS, -1, -wIn, 0.95f, part + 0.03f, wIn, 1.6f, part + 0.04f);
        b.solid(FRONT, trim, -wIn, 1.6f, part, wIn, 1.8f, part + 0.07f);
        // your seat: the long back bench, pleated cream leather
        b.tinted(NONE, cream, creamTint, -0.9f, 0.14f, back, 0.9f, 0.42f, -2.12f);
        b.tinted(NONE, leatherTone, creamTint, -0.9f, 0.42f, back + 0.02f, 0.9f, LIMO_SEAT_Y, -2.14f);
        b.tinted(NONE, cream, creamTint, -0.9f, LIMO_SEAT_Y, back, 0.9f, 1.25f, back + 0.2f);
        for (float x = -0.75f; x <= 0.76f; x += 0.3f) b.tinted(NONE, leatherTone, 0xFFD8C9B0, x - 0.006f, 0.55f, back + 0.2f, x + 0.006f, 1.2f, back + 0.205f);
        // hers: the bench against the partition, facing you
        b.tinted(NONE, cream, creamTint, -0.9f, 0.14f, 0.3f, 0.9f, 0.42f, part);
        b.tinted(NONE, leatherTone, creamTint, -0.9f, 0.42f, 0.32f, 0.9f, LIMO_SEAT_Y, part - 0.02f);
        b.tinted(NONE, cream, creamTint, -0.9f, LIMO_SEAT_Y, part - 0.2f, 0.9f, 1.25f, part);
        for (float x = -0.75f; x <= 0.76f; x += 0.3f) b.tinted(NONE, leatherTone, 0xFFD8C9B0, x - 0.006f, 0.55f, part - 0.205f, x + 0.006f, 1.2f, part - 0.2f);
        // the side bench along the right
        b.tinted(NONE, cream, creamTint, -wIn, 0.14f, -2.05f, -0.5f, 0.42f, 0.25f);
        b.tinted(NONE, cream, creamTint, -wIn, 0.42f, -2.05f, -0.8f, 0.88f, 0.25f);
        // the bar along the left: dark wood, a stone top, a glowing strip, bottles, champagne on ice, two flutes
        b.solid(NONE, wood, 0.5f, 0.14f, -2.05f, wIn, 0.78f, 0.25f);
        b.solid(NONE, stone, 0.47f, 0.78f, -2.08f, wIn, 0.82f, 0.28f);
        b.box(NONE, "white_concrete", MOOD, 1, 0.47f, 0.74f, -2.05f, 0.5f, 0.78f, 0.25f);
        b.box(NONE, "white_concrete", MOOD, 2, 0.47f, 0.14f, -2.05f, 0.5f, 0.18f, 0.25f);
        b.box(NONE, "white_concrete", MOOD, 3, -0.5f, 0.14f, -2.05f, -0.47f, 0.18f, 0.25f);
        b.box(NONE, "white_concrete", MOOD, 4, -0.9f, 0.14f, -2.15f, 0.9f, 0.18f, -2.12f);
        float[][] bottles = {{0.72f, -1.85f}, {0.82f, -1.7f}, {0.7f, -1.55f}};
        String[] bottleGlass = {"green_stained_glass", "brown_stained_glass", "purple_stained_glass"};
        for (int i = 0; i < bottles.length; i++) {
            float x = bottles[i][0], z = bottles[i][1];
            b.box(NONE, bottleGlass[i], GLASS, -1, x - 0.045f, 0.82f, z - 0.045f, x + 0.045f, 1.04f, z + 0.045f);
            b.box(NONE, bottleGlass[i], GLASS, -1, x - 0.02f, 1.04f, z - 0.02f, x + 0.02f, 1.12f, z + 0.02f);
            b.solid(NONE, "gold_block", x - 0.022f, 1.12f, z - 0.022f, x + 0.022f, 1.14f, z + 0.022f);
        }
        b.solid(NONE, "iron_block", 0.6f, 0.82f, -0.75f, 0.84f, 1.0f, -0.51f);
        b.solid(NONE, "packed_ice", 0.62f, 1.0f, -0.73f, 0.82f, 1.02f, -0.53f);
        b.tinted(NONE, "green_concrete", 0xFF1D3A22, 0.69f, 0.95f, -0.66f, 0.75f, 1.16f, -0.6f);
        b.solid(NONE, "gold_block", 0.695f, 1.16f, -0.655f, 0.745f, 1.22f, -0.605f);
        for (float z : new float[]{-1.2f, -1.05f}) {
            b.box(NONE, "glass", GLASS, -1, 0.66f - 0.008f, 0.82f, z - 0.008f, 0.66f + 0.008f, 0.92f, z + 0.008f);
            b.box(NONE, "glass", GLASS, -1, 0.66f - 0.028f, 0.92f, z - 0.028f, 0.66f + 0.028f, 1.06f, z + 0.028f);
            b.tinted(NONE, "yellow_concrete", 0xFFF0D98A, 0.66f - 0.02f, 0.93f, z - 0.02f, 0.66f + 0.02f, 1.02f, z + 0.02f);
        }
        // up front: the driver (in his cap), his seat, the dash, the windshield and the long black hood
        b.solid(NONE, "black_wool", -0.9f, 0.14f, 1.55f, 0.9f, 0.48f, 2.1f);
        b.solid(NONE, "black_wool", -0.9f, 0.48f, 1.48f, 0.9f, 1.15f, 1.62f);
        b.solid(NONE, "black_concrete", 0.3f, 0.48f, 1.7f, 0.62f, 1.15f, 1.92f);
        b.tinted(NONE, "white_terracotta", 0xFFE8C4A6, 0.36f, 1.15f, 1.72f, 0.56f, 1.38f, 1.92f);
        b.solid(NONE, "black_concrete", 0.34f, 1.38f, 1.7f, 0.58f, 1.45f, 1.96f);
        b.solid(NONE, "black_concrete", 0.34f, 1.38f, 1.94f, 0.58f, 1.4f, 2.04f);
        b.solid(NONE, "gray_concrete", -0.92f, 0.62f, 2.3f, 0.92f, 0.95f, 2.55f);
        b.solid(NONE, "black_concrete", 0.4f, 0.8f, 2.12f, 0.52f, 0.92f, 2.16f);
        b.box(FRONT, "glass", GLASS, -1, -0.92f, 0.95f, 2.45f, 0.92f, 1.78f, 2.47f);
        b.solid(NONE, "black_concrete", -wOut, 0.3f, 2.55f, wOut, 0.95f, LIMO_HALF_L);
        b.solid(NONE, "iron_block", -0.12f, 0.95f, 3.55f, 0.12f, 1.0f, 3.7f);
        return limo = new Cabin(-wOut, 0.0f, back - 0.07f, wOut, LIMO_ROOF, 2.6f, b.parts);
    }

    // ---------------------------------------------------------------- the private jet

    /** The jet (its space: +z is the nose, y up from the ground under its wheels). Seats like the limo's: you on the sofa at the back of the lounge, her across, or beside you. */
    public static final float JET_SEAT_Y = 1.25f, JET_YOU_X = 0.3f, JET_YOU_Z = -2.45f, JET_HER_X = 0.45f, JET_HER_Z = 0.62f, JET_BESIDE_X = -0.42f;
    public static final float JET_FLOOR = 0.85f, JET_CEIL = 2.9f, JET_HALF_W = 1.3f;

    private static Cabin jet;

    public static Cabin jet() {
        if (jet != null) return jet;
        B b = new B();
        float f = JET_FLOOR, top = JET_CEIL, w = JET_HALF_W, wo = w + 0.08f, back = -3.15f, front = 1.75f;
        String ivory = "white_concrete", wood = "stripped_dark_oak_log", walnut = "dark_oak_planks", stone = "smooth_quartz";
        int ivoryTint = 0xFFF2EBDD, leather = 0xFFEFE3CC;
        // floor: dark wood with a cream runner
        b.solid(NONE, walnut, -wo, f - 0.08f, back - 0.1f, wo, f, front + 1.4f);
        b.tinted(NONE, "white_wool", 0xFFE9DFC8, -0.5f, f, back, 0.5f, f + 0.01f, front + 1.3f);
        // the sides: ivory panels, a row of big round-cornered windows, a wood rail along the bottom
        float wl = 1.62f, wh = 2.32f;
        float[] posts = new float[9];
        for (int i = 0; i < posts.length; i++) posts[i] = back + 0.05f + i * 0.72f;
        b.sideWall(LEFT, w, wo, f, wl, wh, top, back - 0.1f, front + 1.4f, posts, 0.34f, ivory, "glass");
        b.sideWall(RIGHT, -w, -wo, f, wl, wh, top, back - 0.1f, front + 1.4f, posts, 0.34f, ivory, "glass");
        for (int side : new int[]{-1, 1}) {
            float x0 = side * (w - 0.02f), x1 = side * (w - 0.06f);
            b.solid(side > 0 ? LEFT : RIGHT, wood, x0, f + 0.25f, back, x1, f + 0.32f, front + 1.3f);
            // the window corners, rounded off
            for (float pz : posts) {
                b.tinted(side > 0 ? LEFT : RIGHT, ivory, ivoryTint, x0, wl, pz + 0.17f, side * wo, wl + 0.08f, pz + 0.27f);
                b.tinted(side > 0 ? LEFT : RIGHT, ivory, ivoryTint, x0, wh - 0.08f, pz + 0.17f, side * wo, wh, pz + 0.27f);
                b.tinted(side > 0 ? LEFT : RIGHT, ivory, ivoryTint, x0, wl, pz - 0.27f, side * wo, wl + 0.08f, pz - 0.17f);
                b.tinted(side > 0 ? LEFT : RIGHT, ivory, ivoryTint, x0, wh - 0.08f, pz - 0.27f, side * wo, wh, pz - 0.17f);
            }
            // the ceiling curving down to the walls, with a strip of mood light in the curve
            b.tinted(ROOF, ivory, ivoryTint, side * (w - 0.35f), top - 0.25f, back, side * w, top - 0.05f, front + 1.4f);
            b.box(ROOF, "white_concrete", MOOD, side > 0 ? 0 : 2, side * (w - 0.37f), top - 0.3f, back, side * (w - 0.35f), top - 0.24f, front + 1.4f);
        }
        b.tinted(ROOF, ivory, ivoryTint, -wo, top - 0.05f, back - 0.1f, wo, top + 0.05f, front + 1.4f);
        for (float z = back + 0.6f; z < front + 1.2f; z += 1.0f) {
            b.box(ROOF, "white_concrete", GLOW, 0xFFFFF1D6, -0.06f, top - 0.07f, z - 0.06f, 0.06f, top - 0.05f, z + 0.06f);
        }
        // the back wall: walnut, a big screen showing the flight map, mood light round it
        b.solid(BACK, walnut, -wo, f, back - 0.12f, wo, top, back - 0.05f);
        b.solid(BACK, "black_concrete", -0.7f, 1.55f, back - 0.05f, 0.7f, 2.35f, back - 0.03f);
        b.box(BACK, "light_blue_concrete", GLOW, 0xFF4A86C8, -0.62f, 1.62f, back - 0.03f, 0.62f, 2.28f, back - 0.025f);
        b.box(BACK, "white_concrete", GLOW, 0xFFFFFFFF, -0.3f, 1.9f, back - 0.025f, 0.3f, 1.92f, back - 0.02f);
        b.box(BACK, "white_concrete", MOOD, 1, -0.74f, 1.51f, back - 0.05f, 0.74f, 1.55f, back - 0.02f);
        // your sofa across the back: deep cream leather, cushions, armrests
        b.tinted(NONE, ivory, leather, -1.15f, f, back - 0.05f, 1.15f, f + 0.36f, back + 0.9f);
        b.tinted(NONE, "white_terracotta", leather, -1.12f, f + 0.36f, back + 0.02f, 1.12f, JET_SEAT_Y, back + 0.88f);
        b.tinted(NONE, ivory, leather, -1.15f, JET_SEAT_Y, back - 0.05f, 1.15f, f + 1.2f, back + 0.18f);
        for (int side : new int[]{-1, 1}) b.tinted(NONE, ivory, leather, side * 1.15f, f, back, side * 0.98f, f + 0.62f, back + 0.9f);
        b.tinted(NONE, "pink_wool", 0xFFB86A8C, 0.7f, JET_SEAT_Y, back + 0.18f, 0.98f, JET_SEAT_Y + 0.3f, back + 0.28f);
        b.tinted(NONE, "light_blue_wool", 0xFF6A8CB8, -0.98f, JET_SEAT_Y, back + 0.18f, -0.7f, JET_SEAT_Y + 0.3f, back + 0.28f);
        // her seats across: two club chairs facing you
        for (float x : new float[]{-0.6f, JET_HER_X}) {
            b.tinted(NONE, ivory, leather, x - 0.42f, f, 0.3f, x + 0.42f, f + 0.36f, 1.1f);
            b.tinted(NONE, "white_terracotta", leather, x - 0.4f, f + 0.36f, 0.32f, x + 0.4f, JET_SEAT_Y, 1.08f);
            b.tinted(NONE, ivory, leather, x - 0.42f, JET_SEAT_Y, 0.92f, x + 0.42f, f + 1.25f, 1.1f);
            for (int side : new int[]{-1, 1}) b.tinted(NONE, ivory, leather, x + side * 0.42f, f, 0.35f, x + side * 0.32f, f + 0.6f, 1.1f);
        }
        // side tables with little lamps, by the sofa
        for (int side : new int[]{-1, 1}) {
            float x = side * 1.02f;
            b.solid(NONE, walnut, x - 0.2f, f, -2.15f, x + 0.2f, f + 0.6f, -1.75f);
            b.solid(NONE, stone, x - 0.21f, f + 0.6f, -2.16f, x + 0.21f, f + 0.63f, -1.74f);
            b.solid(NONE, "gold_block", x - 0.02f, f + 0.63f, -1.97f, x + 0.02f, f + 0.85f, -1.93f);
            b.box(NONE, "white_concrete", GLOW, 0xFFFFE2B0, x - 0.08f, f + 0.85f, -2.03f, x + 0.08f, f + 0.98f, -1.87f);
        }
        // the galley bar at the front: walnut, a stone top, glowing edge, champagne on ice, glasses, bottles
        b.solid(FRONT, walnut, -wo, f, front + 1.3f, wo, top, front + 1.4f);
        b.solid(FRONT, "black_concrete", -0.35f, f, front + 1.28f, 0.35f, 2.55f, front + 1.3f);
        b.solid(FRONT, "gold_block", 0.22f, 1.7f, front + 1.27f, 0.28f, 1.76f, front + 1.28f);
        for (int side : new int[]{-1, 1}) {
            float x0 = side * 0.5f, x1 = side * (w - 0.05f);
            b.solid(NONE, walnut, x0, f, front + 0.75f, x1, f + 0.95f, front + 1.28f);
            b.solid(NONE, stone, x0, f + 0.95f, front + 0.72f, x1, f + 1.0f, front + 1.28f);
            b.box(NONE, "white_concrete", MOOD, 3, x0, f + 0.9f, front + 0.72f, x1, f + 0.95f, front + 0.74f);
        }
        b.solid(NONE, "iron_block", 0.62f, f + 1.0f, front + 0.85f, 0.86f, f + 1.18f, front + 1.09f);
        b.solid(NONE, "packed_ice", 0.64f, f + 1.18f, front + 0.87f, 0.84f, f + 1.2f, front + 1.07f);
        b.tinted(NONE, "green_concrete", 0xFF1D3A22, 0.71f, f + 1.12f, front + 0.94f, 0.77f, f + 1.33f, front + 1.0f);
        b.solid(NONE, "gold_block", 0.715f, f + 1.33f, front + 0.945f, 0.765f, f + 1.39f, front + 0.995f);
        for (float x : new float[]{-0.75f, -0.62f, 1.0f}) {
            b.box(NONE, "glass", GLASS, -1, x - 0.008f, f + 1.0f, front + 0.95f - 0.008f, x + 0.008f, f + 1.1f, front + 0.95f + 0.008f);
            b.box(NONE, "glass", GLASS, -1, x - 0.028f, f + 1.1f, front + 0.95f - 0.028f, x + 0.028f, f + 1.24f, front + 0.95f + 0.028f);
            b.tinted(NONE, "yellow_concrete", 0xFFF0D98A, x - 0.02f, f + 1.11f, front + 0.95f - 0.02f, x + 0.02f, f + 1.2f, front + 0.95f + 0.02f);
        }
        String[] bottleGlass = {"purple_stained_glass", "brown_stained_glass", "green_stained_glass"};
        for (int i = 0; i < 3; i++) {
            float x = -1.0f + i * 0.13f, z = front + 1.15f;
            b.box(NONE, bottleGlass[i], GLASS, -1, x - 0.045f, f + 1.0f, z - 0.045f, x + 0.045f, f + 1.24f, z + 0.045f);
            b.solid(NONE, "gold_block", x - 0.02f, f + 1.24f, z - 0.02f, x + 0.02f, f + 1.3f, z + 0.02f);
        }
        return jet = new Cabin(-wo, f - 0.1f, back - 0.12f, wo, top + 0.05f, front + 1.4f, b.parts);
    }

    // ---------------------------------------------------------------- the train's dining car

    /** The dining car (its space: +z forward, y up from the top of the rails). A table for two by the window: you facing forward, her across, or beside you. */
    public static final float TRAIN_FLOOR = 0.95f, TRAIN_CEIL = 3.55f, TRAIN_HALF_W = 1.55f, TRAIN_HALF_L = 4.6f;
    public static final float TRAIN_SEAT_Y = TRAIN_FLOOR + 0.45f, TRAIN_YOU_X = 1.0f, TRAIN_YOU_Z = -1.0f, TRAIN_HER_X = 0.95f, TRAIN_HER_Z = 1.0f, TRAIN_BESIDE_X = 0.3f;

    private static Cabin train;

    public static Cabin train() {
        if (train != null) return train;
        B b = new B();
        float f = TRAIN_FLOOR, top = TRAIN_CEIL, w = TRAIN_HALF_W, wo = w + 0.08f, L = TRAIN_HALF_L;
        String wood = "mangrove_planks", cream = "white_terracotta", brass = "gold_block";
        int creamTint = 0xFFF3E7D2, velvet = 0xFF6E1F35, cloth = 0xFFFBF8F2;
        // floor: a burgundy carpet over dark boards
        b.solid(NONE, "dark_oak_planks", -wo, f - 0.1f, -L - 0.1f, wo, f, L + 0.1f);
        b.tinted(NONE, "red_wool", 0xFF7A2232, -w + 0.1f, f, -L, w - 0.1f, f + 0.01f, L);
        // the sides: wood below, big windows, cream above, a brass rail under the windows
        float wl = f + 0.8f, wh = f + 2.05f;
        float[] posts = {-L + 0.1f, -2.4f, 0f, 2.4f, L - 0.1f};
        b.sideWall(LEFT, w, wo, f, wl, wh, top, -L - 0.1f, L + 0.1f, posts, 0.3f, wood, "glass");
        b.sideWall(RIGHT, -w, -wo, f, wl, wh, top, -L - 0.1f, L + 0.1f, posts, 0.3f, wood, "glass");
        for (int side : new int[]{-1, 1}) {
            int wall = side > 0 ? LEFT : RIGHT;
            b.tinted(wall, cream, creamTint, side * (w - 0.01f), wh, -L, side * (w + 0.02f), top, L);
            b.solid(wall, brass, side * (w - 0.05f), wl - 0.06f, -L, side * (w - 0.01f), wl - 0.02f, L);
            // curtains tied back at each post
            for (float pz : posts)
                for (int d : new int[]{-1, 1}) if (Math.abs(pz + d * 0.3f) < L)
                    b.tinted(wall, "red_wool", velvet, side * (w - 0.12f), wl, pz + d * 0.15f - 0.08f, side * (w - 0.02f), wh, pz + d * 0.15f + 0.08f);
        }
        // the ceiling, arched, with brass lamps and a strip of mood light
        b.tinted(ROOF, cream, creamTint, -wo, top - 0.05f, -L - 0.1f, wo, top + 0.05f, L + 0.1f);
        for (int side : new int[]{-1, 1}) {
            b.tinted(ROOF, cream, creamTint, side * (w - 0.4f), top - 0.3f, -L, side * w, top - 0.05f, L);
            b.box(ROOF, "white_concrete", MOOD, side > 0 ? 1 : 3, side * (w - 0.42f), top - 0.36f, -L, side * (w - 0.4f), top - 0.3f, L);
        }
        for (float z = -3.6f; z <= 3.7f; z += 2.4f) {
            b.solid(ROOF, brass, -0.05f, top - 0.25f, z - 0.05f, 0.05f, top - 0.05f, z + 0.05f);
            b.box(ROOF, "white_concrete", GLOW, 0xFFFFE6B8, -0.16f, top - 0.38f, z - 0.16f, 0.16f, top - 0.25f, z + 0.16f);
        }
        // the ends: wood with a glass door to the next carriage
        for (int end : new int[]{-1, 1}) {
            int wall = end > 0 ? FRONT : BACK;
            float z0 = end * L, z1 = end * (L + 0.1f);
            b.solid(wall, wood, -wo, f, z0, -0.45f, top, z1);
            b.solid(wall, wood, 0.45f, f, z0, wo, top, z1);
            b.solid(wall, wood, -0.45f, f + 2.3f, z0, 0.45f, top, z1);
            b.solid(wall, "dark_oak_planks", -0.45f, f, z0, 0.45f, f + 1.0f, z1);
            b.box(wall, "glass", GLASS, -1, -0.4f, f + 1.0f, (z0 + z1) / 2 - 0.005f, 0.4f, f + 2.25f, (z0 + z1) / 2 + 0.005f);
            b.solid(wall, brass, 0.3f, f + 1.05f, z0 - end * 0.03f, 0.36f, f + 1.15f, z0);
        }
        // your table for two, by the left windows: benches in burgundy velvet, a white cloth, a lamp, a rose, two glasses
        for (int end : new int[]{-1, 1}) {
            float back0 = end * 1.45f, back1 = end * 1.62f;
            b.solid(NONE, wood, 0.0f, f, end * 0.72f, w - 0.02f, f + 0.32f, back1);
            b.tinted(NONE, "red_wool", velvet, 0.02f, f + 0.32f, end * 0.74f, w - 0.04f, TRAIN_SEAT_Y, back0);
            b.tinted(NONE, "red_wool", velvet, 0.02f, TRAIN_SEAT_Y, back0, w - 0.04f, f + 1.35f, back1);
            b.solid(NONE, wood, 0.0f, f + 1.35f, back0, w - 0.02f, f + 1.42f, back1);
        }
        b.solid(NONE, wood, w - 0.25f, f, -0.1f, w - 0.05f, f + 0.72f, 0.1f); // (the table's leg, against the wall)
        b.tinted(NONE, "white_wool", cloth, 0.05f, f + 0.72f, -0.45f, w - 0.02f, f + 0.78f, 0.45f);
        b.tinted(NONE, "white_wool", cloth, 0.05f, f + 0.6f, -0.46f, 0.07f, f + 0.78f, 0.46f); // (the cloth hanging down)
        b.solid(NONE, brass, 1.25f, f + 0.78f, -0.04f, 1.31f, f + 1.05f, 0.04f);
        b.box(NONE, "orange_stained_glass", GLASS, -1, 1.16f, f + 1.05f, -0.12f, 1.4f, f + 1.2f, 0.12f);
        b.box(NONE, "white_concrete", GLOW, 0xFFFFD9A0, 1.22f, f + 1.06f, -0.05f, 1.34f, f + 1.12f, 0.05f);
        b.box(NONE, "glass", GLASS, -1, 0.92f, f + 0.78f, 0.12f, 0.98f, f + 0.98f, 0.18f);
        b.tinted(NONE, "red_concrete", 0xFFB01E3A, 0.91f, f + 0.98f, 0.11f, 0.99f, f + 1.06f, 0.19f);
        b.tinted(NONE, "green_concrete", 0xFF2F6B2A, 0.945f, f + 0.85f, 0.145f, 0.955f, f + 0.98f, 0.155f);
        for (float z : new float[]{-0.26f, 0.26f}) {
            b.tinted(NONE, "white_concrete", 0xFFFFFFFF, 0.6f, f + 0.78f, z - 0.14f, 0.9f, f + 0.79f, z + 0.14f); // plates
            b.box(NONE, "glass", GLASS, -1, 0.48f - 0.008f, f + 0.78f, z - 0.008f, 0.48f + 0.008f, f + 0.88f, z + 0.008f);
            b.box(NONE, "glass", GLASS, -1, 0.48f - 0.03f, f + 0.88f, z - 0.03f, 0.48f + 0.03f, f + 1.0f, z + 0.03f);
            b.tinted(NONE, "red_concrete", 0xFF7A1430, 0.48f - 0.022f, f + 0.89f, z - 0.022f, 0.48f + 0.022f, f + 0.95f, z + 0.022f);
        }
        // more tables down the car (the other diners' places, set and waiting)
        for (float zc : new float[]{-3.35f, 3.35f}) {
            b.tinted(NONE, "white_wool", cloth, 0.05f, f + 0.72f, zc - 0.4f, w - 0.02f, f + 0.78f, zc + 0.4f);
            b.solid(NONE, wood, w - 0.25f, f, zc - 0.1f, w - 0.05f, f + 0.72f, zc + 0.1f);
            for (int end : new int[]{-1, 1}) {
                float z0 = zc + end * 0.65f, z1 = zc + end * 1.05f;
                if (Math.abs(z1) > L - 0.05f) z1 = Math.signum(z1) * (L - 0.05f);
                b.tinted(NONE, "red_wool", velvet, 0.02f, f, z0, w - 0.04f, TRAIN_SEAT_Y, z1);
                b.tinted(NONE, "red_wool", velvet, 0.02f, TRAIN_SEAT_Y, z1 - end * 0.15f, w - 0.04f, f + 1.35f, z1);
            }
            b.box(NONE, "white_concrete", GLOW, 0xFFFFD9A0, 1.22f, f + 0.78f, zc - 0.05f, 1.34f, f + 0.9f, zc + 0.05f);
        }
        // along the right: a little bar with stools and bottles
        b.solid(NONE, wood, -w + 0.02f, f, -2.0f, -w + 0.55f, f + 1.0f, 2.0f);
        b.solid(NONE, "smooth_quartz", -w + 0.02f, f + 1.0f, -2.05f, -w + 0.6f, f + 1.05f, 2.05f);
        b.box(NONE, "white_concrete", MOOD, 2, -w + 0.56f, f + 0.95f, -2.0f, -w + 0.6f, f + 1.0f, 2.0f);
        for (float z = -1.5f; z <= 1.6f; z += 1.0f) {
            b.solid(NONE, brass, -0.7f, f, z - 0.03f, -0.64f, f + 0.65f, z + 0.03f);
            b.tinted(NONE, "red_wool", velvet, -0.85f, f + 0.65f, z - 0.18f, -0.49f, f + 0.74f, z + 0.18f);
        }
        String[] bottles = {"green_stained_glass", "brown_stained_glass", "purple_stained_glass", "green_stained_glass"};
        for (int i = 0; i < bottles.length; i++) {
            float z = -1.6f + i * 0.14f, x = -w + 0.2f;
            b.box(NONE, bottles[i], GLASS, -1, x - 0.045f, f + 1.05f, z - 0.045f, x + 0.045f, f + 1.29f, z + 0.045f);
            b.solid(NONE, brass, x - 0.02f, f + 1.29f, z - 0.02f, x + 0.02f, f + 1.35f, z + 0.02f);
        }
        b.solid(NONE, "iron_block", -w + 0.12f, f + 1.05f, 1.2f, -w + 0.36f, f + 1.23f, 1.44f);
        b.tinted(NONE, "green_concrete", 0xFF1D3A22, -w + 0.21f, f + 1.18f, 1.29f, -w + 0.27f, f + 1.39f, 1.35f);
        return train = new Cabin(-wo, f - 0.1f, -L - 0.1f, wo, top + 0.05f, L + 0.1f, b.parts);
    }
}
