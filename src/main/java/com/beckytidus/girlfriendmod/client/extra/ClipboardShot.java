package com.beckytidus.girlfriendmod.client.extra;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * F6: screenshot straight to the clipboard (Windows), ready to Ctrl+V into a chat. Also saved in
 * screenshots/clipboard/. Works in menus too, since it reads the key directly.
 */
@Environment(EnvType.CLIENT)
public final class ClipboardShot {
    private static final int F6 = com.mojang.blaze3d.platform.InputConstants.KEY_F6;
    private static boolean wasDown;
    public static net.minecraft.client.KeyMapping KEY;

    /** Shows up in Options > Controls (rebindable), default F6. */
    public static void register() {
        net.minecraft.client.KeyMapping.Category cat = net.minecraft.client.KeyMapping.Category.register(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "main"));
        KEY = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new net.minecraft.client.KeyMapping("key.girlfriend-mod.screenshot", F6, cat));
    }

    private ClipboardShot() {
    }

    public static void tick(Minecraft mc) {
        boolean pressed = false;
        if (KEY != null) while (KEY.consumeClick()) pressed = true;
        // menus swallow key presses, so F6 is also read directly while one is open
        boolean down = false;
        if (mc.gui.screen() != null) {
            try {
                down = InputConstants.isKeyDown(F6);
            } catch (RuntimeException ignored) {
            }
            if (down && !wasDown) pressed = true;
        }
        wasDown = down;
        if (pressed) take(mc);
    }

    private static void take(Minecraft mc) {
        Path dir = PhotoFolders.screenshots();
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[girlfriend] screenshot -> {}", dir);
        Path file = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png");
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try {
                Files.createDirectories(dir);
                image.writeToFile(file);
            } catch (Exception e) {
                tell(mc, "Couldn't save the screenshot: " + e.getMessage());
                return;
            } finally {
                image.close();
            }
            Thread t = new Thread(() -> copy(mc, file), "girlfriend-clipboard-shot");
            t.setDaemon(true);
            t.start();
        });
    }

    private static void copy(Minecraft mc, Path file) {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            tell(mc, "Screenshot saved to Pictures/MinecraftMod/Screenshots (clipboard copy is Windows only)");
            return;
        }
        String path = file.toAbsolutePath().toString().replace("'", "''");
        String script = "Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
            + "$i = [System.Drawing.Image]::FromFile('" + path + "'); [System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()";
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-WindowStyle", "Hidden", "-Command", script)
                .redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            boolean ok = p.waitFor() == 0;
            tell(mc, ok ? "Screenshot copied (Ctrl+V to paste) and saved in Pictures/MinecraftMod/Screenshots" : "Screenshot saved in Pictures/MinecraftMod/Screenshots, but couldn't copy it to the clipboard");
            if (ok) mc.execute(() -> {
                if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.6f, 1.6f);
            });
        } catch (Exception e) {
            tell(mc, "Screenshot saved, but couldn't copy it: " + e.getMessage());
        }
    }

    private static void tell(Minecraft mc, String msg) {
        mc.execute(() -> {
            if (mc.player != null) mc.player.sendSystemMessage(Component.literal(msg).withStyle(net.minecraft.ChatFormatting.GRAY));
        });
    }
}
