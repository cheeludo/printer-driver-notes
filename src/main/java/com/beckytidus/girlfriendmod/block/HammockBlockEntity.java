package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there so the whole hammock can be drawn from its origin. */
public class HammockBlockEntity extends BlockEntity {
    public HammockBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.HAMMOCK_BLOCK_ENTITY, pos, state);
    }
}
