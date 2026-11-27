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

/** Which photo (file name in Pictures/MinecraftMod/Photos or Selfies) the frame shows. */
public class PhotoFrameBlockEntity extends BlockEntity {
    public String photo = "";

    public PhotoFrameBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.PHOTO_FRAME_BLOCK_ENTITY, pos, state);
    }

    public void setPhoto(String name) {
        photo = name == null ? "" : name;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        photo = input.getStringOr("Photo", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Photo", photo);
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
