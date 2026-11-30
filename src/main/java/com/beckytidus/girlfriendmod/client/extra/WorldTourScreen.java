package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The World Tour menu (from the travel menu): every mini city, a button to go there (or build it), and how many of its
 * photo spots you two have a postcard from.
 */
@Environment(EnvType.CLIENT)
public class WorldTourScreen extends Screen {
    public static String data = "";
    static final int ACCENT = 0xFF6EC1E4, ROW = 22, HEAD = 30, FOOT = 30;
    private final Screen parent;
    private String shown = "\u0000";
    private int left, top, panelW, panelH, cols, perCol, colW;
    private final java.util.List<Object[]> counts = new java.util.ArrayList<>(); // x, y, text, colour

    public WorldTourScreen(Screen parent) {
        super(Component.literal("World Tour"));
        this.parent = parent;
        data = "";
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand("girlfriend tour");
    }

    private String[] rows() {
        return data.isEmpty() ? new String[0] : data.split("\n");
    }

    @Override
    protected void init() {
        shown = data;
        counts.clear();
        String[] all = rows();
        // as few columns as fit the screen's height
        cols = 1;
        while (true) {
            perCol = Math.max(1, (all.length + cols - 1) / cols);
            if (HEAD + perCol * ROW + FOOT + 8 <= height - 8 || cols >= 3) break;
            cols++;
        }
        colW = Math.min(cols == 1 ? 300 : 230, (width - 20 - (cols - 1) * 10 - 20) / cols);
        panelW = Math.max(cols * colW + (cols - 1) * 10 + 20, 300);
        panelH = HEAD + perCol * ROW + FOOT + 6;
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH) / 2);
        int done = 0, total = 0;
        for (int i = 0; i < all.length; i++) {
            String[] f = all[i].split("\\|", -1);
            if (f.length < 6) continue;
            String id = f[0], label = f[1], about = f[5];
            boolean built = f[2].equals("1");
            int have = parse(f[3]), spots = parse(f[4]);
            done += have;
            total += spots;
            int x = left + 10 + (i / perCol) * (colW + 10), y = top + HEAD + (i % perCol) * ROW;
            int countW = font.width("📸 00/00") + 6;
            Button go = Button.builder(Component.literal(built ? label : "+ " + label.replaceAll("^[^A-Za-z]+", "")), b -> run(id))
                .bounds(x, y, colW - countW, 20).build();
            go.setTooltip(Tooltip.create(Component.literal((built ? "Go there (she comes too). " : "Build it (it clears a big square of land; takes a minute). ") + about)));
            addRenderableWidget(go);
            counts.add(new Object[]{x + colW - countW + 4, y + 6, "📸 " + have + "/" + spots, have == spots && spots > 0 ? 0xFF8BE08B : built ? 0xFFE6E6E6 : 0xFF7F8A90});
        }
        total = Math.max(total, 1);
        counts.add(new Object[]{-1, -1, done + "/" + total, 0});
        int fy = top + panelH - 26, fx = left + 10;
        if (parent != null) {
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(fx, fy, 50, 18).build());
            fx += 54;
        }
        Button pass = Button.builder(Component.literal("🛂 Passport"), b -> run("passport")).bounds(fx, fy, 84, 18).build();
        pass.setTooltip(Tooltip.create(Component.literal("Every city and which photo spots you still need (in chat)")));
        addRenderableWidget(pass);
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(left + panelW - 56, fy, 46, 18).build());
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void run(String cmd) {
        if (minecraft.player == null) return;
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
        graphics.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, ACCENT);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF0182028);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "🌍 World Tour", left + 10, top + 10, ACCENT, true);
        if (rows().length == 0) {
            graphics.text(font, "...", left + 10, top + HEAD + 4, 0xFFA0AAB0, false);
            return;
        }
        String total = "";
        for (Object[] c : counts) {
            if ((int) c[0] < 0) {
                total = (String) c[2];
                continue;
            }
            graphics.text(font, (String) c[2], (int) c[0], (int) c[1], (int) c[3], false);
        }
        String hint = "Postcards: " + total + " · ring a camera's bell at a spot";
        if (font.width(hint) > panelW - 110) hint = "Postcards: " + total;
        graphics.text(font, hint, left + panelW - 10 - font.width(hint), top + 11, 0xFFA0AAB0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
