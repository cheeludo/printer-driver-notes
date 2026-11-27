package com.beckytidus.girlfriendmod.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;

/** Tiny word-wrap helper for the girlfriend screens. */
@Environment(EnvType.CLIENT)
final class ScreenText {
    private ScreenText() {
    }

    /** The chat box (so you can talk to her from inside a scene). */
    static net.minecraft.client.gui.screens.Screen chat(String initial) {
        return new net.minecraft.client.gui.screens.ChatScreen(initial, false);
    }

    static List<String> wrap(Font font, String text, int width) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (font.width(candidate) > width && !line.isEmpty()) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
