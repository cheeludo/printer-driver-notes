package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** From the blackjack screen: bet / hit / stand / double / again / buy / cashout / leave at the table whose origin is {@code pos}. */
public record BlackjackPayload(BlockPos pos, String action, int amount) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BlackjackPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "blackjack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BlackjackPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, BlackjackPayload::pos,
        ByteBufCodecs.stringUtf8(16), BlackjackPayload::action,
        ByteBufCodecs.VAR_INT, BlackjackPayload::amount,
        BlackjackPayload::new
    );

    @Override
    public CustomPacketPayload.Type<BlackjackPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, BlackjackPayload p) {
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) > 10 * 10) return;
        com.beckytidus.girlfriendmod.interaction.Blackjack.action(player, p.pos(), p.action(), p.amount());
    }
}
