package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Keeps girlfriend_looks.json in the world folder up to date: each of your girlfriends' name, skin, hair, clothes and
 * figure sliders. The Valerie editor reads it (pick the world folder) to show her in 3D exactly as she is.
 */
public final class LookExport {
    private LookExport() {
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_looks.json");
    }

    /** Now and then while she's about (and the first time she is). */
    public static void tick(GirlFriendEntity g) {
        if (g.level().isClientSide() || g instanceof FriendEntity || g.getOwnerUUID() == null) return;
        if (g.tickCount % 600 != 40) return;
        write(g);
    }

    public static synchronized void write(GirlFriendEntity g) {
        MinecraftServer server = g.level().getServer();
        if (server == null) return;
        try {
            Path f = file(server);
            JsonObject all = Files.exists(f) ? JsonParser.parseString(Files.readString(f)).getAsJsonObject() : new JsonObject();
            JsonObject o = new JsonObject();
            o.addProperty("name", g.getName().getString());
            o.addProperty("owner", g.getOwnerUUID().toString());
            o.addProperty("skin", g.getTextureVariant());
            o.addProperty("hair", g.getHair());
            o.addProperty("clothes", g.getClothesSignature());
            o.addProperty("bust", g.getBustSize());
            o.addProperty("rear", g.getRearSize());
            o.addProperty("hips", g.getHipsSize());
            o.addProperty("waist", g.getWaistSize());
            o.addProperty("thighs", g.getThighSize());
            o.addProperty("bustShape", com.beckytidus.girlfriendmod.content.FigureShapes.BUST[g.getBustShape()]);
            o.addProperty("rearShape", com.beckytidus.girlfriendmod.content.FigureShapes.REAR[g.getRearShape()]);
            o.addProperty("bellyShape", com.beckytidus.girlfriendmod.content.FigureShapes.BELLY[g.getBellyShape()]);
            o.addProperty("hands", com.beckytidus.girlfriendmod.content.FigureShapes.HANDS[g.getHandsFeet()]);
            o.addProperty("nails", com.beckytidus.girlfriendmod.content.FigureShapes.NAILS[g.getNailColor()]);
            o.addProperty("jewelry", com.beckytidus.girlfriendmod.content.FigureShapes.JEWELRY[g.getBodyJewelry()]);
            o.addProperty("updated", System.currentTimeMillis());
            all.add(g.getUUID().toString(), o);
            Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(all));
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[looks] couldn't save girlfriend_looks.json", e);
        }
    }
}
