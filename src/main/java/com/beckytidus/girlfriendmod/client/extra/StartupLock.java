package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * Private: until the secret is typed, the game sits on what looks like a start-up error and won't go further.
 * Type the secret anywhere on that screen (no box; a faint dot shows per key, Backspace fixes a slip,
 * Enter on a wrong try starts over) and the title screen comes up as normal.
 * Only a hash of the secret is stored here.
 */
@Environment(EnvType.CLIENT)
public final class StartupLock {
    private static final String SALT = "sw-toaster|";
    private static final String HASH = "7c46e452b1d7cbe7a8d53c79652b3d085334632997c5501481c0dc4728b5634b";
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
        if (covers < 12) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[lock] covering {}", s == null ? "no screen" : s.getClass().getName());
        covers++;
        mc.gui.setScreen(new Fake());
    }

    private static int covers;
    private static int keyLogs;
    // kept outside the screen so typing survives if the game swaps screens under it
    private static final StringBuilder TYPED = new StringBuilder();
    private static final StringBuilder KEYS = new StringBuilder();
    private static int wrongFlash;

    private static void inputLog(String kind) {
        if (keyLogs++ < 30) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[lock] {} reached the lock screen", kind);
    }

    /** Test only: swap the secret for a throwaway one and lock again (null = back to the real one, unlocked). */
    public static void testLock(String hashOverride) {
        testHash = hashOverride;
        unlocked = hashOverride == null;
        armed = false;
        TYPED.setLength(0);
        KEYS.setLength(0);
    }

    public static boolean isUnlocked() {
        return unlocked;
    }

    private static String testHash;

    static boolean matches(String typed) {
        if (typed.length() < LENGTH) return false;
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256")
                .digest((SALT + typed.substring(typed.length() - LENGTH)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : d) hex.append(String.format("%02x", b));
            return hex.toString().equals(testHash != null ? testHash : HASH);
        } catch (java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    /** Looks like the game failed to start. */
    public static final class Fake extends Screen {
        /** Letters and digits as the keyboard layout types them (caps ignored). */
        private final StringBuilder typed = TYPED;
        /** The same keys read straight from the key codes, in case a layout or IME swallows the text. */
        private final StringBuilder keys = KEYS;

        /** An unseen text box: the game only sends typed text to a screen while a text box has focus. */
        private EditBox box;

        public Fake() {
            super(Component.literal("Error"));
        }

        @Override
        protected void init() {
            addRenderableWidget(Button.builder(Component.literal("Quit Game"), b -> minecraft.stop()).bounds(width / 2 - 100, height / 2 + 40, 200, 20).build());
            box = new EditBox(font, width / 2 - 60, height / 2 + 18, 120, 12, Component.literal(""));
            box.setMaxLength(64);
            box.setValue(typed.toString());
            box.setResponder(v -> {
                typed.setLength(0);
                for (char c : v.toLowerCase(java.util.Locale.ROOT).toCharArray())
                    if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) typed.append(c);
                check();
            });
            addWidget(box); // takes input, never drawn
            setInitialFocus(box);
        }

        @Override
        public void tick() {
            if (wrongFlash > 0) wrongFlash--;
            if (box != null && getFocused() != box) setFocused(box); // a stray click doesn't lose the typing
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
            // a dot per key so you can see the typing lands; turns red for a moment on a wrong Enter
            int n = Math.min(LENGTH + 3, Math.max(typed.length(), keys.length()));
            if (n > 0 || wrongFlash > 0) {
                String dots = wrongFlash > 0 ? "\u2022".repeat(LENGTH) : "\u2022".repeat(n);
                g.centeredText(font, dots, width / 2, height / 2 + 22, wrongFlash > 0 ? 0xFFB04040 : 0xFF7A7A7A);
            }
        }

        /** Test only: how many letters/digits each path has seen. */
        public String testCounts() {
            return typed.length() + "/" + keys.length() + " keys=" + (testHash != null ? keys : "-");
        }

        private void add(StringBuilder b, char c) {
            b.append(c);
            if (b.length() > 64) b.delete(0, b.length() - 64);
        }

        private void check() {
            if (unlocked) return;
            if (matches(typed.toString()) || matches(keys.toString())) {
                unlocked = true;
                minecraft.gui.setScreen(new TitleScreen());
            }
        }

        /** A letter or digit from the game's key numbers (in 26.3 these are keyboard positions: A = 4 ... Z = 29). */
        private static char keyChar(int k) {
            if (k >= com.mojang.blaze3d.platform.InputConstants.KEY_A && k <= com.mojang.blaze3d.platform.InputConstants.KEY_Z) return (char) ('a' + (k - com.mojang.blaze3d.platform.InputConstants.KEY_A));
            if (k >= com.mojang.blaze3d.platform.InputConstants.KEY_1 && k <= com.mojang.blaze3d.platform.InputConstants.KEY_9) return (char) ('1' + (k - com.mojang.blaze3d.platform.InputConstants.KEY_1));
            if (k == com.mojang.blaze3d.platform.InputConstants.KEY_0 || k == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD0) return '0';
            if (k >= com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1 && k <= com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD9) return (char) ('1' + (k - com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1));
            return 0;
        }

        @Override
        public boolean charTyped(CharacterEvent event) {
            inputLog("text");
            if (box != null && box.isFocused()) return super.charTyped(event) || true;
            int cp = Character.toLowerCase(event.codepoint());
            if ((cp >= 'a' && cp <= 'z') || (cp >= '0' && cp <= '9')) {
                add(typed, (char) cp);
                check();
            }
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int k = event.key();
            char c = keyChar(k);
            inputLog(c != 0 ? "letter/digit key" : "other key");
            if (k == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || k == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) { // Enter: wrong = start over
                check();
                if (!unlocked) {
                    if (box != null) box.setValue("");
                    typed.setLength(0);
                    keys.setLength(0);
                    wrongFlash = 12;
                }
                return true;
            }
            if (k == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE) { // Backspace: one off each
                if (keys.length() > 0) keys.setLength(keys.length() - 1);
                if (box != null) {
                    String v = box.getValue();
                    if (!v.isEmpty()) box.setValue(v.substring(0, v.length() - 1));
                } else if (typed.length() > 0) typed.setLength(typed.length() - 1);
                return true;
            }
            if (c != 0) {
                add(keys, c);
                check();
            }
            return true;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }
}
