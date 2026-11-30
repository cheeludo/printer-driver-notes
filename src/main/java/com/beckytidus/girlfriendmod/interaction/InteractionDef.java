package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.anim.Animation;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One interaction from interactions/*.json. See GUIDE.md for every field. */
public final class InteractionDef {
    public final String id;
    public final String name;
    public final String description;
    public final boolean showInMenu;
    public final int menuOrder;

    // requirements
    public final RelationshipTier minTier;
    public final int minMood;
    public final int minAffection;
    public final boolean allowWhileSulking;
    public final int cooldownTicks;

    // placement, relative to where the player stands and looks when it starts
    public final float distance;
    public final float side;
    public final float height;
    public final boolean faceEachOther;
    public final float girlfriendYawOffset;
    public final float playerYawOffset;

    // player handling
    /** false = the player isn't moved, turned or animated (e.g. they're asleep in bed). */
    public final boolean movePlayer;
    /** Nobody moves: you both stay where you are (sitting in a car, say) and just play the animations. */
    public final boolean inPlace;
    /** Ends (with rewards) when the player stops sleeping. */
    public final boolean untilOwnerWakes;
    public final boolean lockMovement;
    public final boolean cancelOnSneak;
    public final String camera;

    public final List<Stage> stages;
    private final Map<String, Integer> stageIndex = new HashMap<>();

    // on completion
    public final int rewardAffection;
    public final int rewardRelationship;
    public final int rewardMood;
    public final List<String> finishLines;
    /** Hearts from finishing this skip the once-a-day limit (big moments like a whole sunset). */
    public final boolean bonusHearts;

    public final Craving craving;
    /** Optional: tie the interaction to nearby furniture (a bed, a chair...). */
    public final Anchor anchor;
    /** Menu tab: love, fun, furniture. */
    public final String category;
    /** Only in the water (pool scenes): you need to be swimming or standing in water to start it. */
    public final boolean needsWater;
    /** "limo", "jet" or "train": you both have to be aboard one (see ride.Rides). */
    public final String needsRide;

    private InteractionDef(String id, JsonObject j) {
        this.id = id;
        this.name = str(j, "name", prettify(id));
        this.description = str(j, "description", "");
        this.showInMenu = bool(j, "show_in_menu", true);
        String cat = strOrNull(j, "category");
        this.category = cat != null ? cat : j.has("anchor") ? "furniture" : "love";
        this.needsWater = j.has("needs_water") && j.get("needs_water").getAsBoolean();
        this.needsRide = strOrNull(j, "needs_ride");
        this.menuOrder = integer(j, "menu_order", 100);

        JsonObject req = j.has("requires") ? j.getAsJsonObject("requires") : new JsonObject();
        this.minTier = tier(str(req, "tier", "JUST_MET"));
        this.minMood = integer(req, "min_mood", 0);
        this.minAffection = integer(req, "min_affection", 0);
        this.allowWhileSulking = bool(req, "allow_while_sulking", false);
        this.cooldownTicks = integer(j, "cooldown", 0);

        JsonObject pos = j.has("position") ? j.getAsJsonObject("position") : new JsonObject();
        this.distance = flt(pos, "distance", 0.8f);
        this.side = flt(pos, "side", 0f);
        this.height = flt(pos, "height", 0f);
        this.faceEachOther = bool(pos, "face_each_other", true);
        this.girlfriendYawOffset = flt(pos, "girlfriend_yaw_offset", 0f);
        this.playerYawOffset = flt(pos, "player_yaw_offset", 0f);

        this.inPlace = bool(j, "in_place", false);
        this.movePlayer = !inPlace && bool(j, "move_player", true);
        this.untilOwnerWakes = bool(j, "until_owner_wakes", false);
        this.lockMovement = bool(j, "lock_movement", true);
        this.cancelOnSneak = bool(j, "cancel_on_sneak", true);
        this.camera = str(j, "camera", "third_person_back").toLowerCase(Locale.ROOT);

        List<Stage> list = new ArrayList<>();
        if (j.has("stages")) {
            for (JsonElement el : j.getAsJsonArray("stages")) list.add(new Stage(el.getAsJsonObject(), list.size()));
        } else {
            // single-stage shorthand: girlfriend_animation / player_animation / duration / events at top level
            list.add(new Stage(j, 0));
        }
        if (list.isEmpty()) throw new IllegalArgumentException("needs at least one stage");
        this.stages = List.copyOf(list);
        for (Stage s : stages) {
            if (stageIndex.put(s.id, s.index) != null) throw new IllegalArgumentException("two stages are called \"" + s.id + "\"");
        }
        for (Stage s : stages) {
            checkNext(s.next, s.id);
            checkNext(s.timeoutNext, s.id);
            checkNext(s.loveFullNext, s.id);
            for (Choice c : s.choices) checkNext(c.next, s.id);
        }

        JsonObject rewards = j.has("rewards") ? j.getAsJsonObject("rewards") : new JsonObject();
        this.rewardAffection = integer(rewards, "affection", 0);
        this.rewardRelationship = integer(rewards, "relationship", 0);
        this.rewardMood = integer(rewards, "mood", 0);
        this.finishLines = strings(j, "finish_lines");
        this.bonusHearts = j.has("bonus_hearts") && j.get("bonus_hearts").getAsBoolean();

        this.craving = j.has("craving") ? new Craving(j.getAsJsonObject("craving")) : null;
        this.anchor = j.has("anchor") ? new Anchor(j.getAsJsonObject("anchor")) : null;
    }

