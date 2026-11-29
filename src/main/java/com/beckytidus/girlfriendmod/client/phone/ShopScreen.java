package com.beckytidus.girlfriendmod.client.phone;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A shop's catalogue: what's on sale, the price in emeralds, and a "for her" switch (she gets it straight away: wears
 * it, keeps it, or squeals about it). The same screen lists every store when opened from the phone's Shop app.
 * The server sends the list (so prices and stock always match what it will sell).
 */
@Environment(EnvType.CLIENT)
public class ShopScreen extends Screen {
    private static final int W = 300, H = 236, ROW = 22, ROWS = 7, TEXT = 0xFFF3E8F5, MUTED = 0xFFB0A8B8, BG = 0xFF17151C;
    /** The last list the server sent. */
    public static String data = "";
    private static boolean forHer;
    private final Screen parent;
    private String shown = "\u0000";
    private int left, top, scroll;
    private String id = "*", name = "", blurb = "";
    private int colour = 0xFFFFFFFF, emeralds;
    private boolean online;
    private final List<String[]> rows = new ArrayList<>();

    public ShopScreen(Screen parent) {
        super(Component.literal("Shop"));
        this.parent = parent;
    }

    /** Opens the screen (the list follows from the server). */
    public static void open(Screen parent, String store, boolean online) {
        data = "";
        Minecraft.getInstance().gui.setScreen(new ShopScreen(parent));
    }

    /** A list arrived: show it (open the screen if it isn't). */
    public static void accept(String d) {
        data = d;
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.gui.screen() instanceof ShopScreen)) mc.gui.setScreen(new ShopScreen(null));
    }

    private void parse() {
        rows.clear();
        String[] lines = data.split("\n");
        if (lines.length == 0 || data.isEmpty()) return;
        String[] h = lines[0].split("\t", -1);
        if (h.length >= 6) {
            if (!h[0].equals(id)) scroll = 0;
            id = h[0];
            name = h[1];
            blurb = h[2];
            try {
                colour = 0xFF000000 | Integer.parseUnsignedInt(h[3], 16);
                emeralds = Integer.parseInt(h[4]);
            } catch (NumberFormatException ignored) {
            }
            online = h[5].equals("1");
        }
        for (int i = 1; i < lines.length; i++) {
            String[] r = lines[i].split("\t", -1);
            if (r.length >= 5) rows.add(r);
        }
    }

    @Override
    protected void init() {
        shown = data;
        parse();
        left = (width - W) / 2;
        top = (height - H) / 2;
        boolean directory = id.equals("*");
        int max = Math.max(0, rows.size() - ROWS);
        scroll = Math.max(0, Math.min(scroll, max));
        for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
            String[] r = rows.get(scroll + i);
            int y = top + 50 + i * ROW;
            if (directory) {
                String storeId = r[0].substring(6);
                addRenderableWidget(Button.builder(Component.literal("Open"), b -> {
                    if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend shop open " + storeId);
                }).bounds(left + W - 62, y + 1, 52, 18).build());
            } else {
                int price = Integer.parseInt(r[2]);
                boolean her = forHer && r[4].equals("1");
                boolean afford = emeralds < 0 || emeralds >= price;
                Button buy = Button.builder(Component.literal((emeralds < 0 ? "Get" : price + " ◆") + (her ? " ♥" : "")), b -> {
                    if (minecraft.player != null)
                        minecraft.player.connection.sendCommand("girlfriend shop buy " + id + " " + (her ? "her" : "me") + " " + (online ? "online" : "here") + " " + r[0]);
                }).bounds(left + W - 62, y + 1, 52, 18).build();
                buy.active = afford;
                buy.setTooltip(Tooltip.create(Component.literal(afford ? (her ? "Buy it for her" : "Buy it for yourself") : "Not enough emeralds")));
                addRenderableWidget(buy);
            }
        }
        if (!directory) {
            addRenderableWidget(Button.builder(Component.literal(forHer ? "For: her ♥" : "For: me"), b -> {
                forHer = !forHer;
                rebuild();
            }).bounds(left + 10, top + H - 26, 80, 18).build());
            addRenderableWidget(Button.builder(Component.literal("All shops"), b -> {
                if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend shop");
            }).bounds(left + 96, top + H - 26, 70, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(left + W - 62, top + H - 26, 52, 18).build());
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    @Override
    public void tick() {
        if (!data.equals(shown)) rebuild();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int max = Math.max(0, rows.size() - ROWS);
        int was = scroll;
        scroll = Math.max(0, Math.min(max, scroll + (dy > 0 ? -1 : 1)));
        if (scroll != was) rebuild();
        return true;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 2, top - 2, left + W + 2, top + H + 2, colour);
        graphics.fill(left, top, left + W, top + H, BG);
        graphics.fill(left, top, left + W, top + 40, 0xFF221F2A);
        graphics.fill(left, top + 40, left + W, top + 41, colour);
        // the striped rows (under the buttons)
        for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
            int y = top + 50 + i * ROW;
            if ((i & 1) == 0) graphics.fill(left + 6, y, left + W - 6, y + ROW - 2, 0xFF1F1C26);
        }
        graphics.fill(left, top + H - 32, left + W, top + H - 31, 0xFF2C2834);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        if (data.isEmpty()) {
            graphics.centeredText(font, "Loading…", left + W / 2, top + H / 2, MUTED);
            return;
        }
        graphics.text(font, name, left + 10, top + 8, colour, true);
        String delivered = !id.equals("*") && online ? "delivered +2 ◆" : "";
        graphics.text(font, font.plainSubstrByWidth(blurb, W - 26 - font.width(delivered)), left + 10, top + 24, MUTED, false);
        if (!delivered.isEmpty()) graphics.text(font, delivered, left + W - 10 - font.width(delivered), top + 24, MUTED, false);
        String em = emeralds < 0 ? "Creative" : emeralds + " ◆";
        graphics.text(font, em, left + W - 10 - font.width(em), top + 8, 0xFF7EE8A0, true);
        boolean directory = id.equals("*");
        for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
            String[] r = rows.get(scroll + i);
            int y = top + 50 + i * ROW;
            if (directory) {
                com.beckytidus.girlfriendmod.shop.Shop.Store s = com.beckytidus.girlfriendmod.shop.Shop.store(r[0].substring(6));
                int c = s == null ? TEXT : s.colour();
                graphics.fill(left + 10, y + 4, left + 14, y + ROW - 6, c);
                graphics.text(font, r[1], left + 20, y + 2, TEXT, false);
                graphics.text(font, font.plainSubstrByWidth(r[3], W - 100), left + 20, y + 11, MUTED, false);
            } else {
                graphics.text(font, font.plainSubstrByWidth(r[1], W - 90), left + 10, y + 2, TEXT, false);
                if (!r[3].isEmpty()) graphics.text(font, r[3], left + 10, y + 11, MUTED, false);
            }
        }
        if (rows.size() > ROWS) {
            // where you are in the list, between the buttons along the bottom
            String pg = (scroll + 1) + "–" + Math.min(rows.size(), scroll + ROWS) + " of " + rows.size();
            int px = directory ? left + 10 : left + 172;
            graphics.text(font, pg, px, top + H - 21, MUTED, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
