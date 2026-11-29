package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The mod's settings, in one small panel: how much she talks, gifts, and whether scenes change your camera view. */
@Environment(EnvType.CLIENT)
public class SettingsScreen extends Screen {
    private static final int W = 360, H = 238, BG = 0xF0281C26, EDGE = 0xFFFF7EB6, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A8B8;
    private static final String[] CHATTER = {"Quiet", "Less", "Normal", "Chatty"};
    /** Remembered on this computer (config/girlfriend-mod-client.json). */
    public static boolean keepMyCamera;
    /** The one-time "here are your shortcut keys" tip was shown. */
    public static int tipsVersion;
    public static int chatter = 2;
    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private int left, top;

    public SettingsScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Settings"));
        this.girlfriend = girlfriend;
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(1, (height - H) / 2);
        int y = top + 30;
        for (int i = 0; i < 4; i++) {
            int lvl = i;
            addRenderableWidget(Button.builder(Component.literal((chatter == i ? "▸ " : "") + CHATTER[i]), b -> {
                chatter = lvl;
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "chatter", String.valueOf(lvl)));
                saveLocal();
                rebuildWidgets();
            }).bounds(left + 8 + i * ((W - 16) / 4), y, (W - 16) / 4 - 2, 18).build());
        }
        y += 34;
        addRenderableWidget(Button.builder(Component.literal(keepMyCamera ? "Scenes: my view" : "Scenes: best view"), b -> {
            keepMyCamera = !keepMyCamera;
            saveLocal();
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal("When a scene starts, switch to the angle it was made for, or keep whatever view (F5) you're in")))
            .bounds(left + 8, y, (W - 20) / 2, 18).build());
        addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.extra.WhereHud.enabled ? "✓ Where she is" : "✗ Where she is"), b -> {
            com.beckytidus.girlfriendmod.client.extra.WhereHud.enabled = !com.beckytidus.girlfriendmod.client.extra.WhereHud.enabled;
            saveLocal();
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal("A small line at the top of the screen when she's away: how far, which way, and what she's doing")))
            .bounds(left + 12 + (W - 20) / 2, y, (W - 20) / 2, 18).build());
        y += 22;
        addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.extra.FurnitureHint.enabled ? "✓ Crosshair hints" : "✗ Crosshair hints"), b -> {
            com.beckytidus.girlfriendmod.client.extra.FurnitureHint.enabled = !com.beckytidus.girlfriendmod.client.extra.FurnitureHint.enabled;
            saveLocal();
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal("\"Right-click: ...\" under the crosshair when you look at furniture you can use with her")))
            .bounds(left + 8, y, (W - 20) / 2, 18).build());
        addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.car.Minimap.enabled ? "✓ Minimap in cars" : "✗ Minimap in cars"), b -> {
            com.beckytidus.girlfriendmod.client.car.Minimap.enabled = !com.beckytidus.girlfriendmod.client.car.Minimap.enabled;
            saveLocal();
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal("A round map in the top-right corner while you drive, with your speed")))
            .bounds(left + 12 + (W - 20) / 2, y, (W - 20) / 2, 18).build());
        y += 32;
        // the world settings (config/girlfriend-mod/settings.json), two per row
        String[][] opts = {
            {"auto_scenes", "Her own scenes", "She can start hugs, kisses and cuddles on her own (off: only when you pick them)"},
            {"show_date_hud", "Date in the corner", "The calendar date in the top-left corner"},
            {"winter_snow", "Snowy Decembers", "Snow in December where it would normally rain"},
            {"summer_heat", "Summer heat", "A little hungrier outdoors at midday in summer"},
            {"live_video_call", "Live video calls", "Video calls show the real room she's in"},
            {"starter_house", "New-world house", "Build the house with her inside when you start a new world"},
            {"auto_outfits", "Weather outfits", "With nothing in her Swimwear / Cold weather slots she still wears a one-piece in water and a coat in the snow"},
            {"city_traffic", "City traffic", "Cars driving round your city near you, stopping at the traffic lights"},
            {"city_police", "Police chases", "Crash into traffic or run a red light and you get wanted stars; lose the cops or get a respray at Pink Customs"},
            {"planes", "Planes overhead", "Airliners and little planes flying over now and then, landing and taking off at your airport"}};
        int cw = (W - 24) / 3;
        for (int i = 0; i < opts.length; i++) {
            String key = opts[i][0];
            boolean on = value(key);
            addRenderableWidget(Button.builder(Component.literal((on ? "✓ " : "✗ ") + opts[i][1]), b -> {
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "modset", key));
                if (minecraft.getSingleplayerServer() == null) com.beckytidus.girlfriendmod.util.ModSettings.toggle(key); // (on a server, just show it)
                boolean was = b.getMessage().getString().startsWith("✓");
                b.setMessage(Component.literal((was ? "✗ " : "✓ ") + b.getMessage().getString().substring(2)));
            }).tooltip(Tooltip.create(Component.literal(opts[i][2]))).bounds(left + 8 + (i % 3) * (cw + 4), y + (i / 3) * 20, cw, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W / 2 - 40, top + H - 24, 80, 18).build());
    }

    private static boolean value(String key) {
        return switch (key) {
            case "auto_scenes" -> com.beckytidus.girlfriendmod.util.ModSettings.autoScenes;
            case "city_traffic" -> com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic;
            case "city_police" -> com.beckytidus.girlfriendmod.util.ModSettings.cityPolice;
            case "planes" -> com.beckytidus.girlfriendmod.util.ModSettings.planes;
            case "show_date_hud" -> com.beckytidus.girlfriendmod.util.ModSettings.showDateHud;
            case "winter_snow" -> com.beckytidus.girlfriendmod.util.ModSettings.winterSnow;
            case "summer_heat" -> com.beckytidus.girlfriendmod.util.ModSettings.summerHeat;
            case "live_video_call" -> com.beckytidus.girlfriendmod.util.ModSettings.liveVideoCall;
            case "auto_outfits" -> com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits;
            default -> com.beckytidus.girlfriendmod.util.ModSettings.starterHouse;
        };
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, "⚙ Settings", left + 8, top + 7, EDGE, true);
        g.text(font, "How much she talks on her own", left + 8, top + 19, TEXT, false);
        g.text(font, "Display", left + 8, top + 53, TEXT, false);
        g.text(font, "World", left + 8, top + 108, TEXT, false);
        g.text(font, "Keys: G menu · H call · J follow/wait · 1-9 answer", left + 8, top + H - 36, MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static java.nio.file.Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod-client.json");
    }

    public static void loadLocal() {
        try {
            var f = file();
            if (!java.nio.file.Files.exists(f)) return;
            var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject();
            if (o.has("keepMyCamera")) keepMyCamera = o.get("keepMyCamera").getAsBoolean();
            if (o.has("chatter")) chatter = o.get("chatter").getAsInt();
            if (o.has("tipsVersion")) tipsVersion = o.get("tipsVersion").getAsInt();
            if (o.has("hints")) com.beckytidus.girlfriendmod.client.extra.FurnitureHint.enabled = o.get("hints").getAsBoolean();
            if (o.has("where")) com.beckytidus.girlfriendmod.client.extra.WhereHud.enabled = o.get("where").getAsBoolean();
            if (o.has("minimap")) com.beckytidus.girlfriendmod.client.car.Minimap.enabled = o.get("minimap").getAsBoolean();
            if (o.has("favorites")) for (var e : o.getAsJsonArray("favorites")) InteractionsScreen.FAVORITES.add(e.getAsString());
        } catch (Exception ignored) {
        }
    }

    /** Once (per new batch of shortcuts): a short chat tip with the keys, when you join a world. */
    public static void maybeShowTips(net.minecraft.client.Minecraft mc) {
        final int now = 5;
        if (tipsVersion >= now || mc.player == null) return;
        boolean first = tipsVersion < 1, hadCity = tipsVersion >= 2, hadTravel = tipsVersion >= 3, hadGps = tipsVersion >= 4;
        tipsVersion = now;
        saveLocal();
        if (first) mc.player.sendSystemMessage(Component.literal("♥ Girlfriend shortcuts: G her menu (from anywhere nearby) · H call her · J follow / wait · "
            + "1-9 answer in a scene · sneak + right-click furniture to turn it · ⚙ in her menu for settings").withColor(0xFFB6D9));
        if (!hadCity) mc.player.sendSystemMessage(Component.literal("♥ New: /girlfriend city builds a town (best on a flat world) · the Road Planner lays roads between two clicks · "
            + "Pics and ✦ in her menu for your album and memories · look at her to see what she's up to").withColor(0xFFB6D9));
        if (!hadTravel) mc.player.sendSystemMessage(Component.literal("♥ New: K opens the travel menu (home, city, penthouse, casino, airport, call your car or jet) · "
            + "a minimap shows while you drive · the bartender pours free drinks: hand her one").withColor(0xFFB6D9));
        if (!hadGps) mc.player.sendSystemMessage(Component.literal("♥ New: 📍 in the travel menu marks your GPS, then N in the car lets her drive you there · B honks · "
            + "Pink Customs (paint, neon underglow, horns) · the Night Heart Club · a helicopter on the penthouse · /girlfriend race for street races").withColor(0xFFB6D9));
        mc.player.sendSystemMessage(Component.literal("♥ New: crash or run a red light in the city and the police chase you (lose them, or respray at Pink Customs) · "
            + "/girlfriend job for courier deliveries · /girlfriend date and she picks a date spot · both are in the travel menu (K)").withColor(0xFFB6D9));
    }

    public static void saveLocalPublic() {
        saveLocal();
    }

    private static void saveLocal() {
        try {
            var o = new com.google.gson.JsonObject();
            o.addProperty("keepMyCamera", keepMyCamera);
            o.addProperty("chatter", chatter);
            o.addProperty("tipsVersion", tipsVersion);
            o.addProperty("hints", com.beckytidus.girlfriendmod.client.extra.FurnitureHint.enabled);
            o.addProperty("where", com.beckytidus.girlfriendmod.client.extra.WhereHud.enabled);
            o.addProperty("minimap", com.beckytidus.girlfriendmod.client.car.Minimap.enabled);
            var fav = new com.google.gson.JsonArray();
            for (String f : InteractionsScreen.FAVORITES) fav.add(f);
            o.add("favorites", fav);
            java.nio.file.Files.writeString(file(), o.toString());
        } catch (Exception ignored) {
        }
    }
}
