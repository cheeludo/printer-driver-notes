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
        if (stage == null || stage.eye == null) return;
        float pt = getCameraEntityPartialTicks(deltaTracker);
        Vec3 base = player.getPosition(pt);
        double yaw = Math.toRadians(gf.getInteractionPlayerYaw());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        float[] e = stage.eye;
        setPosition(new Vec3(base.x + rx * e[0] + fx * e[2], base.y + e[1], base.z + rz * e[0] + fz * e[2]));
    }
}
