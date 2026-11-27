package com.beckytidus.girlfriendmod.talk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What she remembers for conversation: facts you told her (your favorites, your name, things you like or hate),
 * which questions she's asked you, the question she's waiting on, what you two said lately, what she did today,
 * and which lines she's used today (so she doesn't repeat herself). Saved with her.
 */
public final class Mind {
    /** Your answers: "fav_color" -> "blue", "name" -> "Alex", "dream" -> "a castle by the sea"... */
    public final Map<String, String> facts = new LinkedHashMap<>();
    public final Set<String> likes = new LinkedHashSet<>();
    public final Set<String> dislikes = new LinkedHashSet<>();
    /** Question ids she's asked, with the day she asked. */
    public final Map<String, Long> asked = new LinkedHashMap<>();
    /** The question she's waiting on you to answer, and when she asked it (world ticks). */
    public String pending = "";
    public long pendingAt;
    /** What you said lately (lower case), newest last. */
    public final Deque<String> heard = new ArrayDeque<>();
    /** What she said lately, newest last. */
    public final Deque<String> said = new ArrayDeque<>();
    /** Topics touched lately, newest last. */
    public final Deque<String> topics = new ArrayDeque<>();
    /** Her day: what she did, in order ("cook", "farm", "tv"...), and which day that was. */
    public final List<String> herDay = new ArrayList<>();
    public long herDayOf = -1;
    /** Your day as she saw it: "mined" -> 40, "mobs" -> 6, "died" -> 1, "diamonds" -> 3... */
    public final Map<String, Integer> hisDay = new LinkedHashMap<>();
    public long hisDayOf = -1;
    /** Line hash -> day used. */
    public final Map<Integer, Long> used = new HashMap<>();
    /** Day she last had a little want ("stargazing", "flowers"...), and the want. */
    public String want = "";
    public long wantDay = -1;
    /** Last tier and mood she had (for texts while she's not loaded). */
    public int lastTier, lastMood = 60;

    // ---------------------------------------------------------------- bookkeeping

    public void heard(String text) {
        heard.addLast(text);
        while (heard.size() > 12) heard.removeFirst();
    }

    public void said(String text) {
        said.addLast(text);
        while (said.size() > 12) said.removeFirst();
    }

    public void topic(String t) {
        if (t == null || t.isEmpty()) return;
        topics.remove(t);
        topics.addLast(t);
        while (topics.size() > 10) topics.removeFirst();
    }

    /** How many times you said (about) this recently. */
    public int heardCount(String text) {
        int n = 0;
        for (String h : heard) if (h.equals(text)) n++;
        return n;
    }

    public void herDid(long day, String what) {
        if (day != herDayOf) {
            herDay.clear();
            herDayOf = day;
        }
        if (herDay.isEmpty() || !herDay.get(herDay.size() - 1).equals(what)) {
            herDay.add(what);
            while (herDay.size() > 12) herDay.remove(0);
        }
    }

    public void hisDid(long day, String what, int n) {
        if (day != hisDayOf) {
            hisDay.clear();
            hisDayOf = day;
        }
        hisDay.merge(what, n, Integer::sum);
    }

    public int his(long day, String what) {
        return day == hisDayOf ? hisDay.getOrDefault(what, 0) : 0;
    }

    public boolean usedToday(String line, long day) {
        Long d = used.get(line.hashCode());
        return d != null && d == day;
    }

    public void use(String line, long day) {
        used.put(line.hashCode(), day);
        if (used.size() > 1500) used.entrySet().removeIf(e -> e.getValue() < day);
    }

    /** Replies since she last asked you something. */
    public int sinceAsk = 10;

    public void ask(String id, long day, long tick) {
        sinceAsk = 0;
        asked.put(id, day);
        pending = id;
        pendingAt = tick;
    }

    public String pending(long tick) {
        return !pending.isEmpty() && tick - pendingAt < 2400 ? pending : "";
    }

    public void clearPending() {
        pending = "";
    }

    // ---------------------------------------------------------------- saving

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\n", "\\n").replace("\u0001", "").replace("\u0002", "");
    }

    private static String unesc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                b.append(n == 'n' ? '\n' : n);
            } else b.append(c);
        }
        return b.toString();
    }

    /** One line per entry: "kind\u0001key\u0001value". */
    public String save() {
        StringBuilder b = new StringBuilder();
        facts.forEach((k, v) -> line(b, "f", k, v));
        likes.forEach(v -> line(b, "l", v, ""));
        dislikes.forEach(v -> line(b, "d", v, ""));
        asked.forEach((k, v) -> line(b, "a", k, String.valueOf(v)));
        for (String s : herDay) line(b, "h", s, String.valueOf(herDayOf));
        hisDay.forEach((k, v) -> line(b, "y", k, v + "," + hisDayOf));
        line(b, "w", want, String.valueOf(wantDay));
        line(b, "t", String.valueOf(lastTier), String.valueOf(lastMood));
        for (String s : topics) line(b, "o", s, "");
        return b.toString();
    }

    private static void line(StringBuilder b, String kind, String key, String value) {
        b.append(kind).append('\u0001').append(esc(key)).append('\u0001').append(esc(value)).append('\u0002');
    }

    public static Mind load(String data) {
        Mind m = new Mind();
        if (data == null || data.isEmpty()) return m;
        for (String row : data.split("\u0002")) {
            String[] f = row.split("\u0001", -1);
            if (f.length < 3) continue;
            String k = unesc(f[1]), v = unesc(f[2]);
            try {
                switch (f[0]) {
                    case "f" -> m.facts.put(k, v);
                    case "l" -> m.likes.add(k);
                    case "d" -> m.dislikes.add(k);
                    case "a" -> m.asked.put(k, Long.parseLong(v));
                    case "h" -> {
                        m.herDay.add(k);
                        m.herDayOf = Long.parseLong(v);
                    }
                    case "y" -> {
                        String[] p = v.split(",");
                        m.hisDay.put(k, Integer.parseInt(p[0]));
                        m.hisDayOf = Long.parseLong(p[1]);
                    }
                    case "w" -> {
                        m.want = k;
                        m.wantDay = Long.parseLong(v);
                    }
                    case "t" -> {
                        m.lastTier = Integer.parseInt(k);
                        m.lastMood = Integer.parseInt(v);
                    }
                    case "o" -> m.topics.addLast(k);
                    default -> {
                    }
                }
            } catch (RuntimeException ignored) {
            }
        }
        return m;
    }

    /** Minds by girlfriend id, so texting still remembers while she's not loaded. */
    public static final Map<java.util.UUID, Mind> ALL = new HashMap<>();
    /** Owner id -> her ids. */
    private static final Map<java.util.UUID, Set<java.util.UUID>> OWNED = new HashMap<>();

    public static synchronized Mind of(java.util.UUID her) {
        return ALL.computeIfAbsent(her, k -> new Mind());
    }

    /** When she loads: the mind already in memory (newer) wins over the saved one. */
    public static synchronized Mind loaded(java.util.UUID her, String saved) {
        Mind m = ALL.get(her);
        if (m == null) {
            m = load(saved);
            ALL.put(her, m);
        }
        return m;
    }

    public static synchronized void own(java.util.UUID owner, java.util.UUID her) {
        OWNED.computeIfAbsent(owner, k -> new LinkedHashSet<>()).add(her);
    }

    public static synchronized List<Mind> ofOwner(java.util.UUID owner) {
        List<Mind> out = new ArrayList<>();
        for (java.util.UUID id : OWNED.getOrDefault(owner, Set.of())) {
            Mind m = ALL.get(id);
            if (m != null) out.add(m);
        }
        return out;
    }
}
