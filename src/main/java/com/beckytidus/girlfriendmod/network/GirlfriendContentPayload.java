package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client: the animations, interactions and conversations the server loaded, as JSON (split into parts if large). */
public record GirlfriendContentPayload(boolean first, String json) implements CustomPacketPayload {
    /** Stays under the 1 MiB custom payload limit even with multi-byte characters. */
    public static final int MAX_CHARS = 320_000;
    public static final CustomPacketPayload.Type<GirlfriendContentPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "content"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GirlfriendContentPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, GirlfriendContentPayload::first,
        ByteBufCodecs.stringUtf8(MAX_CHARS), GirlfriendContentPayload::json,
        GirlfriendContentPayload::new
    );

    @Override
    public CustomPacketPayload.Type<GirlfriendContentPayload> type() {
        return TYPE;
    }
}
