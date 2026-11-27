package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.block.HifiBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** From the hi-fi screen: "set" (a = volume, b = bass), "nearby" (wire in speakers around the amp), "clear" (unplug everything). */
public record HifiPayload(BlockPos pos, String action, int a, int b) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HifiPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "hifi"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HifiPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, HifiPayload::pos,
        ByteBufCodecs.stringUtf8(16), HifiPayload::action,
        ByteBufCodecs.VAR_INT, HifiPayload::a,
        ByteBufCodecs.VAR_INT, HifiPayload::b,
        HifiPayload::new
    );

    @Override
    public CustomPacketPayload.Type<HifiPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, HifiPayload p) {
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) > 12 * 12) return;
        HifiBlockEntity be = HifiBlockEntity.at(player.level(), p.pos());
        if (be == null) return;
        switch (p.action()) {
            case "set" -> be.set(p.a(), p.b());
            case "nearby" -> {
                int before = be.links.size(), now = be.linkNearby(16);
                player.sendSystemMessage(com.beckytidus.girlfriendmod.util.GirlfriendText.info("🔌 Wired in " + (now - before) + " more (" + now + "/" + HifiBlockEntity.MAX + ")"), true);
                if (player.level() instanceof net.minecraft.server.level.ServerLevel sl)
                    for (BlockPos q : be.links) com.beckytidus.girlfriendmod.block.HifiBlocks.Cable.wireFx(sl, p.pos(), q);
            }
            case "clear" -> {
                be.links.clear();
                be.set(be.volume, be.bass);
            }
            default -> {
            }
        }
    }
}
