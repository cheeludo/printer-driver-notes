package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What she says when you put things in her inventory or take them out. Always sweet. */
public final class InventoryLines {
    private InventoryLines() {
    }

    public static String given(GirlFriendEntity gf, ItemStack stack) {
        String item = stack.getHoverName().getString();
        if (stack.is(BlockItemTags.FLOWERS.item())) {
            return gf.pick("Flowers!! I'm keeping these somewhere safe~", com.beckytidus.girlfriendmod.util.GirlfriendText.A(item) + "? *sniffs it happily*", "These are so pretty... just like you.",
                "I'll press this one in a book so it lasts forever.", "You always know how to make me smile ✿", "*tucks the " + item + " behind her ear*");
        }
        if (stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR)) {
            return gf.pick("Ooh, do I look cute in this? Be honest~", "Armor! Now I can protect you even better!", "*twirls* How's it look?",
                "You're worried about me? That's so sweet.", "It fits perfectly! Did you measure me?! Hehe.", "Matching outfits next, okay?");
        }
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS) || stack.is(Items.TRIDENT) || stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) {
            return gf.pick(com.beckytidus.girlfriendmod.util.GirlfriendText.A(item) + "! Nothing's getting near you now~", "I'll keep you safe with this, promise!", "*practices a little swing* Hiyah!",
                "Ooh, it's heavy! I'll be careful with it.", "Your personal bodyguard is now extra prepared!");
        }
        if (stack.is(Items.SHIELD)) {
            return gf.pick("A shield! I'll stand right in front of you~", "Nothing gets past me and this!", "Now I can block for both of us!");
        }
        if (stack.is(Items.DIAMOND) || stack.is(Items.EMERALD) || stack.is(Items.GOLD_INGOT) || stack.is(Items.AMETHYST_SHARD) || stack.is(Items.NETHERITE_INGOT)) {
            return gf.pick("Sparkly!! I'm going to stare at this all day~", "You're spoiling me! ...Don't stop.", "Is this... for me to keep? *gasp*",
                "It's almost as shiny as your smile.", "I'll keep it safe for us!", "You brought me treasure? Good boy~ *kisses your cheek*");
        }
        if (stack.has(DataComponents.FOOD) || stack.is(Items.CAKE)) {
            return gf.pick("Snacks! I'll save some for later~", "Ooh, you're packing me a lunch? Cute!", "I'll share it with you, okay?",
                "My pockets smell delicious now. Hehe.", "Thank you! You always take care of me.");
        }
        if (stack.getCount() > 16) {
            return gf.pick("Wow, that's a lot! I'll carry it for you~", "Ooh, heavy! But I'm stronger than I look!", "I'll hold onto all of these for you!");
        }
        return gf.pick("I'll keep it safe for you~", "For me? Or am I holding it? Either way, yay!", "Ooh, what's this? *peeks* Got it!",
            "Your stuff is safe in my pockets!", "Hehe, I love being useful to you.", "Added to my collection of things that remind me of you~",
            "Thank you~ I'll take good care of it.");
    }

    public static String taken(GirlFriendEntity gf, ItemStack stack) {
        String item = stack.getHoverName().getString();
        if (stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR)) {
            return gf.pick("Need it back? Of course! Stay safe out there~", "Hehe, it looks better on you anyway.", "Wear it well, okay? I want you in one piece!");
        }
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS) || stack.is(Items.TRIDENT) || stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) {
            return gf.pick("Go get 'em! I'll cheer you on~", "Your turn to be the hero!", "Be careful with that, okay? Come back to me!");
        }
        if (stack.has(DataComponents.FOOD)) {
            return gf.pick("Hungry? Eat up~", "Good! You need snacks more than my pockets do.", "Share a bite? Hehe, kidding! Enjoy~");
        }
        if (stack.is(BlockItemTags.FLOWERS.item())) {
            return gf.pick("Giving it to someone special? ...Oh wait, that's me. Hehe~", "Take it! It'll remind you of me.", "Okay! Put it somewhere pretty~");
        }
        return gf.pick("Here you go~", "All yours! I kept it warm for you.", "Need the " + item + "? Take it, silly!", "Of course! What's mine is yours~",
            "*hands it over with a smile*", "Hehe, I was hoping you'd need something from me.", "Anything for you!");
    }
}
