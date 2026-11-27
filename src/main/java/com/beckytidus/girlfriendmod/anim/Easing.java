package com.beckytidus.girlfriendmod.anim;

import java.util.Locale;

/** How a keyframe is approached from the previous one. Names follow easings.net ("ease_out_back" etc.). */
public enum Easing {
    LINEAR, STEP,
    IN_SINE, OUT_SINE, IN_OUT_SINE,
    IN_QUAD, OUT_QUAD, IN_OUT_QUAD,
    IN_CUBIC, OUT_CUBIC, IN_OUT_CUBIC,
    IN_BACK, OUT_BACK, IN_OUT_BACK,
    OUT_ELASTIC, OUT_BOUNCE;

    /** Used when a keyframe doesn't say: gentle and natural for body motion. */
    public static final Easing DEFAULT = IN_OUT_SINE;

    public static Easing parse(String name) {
        if (name == null || name.isBlank()) return DEFAULT;
        String n = name.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (n.startsWith("ease_")) n = n.substring(5);
        switch (n) {
            case "smooth", "sine", "default" -> { return IN_OUT_SINE; }
            case "instant", "hold", "constant" -> { return STEP; }
            case "bounce" -> { return OUT_BOUNCE; }
            case "elastic" -> { return OUT_ELASTIC; }
            case "back", "overshoot" -> { return OUT_BACK; }
            default -> {
            }
        }
        // accept both "in_out_sine" and "sine_in_out"
        for (Easing e : values()) {
            String a = e.name().toLowerCase(Locale.ROOT);
            if (a.equals(n)) return e;
            int split = a.lastIndexOf('_');
            if (split > 0 && (a.substring(split + 1) + "_" + a.substring(0, split)).equals(n)) return e;
        }
        return DEFAULT;
    }

    /** x in [0,1] -> eased progress (may overshoot for back/elastic). */
    public float apply(float x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        double pi = Math.PI;
        return (float) switch (this) {
            case LINEAR -> x;
            case STEP -> 0;
            case IN_SINE -> 1 - Math.cos(x * pi / 2);
            case OUT_SINE -> Math.sin(x * pi / 2);
            case IN_OUT_SINE -> -(Math.cos(pi * x) - 1) / 2;
            case IN_QUAD -> x * x;
            case OUT_QUAD -> 1 - (1 - x) * (1 - x);
            case IN_OUT_QUAD -> x < 0.5 ? 2 * x * x : 1 - Math.pow(-2 * x + 2, 2) / 2;
            case IN_CUBIC -> x * x * x;
            case OUT_CUBIC -> 1 - Math.pow(1 - x, 3);
            case IN_OUT_CUBIC -> x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
            case IN_BACK -> 2.70158 * x * x * x - 1.70158 * x * x;
            case OUT_BACK -> 1 + 2.70158 * Math.pow(x - 1, 3) + 1.70158 * Math.pow(x - 1, 2);
            case IN_OUT_BACK -> {
                double c2 = 1.70158 * 1.525;
                yield x < 0.5
                    ? (Math.pow(2 * x, 2) * ((c2 + 1) * 2 * x - c2)) / 2
                    : (Math.pow(2 * x - 2, 2) * ((c2 + 1) * (x * 2 - 2) + c2) + 2) / 2;
            }
            case OUT_ELASTIC -> Math.pow(2, -10 * x) * Math.sin((x * 10 - 0.75) * (2 * pi / 3)) + 1;
            case OUT_BOUNCE -> bounce(x);
        };
    }

    private static double bounce(double x) {
        double n1 = 7.5625, d1 = 2.75;
        if (x < 1 / d1) return n1 * x * x;
        if (x < 2 / d1) return n1 * (x -= 1.5 / d1) * x + 0.75;
        if (x < 2.5 / d1) return n1 * (x -= 2.25 / d1) * x + 0.9375;
        return n1 * (x -= 2.625 / d1) * x + 0.984375;
    }
}
