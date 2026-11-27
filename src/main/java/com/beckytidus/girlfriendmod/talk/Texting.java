package com.beckytidus.girlfriendmod.talk;

import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns a spoken line into a text: *actions* become emoji, sometimes all lower case, an emoji at the end. */
public final class Texting {
    private static final Pattern ACTION = Pattern.compile("\\*([^*]{1,80})\\*");
    private static final String[][] EMOJI = {
        {"kiss|smooch|peck|mwah", "😘"}, {"hug|squeeze|cuddle|snuggle|holds you|wraps", "🤗"}, {"blush|hides (her )?face|flustered", "😳"},
        {"giggle|laugh|snicker", "🤭"}, {"pout|sulk|whine", "🥺"}, {"wink", "😉"}, {"cry|sniff|tear", "😢"}, {"yawn|sleep|snore", "😴"},
        {"heart|love", "💕"}, {"smile|grin|beam", "😊"}, {"sigh", "😮‍💨"}, {"gasp", "😱"}, {"dance|spin|twirl", "💃"}, {"eat|munch|nom", "😋"},
        {"glare|huff|stomp|cross(es)? her arms", "😤"}, {"bounce|jump|squeal|cheer", "🥳"}, {"think|tap|hmm", "🤔"}, {"shrug", "🤷‍♀️"},
    };
    private static final String[] SWEET = {"💕", "🥺", "😊", "♥", "✨", "🙈", "💗", "😘", ""};

    private Texting() {
    }

    public static String style(String line, Random r) {
        Matcher m = ACTION.matcher(line);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String act = m.group(1).toLowerCase(Locale.ROOT);
            String e = "";
            for (String[] em : EMOJI) {
                if (Pattern.compile("\\b(" + em[0] + ")").matcher(act).find()) {
                    e = em[1];
                    break;
                }
            }
            m.appendReplacement(b, Matcher.quoteReplacement(e));
        }
        m.appendTail(b);
        String s = b.toString().replaceAll("\\s{2,}", " ").replaceAll(" ([,.!?~])", "$1").trim();
        if (s.isEmpty()) return s;
        if (r.nextInt(4) == 0) s = s.toLowerCase(Locale.ROOT).replace(" i ", " I ").replaceAll("^i ", "I ");
        boolean hasEmoji = s.codePoints().anyMatch(c -> c > 0x2600);
        if (!hasEmoji && r.nextInt(3) != 0) s = s + " " + SWEET[r.nextInt(SWEET.length)];
        return s.trim();
    }
}
