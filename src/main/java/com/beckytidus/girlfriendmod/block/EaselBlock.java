package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Her easel. STAGE is how far along the painting on it is: 0 blank, 1 sketched, 2 half painted, 3 finished.
 * She paints in front of it (one session a day); right-click it to see how it's going.
 */
public class EaselBlock extends FurnitureBlock {
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);

    public EaselBlock(Properties properties) {
        super(properties, false, false, null, new double[]{2, 0, 8, 14, 16, 13});
        registerDefaultState(defaultBlockState().setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGE);
    }

    /** Where she stands to paint: in front of the canvas. */
    public static BlockPos painterSpot(BlockPos easel, BlockState state) {
        return easel.relative(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        int stage = state.getValue(STAGE);
        GirlFriendEntity gf = nearestGirlfriend(level, player, 24);
        String name = gf != null ? gf.getDisplayNameForChat() : "Her";
        String msg = switch (stage) {
            case 0 -> "A blank canvas. " + name + " will start a new painting soon~";
            case 1 -> name + "'s painting: just a pencil sketch so far (1/3). No peeking!";
            case 2 -> name + "'s painting: half painted (2/3). It's looking so pretty~";
            default -> name + "'s painting is finished! ♥";
        };
        player.sendSystemMessage(Component.literal("🎨 " + msg).withColor(0xFF9FD0));
        if (gf != null && stage > 0 && stage < 3 && gf.distanceToSqr(player) < 10 * 10)
            gf.say(gf.pick("Hey! No peeking, it's not done yet~", "*covers the canvas* It's a surprise!!", "...okay you can look a LITTLE. Do you like it so far?"));
        return InteractionResult.SUCCESS;
    }
}
