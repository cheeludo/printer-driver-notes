package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Furniture with an inventory: the fridge (3 rows) and the love letter drawer (1 row). */
public class StorageBlock extends FurnitureBlock implements EntityBlock {
    public final int rows;
    private final SoundEvent openSound;

    public StorageBlock(Properties properties, int rows, SoundEvent openSound, double[]... boxes) {
        super(properties, false, false, null, boxes);
        this.rows = rows;
        this.openSound = openSound;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StorageBlockEntity be) {
            player.openMenu(be);
            if (openSound != null) level.playSound(null, pos, openSound, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
        return InteractionResult.SUCCESS;
    }
}
