package com.beckytidus.girlfriendmod.content;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.anim.Animation;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Installs a bundle made by the Cuddle Animation Studio ("Export to game" copies it to the clipboard):
 * <pre>{"format": "gf-studio-1", "id": "my_scene", "animations": {"my_scene_her": {...}, "my_scene_you": {...}}, "interaction": {...}}</pre>
 * Files go to config/girlfriend-mod/animations/studio and interactions/studio, so they never touch the built-in ones.
 */
public final class StudioImport {
    public static final String FORMAT = "gf-studio-1";
    public static final int MAX_CHARS = 400_000;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1,48}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private StudioImport() {
    }

    /** What happened: the interaction id to play (may be null if the bundle had only animations), or an error. */
    public record Result(String interactionId, List<String> animations, String error) {
        static Result fail(String why) {
            return new Result(null, List.of(), why);
        }
    }

    public static Path root() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID);
    }

    private static Path animDir(Path root) {
        return root.resolve("animations").resolve("studio");
    }

    private static Path interDir(Path root) {
        return root.resolve("interactions").resolve("studio");
    }

    /** True if this interaction came from the studio (so it can be replaced or removed). */
    public static boolean isStudio(String id) {
        return ID.matcher(id).matches() && Files.exists(interDir(root()).resolve(id + ".json"));
    }

    /** Checks and writes the bundle. Does not reload; call {@link GirlfriendContent#load()} after. */
    public static Result install(String text) {
        return install(root(), text);
    }

    static Result install(Path root, String text) {
        if (text == null || text.isBlank()) return Result.fail("The clipboard is empty. Press \"Export to game\" in the studio first.");
        if (text.length() > MAX_CHARS) return Result.fail("That export is too big (" + text.length() / 1000 + "k characters, max " + MAX_CHARS / 1000 + "k).");
        JsonObject bundle;
        try {
            JsonElement el = JsonParser.parseString(text.trim());
            if (!el.isJsonObject()) return Result.fail("The clipboard doesn't hold a studio export.");
            bundle = el.getAsJsonObject();
        } catch (Exception e) {
            return Result.fail("The clipboard doesn't hold a studio export (copy it again with \"Export to game\").");
        }
        if (!bundle.has("format") || !FORMAT.equals(bundle.get("format").getAsString())) {
            return Result.fail("The clipboard doesn't hold a studio export (copy it again with \"Export to game\").");
        }
        String id = bundle.has("id") ? bundle.get("id").getAsString().trim().toLowerCase(java.util.Locale.ROOT) : "";
        if (!ID.matcher(id).matches()) return Result.fail("The scene name must be 1-48 letters, numbers or _ (got \"" + id + "\").");

        JsonObject anims = bundle.has("animations") && bundle.get("animations").isJsonObject() ? bundle.getAsJsonObject("animations") : new JsonObject();
        if (anims.size() == 0) return Result.fail("The export has no animations.");
        if (anims.size() > 24) return Result.fail("Too many animations in one export (max 24).");
        List<String> animIds = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : anims.entrySet()) {
            String aid = e.getKey().toLowerCase(java.util.Locale.ROOT);
            if (!ID.matcher(aid).matches() || !(aid.equals(id) || aid.startsWith(id + "_"))) {
                return Result.fail("Animation \"" + e.getKey() + "\" must be named " + id + "_something.");
            }
            if (!e.getValue().isJsonObject()) return Result.fail("Animation \"" + aid + "\" is not an object.");
            try {
                Animation.parse(aid, e.getValue().getAsJsonObject());
            } catch (Exception ex) {
                return Result.fail("Animation \"" + aid + "\": " + ex.getMessage());
            }
            animIds.add(aid);
        }

        JsonObject inter = bundle.has("interaction") && bundle.get("interaction").isJsonObject() ? bundle.getAsJsonObject("interaction") : null;
        Path aDir = animDir(root), iDir = interDir(root);
        if (inter != null) {
            if (GirlfriendContent.interaction(id) != null && !Files.exists(iDir.resolve(id + ".json"))) {
                return Result.fail("\"" + id + "\" is already a built-in scene. Pick another name in the studio.");
            }
            if (!inter.has("category")) inter.addProperty("category", "mine");
            try {
                InteractionDef.parse(id, inter);
            } catch (Exception ex) {
                return Result.fail("Scene: " + ex.getMessage());
            }
            for (String key : new String[]{"girlfriend_animation", "player_animation"}) {
                for (String used : animsUsed(inter, key)) {
                    if (!animIds.contains(used) && GirlfriendContent.animation(used) == null) {
                        return Result.fail("The scene uses animation \"" + used + "\" but it isn't in the export.");
                    }
                }
            }
        }
        for (String aid : animIds) {
            if (GirlfriendContent.animation(aid) != null && !Files.exists(aDir.resolve(aid + ".json"))) {
                return Result.fail("\"" + aid + "\" is already a built-in animation. Pick another scene name.");
            }
        }

        try {
            Files.createDirectories(aDir);
            Files.createDirectories(iDir);
            try (Stream<Path> s = Files.list(aDir)) {
                if (s.count() > 400) return Result.fail("The studio folder is full (400 animations). Remove some scenes first.");
            }
            // replacing a scene: drop its old animations so renamed stages don't leave junk behind
            if (inter != null) deleteAnims(aDir, id);
            for (String aid : animIds) {
                JsonObject a = anims.has(aid) ? anims.getAsJsonObject(aid) : findIgnoreCase(anims, aid);
                Files.writeString(aDir.resolve(aid + ".json"), GSON.toJson(a), StandardCharsets.UTF_8);
            }
            if (inter != null) Files.writeString(iDir.resolve(id + ".json"), GSON.toJson(inter), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return Result.fail("Couldn't save the files: " + e.getMessage());
        }
        return new Result(inter != null ? id : null, List.copyOf(animIds), null);
    }

    /** Deletes a studio scene and its animations. Returns false if there was nothing to delete. */
    public static boolean remove(String id) {
        return remove(root(), id);
    }

    static boolean remove(Path root, String id) {
        if (!ID.matcher(id).matches()) return false;
        try {
            boolean had = Files.deleteIfExists(interDir(root).resolve(id + ".json"));
            if (had) deleteAnims(animDir(root), id);
            return had;
        } catch (IOException e) {
            return false;
        }
    }

    private static void deleteAnims(Path aDir, String id) throws IOException {
        if (!Files.isDirectory(aDir)) return;
        try (Stream<Path> s = Files.list(aDir)) {
            for (Path p : s.toList()) {
                String n = p.getFileName().toString();
                if (n.equals(id + ".json") || (n.startsWith(id + "_") && n.endsWith(".json"))) Files.deleteIfExists(p);
            }
        }
    }

    private static JsonObject findIgnoreCase(JsonObject o, String key) {
        for (Map.Entry<String, JsonElement> e : o.entrySet()) if (e.getKey().equalsIgnoreCase(key)) return e.getValue().getAsJsonObject();
        return new JsonObject();
    }

    private static List<String> animsUsed(JsonObject inter, String key) {
        List<String> out = new ArrayList<>();
        if (inter.has(key)) out.add(inter.get(key).getAsString());
        if (inter.has("stages")) {
            for (JsonElement st : inter.getAsJsonArray("stages")) {
                JsonObject o = st.getAsJsonObject();
                if (o.has(key) && o.get(key).isJsonPrimitive()) out.add(o.get(key).getAsString());
            }
        }
        return out;
    }
}
