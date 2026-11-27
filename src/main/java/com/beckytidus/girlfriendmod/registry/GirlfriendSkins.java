package com.beckytidus.girlfriendmod.registry;

import net.minecraft.util.RandomSource;

import java.util.regex.Pattern;

/**
 * Her looks. Built-in: "base" (her own look, textures/entity/girlfriend_base.png) and "1".."20" (textures/entity/girlfriend_N.png).
 * Extra skins from resource packs: "custom/name" (assets/girlfriend-mod/textures/entity/custom/name.png).
 */
public final class GirlfriendSkins {
    /** Only her own look ("base") is built in now; extra skins come from resource packs. */
    public static final int TEXTURE_COUNT = 0;
    public static final String CUSTOM_PREFIX = "custom/";
    private static final Pattern CUSTOM_NAME = Pattern.compile("[a-z0-9_.\\-]{1,64}");

    private GirlfriendSkins() {
    }

    /** Her own look; new girlfriends start with it. */
    public static final String BASE = "base";

    public static String pickRandomTextureVariant(RandomSource random) {
        return BASE;
    }

    public static boolean isValidVariant(String variant) {
        if (variant == null || variant.isEmpty()) return false;
        if (variant.equals("default") || variant.equals("alt") || variant.equals(BASE)) return true;
        if (variant.startsWith(CUSTOM_PREFIX)) return CUSTOM_NAME.matcher(variant.substring(CUSTOM_PREFIX.length())).matches();
        try {
            int n = Integer.parseInt(variant);
            return n >= 1 && n <= TEXTURE_COUNT;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Texture path (inside assets/girlfriend-mod/textures/) for a variant, or null if it isn't one. */
    public static String texturePath(String variant) {
        if (BASE.equals(variant)) return "entity/girlfriend_base";
        if (variant != null && variant.matches("friend_[1-4]")) return "entity/" + variant;
        if (variant != null && variant.startsWith(CUSTOM_PREFIX) && isValidVariant(variant)) return "entity/" + variant;
        return "entity/girlfriend_base";
    }
}
