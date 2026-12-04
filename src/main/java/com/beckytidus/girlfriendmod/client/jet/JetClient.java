package com.beckytidus.girlfriendmod.client.jet;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.JetEntity;
import com.beckytidus.girlfriendmod.jet.JetFirePayload;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Flying (and driving) on the client: the keys (Space afterburner / handbrake, left mouse cannon, right mouse missile),
 * a camera that pulls back far enough to see the whole jet, and the flight HUD (speed, altitude, throttle, missile
 * ready, and a red LOCK box when a target's in front of you).
 */
@Environment(EnvType.CLIENT)
public final class JetClient {
    private static final Identifier CAMERA = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "vehicle_camera");
    private static CameraType before;
    private static Entity lastVehicle;
    private static int gunTick;
    /** Client-side lock (for the HUD box). */
    public static LivingEntity lock;

    private JetClient() {
    }

    public static void register() {
        JetEntity.CRASH_SENDER = () -> ClientPlayNetworking.send(new JetFirePayload(2));
        EntityRendererRegistry.register(EntityRegistry.JET, JetRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.MISSILE, MissileRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.HELI, HeliRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.SKY_PLANE, SkyPlaneRenderer::new);
        ClientTickEvents.START_CLIENT_TICK.register(JetClient::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) return;
        Entity v = mc.player.getVehicle();
        // the camera: pulled back for the jet (and a little for the muscle car), and back to normal after
        if (v != lastVehicle) {
            var cam = mc.player.getAttribute(Attributes.CAMERA_DISTANCE);
            if (cam != null) {
                cam.removeModifier(CAMERA);
                if (v instanceof JetEntity) cam.addTransientModifier(new AttributeModifier(CAMERA, 10, AttributeModifier.Operation.ADD_VALUE));
                else if (v instanceof com.beckytidus.girlfriendmod.entity.HeliEntity) cam.addTransientModifier(new AttributeModifier(CAMERA, 6, AttributeModifier.Operation.ADD_VALUE));
                else if (v instanceof CarEntity car && car.kind == 3) cam.addTransientModifier(new AttributeModifier(CAMERA, 2, AttributeModifier.Operation.ADD_VALUE));
            }
            boolean air = v instanceof JetEntity || v instanceof com.beckytidus.girlfriendmod.entity.HeliEntity;
            boolean wasAir = lastVehicle instanceof JetEntity || lastVehicle instanceof com.beckytidus.girlfriendmod.entity.HeliEntity;
            if (air && !wasAir) {
                before = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            } else if (!air && wasAir && before != null) {
                mc.options.setCameraType(before);
                before = null;
            }
            lastVehicle = v;
        }
        JetEntity.boostKey = v instanceof JetEntity && mc.options.keyJump.isDown();
        boolean heli = v instanceof com.beckytidus.girlfriendmod.entity.HeliEntity && mc.gui.screen() == null;
        com.beckytidus.girlfriendmod.entity.HeliEntity.upKey = heli && mc.options.keyJump.isDown();
        com.beckytidus.girlfriendmod.entity.HeliEntity.downKey = heli && mc.options.keySprint.isDown();
        CarEntity.handbrakeKey = v instanceof CarEntity car && car.slides() && mc.options.keyJump.isDown();
        if (!(v instanceof JetEntity jet) || jet.getControllingPassenger() != mc.player || mc.gui.screen() != null) {
            lock = null;
            return;
        }
        // triggers: eat the clicks so you don't swing or use things while flying
        boolean firing = mc.options.keyAttack.isDown();
        while (mc.options.keyAttack.consumeClick()) firing = true;
        if (firing && ++gunTick % 2 == 0) ClientPlayNetworking.send(new JetFirePayload(0));
        while (mc.options.keyUse.consumeClick()) {
            if (jet.missileCooldown > 0) continue;
            ClientPlayNetworking.send(new JetFirePayload(1));
            jet.missileCooldown = 30;
        }
        lock = findLock(mc, jet);
    }

    /** Same rule as the server: the nearest fair target in a cone in front of the nose. */
    private static LivingEntity findLock(Minecraft mc, JetEntity jet) {
        Vec3 from = jet.position().add(0, 1, 0), dir = Vec3.directionFromRotation(jet.getXRot(), jet.getYRot());
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!com.beckytidus.girlfriendmod.jet.JetWeapons.fair(e, mc.player)) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(from);
            double d = to.length();
            if (d > com.beckytidus.girlfriendmod.jet.JetWeapons.LOCK_RANGE || d < 3) continue;
            double cos = to.normalize().dot(dir);
            if (cos < com.beckytidus.girlfriendmod.jet.JetWeapons.LOCK_CONE) continue;
            double score = d * (2 - cos);
            if (score < bestScore) {
                bestScore = score;
                best = (LivingEntity) e;
            }
        }
        return best;
    }

    /** The flight HUD. */
    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.HeliEntity h && !mc.gui.hud.isHidden()) {
            int w = mc.getWindow().getGuiScaledWidth(), hh = mc.getWindow().getGuiScaledHeight();
            int kmh = (int) Math.round(Math.hypot(h.vx, h.vz) * 20 * 3.6);
            int alt = (int) Math.round(h.getY() - mc.level.getMinY());
            String line = String.format(java.util.Locale.ROOT, "SPD %d km/h   ALT %d   %s", kmh, alt, h.vy > 0.05 ? "▲" : h.vy < -0.05 ? "▼" : "HOVER");
            int tw = mc.font.width(line);
            strip(g, w / 2 - tw / 2 - 5, w / 2 + tw / 2 + 5);
            g.text(mc.font, line, w / 2 - tw / 2, STRIP_Y, 0xFF8CF5A0, false);
            if (h.onGround()) {
                String tip = "Hold Space to lift off · Ctrl to come down · W/S/A/D to fly";
                g.text(mc.font, tip, w / 2 - mc.font.width(tip) / 2, STRIP_Y + 16, 0xFFFFFFFF, true);
            }
            return;
        }
        if (mc.player == null || !(mc.player.getVehicle() instanceof JetEntity jet) || mc.gui.hud.isHidden()) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int kmh = (int) Math.round(jet.speed * 20 * 3.6);
        int alt = (int) Math.round(jet.getY() - mc.level.getMinY());
        String line = String.format(java.util.Locale.ROOT, "SPD %d km/h   ALT %d   THR %d%%%s   %s", kmh, alt, Math.round(jet.throttle() * 100),
            jet.burner() ? "  AB" : "", jet.missileCooldown > 0 ? "MSL ..." : "MSL READY");
        int tw = mc.font.width(line);
        strip(g, w / 2 - tw / 2 - 5, w / 2 + tw / 2 + 5);
        g.text(mc.font, line, w / 2 - tw / 2, STRIP_Y, jet.airborne ? 0xFF8CF5A0 : 0xFFFFE08A, false);
        if (!jet.airborne) {
            String tip = jet.speed < JetEntity.TAKEOFF ? "W to throttle up · pull back (look up) past " + Math.round(JetEntity.TAKEOFF * 72) + " km/h to take off" : "Look up to take off!";
            g.text(mc.font, tip, w / 2 - mc.font.width(tip) / 2, STRIP_Y + 16, 0xFFFFFFFF, true);
        }
        // the gun cross in the middle, and the lock box
        g.fill(w / 2 - 6, h / 2, w / 2 + 7, h / 2 + 1, 0xC08CF5A0);
        g.fill(w / 2, h / 2 - 6, w / 2 + 1, h / 2 + 7, 0xC08CF5A0);
        if (lock != null) {
            String t = "LOCK  " + lock.getName().getString() + "  " + Math.round(lock.distanceTo(jet)) + "m";
            g.text(mc.font, t, w / 2 - mc.font.width(t) / 2, h / 2 + 14, 0xFFFF5050, true);
            g.fill(w / 2 - 14, h / 2 - 14, w / 2 + 15, h / 2 - 13, 0xFFFF5050);
            g.fill(w / 2 - 14, h / 2 + 14, w / 2 + 15, h / 2 + 15, 0xFFFF5050);
            g.fill(w / 2 - 14, h / 2 - 14, w / 2 - 13, h / 2 + 15, 0xFFFF5050);
            g.fill(w / 2 + 14, h / 2 - 14, w / 2 + 15, h / 2 + 15, 0xFFFF5050);
        }
    }

    /**
     * The jet's and helicopter's instruments sit at the top of the screen, under the date and the "where" line: down by
     * the hotbar they covered the chat (and the game's own "Press Shift to dismount").
     */
    public static final int STRIP_Y = 34;
    /** For tests: where the instruments were last drawn (left, top, right, bottom; gui pixels). */
    public static volatile int[] lastStrip = {0, 0, 0, 0};

    private static void strip(GuiGraphicsExtractor g, int x0, int x1) {
        g.fill(x0, STRIP_Y - 2, x1, STRIP_Y + 11, 0x90000000);
        lastStrip = new int[]{x0, STRIP_Y - 2, x1, STRIP_Y + 11};
    }
}
