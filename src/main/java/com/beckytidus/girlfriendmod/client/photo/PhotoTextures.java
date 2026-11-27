package com.beckytidus.girlfriendmod.client.photo;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.extra.PhotoFolders;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Your photos on disk, loaded as textures for Photo Frames (render thread). */
@Environment(EnvType.CLIENT)
public final class PhotoTextures {
    public record Loaded(Identifier id, int width, int height) {
    }

    private static final Map<String, Loaded> CACHE = new HashMap<>();
    private static final Map<String, Long> FAILED = new HashMap<>();
    private static int counter;

    private PhotoTextures() {
    }

    /** "Photos/photo-...png" or "Selfies/...png": the folder under Pictures/MinecraftMod and the file name. */
    public static Path file(String name) {
        return PhotoFolders.root().resolve(name);
    }

    public static Loaded get(String name) {
        if (name == null || name.isEmpty()) return null;
        Loaded l = CACHE.get(name);
        if (l != null) return l;
        if (System.currentTimeMillis() - FAILED.getOrDefault(name, 0L) < 10_000) return null;
        Path f = file(name);
        try (InputStream in = Files.newInputStream(f)) {
            NativeImage img = NativeImage.read(in);
            Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dynamic/photo_" + (counter++));
            l = new Loaded(id, img.getWidth(), img.getHeight());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "girlfriend photo", img));
            CACHE.put(name, l);
            return l;
        } catch (Exception e) {
            FAILED.put(name, System.currentTimeMillis());
            return null;
        }
    }

    /** Every photo you can put in a frame, newest first: camera photos, then selfies. */
    public static List<String> all() {
        List<String> out = new ArrayList<>();
        for (String folder : new String[]{"Photos", "Selfies"}) {
            Path dir = PhotoFolders.root().resolve(folder);
            if (!Files.isDirectory(dir)) continue;
            try (var s = Files.list(dir)) {
                s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png"))
                    .sorted((a, b) -> {
                        try {
                            return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
                        } catch (Exception e) {
                            return 0;
                        }
                    })
                    .forEach(p -> out.add(folder + "/" + p.getFileName()));
            } catch (Exception ignored) {
            }
        }
        return out;
    }
}
