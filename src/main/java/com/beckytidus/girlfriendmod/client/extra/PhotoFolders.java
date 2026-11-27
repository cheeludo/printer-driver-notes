package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.nio.file.Files;
import java.nio.file.Path;

/** Where photos go on your computer: Pictures/MinecraftMod/... */
@Environment(EnvType.CLIENT)
public final class PhotoFolders {
    private PhotoFolders() {
    }

    public static Path root() {
        Path home = Path.of(System.getProperty("user.home"));
        Path pics = home.resolve("Pictures");
        Path oneDrive = home.resolve("OneDrive").resolve("Pictures");
        if (!Files.isDirectory(pics) && Files.isDirectory(oneDrive)) pics = oneDrive;
        return pics.resolve("MinecraftMod");
    }

    public static Path screenshots() {
        return root().resolve("Screenshots");
    }

    /** Camera photos, full quality (Photo Frames show these). */
    public static Path photos() {
        return root().resolve("Photos");
    }

    public static Path selfies() {
        return root().resolve("Selfies");
    }
}
