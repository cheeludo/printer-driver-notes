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
 * Which photo (file name in Pictures/MinecraftMod/Photos or Selfies) the frame shows, and which piece of it when the
 * photo is spread over a whole wall of frames.
 */
public class PhotoFrameBlockEntity extends BlockEntity {
    public String photo = "";
    /** A photo spread over a wall of frames (like map art): the wall is tileW x tileH frames, this one is column tileX, row tileY from the top left. */
    public int tileW = 1, tileH = 1, tileX, tileY;

    public PhotoFrameBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.PHOTO_FRAME_BLOCK_ENTITY, pos, state);
    }

    public void setPhoto(String name) {
        setPhoto(name, 1, 1, 0, 0);
    }

    public void setPhoto(String name, int w, int h, int x, int y) {
        tileW = w;
        tileH = h;
        tileX = x;
        tileY = y;
        photo = name == null ? "" : name;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        photo = input.getStringOr("Photo", "");
        tileW = Math.max(1, input.getIntOr("TileW", 1));
        tileH = Math.max(1, input.getIntOr("TileH", 1));
        tileX = input.getIntOr("TileX", 0);
        tileY = input.getIntOr("TileY", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Photo", photo);
        output.putInt("TileW", tileW);
        output.putInt("TileH", tileH);
        output.putInt("TileX", tileX);
        output.putInt("TileY", tileY);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    /**
     * Puts a photo on the frame at {@code pos} and, if it's part of a rectangle of frames on the same wall facing the
     * same way, spreads it over the whole rectangle (each frame shows its piece). Returns how many frames it covers.
     */
    public static int spread(net.minecraft.world.level.Level level, BlockPos pos, String name) {
        BlockState st = level.getBlockState(pos);
        if (!st.hasProperty(PhotoFrameBlock.FACING)) return 0;
        net.minecraft.core.Direction facing = st.getValue(PhotoFrameBlock.FACING);
        net.minecraft.core.Direction right = facing.getCounterClockWise(); // your right, looking at it
        // every frame joined to this one on the wall (up to 12 x 12)
        java.util.Set<BlockPos> wall = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        todo.add(pos);
        wall.add(pos);
        while (!todo.isEmpty() && wall.size() < 144) {
            BlockPos q = todo.poll();
            for (BlockPos n : new BlockPos[]{q.relative(right), q.relative(right.getOpposite()), q.above(), q.below()}) {
                if (wall.contains(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (!(ns.getBlock() instanceof PhotoFrameBlock) || ns.getValue(PhotoFrameBlock.FACING) != facing) continue;
                wall.add(n.immutable());
                todo.add(n.immutable());
            }
        }
        int minC = Integer.MAX_VALUE, maxC = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (BlockPos q : wall) {
            int c = q.getX() * right.getStepX() + q.getZ() * right.getStepZ();
            minC = Math.min(minC, c);
            maxC = Math.max(maxC, c);
            minY = Math.min(minY, q.getY());
            maxY = Math.max(maxY, q.getY());
        }
        int w = maxC - minC + 1, h = maxY - minY + 1;
        if (wall.size() != w * h) {
            // not a full rectangle: just this frame
            if (level.getBlockEntity(pos) instanceof PhotoFrameBlockEntity f) f.setPhoto(name);
            return 1;
        }
        for (BlockPos q : wall) {
            int c = q.getX() * right.getStepX() + q.getZ() * right.getStepZ();
            if (level.getBlockEntity(q) instanceof PhotoFrameBlockEntity f) f.setPhoto(name, w, h, c - minC, maxY - q.getY());
        }
        return wall.size();
    }
}
