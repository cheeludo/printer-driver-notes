package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The mod's settings, in one small panel: how much she talks, gifts, and whether scenes change your camera view. */
@Environment(EnvType.CLIENT)
public class SettingsScreen extends Screen {
    private static final int W = 240, H = 132, BG = 0xF0281C26, EDGE = 0xFFFF7EB6, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A8B8;
    private static final String[] CHATTER = {"Quiet", "Less", "Normal", "Chatty"};
    /** Remembered on this computer (config/girlfriend-mod-client.json). */
    public static boolean keepMyCamera;
    public static int chatter = 2;
    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private int left, top;

    public SettingsScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Settings"));
        this.girlfriend = girlfriend;
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int y = top + 30;
        for (int i = 0; i < 4; i++) {
            int lvl = i;
            addRenderableWidget(Button.builder(Component.literal((chatter == i ? "▸ " : "") + CHATTER[i]), b -> {
                chatter = lvl;
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "chatter", String.valueOf(lvl)));
                saveLocal();
                rebuildWidgets();
            }).bounds(left + 8 + i * 57, y, 55, 18).build());
        }
        y += 34;
        addRenderableWidget(Button.builder(Component.literal(keepMyCamera ? "Scenes keep my view ✓" : "Scenes pick the best view ✓"), b -> {
            keepMyCamera = !keepMyCamera;
            saveLocal();
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal("When a scene starts, switch to the angle it was made for, or keep whatever view (F5) you're in")))
            .bounds(left + 8, y, W - 16, 18).build());
        y += 22;
        addRenderableWidget(Button.builder(Component.literal("Gifts & flowers on / off"), b -> ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "gifts", "")))
            .bounds(left + 8, y, W - 16, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W / 2 - 40, top + H - 24, 80, 18).build());
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, "⚙ Settings", left + 8, top + 7, EDGE, true);
        g.text(font, "How much she talks on her own", left + 8, top + 19, TEXT, false);
        g.text(font, "Camera in scenes", left + 8, top + 53, TEXT, false);
        g.text(font, "Keys: G menu · H call · J follow/wait · 1-9 answer", left + 8, top + H - 36, MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static java.nio.file.Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod-client.json");
    }

    public static void loadLocal() {
        try {
            var f = file();
            if (!java.nio.file.Files.exists(f)) return;
            var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject();
            if (o.has("keepMyCamera")) keepMyCamera = o.get("keepMyCamera").getAsBoolean();
            if (o.has("chatter")) chatter = o.get("chatter").getAsInt();
        } catch (Exception ignored) {
        }
    }

    private static void saveLocal() {
        try {
            var o = new com.google.gson.JsonObject();
            o.addProperty("keepMyCamera", keepMyCamera);
            o.addProperty("chatter", chatter);
            java.nio.file.Files.writeString(file(), o.toString());
        } catch (Exception ignored) {
        }
    }
}
