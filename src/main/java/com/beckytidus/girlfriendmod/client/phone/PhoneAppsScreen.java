package com.beckytidus.girlfriendmod.client.phone;

import com.beckytidus.girlfriendmod.shop.Shop;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/**
 * The phone's home screen of apps: Shop (every store, delivered), Themes (your phone's colours), Bank (your emeralds
 * and what your businesses pay), Map, Travel, and Sports (scores and lap times). Each app opens in the same phone frame.
 */
@Environment(EnvType.CLIENT)
public class PhoneAppsScreen extends Screen {
    private static final int W = 176, H = 250, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    private final Screen parent;
    private int left, top;
    /** Which app is open inside the frame (themes and bank draw here; the others open their own screens). */
    private String app = "";

    public PhoneAppsScreen(Screen parent) {
        super(Component.literal("Apps"));
        this.parent = parent;
    }

    /** Opens straight into one app (the Themes or Bank page). */
    public PhoneAppsScreen(Screen parent, String app) {
        this(parent);
        this.app = app;
    }

    static final String[][] APPS = {{"Shop", "🛍"}, {"Themes", "🎨"}, {"Bank", "💰"}, {"Map", "🗺"}, {"Travel", "✈"}, {"Sports", "🏟"}};

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int accent = PhoneData.accent();
        if (app.isEmpty()) {
            int bw = 74, bh = 40;
            for (int i = 0; i < APPS.length; i++) {
                String[] a = APPS[i];
                int x = left + 10 + (i % 2) * (bw + 8), y = top + 34 + (i / 2) * (bh + 10);
                addRenderableWidget(Button.builder(Component.literal(a[1] + " " + a[0]), b -> openApp(a[0])).bounds(x, y, bw, bh).build());
            }
        } else if (app.equals("Themes")) {
            int y = top + 34;
            for (String[] t : Shop.THEMES) {
                boolean owned = PhoneData.ownsTheme(t[0]);
                boolean on = PhoneData.theme().equals(t[0]);
                String label = (on ? "● " : "") + t[0] + (owned ? "" : "  · buy 5");
                addRenderableWidget(Button.builder(Component.literal(label), b -> {
                    if (PhoneData.ownsTheme(t[0])) {
                        PhoneData.setTheme(t[0]);
                        rebuild();
                    } else if (minecraft.player != null) {
                        minecraft.player.connection.sendCommand("girlfriend shop buy phones me online theme:" + t[0]);
                    }
                }).bounds(left + 30, y, W - 40, 18).build());
                y += 21;
            }
        } else if (app.equals("Bank")) {
            addRenderableWidget(Button.builder(Component.literal("My businesses (in chat)"), b -> {
                if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend properties");
                onClose();
            }).bounds(left + 12, top + 120, W - 24, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal(app.isEmpty() ? "◀ Phone" : "◀ Apps"), b -> {
            if (app.isEmpty()) minecraft.gui.setScreen(parent);
            else {
                app = "";
                rebuild();
            }
        }).bounds(left + 8, top + H - 24, 60, 16).build());
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void openApp(String name) {
        switch (name) {
            case "Shop" -> {
                ShopScreen.open(this, "*", true);
                if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend shop");
            }
            case "Map" -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.CityMapScreen(this));
            case "Travel" -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.TravelScreen(this));
            case "Sports" -> {
                if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend scores");
                onClose();
            }
            default -> {
                app = name;
                rebuild();
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 4, top - 4, left + W + 4, top + H + 4, 0xFF1A1418);
        graphics.fill(left - 2, top - 2, left + W + 2, top + H + 2, PhoneData.frame());
        graphics.fill(left, top, left + W, top + H, 0xFF201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int accent = PhoneData.accent();
        graphics.text(font, app.isEmpty() ? "Apps" : app, left + 8, top + 8, accent, true);
        graphics.fill(left + 8, top + 20, left + W - 8, top + 21, accent);
        if (app.equals("Themes")) {
            // a swatch beside each theme
            int y = top + 34;
            for (String[] t : Shop.THEMES) {
                int c = 0xFF000000 | Integer.parseInt(t[1], 16);
                graphics.fill(left + 10, y + 2, left + 24, y + 16, c);
                y += 21;
            }
            graphics.text(font, "Pixel Point sells the rest.", left + 10, top + H - 40, MUTED, false);
        } else if (app.equals("Bank")) {
            int em = 0;
            if (minecraft.player != null) {
                var inv = minecraft.player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.EMERALD)) em += inv.getItem(i).getCount();
            }
            graphics.text(font, "Balance", left + 12, top + 40, MUTED, false);
            graphics.text(font, em + " emeralds", left + 12, top + 54, TEXT, true);
            graphics.text(font, "Businesses pay every morning.", left + 12, top + 80, MUTED, false);
            graphics.text(font, "Buy one: /girlfriend buy", left + 12, top + 92, MUTED, false);
        } else if (app.isEmpty()) {
            graphics.text(font, PhoneData.theme() + " theme", left + 8, top + H - 40, MUTED, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
