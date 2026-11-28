package com.beckytidus.girlfriendmod.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Our memories as a timeline: her diary, newest first, one day per heading, with a little icon for each moment.
 * The big moments (first kiss, first date, moving in, trips...) are pink with a star; "Big moments" hides the rest.
 */
@Environment(EnvType.CLIENT)
public class TimelineScreen extends Screen {
    private static final int W = 320, PINK = 0xFFFF7EB6, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A8B8, BG = 0xF0281C26, LINE = 0xFF5A4058;

    /** One diary line: its day, its words, and whether it's one of the big moments. */
    public record Entry(String day, String text, boolean big) {
    }

    private final List<Entry> all;
    private final String name;
    private boolean bigOnly;
    private int scroll;
    private int left, top, h;
    /** Laid out rows: a day heading (icon null) or an entry's wrapped lines. */
    private final List<Row> rows = new ArrayList<>();

    private record Row(String icon, String line, int color, boolean heading, boolean first) {
    }

    public TimelineScreen(String name, List<Entry> entries) {
        super(Component.literal("Memories"));
        this.name = name;
        this.all = entries;
    }

    /** "1|day: text" or "0|day: text" lines, as the server sends them. */
    public static List<Entry> parse(String packed) {
        List<Entry> out = new ArrayList<>();
        for (String s : packed.split("\u0001")) {
            if (s.length() < 3) continue;
            boolean big = s.charAt(0) == '1';
            String rest = s.substring(2);
            int c = rest.indexOf(": ");
            out.add(c > 0 ? new Entry(rest.substring(0, c), rest.substring(c + 2), big) : new Entry("", rest, big));
        }
        return out;
    }

    @Override
    protected void init() {
        h = Math.min(height - 40, 280);
        left = (width - W) / 2;
        top = (height - h) / 2;
        addRenderableWidget(Button.builder(Component.literal(bigOnly ? "Show everything" : "Big moments only"), b -> {
            bigOnly = !bigOnly;
            scroll = 0;
            rebuildWidgets();
        }).bounds(left + 8, top + h - 24, 110, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W - 68, top + h - 24, 60, 18).build());
        layout();
    }

    private void layout() {
        rows.clear();
        String lastDay = null;
        for (int i = all.size() - 1; i >= 0; i--) {
            Entry e = all.get(i);
            if (bigOnly && !e.big()) continue;
            if (!e.day().equals(lastDay)) {
                rows.add(new Row(null, e.day().isEmpty() ? "Some day" : e.day(), PINK, true, true));
                lastDay = e.day();
            }
            List<String> lines = wrap(e.text(), W - 52);
            for (int l = 0; l < lines.size(); l++)
                rows.add(new Row(l == 0 ? icon(e) : "", lines.get(l), e.big() ? 0xFFFFB8D8 : TEXT, false, l == 0));
        }
    }

    private List<String> wrap(String text, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (font.width(next) > max && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else line = new StringBuilder(next);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    /** A little picture for the kind of moment. */
    static String icon(Entry e) {
        String t = e.text().toLowerCase(java.util.Locale.ROOT);
        if (e.big() && (t.contains("first kiss") || t.contains("proposed") || t.contains("married"))) return "★";
        if (t.contains("kiss")) return "♥";
        if (t.contains("date") || t.contains("dinner") || t.contains("restaurant")) return "✿";
        if (t.contains("nether") || t.contains("the end") || t.contains("trip") || t.contains("beach") || t.contains("hot spring")) return "✈";
        if (t.contains("christmas") || t.contains("halloween") || t.contains("birthday") || t.contains("valentine") || t.contains("anniversary")) return "✦";
        if (t.contains("dream") || t.contains("sleep") || t.contains("bed")) return "☾";
        if (t.contains("cook") || t.contains("pancake") || t.contains("baked") || t.contains("breakfast")) return "☕";
        if (t.contains("music") || t.contains("danc") || t.contains("sang") || t.contains("song")) return "♫";
        if (t.contains("fight") || t.contains("zombie") || t.contains("creeper") || t.contains("hurt")) return "⚔";
        if (t.contains("rain") || t.contains("snow") || t.contains("storm")) return "☂";
        if (t.contains("home") || t.contains("house") || t.contains("moved")) return "⌂";
        if (t.contains("hug") || t.contains("cuddle")) return "❤";
        return e.big() ? "★" : "•";
    }

    private int visibleRows() {
        return (h - 58) / 11;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.max(0, Math.min(Math.max(0, rows.size() - visibleRows()), scroll + (dy > 0 ? -3 : 3)));
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(left, top, left + W, top + h, BG);
        graphics.outline(left, top, W, h, PINK);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ Our memories", left + 10, top + 9, PINK, true);
        long bigCount = all.stream().filter(Entry::big).count();
        String count = all.size() + " moments · " + bigCount + " big";
        graphics.text(font, count, left + W - 10 - font.width(count), top + 9, MUTED, false);
        if (rows.isEmpty()) {
            graphics.text(font, bigOnly ? "No big moments yet. Your first date is a good start." : "Nothing yet. Spend some time with " + name + ".", left + 12, top + 34, MUTED, false);
            return;
        }
        int y = top + 26, n = visibleRows();
        int lineX = left + 20;
        graphics.fill(lineX, y, lineX + 1, y + n * 11, LINE);
        for (int i = scroll; i < Math.min(rows.size(), scroll + n); i++) {
            Row r = rows.get(i);
            if (r.heading()) {
                graphics.fill(lineX - 3, y + 2, lineX + 4, y + 9, PINK);
                graphics.text(font, r.line(), left + 30, y + 1, PINK, false);
            } else {
                if (r.first() && !r.icon().isEmpty()) graphics.text(font, r.icon(), lineX + 10 - font.width(r.icon()) / 2 + 4, y + 1, r.color(), false);
                graphics.text(font, r.line(), left + 40, y + 1, r.color(), false);
            }
            y += 11;
        }
        if (rows.size() > n) {
            int barH = Math.max(12, n * 11 * n / rows.size());
            int barY = top + 26 + (n * 11 - barH) * scroll / Math.max(1, rows.size() - n);
            graphics.fill(left + W - 6, barY, left + W - 3, barY + barH, 0x99FF7EB6);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Test hook: entries, big ones, laid-out rows. */
    public String testState() {
        return all.size() + "/" + all.stream().filter(Entry::big).count() + "/" + rows.size();
    }

    public void testBigOnly(boolean on) {
        bigOnly = on;
        scroll = 0;
        rebuildWidgets();
    }
}
