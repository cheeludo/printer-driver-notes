package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A little branching chat from conversations/*.json: she says something, you pick a reply,
 * she answers, and so on. Opened with the "Talk" button in her menu.
 */
public final class Conversation {
    public final String id;
    public final RelationshipTier minTier;
    public final RelationshipTier maxTier;
    public final int weight;
    public final String start;
    public final Map<String, Node> nodes;
    /** null = normal chats; "building" = only while she's building something for you. */
    public final String context;

    private Conversation(String id, JsonObject j) {
        this.id = id;
        JsonObject req = j.has("requires") ? j.getAsJsonObject("requires") : new JsonObject();
        this.minTier = tier(req.has("tier") ? req.get("tier").getAsString() : "JUST_MET");
        this.maxTier = tier(req.has("max_tier") ? req.get("max_tier").getAsString() : "FOREVER");
        this.weight = j.has("weight") ? Math.max(0, j.get("weight").getAsInt()) : 1;
        this.start = j.has("start") ? j.get("start").getAsString() : "start";
        this.context = j.has("context") ? j.get("context").getAsString() : null;
        Map<String, Node> map = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : j.getAsJsonObject("nodes").entrySet()) {
            map.put(e.getKey(), new Node(e.getKey(), e.getValue().getAsJsonObject()));
        }
        this.nodes = map;
        if (nodes.containsKey("end")) throw new IllegalArgumentException("don't name a node \"end\" (\"next\": \"end\" means the conversation stops)");
        if (!nodes.containsKey(start)) throw new IllegalArgumentException("start node \"" + start + "\" doesn't exist");
        for (Node n : nodes.values()) {
            for (Option o : n.options) {
                if (o.next != null && !nodes.containsKey(o.next)) {
                    throw new IllegalArgumentException("node \"" + n.id + "\" option \"" + o.text + "\" points to missing node \"" + o.next + "\"");
                }
            }
        }
    }

    public static Conversation parse(String id, JsonObject json) {
        return new Conversation(id, json);
    }

    public boolean availableAt(RelationshipTier tier) {
        return tier.atLeast(minTier) && maxTier.atLeast(tier);
    }

    public static final class Node {
        public final String id;
        public final List<String> say;
        public final String emote;
        public final List<Option> options;

        Node(String id, JsonObject j) {
            this.id = id;
            this.say = InteractionDef.strings(j, "say");
            if (say.isEmpty()) throw new IllegalArgumentException("node \"" + id + "\" has nothing to say");
            this.emote = j.has("emote") ? j.get("emote").getAsString() : null;
            List<Option> opts = new ArrayList<>();
            if (j.has("options")) for (JsonElement el : j.getAsJsonArray("options")) opts.add(new Option(el.getAsJsonObject()));
            if (opts.size() > 5) throw new IllegalArgumentException("node \"" + id + "\" has more than 5 options");
            this.options = List.copyOf(opts);
        }
    }

    public static final class Option {
        public final String text;
        /** Node to go to; null ends the conversation. */
        public final String next;
        public final int affection;
        public final int mood;
        public final int relationship;
        public final String emote;

        Option(JsonObject j) {
            this.text = j.get("text").getAsString();
            this.next = j.has("next") && !j.get("next").isJsonNull() && !"end".equals(j.get("next").getAsString()) ? j.get("next").getAsString() : null;
            this.affection = j.has("affection") ? j.get("affection").getAsInt() : 0;
            this.mood = j.has("mood") ? j.get("mood").getAsInt() : 0;
            this.relationship = j.has("relationship") ? j.get("relationship").getAsInt() : 0;
            this.emote = j.has("emote") ? j.get("emote").getAsString() : null;
        }
    }

    private static RelationshipTier tier(String s) {
        String n = s.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        for (RelationshipTier t : RelationshipTier.values()) {
            if (t.name().equals(n) || t.title.equalsIgnoreCase(s.trim())) return t;
        }
        throw new IllegalArgumentException("unknown tier \"" + s + "\"");
    }
}
