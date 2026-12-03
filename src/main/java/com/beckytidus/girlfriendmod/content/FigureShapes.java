package com.beckytidus.girlfriendmod.content;

/**
 * Her bust and rear shapes: picked from a list in her Figure menu, separate from the size sliders (a shape changes the
 * form, the slider still sets how big). Pure numbers, so they're tested on their own.
 */
public final class FigureShapes {
    public static final String[] BUST = {"Natural", "Round", "Teardrop", "Perky", "Full & forward"};
    public static final String[] REAR = {"Natural", "Round & perky", "Heart", "Bubble"};
    /** Her belly: as it is, or smooth (rounded corners and a gradual waist, a flat toned look). */
    public static final String[] BELLY = {"As is", "Smooth"};

    /** Her waist profile under her chest, smooth: the same widths at top and bottom, a gradual curve between. */
    public static final float[] SMOOTH_PROFILE = {9, 8.7f, 7.6f, 6.3f, 5.6f, 5.6f, 6.4f, 8.1f, 10.2f, 12.1f, 13.5f, 14.4f, 14.85f, 15, 15, 15};
    /** Smooth belly: how far each of her 8 columns sits back from her front, and in from her back (pixels). */
    public static final float[] FRONT_ROUND = {0.75f, 0.28f, 0.06f, 0f, 0f, 0.06f, 0.28f, 0.75f};
    public static final float[] BACK_ROUND = {0.5f, 0.16f, 0f, 0f, 0f, 0f, 0.16f, 0.5f};

    /** Her hands and feet: 0 the plain blocky ends, 1 shaped (slim wrists and ankles, a hand with a thumb, a foot). */
    public static final String[] HANDS = {"Blocky", "Pretty"};
    /** Nail polish (fingers and toes, on bare hands and feet): the names, and their colours. */
    public static final String[] NAILS = {"None", "Pink", "Red", "Nude", "White", "Black", "Gold", "Lilac", "Coral", "Teal", "French"};
    public static final int[] NAIL_RGB = {0, 0xF27BB0, 0xC0182C, 0xD9A58F, 0xF4F1EC, 0x1B1820, 0xD9AE3C, 0xB49AE0, 0xF0785C, 0x2AA6A0, 0xFFF8F0};

    /** Her jewelry with shaped hands and feet: a bracelet on each wrist, an anklet on each ankle, a ring on each ring finger. */
    public static final String[] JEWELRY = {"None", "Gold", "Silver", "Rose gold", "Pearl"};
    public static final int[] JEWELRY_RGB = {0, 0xE8B931, 0xD6DAE0, 0xE7A68F, 0xF2EDE0};

    public static int clampJewelry(int i) {
        return Math.floorMod(i, JEWELRY.length);
    }

    public static int clampHands(int i) {
        return Math.floorMod(i, HANDS.length);
    }

    public static int clampNails(int i) {
        return Math.floorMod(i, NAILS.length);
    }

    public static int clampBelly(int i) {
        return Math.floorMod(i, BELLY.length);
    }

    /** How much of the rounding a body row gets: none at her shoulders and chest, all of it from under her chest down. */
    public static float bellyBlend(float y) {
        float t = Math.clamp((y - 3f) / 1.5f, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    private FigureShapes() {
    }

    public static int clampBust(int i) {
        return Math.floorMod(i, BUST.length);
    }

    public static int clampRear(int i) {
        return Math.floorMod(i, REAR.length);
    }

    /**
     * The 3D bust for a shape: {width, height, depth multipliers, lift in pixels (negative = higher), tilt in degrees
     * (positive = fuller underneath, negative = lifted)}.
     */
    public static float[] bust(int style) {
        return switch (clampBust(style)) {
            case 1 -> new float[]{1.0f, 1.12f, 1.08f, -0.25f, 0f};    // round: as tall as wide, full all round
            case 2 -> new float[]{1.0f, 1.12f, 1.0f, 0.35f, 9f};      // teardrop: fuller lower down
            case 3 -> new float[]{0.95f, 0.94f, 1.1f, -0.45f, -8f};   // perky: higher, lifted, more forward
            case 4 -> new float[]{1.04f, 1.06f, 1.32f, -0.55f, -5f};  // full & forward: round, high, and out the most at the front
            default -> new float[]{1f, 1f, 1f, 0f, 0f};
        };
    }

    /** The painted bust for a shape: {width, height multipliers, how much lower its centre sits (pixels)}. */
    public static float[] paintedBust(int style) {
        return switch (clampBust(style)) {
            case 1 -> new float[]{1.06f, 1.08f, -0.15f};
            case 2 -> new float[]{1.0f, 1.12f, 0.4f};
            case 3 -> new float[]{0.95f, 0.9f, -0.4f};
            case 4 -> new float[]{1.06f, 1.0f, -0.5f};
            default -> new float[]{1f, 1f, 0f};
        };
    }

    /**
     * Her rear for a shape: {lobe width, height, depth multipliers, how much lower it sits (pixels; negative = higher),
     * spacing multiplier}.
     */
    public static float[] rear(int style) {
        return switch (clampRear(style)) {
            case 1 -> new float[]{0.98f, 0.92f, 1.18f, -0.6f, 0.95f}; // round & perky: higher, rounder, out more
            case 2 -> new float[]{1.14f, 1.1f, 0.95f, 0.55f, 1.06f};  // heart: wider and fuller low down
            case 3 -> new float[]{1.06f, 1.06f, 1.25f, 0f, 1.0f};     // bubble: big and round from every side
            default -> new float[]{1f, 1f, 1f, 0f, 1f};
        };
    }
}
