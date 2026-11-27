package com.beckytidus.girlfriendmod.phone;

import com.beckytidus.girlfriendmod.dialogue.DialogueData;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Texting with her: replies, selfies, and her texting you first when you've been away. */
public final class PhoneServer {
    /** What we remember about each player's girlfriend, so texts work even when she's far away. */
    private static final class Snapshot {
        UUID entity;
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level;
        int chunkX, chunkZ;
        String name = "Her";
        String skin = "";
        String clothes = "";
        String[] outfits = new String[0];
        int job;
        boolean working;
        long lastText;
        int craving;
        String swim = "";
        boolean tv;
        int ignored;
        String activity = "home";
        String calendar = "";
        String where;
        boolean high;
        long morningDay = -1, nightDay = -1;
        /** The love quiz: the question waiting for your answer (-1 none), your score, and the last quiz day. */
        int quizQ = -1, quizScore, quizAsked;
        long quizDay = -10;
        String lastBody = "";
        int friendLikes;
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.ZERO;
    }

    /** The girls in the feed wear full outfits, like when they visit. */
    private static final java.util.Map<UUID, Long> LAST_FRAME = new java.util.HashMap<>();

    private static String randomOutfit(RandomSource r) {
        return com.beckytidus.girlfriendmod.entity.FriendEntity.randomEverydayOutfit(r);
    }

    /** She posts about you on her feed (big catches, diamonds...). */
    public static void postFromHer(GirlFriendEntity gf, ServerPlayer owner, String caption) {
        track(gf, owner.getUUID());
        Snapshot s = GIRLS.get(owner.getUUID());
        if (s == null) return;
        ServerPlayNetworking.send(owner, new PhonePayloads.Message("__post__:" + s.name, caption, s.skin, s.clothes));
    }

    /** Last known spot (for her compass). */
    public static net.minecraft.core.GlobalPos lastKnown(UUID owner) {
        Snapshot s = GIRLS.get(owner);
        return s == null || s.level == null ? null : net.minecraft.core.GlobalPos.of(s.level, s.pos);
    }

