package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.block.PoolTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** The pool cue: hold right-click near the table to aim (your look direction) and draw back, let go to shoot. */
public class PoolCueItem extends Item {
    public static final int FULL_POWER_TICKS = 30;

    public PoolCueItem(Properties properties) {
        super(properties);
    }

    /** The closest pool table (its origin block entity) within reach. */
    public static PoolTableBlockEntity nearestTable(Level level, Player player) {
        PoolTableBlockEntity best = null;
        double bestD = 6 * 6;
        BlockPos c = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-7, -2, -7), c.offset(7, 2, 7))) {
            if (!(level.getBlockEntity(p) instanceof PoolTableBlockEntity be)) continue;
            double d = be.centre().distanceToSqr(player.getX(), be.centre().y, player.getZ());
            if (d < bestD) {
                bestD = d;
                best = be;
            }
        }
        return best;
    }

    public static boolean canAim(PoolTableBlockEntity be, Player player) {
        return be != null && be.state == 1 && be.turn == 0 && player.getUUID().equals(be.you);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        PoolTableBlockEntity be = nearestTable(level, player);
        if (be == null) return InteractionResult.PASS;
        if (canAim(be, player)) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp) be.use(sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return true;
        PoolTableBlockEntity be = nearestTable(level, player);
        if (be == null) return true;
        int charge = getUseDuration(stack, entity) - timeLeft;
        be.shootFromPlayer(player, Math.min(1f, charge / (float) FULL_POWER_TICKS));
        return true;
    }
}
