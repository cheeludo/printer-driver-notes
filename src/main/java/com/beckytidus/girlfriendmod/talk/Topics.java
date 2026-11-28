package com.beckytidus.girlfriendmod.talk;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everyday topics from talk/topics_*.txt: a "[topic.<id>]" section, a "@ word|other word" line with what you might say,
 * then her lines. When nothing more specific fits, the topic with the longest matching word answers.
 * Variants: "[topic.<id>.low]" / ".high" (how close you are) win when present.
 */
public final class Topics {
    public static final String[] FILES = {"topics_life", "topics_world", "topics_us", "topics_fun", "topics_feelings", "topics_more"};
    private static Map<String, Pattern> words;

    private Topics() {
    }

    private static synchronized Map<String, Pattern> words() {
        if (words == null) {
            Map<String, List<String>> raw = new LinkedHashMap<>();
            for (String f : FILES) {
                try (InputStream in = Topics.class.getResourceAsStream("/girlfriend-mod-content/talk/" + f + ".txt")) {
                    if (in != null) read(in, raw);
                } catch (Exception ignored) {
                }
            }
            words = compile(raw);
        }
        return words;
    }

    /** For tests: load from files on disk. */
    public static synchronized void loadFrom(java.nio.file.Path dir) throws java.io.IOException {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (String f : FILES) {
            java.nio.file.Path p = dir.resolve(f + ".txt");
            if (java.nio.file.Files.exists(p)) try (InputStream in = java.nio.file.Files.newInputStream(p)) {
                read(in, raw);
            }
        }
        words = compile(raw);
    }

    private static void read(InputStream in, Map<String, List<String>> raw) throws java.io.IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String key = null;
        String line;
        while ((line = r.readLine()) != null) {
            String t = line.strip();
            if (t.startsWith("[") && t.endsWith("]")) {
                key = t.substring(1, t.length() - 1).trim();
                continue;
            }
            if (key != null && t.startsWith("@") && key.startsWith("topic.")) {
                String id = key.substring(6);
                for (String w : t.substring(1).split("\\|")) {
                    String k = w.strip().toLowerCase(Locale.ROOT);
                    if (!k.isEmpty()) raw.computeIfAbsent(id, x -> new ArrayList<>()).add(k);
                }
            }
        }
    }

    private static Map<String, Pattern> compile(Map<String, List<String>> raw) {
        Map<String, Pattern> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : raw.entrySet()) {
            StringBuilder re = new StringBuilder();
            for (String k : e.getValue()) {
                if (!re.isEmpty()) re.append('|');
                // "bake*" matches baking, baked...
                re.append(k.endsWith("*") ? Pattern.quote(k.substring(0, k.length() - 1)) + "[a-z]*" : Pattern.quote(k));
            }
            out.put(e.getKey(), Pattern.compile("(?<![a-z0-9])(?:" + re + ")(?![a-z0-9])"));
        }
        return out;
    }

    /** The topic id whose longest word appears in this (cleaned, lower-case) text, or "". */
    public static String match(String text) {
        String best = "";
        int bestLen = 0;
        for (Map.Entry<String, Pattern> e : words().entrySet()) {
            Matcher m = e.getValue().matcher(text);
            while (m.find()) {
                if (m.group().length() > bestLen) {
                    bestLen = m.group().length();
                    best = e.getKey();
                }
            }
        }
        return best;
    }

    public static int count() {
        return words().size();
    }
}
