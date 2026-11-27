package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client: fade the screen to black and back (ticks to fade out, stay black, fade in). */
public record FadePayload(int out, int hold, int in) implements CustomPacketPayload {
    public static final Type<FadePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "fade"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FadePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, FadePayload::out,
        ByteBufCodecs.VAR_INT, FadePayload::hold,
        ByteBufCodecs.VAR_INT, FadePayload::in,
        FadePayload::new);

    @Override
    public Type<FadePayload> type() {
        return TYPE;
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, int out, int hold, int in) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new FadePayload(out, hold, in));
    }
}