    public static InteractionDef parse(String id, JsonObject json) {
        return new InteractionDef(id, json);
    }

    private void checkNext(String next, String from) {
        if (next == null || next.equals("end") || next.equals("stop")) return;
        if (!stageIndex.containsKey(next)) throw new IllegalArgumentException("stage \"" + from + "\" points to unknown stage \"" + next + "\"");
    }

    /** Index of the stage to go to, -1 = finish (with rewards), -2 = stop (no rewards). */
    public int resolveNext(Stage from, String next) {
        if (next == null) return from.index + 1 < stages.size() ? from.index + 1 : -1;
        if (next.equals("end")) return -1;
        if (next.equals("stop")) return -2;
        return stageIndex.getOrDefault(next, -1);
    }

    public Stage stage(String stageId) {
        Integer i = stageIndex.get(stageId);
        return i == null ? null : stages.get(i);
    }

    // ------------------------------------------------------------------ parts

    public static final class Stage {
        public final int index;
        public final String id;
        public final String girlfriendAnimation;
        public final String playerAnimation;
        /** Ticks; 0 = length of the girlfriend's (or player's) animation, 100 for looping ones. */
        private final int duration;
        public final String next;
        public final List<Choice> choices;
        public final String choicePrompt;
        /** With choices: ticks to wait for an answer after the stage's duration; 0 = wait forever. */
        public final int choiceTimeout;
        public final String timeoutNext;
        public final List<Event> events;
        /** Body parts (parts/*.json ids) shown or hidden during this stage. */
        public final List<String> showParts;
        public final List<String> hideParts;
        /** Love meter: Shift fills it while this stage plays, and she squeezes in close. */
        public final boolean loveMeter;
        public final String loveAnimationGirlfriend;
        public final String loveAnimationPlayer;
        /** Stage to go to when the meter fills (null = stay and start over). */
        public final String loveFullNext;
        public final List<String> loveLines;
        public final List<String> loveFullLines;
        /** First-person eye position during this stage: {right, up, forward} in blocks from your feet (null = normal). */
        public final float[] eye;
        /** Clothes during this stage: "sleep" (pajamas), "swim", "cold", "none" (no clothes), or null (normal). */
        public final String outfitContext;
        /** 0..1: how much her bust/rear flatten and spread to the sides during this stage (more while squeezing). */
        public final float bustSquish;

