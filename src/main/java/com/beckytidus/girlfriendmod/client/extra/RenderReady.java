package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

/**
 * Whether the world in front of the camera has been drawn, for pictures. The game finds what's in view a little at a
 * time after the camera moves (outward from the camera, over several frames), so "everything in view is built" is
 * only true once the list of sections in view has stopped growing. Looked up by name: if a new Minecraft renames
 * things, it falls back to counting frames.
 */
@Environment(EnvType.CLIENT)
public final class RenderReady {
    private static java.lang.reflect.Field visible;
    private static boolean looked;
    private static int lastCount = -2;
    private static long stableSinceFrame;

    private RenderReady() {
    }

    /** How many sections are in view right now (-1 if it can't be told). */
    public static int visibleSections(Minecraft mc) {
        if (!looked) {
            looked = true;
            for (Class<?> c = mc.levelRenderer.getClass(); c != null && visible == null; c = c.getSuperclass())
                for (var f : c.getDeclaredFields()) {
                    if (java.util.Collection.class.isAssignableFrom(f.getType()) && f.getName().toLowerCase(java.util.Locale.ROOT).contains("visible")) {
                        f.setAccessible(true);
                        visible = f;
                        break;
                    }
                }
        }
        if (visible == null) return -1;
        try {
            Object v = visible.get(mc.levelRenderer);
            return v instanceof java.util.Collection<?> col ? col.size() : -1;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    public static boolean allCompiled(Minecraft mc) {
        try {
            return (Boolean) mc.levelRenderer.getClass().getMethod("hasRenderedAllSections").invoke(mc.levelRenderer);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    /**
     * Call once a tick while waiting: true once at least {@code minFrames} frames have been drawn since {@code fromFrame},
     * the sections in view haven't changed for 20 frames, and they're all built.
     */
    public static boolean ready(Minecraft mc, long fromFrame, int minFrames) {
        long now = ShotCamera.frames;
        int n = visibleSections(mc);
        if (n != lastCount) {
            lastCount = n;
            stableSinceFrame = now;
        }
        if (now - fromFrame < minFrames) return false;
        if (n >= 0 && now - stableSinceFrame < 20) return false;
        return allCompiled(mc);
    }

    private static java.lang.reflect.Field smartCull;
    private static boolean cullLooked;

    /**
     * Turns the game's "only draw what can be seen through gaps" shortcut off (for pictures from a camera that isn't
     * where you are: it hides far landmarks) or back on. Returns what it was.
     */
    public static boolean smartCull(Minecraft mc, boolean on) {
        if (!cullLooked) {
            cullLooked = true;
            try {
                smartCull = Minecraft.class.getDeclaredField("smartCull");
                smartCull.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                smartCull = null;
            }
        }
        if (smartCull == null) return true;
        try {
            boolean was = smartCull.getBoolean(mc);
            smartCull.setBoolean(mc, on);
            return was;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    public static String describe(Minecraft mc) {
        return "visible=" + visibleSections(mc) + " field=" + (visible == null ? "?" : visible.getName()) + " frames=" + ShotCamera.frames + " allCompiled=" + allCompiled(mc) + " smartCullField=" + (smartCull != null);
    }
}
