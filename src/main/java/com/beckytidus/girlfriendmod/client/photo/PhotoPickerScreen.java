package com.beckytidus.girlfriendmod.client.photo;

import com.beckytidus.girlfriendmod.network.FramePhotoPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Pick a photo for a Photo Frame: a grid of your photos (newest first). */
@Environment(EnvType.CLIENT)
public class PhotoPickerScreen extends Screen {
    private static final int COLS = 4, ROWS = 3, TW = 96, TH = 54, GAP = 8;
    private final BlockPos pos;
    private List<String> photos = List.of();
    private int page;
    private int left, top;

    public PhotoPickerScreen(BlockPos pos) {
        super(Component.literal("Choose a photo"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        photos = PhotoTextures.all();
        int w = COLS * TW + (COLS - 1) * GAP, h = ROWS * (TH + 12) + (ROWS - 1) * GAP;
        left = (width - w) / 2;
        top = Math.max(24, (height - h) / 2);
        int per = COLS * ROWS;
        int start = page * per;
        for (int i = 0; i < per && start + i < photos.size(); i++) {
            String name = photos.get(start + i);
            int x = left + (i % COLS) * (TW + GAP), y = top + (i / COLS) * (TH + 12 + GAP);
            addRenderableWidget(Button.builder(Component.empty(), b -> choose(name)).bounds(x, y, TW, TH).build());
        }
        int by = top + ROWS * (TH + 12 + GAP) + 2;
        if (page > 0) addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
            page--;
            rebuildWidgets();
        }).bounds(left, by, 30, 18).build());
        if (start + per < photos.size()) addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(left + 36, by, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Empty frame"), b -> choose("")).bounds(left + w - 170, by, 90, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(left + w - 74, by, 74, 18).build());
    }

    private void choose(String name) {
        ClientPlayNetworking.send(new FramePhotoPayload(pos, name));
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ Choose a photo for the frame", left, top - 16, 0xFFFF7EB6, true);
        if (photos.isEmpty()) {
            graphics.text(font, "No photos yet~ take some with the Camera (they're saved in Pictures/MinecraftMod/Photos).", left, top + 10, 0xFFE0D0E0, false);
            return;
        }
        int per = COLS * ROWS, start = page * per;
        for (int i = 0; i < per && start + i < photos.size(); i++) {
            String name = photos.get(start + i);
            int x = left + (i % COLS) * (TW + GAP), y = top + (i / COLS) * (TH + 12 + GAP);
            PhotoTextures.Loaded t = PhotoTextures.get(name);
            if (t != null) graphics.blit(t.id(), x + 1, y + 1, x + TW - 1, y + TH - 1, 0f, 1f, 0f, 1f);
            String label = name.substring(name.indexOf('/') + 1).replace(".png", "").replace("photo-", "");
            graphics.text(font, font.plainSubstrByWidth(label, TW), x, y + TH + 2, 0xFFA99BB0, false);
        }
    }
}
