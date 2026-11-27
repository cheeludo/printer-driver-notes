package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Her jukebox: right-click to pick one of your own songs (config/girlfriend-mod/music). */
public class MusicBoxBlock extends FurnitureBlock {
    /** Client hook: open the jukebox screen for this spot. */
    public static java.util.function.Consumer<BlockPos> openScreen = pos -> {
    };

    public MusicBoxBlock(Properties properties) {
        super(properties, false, true, null, new double[]{1, 0, 3, 15, 16, 13});
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) { // sneak: slow dance with her to the music
            var gf = com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(level, player, 10);
            if (gf != null) {
                if (level.isClientSide()) FurnitureBlock.openDance.accept(gf);
                return InteractionResult.SUCCESS;
            }
        }
        if (level.isClientSide()) openScreen.accept(pos);
        return InteractionResult.SUCCESS;
    }
}
