package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * Private: until the secret is typed, the game sits on what looks like a start-up error and won't go further.
 * Type the secret anywhere on that screen (no box, nothing shows) and the title screen comes up as normal.
 * Only a hash of the secret is stored here.
 */
@Environment(EnvType.CLIENT)
public final class StartupLock {
    private static final String SALT = "sw-toaster|";
    private static final String HASH = "e0c6b45e285cf2e1c644ebfe73e42555175e9a36cc6cd2147ae38d2efb9ba695";
    private static final int LENGTH = 13;
    private static boolean unlocked = System.getProperty("fabric.client.gametest") != null;
    private static boolean armed;

    private StartupLock() {
    }

    /** Called every client tick. */
    public static void tick(Minecraft mc) {
        if (unlocked) return;
        Screen s = mc.gui.screen();
        if (s instanceof TitleScreen) armed = true;
        if (!armed || s instanceof Fake) return;
        mc.gui.setScreen(new Fake());
    }

    private static boolean matches(String typed) {
        if (typed.length() < LENGTH) return false;
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256")
                .digest((SALT + typed.substring(typed.length() - LENGTH)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : d) hex.append(String.format("%02x", b));
            return hex.toString().equals(HASH);
        } catch (java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    /** Looks like the game failed to start. */
    public static final class Fake extends Screen {
        private final StringBuilder typed = new StringBuilder();

        Fake() {
            super(Component.literal("Error"));
        }

        @Override
        protected void init() {
            addRenderableWidget(Button.builder(Component.literal("Quit Game"), b -> minecraft.stop()).bounds(width / 2 - 100, height / 2 + 40, 200, 20).build());
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            g.fill(0, 0, width, height, 0xFF101010);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            super.extractRenderState(g, mouseX, mouseY, a);
            g.centeredText(font, "Failed to initialize the render system", width / 2, height / 2 - 30, 0xFFFF5555);
            g.centeredText(font, "(exit code -805306369, GL_INVALID_OPERATION)", width / 2, height / 2 - 16, 0xFFAAAAAA);
            g.centeredText(font, "Please update your graphics drivers and restart the game.", width / 2, height / 2 + 4, 0xFFAAAAAA);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int k = event.key();
            char c = 0;
            if (k >= 65 && k <= 90) c = (char) ('a' + (k - 65));
            else if (k >= 48 && k <= 57) c = (char) ('0' + (k - 48));
            else if (k >= 320 && k <= 329) c = (char) ('0' + (k - 320));
            if (c != 0) {
                typed.append(c);
                if (typed.length() > 64) typed.delete(0, typed.length() - 64);
                if (matches(typed.toString())) {
                    unlocked = true;
                    minecraft.gui.setScreen(new TitleScreen());
                }
                return true;
            }
            return true; // Esc and everything else do nothing
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }
}
