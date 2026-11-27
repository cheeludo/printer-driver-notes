package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** Plan a date: a map of the land around you (what you've loaded). Click where you want to go, pick the kind of date. */
@Environment(EnvType.CLIENT)
public class DateScreen extends Screen {
    private static final Identifier TEX = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "date_map");
    private static final String[] TYPES = {"picnic", "stargazing", "walk", "swim"};
    private static final String[] LABELS = {"Picnic 🧺", "Stargazing ✨", "Walk 🌸", "Swim 🌊"};
    private static final int N = 128;
    private final GirlFriendEntity girlfriend;
    private DynamicTexture texture;
    private int zoom = 2;
    private int cx, cz;
    private Integer pickX, pickZ;
    private int type;
    private int mapX, mapY, mapSize;
    private Button go;

    public DateScreen(GirlFriendEntity girlfriend) {
        super(Component.literal("Plan a date"));
        this.girlfriend = girlfriend;
    }

    @Override
    protected void init() {
        if (minecraft.player == null) return;
        cx = minecraft.player.getBlockX();
        cz = minecraft.player.getBlockZ();
        mapSize = Math.min(256, Math.min(width - 150, height - 50));
        mapX = 12;
        mapY = (height - mapSize) / 2 + 6;
        int bx = mapX + mapSize + 12, by = mapY;
        for (int i = 0; i < TYPES.length; i++) {
            int idx = i;
            addRenderableWidget(Button.builder(Component.literal(LABELS[i]), b -> type = idx).bounds(bx, by + i * 24, 110, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Zoom +"), b -> { zoom = Math.max(1, zoom / 2); redraw(); }).bounds(bx, by + 104, 54, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Zoom -"), b -> { zoom = Math.min(8, zoom * 2); redraw(); }).bounds(bx + 56, by + 104, 54, 20).build());
        go = addRenderableWidget(Button.builder(Component.literal("Let's go! ♥"), b -> {
            if (pickX == null) return;
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "date", pickX + "," + pickZ + "," + TYPES[type]));
            onClose();
        }).bounds(bx, by + 132, 110, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel our date"), b -> {
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "date_cancel", ""));
            onClose();
        }).bounds(bx, by + 156, 110, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(bx, by + 180, 110, 20).build());
        redraw();
    }

    private void redraw() {
        if (minecraft.level == null) return;
        NativeImage img = new NativeImage(N, N, true);
        var level = minecraft.level;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int z = 0; z < N; z++) {
            int prevY = Integer.MIN_VALUE;
            for (int x = 0; x < N; x++) {
                int wx = cx + (x - N / 2) * zoom, wz = cz + (z - N / 2) * zoom;
                int argb = 0xFF1E1A22;
                if (level.hasChunk(wx >> 4, wz >> 4)) {
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                    p.set(wx, y, wz);
                    BlockState st = level.getBlockState(p);
                    MapColor mc = st.getMapColor(level, p);
                    int rgb = mc == MapColor.NONE ? 0x7A7A7A : mc.col;
                    int north = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz - zoom) - 1;
                    float shade = y > north ? 1.12f : y < north ? 0.82f : 1f;
                    if (mc == MapColor.WATER) shade = 0.9f + 0.1f * ((x + z) & 1);
                    int r = Math.min(255, (int) (((rgb >> 16) & 255) * shade)), g = Math.min(255, (int) (((rgb >> 8) & 255) * shade)), b = Math.min(255, (int) ((rgb & 255) * shade));
                    argb = 0xFF000000 | r << 16 | g << 8 | b;
                }
                img.setPixel(x, z, argb);
            }
        }
        if (texture != null) minecraft.getTextureManager().release(TEX);
        texture = new DynamicTexture(() -> "girlfriend date map", img);
        minecraft.getTextureManager().register(TEX, texture);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (mx >= mapX && mx < mapX + mapSize && my >= mapY && my < mapY + mapSize) {
            double fx = (mx - mapX) / mapSize * N, fz = (my - mapY) / mapSize * N;
            pickX = cx + (int) ((fx - N / 2.0) * zoom);
            pickZ = cz + (int) ((fz - N / 2.0) * zoom);
            if (minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private int[] screenOf(double wx, double wz) {
        double fx = (wx - cx) / zoom + N / 2.0, fz = (wz - cz) / zoom + N / 2.0;
        return new int[]{mapX + (int) (fx / N * mapSize), mapY + (int) (fz / N * mapSize)};
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.fill(mapX - 3, mapY - 3, mapX + mapSize + 3, mapY + mapSize + 3, 0xFF6B3A5C);
        graphics.blit(TEX, mapX, mapY, mapX + mapSize, mapY + mapSize, 0f, 1f, 0f, 1f);
        graphics.text(font, "Plan a date with " + girlfriend.getDisplayNameForChat() + " ♥  — click a spot on the map", mapX, mapY - 14, 0xFFF5A9F2, true);
        if (minecraft.player != null) {
            int[] me = screenOf(minecraft.player.getX(), minecraft.player.getZ());
            graphics.fill(me[0] - 2, me[1] - 2, me[0] + 3, me[1] + 3, 0xFFFFFFFF);
            graphics.text(font, "you", me[0] + 4, me[1] - 4, 0xFFFFFFFF, true);
        }
        int[] her = screenOf(girlfriend.getX(), girlfriend.getZ());
        graphics.text(font, "♥", her[0] - 2, her[1] - 4, 0xFFF0569B, true);
        if (pickX != null) {
            int[] at = screenOf(pickX, pickZ);
            graphics.text(font, "✿", at[0] - 3, at[1] - 4, 0xFFFFD84A, true);
            int dist = minecraft.player == null ? 0 : (int) Math.sqrt(minecraft.player.distanceToSqr(pickX, minecraft.player.getY(), pickZ));
            graphics.text(font, "Date spot: " + pickX + ", " + pickZ + "  (" + dist + " blocks)", mapX, mapY + mapSize + 6, 0xFFFFE6A0, true);
        }
        int bx = mapX + mapSize + 12;
        graphics.text(font, "▶ " + LABELS[type], bx, mapY - 14, 0xFFFFE6A0, true);
        graphics.text(font, "1 px = " + zoom + " blocks", bx, mapY + 208, 0xFFB8A9BE, false);
        if (go != null) go.active = pickX != null;
    }

    @Override
    public void removed() {
        if (texture != null) {
            minecraft.getTextureManager().release(TEX);
            texture = null;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
