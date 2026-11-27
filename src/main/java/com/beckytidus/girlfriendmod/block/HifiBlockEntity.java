package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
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

import java.util.ArrayList;
import java.util.List;

/**
 * The amplifier's settings, synced to clients: which speakers, subwoofers and TVs are wired to it (up to
 * {@link #MAX} of them), the volume and the bass. The music itself plays on your client from those spots.
 */
public class HifiBlockEntity extends BlockEntity {
    public static final int MAX = 8;
    public final List<BlockPos> links = new ArrayList<>();
    public int volume = 80, bass = 60;

    public HifiBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.HIFI_BLOCK_ENTITY, pos, state);
    }

    /** Wires a speaker in (or unplugs it if it's already wired). Returns +1 linked, -1 unlinked, 0 full / not a speaker. */
    public int toggle(BlockPos p) {
        if (links.remove(p)) {
            changed();
            return -1;
        }
        if (links.size() >= MAX || level == null || !(level.getBlockState(p).getBlock() instanceof HifiBlocks.Output)) return 0;
        links.add(p.immutable());
        changed();
        return 1;
    }

    /** Wires in every speaker, subwoofer and TV within {@code r} blocks (nearest first). Returns how many are wired now. */
    public int linkNearby(int r) {
        if (level == null) return links.size();
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-r, -4, -r), worldPosition.offset(r, 4, r)))
            if (level.getBlockState(p).getBlock() instanceof HifiBlocks.Output && !links.contains(p)) found.add(p.immutable());
        found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(worldPosition)));
        for (BlockPos p : found) {
            if (links.size() >= MAX) break;
            links.add(p);
        }
        changed();
        return links.size();
    }

    /** Forgets wires to speakers that were broken. */
    public void prune() {
        if (level == null) return;
        if (links.removeIf(p -> level.isLoaded(p) && !(level.getBlockState(p).getBlock() instanceof HifiBlocks.Output))) changed();
    }

    public void set(int volume, int bass) {
        this.volume = Math.clamp(volume, 0, 100);
        this.bass = Math.clamp(bass, 0, 100);
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static HifiBlockEntity at(Level level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof HifiBlockEntity be ? be : null;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        links.clear();
        for (String s : input.getStringOr("Links", "").split(",")) {
            if (s.isBlank()) continue;
            try {
                links.add(BlockPos.of(Long.parseLong(s)));
            } catch (NumberFormatException ignored) {
            }
        }
        volume = input.getIntOr("Volume", 80);
        bass = input.getIntOr("Bass", 60);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        StringBuilder sb = new StringBuilder();
        for (BlockPos p : links) sb.append(sb.isEmpty() ? "" : ",").append(p.asLong());
        output.putString("Links", sb.toString());
        output.putInt("Volume", volume);
        output.putInt("Bass", bass);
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
