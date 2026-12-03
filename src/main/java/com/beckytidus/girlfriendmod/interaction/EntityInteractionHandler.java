package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;

import java.util.function.Consumer;

public class EntityInteractionHandler {
    /** Set by the client entrypoint; opens the girlfriend menu. No-op on dedicated servers. */
    public static Consumer<GirlFriendEntity> openMenu = gf -> {
    };

    public static InteractionResult handleGirlFriendInteraction(Player player, GirlFriendEntity girlfriend) {
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean client = player.level().isClientSide();

        // her friends: just say hi (careful... she gets jealous)
        if (girlfriend instanceof com.beckytidus.girlfriendmod.entity.FriendEntity friend) {
            if (!client && player instanceof ServerPlayer sp) friend.chatWith(sp);
            return InteractionResult.SUCCESS;
        }

        if (!girlfriend.hasOwner()) {
            if (!client) {
                girlfriend.setOwner(player);
                girlfriend.say("Oh! Hi there~ I'm " + girlfriend.getDisplayNameForChat() + ". Can I... tag along with you? And can I ask you a few things so I get to know you? (Sneak + right-click me~)");
                ItemStack guide = new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.GUIDE);
                if (!player.getInventory().add(guide)) player.drop(guide, false, net.minecraft.util.Prediction.SERVER_ONLY);
                girlfriend.spawnHeartParticles();
            }
            return InteractionResult.SUCCESS;
        }
        if (!girlfriend.isOwnedBy(player)) {
            if (!client && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(GirlfriendText.info(girlfriend.getDisplayNameForChat() + " smiles politely. She's already taken."), true);
            }
            return InteractionResult.SUCCESS;
        }

        if (girlfriend.life().chores().onTrip()) {
            if (!client && player instanceof ServerPlayer tp) tp.sendSystemMessage(GirlfriendText.info(girlfriend.getDisplayNameForChat() + " is away on a mining trip ⛏️ (text her!)"), true);
            return InteractionResult.SUCCESS;
        }

