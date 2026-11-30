package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Your jacket on her: while she wears it, you're drawn without it (config/girlfriend-mod/my_skin_no_jacket.png, only
 * on your own screen). Give it back and your own skin returns.
 */
@Environment(EnvType.CLIENT)
public final class MyJacket {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dynamic/my_skin_no_jacket");
    private static long loadedMtime = -1, checkedAt = -100;
    private static boolean off;

    private MyJacket() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("my_skin_no_jacket.png");
    }

    /** After your render state is filled in: swap your skin while she has your jacket. */
    public static void apply(Avatar avatar, AvatarRenderState state) {
        Minecraft mc = Minecraft.getInstance();
        // the stand-in of you in a picture wears your own skin
        if (mc.player != null && avatar.getId() == ShotCamera.STAND_IN_ID && state.skin != null) {
            state.skin = mc.player.getSkin();
            return;
        }
        if (mc.player == null || avatar != mc.player || state.skin == null) return;
        long now = mc.player.level().getGameTime();
        if (Math.abs(now - checkedAt) >= 20) {
            checkedAt = now;
            off = false;
            for (GirlFriendEntity g : mc.player.level().getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(96))) {
                if (g.isOwnedBy(mc.player) && g.wearingHisJacket()) off = true;
            }
            if (off && !load()) off = false;
        }
        if (off) state.skin = new PlayerSkin(new ClientAsset.ResourceTexture(ID, ID), state.skin.cape(), state.skin.elytra(), state.skin.model(), true);
    }

    private static boolean load() {
        Path f = file();
        try {
            if (!Files.isRegularFile(f)) return false;
            long m = Files.getLastModifiedTime(f).toMillis();
            if (m == loadedMtime) return true;
            NativeImage img;
            try (InputStream in = Files.newInputStream(f)) {
                img = NativeImage.read(in);
            }
            Minecraft.getInstance().getTextureManager().register(ID, new DynamicTexture(() -> "my skin without the jacket", img));
            loadedMtime = m;
            return true;
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend jacket] could not read {}: {}", f, e.toString());
            return false;
        }
    }
}
