package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.block.CustomsPadBlock;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Opens Pink Customs when you stop on its pad (once per visit), and the horn key (B) while you drive. */
@Environment(EnvType.CLIENT)
public final class CustomsClient {
    public static KeyMapping HORN, LET_HER_DRIVE;
    private static int still;
    private static boolean shownThisVisit;
    /** For tests. */
    public static int opened;

    private CustomsClient() {
    }

    public static void register(KeyMapping.Category cat) {
        HORN = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.horn", com.mojang.blaze3d.platform.InputConstants.KEY_B, cat));
        LET_HER_DRIVE = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.let_her_drive", com.mojang.blaze3d.platform.InputConstants.KEY_N, cat));
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        boolean inCar = mc.player.getVehicle() instanceof CarEntity;
        while (HORN != null && HORN.consumeClick()) if (inCar) mc.player.connection.sendCommand("girlfriend horn");
        while (LET_HER_DRIVE != null && LET_HER_DRIVE.consumeClick()) if (inCar) mc.player.connection.sendCommand("girlfriend letherdrive");
        if (!(mc.player.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != mc.player) {
            still = 0;
            shownThisVisit = false;
            return;
        }
        if (!CustomsPadBlock.near(mc.level, car.blockPosition())) {
            still = 0;
            shownThisVisit = false;
            return;
        }
        double moved = Math.hypot(car.getX() - car.xo, car.getZ() - car.zo);
        still = moved < 0.03 ? still + 1 : 0;
        if (still >= 12 && !shownThisVisit && mc.gui.screen() == null) {
            shownThisVisit = true;
            opened++;
            mc.gui.setScreen(new CustomsScreen());
        }
    }
}
