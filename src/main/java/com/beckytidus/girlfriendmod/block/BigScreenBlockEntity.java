package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One panel of a big screen: on or off, which of your monitors it mirrors, and which piece of the screen it is. */
public class BigScreenBlockEntity extends BlockEntity {
    public boolean on;
    public int monitor;
    public int tileW = 1, tileH = 1, tileX, tileY;

    public BigScreenBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.BIG_SCREEN_BLOCK_ENTITY, pos, state);
    }

    private void set(boolean on, int monitor, int w, int h, int x, int y) {
        this.on = on;
        this.monitor = monitor;
        tileW = w;
        tileH = h;
        tileX = x;
        tileY = y;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /**
     * Works out the screen the panel at {@code pos} belongs to (every panel joined to it on the same wall, if they
     * make a full rectangle; otherwise it's a screen on its own) and sets every panel's piece, power and monitor.
     * Returns how many panels the screen has.
     */
    public static int layout(Level level, BlockPos pos, boolean on, int monitor) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof BigScreenBlock)) return 0;
        Direction facing = st.getValue(BigScreenBlock.FACING);
        Direction right = facing.getCounterClockWise();
        java.util.Set<BlockPos> wall = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        wall.add(pos.immutable());
        todo.add(pos.immutable());
        while (!todo.isEmpty() && wall.size() < 96) {
            BlockPos q = todo.poll();
            for (BlockPos n : new BlockPos[]{q.relative(right), q.relative(right.getOpposite()), q.above(), q.below()}) {
                if (wall.contains(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (!(ns.getBlock() instanceof BigScreenBlock) || ns.getValue(BigScreenBlock.FACING) != facing) continue;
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
            if (level.getBlockEntity(pos) instanceof BigScreenBlockEntity be) be.set(on, monitor, 1, 1, 0, 0);
            return 1;
        }
        for (BlockPos q : wall) {
            int c = q.getX() * right.getStepX() + q.getZ() * right.getStepZ();
            if (level.getBlockEntity(q) instanceof BigScreenBlockEntity be) be.set(on, monitor, w, h, c - minC, maxY - q.getY());
        }
        return wall.size();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        on = input.getBooleanOr("On", false);
        monitor = input.getIntOr("Monitor", 0);
        tileW = Math.max(1, input.getIntOr("TileW", 1));
        tileH = Math.max(1, input.getIntOr("TileH", 1));
        tileX = input.getIntOr("TileX", 0);
        tileY = input.getIntOr("TileY", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("On", on);
        output.putInt("Monitor", monitor);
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
}
