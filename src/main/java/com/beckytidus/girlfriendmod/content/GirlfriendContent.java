package com.beckytidus.girlfriendmod.content;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.anim.Animation;
import com.beckytidus.girlfriendmod.dialogue.Conversation;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Stream;

/**
 * Animations, interactions and conversations. The server loads them from the mod jar plus
 * config/girlfriend-mod/{animations,interactions,conversations}/*.json (your files win on
 * the same name), then sends everything to each client, so players never need the files.
 */
public final class GirlfriendContent {
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    private static final String JAR_ROOT = "/girlfriend-mod-content/";
    public static final String[] KINDS = {"animations", "interactions", "conversations", "parts", "replies", "clothes"};

    private static volatile Map<String, Animation> animations = Map.of();
    private static volatile Map<String, InteractionDef> interactions = Map.of();
    private static volatile Map<String, Conversation> conversations = Map.of();
    private static volatile Map<String, BodyPart> parts = Map.of();
    private static volatile Map<String, ChatReply> replies = Map.of();
    private static volatile Map<String, ClothingDef> clothes = Map.of();
    /** Bumped whenever content is replaced, so caches (e.g. part models) know to rebuild. */
    private static volatile int version;
    /** Raw JSON of everything loaded, sent to clients in parts. */
    private static volatile List<String> syncParts = List.of("{}");
    /** Client: parts received so far from the server. */
    private static JsonObject receiving = new JsonObject();
    private static volatile List<String> lastErrors = List.of();

    private GirlfriendContent() {
    }

    // ------------------------------------------------------------------ lookups

    public static Animation animation(String id) {
        return id == null ? null : animations.get(id);
    }

    public static boolean hasAnimation(String id) {
        return id != null && animations.containsKey(id);
    }

    public static InteractionDef interaction(String id) {
        return id == null ? null : interactions.get(id);
    }

    public static Map<String, InteractionDef> interactions() {
        return interactions;
    }

    public static Conversation conversation(String id) {
        return id == null ? null : conversations.get(id);
    }

    public static Map<String, Conversation> conversations() {
        return conversations;
    }

    public static Map<String, BodyPart> parts() {
        return parts;
    }

    public static Map<String, ChatReply> replies() {
        return replies;
    }

    public static Map<String, ClothingDef> clothes() {
        return clothes;
    }

    public static ClothingDef clothing(String id) {
        return id == null ? null : clothes.get(id);
    }

    public static int version() {
        return version;
    }

    public static List<String> syncParts() {
        return syncParts;
    }

    public static List<String> lastErrors() {
        return lastErrors;
    }

    public static String summary() {
        return animations.size() + " animations, " + interactions.size() + " interactions, " + conversations.size() + " conversations, " + parts.size() + " body parts, " + replies.size() + " chat topics, " + clothes.size() + " clothes"
            + (lastErrors.isEmpty() ? "" : " (" + lastErrors.size() + " file(s) had errors, see the log)");
    }

    // ------------------------------------------------------------------ loading (server)