        // a plain compass: make it point to her, always
        if (stack.is(Items.COMPASS) && girlfriend.isOwnedBy(player)) {
            if (!client && player instanceof ServerPlayer sp && OwnerEvents.makeCompass(sp, girlfriend, stack)) return InteractionResult.SUCCESS;
            if (client && !stack.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER)) return InteractionResult.SUCCESS;
        }

        // empty Heart Locket: carry her (to bring her to another world)
        if (stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.HEART_LOCKET) && !com.beckytidus.girlfriendmod.item.HeartLocketItem.holdsHer(stack)) {
            if (!client && player instanceof ServerPlayer sp) com.beckytidus.girlfriendmod.item.HeartLocketItem.packUp(girlfriend, sp, stack);
            return InteractionResult.SUCCESS;
        }
        // a roleplay costume: she changes and plays the part (hand it to her again to stop)
        if (stack.getItem() instanceof com.beckytidus.girlfriendmod.item.CostumeItem costume && !player.isShiftKeyDown()) {
            if (!client && player instanceof ServerPlayer sp) girlfriend.roleplay().toggle(sp, costume.role);
            return InteractionResult.SUCCESS;
        }
        // a drink from the bar: she takes it, you clink glasses (if you've got one too) and she sips
        if (com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS.contains(stack.getItem()) && !player.isShiftKeyDown()) {
            if (!client && player instanceof ServerPlayer sp) Drinks.share(girlfriend, sp, stack);
            return InteractionResult.SUCCESS;
        }
        // ingredients for her meals (wheat, eggs, pork, beef, milk): she keeps them to cook with
        if (Meals.isIngredient(stack) && !player.isShiftKeyDown()) {
            if (!client) {
                ItemStack give = stack.copy();
                ItemStack left = girlfriend.getStorage().addItem(give);
                int taken = give.getCount() - left.getCount();
                if (taken > 0) {
                    if (!player.getAbilities().instabuild) stack.shrink(taken);
                    girlfriend.say(girlfriend.pick("For our meals? Good boy~ I'll cook with these ♥", "Ooh, groceries! I know exactly what I'm making~",
                        "Thank you, love~ I'll put these to good use.", "You're feeding me AND helping in the kitchen? Good boy~"));
                } else {
                    girlfriend.say("My pockets are full~ put them in the fridge for me?");
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty()) {
            if (player.isShiftKeyDown()) {
                if (client) openMenu.accept(girlfriend);
                return InteractionResult.SUCCESS;
            }
            if (!client && girlfriend.canInteract(player)) {
                girlfriend.toggle();
                girlfriend.setLastInteractionTick(player.level().getGameTime());
            }
            return InteractionResult.SUCCESS;
        }

        if (client) {
            return isFood(stack) || isGift(stack) || stack.is(Items.TOTEM_OF_UNDYING) || stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.BUILDING_CHALK) || stack.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE) || stack.is(Items.MUSHROOM_STEW) || stack.is(Items.RABBIT_STEW) || stack.is(Items.BEETROOT_SOUP) || stack.is(Items.SUSPICIOUS_STEW) || com.beckytidus.girlfriendmod.item.JewelryItem.isJewelry(stack) || com.beckytidus.girlfriendmod.item.NailPolishItem.colorOf(stack) > 0 || stack.is(Items.NAME_TAG) || player.isShiftKeyDown() || com.beckytidus.girlfriendmod.item.Clothing.isClothing(stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!girlfriend.canInteract(player)) return InteractionResult.PASS;
        girlfriend.setLastInteractionTick(player.level().getGameTime());

        if (player instanceof ServerPlayer gp && girlfriend.life().extras().onGiven(gp, stack)) return InteractionResult.SUCCESS;
        if (stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.BUILDING_CHALK) && player instanceof ServerPlayer cp) {
            girlfriend.life().chores().startBuild(cp);
            return InteractionResult.SUCCESS;
        }

        // clothes: she puts them on (the old piece goes into her pockets)
        if (!player.isShiftKeyDown() && com.beckytidus.girlfriendmod.item.Clothing.isClothing(stack)) {
            if (girlfriend.wearClothing(stack)) stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (isFood(stack)) {
            if (girlfriend.getHunger() >= 100) {
                girlfriend.say("I'm stuffed! Maybe later~");
                return InteractionResult.SUCCESS;
            }
            girlfriend.feedEntity(stack);
            if (girlfriend.isSulking()) girlfriend.forgive();
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer tp && girlfriend.life().home().deliver(tp, stack)) return InteractionResult.SUCCESS;
        if (stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.BACKPACK)) {
            if (girlfriend.giveBackpack()) {
                stack.shrink(1);
                girlfriend.say(girlfriend.pick("A backpack!! *puts it on and spins* Now I can carry SO much more for you~ 🎒", "Adventure mode: ON! *adjusts the straps* Let's go explore!"));
                girlfriend.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SPIN, 30);
            } else girlfriend.say("I already have one, silly~ but it's cute!");
            return InteractionResult.SUCCESS;
        }
        // nail polish: she paints her nails that colour and has a look
        int polish = com.beckytidus.girlfriendmod.item.NailPolishItem.colorOf(stack);
        if (polish > 0) {
            boolean same = girlfriend.getNailColor() == polish;
            girlfriend.setNailColor(polish);
            girlfriend.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.ADMIRE_NAILS, 60);
            String colour = com.beckytidus.girlfriendmod.content.FigureShapes.NAILS[polish].toLowerCase(java.util.Locale.ROOT);
            girlfriend.say(same ? girlfriend.pick("A fresh coat! *touches them up* Good as new~", "More " + colour + "? *redoes them neatly* Perfect.")
                : girlfriend.pick("Ooh, " + colour + "! *paints her nails, then blows on them* What do you think?",
                "*sits and paints each nail carefully* " + Character.toUpperCase(colour.charAt(0)) + colour.substring(1) + " it is~",
                "For me? *does her fingers and toes* They're so pretty!"));
            if (girlfriend.getHandsFeet() == 0) girlfriend.setHandsFeet(1); // (polish only shows on shaped hands)
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (com.beckytidus.girlfriendmod.item.JewelryItem.isJewelry(stack) && player instanceof ServerPlayer sp) {
            girlfriend.life().receiveGift(sp, stack.copyWithCount(1));
            girlfriend.life().romance().love("gifts");
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            // the big one: skips the once-a-day love limit (handy for testing too)
            girlfriend.life().romance().love("gifts");
            girlfriend.addRelationship(10, true);
            girlfriend.addAffection(20);
            girlfriend.setMoodLevel(girlfriend.getMoodLevel() + 25);
            girlfriend.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HUG, 60);
            girlfriend.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
            girlfriend.spawnHeartParticles();
            girlfriend.say(girlfriend.pick("A totem?! *gasps* You're giving me your LIFE? ...I'm crying, " + girlfriend.life().petName() + ". I love you so much.",
                "*holds the totem to her chest* So nothing can ever take me from you... *throws her arms around you* Never letting go. Ever.",
                "You'd give me this?? *tears up* Okay. Now you're stuck with me forever. That's the rule~ ♥"));
            if (girlfriend.life().isUpset()) girlfriend.makeUp("gift");
            else if (girlfriend.isSulking()) girlfriend.forgive();
            girlfriend.keepItem(stack.copyWithCount(1));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (isGift(stack)) {
            girlfriend.life().romance().love("gifts");
            girlfriend.addAffection(5);
            girlfriend.addRelationship(2);
            girlfriend.setMoodLevel(girlfriend.getMoodLevel() + 8);
            girlfriend.triggerEmote(GirlFriendEntity.EMOTE_DANCE, 40);
            girlfriend.spawnHeartParticles();
            girlfriend.say(giftResponse(girlfriend, stack));
            if (girlfriend.life().isUpset()) girlfriend.makeUp("gift");
            else if (girlfriend.isSulking()) girlfriend.forgive();
            ItemStack kept = stack.copyWithCount(1);
            if (!girlfriend.keepItem(kept) && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(GirlfriendText.info(girlfriend.getDisplayNameForChat() + "'s pockets are full, so she wears it in her heart instead ♥"), true);
            }
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.NAME_TAG) && stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            girlfriend.setPlayerCustomName(stack.getHoverName().getString());
            girlfriend.say("\"" + girlfriend.getDisplayNameForChat() + "\"? I love it!");
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        // sneak + right-click with anything else: hand her the whole stack to keep
        if (player.isShiftKeyDown()) {
            ItemStack given = stack.copy();
            if (girlfriend.keepItem(given)) {
                girlfriend.onInventoryChange(stack.copy(), ItemStack.EMPTY);
                stack.setCount(given.getCount());
            } else {
                girlfriend.say(girlfriend.pick("My pockets are full~ Take some things out first?", "I can't fit any more, hehe. Help me sort my pockets?"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static String giftResponse(GirlFriendEntity gf, ItemStack stack) {
        if (stack.is(net.minecraft.tags.BlockItemTags.FLOWERS.item())) {
            String[] lines = {"Flowers?! For me? *tucks one behind her ear*", "They're beautiful... like you.", "I'm going to press these and keep them forever!"};
            return lines[gf.getRandom().nextInt(lines.length)];
        }
        if (stack.is(Items.DIAMOND) || stack.is(Items.EMERALD) || stack.is(Items.AMETHYST_SHARD)) {
            String[] lines = {"Is this... shiny?! You're spoiling me!", "It sparkles like your eyes~", "I'll make it into a necklace!", "Aww, you found this for me? Good boy~ ♥"};
            return lines[gf.getRandom().nextInt(lines.length)];
        }
        return gf.getRandom().nextInt(3) == 0 ? "For me? Such a good boy~" : "For me? You're too sweet!";
    }

    private static boolean isFood(ItemStack stack) {
        return stack.is(Items.APPLE) || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.BREAD) || stack.is(Items.COOKIE)
            || stack.is(Items.CARROT) || stack.is(Items.BAKED_POTATO) || stack.is(Items.PUMPKIN_PIE) || stack.is(Items.CAKE)
            || stack.is(Items.MELON_SLICE) || stack.is(Items.SWEET_BERRIES) || stack.is(Items.GLOW_BERRIES)
            || stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP) || stack.is(Items.COOKED_CHICKEN)
            || stack.is(Items.COOKED_MUTTON) || stack.is(Items.COOKED_SALMON) || stack.is(Items.COOKED_COD);
    }

    private static boolean isGift(ItemStack stack) {
        return stack.is(net.minecraft.tags.BlockItemTags.FLOWERS.item()) || stack.is(Items.EMERALD) || stack.is(Items.DIAMOND) || stack.is(Items.AMETHYST_SHARD);
    }
}
