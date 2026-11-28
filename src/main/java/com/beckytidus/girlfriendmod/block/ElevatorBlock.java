package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Elevator pad: put one on each floor in the same spot (straight above each other). Right-click it to ride up to the
 * next pad, sneak + right-click to go down. She comes along if she's with you. The city's skyscrapers have them in the
 * lobby and on the top floors.
 */
public class ElevatorBlock extends Block {
    public static final int RANGE = 320;

    public ElevatorBlock(Properties properties) {
        super(properties);
    }

    /** The next pad above (up) or below (down) this one, or null. */
    public static BlockPos next(Level level, BlockPos from, boolean up) {
        int step = up ? 1 : -1;
        for (int d = 2; d <= RANGE; d++) {
            BlockPos p = from.offset(0, step * d, 0);
            if (p.getY() < level.getMinY() || p.getY() > level.getMaxY()) return null;
            if (level.getBlockState(p).getBlock() instanceof ElevatorBlock) return p;
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ride((ServerLevel) level, (ServerPlayer) player, pos, !player.isShiftKeyDown());
        return InteractionResult.SUCCESS;
    }

    /** Takes the player (and her, if she's close by) to the next pad. Returns false if there's no pad that way. */
    public static boolean ride(ServerLevel level, ServerPlayer player, BlockPos pad, boolean up) {
        BlockPos to = next(level, pad, up);
        if (to == null) {
            player.sendSystemMessage(Component.literal(up ? "This is the top floor. Sneak + right-click to go down." : "This is the bottom floor.").withColor(0xB8A8B8), true);
            return false;
        }
        int floors = Math.abs(to.getY() - pad.getY());
        level.playSound(null, pad, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 1.6f);
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(6),
            g -> player.getUUID().equals(g.getOwnerUUID()) && !g.isInInteraction() && !g.isSitting())) {
            g.teleportTo(to.getX() + 0.5 + 0.8, to.getY() + 1, to.getZ() + 0.5);
            g.getNavigation().stop();
        }
        player.teleportTo(level, to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
        level.playSound(null, to, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 2.0f);
        player.sendSystemMessage(Component.literal((up ? "Up " : "Down ") + floors + " blocks · " + (next(level, to, true) != null ? "right-click for higher" : "top floor")
            + (next(level, to, false) != null ? " · sneak to go down" : "")).withColor(0xFF9FD0), true);
        return true;
    }
}
