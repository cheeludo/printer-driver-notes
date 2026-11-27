package com.beckytidus.girlfriendmod.phone;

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

/** A phone to text her from anywhere and see the photos she sends. */
public class PhoneItem extends Item {
    public static Runnable openScreen = () -> {
    };

    public PhoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) openScreen.run();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        out.accept(Component.literal("Text her from anywhere ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
        out.accept(Component.literal("Ask her for a pic~").withStyle(ChatFormatting.GRAY));
    }
}
