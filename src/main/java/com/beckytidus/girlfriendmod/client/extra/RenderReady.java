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
    /** For tests: times a finished build asked your game to draw its chunks again. */
    public static volatile int redraws;
    private static java.lang.reflect.Method dirty;
    private static boolean dirtyLooked;
    /** For tests: what the renderer offers for marking sections to draw again. */
    public static volatile String dirtyMethod = "";

    /**
     * Has the chunks from (cx0, cz0) to (cx1, cz1) drawn again (only those near you: the rest are drawn fresh when you
     * get there). Uses the renderer's own "this section changed" (looked up by its shape, as names move between versions).
     */
    public static void redraw(net.minecraft.client.Minecraft mc, int cx0, int cz0, int cx1, int cz1) {
        if (mc.level == null || mc.player == null) return;
        if (!dirtyLooked) {
            dirtyLooked = true;
            java.lang.reflect.Method best = null;
            StringBuilder seen = new StringBuilder();
            for (Class<?> c = mc.levelRenderer.getClass(); c != null && c != Object.class; c = c.getSuperclass())
                for (var m : c.getDeclaredMethods()) {
                    var ps = m.getParameterTypes();
                    if (ps.length != 3 || ps[0] != int.class || ps[1] != int.class || ps[2] != int.class || m.getReturnType() != void.class) continue;
                    String n = m.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!n.contains("dirty")) continue;
                    seen.append(m.getName()).append(' ');
                    // the plain one (not "with neighbours"), else any
                    if (best == null || !n.contains("neighbo")) best = m;
                }
            if (best != null) {
                best.setAccessible(true);
                dirty = best;
            }
            dirtyMethod = (best == null ? "none" : best.getName()) + " of [" + seen.toString().trim() + "]";
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[render] section redraw: {}", dirtyMethod);
        }
        if (dirty == null) return;
        int pcx = mc.player.blockPosition().getX() >> 4, pcz = mc.player.blockPosition().getZ() >> 4, r = mc.options.getEffectiveRenderDistance() + 1;
        int sy0 = mc.level.getMinY() >> 4, sy1 = (mc.level.getMaxY() - 1) >> 4;
        try {
            for (int cx = Math.max(cx0, pcx - r); cx <= Math.min(cx1, pcx + r); cx++)
                for (int cz = Math.max(cz0, pcz - r); cz <= Math.min(cz1, pcz + r); cz++)
                    for (int sy = sy0; sy <= sy1; sy++) dirty.invoke(mc.levelRenderer, cx, sy, cz);
            redraws++;
        } catch (ReflectiveOperationException | RuntimeException e) {
            dirty = null;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[render] section redraw failed", e);
        }
    }


    private static java.lang.reflect.Field visible;
    private static boolean looked;
    private static int lastCount = -2, lastChunks = -2;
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
        // (and the chunks round you have all arrived: their number has stopped growing)
        int chunks = mc.level == null ? 0 : mc.level.getChunkSource().getLoadedChunksCount();
        if (n != lastCount || chunks != lastChunks) {
            lastCount = n;
            lastChunks = chunks;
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

    /** How big the renderer's view of the world is (sections across), for the test log. */
    public static String viewArea(Minecraft mc) {
        try {
            for (Class<?> c = mc.levelRenderer.getClass(); c != null; c = c.getSuperclass())
                for (var f : c.getDeclaredFields()) {
                    if (!f.getType().getSimpleName().equals("ViewArea")) continue;
                    f.setAccessible(true);
                    Object va = f.get(mc.levelRenderer);
                    if (va == null) return "viewArea=none";
                    StringBuilder sb = new StringBuilder("viewArea");
                    for (var g : va.getClass().getDeclaredFields()) {
                        if (g.getType() != int.class) continue;
                        g.setAccessible(true);
                        sb.append(' ').append(g.getName()).append('=').append(g.getInt(va));
                    }
                    return sb.toString();
                }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "viewArea=? " + e;
        }
        return "viewArea=?";
    }

    /** The renderer's distances (render distance, fog...), for the test log. */
    public static String distances(Minecraft mc) {
        StringBuilder sb = new StringBuilder("effective=" + mc.options.getEffectiveRenderDistance());
        for (Object o : new Object[]{mc.gameRenderer, mc.levelRenderer}) {
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass())
                for (var f : c.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    if (f.getType() != float.class && f.getType() != int.class && f.getType() != double.class) continue;
                    String n = f.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!(n.contains("dist") || n.contains("fog") || n.contains("depth") || n.contains("far"))) continue;
                    try {
                        f.setAccessible(true);
                        sb.append(' ').append(c.getSimpleName()).append('.').append(f.getName()).append('=').append(f.get(o));
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
        }
        return sb.toString();
    }

    public static String describe(Minecraft mc) {
        return "visible=" + visibleSections(mc) + " field=" + (visible == null ? "?" : visible.getName()) + " frames=" + ShotCamera.frames + " allCompiled=" + allCompiled(mc) + " smartCullField=" + (smartCull != null) + " " + distances(mc);
    }
}
