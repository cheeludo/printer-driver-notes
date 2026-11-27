package com.beckytidus.girlfriendmod.mixin;

import com.beckytidus.girlfriendmod.util.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Winter on the in-game calendar: it snows wherever it would rain (but rivers and oceans don't freeze over). */
@Mixin(Biome.class)
public abstract class BiomeSeasonMixin {
    @Inject(method = "coldEnoughToSnow(Lnet/minecraft/core/BlockPos;I)Z", at = @At("HEAD"), cancellable = true)
    private void girlfriendMod$winterSnow(BlockPos pos, int seaLevel, CallbackInfoReturnable<Boolean> cir) {
        if (Seasons.winter && !Seasons.BYPASS.get()) cir.setReturnValue(true);
    }

    @Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z", at = @At("HEAD"), cancellable = true)
    private void girlfriendMod$noWinterIce(LevelReader level, BlockPos pos, boolean mustBeAtEdge, CallbackInfoReturnable<Boolean> cir) {
        if (!Seasons.winter || Seasons.BYPASS.get()) return;
        Seasons.BYPASS.set(true);
        try {
            if (!((Biome) (Object) this).coldEnoughToSnow(pos, level.getSeaLevel())) cir.setReturnValue(false);
        } finally {
            Seasons.BYPASS.set(false);
        }
    }
}
