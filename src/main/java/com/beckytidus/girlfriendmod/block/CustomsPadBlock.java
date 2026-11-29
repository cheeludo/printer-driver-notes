package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pink Customs: drive onto the pad and stop, and the customs menu opens (paint, neon underglow, horn). */
public class CustomsPadBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public CustomsPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp)
            sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("Drive your car onto the pad and stop: paint, neon and horns").withColor(0xFF7EB6), true);
        return InteractionResult.SUCCESS;
    }

    /** Is there a customs pad under (or right by) this spot? */
    public static boolean near(Level level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 0, 2)))
            if (level.getBlockState(p).getBlock() instanceof CustomsPadBlock) return true;
        return false;
    }
}
