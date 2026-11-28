package com.beckytidus.girlfriendmod.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.LivingEntity;

/**
 * Her 3D model in a menu: she stands still facing you, and you drag her around to see her from any side. The angle
 * is shared by every menu, so she stays turned the way you left her.
 */
@Environment(EnvType.CLIENT)
public final class HerPreview {
    /** While a preview is being drawn: extra turn for her body (read by her renderer). Null otherwise. */
    public static Float yaw;
    /** While a preview is being drawn: an outfit to show instead of what she's wearing (the wardrobe's preview). */
    public static String look;
    private static float spin;
    private static boolean dragging;
    private static int bx0, by0, bx1, by1;

    private HerPreview() {
    }

    public static void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int scale, LivingEntity entity) {
        draw(g, x0, y0, x1, y1, scale, entity, null);
    }

    public static void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int scale, LivingEntity entity, String outfit) {
        bx0 = x0;
        by0 = y0;
        bx1 = x1;
        by1 = y1;
        yaw = spin;
        look = outfit;
        try {
            // "mouse" right at her centre: she doesn't turn to follow the cursor
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, scale, 0.0625F, (x0 + x1) / 2f, (y0 + y1) / 2f, entity);
        } finally {
            yaw = null;
            look = null;
        }
    }

    /** Turn her halfway around (front / back). */
    public static void flip() {
        spin = spin + 180f;
    }

    /** For tests: turn her to an angle. */
    public static void setSpin(float degrees) {
        spin = degrees;
    }

    /** For tests: the turn, the preview box (gui coords) and how many clicks / drags reached it. */
    public static float spin() {
        return spin;
    }

    public static int[] box() {
        return new int[]{bx0, by0, bx1, by1};
    }

    public static int testClicks, testDrags;

    public static void reset() {
        spin = 0;
    }

    public static boolean clicked(MouseButtonEvent e) {
        testClicks++;
        if (e.button() != 0 || e.x() < bx0 || e.x() > bx1 || e.y() < by0 || e.y() > by1) return false;
        dragging = true;
        return true;
    }

    public static boolean dragged(MouseButtonEvent e, double dx) {
        testDrags++;
        if (!dragging) return false;
        spin += (float) dx * 2.2f;
        return true;
    }

    public static boolean released() {
        boolean was = dragging;
        dragging = false;
        return was;
    }
}
