package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The travel menu (K): one click to go home, downtown, up to the penthouse, to the casino or the airport (she comes with
 * you), or to call your car or jet over. Places you don't have yet show a "build" button instead.
 */
@Environment(EnvType.CLIENT)
public class TravelScreen extends Screen {
    public static String data = "";
    private final Screen parent;
    private String shown = "\u0000";
    private int left, top;
    private static final int W = 260, ROW = 24;
    /** The footer's width without Back: Map, Properties, World Tour, the gap, Close, and the margins. */
    static final int FOOTER_W = 10 + 66 + 90 + 90 + 10 + 48 + 46 + 10;
    /** Which page of places (when there are more than four columns' worth), kept while the menu is open. */
    private int page;
    private int pages = 1;
    /** For tests: how many pages the last layout needed. */
    public static int lastPages = 1;
    /** For tests: how many places the last layout put on its page, and how wide its columns were. */
    public static int lastShown, lastColW;
    /** For tests: turn the page. */
    public void turnPage(int by) {
        page = Math.max(0, Math.min(pages - 1, page + by));
        rebuildWidgets();
    }

    public TravelScreen(Screen parent) {
        super(Component.literal("Travel"));
        this.parent = parent;
        data = "";
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand("girlfriend travel screen");
    }

    private String[] rows() {
        return data.isEmpty() ? new String[0] : data.split("\n");
    }

    private int cols = 1, colW = 240, perCol = 1, panelW = W;
    private boolean compact;
    private final java.util.List<Object[]> notes = new java.util.ArrayList<>(); // x, y, text, colour

    /** Row spacing, and the space above and below the rows (tighter when there are lots of places). */
    private int rowH() {
        return compact ? 21 : ROW;
    }

    private int head() {
        return compact ? 26 : 30;
    }

    /** For tests: how many places had no room on the screen the last time it was laid out (should be none). */
    public static int lastHidden;

    private int panelH() {
        return compact ? 26 + Math.max(1, perCol) * rowH() + 32 : 40 + Math.max(1, perCol) * ROW + 30;
    }

