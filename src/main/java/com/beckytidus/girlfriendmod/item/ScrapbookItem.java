package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Our scrapbook: our story, every photo, the highlights, and the numbers. (She has to be nearby to fill it in.) */
public class ScrapbookItem extends Item {
    public ScrapbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 64);
            if (gf == null) {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("She keeps the scrapbook up to date~ open it when she's nearby!").withColor(0xFF9FD0), true);
                return InteractionResult.SUCCESS;
            }
            var pages = new java.util.ArrayList<>(gf.life().home().scrapbookPages(gf.life().diaryEntries()));
            pages.add(1, gf.life().extras().milestonePage());
            pages.addAll(2, gf.life().romance().reasonsPages());
            String text = String.join("\u0001", pages);
            while (text.length() > 9000 && pages.size() > 3) {
                pages.remove(pages.size() - 2);
                text = String.join("\u0001", pages);
            }
            ServerPlayNetworking.send(sp, new PhonePayloads.Book("Scrapbook", text));
        }
        return InteractionResult.SUCCESS;
    }
}
