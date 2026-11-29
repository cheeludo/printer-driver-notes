package com.beckytidus.girlfriendmod.talk;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Her lines, from girlfriend-mod-content/talk/*.txt: "[key]" starts a section, every other non-empty line is one
 * line she can say (# starts a comment). Keys look like "act.greeting", "her.day", "q.fav_color", "obs.mining".
 */
public final class Bank {
    private static Map<String, List<String>> lines;
    public static final String[] FILES = {"replies", "her", "questions", "observe", "inner", "texting", "extra", "his", "more",
        "topics_life", "topics_city", "topics_world", "topics_us", "topics_fun", "topics_feelings", "topics_more", "topics_extra1", "topics_extra2", "daily", "musings", "more_world"};

    private Bank() {
    }

    public static synchronized Map<String, List<String>> all() {
        if (lines == null) {
            Map<String, List<String>> m = new HashMap<>();
            for (String f : FILES) {
                try (InputStream in = Bank.class.getResourceAsStream("/girlfriend-mod-content/talk/" + f + ".txt")) {
                    if (in != null) read(in, m);
                } catch (Exception ignored) {
                }
            }
            lines = m;
        }
        return lines;
    }

    /** For tests: load from files on disk. */
    public static synchronized void loadFrom(java.nio.file.Path dir) throws java.io.IOException {
        Map<String, List<String>> m = new HashMap<>();
        for (String f : FILES) {
            java.nio.file.Path p = dir.resolve(f + ".txt");
            if (java.nio.file.Files.exists(p)) try (InputStream in = java.nio.file.Files.newInputStream(p)) {
                read(in, m);
            }
        }
        lines = m;
    }

    private static void read(InputStream in, Map<String, List<String>> m) throws java.io.IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String key = null;
        String line;
        while ((line = r.readLine()) != null) {
            String t = line.strip();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("@")) continue;
            if (t.startsWith("[") && t.endsWith("]")) {
                key = t.substring(1, t.length() - 1).trim();
                continue;
            }
            if (key != null) m.computeIfAbsent(key, k -> new ArrayList<>()).add(t);
        }
    }

    public static List<String> get(String key) {
        return all().getOrDefault(key, Collections.emptyList());
    }

    public static boolean has(String key) {
        return !get(key).isEmpty();
    }

    /** Keys that start with this prefix. */
    public static List<String> keys(String prefix) {
        List<String> out = new ArrayList<>();
        for (String k : all().keySet()) if (k.startsWith(prefix)) out.add(k);
        Collections.sort(out);
        return out;
    }

    public static int size() {
        int n = 0;
        for (List<String> l : all().values()) n += l.size();
        return n;
    }
}
