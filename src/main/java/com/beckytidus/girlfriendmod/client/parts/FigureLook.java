package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * "Round figure": a test look you switch on in her Figure menu. It shows her bust as round 3D shapes (instead of only
 * painted shading) and sets fuller curves; switching it off puts back exactly the sliders she had before.
 * Kept on this computer only (config/girlfriend-mod/figure_look.json).
 */
@Environment(EnvType.CLIENT)
public final class FigureLook {
    /** The curves the round look uses: bust, hips, waist, rear, thighs. */
    public static final float[] ROUND = {2.0f, 1.9f, 1.4f, 1.8f, 1.7f};
    public static boolean round;
    /** Her sliders from before the round look was switched on (null = nothing saved). */
    public static float[] saved;
    private static boolean loaded;

    private FigureLook() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("figure_look.json");
    }

    public static boolean isRound() {
        if (!loaded) load();
        return round;
    }

    public static void load() {
        loaded = true;
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            round = o.has("round") && o.get("round").getAsBoolean();
            if (o.has("saved")) {
                JsonArray a = o.getAsJsonArray("saved");
                saved = new float[a.size()];
                for (int i = 0; i < saved.length; i++) saved[i] = a.get(i).getAsFloat();
            }
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend] couldn't read figure_look.json: {}", e.getMessage());
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("round", round);
            if (saved != null) {
                JsonArray a = new JsonArray();
                for (float v : saved) a.add(v);
                o.add("saved", a);
            }
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend] couldn't save figure_look.json: {}", e.getMessage());
        }
    }
}
