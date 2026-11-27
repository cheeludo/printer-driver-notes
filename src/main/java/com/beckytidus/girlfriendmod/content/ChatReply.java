package com.beckytidus.girlfriendmod.content;

import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A chat topic from replies/*.json: when your message contains one of the keywords, she answers with one of the lines. */
public final class ChatReply {
    public final String id;
    public final List<String> keywords;
    public final List<String> lines;
    private final Pattern pattern;

    private ChatReply(String id, JsonObject j) {
        this.id = id;
        this.keywords = InteractionDef.strings(j, "keywords");
        this.lines = InteractionDef.strings(j, "lines");
        if (keywords.isEmpty() || lines.isEmpty()) throw new IllegalArgumentException("needs \"keywords\" and \"lines\"");
        StringBuilder regex = new StringBuilder();
        for (String k : keywords) {
            if (k.isBlank()) continue;
            if (!regex.isEmpty()) regex.append('|');
            regex.append(Pattern.quote(k.strip().toLowerCase(Locale.ROOT)));
        }
        this.pattern = Pattern.compile("(?<![a-z0-9])(?:" + regex + ")(?![a-z0-9])");
    }

    public static ChatReply parse(String id, JsonObject json) {
        return new ChatReply(id, json);
    }

    /** Length of the longest keyword found in the (lower-case) message, or 0. */
    public int matchLength(String lowerMessage) {
        Matcher m = pattern.matcher(lowerMessage);
        int best = 0;
        while (m.find()) best = Math.max(best, m.group().length());
        return best;
    }
}
