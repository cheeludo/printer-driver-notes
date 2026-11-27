package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Car keys: right-click the ground to park your car there (facing the way you look). */
public class CarKeysItem extends Item {
    public CarKeysItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        CarEntity car = new CarEntity(EntityRegistry.CAR, level);
        float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot();
        car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        car.setYHeadRot(yaw);
        car.yBodyRot = yaw;
        DyeColor c = ctx.getItemInHand().get(DataComponents.BASE_COLOR);
        if (c != null) car.setColor(c);
        if (!level.noCollision(car)) return InteractionResult.FAIL;
        level.addFreshEntity(car);
        level.playSound(null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 1f, 1.4f);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
