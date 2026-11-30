package com.beckytidus.girlfriendmod.client.render;

import com.beckytidus.girlfriendmod.anim.SkirtMotion;
import com.beckytidus.girlfriendmod.client.anim.PoseApplier;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.Clothing;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Her flowing skirt, on your screen: which of her clothes flows (and how long it is), and the wind and her own
 * movement working on it each frame ({@link SkirtMotion} does the cloth). The numbers go into her render state.
 */
@Environment(EnvType.CLIENT)
public final class SkirtPhysics {
    private static final class State {
        final SkirtMotion motion = new SkirtMotion();
        float last = -1, yaw;
        Vec3 pos;
        boolean settled;
    }

    private static final Map<GirlFriendEntity, State> STATE = new WeakHashMap<>();
    /** How long each flowing skirt is (pixels down her legs) and which layer it's painted on, by texture: worked out once. */
    private static final Map<String, int[]> LENGTHS = new java.util.HashMap<>();

    /** For tests: wind forced to this (x, z, blocks a tick), or null for the real thing. */
    public static volatile float[] windOverride;
    /** Switch it off (for tests). */
    public static boolean enabled = true;

    private SkirtPhysics() {
    }

    /** The flowing skirt in this look, or null: {length in pixels, layer (0 = skin, 1 = outer), fullness x 100}. */
    public static int[] skirtOf(String signature) {
        if (signature == null || signature.isEmpty()) return null;
        int[] best = null;
        for (String enc : signature.split(";")) {
            Clothing.Piece pc = Clothing.Piece.decode(enc);
            ClothingDef d = pc == null ? null : pc.def();
            if (d == null || d.flow <= 0) continue;
            int[] len = length(d.texture);
            if (best == null || len[0] > best[0]) best = new int[]{len[0], len[1], Math.round(d.flow * 100)};
        }
        return best;
    }

    /** How far down her legs a skirt's picture reaches (the front of her right leg), and on which layer. */
    static int[] length(String texture) {
        int[] known = LENGTHS.get(texture);
        if (known != null) return known;
        int[] out = {6, 0};
        try {
            var img = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.template(texture);
            if (img != null) {
                int k = Math.max(1, img.getWidth() / 64);
                int base = rows(img, k, 20), outer = rows(img, k, 36);
                out = outer > base ? new int[]{outer, 1} : new int[]{base, 0};
                if (out[0] < 2) out[0] = 6;
            } else return out; // not loaded yet: ask again later
        } catch (Exception ignored) {
        }
        LENGTHS.put(texture, out);
        return out;
    }

    /** Rows from the top of her right leg's front (at v0) with any cloth on them, until the first bare row. */
    private static int rows(com.mojang.blaze3d.platform.NativeImage img, int k, int v0) {
        int n = 0;
        for (int row = 0; row < 12; row++) {
            boolean any = false;
            for (int u = 4; u < 8 && !any; u++)
                for (int a = 0; a < k && !any; a++) if (((img.getPixel(u * k + a, (v0 + row) * k) >>> 24) & 0xFF) > 20) any = true;
            if (!any) break;
            n++;
        }
        return n;
    }

    /** The wind where she is: a slow-turning breeze, gusty, stronger in rain, storms and up high, nearly still indoors. */
    public static Vec3 wind(Level level, BlockPos at, float time) {
        float[] o = windOverride;
        if (o != null) return new Vec3(o[0], 0, o[1]);
        double dir = time * 0.0007 + Math.sin(time * 0.00031) * 2.1;
        double strength = 0.18 + 0.08 * Math.sin(time * 0.0021);
        // gusts: a few seconds every so often
        double g = Math.sin(time * 0.013) * Math.sin(time * 0.0047 + 1.3);
        if (g > 0.55) strength += (g - 0.55) * 1.6;
        if (level.isThundering()) strength *= 2.6;
        else if (level.isRaining()) strength *= 1.7;
        strength *= Math.clamp(1 + (at.getY() - 64) / 120.0, 0.6, 2.0);
        if (!level.canSeeSky(at.above())) strength *= 0.12;
        return new Vec3(Math.cos(dir) * strength, 0, Math.sin(dir) * strength);
    }

    public static void update(GirlFriendEntity e, GirlfriendRenderState state, String look, float now, float partialTick) {
        int[] skirt = enabled ? skirtOf(look) : null;
        if (skirt == null) {
            state.skirtLength = 0;
            return;
        }
        float fullness = skirt[2] / 100f;
        state.skirtLength = skirt[0];
        state.skirtLayer = skirt[1];
        state.skirtFullness = fullness;
        State s = STATE.computeIfAbsent(e, k -> new State());
        Vec3 pos = e.getPosition(partialTick);
        float yaw = e.yBodyRot - PoseApplier.rootYaw(state.baseLayer, state.actionLayer, state.pulseLayer);
        if (!s.settled || s.last < 0 || s.pos == null) {
            s.motion.settle(fullness);
            s.settled = true;
            s.last = now;
            s.pos = pos;
            s.yaw = yaw;
            write(s, state);
            return;
        }
        float dt = Math.clamp(now - s.last, 0f, 6f);
        s.last = now;
        if (dt <= 0.0001f) {
            write(s, state);
            return;
        }
        Vec3 v = pos.subtract(s.pos).scale(1.0 / dt);
        s.pos = pos;
        if (v.lengthSqr() > 4) v = Vec3.ZERO;               // teleported
        float spin = Mth.wrapDegrees(yaw - s.yaw) / dt;
        s.yaw = yaw;
        // the air going past her: the wind, less her own movement (riding along in a car, it's the car's)
        Vec3 air = wind(e.level(), e.blockPosition(), now).subtract(v.x * 2, 0, v.z * 2);
        if (e.isPassenger() && e.getVehicle() != null) air = air.scale(0.4);
        double ry = Math.toRadians(e.yBodyRot);
        float airForward = (float) (-Math.sin(ry) * air.x + Math.cos(ry) * air.z);
        float airLeft = (float) (Math.cos(ry) * air.x + Math.sin(ry) * air.z);
        float fall = e.onGround() ? 0 : (float) -v.y;
        s.motion.step(fullness, spin, airLeft, airForward, fall, now, dt);
        write(s, state);
    }

    private static void write(State s, GirlfriendRenderState state) {
        System.arraycopy(s.motion.flare, 0, state.skirtFlare, 0, SkirtMotion.SPOKES);
        state.skirtTwist = s.motion.twist;
    }

    /** For tests: her skirt's {smallest flare, biggest flare, twist, flare at her front, left, back, right}, or null. */
    public static float[] testState(GirlFriendEntity e) {
        State s = STATE.get(e);
        if (s == null) return null;
        float[] f = s.motion.flare;
        return new float[]{s.motion.min(), s.motion.max(), s.motion.twist, f[0], f[4], f[8], f[12]};
    }
}
