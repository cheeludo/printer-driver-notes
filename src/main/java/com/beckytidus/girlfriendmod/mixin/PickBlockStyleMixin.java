package com.beckytidus.girlfriendmod.mixin;

import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Middle-click on furniture copies its colour and wood (see StyleCopy). */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PickBlockStyleMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handlePickItemFromBlock", at = @At("HEAD"))
    private void girlfriend$copyStyle(ServerboundPickItemFromBlockPacket packet, CallbackInfo ci) {
        if (player == null || player.level().getServer() == null || !player.level().getServer().isSameThread()) return;
        if (player.blockPosition().distSqr(packet.pos()) > 12 * 12) return;
        com.beckytidus.girlfriendmod.util.StyleCopy.picked(player, packet.pos());
    }
}