    public static void load() {
        Path root = FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID);
        writeExamplesIfMissing(root);
        JsonObject all = new JsonObject();
        List<String> errors = new ArrayList<>();
        for (String kind : KINDS) {
            JsonObject group = new JsonObject();
            for (String name : jarIndex(kind)) {
                JsonObject json = readJar(kind, name, errors);
                if (json != null) group.add(name, json);
            }
            Path dir = root.resolve(kind);
            try {
                Files.createDirectories(dir);
                try (Stream<Path> files = Files.walk(dir)) {
                    for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                        String id = file.getFileName().toString();
                        id = id.substring(0, id.length() - 5).toLowerCase(Locale.ROOT);
                        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                            group.add(id, JsonParser.parseReader(r).getAsJsonObject());
                        } catch (Exception e) {
                            errors.add(kind + "/" + file.getFileName() + ": " + e.getMessage());
                        }
                    }
                }
            } catch (IOException e) {
                errors.add("could not read " + dir + ": " + e.getMessage());
            }
            all.add(kind, group);
        }
        apply(all, errors);
        lastErrors = List.copyOf(errors);
        for (String err : errors) GirlfriendMod.LOGGER.warn("[girlfriend content] {}", err);
        GirlfriendMod.LOGGER.info("[girlfriend content] loaded {}", summary());
    }

    /** Client side: merge a part the server sent and use the result. */
    public static synchronized void acceptPart(boolean first, String json) {
        List<String> errors = new ArrayList<>();
        try {
            if (first) receiving = new JsonObject();
            JsonObject part = JsonParser.parseString(json).getAsJsonObject();
            for (String kind : KINDS) {
                if (!part.has(kind)) continue;
                if (!receiving.has(kind)) receiving.add(kind, new JsonObject());
                JsonObject into = receiving.getAsJsonObject(kind);
                for (Map.Entry<String, JsonElement> e : part.getAsJsonObject(kind).entrySet()) into.add(e.getKey(), e.getValue());
            }
            apply(receiving, errors);
        } catch (Exception e) {
            errors.add("bad content packet: " + e.getMessage());
        }
        for (String err : errors) GirlfriendMod.LOGGER.warn("[girlfriend content] {}", err);
    }

    private static void apply(JsonObject all, List<String> errors) {
        Map<String, Animation> anims = new LinkedHashMap<>();
        Map<String, InteractionDef> inters = new LinkedHashMap<>();
        Map<String, Conversation> convs = new LinkedHashMap<>();
        Map<String, BodyPart> bodyParts = new LinkedHashMap<>();
        Map<String, ChatReply> chat = new LinkedHashMap<>();
        Map<String, ClothingDef> cloth = new LinkedHashMap<>();
        parseGroup(all, "animations", errors, anims, Animation::parse);
        parseGroup(all, "interactions", errors, inters, InteractionDef::parse);
        parseGroup(all, "conversations", errors, convs, Conversation::parse);
        parseGroup(all, "parts", errors, bodyParts, BodyPart::parse);
        parseGroup(all, "replies", errors, chat, ChatReply::parse);
        parseGroup(all, "clothes", errors, cloth, ClothingDef::parse);
        animations = Collections.unmodifiableMap(anims);
        interactions = Collections.unmodifiableMap(inters);
        conversations = Collections.unmodifiableMap(convs);
        parts = Collections.unmodifiableMap(bodyParts);
        replies = Collections.unmodifiableMap(chat);
        clothes = Collections.unmodifiableMap(cloth);
        version++;
        syncParts = split(all);
    }

    private static final int PART_CHARS = 200_000;

    private static List<String> split(JsonObject all) {
        List<String> parts = new ArrayList<>();
        JsonObject cur = new JsonObject();
        int size = 0;
        for (String kind : KINDS) {
            if (!all.has(kind)) continue;
            for (Map.Entry<String, JsonElement> e : all.getAsJsonObject(kind).entrySet()) {
                String text = COMPACT.toJson(e.getValue());
                if (text.length() > PART_CHARS) {
                    GirlfriendMod.LOGGER.warn("[girlfriend content] {}/{} is too big to send to players, skipping it", kind, e.getKey());
                    continue;
                }
                if (size + text.length() > PART_CHARS && size > 0) {
                    parts.add(COMPACT.toJson(cur));
                    cur = new JsonObject();
                    size = 0;
                }
                if (!cur.has(kind)) cur.add(kind, new JsonObject());
                cur.getAsJsonObject(kind).add(e.getKey(), e.getValue());
                size += text.length() + e.getKey().length() + 8;
            }
        }
        parts.add(COMPACT.toJson(cur));
        return List.copyOf(parts);
    }

    private static <T> void parseGroup(JsonObject all, String kind, List<String> errors, Map<String, T> into, BiFunction<String, JsonObject, T> parser) {
        if (!all.has(kind)) return;
        for (Map.Entry<String, JsonElement> e : all.getAsJsonObject(kind).entrySet()) {
            try {
                into.put(e.getKey(), parser.apply(e.getKey(), e.getValue().getAsJsonObject()));
            } catch (Exception ex) {
                errors.add(kind + "/" + e.getKey() + ".json: " + ex.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ jar resources

    private static List<String> jarIndex(String kind) {
        JsonObject index;
        try (InputStream in = GirlfriendContent.class.getResourceAsStream(JAR_ROOT + kind + "/index.json")) {
            if (in == null) return List.of();
            index = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend content] bad built-in index for {}", kind, e);
            return List.of();
        }
        List<String> names = new ArrayList<>();
        index.getAsJsonArray("files").forEach(el -> names.add(el.getAsString()));
        return names;
    }

    private static JsonObject readJar(String kind, String name, List<String> errors) {
        try (InputStream in = GirlfriendContent.class.getResourceAsStream(JAR_ROOT + kind + "/" + name + ".json")) {
            if (in == null) {
                errors.add("built-in " + kind + "/" + name + ".json is missing");
                return null;
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            errors.add("built-in " + kind + "/" + name + ".json: " + e.getMessage());
            return null;
        }
    }

    /** Copy the built-in files to config/girlfriend-mod/examples (refreshed every load; that folder isn't read). */
    private static void writeExamplesIfMissing(Path root) {
        Path examples = root.resolve("examples");
        try {
            for (String kind : KINDS) {
                Path dir = examples.resolve(kind);
                Files.createDirectories(dir);
                for (String name : jarIndex(kind)) {
                    try (InputStream in = GirlfriendContent.class.getResourceAsStream(JAR_ROOT + kind + "/" + name + ".json")) {
                        if (in != null) Files.copy(in, dir.resolve(name + ".json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            try (InputStream in = GirlfriendContent.class.getResourceAsStream(JAR_ROOT + "GUIDE.md")) {
                if (in != null) Files.copy(in, root.resolve("GUIDE.md"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            GirlfriendMod.LOGGER.warn("[girlfriend content] could not write examples to {}", examples, e);
        }
    }
}
