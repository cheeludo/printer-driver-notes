package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The slot machine and the roulette table: right-click to play (the screen is a small panel, so you still see the room and chat). */
public final class CasinoBlocks {
    private CasinoBlocks() {
    }

    /** Client hooks: open the game's screen ("slots" / "wheel") at a spot. */
    public static java.util.function.BiConsumer<String, BlockPos> openScreen = (game, pos) -> {
    };

    public static class SlotMachine extends FurnitureBlock implements EntityBlock {
        public SlotMachine(Properties p) {
            super(p, false, true, null, new double[]{1, 0, 2, 15, 16, 14});
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) openScreen.accept("slots", pos);
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CasinoBlockEntity(pos, state);
        }
    }

    public static class RouletteTable extends FurnitureBlock implements EntityBlock {
        public RouletteTable(Properties p) {
            super(p, false, true, null, new double[]{0, 0, 0, 16, 14, 16});
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) openScreen.accept("wheel", pos);
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CasinoBlockEntity(pos, state);
        }
    }
}
