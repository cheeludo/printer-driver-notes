package com.beckytidus.girlfriendmod.content;

/**
 * Her bust and rear shapes: picked from a list in her Figure menu, separate from the size sliders (a shape changes the
 * form, the slider still sets how big). Pure numbers, so they're tested on their own.
 */
public final class FigureShapes {
    public static final String[] BUST = {"Natural", "Round", "Teardrop", "Perky"};
    public static final String[] REAR = {"Natural", "Round & perky", "Heart", "Bubble"};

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
            default -> new float[]{1f, 1f, 1f, 0f, 0f};
        };
    }

    /** The painted bust for a shape: {width, height multipliers, how much lower its centre sits (pixels)}. */
    public static float[] paintedBust(int style) {
        return switch (clampBust(style)) {
            case 1 -> new float[]{1.06f, 1.08f, -0.15f};
            case 2 -> new float[]{1.0f, 1.12f, 0.4f};
            case 3 -> new float[]{0.95f, 0.9f, -0.4f};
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