        Stage(JsonObject j, int index) {
            this.index = index;
            this.id = str(j, "id", "stage" + (index + 1));
            this.girlfriendAnimation = strOrNull(j, "girlfriend_animation");
            this.playerAnimation = strOrNull(j, "player_animation");
            this.duration = integer(j, "duration", 0);
            this.next = strOrNull(j, "next");
            List<Choice> cs = new ArrayList<>();
            if (j.has("choices")) for (JsonElement el : j.getAsJsonArray("choices")) cs.add(new Choice(el.getAsJsonObject()));
            if (cs.size() > 6) throw new IllegalArgumentException("stage \"" + id + "\" has more than 6 choices");
            this.choices = List.copyOf(cs);
            this.choicePrompt = str(j, "choice_prompt", "");
            this.choiceTimeout = integer(j, "choice_timeout", 0);
            this.timeoutNext = strOrNull(j, "timeout_next");
            List<Event> es = new ArrayList<>();
            if (j.has("events")) for (JsonElement el : j.getAsJsonArray("events")) es.add(new Event(el.getAsJsonObject()));
            this.events = List.copyOf(es);
            this.showParts = strings(j, "show_parts");
            this.hideParts = strings(j, "hide_parts");
            this.loveMeter = j.has("love_meter") && j.get("love_meter").getAsBoolean();
            this.loveAnimationGirlfriend = strOrNull(j, "love_animation_girlfriend");
            this.loveAnimationPlayer = strOrNull(j, "love_animation_player");
            this.loveFullNext = strOrNull(j, "love_full_next");
            this.loveLines = strings(j, "love_lines");
            this.loveFullLines = strings(j, "love_full_lines");
            this.outfitContext = strOrNull(j, "outfit_context");
            if (j.has("eye") && j.get("eye").isJsonArray() && j.getAsJsonArray("eye").size() == 3) {
                JsonArray e = j.getAsJsonArray("eye");
                this.eye = new float[]{e.get(0).getAsFloat(), e.get(1).getAsFloat(), e.get(2).getAsFloat()};
            } else {
                this.eye = null;
            }
            this.bustSquish = j.has("bust_squish") ? Math.clamp(j.get("bust_squish").getAsFloat(), 0f, 1f) : 0f;
        }

        public int durationTicks() {
            if (duration > 0) return duration;
            int best = 0;
            boolean looping = false;
            for (String a : new String[]{girlfriendAnimation, playerAnimation}) {
                Animation anim = GirlfriendContent.animation(a);
                if (anim == null) continue;
                if (anim.loop) looping = true;
                else best = Math.max(best, (int) Math.ceil(anim.durationTicks()));
            }
            if (best == 0) best = looping ? 100 : 40;
            return best;
        }
    }

    public static final class Choice {
        public final String label;
        public final String next;
        public final String say;

        Choice(JsonObject j) {
            this.label = str(j, "label", "...");
            this.next = strOrNull(j, "next");
            this.say = strOrNull(j, "say");
        }
    }

    /** Something that happens at a tick of a stage. Every field is optional. */
    public static final class Event {
        public final int tick;
        public final List<String> say;
        public final String narrate;
        public final String sound;
        public final float volume;
        public final float pitch;
        public final String particle;
        public final int particleCount;
        public final int affection;
        public final int mood;
        /** Her face for a while: blush, wink, sleepy, none. */
        public final String face;
        /** A scripted side effect (see SceneActions): tv_on, fireplace_on, dinner, ... */
        public final String action;

        Event(JsonObject j) {
            this.face = strOrNull(j, "face");
            this.action = strOrNull(j, "action");
            this.tick = integer(j, "t", integer(j, "tick", 0));
            List<String> lines = strings(j, "say");
            this.say = lines;
            this.narrate = strOrNull(j, "narrate");
            this.sound = strOrNull(j, "sound");
            this.volume = flt(j, "volume", 0.7f);
            this.pitch = flt(j, "pitch", 1.0f);
            this.particle = strOrNull(j, "particle");
            this.particleCount = integer(j, "count", 5);
            this.affection = integer(j, "affection", 0);
            this.mood = integer(j, "mood", 0);
        }
    }

    /**
     * Furniture anchor. Offsets are in blocks in the furniture's frame: [right, up, forward], where
     * "forward" is the way you face when using it (away from a chair's back, toward a bed's foot).
     */
    public static final class Anchor {
        public final String block;
        public final int range;
        public final float[] playerOffset;
        public final float playerYaw;
        public final float[] girlfriendOffset;
        public final float girlfriendYaw;
        /** Beds only: needs two beds side by side; the frame is centered between them. */
        public final boolean doubleBed;
        /** Long furniture (dining table): at least this many pieces in a row; the scene centers on the row, and a second row beside it makes it wider. */
        public final int minLength;
        /** Double furniture that must also be 2 long (picnic blankets for lying down): a 2x2 square. */
        public final int minDepth;
        /** Water anchors: the pool's edge (a solid rim with water in front), not the water itself. */
        public final boolean edge;

