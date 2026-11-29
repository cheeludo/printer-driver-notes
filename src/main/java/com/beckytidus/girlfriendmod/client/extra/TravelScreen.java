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

    private int panelH() {
        return 40 + Math.max(1, rows().length) * ROW + 30;
    }

    @Override
    protected void init() {
        shown = data;
        left = (width - W) / 2;
        top = Math.max(4, (height - panelH()) / 2);
        int y = top + 30;
        for (String row : rows()) {
            String[] f = row.split("\\|", -1);
            if (f.length < 4) continue;
            String cmd = f[0], label = f[1], note = f[3];
            boolean ready = f[2].equals("1");
            boolean vehicle = cmd.equals("car") || cmd.equals("jet");
            Button go = Button.builder(Component.literal(label), b -> run(cmd)).bounds(left + 10, y, 150, 20).build();
            go.active = ready && !cmd.isEmpty();
            go.setTooltip(Tooltip.create(Component.literal(ready ? (vehicle ? "Call it over" : "Go there (she comes too)") : note)));
            addRenderableWidget(go);
            if (f.length > 4 && f[4].equals("1")) {
                Button pin = Button.builder(Component.literal("📍"), b -> {
                    minecraft.player.connection.sendCommand("girlfriend gps " + cmd);
                    minecraft.gui.setScreen(null);
                }).bounds(left + W - 32, y, 22, 20).build();
                pin.setTooltip(Tooltip.create(Component.literal("Mark it on your GPS instead (drive there yourself, or let her drive)")));
                addRenderableWidget(pin);
            }
            if (!ready && !cmd.isEmpty() && !vehicle) {
                String build = cmd.equals("sethome") ? "Set home here" : "Build here";
                Button b2 = Button.builder(Component.literal(build), b -> run(cmd)).bounds(left + 164, y, 86, 20).build();
                b2.setTooltip(Tooltip.create(Component.literal(note)));
                addRenderableWidget(b2);
            }
            y += ROW;
        }
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(left + W - 70, top + panelH() - 26, 60, 18).build());
        if (parent != null) addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(left + 10, top + panelH() - 26, 60, 18).build());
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
        graphics.fill(left - 1, top - 1, left + W + 1, top + panelH() + 1, 0xFFFF7EB6);
        graphics.fill(left, top, left + W, top + panelH(), 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "✈ Where to?", left + 10, top + 9, 0xFFFF7EB6, true);
        graphics.text(font, "She comes with you", left + W - 10 - font.width("She comes with you"), top + 10, 0xFFA99BB0, false);
        if (rows().length == 0) {
            graphics.text(font, "...", left + 10, top + 34, 0xFFA99BB0, false);
            return;
        }
        int y = top + 30;
        for (String row : rows()) {
            String[] f = row.split("\\|", -1);
            if (f.length < 4) continue;
            boolean ready = f[2].equals("1");
            boolean vehicle = f[0].equals("car") || f[0].equals("jet");
            if (ready || vehicle || f[0].isEmpty()) graphics.text(font, f[3], left + 166, y + 6, ready ? 0xFFEDE3F0 : 0xFF8A7F90, false);
            y += ROW;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
