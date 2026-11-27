package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Right-click to sew clothes for her (the screen is client-side; sewing is checked on the server). */
public class SewingTableBlock extends Block {
    /** Set by the client entrypoint: opens the sewing screen. */
    public static Runnable openScreen = () -> {
    };

    public SewingTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) openScreen.run();
        return InteractionResult.SUCCESS;
    }
}