        Anchor(JsonObject j) {
            this.minLength = Math.clamp(integer(j, "min_length", 1), 1, 8);
            this.minDepth = Math.clamp(integer(j, "min_depth", 1), 1, 2);
            this.edge = bool(j, "edge", false);
            String b = str(j, "block", "bed").strip();
            this.doubleBed = bool(j, "double", false) || b.equalsIgnoreCase("double_bed");
            this.block = switch (b.toLowerCase(Locale.ROOT)) {
                case "bed", "beds", "double_bed" -> "#minecraft:beds";
                case "stairs", "chair", "chairs", "seat" -> "#minecraft:stairs";
                case "slab", "slabs" -> "#minecraft:slabs";
                default -> b;
            };
            this.range = Math.clamp(integer(j, "range", 5), 1, 8);
            JsonObject p = j.has("player") ? j.getAsJsonObject("player") : new JsonObject();
            JsonObject g = j.has("girlfriend") ? j.getAsJsonObject("girlfriend") : new JsonObject();
            this.playerOffset = p.has("offset") ? com.beckytidus.girlfriendmod.anim.Animation.vecOf(p.get("offset")) : new float[3];
            this.playerYaw = flt(p, "yaw", 0f);
            this.girlfriendOffset = g.has("offset") ? com.beckytidus.girlfriendmod.anim.Animation.vecOf(g.get("offset")) : new float[]{0.5f, 0, 0};
            this.girlfriendYaw = flt(g, "yaw", 0f);
        }
    }

    /** Optional "she wants this again" behaviour. See GUIDE.md. */
    public static final class Craving {
        public final boolean enabled;
        /** How much more attached she gets each time it's completed (0-100 scale). */
        public final int attachmentGain;
        /** Real minutes she stays content afterwards. */
        public final float contentMinutes;
        /** Minutes for the craving to fill up once she's fully attached (slower when she's barely attached). */
        public final float buildMinutes;
        /** Minutes between asks while she's craving. */
        public final float askEveryMinutes;
        public final List<String> askLines;
        public final List<String> yesLines;
        public final List<String> noLines;
        public final List<String> afterLines;
        public final List<String> giftItems;
        public final int maxGiftsPerAsk;

        Craving(JsonObject j) {
            this.enabled = bool(j, "enabled", true);
            this.attachmentGain = integer(j, "attachment_gain", 15);
            this.contentMinutes = flt(j, "content_minutes", 5f);
            this.buildMinutes = Math.max(0.5f, flt(j, "build_minutes", 15f));
            this.askEveryMinutes = Math.max(0.25f, flt(j, "ask_every_minutes", 3f));
            this.askLines = strings(j, "ask_lines");
            this.yesLines = strings(j, "yes_lines");
            this.noLines = strings(j, "no_lines");
            this.afterLines = strings(j, "after_lines");
            this.giftItems = strings(j, "gift_items");
            this.maxGiftsPerAsk = Math.max(0, integer(j, "max_gifts_per_ask", 4));
        }
    }

    // ------------------------------------------------------------------ json helpers

    private static RelationshipTier tier(String s) {
        String n = s.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        for (RelationshipTier t : RelationshipTier.values()) {
            if (t.name().equals(n) || t.title.equalsIgnoreCase(s.trim())) return t;
        }
        throw new IllegalArgumentException("unknown tier \"" + s + "\" (use JUST_MET, CRUSH, DATING, PARTNER, SOULMATE or FOREVER)");
    }

    private static String prettify(String id) {
        String s = id.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static String str(JsonObject o, String k, String def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : def;
    }

    static String strOrNull(JsonObject o, String k) {
        return str(o, k, null);
    }

    static int integer(JsonObject o, String k, int def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : def;
    }

    static float flt(JsonObject o, String k, float def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsFloat() : def;
    }

    static boolean bool(JsonObject o, String k, boolean def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsBoolean() : def;
    }

    /** A string or a list of strings (one is picked at random when used). */
    public static List<String> strings(JsonObject o, String k) {
        if (!o.has(k) || o.get(k).isJsonNull()) return List.of();
        JsonElement el = o.get(k);
        if (el.isJsonArray()) {
            List<String> out = new ArrayList<>();
            for (JsonElement e : (JsonArray) el) out.add(e.getAsString());
            return List.copyOf(out);
        }
        return List.of(el.getAsString());
    }
}
