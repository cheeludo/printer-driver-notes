package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A little payphone: a fast travel stop. Right-click it for the travel map (every payphone in your world on a mini 3D
 * model of it: pick one and you're there). One goes up by itself at every place; place your own anywhere.
 */
public class PayphoneBlock extends FurnitureBlock {
    public PayphoneBlock(Properties p) {
        super(p, false, false, null, new double[]{4, 0, 5, 12, 16, 11});
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1.8f);
            com.beckytidus.girlfriendmod.city.FastTravel.open(sp);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide() || level.getServer() == null) return;
        com.beckytidus.girlfriendmod.city.FastTravel.added(level.getServer(), pos, "Payphone " + pos.getX() + ", " + pos.getZ());
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getServer() != null) com.beckytidus.girlfriendmod.city.FastTravel.removed(level.getServer(), pos);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
