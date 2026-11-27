package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The hand on the table, synced to everyone nearby so the cards show on the felt:
 * "phase|bet|herBet|role|dealer cards|your cards|her cards|message", cards like "AS,10H,??" (?? = face down).
 * Empty when nobody's playing.
 */
public class BlackjackTableBlockEntity extends BlockEntity {
    public String hand = "";

    public BlackjackTableBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.BLACKJACK_TABLE_BLOCK_ENTITY, pos, state);
    }

    public void setHand(String value) {
        if (value.equals(hand)) return;
        hand = value;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        hand = input.getStringOr("Hand", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Hand", hand);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
