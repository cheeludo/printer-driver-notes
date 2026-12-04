package com.beckytidus.girlfriendmod.shop;

import com.beckytidus.girlfriendmod.command.GirlFriendCommand;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Buying things: at a shop's counter (ring the bell) or from the phone's Shop app (+2 emeralds delivery). You can buy
 * a thing for yourself, or for her: she wears clothes and jewelry right away, keeps flowers and sweets, and every time
 * she gets shy about how much you spent (more flustered the dearer it is) and then can't stop smiling.
 */
public final class ShopServer {
    public static final int ONLINE_FEE = 2;
    /** Counters for the tests. */
    public static int sold, forHer, spent;
    public static String lastShy = "", lastResult = "";

    /** A shop's counter in the world: right-clicking a bell inside the box opens that shop. */
    public record Counter(String store, BlockPos min, BlockPos max) {
        boolean has(BlockPos p) {
            return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
        }
    }

    private static List<Counter> cache;
    private static long cachedAt;

    private ShopServer() {
    }

    /** The counters of the mall you built (worked out from where it is). */
    public static List<Counter> counters(net.minecraft.server.MinecraftServer server) {
        if (cache == null || server.getTickCount() - cachedAt > 200 || server.getTickCount() < cachedAt) {
            BlockPos o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "mall");
            cache = o == null ? List.of() : com.beckytidus.girlfriendmod.city.LuxeMall.counters(o);
            cachedAt = server.getTickCount();
        }
        return cache;
    }

    public static String storeAt(net.minecraft.server.MinecraftServer server, BlockPos p) {
        for (Counter c : counters(server)) if (c.has(p)) return c.store;
        return null;
    }

    public static void forgetAll() {
        cache = null;
    }

    private static final java.util.Map<java.util.UUID, String> IN = new java.util.HashMap<>();

    /** Walking into a shop: its name, and how to buy, over your hotbar. */
    public static void tick(net.minecraft.server.MinecraftServer server) {
        if (server.getTickCount() % 10 != 3) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() != server.overworld()) continue;
            String in = storeAt(server, p.blockPosition());
            String was = IN.put(p.getUUID(), in == null ? "" : in);
            if (in != null && !in.equals(was)) {
                Shop.Store s = Shop.store(in);
                p.sendSystemMessage(Component.literal("🛍 " + s.name() + "  ·  ring the bell at the counter to shop").withColor(s.colour() & 0xFFFFFF), true);
            }
        }
    }

    /** Sends the shop's list to your screen. Row 0: store id, name, blurb, colour, your emeralds, online. Then one row per line. */
    public static void open(ServerPlayer p, String store, boolean online) {
        Shop.Store s = Shop.store(store);
        if (s == null) {
            directory(p);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(s.id()).append('\t').append(s.name()).append('\t').append(s.blurb()).append('\t').append(Integer.toHexString(s.colour())).append('\t')
            .append(p.isCreative() ? -1 : emeralds(p)).append('\t').append(online ? 1 : 0);
        for (Shop.Line l : Shop.catalog(store)) {
            sb.append('\n').append(l.key()).append('\t').append(l.name()).append('\t').append(l.price() + (online ? ONLINE_FEE : 0)).append('\t').append(l.note())
                .append('\t').append(herCan(l) ? 1 : 0);
        }
        String out = sb.length() > 31000 ? sb.substring(0, sb.lastIndexOf("\n", 31000)) : sb.toString();
        ServerPlayNetworking.send(p, new PhonePayloads.Message("__shop__", "", "", out));
    }

    /** The list of stores (the phone's Shop app). */
    public static void directory(ServerPlayer p) {
        StringBuilder sb = new StringBuilder("*\tThe Shops\tOrder here (+" + ONLINE_FEE + " ◆ delivery) or ring a bell at the Luxe.\tffffff\t" + (p.isCreative() ? -1 : emeralds(p)) + "\t1");
        for (Shop.Store s : Shop.STORES) sb.append('\n').append("store:").append(s.id()).append('\t').append(s.name()).append('\t').append(0).append('\t').append(s.blurb()).append('\t').append(0);
        ServerPlayNetworking.send(p, new PhonePayloads.Message("__shop__", "", "", sb.toString()));
    }

    /** Can it be a present for her (not your phone's colours, not a phone). */
    static boolean herCan(Shop.Line l) {
        return !l.key().startsWith("theme:") && !l.key().contains(":phone:");
    }

    public static int emeralds(ServerPlayer p) {
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.EMERALD)) n += inv.getItem(i).getCount();
        return n;
    }

    private static void take(ServerPlayer p, int want) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && want > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.EMERALD)) continue;
            int t = Math.min(want, s.getCount());
            s.shrink(t);
            want -= t;
        }
    }

    /** Buys one line. Returns what to tell you. */
    public static String buy(ServerPlayer p, String store, String key, boolean her, boolean online) {
        Shop.Line line = null;
        for (Shop.Line l : Shop.catalog(store)) if (l.key().equals(key)) line = l;
        if (line == null) return lastResult = "That isn't sold here.";
        if (!online && !atCounter(p, store)) return lastResult = "You're not at " + Shop.store(store).name() + ". Order it on your phone (Apps → Shop) or go to the mall.";
        int price = line.price() + (online ? ONLINE_FEE : 0);
        GirlFriendEntity gf = her ? GirlFriendCommand.findMine(p) : null;
        if (her && !herCan(line)) her = false;
        if (her && gf == null) return lastResult = "She isn't around to give it to.";
        if (!p.isCreative()) {
            int have = emeralds(p);
            if (have < price) return lastResult = "You need " + price + " emeralds (you have " + have + ").";
            take(p, price);
        }
        ItemStack stack = Shop.stackFor(line);
        sold++;
        spent += price;
        if (line.key().startsWith("theme:")) {
            String theme = line.key().substring(6);
            ServerPlayNetworking.send(p, new PhonePayloads.Message("__theme__", theme, "", theme));
            return lastResult = "📱 " + theme + " theme installed on your phone.";
        }
        if (stack.isEmpty()) return lastResult = "Bought " + line.name() + ".";
        if (!her || line.key().startsWith("keys:")) {
            if (!p.getInventory().add(stack.copy())) p.drop(stack.copy(), false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        if (her) {
            forHer++;
            present(p, gf, line, stack, price, online);
            return lastResult = "🎁 You bought " + line.name() + " for her (" + price + " emeralds).";
        }
        // bought for yourself while she's next to you: she has opinions
        GirlFriendEntity near = GirlFriendCommand.findMine(p);
        if (near != null && near.distanceToSqr(p) < 16 * 16 && near.getRandom().nextInt(3) == 0)
            near.say(near.pick("Ooh, that's nice. Treat yourself~", "Good choice. You'll look great.", "Mm, I approve.", "Shopping makes you happy, huh? Cute."));
        return lastResult = "🛍 Bought " + line.name() + " (" + price + " emeralds).";
    }

    public static boolean atCounterPublic(ServerPlayer p, String store) {
        return atCounter(p, store);
    }

    /** Within the shop's box (or 6 blocks of it). */
    static boolean atCounter(ServerPlayer p, String store) {
        for (Counter c : counters(p.level().getServer())) {
            if (!c.store.equals(store)) continue;
            BlockPos q = p.blockPosition();
            if (q.getX() >= c.min.getX() - 6 && q.getX() <= c.max.getX() + 6 && q.getZ() >= c.min.getZ() - 6 && q.getZ() <= c.max.getZ() + 6
                && q.getY() >= c.min.getY() - 4 && q.getY() <= c.max.getY() + 4) return true;
        }
        return false;
    }

    /** She gets it: a flustered "you didn't have to", then she wears it, keeps it, or drives it. */
    static void present(ServerPlayer p, GirlFriendEntity gf, Shop.Line line, ItemStack stack, int price, boolean online) {
        String what = line.name().toLowerCase(Locale.ROOT);
        String shy;
        if (price <= 3) shy = gf.pick("*blushes* You didn't have to get me anything...", "Aww, for me? You're sweet. You really didn't have to.",
            "*hides a smile* You're always buying me things...", "Oh! *takes it shyly* Thank you...");
        else if (price <= 12) shy = gf.pick("*covers her face* That's too much, you shouldn't spend your emeralds on me... *peeks* ...but I love it.",
            "Hey! Stop spending money on me! *quietly* ...it's really pretty though.", "*goes pink* You're spoiling me and I don't know what to do with my hands.",
            "No, no, put your emeralds away- *sees it* ...oh. Oh, it's perfect.");
        else if (price <= 30) shy = gf.pick("*gasps* " + price + " emeralds?! That's so much! Take it back! ...No wait, don't. *hugs it*",
            "*shakes her head* I can't let you spend this much on me. *holds it tight anyway* ...Thank you. Really.",
            "You're crazy. You're actually crazy. *tears up a little* I love it so much.", "*hides behind her hands* Why are you like this... I'm keeping it forever.");
        else shy = gf.pick("*stares* That's... that's a fortune. Why would you- *voice cracks* ...nobody's ever done something like this for me.",
            "Absolutely not. That's way too much. *long pause* ...I'm going to cry. Good boy. *hugs you*",
            "*speechless, then very small* ...you did that for me? I don't deserve you.", "I'm making you dinner every night for a year. That's the deal. Oh my gosh.");
        if (online) shy = "📦 (delivered) " + shy;
        lastShy = shy;
        gf.say(shy);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SHY, 50);
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 4 + Math.min(10, price / 4), 0.4, 0.3, 0.4, 0.0);
        if (line.key().startsWith("cloth:")) {
            if (!gf.wearClothing(stack.copy())) gf.life().receiveGift(p, stack.copy());
            gf.addAffection(Math.min(12, 3 + price / 4));
        } else if (line.key().startsWith("keys:")) {
            gf.say(gf.pick(com.beckytidus.girlfriendmod.util.GirlfriendText.A(what) + "?! You're driving, I'm picking the music.", "*jumps up and down* We're going on a road trip. Right now. Get the keys!",
                "I've always wanted one... *squeezes your hand* I love you."));
            gf.addAffection(Math.min(15, price / 3));
        } else gf.life().receiveGift(p, stack.copy());
        p.sendSystemMessage(Component.literal("🎁 " + line.name() + " → her").withColor(0xFFD98AB8));
    }
}