    /** Send her somewhere (a Love Sign home): she teleports there. */
    public static void travel(GirlFriendEntity gf, ServerLevel target, net.minecraft.core.BlockPos pos) {
        if (gf.getSession() != null && gf.getOwner() instanceof ServerPlayer p) gf.getSession().stop(p);
        gf.teleportTo(target, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), gf.getYRot(), 0f, false);
    }

    /** A camera photo: becomes a locked map you can hang in an item frame. */
    private static void onPhoto(ServerPlayer player, byte[] px, String caption) {
        if (px == null || px.length != 128 * 128) return;
        if (!player.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CAMERA) && !player.getOffhandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CAMERA)) return;
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        ServerLevel overworld = server.overworld();
        net.minecraft.world.level.saveddata.maps.MapId id = overworld.getFreeMapId();
        var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createForClient((byte) 0, true, player.level().dimension());
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) data.setColor(x, y, px[x + y * 128]);
        overworld.setMapData(id, data);
        data.setDirty();
        net.minecraft.world.item.ItemStack photo = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FILLED_MAP);
        photo.set(net.minecraft.core.component.DataComponents.MAP_ID, id);
        photo.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Photo ♥ " + caption));
        if (!player.getInventory().add(photo)) player.drop(photo, false, net.minecraft.util.Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.literal("Photo saved! Hang it in an item frame~").withColor(0xFF9FD0), true);
        GirlFriendEntity gf = com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(player.level(), player, 16);
        if (gf != null) {
            if (!gf.life().photoshoot().active()) gf.life().diary(caption.startsWith("Selfie") ? "We took a selfie together~ I'm keeping it forever." : "We took a photo together. I look so cute in it~");
            gf.life().home().logPhoto(caption);
            gf.life().romance().queuePhoto(id.id());
            gf.life().photoshoot().photoTaken(caption);
        }
    }

    /** How many of her texts went unanswered since you last texted (and reset). */
    public static int takeIgnored(UUID owner) {
        Snapshot s = GIRLS.get(owner);
        if (s == null) return 0;
        int n = s.ignored;
        s.ignored = 0;
        return n;
    }

    /** Her own texts (not answers to yours): at most one every few minutes, so your phone isn't buzzing all the time. */
    public static void textFromHer(ServerPlayer owner, GirlFriendEntity gf, String text) {
        MinecraftServer server = ((ServerLevel) owner.level()).getServer();
        Snapshot s = GIRLS.get(owner.getUUID());
        if (s != null && server.getTickCount() - s.lastText < 6000) return;
        send(server, owner.getUUID(), text, false, null);
    }

    /** A text that should always arrive (she's back from a trip, she found your thing...). */
    public static void textFromHerNow(ServerPlayer owner, GirlFriendEntity gf, String text) {
        send(((ServerLevel) owner.level()).getServer(), owner.getUUID(), text, false, null);
    }

    public static String activityOf(GirlFriendEntity gf) {
        if (gf.isFollowingOwner() && !gf.isInInteraction()) return "following";
        return activity(gf);
    }

    /** What she's up to right now, for video calls. */
    private static String activity(GirlFriendEntity gf) {
        if (gf.isInInteraction()) return "busy";
        if (gf.isWatchingTv()) return "tv";
        if (gf.life().isUpset()) return "upset";
        if (gf.isZoneWorking()) return switch (gf.getZoneJob()) {
            case GirlFriendEntity.JOB_COOK -> "cook";
            case GirlFriendEntity.JOB_FARM -> "farm";
            case GirlFriendEntity.JOB_TIDY, GirlFriendEntity.JOB_SORT -> "tidy";
            case GirlFriendEntity.JOB_PROTECT -> "protect";
            case GirlFriendEntity.JOB_ANIMALS -> "animals";
            default -> "home";
        };
        long t = gf.level().getOverworldClockTime() % 24000;
        if (!gf.isFollowingOwner() && (t > 14000 && t < 23000)) return "sleepy";
        if (gf.isFollowingOwner()) return "out";
        return "home";
    }

    private record Pending(UUID player, long at, String text, boolean selfie, String clothes) {
    }

    private static final Map<UUID, Snapshot> GIRLS = new HashMap<>();
    private static final List<Pending> QUEUE = new ArrayList<>();

    private PhoneServer() {
    }

    /** Drops the cached phone state for this player (used by /girlfriend fresh). */
    public static void forget(net.minecraft.world.entity.player.Player player) {
        GIRLS.remove(player.getUUID());
        QUEUE.removeIf(q -> q.player().equals(player.getUUID()));
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(PhonePayloads.Text.TYPE, PhonePayloads.Text.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayloads.Message.TYPE, PhonePayloads.Message.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayloads.Text.TYPE, (payload, context) -> onText(context.player(), payload.text()));
        PayloadTypeRegistry.clientboundPlay().register(PhonePayloads.Book.TYPE, PhonePayloads.Book.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PhonePayloads.Ask.TYPE, PhonePayloads.Ask.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PhonePayloads.Answer.TYPE, PhonePayloads.Answer.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayloads.Answer.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.entity()) instanceof GirlFriendEntity gf && gf.isOwnedBy(context.player()))
                gf.asks().answer(context.player(), payload.seq(), payload.yes());
        });
        PayloadTypeRegistry.serverboundPlay().register(PhonePayloads.Photo.TYPE, PhonePayloads.Photo.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayloads.Photo.TYPE, (payload, context) -> onPhoto(context.player(), payload.pixels(), payload.caption()));
        PayloadTypeRegistry.clientboundPlay().register(PhonePayloads.Selfie.TYPE, PhonePayloads.Selfie.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PhonePayloads.Print.TYPE, PhonePayloads.Print.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhonePayloads.Print.TYPE, (payload, context) -> onPrint(context.player(), payload.pixels(), payload.caption()));
    }

    private static final Map<UUID, Long> LAST_PRINT = new java.util.HashMap<>();

    /** Prints one of her selfies as a photo for the wall. */
    private static void onPrint(ServerPlayer player, byte[] px, String caption) {
        if (px == null || px.length != 128 * 128) return;
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        long now = server.getTickCount();
        Long last = LAST_PRINT.get(player.getUUID());
        if (last != null && now - last < 40) return;
        LAST_PRINT.put(player.getUUID(), now);
        ServerLevel overworld = server.overworld();
        net.minecraft.world.level.saveddata.maps.MapId id = overworld.getFreeMapId();
        var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createForClient((byte) 0, true, player.level().dimension());
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) data.setColor(x, y, px[x + y * 128]);
        overworld.setMapData(id, data);
        data.setDirty();
        net.minecraft.world.item.ItemStack photo = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FILLED_MAP);
        photo.set(net.minecraft.core.component.DataComponents.MAP_ID, id);
        photo.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Photo ♥ " + caption));
        if (!player.getInventory().add(photo)) player.drop(photo, false, net.minecraft.util.Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.literal("Printed! Hang it in an item frame for your photo wall~").withColor(0xFF9FD0), true);
    }

    /** A selfie from her: a real in-game photo if she's loaded, else a posed one. look = outfit to wear in it ("" = as she is). */
    public static void selfie(MinecraftServer server, UUID owner, GirlFriendEntity gf, String caption, String look) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        Snapshot s = GIRLS.get(owner);
        if (player == null || s == null) return;
        s.lastText = server.getTickCount();
        String posed = look == null || look.isEmpty() ? s.clothes : look;
        if (gf == null || gf.level() != player.level() || !gf.takeSelfie(player, caption, look == null ? "" : look, s.skin, posed)) {
            send(server, owner, caption, true, posed);
        }
    }

    /** Her love quiz: question, accepted answers ("a|b"), the answer to show. */
    private static String[] quiz(GirlFriendEntity gf, int q) {
        String bday = gf == null ? "?" : gf.life().bigDays().herBirthdayText();
        String married = gf != null && gf.life().home().isMarried() ? "yes" : "not yet";
        return switch (q) {
            case 0 -> new String[]{"What's my favorite color? 🤔", "pink", "PINK, obviously"};
            case 1 -> new String[]{"When's my birthday? 🎂 (no peeking!)", bday.toLowerCase(Locale.ROOT).split(" ")[0] + "|" + bday.toLowerCase(Locale.ROOT), bday};
            case 2 -> new String[]{"What's my favorite flower? 🌷", "tulip", "tulips"};
            case 3 -> new String[]{"What do I love more than anything? (hint: it's a person)", "you|me|myself", "YOU, silly"};
            case 4 -> new String[]{"What's my favorite thing to do with you? 🥺", "cuddl|hug|snuggl", "cuddling!!"};
            case 5 -> new String[]{"What am I most scared of? 😨", "thunder|storm", "thunderstorms (hold me)"};
            case 6 -> new String[]{"What's my favorite snack? 🍓", "strawberr|cake", "strawberry cake"};
            default -> new String[]{"Are we married? 💍", married, married};
        };
    }

    /** One flirty (never nude) piece: lingerie or a bikini, blushing. */
    public static String needyLook(RandomSource r) {
        java.util.List<com.beckytidus.girlfriendmod.content.ClothingDef> picks = new java.util.ArrayList<>();
        for (com.beckytidus.girlfriendmod.content.ClothingDef d : com.beckytidus.girlfriendmod.content.GirlfriendContent.clothes().values()) {
            String n = (d.id + " " + d.name).toLowerCase(Locale.ROOT);
            if (d.slot.equals("outfit") && (n.contains("lingerie") || n.contains("babydoll") || n.contains("bikini"))) picks.add(d);
        }
        if (picks.isEmpty()) return "";
        com.beckytidus.girlfriendmod.content.ClothingDef d = picks.get(r.nextInt(picks.size()));
        return new com.beckytidus.girlfriendmod.item.Clothing.Piece(d.id, d.defaultColor, 0xFFFFFF, "solid").encode() + "#blush";
    }

    /** Her tick (server): keep her snapshot fresh. */
    public static void track(GirlFriendEntity gf, UUID owner) {
        Snapshot s = GIRLS.computeIfAbsent(owner, k -> new Snapshot());
        s.entity = gf.getUUID();
        s.level = gf.level().dimension();
        s.chunkX = gf.getBlockX() >> 4;
        s.chunkZ = gf.getBlockZ() >> 4;
        s.name = gf.getDisplayNameForChat();
        String path = gf.getSkinOwnerName().isEmpty() ? GirlfriendSkins.texturePath(gf.getTextureVariant()) : null;
        s.skin = path == null ? "girlfriend-mod:textures/entity/girlfriend_base.png" : "girlfriend-mod:textures/" + path + ".png";
        s.clothes = gf.getClothesSignature();
        s.outfits = gf.getOutfits();
        s.job = gf.getZoneJob();
        s.working = gf.isZoneWorking();
        s.craving = gf.getCravingLevel();
        s.tv = gf.isWatchingTv();
        s.where = gf.life().home().where();
        s.high = gf.getRelationshipTier().atLeast(com.beckytidus.girlfriendmod.util.RelationshipTier.PARTNER);
        s.pos = gf.blockPosition();
        s.activity = activity(gf);
        var plan = gf.life().getDate();
        s.calendar = "met=" + gf.life().metDate() + ";bday=" + gf.getProfile("birthday") + ";engaged=" + gf.life().isEngaged()
            + ";date=" + (plan == null ? "" : plan.type) + ";name=" + gf.getDisplayNameForChat() + ";wed=" + gf.life().home().wedDay();
        var swimPiece = com.beckytidus.girlfriendmod.item.Clothing.read(gf.getWardrobe().getItem(8));
        s.swim = swimPiece == null ? "" : swimPiece.encode();
    }

    private static GirlFriendEntity find(MinecraftServer server, Snapshot s) {
        if (s == null || s.entity == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(s.entity) instanceof GirlFriendEntity gf && gf.isAlive()) return gf;
        }
        return null;
    }

    // ---------------------------------------------------------------- you text her

    private static void onText(ServerPlayer player, String raw) {
        String text = raw.trim();
        if (text.isEmpty()) return;
        Snapshot s = GIRLS.get(player.getUUID());
        if (text.equals("__call__")) {
            call(player, s);
            return;
        }
        if (s == null) {
            player.sendSystemMessage(Component.literal("No one to text yet~").withColor(0xB8A9BE));
            return;
        }
        if (text.equals("__calendar__")) {
            ServerPlayNetworking.send(player, new PhonePayloads.Message("__calendar__", "", "", s.calendar));
            return;
        }
        if (text.startsWith("__like__:")) {
            String poster = text.substring(9);
            GirlFriendEntity g = find(((ServerLevel) player.level()).getServer(), s);
            if (poster.equals(s.name)) {
                queue(player, ((ServerLevel) player.level()).getServer().getTickCount() + 60, pick(player.getRandom(), "You liked my post 🥺💕", "Stop liking my posts and come kiss me instead 😘", "Hehe I posted that for YOU ♥"), false, null);
                if (g != null) g.addAffection(1);
            } else if (++s.friendLikes % 3 == 0) {
                queue(player, ((ServerLevel) player.level()).getServer().getTickCount() + 60, pick(player.getRandom(), "Why do you keep liking " + poster + "'s posts?? 🙄", "...I saw that you liked " + poster + "'s post. Again. 😒",
                    "Is " + poster + " prettier than me or something?? 🥺"), false, null);
                if (g != null) g.life().home().onFriendLiked(player, poster);
            }
            return;
        }
        if (text.equals("__video__")) {
            ServerPlayNetworking.send(player, new PhonePayloads.Message("__video__", s.activity, s.skin, s.clothes));
            // the live picture of the room she's in (off switch: live_video_call in settings.json)
            GirlFriendEntity cam = com.beckytidus.girlfriendmod.util.ModSettings.liveVideoCall ? find(((ServerLevel) player.level()).getServer(), s) : null;
            if (cam != null && cam.distanceToSqr(player) > 12 * 12) {
                long now = ((ServerLevel) player.level()).getServer().getTickCount();
                Long last = LAST_FRAME.get(player.getUUID());
                if (last == null || now - last > 600) VideoCam.sitForCall(cam); // a new call: she curls up on the couch
                LAST_FRAME.put(player.getUUID(), now);
                ServerPlayNetworking.send(player, new PhonePayloads.Message("__frame__", VideoCam.encode(VideoCam.capture(cam)), cam.isSitting() ? "sit" : "stand", ""));
            }
            return;
        }
        s.ignored = 0;
        GirlFriendEntity loaded = find(((ServerLevel) player.level()).getServer(), s);
        if (loaded != null) loaded.life().onPlayerTexted(text);
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        long now = server.getTickCount();
        RandomSource r = player.getRandom();
        String low = text.toLowerCase(Locale.ROOT);
        long delay = 40 + r.nextInt(80);
        // answering her love quiz
        if (s.quizQ >= 0) {
            int q = s.quizQ;
            s.quizQ = -1;
            String[] quiz = quiz(loaded, q);
            boolean right = false;
            for (String a : quiz[1].split("\\|")) if (low.contains(a)) right = true;
            if (right) s.quizScore++;
            queue(player, now + delay, right ? pick(r, "CORRECT!! 🥰 You really know me~", "Yesss! 💕 That's my man.", "Awww, you remembered!! +1 point~")
                    + " (Score: " + s.quizScore + "/" + s.quizAsked + ")"
                : pick(r, "Wrong!! 😤 It's " + quiz[2] + "! I'm telling everyone.", "Nooo~ it's " + quiz[2] + "! Study me harder, mister 😤") + " (Score: " + s.quizScore + "/" + s.quizAsked + ")",
                false, null);
            return;
        }
        // she's right next to you: no texting, she just answers out loud (and teases you a little)
        GirlFriendEntity beside = find(server, s);
        if (beside != null && beside.level() == player.level() && beside.distanceToSqr(player) < 24 * 24) {
            com.beckytidus.girlfriendmod.talk.Brain.Reply spoken = com.beckytidus.girlfriendmod.talk.Bridge.brain(beside, player).reply(text, false);
            String tease = r.nextInt(3) == 0 ? pick(r, "*looks up from her phone* I'm right HERE, silly~ ", "*giggles* Why are you texting me? I'm next to you~ ",
                "*reads it and looks at you* ...You could've just said it~ ") : "";
            if (!spoken.isEmpty() || !tease.isEmpty())
                com.beckytidus.girlfriendmod.dialogue.DelayedChatReply.scheduleTyped(player, beside, (tease + spoken.joined()).trim());
            return;
        }
        if (low.matches(".*\\b(outfits?|clothes)\\b.*") && low.matches(".*\\b(show|see|all|try)\\b.*")) {
            queue(player, now + delay, "Okay okay~ fashion show time! 📸", false, null);
            long t = now + delay + 60;
            java.util.List<String> show = new java.util.ArrayList<>(java.util.Arrays.asList(s.outfits));
            java.util.Collections.shuffle(show, new java.util.Random(r.nextLong()));
            if (show.size() > 6) show = show.subList(0, 6);
            for (String outfit : show) {
                String sig = outfitSignature(outfit);
                if (sig.isEmpty()) continue;
                queue(player, t, pick(r, "How about this one? ♥", "Cute or cuter? 😊", "This one's my favorite~", "Hehe, do you like it?"), true, sig);
                t += 80;
            }
            if (t == now + delay + 60) queue(player, t, "Oh... I don't have any saved outfits yet! Dress me up and save some~", false, null);
            return;
        }
        if (low.matches(".*\\b(pic|pics|photo|photos|selfie|picture|pictures|send me)\\b.*")
            && low.matches(".*\\b(lingerie|spicy|sexy|hot|naughty|something cute|cute one|for me only|just for me|bikini|underwear|bedroom)\\b.*")) {
            // a flirty one (never nude): lingerie, a babydoll or a bikini, blushing
            queue(player, now + delay, pick(r, "*bites her lip* ...okay. Just for you, baby~ 😳", "Hehe~ give me a minute... don't look yet 🙈", "You're so needy~ I love it. One sec 😳"), false, null);
            GirlFriendEntity asked = find(server, s);
            String cap = pick(r, "Only you get to see this, okay? 😳💕", "Do you like it? I wore it for you~ 🙈", "*blushes* Don't show ANYONE. This is ours~",
                "Now you have to come home faster 😳♥", "Awww, you're staring, aren't you? Good~ 💋");
            String look = needyLook(r);
            com.beckytidus.girlfriendmod.util.Later.run((int) delay + 40, () -> selfie(server, player.getUUID(), asked, cap, look.isEmpty() ? "" : look));
            return;
        }
        if (low.matches(".*\\b(pic|pics|photo|photos|selfie|picture|pictures|send me)\\b.*")) {
            queue(player, now + delay, pick(r, "Hehe one sec~ *fixes hair*", "Only for you~", "Okay, don't laugh!"), false, null);
            GirlFriendEntity asked = find(server, s);
            String cap = pick(r, "Here you go ♥", "Here's me thinking about you~", "Do I look cute? Be honest!", "Miss me yet? ♥");
            com.beckytidus.girlfriendmod.util.Later.run((int) delay + 30, () -> selfie(server, player.getUUID(), asked, cap, ""));
            return;
        }
        GirlFriendEntity gf = find(server, s);
        String reply = null;
        if (gf != null && low.contains("where") && !low.contains("where are you")) {
            String w = gf.life().helper().whereIs(low, player.blockPosition(), player.level().dimension().toString());
            if (w != null) reply = w;
        }
        if (reply == null && gf != null) reply = gf.life().extras().findItem(low);
        if (reply == null && gf != null && low.matches(".*\\b(mining trip|go mining|go on a mining)\\b.*")) reply = gf.life().chores().startTrip();
        if (reply == null && gf != null && gf.life().romance().onWords(player, low)) reply = "...I didn't think you'd notice 🥺 come home and hold me?";
        if (reply == null && low.matches(".*\\b(where are you|where r u|wya|come here|come home)\\b.*")) {
            boolean near = gf != null && gf.level() == player.level() && gf.distanceToSqr(player) < 48 * 48;
            reply = near ? pick(r, "Right here silly~ turn around! ♥", "I'm close by! Come find me~")
                : s.where != null ? pick(r, "At " + s.where + " ♥ come find me~", "I'm at " + s.where + "! Hurry back~")
                : pick(r, "At home waiting for you ♥", "Home~ hurry back!", "Where you left me, keeping the bed warm~");
        }
        if (reply != null) {
            queue(player, now + delay, reply, false, null);
            return;
        }
        // her brain, in texting mode: may come as two or three texts in a row
        com.beckytidus.girlfriendmod.talk.Brain.Reply texts = brainFor(player, s, gf).reply(text, true);
        if (texts.isEmpty()) texts.lines.add(pick(r, "hehe~ ♥", "aww 🥺", "I miss you!! come home soon?"));
        long at = now + delay;
        for (String t : texts.lines) {
            queue(player, at, t, false, null);
            at += 30 + Math.min(80, t.length());
        }
        if (gf != null && texts.affection > 0) gf.addAffection(texts.affection);
    }

    /** Her talking brain for texts: works even when her area isn't loaded. */
    private static com.beckytidus.girlfriendmod.talk.Brain brainFor(ServerPlayer player, Snapshot s, GirlFriendEntity gf) {
        if (gf != null) return com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, player);
        UUID id = s.entity != null ? s.entity : player.getUUID();
        com.beckytidus.girlfriendmod.talk.Mind m = com.beckytidus.girlfriendmod.talk.Mind.of(id);
        com.beckytidus.girlfriendmod.talk.Mind.own(player.getUUID(), id);
        return new com.beckytidus.girlfriendmod.talk.Brain(new com.beckytidus.girlfriendmod.talk.Bridge(null, player, m, s.name, s.activity, id.getMostSignificantBits()), m);
    }

    // ---------------------------------------------------------------- calls: she comes to you right away

    private record Call(UUID player, long until) {
    }

    private static final List<Call> CALLS = new ArrayList<>();

    private static void call(ServerPlayer player, Snapshot s) {
        if (s == null) {
            player.sendSystemMessage(Component.literal("No one to call yet~").withColor(0xB8A9BE));
            return;
        }
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        player.sendSystemMessage(Component.literal("Calling " + s.name + "...").withColor(0xFF9FD0));
        GirlFriendEntity gf = find(server, s);
        if (gf == null && s.level != null) {
            ServerLevel level = server.getLevel(s.level);
            if (level != null) level.setChunkForced(s.chunkX, s.chunkZ, true);
        }
        CALLS.add(new Call(player.getUUID(), server.getTickCount() + 200));
    }

    private static void tickCalls(MinecraftServer server) {
        long now = server.getTickCount();
        for (Iterator<Call> it = CALLS.iterator(); it.hasNext(); ) {
            Call c = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(c.player());
            Snapshot s = GIRLS.get(c.player());
            if (player == null || s == null) {
                it.remove();
                continue;
            }
            GirlFriendEntity gf = find(server, s);
            if (gf == null && now < c.until()) continue;
            it.remove();
            if (s.level != null) {
                ServerLevel old = server.getLevel(s.level);
                if (old != null) old.setChunkForced(s.chunkX, s.chunkZ, false);
            }
            if (gf == null) {
                player.sendSystemMessage(Component.literal("" + s.name + " didn't pick up... is she okay?").withColor(0xB8A9BE));
                continue;
            }
            if (gf.getSession() != null) gf.getSession().stop(player);
            gf.teleportTo((ServerLevel) player.level(), player.getX(), player.getY(), player.getZ(), java.util.Set.of(), player.getYRot() + 180f, 0f, false);
            send(server, c.player(), gf.pick("On my way!! *appears next to you* Hi~ ♥", "You called? *runs into your arms*", "I'm here, I'm here! Missed you~"), false, null);
        }
    }

    private static String outfitSignature(String saved) {
        StringBuilder sb = new StringBuilder();
        for (String e : saved.split(",")) {
            int at = e.indexOf('@');
            if (at <= 0) continue;
            if (!sb.isEmpty()) sb.append(';');
            sb.append(e.substring(at + 1));
        }
        return sb.toString();
    }

    private static String pick(RandomSource r, String... options) {
        return options[r.nextInt(options.length)];
    }

    private static void queue(ServerPlayer player, long at, String text, boolean selfie, String clothes) {
        QUEUE.add(new Pending(player.getUUID(), at, text, selfie, clothes));
    }

    // ---------------------------------------------------------------- she texts you

    /** Send a text (or selfie) to her owner now, if they're online. */
    public static void send(MinecraftServer server, UUID owner, String text, boolean selfie, String clothes) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        Snapshot s = GIRLS.get(owner);
        if (player == null || s == null) return;
        String sig = clothes != null ? clothes : s.clothes;
        text = com.beckytidus.girlfriendmod.util.GirlfriendText.clean(text);
        // she doesn't text you when she's standing right next to you, and never the same text twice in a row
        GirlFriendEntity near = find(server, s);
        if (near != null && near.level() == player.level() && near.distanceToSqr(player) < 24 * 24) return;
        if (text.equals(s.lastBody) && server.getTickCount() - s.lastText < 12000) return;
        s.lastBody = text;
        ServerPlayNetworking.send(player, new PhonePayloads.Message(s.name, text, selfie ? s.skin : "", selfie ? sig : ""));
        player.sendSystemMessage(Component.literal("[Phone] " + s.name + ": " + (selfie ? "[photo] " : "") + text).withColor(0xFF9FD0));
        s.lastText = server.getTickCount();
    }

    public static void textOwner(GirlFriendEntity gf, String text, boolean selfie) {
        if (!(gf.level() instanceof ServerLevel level) || gf.getOwner() == null) return;
        send(level.getServer(), gf.getOwner().getUUID(), text, selfie, null);
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        if (!CALLS.isEmpty()) tickCalls(server);
        for (Iterator<Pending> it = QUEUE.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.at() > now) continue;
            it.remove();
            send(server, p.player(), p.text(), p.selfie(), p.clothes());
        }
        // social feed: she (and her friends) post now and then
        if (now % 2400 == 1200) {
            for (Map.Entry<UUID, Snapshot> e : GIRLS.entrySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
                Snapshot s = e.getValue();
                if (player == null) continue;
                RandomSource r = player.getRandom();
                String[] friends = com.beckytidus.girlfriendmod.entity.FriendEntity.NAMES;
                if (r.nextInt(5) == 0) {
                    // her post, with a friend's comment underneath ("||" starts a comment)
                    String caption = pick(r, "Outfit of the day~ ✨ #ootd", "Feeling cute today 💕", "Home sweet home 🏡 #blessed",
                        "Guess who's thinking about her favorite person? 🙈", "New look! Rate it 1-10 (it's a 10)", "Sunday vibes ☀️", "Taken. Happily. 💍✨",
                        "He said I look cute today so I'm posting it 🙈", "Cozy night in with my favorite person 🕯️", "Mirror selfie because I can 💅");
                    String friend = friends[r.nextInt(friends.length)];
                    caption += "||" + friend + ": " + pick(r, "STOP you're so pretty 😍", "omg the outfit!!", "you two are disgustingly cute 🙄💕",
                        "need a boyfriend like yours ngl", "QUEEN 👑", "save some cuteness for the rest of us!!");
                    ServerPlayNetworking.send(player, new PhonePayloads.Message("__post__:" + s.name, caption, s.skin, s.clothes));
                }
                if (r.nextInt(6) == 0) {
                    int i = r.nextInt(friends.length);
                    String caption = pick(r, "Girls' day out!! 💅", "New hair, who dis 💇‍♀️", "Beach day 🌊☀️", "Brunch with the besties 🥞", "Mood: cozy 🍂",
                        "Can't stop smiling today 😊", "Thrift haul!! 🛍️", "Golden hour hits different ✨", "Coffee first, everything else later ☕",
                        "Date night ready 💄", "Rainy day = sweater weather 🌧️", "Found the cutest café today 🍰");
                    if (r.nextInt(3) == 0) caption += "||" + s.name + ": " + pick(r, "cute!! 💕", "love this on you~", "omg where's that from??", "pretty girl 😘");
                    ServerPlayNetworking.send(player, new PhonePayloads.Message("__post__:" + friends[i], caption,
                        "girlfriend-mod:textures/entity/friend_" + (1 + i % 4) + ".png", randomOutfit(r)));
                }
            }
        }
        // good morning / goodnight texts (in-game time) when you're apart
        if (now % 100 == 0) {
            long t = server.overworld().getOverworldClockTime() % 24000, day = com.beckytidus.girlfriendmod.util.GameCalendar.day(server.overworld());
            for (Map.Entry<UUID, Snapshot> e : GIRLS.entrySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
                Snapshot s = e.getValue();
                if (player == null) continue;
                GirlFriendEntity gf = find(server, s);
                boolean apart = gf == null || gf.level() != player.level() || gf.distanceToSqr(player) > 48 * 48;
                if (!apart || now - s.lastText < 3600) continue;
                RandomSource r = player.getRandom();
                if (t > 300 && t < 2500 && s.morningDay != day) {
                    s.morningDay = day;
                    send(server, e.getKey(), pick(r, "Good morning ☀️ I hope you slept well~ I missed waking up next to you", "Morning, sleepyhead! ☀️ Eat breakfast, okay? Love you ♥",
                        "Good morning!! First thought today: you. As always 💕"), false, null);
                    GirlFriendEntity her = find(server, e.getValue());
                    Snapshot qs = e.getValue();
                    if (day - qs.quizDay >= 2 && r.nextInt(2) == 0) {
                        qs.quizDay = day;
                        qs.quizQ = r.nextInt(8);
                        qs.quizAsked++;
                        queue(player, now + 600, "💕 LOVE QUIZ 💕 " + quiz(her, qs.quizQ)[0], false, null);
                    }
                    if (her != null) {
                        // a reason she loves you, and how long you've been together on the big days
                        java.util.List<String> reasons = her.life().romance().reasonsPages();
                        String txt = String.join("\n", reasons).replaceAll("💗[^\n]*\n", "");
                        String[] lines = txt.split("\n");
                        java.util.List<String> real = new java.util.ArrayList<>();
                        for (String l : lines) if (l.matches("\\d+\\. .*")) real.add(l.replaceFirst("\\d+\\. ", ""));
                        if (!real.isEmpty() && r.nextInt(2) == 0)
                            queue(player, now + 200, "Reason I love you #" + (1 + r.nextInt(real.size())) + ": " + real.get(r.nextInt(real.size())) + " 💕", false, null);
                        long met = her.life().metDay();
                        if (met >= 0 && day > met && (day - met) % 7 == 0)
                            queue(player, now + 400, "We've been together " + (day - met) + " days today!! 🥺💕 Best " + (day - met) + " days of my life.", false, null);
                    }
                } else if (t > 13000 && t < 15000 && s.nightDay != day) {
                    s.nightDay = day;
                    if (r.nextInt(3) == 0) {
                        // a goodnight selfie from bed (pajamas or something cute, never nude)
                        String look = r.nextBoolean() ? needyLook(r) : "pajamas:F4A6C8:FFFFFF:hearts#blush";
                        selfie(server, e.getKey(), find(server, e.getValue()), pick(r, "In bed without you... 🥺 this is what you're missing~ 🌙",
                            "Goodnight, baby 😳 come home and cuddle me?", "Awww I can't sleep without you... *sends this* 🌙💕"), look);
                    } else send(server, e.getKey(), pick(r, "Goodnight 🌙 come to bed soon... it's cold without you", "Night night ♥ dream of me, okay? 🌙",
                        "It's late... I'm in bed hugging your pillow. Goodnight, I love you 🌙"), false, null);
                }
            }
        }
        // when you've been away a long while, she texts first (works even if her area isn't loaded)
        if (now % 1200 != 0) return;
        for (Map.Entry<UUID, Snapshot> e : GIRLS.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            Snapshot s = e.getValue();
            if (player == null || now - s.lastText < 12000) continue;
            GirlFriendEntity gf = find(server, s);
            boolean away = gf == null || gf.level() != player.level() || gf.distanceToSqr(player) > 64 * 64;
            if (!away || player.getRandom().nextInt(4) != 0) continue;
            RandomSource r = player.getRandom();
            if ((s.craving >= 50 && r.nextInt(2) == 0) || r.nextInt(4) == 0) {
                // extra needy: a flirty (never nude) photo in her swimwear or underwear, blushing
                String caption = pick(r, "I miss you so much... 😳 don't show anyone, okay?", "Thinking about you... come home soon? 😳",
                    "*blushes* just for you~ hurry back ♥", "It's lonely without you... 😳 come cuddle me?");
                String look = needyLook(r);
                selfie(server, e.getKey(), gf, caption, look.isEmpty() ? (s.swim.isEmpty() ? "" : s.swim) + "#blush" : look);
                s.ignored++;
                continue;
            }
            if (r.nextInt(4) == 0) {
                selfie(server, e.getKey(), gf, pick(r, "Thinking about you~", "Wish you were here ♥", "Look what I'm wearing today~"), "");
                continue;
            }
            if (s.high && r.nextInt(3) == 0) {
                send(server, e.getKey(), com.beckytidus.girlfriendmod.interaction.HomeLife.obsessedText(r), false, null);
                s.ignored++;
                continue;
            }
            s.ignored++;
            // what she's doing, what you're doing, a question about you, missing you: from her brain
            com.beckytidus.girlfriendmod.talk.Brain.Reply thought = brainFor(player, s, gf).thought(true);
            long at = now;
            for (String t : thought.lines) {
                queue(player, at, t, false, null);
                at += 40 + Math.min(80, t.length());
            }
            if (thought.isEmpty()) send(server, e.getKey(), pick(r, "I miss you 🥺", "When are you coming home? ♥"), false, null);
        }
    }
}
