package com.beckytidus.girlfriendmod.mixin.player;

import com.beckytidus.girlfriendmod.client.interaction.InteractionClient;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person during an interaction: put the camera where your animated head is (lying in bed, sitting...). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    public abstract boolean isDetached();

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float getCameraEntityPartialTicks(DeltaTracker deltaTracker);

    @Inject(method = "update(Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"), require = 0)
    private void girlfriendMod$interactionEye(DeltaTracker deltaTracker, CallbackInfo ci) {
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.frames++;
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.cull(Minecraft.getInstance());
        if (com.beckytidus.girlfriendmod.client.extra.ShotCamera.active) {
            setRotation(com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw, com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch);
            setPosition(com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos);
            return;
        }
        if (isDetached()) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.getCameraEntity() != player) return; // another camera (selfie lens...) is in charge
        GirlFriendEntity gf = InteractionClient.current(mc);
        if (gf == null) return;
        InteractionDef def = GirlfriendContent.interaction(gf.getInteractionId());
        InteractionDef.Stage stage = def == null ? null : def.stage(gf.getInteractionStage());
        if (stage == null) return;
        if (stage.eye == null) {
            // no eye offset: your own eyes, but never inside her head or body (lying under her, kissing, cuddling)
            Vec3 now = player.getEyePosition(getCameraEntityPartialTicks(deltaTracker));
            Vec3 moved = herUpright(def, stage) ? clearOfHer(gf, now, getCameraEntityPartialTicks(deltaTracker)) : now;
            if (moved != now) setPosition(moved);
            return;
        }
        float pt = getCameraEntityPartialTicks(deltaTracker);
        Vec3 base = player.getPosition(pt);
        double yaw = Math.toRadians(gf.getInteractionPlayerYaw());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        float[] e = stage.eye;
        Vec3 cam = new Vec3(base.x + rx * e[0] + fx * e[2], base.y + e[1], base.z + rz * e[0] + fz * e[2]);
        setPosition(herUpright(def, stage) ? clearOfHer(gf, cam, pt) : cam);
    }

    /**
     * Keeps the first-person camera out of her model: at least a little way from her head and outside her body
     * (a capsule from her hips to her shoulders), so you see her face instead of the inside of it.
     */
    /** Her head and body are only where her entity says when she's sitting or standing (not lying down in bed). */
    private static boolean herUpright(InteractionDef def, InteractionDef.Stage stage) {
        String a = (def.id + " " + (stage.girlfriendAnimation == null ? "" : stage.girlfriendAnimation)).toLowerCase(java.util.Locale.ROOT);
        return !(a.contains("bed") || a.contains("lie") || a.contains("lay") || a.contains("sleep") || a.contains("nap") || a.contains("spoon") || a.contains("on_back"));
    }

    private static Vec3 clearOfHer(GirlFriendEntity gf, Vec3 cam, float pt) {
        Vec3 feet = gf.getPosition(pt);
        float sc = gf.getScale();
        Vec3 head = gf.getEyePosition(pt);
        double minHead = 0.5 * sc;
        Vec3 d = cam.subtract(head);
        if (d.lengthSqr() < minHead * minHead) {
            Vec3 dir = d.lengthSqr() < 1e-6 ? new Vec3(0, -0.3, 1).normalize() : d.normalize();
            cam = head.add(dir.scale(minHead));
        }
        // the body: a capsule from hips to shoulders
        double y0 = feet.y + 0.72 * sc, y1 = feet.y + 1.38 * sc, r = 0.42 * sc;
        double cy = Math.max(y0, Math.min(y1, cam.y));
        Vec3 axis = new Vec3(feet.x, cy, feet.z);
        Vec3 off = cam.subtract(axis);
        if (off.lengthSqr() < r * r) {
            Vec3 dir = off.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : off.normalize();
            cam = axis.add(dir.scale(r));
        }
        return cam;
    }
}
