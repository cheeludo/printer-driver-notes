package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Sent by the Sewing Table screen: make this piece. */
public record SewPayload(String template, int color, int color2, String pattern) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SewPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sew"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SewPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(64), SewPayload::template,
        ByteBufCodecs.INT, SewPayload::color,
        ByteBufCodecs.INT, SewPayload::color2,
        ByteBufCodecs.stringUtf8(16), SewPayload::pattern,
        SewPayload::new
    );

    @Override
    public CustomPacketPayload.Type<SewPayload> type() {
        return TYPE;
    }

    /** Server: check there's a table nearby and enough wool, then hand over the new piece. */
    public static void handle(ServerPlayer player, SewPayload p) {
        ClothingDef def = GirlfriendContent.clothing(p.template());
        if (def == null || !Clothing.PATTERNS.contains(p.pattern())) return;
        if (!nearTable(player)) {
            player.sendSystemMessage(GirlfriendText.info("You need to be at a Sewing Table."), true);
            return;
        }
        boolean free = player.getAbilities().instabuild;
        Inventory inv = player.getInventory();
        if (!free) {
            int have = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ItemTags.WOOL)) have += inv.getItem(i).getCount();
            if (have < def.cost) {
                player.sendSystemMessage(GirlfriendText.info("You need " + def.cost + " wool for that (you have " + have + ")."), true);
                return;
            }
            int left = def.cost;
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.is(ItemTags.WOOL)) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        ItemStack made = Clothing.create(new Clothing.Piece(def.id, p.color() & 0xFFFFFF, p.color2() & 0xFFFFFF, p.pattern()));
        String name = made.getHoverName().getString();
        if (!inv.add(made) && !made.isEmpty()) player.drop(made, false, net.minecraft.util.Prediction.SERVER_ONLY);
        player.level().playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
        player.sendSystemMessage(GirlfriendText.info("Sewed: " + name + " ♥ Give it to her (right-click) or put it in her wardrobe."), true);
    }

    private static boolean nearTable(ServerPlayer player) {
        BlockPos c = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-5, -3, -5), c.offset(5, 3, 5))) {
            if (player.level().getBlockState(pos).is(ItemRegistry.SEWING_TABLE)) return true;
        }
        return false;
    }
}
