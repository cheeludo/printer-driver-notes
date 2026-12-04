package com.beckytidus.girlfriendmod.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class GirlfriendText {
    private static final int PINK = 0xFF7EB6;
    private static final int NAME_COLOR = 0xF5A9F2;

    /** "a Rose", "an Umbrella", "an Hour Glass", "a Unicorn Plush", "a One-Piece": the right article for a name she says. */
    public static String a(String noun) {
        String n = noun == null ? "" : noun.strip();
        String low = n.toLowerCase(java.util.Locale.ROOT);
        boolean an;
        if (low.isEmpty()) an = false;
        else if (Character.isDigit(low.charAt(0))) an = low.startsWith("8") || low.matches("^1[18](\\D.*)?$"); // an 8, an 11, an 18
        else if (low.matches("^(uni|use|usu|uk|ufo|eu|ewe|one|once).*")) an = false;
        else if (low.matches("^(hour|honest|honou?r|heir).*")) an = true;
        else an = "aeiou".indexOf(low.charAt(0)) >= 0;
        return (an ? "an " : "a ") + n;
    }

    /** For numbers and anything else said as text: "an 8", "a 10". */
    public static String a(Object o) {
        return a(String.valueOf(o));
    }

    public static String A(Object o) {
        return A(String.valueOf(o));
    }

    /** {@link #a} with a capital: "An Umbrella", "A Rose" (to start a sentence). */
    public static String A(String noun) {
        String s = a(noun);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private GirlfriendText() {
    }

    /**
     * Minecraft's font has no emoji (they show as boxes): hearts and smiles become ♥ and ☺, the rest are dropped.
     */
    public static String clean(String s) {
        if (s == null || s.isEmpty()) return s;
        StringBuilder out = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> {
            switch (cp) {
                case 0x2764, 0x1F495, 0x1F496, 0x1F497, 0x1F493, 0x1F49E, 0x1F498, 0x1F49D, 0x1F49C, 0x1F49B, 0x1F49A, 0x1F499, 0x1F90D, 0x1F5A4, 0x1F48B, 0x1F618, 0x1F970, 0x1F60D, 0x1F48C -> out.append('♥');
                case 0x1F60A, 0x1F604, 0x1F601, 0x1F603, 0x1F642, 0x1F917, 0x263A -> out.append('☺');
                case 0x1F327, 0x26C8, 0x2614 -> out.append('☂');
                case 0x2600, 0x1F31E -> out.append('☀');
                case 0x2728, 0x1F31F, 0x2B50 -> out.append('★');
                case 0xFE0F, 0x200D -> {
                }
                default -> {
                    if (cp < 0x10000) out.appendCodePoint(cp);
                }
            }
        });
        return out.toString().replaceAll(" {2,}", " ").strip();
    }

    /** "♥ Luna: message" with a pink heart and name. */
    public static MutableComponent speech(String name, String message) {
        return Component.literal("♥ ").withColor(PINK)
            .append(Component.literal(name).withColor(NAME_COLOR))
            .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(clean(message)).withStyle(ChatFormatting.WHITE));
    }

    /** "♥ Luna picked you a Poppy!" style narration lines. */
    public static MutableComponent action(String name, String rest) {
        return Component.literal("♥ ").withColor(PINK)
            .append(Component.literal(name).withColor(NAME_COLOR))
            .append(Component.literal(" " + clean(rest)).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
    }

    public static MutableComponent info(String message) {
        return Component.literal("♥ ").withColor(PINK).append(Component.literal(clean(message)).withStyle(ChatFormatting.GRAY));
    }

    public static MutableComponent hearts(int value, int max, int slots) {
        int filled = Math.round(slots * (float) value / max);
        MutableComponent out = Component.empty();
        out.append(Component.literal("♥".repeat(Math.max(0, filled))).withColor(PINK));
        out.append(Component.literal("♥".repeat(Math.max(0, slots - filled))).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }
}
