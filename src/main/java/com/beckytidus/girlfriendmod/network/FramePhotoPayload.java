package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Sent by the photo picker: show this photo in the frame at {@code pos}. */
public record FramePhotoPayload(BlockPos pos, String photo) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FramePhotoPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "frame_photo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FramePhotoPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, FramePhotoPayload::pos,
        ByteBufCodecs.stringUtf8(200), FramePhotoPayload::photo,
        FramePhotoPayload::new
    );

    @Override
    public CustomPacketPayload.Type<FramePhotoPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, FramePhotoPayload p) {
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) > 10 * 10) return;
        if (player.level().getBlockEntity(p.pos()) instanceof PhotoFrameBlockEntity) {
            String name = p.photo().replace("\\", "/");
            if (name.contains("..") || name.startsWith("/")) return;
            // a wall of frames shows the photo across all of them, in pieces
            PhotoFrameBlockEntity.spread(player.level(), p.pos(), name);
        }
    }
}
