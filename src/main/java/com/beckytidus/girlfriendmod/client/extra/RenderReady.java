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
    /**
     * Has the chunks from (cx0, cz0) to (cx1, cz1) drawn again (only those near you: the rest are drawn fresh when you
     * get there): each section told "a block here changed", the same way the game does when a block is placed.
     */
    public static void redraw(net.minecraft.client.Minecraft mc, int cx0, int cz0, int cx1, int cz1) {
        if (mc.level == null || mc.player == null) return;
        int pcx = mc.player.blockPosition().getX() >> 4, pcz = mc.player.blockPosition().getZ() >> 4, r = mc.options.getEffectiveRenderDistance() + 1;
        int sy0 = mc.level.getMinY() >> 4, sy1 = (mc.level.getMaxY() - 1) >> 4;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int cx = Math.max(cx0, pcx - r); cx <= Math.min(cx1, pcx + r); cx++)
            for (int cz = Math.max(cz0, pcz - r); cz <= Math.min(cz1, pcz + r); cz++)
                for (int sy = sy0; sy <= sy1; sy++) {
                    pos.set(cx * 16 + 8, sy * 16 + 8, cz * 16 + 8);
                    var st = mc.level.getBlockState(pos);
                    mc.level.sendBlockUpdated(pos, st, st, 0);
                }
        redraws++;
    }


    private static java.lang.reflect.Field visible;
    private static boolean looked;
    private static int lastCount = -2, lastChunks = -2;
    private static long stableSinceFrame;

    private RenderReady() {
    }

    private static java.lang.reflect.Method sodiumInstance, sodiumVisible;
    private static boolean sodiumLooked;

    /** Sodium's own count of sections in view (it keeps its own list; the game's stays empty), or -2 without Sodium. */
    static int sodiumVisible() {
        if (!sodiumLooked) {
            sodiumLooked = true;
            try {
                Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
                sodiumInstance = c.getMethod("instanceNullable");
                sodiumVisible = c.getMethod("getVisibleChunkCount");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                sodiumInstance = null;
            }
        }
        if (sodiumInstance == null) return -2;
        try {
            Object r = sodiumInstance.invoke(null);
            return r == null ? -1 : (Integer) sodiumVisible.invoke(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /** How many sections are in view right now (-1 if it can't be told). */
    public static int visibleSections(Minecraft mc) {
        int s = sodiumVisible();
        if (s != -2) return s;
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
        // (only those round the camera: far off, your game keeps taking chunks in and dropping them as you move, and
        // that count never settled on a slow machine, so a picture always waited its longest)
        int chunks = chunksNear(mc, 6);
        if (n != lastCount || chunks != lastChunks) {
            lastCount = n;
            lastChunks = chunks;
            stableSinceFrame = now;
        }
        if (now - fromFrame < minFrames) { why = "frames " + (now - fromFrame) + "/" + minFrames; return false; }
        if (n >= 0 && now - stableSinceFrame < 20) { why = "inView changing (" + n + ", chunks " + chunks + ")"; return false; }
        // (and every chunk that came in has its light: until then your game doesn't draw it at all, nor anyone standing
        // in it - half a landmark, and the two of you gone)
        if (!lightDone(mc)) { why = "light"; return false; }
        if (!allCompiled(mc)) { why = "building"; return false; }
        why = "ready";
        return true;
    }

    /** How many chunks within r of the camera your game has. */
    static int chunksNear(Minecraft mc, int r) {
        if (mc.level == null) return 0;
        net.minecraft.world.phys.Vec3 c = ShotCamera.active ? ShotCamera.pos : mc.player != null ? mc.player.position() : null;
        if (c == null) return 0;
        int cx = net.minecraft.util.Mth.floor(c.x) >> 4, cz = net.minecraft.util.Mth.floor(c.z) >> 4, n = 0;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if (mc.level.getChunkSource().getChunk(cx + dx, cz + dz, false) != null) n++;
        return n;
    }

    /** For tests: why the last {@link #ready} call said no (or "ready"). */
    public static volatile String why = "";


    private static java.lang.reflect.Method chunkLit;
    private static boolean chunkLitLooked;

    /** How many chunks within r of (x, z) your game has but hasn't lit yet (so doesn't draw); 0 if that can't be told. */
    public static int unlitAround(Minecraft mc, double x, double z, int r) {
        if (mc.level == null) return 0;
        if (!chunkLitLooked) {
            chunkLitLooked = true;
            for (var m : net.minecraft.world.level.chunk.LevelChunk.class.getMethods())
                if (m.getParameterCount() == 0 && m.getReturnType() == boolean.class && m.getName().toLowerCase(java.util.Locale.ROOT).contains("lightready")) chunkLit = m;
        }
        if (chunkLit == null) return 0;
        int cx = net.minecraft.util.Mth.floor(x) >> 4, cz = net.minecraft.util.Mth.floor(z) >> 4, n = 0;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                var ch = mc.level.getChunkSource().getChunk(cx + dx, cz + dz, false);
                if (ch == null) continue;
                try {
                    if (!(Boolean) chunkLit.invoke(ch)) n++;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        return n;
    }

    private static java.lang.reflect.Method lightQueue;
    private static boolean lightLooked;

    /** Your game has no chunk light still waiting to be worked out (true if that can't be told). */
    public static boolean lightDone(Minecraft mc) {
        if (mc.level == null) return true;
        if (!lightLooked) {
            lightLooked = true;
            try {
                lightQueue = mc.level.getClass().getMethod("isLightUpdateQueueEmpty");
            } catch (ReflectiveOperationException | RuntimeException e) {
                lightQueue = null;
            }
        }
        if (lightQueue == null) return true;
        try {
            return (Boolean) lightQueue.invoke(mc.level);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    private static java.lang.reflect.Field graphField;
    private static java.lang.reflect.Method graphInvalidate;
    private static boolean graphLooked;
    /** For tests: times the list of what's in view was thrown away to be worked out again from scratch. */
    public static volatile int graphResets;

    /**
     * Has the game work out again, from scratch, which sections are in view (its "occlusion graph"). It only does
     * that by itself when the camera moves into another section; when the camera is switched to something else (a
     * picture lens, a selfie) or the "only what's seen through gaps" shortcut is turned on or off, the old list can stay
     * and leave buildings out of the picture: chunks missing until you walked a bit.
     */
    public static void resetView(Minecraft mc) {
        if (!graphLooked) {
            graphLooked = true;
            try {
                for (Class<?> c = mc.levelRenderer.getClass(); c != null && graphField == null; c = c.getSuperclass())
                    for (var f : c.getDeclaredFields())
                        if (f.getType().getSimpleName().contains("OcclusionGraph")) {
                            f.setAccessible(true);
                            graphField = f;
                            graphInvalidate = f.getType().getMethod("invalidate");
                            break;
                        }
            } catch (ReflectiveOperationException | RuntimeException e) {
                graphField = null;
            }
        }
        if (graphField == null || graphInvalidate == null) return;
        try {
            Object g = graphField.get(mc.levelRenderer);
            if (g != null) {
                graphInvalidate.invoke(g);
                graphResets++;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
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
        return "visible=" + visibleSections(mc) + " field=" + (sodiumVisible() != -2 ? "sodium" : visible == null ? "?" : visible.getName())
            + " flawless=" + (FlawlessFrames.available() ? (FlawlessFrames.isOn() ? "on" : "off") : "none") + " light=" + (lightLooked && lightQueue == null ? "?" : lightDone(mc) ? "done" : "waiting") + " frames=" + ShotCamera.frames + " allCompiled=" + allCompiled(mc) + " smartCullField=" + (smartCull != null) + " " + distances(mc);
    }
}
