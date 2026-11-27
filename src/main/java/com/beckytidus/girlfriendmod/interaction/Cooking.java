package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.block.LitFurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;

/**
 * Cooking together at the stove: pick a recipe you have the ingredients for, then a little mini-game
 * (chop, stir, heat) on your screen. Each step done well is a star; more stars, better food.
 */
public final class Cooking {
    private Cooking() {
    }

    public record Recipe(String id, String name, Item out, int baseCount, Item[] items, int[] counts) {
        public boolean canMake(Inventory inv) {
            for (int i = 0; i < items.length; i++) if (count(inv, items[i]) < counts[i]) return false;
            return true;
        }

        public String needs() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < items.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(counts[i]).append(' ').append(new ItemStack(items[i]).getHoverName().getString());
            }
            return sb.toString();
        }
    }

    private static Recipe r(String id, String name, Item out, int n, Object... ing) {
        Item[] items = new Item[ing.length / 2];
        int[] counts = new int[ing.length / 2];
        for (int i = 0; i < items.length; i++) {
            items[i] = (Item) ing[i * 2];
            counts[i] = (Integer) ing[i * 2 + 1];
        }
        return new Recipe(id, name, out, n, items, counts);
    }

    public static final List<Recipe> RECIPES = List.of(
        r("pancakes", "Fluffy Pancakes 🥞", Items.BREAD, 2, Items.WHEAT, 3, Items.EGG, 1, Items.SUGAR, 1),
        r("cookies", "Heart Cookies 🍪", Items.COOKIE, 6, Items.WHEAT, 2, Items.COCOA_BEANS, 1, Items.SUGAR, 1),
        r("steak", "Steak Dinner 🥩", Items.COOKED_BEEF, 1, Items.BEEF, 1, Items.POTATO, 2),
        r("pasta", "Pasta Night 🍝", Items.BEETROOT_SOUP, 1, Items.WHEAT, 2, Items.BEETROOT, 2, Items.BOWL, 1),
        r("stirfry", "Veggie Stir-Fry 🥕", Items.RABBIT_STEW, 1, Items.CARROT, 2, Items.POTATO, 1, Items.BOWL, 1),
        r("salmon", "Salmon & Rice 🐟", Items.COOKED_SALMON, 1, Items.SALMON, 1, Items.WHEAT_SEEDS, 2),
        r("chicken", "Honey Garlic Chicken 🍗", Items.COOKED_CHICKEN, 1, Items.CHICKEN, 1, Items.HONEY_BOTTLE, 1),
        r("pie", "Pumpkin Pie for Two 🥧", Items.PUMPKIN_PIE, 2, Items.PUMPKIN, 1, Items.EGG, 1, Items.SUGAR, 1),
        r("cake", "Strawberry Cake 🍰", Items.CAKE, 1, Items.WHEAT, 3, Items.SWEET_BERRIES, 3, Items.EGG, 1, Items.SUGAR, 2, Items.MILK_BUCKET, 1));

    public static Recipe recipe(String id) {
        for (Recipe r : RECIPES) if (r.id.equals(id)) return r;
        return null;
    }

    private static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private static void take(Inventory inv, Item item, int n) {
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            if (item == Items.MILK_BUCKET) inv.setItem(i, new ItemStack(Items.BUCKET));
            else s.shrink(t);
            n -= t;
        }
    }

    /** Client hook: open the cooking screen for this stove (set by the client mod). */
    public static java.util.function.BiConsumer<BlockPos, Integer> openScreen = (pos, gf) -> {
    };

    /** The screen opened: she comes over to cook with you. */
    public static void start(GirlFriendEntity gf, ServerPlayer player, BlockPos stove) {
        if (!gf.isOwnedBy(player) || gf.isInInteraction() || stove.distSqr(player.blockPosition()) > 8 * 8) return;
        gf.getNavigation().moveTo(stove.getX() + 0.5, stove.getY(), stove.getZ() + 0.5, 1.0);
        gf.say(gf.pick("Ooh, cooking together? *ties on an apron* I'll be your sous-chef~", "Let's make something yummy! *bumps your hip* You chop, I'll watch you be cute~",
            "*hops up next to the stove* Chef " + gf.life().petName() + ", reporting for duty~ ♥"));
    }

    /** The mini-game finished: "recipe|stars". */
    public static void finish(GirlFriendEntity gf, ServerPlayer player, String arg, BlockPos stove) {
        String[] p = arg.split("\\|");
        if (p.length < 2 || !gf.isOwnedBy(player)) return;
        Recipe r = recipe(p[0]);
        int stars;
        try {
            stars = Math.max(0, Math.min(3, Integer.parseInt(p[1])));
        } catch (NumberFormatException e) {
            return;
        }
        if (r == null || !r.canMake(player.getInventory()) || stove.distSqr(player.blockPosition()) > 8 * 8
            || !player.level().getBlockState(stove).is(ItemRegistry.STOVE)) return;
        for (int i = 0; i < r.items.length; i++) take(player.getInventory(), r.items[i], r.counts[i]);
        ItemStack food = new ItemStack(r.out, Math.min(new ItemStack(r.out).getMaxStackSize(), r.baseCount + (r.out == Items.CAKE ? 0 : stars)));
        String prefix = stars == 0 ? "Slightly Burnt " : stars == 3 ? "Perfect " : "";
        food.set(DataComponents.CUSTOM_NAME, Component.literal(prefix + r.name));
        food.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("★".repeat(stars) + "☆".repeat(3 - stars) + "  cooked together ♥").withColor(0xFFC83C))));
        if (stars == 3) food.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (!player.getInventory().add(food)) player.drop(food, false, net.minecraft.util.Prediction.SERVER_ONLY);
        ServerLevel level = (ServerLevel) player.level();
        LitFurnitureBlock.flash(level, stove, 60);
        level.playSound(null, stove, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1f, 1f);
        level.sendParticles(stars == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.HAPPY_VILLAGER, stove.getX() + 0.5, stove.getY() + 1.1, stove.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.01);
        gf.getLookControl().setLookAt(player);
        switch (stars) {
            case 3 -> {
                gf.triggerEmote(Emotes.CHEER, 40);
                gf.spawnHeartParticles();
                gf.say(gf.pick("*takes a bite* Mmmm!! Oh my gosh, that's PERFECT. Marry me. Again.", "Three stars, chef~ *kisses your cheek* You're so talented ♥"));
                gf.addRelationship(3);
            }
            case 2 -> gf.say(gf.pick("*tastes it* Mmm~ so good! We make a great team ♥", "Yummy! *licks the spoon* Okay, I'm impressed~"));
            case 1 -> gf.say(gf.pick("*chews* ...It's good! Really! Made with love, that's what counts~", "Not bad, babe! Next time I'll help you more~"));
            default -> {
                gf.triggerEmote(Emotes.GIGGLE, 40);
                gf.say(gf.pick("*coughs at the smoke* Hehe... it's a little crispy~ I'll still eat it. For you.", "Oops! *fans the smoke away* ...Takeout? Kidding! It's... edible ♥"));
            }
        }
        gf.addAffection(1 + stars);
        gf.life().romance().love("time");
        gf.life().diary(stars >= 2 ? "We cooked " + r.name.replaceAll("[^\\p{L}\\p{N} &'-]", "").trim() + " together. It was so good~" : "We cooked together. It got a little burnt, but I loved every minute.");
    }

    /** For the client screen: whether a girlfriend you own is near the stove. */
    public static GirlFriendEntity nearbyGirlfriend(Player player) {
        return com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(player.level(), player, 12);
    }
}
