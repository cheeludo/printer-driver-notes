package com.beckytidus.girlfriendmod.client.extra;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Shows a new selfie as a little polaroid in the corner for a few seconds; also loads selfie textures for the phone. */
@Environment(EnvType.CLIENT)
public final class SelfieHud {
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static final Map<String, int[]> SIZES = new HashMap<>();
    private static String showing;
    private static String caption = "";
    private static long until;

    private SelfieHud() {
    }

    public static void show(String file, String from, String text) {
        showing = file;
        caption = from + ": " + text;
        until = System.currentTimeMillis() + 7000;
    }

    /** Texture for a selfie file in screenshots/girlfriend (null if it's gone). */
    public static Identifier texture(String file) {
        if (TEXTURES.containsKey(file)) return TEXTURES.get(file);
        Identifier id = null;
        Path p = SelfieClient.dir().resolve(file);
        if (Files.isRegularFile(p)) {
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage img = NativeImage.read(in);
                SIZES.put(file, new int[]{img.getWidth(), img.getHeight()});
                id = Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "selfie/" + Integer.toHexString(file.hashCode()));
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "girlfriend selfie", img));
            } catch (Exception e) {
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[girlfriend selfie] could not load {}", file, e);
            }
        }
        TEXTURES.put(file, id);
        return id;
    }

    /** {width, height} of a loaded selfie. */
    public static int[] size(String file) {
        return SIZES.getOrDefault(file, new int[]{16, 9});
    }

    /** Draws the photo fitted into the box (keeps its shape). */
    public static void draw(GuiGraphicsExtractor graphics, String file, int x, int y, int w, int h) {
        Identifier tex = texture(file);
        if (tex == null) return;
        int[] s = size(file);
        float scale = Math.min(w / (float) s[0], h / (float) s[1]);
        int dw = Math.round(s[0] * scale), dh = Math.round(s[1] * scale);
        int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
        graphics.blit(tex, dx, dy, dx + dw, dy + dh, 0f, 1f, 0f, 1f);
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (showing == null || System.currentTimeMillis() > until) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int w = 120, h = 68;
        int x = sw - w - 10, y = 10;
        long left = until - System.currentTimeMillis();
        if (left < 500) x += (int) ((500 - left) / 500f * (w + 20)); // slide out
        graphics.fill(x - 4, y - 4, x + w + 4, y + h + 18, 0xFFFFFDF6);
        graphics.fill(x, y, x + w, y + h, 0xFF000000);
        draw(graphics, showing, x, y, w, h);
        graphics.text(mc.font, mc.font.plainSubstrByWidth(caption, w), x, y + h + 4, 0xFF4A3A4E, false);
    }
}
