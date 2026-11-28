package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.content.StudioImport;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * "Import from Studio": the client pastes the studio export from the clipboard and sends it in pieces
 * (serverbound packets are capped near 32 KB). {@code part == -1} with {@code data} = id removes a studio scene.
 */
public record StudioImportPayload(int entityId, int part, int total, String data) implements CustomPacketPayload {
    public static final int CHUNK = 8000;
    public static final CustomPacketPayload.Type<StudioImportPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "studio_import"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StudioImportPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, StudioImportPayload::entityId,
        ByteBufCodecs.VAR_INT, StudioImportPayload::part,
        ByteBufCodecs.VAR_INT, StudioImportPayload::total,
        ByteBufCodecs.stringUtf8(CHUNK), StudioImportPayload::data,
        StudioImportPayload::new
    );

    private static final Map<UUID, StringBuilder> PENDING = new HashMap<>();

    @Override
    public CustomPacketPayload.Type<StudioImportPayload> type() {
        return TYPE;
    }

    /** Owners in single player (or LAN host world) and ops on a server may add scenes. */
    public static boolean allowed(ServerPlayer player) {
        MinecraftServer server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return false;
        if (!server.isDedicatedServer()) return true;
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack());
    }

    public static void handle(ServerPlayer player, StudioImportPayload p) {
        if (!(player.level().getEntity(p.entityId()) instanceof GirlFriendEntity gf) || !gf.isOwnedBy(player)) return;
        if (!allowed(player)) {
            player.sendSystemMessage(GirlfriendText.info("Only server operators can import studio scenes here."));
            return;
        }
        if (p.part() == -1) {
            boolean gone = StudioImport.remove(p.data());
            if (gone) reload(((net.minecraft.server.level.ServerLevel) player.level()).getServer());
            player.sendSystemMessage(GirlfriendText.info(gone ? "Removed \"" + p.data() + "\"." : "Nothing to remove."));
            return;
        }
        if (p.total() <= 0 || p.total() > StudioImport.MAX_CHARS / CHUNK + 1 || p.part() < 0 || p.part() >= p.total()) return;
        StringBuilder sb = p.part() == 0 ? new StringBuilder() : PENDING.get(player.getUUID());
        if (sb == null) return;
        sb.append(p.data());
        if (p.part() < p.total() - 1) {
            PENDING.put(player.getUUID(), sb);
            return;
        }
        PENDING.remove(player.getUUID());
        String text = sb.toString();
        ((net.minecraft.server.level.ServerLevel) player.level()).getServer().execute(() -> finish(player, gf, text));
    }

    private static void reload(MinecraftServer server) {
        GirlfriendContent.load();
        GirlfriendActions.syncToAll(server);
    }

    /** Install, reload, then play it right away so you can see it. */
    public static String finish(ServerPlayer player, GirlFriendEntity gf, String text) {
        StudioImport.Result r = StudioImport.install(text);
        if (r.error() != null) {
            player.sendSystemMessage(GirlfriendText.info("Import failed: " + r.error()));
            return r.error();
        }
        reload(((net.minecraft.server.level.ServerLevel) player.level()).getServer());
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
        if (r.interactionId() == null) {
            player.sendSystemMessage(GirlfriendText.info("Imported " + r.animations().size() + " animation(s): " + String.join(", ", r.animations())));
            return null;
        }
        InteractionDef def = GirlfriendContent.interaction(r.interactionId());
        if (def == null) {
            String err = GirlfriendContent.lastErrors().isEmpty() ? "it didn't load" : GirlfriendContent.lastErrors().get(0);
            player.sendSystemMessage(GirlfriendText.info("Saved, but " + err));
            return err;
        }
        player.sendSystemMessage(GirlfriendText.info("Imported \"" + def.name + "\". Find it under Interact > Mine. Playing it now."));
        if (gf.getSession() != null) gf.getSession().stop(player);
        String problem = gf.startInteraction(player, def, true);
        if (problem != null) player.sendSystemMessage(GirlfriendText.info(problem));
        return null;
    }
}
