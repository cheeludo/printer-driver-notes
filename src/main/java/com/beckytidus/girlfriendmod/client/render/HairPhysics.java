package com.beckytidus.girlfriendmod.client.render;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A little life in how she moves: the long hair down her back swings like a pendulum on a spring (it trails behind when
 * she walks or runs, lifts when she falls, swings out when she turns) and she squashes a bit when she lands and
 * stretches when she jumps. All on your screen only; the numbers go into her render state each frame.
 */
@Environment(EnvType.CLIENT)
public final class HairPhysics {
    private static final class Spring {
        float last = -1;
        Vec3 pos;
        float yaw;
        float vy;
        boolean onGround = true;
        float angX, velX, angZ, velZ;
        float squash, squashVel;
    }

    private static final Map<GirlFriendEntity, Spring> STATE = new WeakHashMap<>();

    /** Switch it all off (for tests). */
    public static boolean enabled = true;

    private HairPhysics() {
    }

    public static void update(GirlFriendEntity e, GirlfriendRenderState state, float now, float partialTick) {
        Spring s = STATE.computeIfAbsent(e, k -> new Spring());
        Vec3 pos = e.getPosition(partialTick);
        float yaw = e.yBodyRot;
        if (!enabled || s.last < 0 || s.pos == null) {
            s.last = now;
            s.pos = pos;
            s.yaw = yaw;
            s.onGround = e.onGround();
            state.hairSwingX = state.hairSwingZ = state.landSquash = 0;
            return;
        }
        float dt = Math.clamp(now - s.last, 0f, 3f);
        s.last = now;
        if (dt <= 0.0001f) {
            write(s, state);
            return;
        }
        Vec3 v = pos.subtract(s.pos).scale(1.0 / dt);
        s.pos = pos;
        if (v.lengthSqr() > 4) v = Vec3.ZERO;                // teleported: no whiplash
        double ry = Math.toRadians(yaw);
        float forward = (float) (-Math.sin(ry) * v.x + Math.cos(ry) * v.z);
        float side = (float) (Math.cos(ry) * v.x + Math.sin(ry) * v.z);
        float turn = net.minecraft.util.Mth.wrapDegrees(yaw - s.yaw) / dt;
        s.yaw = yaw;
        boolean ground = e.onGround();
        boolean riding = e.isPassenger() || e.isInInteraction();
        if (ground && !s.onGround && s.vy < -0.18f && !riding) {
            s.squashVel += Math.min(0.06f, -s.vy * 0.12f);     // landing: a little squash, and the hair bounces
            s.velX += Math.min(0.18f, -s.vy * 0.25f);
        } else if (!ground && s.onGround && v.y > 0.15 && !riding) {
            s.squashVel -= 0.035f;                             // jumping: a little stretch
        }
        s.onGround = ground;
        s.vy = (float) v.y;
        // where the hair wants to hang right now (radians: + = the ends swing back away from her)
        float targetX = Math.clamp(forward * 2.4f, -0.15f, 0.65f) + Math.clamp((float) -v.y * 1.8f, -0.25f, 0.75f);
        float targetZ = Math.clamp(-turn * 0.018f + side * 1.2f, -0.4f, 0.4f);
        if (riding) {
            targetX *= 0.3f;
            targetZ *= 0.3f;
        }
        // springy, a little bouncy (under-damped), stepped in small pieces so it stays steady at any frame rate
        float left = dt;
        while (left > 0) {
            float h = Math.min(0.25f, left);
            left -= h;
            s.velX += (0.32f * (targetX - s.angX) - 0.22f * s.velX) * h;
            s.angX += s.velX * h;
            s.velZ += (0.30f * (targetZ - s.angZ) - 0.20f * s.velZ) * h;
            s.angZ += s.velZ * h;
            s.squashVel += (-0.55f * s.squash - 0.32f * s.squashVel) * h;
            s.squash += s.squashVel * h;
        }
        s.angX = Math.clamp(s.angX, -0.12f, 1.1f);
        s.angZ = Math.clamp(s.angZ, -0.6f, 0.6f);
        s.squash = Math.clamp(s.squash, -0.08f, 0.12f);
        write(s, state);
    }

    private static void write(Spring s, GirlfriendRenderState state) {
        state.hairSwingX = s.angX;
        state.hairSwingZ = s.angZ;
        state.landSquash = s.squash;
    }

    /** Test hook: give her a push as if she just landed hard. */
    public static void testLanding(GirlFriendEntity e) {
        Spring s = STATE.get(e);
        if (s != null) {
            s.squashVel += 0.06f;
            s.velX += 0.18f;
        }
    }

    public static float[] testState(GirlFriendEntity e) {
        Spring s = STATE.get(e);
        return s == null ? null : new float[]{s.angX, s.angZ, s.squash};
    }
}
