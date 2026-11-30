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

/** The mommy potion: use it with her close by and she drinks it (3 blocks tall, mommy mode). Another changes her back. */
public class MommyPotionItem extends Item {
    public MommyPotionItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        var her = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(sp);
        if (her == null || her.distanceTo(sp) > 8) {
            sp.sendSystemMessage(Component.literal("She needs to be right here to drink it.").withColor(0xFF7EB6), true);
            return InteractionResult.FAIL;
        }
        sp.sendSystemMessage(Component.literal(com.beckytidus.girlfriendmod.interaction.MommyMode.drink(her, sp)).withColor(0xFF7EB6), true);
        if (!sp.isCreative()) player.getItemInHand(hand).shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        out.accept(Component.literal("Give it to her: she grows 3 blocks tall").withStyle(ChatFormatting.LIGHT_PURPLE));
        out.accept(Component.literal("and looks after you (mommy mode, 10 min)").withStyle(ChatFormatting.LIGHT_PURPLE));
        out.accept(Component.literal("Another one changes her back").withStyle(ChatFormatting.GRAY));
    }
}
