package com.beckytidus.girlfriendmod.jet;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client -> server: the pilot pulled a trigger (0 = cannon burst, 1 = heat-seeking missile), or 2 = the jet crashed. */
public record JetFirePayload(int weapon) implements CustomPacketPayload {
    public static final Type<JetFirePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "jet_fire"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JetFirePayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, JetFirePayload::weapon, JetFirePayload::new);

    @Override
    public Type<JetFirePayload> type() {
        return TYPE;
    }
}
