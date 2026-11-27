package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "She wants that again." Interactions with a "craving" block make her a little more attached
 * every time you finish them. After a content period the craving builds back up; once it's high
 * she comes over with presents (more the longer she waits) and asks. Answer with yes / no in chat
 * or with the buttons in her menu.
 */
public final class CravingTracker {
    private static final int UPDATE_EVERY = 20;
    private static final int ASK_THRESHOLD = 50;
    private static final int ANSWER_WINDOW_TICKS = 1200;
    private static final int TICKS_PER_MINUTE = 1200;

    private static final class Entry {
        float attachment;
        float craving;
        long contentUntil;
        long lastAsk = -1_000_000;
        int unanswered;
    }

    private final GirlFriendEntity gf;
    private final Map<String, Entry> entries = new HashMap<>();
    private String pending = "";
    private long pendingUntil;
    private int clock;

    public CravingTracker(GirlFriendEntity gf) {
        this.gf = gf;
    }

    public void onCompleted(InteractionDef def, long now) {
        InteractionDef.Craving c = def.craving;
        if (c == null || !c.enabled) return;
        Entry e = entries.computeIfAbsent(def.id, k -> new Entry());
        e.attachment = Math.min(100, e.attachment + c.attachmentGain);
        e.craving = 0;
        e.unanswered = 0;
        e.contentUntil = now + (long) (c.contentMinutes * TICKS_PER_MINUTE);
        if (def.id.equals(pending)) clearPending();
        if (!c.afterLines.isEmpty()) gf.say(pick(c.afterLines));
        publish();
    }

    public void tick(Player owner, long now) {
        if (++clock % UPDATE_EVERY != 0) return;
        for (Map.Entry<String, Entry> me : entries.entrySet()) {
            InteractionDef def = GirlfriendContent.interaction(me.getKey());
            Entry e = me.getValue();
            if (def == null || def.craving == null || !def.craving.enabled) continue;
            if (now < e.contentUntil) {
                e.craving = 0;
                continue;
            }
            float perUpdate = 100f * UPDATE_EVERY / (def.craving.buildMinutes * TICKS_PER_MINUTE);
            e.craving = Math.min(100, e.craving + perUpdate * (0.25f + 0.75f * e.attachment / 100f));
        }
        if (!pending.isEmpty() && now > pendingUntil) {
            Entry e = entries.get(pending);
            if (e != null) e.unanswered++;
            clearPending();
        }
        if (pending.isEmpty()) maybeAsk(owner, now);
        publish();
    }

    private void maybeAsk(Player owner, long now) {
        if (gf.isInInteraction() || gf.isSulking() || gf.getTarget() != null) return;
        if (!(owner instanceof ServerPlayer sp) || owner.level() != gf.level() || owner.distanceToSqr(gf) > 20 * 20) return;
        String bestId = null;
        Entry best = null;
        for (Map.Entry<String, Entry> me : entries.entrySet()) {
            if (best == null || me.getValue().craving > best.craving) {
                bestId = me.getKey();
                best = me.getValue();
            }
        }
        if (best == null || best.craving < ASK_THRESHOLD) return;
        InteractionDef def = GirlfriendContent.interaction(bestId);
        if (def == null || def.craving == null) return;
        if (now - best.lastAsk < (long) (def.craving.askEveryMinutes * TICKS_PER_MINUTE)) return;
        if (!gf.getRelationshipTier().atLeast(def.minTier)) return;

        best.lastAsk = now;
        pending = bestId;
        pendingUntil = now + ANSWER_WINDOW_TICKS;
        gf.getNavigation().moveTo(owner, 1.0);
        gf.triggerEmote(Emotes.BEG, 60);

        int gifts = Math.min(def.craving.maxGiftsPerAsk, 1 + best.unanswered + (int) (best.attachment / 35));
        for (int i = 0; i < gifts; i++) {
            ItemStack gift = craveGift(def.craving.giftItems);
            if (!gift.isEmpty()) gf.giveToOwner(gift);
        }
        if (gifts > 0) {
            gf.narrate(gifts == 1 ? "presses a little present into your hands" : "presses " + gifts + " little presents into your hands");
            gf.playCute(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1.1f);
        }
        String line = def.craving.askLines.isEmpty()
            ? "Um... can we do \"" + def.name + "\" again? Pretty please~"
            : pick(def.craving.askLines);
        gf.say(line);
        gf.spawnHeartParticles();
        gf.ask(line, () -> accept(sp), this::decline);
    }

