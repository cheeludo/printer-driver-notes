package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.dialogue.HugAndHitResponses;
import com.beckytidus.girlfriendmod.dialogue.TalkHandler;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import java.util.List;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import com.beckytidus.girlfriendmod.util.SkinService;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

public final class GirlfriendActions {
    private static final double MAX_DISTANCE = 10.0;

    private GirlfriendActions() {
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(GirlfriendActionPayload.TYPE, GirlfriendActionPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GirlfriendContentPayload.TYPE, GirlfriendContentPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FadePayload.TYPE, FadePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WherePayload.TYPE, WherePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VoicePayload.TYPE, VoicePayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GirlfriendActionPayload.TYPE, (payload, context) -> handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(com.beckytidus.girlfriendmod.jet.JetFirePayload.TYPE, com.beckytidus.girlfriendmod.jet.JetFirePayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.jet.JetFirePayload.TYPE, (payload, context) -> com.beckytidus.girlfriendmod.jet.JetWeapons.handle(payload, context.player()));
        PayloadTypeRegistry.serverboundPlay().register(FramePhotoPayload.TYPE, FramePhotoPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FramePhotoPayload.TYPE, (payload, context) -> FramePhotoPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(BlackjackPayload.TYPE, BlackjackPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BlackjackPayload.TYPE, (payload, context) -> BlackjackPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(HifiPayload.TYPE, HifiPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HifiPayload.TYPE, (payload, context) -> HifiPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(SortPayload.TYPE, SortPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SortPayload.TYPE, (payload, context) -> SortPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(CasinoPayload.TYPE, CasinoPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CasinoPayload.TYPE, (payload, context) -> CasinoPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(SewPayload.TYPE, SewPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SewPayload.TYPE, (payload, context) -> SewPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(ReloadClothesPayload.TYPE, ReloadClothesPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReloadClothesPayload.TYPE, (payload, context) -> ReloadClothesPayload.handle(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(StudioImportPayload.TYPE, StudioImportPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StudioImportPayload.TYPE, (payload, context) -> StudioImportPayload.handle(context.player(), payload));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            List<String> parts = GirlfriendContent.syncParts();
            for (int i = 0; i < parts.size(); i++) sender.sendPacket(new GirlfriendContentPayload(i == 0, parts.get(i)));
        });
    }

    /** After /girlfriend reload: send the new content to everyone online. */
    public static void syncToAll(MinecraftServer server) {
        List<String> parts = GirlfriendContent.syncParts();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (int i = 0; i < parts.size(); i++) ServerPlayNetworking.send(p, new GirlfriendContentPayload(i == 0, parts.get(i)));
        }
    }

    /** Her figure sliders: "bust=1.4" sets one, "bust+" / "bust-" nudges it. */
    private static void figure(GirlFriendEntity gf, String a) {
        int eq = a.indexOf('=');
        if (eq > 0) { // a slider: set it straight to the value
            float v;
            try {
                v = Float.parseFloat(a.substring(eq + 1));
            } catch (NumberFormatException e) {
                return;
            }
            if (!Float.isFinite(v)) return;
            switch (a.substring(0, eq)) {
                case "bust_shape" -> gf.setBustShape((int) v);
                case "rear_shape" -> gf.setRearShape((int) v);
                case "belly_shape" -> gf.setBellyShape((int) v);
                case "hands_feet" -> gf.setHandsFeet((int) v);
                case "nail_color" -> {
                    gf.setNailColor((int) v);
                    // (a new colour: she has a look at them)
                    if (gf.getNailColor() > 0 && com.beckytidus.girlfriendmod.anim.Emotes.byName("admire_nails") > 0)
                        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.byName("admire_nails"), 60);
                }
                case "jewelry" -> {
                    gf.setBodyJewelry((int) v);
                    if (gf.getBodyJewelry() > 0 && com.beckytidus.girlfriendmod.anim.Emotes.byName("show_off_hands") > 0)
                        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.byName("show_off_hands"), 60);
                }
                case "rear" -> gf.setRearSize(v);
                case "hips" -> gf.setHipsSize(v);
                case "waist" -> gf.setWaistSize(v);
                case "thighs" -> gf.setThighSize(v);
                default -> gf.setBustSize(v);
            }
            return;
        }
        float step = a.endsWith("+") ? 0.1f : -0.1f;
        if (a.startsWith("rear")) gf.setRearSize(gf.getRearSize() + step);
        else if (a.startsWith("hips")) gf.setHipsSize(gf.getHipsSize() + step);
        else if (a.startsWith("waist")) gf.setWaistSize(gf.getWaistSize() + step);
        else if (a.startsWith("thighs")) gf.setThighSize(gf.getThighSize() + step);
        else gf.setBustSize(gf.getBustSize() + step);
    }

    private static String diaryText(GirlFriendEntity gf) {
        List<String> pages = new java.util.ArrayList<>(gf.life().diaryPages());
        String text = String.join("\u0001", pages);
        while (text.length() > 9000 && pages.size() > 2) {
            pages.remove(1);
            text = String.join("\u0001", pages);
        }
        return text;
    }

    /** Calls her over: she stops waiting and follows you; if she's far (or can't path), she pops up right behind you. */
    public static void call(GirlFriendEntity gf, ServerPlayer player) {
        if (gf.getSession() != null || gf.isPassenger()) {
            player.sendSystemMessage(GirlfriendText.info(gf.getDisplayNameForChat() + " is busy right now~"), true);
            return;
        }
        if (gf.isSitting()) gf.toggleSit();
        gf.setFollowingQuiet(true);
        double d = gf.distanceTo(player);
        if (d > 14 || gf.level() != player.level()) {
            net.minecraft.world.phys.Vec3 look = player.getLookAngle();
            net.minecraft.core.BlockPos spot = net.minecraft.core.BlockPos.containing(player.getX() - look.x * 1.6, player.getY(), player.getZ() - look.z * 1.6);
            if (!player.level().getBlockState(spot).isAir() || !player.level().getBlockState(spot.above()).isAir()) spot = player.blockPosition();
            gf.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            ((net.minecraft.server.level.ServerLevel) player.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, spot.getX() + 0.5, spot.getY() + 1.6, spot.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
        } else gf.getNavigation().moveTo(player, 1.2);
        gf.say(gf.pick("Coming~!", "*hurries over* You called?", "I'm here, I'm here~", "Right behind you, baby."));
        gf.lookAt(player, 30, 30);
    }

    private static void handle(ServerPlayer player, GirlfriendActionPayload payload) {
        if (!(player.level().getEntity(payload.entityId()) instanceof GirlFriendEntity gf)) return;
        if (payload.action().equals("dress")) { // dress-up screen (menu, mirror or closet): "slot|piece", empty piece = take it off
            if (!gf.isOwnedBy(player) || gf.distanceToSqr(player) > 48 * 48) return;
            String a = payload.argument();
            int bar = a.indexOf('|');
            if (bar <= 0) return;
            int slot = parseInt(a.substring(0, bar));
            String enc = a.substring(bar + 1);
            com.beckytidus.girlfriendmod.item.Clothing.Piece piece = enc.isEmpty() ? null : com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(enc);
            if (!enc.isEmpty() && piece == null) return;
            gf.dress(slot, piece);
            return;
        }
        if (payload.action().equals("follow_far")) { // the follow key: follow / wait, from across the room
            if (gf.isOwnedBy(player) && gf.distanceToSqr(player) < 64 * 64) gf.toggle();
            return;
        }
        if (payload.action().equals("call")) { // the call key: she comes to you from anywhere close by
            if (gf.isOwnedBy(player) && gf.distanceToSqr(player) < 160 * 160) call(gf, player);
            return;
        }
        double reach = payload.action().startsWith("outfit_") ? 48 : MAX_DISTANCE; // outfits can be managed from the Wardrobe block
        if (!gf.isOwnedBy(player) || gf.distanceToSqr(player) > reach * reach) return;
        // stopping / answering inside an interaction is never rate limited
        switch (payload.action()) {
            case "interaction_stop" -> {
                if (gf.getSession() != null) gf.getSession().stop(player);
                return;
            }
            case "love" -> {
                if (gf.getSession() != null) gf.getSession().love(player, payload.argument());
                return;
            }
            case "figure" -> {
                figure(gf, payload.argument());
                return;
            }
            case "interaction_choice" -> {
                if (gf.getSession() != null) gf.getSession().choose(player, parseInt(payload.argument()));
                return;
            }
            case "talk" -> {
                TalkHandler.onChoice(player, gf, payload.argument());
                return;
            }
            case "talk_start" -> {
                TalkHandler.onStart(gf, payload.argument());
                return;
            }
            default -> {
            }
        }
        long now = ((ServerLevel) player.level()).getGameTime();
        if (!gf.canInteract(player)) return;
        gf.setLastInteractionTick(now);

        switch (payload.action()) {
            case "hug" -> {
                if (affection(gf, HugAndHitResponses.pickHug(gf), 2)) paired(gf, player, "hug", Emotes.HUG);
            }
            case "makeout" -> com.beckytidus.girlfriendmod.interaction.Makeout.start(gf, player);
            case "headpat" -> {
                if (affection(gf, HugAndHitResponses.pickHeadpat(gf), 1)) paired(gf, player, "headpat", Emotes.HEADPAT);
            }
            case "kiss" -> {
                if (gf.getRelationshipTier().atLeast(RelationshipTier.DATING)) {
                    if (affection(gf, "*kisses you* ...Hehe. Again?", 3)) paired(gf, player, "kiss", Emotes.KISS);
                } else {
                    gf.triggerEmote(Emotes.SHY, 30);
                    gf.say("W-wait! Let's go on a few more adventures first~ *blushes*");
                }
            }
            case "highfive" -> {
                if (affection(gf, gf.pick("Up top! *SMACK* Hehe~", "High five! We make a great team!", "Yesss! *high fives you*"), 1)) {
                    paired(gf, player, "highfive", Emotes.HIGHFIVE);
                }
            }
            case "dance" -> {
                if (gf.isSulking()) {
                    gf.say("*turns away* I'm still mad at you...");
                    return;
                }
                gf.say("Dance with me! *spins*");
                gf.playCute(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f);
                gf.setMoodLevel(gf.getMoodLevel() + 5);
                paired(gf, player, "dance", Emotes.DANCE);
            }
            case "interact" -> {
                if (payload.argument().equals("makeout")) {
                    com.beckytidus.girlfriendmod.interaction.Makeout.start(gf, player);
                    return;
                }
                InteractionDef def = GirlfriendContent.interaction(payload.argument());
                if (def == null) return;
                String problem = gf.startInteraction(player, def, false);
                if (problem != null) player.sendSystemMessage(GirlfriendText.info(problem), true);
            }
            case "ask_yes" -> gf.getCraving().accept(player);
            case "ask_no" -> gf.getCraving().decline();
            case "inventory" -> gf.openInventory(player);
            case "wardrobe" -> com.beckytidus.girlfriendmod.interaction.Wardrobe.open(gf, player);
            case "profile" -> gf.setProfileFrom(payload.argument(), player);
            case "zone_job" -> gf.cycleZoneJob();
            case "timeline" -> net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new com.beckytidus.girlfriendmod.phone.PhonePayloads.Book("Timeline:" + gf.getDisplayNameForChat(), gf.life().timelineText()));
            case "diary" -> net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new com.beckytidus.girlfriendmod.phone.PhonePayloads.Book("Diary", diaryText(gf)));
            case "date" -> {
                String[] p = payload.argument().split(",");
                if (p.length == 3) {
                    try {
                        gf.life().planDate(player, Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2]);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            case "sign_set" -> {
                String[] p = payload.argument().split("\\|", -1);
                String[] xyz = p[0].split(",");
                if (p.length == 3 && xyz.length == 3) {
                    try {
                        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                        if (pos.distSqr(player.blockPosition()) < 16 * 16) gf.life().home().setHome(pos, p[1].length() > 32 ? p[1].substring(0, 32) : p[1], p[2]);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            case "homes" -> {
                var home = gf.life().home();
                StringBuilder sb = new StringBuilder();
                sb.append(home.homeLevel()).append('|').append(com.beckytidus.girlfriendmod.interaction.HomeLife.LEVEL_NAMES[home.homeLevel()]).append('|')
                    .append(String.join(";", home.wishList())).append('|').append(home.dayMood()).append('|').append(home.todoLabel());
                for (var h : home.homes().values())
                    sb.append('\n').append(h.sign).append('|').append(h.name).append('|').append(h.kind).append('|').append(home.activeHome() == h ? "1" : "0");
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__homes__", "", "", sb.toString()));
            }
            case "home_go" -> {
                try {
                    gf.life().home().goTo(player, Long.parseLong(payload.argument()));
                } catch (NumberFormatException ignored) {
                }
            }
            case "wish_skip" -> gf.life().home().skipWish();
            case "backpack" -> {
                var bag = gf.getBackpack();
                if (bag == null) {
                    gf.say("I don't have a backpack yet~ (Craft me an Adventurer's Backpack? Pleeease?)");
                } else {
                    player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) -> new net.minecraft.world.inventory.ChestMenu(
                        net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inv, bag, 3), net.minecraft.network.chat.Component.literal(gf.getDisplayNameForChat() + "'s backpack 🎒")));
                }
            }
            case "places" -> {
                StringBuilder sb = new StringBuilder();
                for (String pl : gf.life().helper().places()) {
                    if (!sb.isEmpty()) sb.append('\n');
                    sb.append(pl);
                }
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__places__", "", "", sb.toString()));
            }
            case "place_compass" -> {
                try {
                    net.minecraft.world.item.ItemStack c = gf.life().helper().placeCompass(Integer.parseInt(payload.argument()));
                    if (!c.isEmpty()) {
                        if (!player.getInventory().add(c)) player.drop(c, false, net.minecraft.util.Prediction.SERVER_ONLY);
                        gf.say("Here~ this compass points the way. Follow it and I'll follow you!");
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            case "date_cancel" -> {
                if (gf.life().getDate() != null) {
                    gf.life().cancelDate();
                    gf.say("Aww, okay... another time then~");
                }
            }
            case "stare" -> gf.onStaredAt();
            case "outfit_save" -> { // "time|name"
                String arg = payload.argument();
                int bar = arg.indexOf('|');
                gf.saveOutfit(bar < 0 ? "" : arg.substring(bar + 1), bar < 0 ? arg : arg.substring(0, bar));
            }
            case "outfit_wear" -> gf.wearOutfit(parseInt(payload.argument()));
            case "outfit_edit" -> { // "index|update" / "index|delete" / "index|time|morning" / "index|rename|New name"
                String[] f = payload.argument().split("\\|", 3);
                if (f.length >= 2) gf.editOutfit(parseInt(f[0]), f[1], f.length > 2 ? f[2] : "");
            }
            case "hair" -> { // "style|RRGGBB" (empty colour = her natural colour)
                String[] f = payload.argument().split("\\|", -1);
                gf.changeHair(player, f[0], f.length > 1 ? f[1] : "");
            }
            case "gather" -> {
                gf.cycleGatherMode();
                gf.say(gf.gatherModeLine());
                gf.triggerEmote(Emotes.NOD, 16);
            }
            case "gifts" -> {
                gf.setGiftsEnabled(!gf.isGiftsEnabled());
                gf.triggerEmote(Emotes.NOD, 16);
                player.sendSystemMessage(GirlfriendText.info(gf.isGiftsEnabled()
                    ? gf.getDisplayNameForChat() + " may give you gifts again."
                    : gf.getDisplayNameForChat() + " won't give you gifts or pick flowers anymore."));
            }
            case "closeness" -> { // "0" let go, "1" hold hands, "2" princess carry, "3" piggyback
                int mode = parseInt(payload.argument());
                if (mode == 0 || gf.getCloseness() == mode) com.beckytidus.girlfriendmod.interaction.Closeness.stop(gf, player, true);
                else {
                    String why = com.beckytidus.girlfriendmod.interaction.Closeness.start(gf, player, mode);
                    if (why != null) player.sendSystemMessage(com.beckytidus.girlfriendmod.util.GirlfriendText.info(why), true);
                }
            }
            case "music" -> gf.hearMusic(payload.argument(), player); // "title|jukebox pos" (empty title = stopped)
            case "dream" -> gf.life().dreamt();
            case "arcade" -> gf.life().sweet().arcade(player, parseInt(payload.argument()));
            case "radio" -> gf.life().sweet().radio(player, payload.argument());
            case "dance_done" -> { // the slow dance ended: score 0..100
                int score = parseInt(payload.argument());
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
                gf.say(score >= 80 ? gf.pick("*rests her head on your chest* You're a really good dancer... don't let go yet 💕", "That was like a movie~ 🥺💕")
                    : score >= 50 ? gf.pick("*giggles* Only stepped on me a little~ I loved it.", "Again? Pleeease~") : gf.pick("*limps dramatically* My toes!! ...again tomorrow? Hehe 💕", "We'll take dance lessons. Together. It's a date."));
                gf.addAffection(score >= 80 ? 4 : 2);
                gf.life().romance().love("touch");
                gf.life().diary(score >= 80 ? "We slow danced and it was perfect. I didn't want the song to end." : "We slow danced in the living room. He stepped on my toes. Cutest thing ever.");
            }
            case "checkers" -> { // the game ended: "you" or "her" won
                boolean you = payload.argument().equals("you");
                gf.triggerEmote(you ? com.beckytidus.girlfriendmod.anim.Emotes.POUT : com.beckytidus.girlfriendmod.anim.Emotes.CHEER, 40);
                gf.say(you ? gf.pick("Hmph. Beginner's luck~ Rematch? 😤💕", "*pouts* Fine, you win. Your prize is... *kisses your cheek*")
                    : gf.pick("Hehe~ I'm the checkers queen 👑 Kiss the queen.", "*does a little victory dance* Better luck next time, handsome~"));
                gf.addAffection(2);
                gf.life().romance().love("time");
                gf.life().diary(you ? "We played checkers and he beat me. I'm demanding a rematch." : "Checkers night! I won (obviously). He's cute when he loses.");
            }
            case "cook_start" -> com.beckytidus.girlfriendmod.interaction.Cooking.start(gf, player, net.minecraft.core.BlockPos.of(parseLong(payload.argument())));
            case "cook_done" -> { // "stovePos|recipe|stars"
                int bar = payload.argument().indexOf('|');
                if (bar > 0) com.beckytidus.girlfriendmod.interaction.Cooking.finish(gf, player, payload.argument().substring(bar + 1),
                    net.minecraft.core.BlockPos.of(parseLong(payload.argument().substring(0, bar))));
            }
            case "modset" -> {
                String key = payload.argument();
                if (java.util.Set.of("show_date_hud", "winter_snow", "summer_heat", "starter_house", "live_video_call", "auto_scenes", "auto_outfits", "city_traffic", "city_police", "planes").contains(key))
                    com.beckytidus.girlfriendmod.util.ModSettings.toggle(key);
            }
            case "chatter" -> {
                var cfg = com.beckytidus.girlfriendmod.config.GirlfriendConfig.get();
                cfg.chatter = Math.max(0, Math.min(3, parseInt(payload.argument())));
                com.beckytidus.girlfriendmod.config.GirlfriendConfig.save();
                player.sendSystemMessage(GirlfriendText.info(gf.getDisplayNameForChat() + " will talk on her own: "
                    + new String[]{"never (only when you talk to her)", "less often", "normally", "a lot"}[cfg.chatter]), true);
            }
            case "show_photo" -> {
                String what = payload.argument();
                String line = what.contains("photostrip_") ? gf.pick("Our photo booth strip! Look at us~", "Haha, I love the silly one at the bottom.", "We look so cute in that one.")
                    : what.contains("selfie_") ? gf.pick("Aww, I remember that one.", "Look at us! Send me that one.", "That's a good selfie of us.")
                    : gf.pick("Ooh, let me see! That's a nice one.", "You took that? It's really pretty.", "I like that one. Frame it?");
                gf.getLookControl().setLookAt(player);
                gf.say(line);
                if (gf.getRandom().nextInt(4) == 0) gf.addAffection(1);
            }
            case "follow" -> gf.toggle();
            case "sit" -> gf.toggleSit();
            case "forgive" -> gf.forgive();
            case "friendlyfire" -> {
                gf.setFriendlyFire(!gf.isFriendlyFire());
                player.sendSystemMessage(GirlfriendText.info(gf.isFriendlyFire()
                    ? "Friendly fire ON: your hits can hurt " + gf.getDisplayNameForChat() + " (she'll sulk, never fight back)."
                    : "Friendly fire OFF: your swings won't hurt " + gf.getDisplayNameForChat() + "."));
            }
            case "rename" -> {
                String name = payload.argument().strip();
                if (!name.isEmpty()) {
                    gf.setPlayerCustomName(name);
                    gf.say("\"" + gf.getDisplayNameForChat() + "\"... I love it!");
                    gf.triggerEmote(Emotes.HAPPY, 30);
                    gf.spawnHeartParticles();
                }
            }
            case "skin_variant" -> {
                String variant = payload.argument().strip();
                if (!GirlfriendSkins.isValidVariant(variant)) return;
                gf.clearSkinProfile();
                gf.setTextureVariant(variant);
                gf.triggerEmote(Emotes.SPIN, 18);
            }
            case "skin_player" -> {
                SkinService.applyPlayerSkin(player, gf, payload.argument());
                gf.triggerEmote(Emotes.SPIN, 18);
            }
            case "skin_reset" -> {
                gf.clearSkinProfile();
                gf.triggerEmote(Emotes.SPIN, 18);
            }
            default -> {
            }
        }
    }

    /** Plays the paired interaction (both of you animate); falls back to just her emote if it can't start. */
    private static void paired(GirlFriendEntity gf, ServerPlayer player, String interactionId, int fallbackEmote) {
        InteractionDef def = GirlfriendContent.interaction(interactionId);
        if (def == null || gf.isInInteraction() || gf.startInteraction(player, def, true) != null) gf.triggerEmote(fallbackEmote, 40);
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.strip());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** @return false if she's sulking and refused */
    private static boolean affection(GirlFriendEntity gf, String line, int amount) {
        if (gf.isSulking()) {
            gf.say("*turns away* I'm still mad at you...");
            return false;
        }
        gf.say(line);
        gf.addAffection(amount);
        gf.addRelationship(1);
        gf.setMoodLevel(gf.getMoodLevel() + 3);
        gf.spawnHeartParticles();
        gf.playCute(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f);
        if (gf.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 2, 0.3, 0.1, 0.3, 0.0);
        }
        return true;
    }
}
