package com.beckytidus.girlfriendmod.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Furniture placed after a middle-click copy comes out in the copied colour and wood (see StyleCopy). */
@Mixin(BlockItem.class)
public abstract class BlockItemStyleMixin {
    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
    private void girlfriend$applyStyle(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        BlockState st = cir.getReturnValue();
        if (st == null || context.getPlayer() == null) return;
        BlockState styled = com.beckytidus.girlfriendmod.util.StyleCopy.apply(context.getPlayer(), st);
        if (styled != st) cir.setReturnValue(styled);
    }
}
