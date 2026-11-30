package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Your own edits of the girls' skins: a PNG in config/girlfriend-mod/skins/ with the same name as one of the mod's
 * (girlfriend_base.png, girlfriend_base_bare.png, friend_1.png...) is used in its place. Any size that's a multiple
 * of 64 works. Changes show up within a couple of seconds, no restart. They stay on your computer.
 */
@Environment(EnvType.CLIENT)
public final class SkinOverrides {
    private static final Map<String, Long> SEEN = new HashMap<>();
    private static int ticks;
    /** For tests: skins swapped in so far, and put back. */
    public static volatile int applied, restored;

    private SkinOverrides() {
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("skins");
    }

    /** Your file for one of the mod's skin textures (girlfriend-mod:textures/entity/<name>.png), or null. */
    public static Path file(Identifier tex) {
        if (!tex.getNamespace().equals(GirlfriendMod.MOD_ID) || !tex.getPath().startsWith("textures/entity/")) return null;
        Path f = dir().resolve(tex.getPath().substring("textures/entity/".length()));
        return Files.isRegularFile(f) ? f : null;
    }

    /** Every couple of seconds: any skin file new or changed is swapped in (and her clothes repainted over it). */
    public static void tick(Minecraft mc) {
        if (++ticks % 40 != 0) return;
        Path d = dir();
        boolean changed = false;
        // a file taken away: her own skin comes back
        for (var it = SEEN.entrySet().iterator(); it.hasNext(); ) {
            String name = it.next().getKey();
            if (Files.isRegularFile(d.resolve(name))) continue;
            it.remove();
            mc.getTextureManager().release(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/" + name));
            changed = true;
            restored++;
            GirlfriendMod.LOGGER.info("[skins] back to the mod's {}", name);
        }
        if (changed) com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clear();
        changed = false;
        if (!Files.isDirectory(d)) return;
        try (var files = Files.list(d)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String name = f.getFileName().toString();
                if (!name.endsWith(".png") || !name.matches("[a-z0-9_.-]+")) continue;
                long t = Files.getLastModifiedTime(f).toMillis();
                Long was = SEEN.get(name);
                if (was != null && was == t) continue;
                SEEN.put(name, t);
                try (var in = Files.newInputStream(f)) {
                    NativeImage img = NativeImage.read(in);
                    if (img.getWidth() % 64 != 0 || img.getWidth() != img.getHeight()) {
                        GirlfriendMod.LOGGER.warn("[skins] {} must be square, a multiple of 64 wide (it's {}x{})", name, img.getWidth(), img.getHeight());
                        img.close();
                        continue;
                    }
                    Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/" + name);
                    mc.getTextureManager().register(id, new DynamicTexture(() -> "your skin " + name, img));
                    applied++;
                    changed = true;
                    GirlfriendMod.LOGGER.info("[skins] using your {}", name);
                }
            }
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[skins] couldn't read your skins", e);
        }
        if (changed) com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clear();
    }
}
