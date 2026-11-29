package com.beckytidus.girlfriendmod.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** config/girlfriend-mod/settings.json: small numbers you can tweak without a new jar. */
public final class ModSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** How many times faster crops grow under Sunroof Glass / a Grow Light (1 = normal). */
    public static int sunroofGrowthMultiplier = 5;
    /** Show the date in the top-left corner. */
    public static boolean showDateHud = true;
    /** Minimum seconds between her chit-chat lines (answers, warnings and love-meter moments always come through). */
    public static int talkGapSeconds = 8;
    /** Snow in December in biomes that normally rain. */
    public static boolean winterSnow = true;
    /** Summer heat makes you a little hungrier outdoors at midday. */
    public static boolean summerHeat = true;
    /** Build the house with her inside when you first join a brand-new world. */
    public static boolean starterHouse = true;
    /** Video calls show the real room she's in (a little live camera). Off = the simple drawn background. */
    public static boolean liveVideoCall = true;
    /** She starts hugs, kisses and other scenes on her own (off: she only talks and plays small emotes; scenes start when you pick them or say yes). */
    public static boolean autoScenes = false;
    /** With nothing saved in her Swimwear / Cold weather slots she still changes: a plain one-piece in water, a warm coat in the snow. */
    public static boolean autoOutfits = true;
    /** Cars driving round the city near you, with traffic lights. */
    public static boolean cityTraffic = true;
    /** Wanted stars and police chases in the city (crashes and red lights). */
    public static boolean cityPolice = true;
    /** Planes flying over now and then (and landing and taking off at the airport). */
    public static boolean planes = true;
    private static long loadedAt;

    private ModSettings() {
    }

    public static void load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod").resolve("settings.json");
        try {
            if (Files.exists(p)) {
                JsonObject j = GSON.fromJson(Files.readString(p), JsonObject.class);
                if (j.has("sunroof_growth_multiplier")) sunroofGrowthMultiplier = Math.max(1, Math.min(50, j.get("sunroof_growth_multiplier").getAsInt()));
                if (j.has("show_date_hud")) showDateHud = j.get("show_date_hud").getAsBoolean();
                if (j.has("talk_gap_seconds")) talkGapSeconds = Math.max(0, j.get("talk_gap_seconds").getAsInt());
                if (j.has("winter_snow")) winterSnow = j.get("winter_snow").getAsBoolean();
                if (j.has("summer_heat")) summerHeat = j.get("summer_heat").getAsBoolean();
                if (j.has("starter_house")) starterHouse = j.get("starter_house").getAsBoolean();
                if (j.has("live_video_call")) liveVideoCall = j.get("live_video_call").getAsBoolean();
                if (j.has("auto_scenes")) autoScenes = j.get("auto_scenes").getAsBoolean();
                if (j.has("auto_outfits")) autoOutfits = j.get("auto_outfits").getAsBoolean();
                if (j.has("city_traffic")) cityTraffic = j.get("city_traffic").getAsBoolean();
                if (j.has("city_police")) cityPolice = j.get("city_police").getAsBoolean();
                if (j.has("planes")) planes = j.get("planes").getAsBoolean();
            }
            writeOut(p);
        } catch (Exception ignored) {
        }
        loadedAt = System.currentTimeMillis();
    }

    private static void writeOut(Path p) throws java.io.IOException {
        JsonObject out = new JsonObject();
        out.addProperty("sunroof_growth_multiplier", sunroofGrowthMultiplier);
        out.addProperty("show_date_hud", showDateHud);
        out.addProperty("talk_gap_seconds", talkGapSeconds);
        out.addProperty("winter_snow", winterSnow);
        out.addProperty("summer_heat", summerHeat);
        out.addProperty("starter_house", starterHouse);
        out.addProperty("live_video_call", liveVideoCall);
        out.addProperty("auto_scenes", autoScenes);
        out.addProperty("auto_outfits", autoOutfits);
        out.addProperty("city_traffic", cityTraffic);
        out.addProperty("city_police", cityPolice);
        out.addProperty("planes", planes);
        Files.createDirectories(p.getParent());
        Files.writeString(p, GSON.toJson(out));
    }

    /** From the in-game settings screen: one on/off setting by its file name. Returns the new value. */
    public static boolean toggle(String key) {
        boolean v = switch (key) {
            case "show_date_hud" -> showDateHud = !showDateHud;
            case "winter_snow" -> winterSnow = !winterSnow;
            case "summer_heat" -> summerHeat = !summerHeat;
            case "starter_house" -> starterHouse = !starterHouse;
            case "live_video_call" -> liveVideoCall = !liveVideoCall;
            case "auto_scenes" -> autoScenes = !autoScenes;
            case "auto_outfits" -> autoOutfits = !autoOutfits;
            case "city_traffic" -> cityTraffic = !cityTraffic;
            case "city_police" -> cityPolice = !cityPolice;
            case "planes" -> planes = !planes;
            default -> false;
        };
        try {
            writeOut(FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod").resolve("settings.json"));
        } catch (Exception ignored) {
        }
        loadedAt = System.currentTimeMillis();
        return v;
    }

    /** Re-read now and then so edits apply without restarting. */
    public static void maybeReload() {
        if (System.currentTimeMillis() - loadedAt > 30_000) load();
    }
}