    private ItemStack craveGift(List<String> ids) {
        if (!ids.isEmpty()) {
            String id = ids.get(gf.getRandom().nextInt(ids.size())).strip();
            Identifier key = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            Item item = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
            if (item != null && item != Items.AIR) return new ItemStack(item);
        }
        return gf.pickGiftForTier();
    }

    /** The owner said yes (chat or menu). */
    public void accept(ServerPlayer player) {
        if (pending.isEmpty()) return;
        gf.asks().cancel(player, true);
        InteractionDef def = GirlfriendContent.interaction(pending);
        String id = pending;
        clearPending();
        if (def == null) return;
        if (def.craving != null && !def.craving.yesLines.isEmpty()) gf.say(pick(def.craving.yesLines));
        String problem = gf.startInteraction(player, def, true);
        if (problem != null) {
            gf.say("Aww, maybe in a little bit then~");
            Entry e = entries.get(id);
            if (e != null) e.lastAsk = gf.getWorldTime();
        }
    }

    /** The owner said "not now". She's sweet about it and will ask again later (with more presents). */
    public void decline() {
        if (pending.isEmpty()) return;
        if (gf.getOwner() instanceof ServerPlayer op) gf.asks().cancel(op, true);
        InteractionDef def = GirlfriendContent.interaction(pending);
        Entry e = entries.get(pending);
        if (e != null) e.unanswered++;
        clearPending();
        if (def != null && def.craving != null && !def.craving.noLines.isEmpty()) {
            gf.say(pick(def.craving.noLines));
        } else {
            gf.say(gf.pick("Okay~ later then! *hugs your arm*", "Hehe, I can wait. You're worth it!", "Mhm! I'll ask again soon~"));
        }
        gf.triggerEmote(Emotes.SHY, 30);
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }

    private void clearPending() {
        pending = "";
        gf.setPendingAsk("");
    }

    private void publish() {
        float max = 0;
        for (Entry e : entries.values()) max = Math.max(max, e.craving);
        gf.setCravingLevel(Math.round(max));
        gf.setPendingAsk(pending);
    }

    private String pick(List<String> lines) {
        Player owner = gf.getOwner();
        return lines.get(gf.getRandom().nextInt(lines.size()))
            .replace("{name}", gf.getDisplayNameForChat())
            .replace("{player}", gf.callName(owner));
    }

    // ------------------------------------------------------------------ save

    public String save() {
        JsonObject root = new JsonObject();
        for (Map.Entry<String, Entry> me : entries.entrySet()) {
            Entry e = me.getValue();
            JsonObject o = new JsonObject();
            o.addProperty("attachment", e.attachment);
            o.addProperty("craving", e.craving);
            o.addProperty("content_until", e.contentUntil);
            o.addProperty("last_ask", e.lastAsk);
            o.addProperty("unanswered", e.unanswered);
            root.add(me.getKey(), o);
        }
        return root.toString();
    }

    public void load(String json) {
        entries.clear();
        if (json == null || json.isBlank()) return;
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (String key : root.keySet()) {
                JsonObject o = root.getAsJsonObject(key);
                Entry e = new Entry();
                e.attachment = o.get("attachment").getAsFloat();
                e.craving = o.get("craving").getAsFloat();
                e.contentUntil = o.get("content_until").getAsLong();
                e.lastAsk = o.get("last_ask").getAsLong();
                e.unanswered = o.get("unanswered").getAsInt();
                entries.put(key, e);
            }
        } catch (Exception ignored) {
            entries.clear();
        }
    }
}
