package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.Helper;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Places she remembers (villages, temples, portals...): distance, direction, and a compass to get there. */
@Environment(EnvType.CLIENT)
public class PlacesScreen extends Screen {
    public static String data = "";
    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private String shown = "";
    private int left, top, page;
    private static final int W = 300, H = 220, PER = 7;

    public PlacesScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Places"));
        this.girlfriend = girlfriend;
        this.parent = parent;
        data = "";
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "places", ""));
    }

    private String[] lines() {
        return data.isEmpty() ? new String[0] : data.split("\n");
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        shown = data;
        String[] all = lines();
        String dim = minecraft.level == null ? "" : minecraft.level.dimension().toString();
        int y = top + 26;
        for (int i = page * PER; i < Math.min(all.length, (page + 1) * PER); i++) {
            String[] f = all[i].split("\\|");
            if (f.length < 5) continue;
            int index = i;
            String info = f[0];
            if (f[4].equals(dim) && minecraft.player != null) {
                int x = Integer.parseInt(f[1]), z = Integer.parseInt(f[3]);
                double dx = x - minecraft.player.getX(), dz = z - minecraft.player.getZ();
                info += "  " + (int) Math.hypot(dx, dz) + "m " + Helper.compass(dx, dz) + "  (" + x + ", " + z + ")";
            } else info += "  (other dimension)";
            addRenderableWidget(Button.builder(Component.literal(info), b -> {
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "place_compass", String.valueOf(index)));
                onClose();
            }).bounds(left + 10, y, W - 20, 20).build());
            y += 22;
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = Math.max(0, page - 1); rebuildWidgets(); }).bounds(left + 10, top + H - 26, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { if ((page + 1) * PER < lines().length) page++; rebuildWidgets(); }).bounds(left + 34, top + H - 26, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(left + W - 70, top + H - 26, 60, 18).build());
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
        graphics.text(font, "🗺 Places we've found — click one for a compass", left + 10, top + 9, 0xFFFF7EB6, true);
        if (lines().length == 0) graphics.text(font, "Nothing yet~ explore with her and she'll remember villages, temples, portals...", left + 10, top + 30, 0xFFA99BB0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
