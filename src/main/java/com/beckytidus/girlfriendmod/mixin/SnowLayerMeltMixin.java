package com.beckytidus.girlfriendmod.mixin;

import com.beckytidus.girlfriendmod.util.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After winter, snow melts again in places that are normally too warm for it. */
@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerMeltMixin {
    @Inject(method = "randomTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V",
        at = @At("HEAD"), cancellable = true)
    private void girlfriendMod$springMelt(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (Seasons.winter || random.nextInt(3) != 0) return;
        boolean cold;
        Seasons.BYPASS.set(true);
        try {
            cold = level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel());
        } finally {
            Seasons.BYPASS.set(false);
        }
        if (!cold) {
            level.removeBlock(pos, false);
            ci.cancel();
        }
    }
}
