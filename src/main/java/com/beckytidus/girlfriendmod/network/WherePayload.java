package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server -> client, every two seconds while she's away from you: her name, where she is, which world, and what she's
 * doing. An empty name means she's close again (the little "where she is" line hides).
 */
public record WherePayload(String name, int x, int y, int z, String dimension, String status) implements CustomPacketPayload {
    public static final Type<WherePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "where"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WherePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(64), WherePayload::name,
        ByteBufCodecs.VAR_INT, WherePayload::x,
        ByteBufCodecs.VAR_INT, WherePayload::y,
        ByteBufCodecs.VAR_INT, WherePayload::z,
        ByteBufCodecs.stringUtf8(128), WherePayload::dimension,
        ByteBufCodecs.stringUtf8(128), WherePayload::status,
        WherePayload::new);

    @Override
    public Type<WherePayload> type() {
        return TYPE;
    }
}
