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

    /**
     * Her diary talks about you ("I think I'm falling for him", "He made me soup"); said to your face it's about you:
     * "I think I'm falling for you", "You made me soup". he/him/his/himself and he's/he is/he was/he has/he does and a
     * present-tense verb after "he" ("he knows" -> "you know").
     */
    public static String toYou(String text) {
        if (text == null || text.isEmpty()) return text;
        String t = text;
        String[][] fixed = {{"he's", "you're"}, {"he is", "you are"}, {"he was", "you were"}, {"he has", "you have"}, {"he does", "you do"},
            {"he doesn't", "you don't"}, {"he isn't", "you aren't"}, {"he wasn't", "you weren't"}, {"he goes", "you go"}, {"he'll", "you'll"},
            {"he'd", "you'd"}};
        for (String[] f : fixed) t = swap(t, "\\b" + f[0].replace(" ", "\\s+") + "\\b", f[1]);
        // he + a verb in the present: "he knows" -> "you know", "he tries" -> "you try", "he watches" -> "you watch"
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "\\b([Hh])e\\s+((?:always|never|just|really|still|also|sometimes|usually|often|even|totally)\\s+)?([a-z]+?)(ies|ches|shes|sses|xes|s)\\b").matcher(t);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String adverb = m.group(2) == null ? "" : m.group(2);
            String stem = m.group(3), end = m.group(4);
            String verb = switch (end) {
                case "ies" -> stem + "y";
                case "ches", "shes", "sses", "xes" -> stem + end.substring(0, end.length() - 2);
                default -> stem;
            };
            boolean keep = (stem + end).matches("(always|also|just|thus|perhaps|this|his|its|plus|us|yes|was|is|has|does|goes)");
            String rep = keep ? m.group() : (m.group(1).equals("H") ? "You " : "you ") + adverb + verb;
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(rep));
        }
        m.appendTail(out);
        t = out.toString();
        t = swap(t, "\\bhimself\\b", "yourself");
        t = swap(t, "\\bhim\\b", "you");
        t = swap(t, "\\bhis\\b", "your");
        t = swap(t, "\\bhe\\b", "you");
        return t;
    }

    /** Replace (any case) and keep a capital first letter where the original had one. */
    private static String swap(String t, String regex, String with) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(t);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String found = m.group();
            String rep = Character.isUpperCase(found.charAt(0)) ? Character.toUpperCase(with.charAt(0)) + with.substring(1) : with;
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(rep));
        }
        m.appendTail(out);
        return out.toString();
    }

    /**
     * What's left to say once her actions are played as emotes. If the words go on from the action ("*sings your name in
     * a silly little tune* ...that's the whole song", "*wiggles her ears* They're real"), the first action stays in the
     * line, or the words make no sense (or the wrong sense) on their own.
     */
    public static String spoken(String message, String withoutActions) {
        String rest = withoutActions.replaceAll("\\s{2,}", " ").replaceAll("\\s+([,.!?~])", "$1").strip();
        java.util.regex.Matcher first = java.util.regex.Pattern.compile("\\*([^*]{1,80})\\*").matcher(message);
        boolean leadsWithAction = first.find() && message.substring(0, first.start()).isBlank();
        boolean leans = rest.startsWith("...") || rest.startsWith("\u2026") || (!rest.isEmpty() && Character.isLowerCase(rest.charAt(0)));
        if (leadsWithAction && leans && !rest.isEmpty()) return (first.group().strip() + " " + rest).strip();
        rest = rest.replaceAll("^[\\s.,]+", "").strip();
        // (a line that went on from an action in the middle: "...that was our first kiss" starts with a capital)
        return rest.isEmpty() ? rest : Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
    }

    /** "where are we", "where am I", "what is this place" (and a word before it: "babe, where are we?"); not "where are we going". */
    public static final java.util.regex.Pattern WHERE_ARE_WE = java.util.regex.Pattern.compile(
        "(?i)^\\W*(\\w+,? )?(where (are|r) (we|u and me|you and me)( right now| now| even| exactly)?|where am i|where is this|what place is this|what is this place)\\W*$");

    /** "take a selfie", "let's take a picture together", "selfie!" (a request for one of you two, not talk about photos). */
    public static final java.util.regex.Pattern SELFIE = java.util.regex.Pattern.compile(
        "(?i)^\\W*(\\w+,? )?((can we |let'?s |lets |wanna |want to |will you |could you |please )?(take|snap|do|get) (a |another |one more |us a )?(selfie|picture of us|photo of us|pic of us|picture together|photo together|pic together)( together| with me| of us)?( please| pls)?|selfie( time)?)\\W*$");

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
