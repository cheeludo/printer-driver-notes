package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Sent after you save a piece in the clothes designer: reload the clothes so it shows up at the Sewing Table. */
public record ReloadClothesPayload(String id) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ReloadClothesPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "reload_clothes"));
    public static final StreamCodec<ByteBuf, ReloadClothesPayload> STREAM_CODEC =
        net.minecraft.network.codec.ByteBufCodecs.stringUtf8(64).map(ReloadClothesPayload::new, ReloadClothesPayload::id);

    @Override
    public CustomPacketPayload.Type<ReloadClothesPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, ReloadClothesPayload p) {
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        if (server == null || !server.isSingleplayer()) {
            player.sendSystemMessage(GirlfriendText.info("Saved on your computer. On a server, copy it into the server's config/girlfriend-mod/clothes and run /girlfriend reload."), false);
            return;
        }
        GirlfriendContent.load();
        GirlfriendActions.syncToAll(server);
        player.sendSystemMessage(GirlfriendText.info("♥ New design \"" + p.id() + "\" is ready at the Sewing Table!"), true);
    }
}
