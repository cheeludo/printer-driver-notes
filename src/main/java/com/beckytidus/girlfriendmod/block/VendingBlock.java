package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A glowing drinks machine: right-click for a free drink from the bar menu (one every few seconds). */
public class VendingBlock extends FurnitureBlock {
    private static final java.util.Map<java.util.UUID, Long> LAST = new java.util.HashMap<>();
    public static int served;

    public VendingBlock(Properties properties, double[]... boxes) {
        super(properties, false, false, null, boxes);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        long now = level.getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 60) return InteractionResult.SUCCESS;
        LAST.put(player.getUUID(), now);
        var drinks = com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS;
        ItemStack st = new ItemStack(drinks.get(level.getRandom().nextInt(drinks.size())));
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, st);
        var front = state.hasProperty(FACING) ? state.getValue(FACING).getOpposite() : net.minecraft.core.Direction.NORTH;
        drop.setDeltaMovement(front.getStepX() * 0.12, 0.1, front.getStepZ() * 0.12);
        level.addFreshEntity(drop);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.6f);
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.5f, 1.4f);
        served++;
        return InteractionResult.SUCCESS;
    }
}
