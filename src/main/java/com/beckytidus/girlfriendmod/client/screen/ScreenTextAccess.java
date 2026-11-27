package com.beckytidus.girlfriendmod.client.screen;

import net.minecraft.client.gui.Font;

import java.util.List;

/** Public door to ScreenText.wrap for screens in other packages. */
public final class ScreenTextAccess {
    private ScreenTextAccess() {
    }

    public static List<String> wrap(Font font, String text, int width) {
        return ScreenText.wrap(font, text, width);
    }
}
