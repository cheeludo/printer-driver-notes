package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.phone.PhoneData;
import com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Her selfies: when she raises her phone, your game briefly looks out of her phone (at arm's length, facing her),
 * hides the HUD, snaps the frame and flashes. The photo goes to the phone's chat and Pics, and to
 * screenshots/girlfriend/. If she's out of sight, a posed photo is used instead.
 */
@Environment(EnvType.CLIENT)
public final class SelfieClient {
    private record Request(int entity, String from, String caption, String look, String skin, String clothes, long since) {
    }

    private static final Deque<Request> QUEUE = new ArrayDeque<>();
    private static Request active;
    private static int step;
    private static Entity cameraWas;
    private static CameraType typeWas;
    private static boolean hudWas;
    private static RemotePlayer lens;

    private SelfieClient() {
    }

    /** True while a photo is being taken. */
    public static boolean busy() {
        return active != null;
    }

    /** True while her photo is being taken. */
    public static boolean posing(int entity) {
        Request r = active;
        return r != null && r.entity() == entity;
    }

    public static void request(int entity, String from, String caption, String look, String skin, String clothes) {
        QUEUE.add(new Request(entity, from, caption, look, skin, clothes, System.currentTimeMillis()));
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (active != null) restore(mc);
            QUEUE.clear();
            return;
        }
        if (active == null) {
            Request r = QUEUE.peek();
            if (r == null) return;
            Entity e = mc.level.getEntity(r.entity());
            boolean seen = e instanceof GirlFriendEntity && e.distanceTo(mc.player) < mc.options.getEffectiveRenderDistance() * 16 - 8;
            if (!seen || System.currentTimeMillis() - r.since() > 30000) {
                QUEUE.poll();
                posed(mc, r);
                return;
            }
            if (mc.gui.screen() != null) return; // wait until no menu is open
            QUEUE.poll();
            begin(mc, (GirlFriendEntity) e, r);
            return;
        }
        step++;
        Entity e = mc.level.getEntity(active.entity());
        if (e instanceof GirlFriendEntity gf && lens != null) aim(gf);
        if (step == 4) snap(mc);
    }

    private static void begin(Minecraft mc, GirlFriendEntity gf, Request r) {
        active = r;
        step = 0;
        cameraWas = mc.getCameraEntity();
        typeWas = mc.options.getCameraType();
        hudWas = mc.gui.hud.isHidden();
        lens = new RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "lens"));
        lens.setId(-0x5E1F1E); // never added to the world, but shaders (Iris) ask the camera for its id
        aim(gf);
        lens.xo = lens.getX();
        lens.yo = lens.getY();
        lens.zo = lens.getZ();
        lens.yRotO = lens.getYRot();
        lens.xRotO = lens.getXRot();
        if (!r.look().isEmpty()) GirlFriendEntityRenderer.SELFIE_LOOK.put(gf.getId(), r.look());
        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(lens);
        RenderReady.resetView(mc);
    }

    /** Like someone taking her picture: a couple of blocks in front of her, a bit below eye level, closer if a wall's in the way. */
    private static void aim(GirlFriendEntity gf) {
        float yaw = gf.yBodyRot;
        double rad = Math.toRadians(yaw);
        Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
        Vec3 eye = gf.getEyePosition();
        Vec3 target = eye.add(0, -0.45, 0);
        Vec3 from = eye.add(0, -0.15, 0);
        Vec3 want = from.add(fwd.scale(2.1));
        var hit = gf.level().clip(new net.minecraft.world.level.ClipContext(from, want, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, gf));
        double dist = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 2.1 : Math.max(0.7, hit.getLocation().distanceTo(from) - 0.3);
        Vec3 cam = from.add(fwd.scale(dist));
        Vec3 look = target.subtract(cam);
        float lookYaw = (float) (Math.toDegrees(Math.atan2(-look.x, look.z)));
        float lookPitch = (float) (-Math.toDegrees(Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z))));
        lens.setPos(cam.x, cam.y - lens.getEyeHeight(), cam.z);
        lens.setYRot(lookYaw);
        lens.setXRot(lookPitch);
        lens.setYHeadRot(lookYaw);
    }

    private static void snap(Minecraft mc) {
        Request r = active;
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try {
                save(mc, r, image);
            } catch (Exception ex) {
                GirlfriendMod.LOGGER.warn("[girlfriend selfie] could not save the photo", ex);
                image.close();
            }
        });
        restore(mc);
        FadeHud.flash();
        mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8f, 1.5f);
    }

    private static void restore(Minecraft mc) {
        mc.setCameraEntity(cameraWas != null && !cameraWas.isRemoved() && cameraWas.level() == mc.level ? cameraWas : mc.player);
        RenderReady.resetView(mc);
        if (typeWas != null) mc.options.setCameraType(typeWas);
        if (mc.gui.hud.isHidden() != hudWas) mc.gui.hud.toggle();
        if (active != null) GirlFriendEntityRenderer.SELFIE_LOOK.remove(active.entity());
        active = null;
        lens = null;
        cameraWas = null;
        typeWas = null;
    }

    /** Saves the selfie (scaled down) and adds it to the phone. Takes ownership of the image. */
    private static void save(Minecraft mc, Request r, NativeImage full) throws Exception {
        int w = full.getWidth(), h = full.getHeight();
        int tw = Math.min(960, w), th = Math.max(1, h * tw / w);
        NativeImage small = new NativeImage(tw, th, false);
        for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) small.setPixel(x, y, full.getPixel(x * w / tw, y * h / th));
        full.close();
        Path dir = dir();
        Files.createDirectories(dir);
        String name = "selfie_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png";
        small.writeToFile(dir.resolve(name));
        small.close();
        mc.execute(() -> {
            String from = r.from();
            PhoneData.addPhoto(from, r.caption(), name);
            SelfieHud.show(name, from, r.caption());
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("[Phone] " + from + " sent a photo: " + com.beckytidus.girlfriendmod.util.GirlfriendText.clean(r.caption())).withColor(0xFF9FD0));
                mc.player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.8f);
            }
        });
    }

    /** Out of sight: a posed photo of her in that outfit, like before. */
    private static void posed(Minecraft mc, Request r) {
        String from = r.from();
        PhoneData.add(from, r.caption(), false, r.skin(), r.clothes());
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("[Phone] " + from + " sent a photo: " + com.beckytidus.girlfriendmod.util.GirlfriendText.clean(r.caption())).withColor(0xFF9FD0));
            mc.player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.8f);
        }
    }

    public static Path dir() {
        return PhotoFolders.selfies();
    }
}
