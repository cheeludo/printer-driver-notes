package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A speaker, subwoofer or wall TV: only here so they can be drawn moving (cones pumping, the TV's visualizer). */
public class HifiOutputBlockEntity extends BlockEntity {
    public HifiOutputBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.HIFI_OUTPUT_BLOCK_ENTITY, pos, state);
    }
}
