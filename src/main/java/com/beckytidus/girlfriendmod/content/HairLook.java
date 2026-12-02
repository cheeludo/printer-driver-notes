package com.beckytidus.girlfriendmod.content;

/** Her hair's setting as text (pure, tested on its own). */
public final class HairLook {
    private HairLook() {
    }

    /**
     * What her hair's set to for a style and colour from her Hair menu: "style=RRGGBB", two-tone "style=RRGGBB-RRGGBB"
     * (the roots, then the ends), or "" for her own hair as it is. Anything else in the colour is dropped.
     */
    public static String value(String style, String colorHex) {
        String color = colorHex != null && colorHex.matches("[0-9A-Fa-f]{6}(-[0-9A-Fa-f]{6})?") ? colorHex.toUpperCase(java.util.Locale.ROOT) : "";
        return style.equals("original") && color.isEmpty() ? "" : style + "=" + color;
    }
}