    @Override
    protected void init() {
        shown = data;
        notes.clear();
        lastHidden = 0;
        pages = 1;
        String[] everything = rows();
        String[] all = everything;
        // one column if it fits on the screen, otherwise two side by side
        cols = 1;
        perCol = Math.max(1, all.length);
        colW = 258; // (wide enough for the footer buttons too)
        compact = false;
        if (40 + perCol * ROW + 30 > height - 8 && all.length > 1) {
            cols = 2;
            perCol = (all.length + 1) / 2;
            colW = Math.min(240, (width - 34) / 2);
        }
        if (40 + perCol * ROW + 30 > height - 8 && all.length > 2) {
            // three narrower columns: no notes beside the buttons (they're in the tooltips), unbuilt places build from the button itself
            cols = 3;
            perCol = (all.length + 2) / 3;
            colW = Math.min(170, (width - 44) / 3);
            compact = true;
            if (panelH() > height - 8) {
                // still too tall (the map keeps growing): pages of three readable columns, as many rows as fit
                int fit = Math.max(1, (height - 8 - 26 - 32) / rowH());
                int perPage = 3 * fit;
                pages = (everything.length + perPage - 1) / perPage;
                page = Math.min(page, pages - 1);
                all = java.util.Arrays.copyOfRange(everything, page * perPage, Math.min(everything.length, (page + 1) * perPage));
                perCol = fit;
            }
        }
        lastPages = pages;
        lastShown = all.length;
        lastColW = colW;
        panelW = cols * colW + (cols - 1) * 10 + 20;
        panelW = Math.max(panelW, FOOTER_W + (parent != null ? 54 : 0)); // (the footer buttons always fit, never overlap)
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH()) / 2);
        for (int i = 0; i < all.length; i++) {
            String[] f = all[i].split("\\|", -1);
            if (f.length < 4) continue;
            int cx = left + 10 + (i / perCol) * (colW + 10), y = top + head() + (i % perCol) * rowH();
            // (a button off the screen's edge would draw its label into a clip of no size at all, and the game crashes)
            if (y + 20 > height - 2 || cx + 10 > width - 2) {
                lastHidden++;
                continue;
            }
            int mainW = compact ? colW - 24 : colW - 80, sideX = cx + mainW + 4;
            String cmd = f[0], label = f[1], note = f[3];
            boolean ready = f[2].equals("1");
            boolean vehicle = cmd.equals("car") || cmd.equals("jet");
            boolean activity = cmd.equals("date") || cmd.equals("job");
            boolean buildHere = compact && !ready && !cmd.isEmpty() && !vehicle && !activity;
            Button go = Button.builder(Component.literal(buildHere ? "+ " + label.replaceAll("^[^A-Za-z]+", "") : label), b -> run(cmd)).bounds(cx, y, mainW, 20).build();
            go.active = (ready || buildHere) && !cmd.isEmpty();
            if (compact) go.setTooltip(Tooltip.create(Component.literal(buildHere ? "Build it (" + note + ")" : activity ? note
                : ready ? (vehicle ? "Call it over · " : "Go there (she comes too) · ") + note : note)));
            else go.setTooltip(Tooltip.create(Component.literal(activity ? (cmd.equals("date") ? "She picks a place for the time of day and pins it on your map" : "Deliver packages round the city against the clock, for emeralds")
                : ready ? (vehicle ? "Call it over" : "Go there (she comes too)") : note)));
            addRenderableWidget(go);
            int noteX = sideX;
            if (f.length > 4 && f[4].equals("1")) {
                Button pin = Button.builder(Component.literal("📍"), b -> {
                    minecraft.player.connection.sendCommand("girlfriend gps " + cmd);
                    minecraft.gui.setScreen(null);
                }).bounds(sideX, y, 20, 20).build();
                pin.setTooltip(Tooltip.create(Component.literal("Mark it on your GPS instead (drive there yourself, or let her drive)")));
                addRenderableWidget(pin);
                noteX = sideX + 24;
            }
            if (compact) {
                // (no notes or build buttons in three columns)
            } else if (!ready && !cmd.isEmpty() && !vehicle && !activity) {
                String build = cmd.equals("sethome") ? "Set home" : "Build";
                Button b2 = Button.builder(Component.literal(build), b -> run(cmd)).bounds(sideX, y, 76, 20).build();
                b2.setTooltip(Tooltip.create(Component.literal(note)));
                addRenderableWidget(b2);
            } else {
                notes.add(new Object[]{noteX, y + 6, note, ready ? 0xFFEDE3F0 : 0xFF8A7F90, cx + colW - noteX});
            }
        }
        // the footer, left to right: Back (from her menu), Map, Properties ... Close on the right
        int fy = top + panelH() - 26, fx = left + 10;
        if (parent != null) {
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(fx, fy, 50, 18).build());
            fx += 54;
        }
        Button map = Button.builder(Component.literal("🗺 Map"), b -> minecraft.gui.setScreen(new CityMapScreen(this))).bounds(fx, fy, 62, 18).build();
        map.setTooltip(Tooltip.create(Component.literal("The city from above (M): click anywhere to drop a GPS pin")));
        addRenderableWidget(map);
        fx += 66;
        Button props = Button.builder(Component.literal("🏢 Properties"), b -> run("properties")).bounds(fx, fy, 86, 18).build();
        props.setTooltip(Tooltip.create(Component.literal("Buy the city's businesses with emeralds: each pays you every morning")));
        addRenderableWidget(props);
        fx += 90;
        Button tour = Button.builder(Component.literal("🌍 World Tour"), b -> minecraft.gui.setScreen(new WorldTourScreen(this))).bounds(fx, fy, 86, 18).build();
        tour.setTooltip(Tooltip.create(Component.literal("Mini Paris, Mini Hollywood, Mini London and more: huge landmarks and photo spots for the two of you")));
        addRenderableWidget(tour);
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(left + panelW - 56, fy, 46, 18).build());
        if (pages > 1) {
            Button prev = Button.builder(Component.literal("◀"), b -> {
                page = Math.max(0, page - 1);
                rebuildWidgets();
            }).bounds(left + panelW - 104, fy, 22, 18).build();
            Button next = Button.builder(Component.literal("▶"), b -> {
                page = Math.min(pages - 1, page + 1);
                rebuildWidgets();
            }).bounds(left + panelW - 80, fy, 22, 18).build();
            prev.active = page > 0;
            next.active = page < pages - 1;
            prev.setTooltip(Tooltip.create(Component.literal("Page " + page + " of " + pages)));
            next.setTooltip(Tooltip.create(Component.literal("Page " + (page + 2) + " of " + pages)));
            addRenderableWidget(prev);
            addRenderableWidget(next);
        }
    }

    private void run(String cmd) {
        if (minecraft.player == null || cmd.isEmpty()) return;
        minecraft.player.connection.sendCommand("girlfriend " + cmd);
        minecraft.gui.setScreen(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (!shown.equals(data)) rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + panelW + 1, top + panelH() + 1, 0xFFFF7EB6);
        graphics.fill(left, top, left + panelW, top + panelH(), 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "✈ Where to?", left + 10, top + 9, 0xFFFF7EB6, true);
        if (pages > 1) graphics.text(font, (page + 1) + " / " + pages, left + 16 + font.width("✈ Where to?"), top + 9, 0xFFA99BB0, false);
        String hint = "She comes with you · 📍 marks it on your GPS";
        if (font.width(hint) > panelW - 100) hint = "She comes with you";
        graphics.text(font, hint, left + panelW - 10 - font.width(hint), top + 10, 0xFFA99BB0, false);
        if (rows().length == 0) {
            graphics.text(font, "...", left + 10, top + 34, 0xFFA99BB0, false);
            return;
        }
        for (Object[] n : notes) {
            String t = (String) n[2];
            int max = (int) n[4];
            while (t.length() > 3 && font.width(t) > max) t = t.substring(0, t.length() - 2) + "…";
            graphics.text(font, t, (int) n[0], (int) n[1], (int) n[3], false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
