package com.beckytidus.girlfriendmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** The Nova Ally, a handheld game console: Flutter Val on it. */
public class HandheldItem extends Item {
    public static Runnable open = () -> {
    };

    public HandheldItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) open.run();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        out.accept(Component.literal("A handheld console ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
        out.accept(Component.literal("Play Flutter Val").withStyle(ChatFormatting.GRAY));
    }
}
