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

/** The VIP cards: the Limo Service Card calls a limo, the Jet Charter Card a private jet. Use as often as you like. */
public class RideCardItem extends Item {
    private final String ride;

    public RideCardItem(Properties properties, String ride) {
        super(properties);
        this.ride = ride;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        String msg = switch (ride) {
            case "jet" -> com.beckytidus.girlfriendmod.ride.PrivateJet.call(sp);
            case "train" -> com.beckytidus.girlfriendmod.ride.Trains.pass(sp);
            default -> com.beckytidus.girlfriendmod.ride.Limo.call(sp);
        };
        sp.sendSystemMessage(Component.literal(msg).withColor(0xE8D9B0), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        if (ride.equals("train")) {
            out.accept(Component.literal("Use it: you're on the nearest train, in the dining car").withStyle(ChatFormatting.GOLD));
            out.accept(Component.literal("Get off at a station to be down in its streets").withStyle(ChatFormatting.GRAY));
        } else if (ride.equals("jet")) {
            out.accept(Component.literal("Use it: a private jet is waiting at the airport").withStyle(ChatFormatting.GOLD));
            out.accept(Component.literal("Pick a city, sit back, champagne at 30,000 ft").withStyle(ChatFormatting.GRAY));
        } else {
            out.accept(Component.literal("Use it: a limo with a driver pulls up beside you").withStyle(ChatFormatting.GOLD));
            out.accept(Component.literal("To your GPS mark, or cruising the city").withStyle(ChatFormatting.GRAY));
        }
    }
}
