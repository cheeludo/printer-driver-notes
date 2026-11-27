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
 * The slot machine's / roulette table's last result, synced so everyone sees the reels or the wheel spin:
 * "slots|a,b,c|bet|pays" or "wheel|n|kind,pick|bet|pays"; {@link #seq} goes up with every spin.
 */
public class CasinoBlockEntity extends BlockEntity {
    public String result = "";
    public int seq;
    /** Server: no new spin until this game time. */
    public long busyUntil;

    public CasinoBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.CASINO_BLOCK_ENTITY, pos, state);
    }

    public void show(String value) {
        seq++;
        result = value;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** The result split up (empty array = nothing spun yet). */
    public String[] parts() {
        return result.isEmpty() ? new String[0] : result.split("\\|", -1);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        result = input.getStringOr("Result", "");
        seq = input.getIntOr("Seq", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Result", result);
        output.putInt("Seq", seq);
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
