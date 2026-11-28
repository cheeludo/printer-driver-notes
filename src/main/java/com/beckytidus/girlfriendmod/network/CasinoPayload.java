package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** From a casino screen: "slots" (amount = bet), "wheel" (amount = bet, pick = kind << 8 | number), "buy" / "cashout". */
public record CasinoPayload(BlockPos pos, String action, int amount, int pick) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CasinoPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "casino"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CasinoPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CasinoPayload::pos,
        ByteBufCodecs.stringUtf8(600), CasinoPayload::action,
        ByteBufCodecs.VAR_INT, CasinoPayload::amount,
        ByteBufCodecs.VAR_INT, CasinoPayload::pick,
        CasinoPayload::new
    );

    @Override
    public CustomPacketPayload.Type<CasinoPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, CasinoPayload p) {
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) > 10 * 10) return;
        com.beckytidus.girlfriendmod.interaction.Casino.action(player, p.pos(), p.action(), p.amount(), p.pick());
    }
}
