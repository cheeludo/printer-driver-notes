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
import java.util.regex.Pattern;

/**
 * Everyday topics from talk/topics_*.txt: a "[topic.<id>]" section, a "@ word|other word" line with what you might say,
 * then her lines. When nothing more specific fits, the topic with the longest matching word answers.
 * Variants: "[topic.<id>.low]" / ".high" (how close you are) win when present.
 */
public final class Topics {
    public static final String[] FILES = {"topics_city", "topics_life", "topics_world", "topics_us", "topics_fun", "topics_feelings", "topics_more", "topics_extra2"};
    private static Map<String, List<Word>> words;

    private Topics() {
    }

    private static synchronized Map<String, List<Word>> words() {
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

    /** One word or phrase of a topic: how it's matched, and how strongly (longer exact phrases beat shorter or wildcard ones). */
    private record Word(Pattern pattern, int score) {
    }

    private static Map<String, List<Word>> compile(Map<String, List<String>> raw) {
        Map<String, List<Word>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : raw.entrySet()) {
            List<Word> ws = new ArrayList<>();
            for (String k : e.getValue()) {
                boolean wild = k.endsWith("*");
                String lit = wild ? k.substring(0, k.length() - 1) : k;
                // the same clean-up your message gets ("i'm" -> "i am", "dont" -> "do not"...), so they line up
                String norm = Understand.normalise(lit).replaceAll("[!.?~,]+$", "").trim();
                if (norm.isEmpty()) continue;
                String re = Pattern.quote(norm) + (wild ? "[a-z]*" : "");
                ws.add(new Word(Pattern.compile("(?<![a-z0-9])" + re + "(?![a-z0-9])"), norm.length() * 2 + (wild ? 0 : 1)));
            }
            out.put(e.getKey(), ws);
        }
        return out;
    }

    /** The topic id whose strongest word or phrase appears in this (cleaned, lower-case) text, or "". */
    public static String match(String text) {
        String best = "";
        int bestScore = 0;
        for (Map.Entry<String, List<Word>> e : words().entrySet()) {
            for (Word w : e.getValue()) {
                if (w.score() > bestScore && w.pattern().matcher(text).find()) {
                    bestScore = w.score();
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
