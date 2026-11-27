package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Our homes (Love Signs), the house level, her wishlist and her mood today. */
@Environment(EnvType.CLIENT)
public class HomesScreen extends Screen {
    /** Filled by the server: line 0 "level|levelName|wish1;wish2|mood", then "sign|name|kind|active". */
    public static String data = "";
    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private String shown = "";
    private int left, top;
    private static final int W = 280, H = 210;

    public HomesScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Our homes"));
        this.girlfriend = girlfriend;
        this.parent = parent;
        data = "";
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "homes", ""));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        shown = data;
        String[] lines = data.split("\n");
        int y = top + 92;
        for (int i = 1; i < lines.length && y < top + H - 30; i++) {
            String[] p = lines[i].split("\\|", -1);
            if (p.length < 4) continue;
            String label = (p[3].equals("1") ? "● " : "") + p[1] + "  (" + p[2] + ")";
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "home_go", p[0]));
                minecraft.gui.setScreen(null);
            }).bounds(left + 10, y, W - 20, 18).build());
            y += 20;
        }
        addRenderableWidget(Button.builder(Component.literal("Not now (skip a wish)"), b -> {
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "wish_skip", ""));
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "homes", ""));
        }).bounds(left + 10, top + H - 24, 140, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(left + W - 70, top + H - 24, 60, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (!shown.equals(data)) rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFFF7EB6);
        graphics.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "⌂ Our home", left + 10, top + 8, 0xFFFF7EB6, true);
        String[] lines = data.split("\n");
        if (data.isEmpty()) {
            graphics.text(font, "...", left + 10, top + 24, 0xFFA99BB0, false);
            return;
        }
        String[] head = lines[0].split("\\|", -1);
        if (head.length >= 4) {
            graphics.text(font, "House: " + head[1] + " (level " + head[0] + "/4)", left + 10, top + 24, 0xFFFFE6A0, false);
            graphics.text(font, "Her mood today: " + head[3] + (head.length > 4 && !head[4].isEmpty() ? "   To-do: " + head[4] : ""), left + 10, top + 36, 0xFFEDE3F0, false);
            graphics.text(font, "She'd love:", left + 10, top + 50, 0xFFFF7EB6, false);
            String wishes = head[2].isEmpty() ? "nothing right now~ (she'll think of something in a few days)" : head[2].replace(";", ", ");
            int y = top + 61;
            for (String l : com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, wishes, W - 24)) {
                graphics.text(font, l, left + 14, y, 0xFFEDE3F0, false);
                y += 10;
            }
        }
        graphics.text(font, lines.length > 1 ? "Send her to:" : "No Love Signs yet. Place one and name it!", left + 10, top + 80, 0xFFA99BB0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
