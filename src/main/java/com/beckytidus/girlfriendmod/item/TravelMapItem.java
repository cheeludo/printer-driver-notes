package com.beckytidus.girlfriendmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** The travel map: a mini 3D model of your world. Pick a payphone on it and you're there (her with you). */
public class TravelMapItem extends Item {
    public TravelMapItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) com.beckytidus.girlfriendmod.city.FastTravel.open(sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        out.accept(Component.literal("Your whole world in miniature ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
        out.accept(Component.literal("Pick a ☎ payphone to go there").withStyle(ChatFormatting.GRAY));
    }
}
