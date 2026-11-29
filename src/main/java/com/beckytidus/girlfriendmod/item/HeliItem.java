package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.entity.HeliEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** A helicopter in your pocket: right-click the ground to park it there (nose pointing the way you look). */
public class HeliItem extends Item {
    public HeliItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        HeliEntity jet = new HeliEntity(EntityRegistry.HELI, level);
        float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot();
        jet.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        jet.setYHeadRot(yaw);
        jet.yBodyRot = yaw;
        if (!level.noCollision(jet)) return InteractionResult.FAIL;
        level.addFreshEntity(jet);
        level.playSound(null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 1f, 0.8f);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
