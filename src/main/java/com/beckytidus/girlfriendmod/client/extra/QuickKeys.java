package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Shortcuts (rebindable in Options > Controls): G opens her menu from anywhere nearby (no walking up and clicking),
 * H calls her to you (she pops up behind you if she's far away), J: follow me / wait here, K: the travel menu.
 */
@Environment(EnvType.CLIENT)
public final class QuickKeys {
    public static KeyMapping MENU, CALL, FOLLOW, TRAVEL, MAP;

    private QuickKeys() {
    }

    public static void register() {
        KeyMapping.Category cat = KeyMapping.Category.register(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "her"));
        MENU = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.menu", com.mojang.blaze3d.platform.InputConstants.KEY_G, cat));
        CALL = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.call", com.mojang.blaze3d.platform.InputConstants.KEY_H, cat));
        FOLLOW = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.follow", com.mojang.blaze3d.platform.InputConstants.KEY_J, cat));
        TRAVEL = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.travel", com.mojang.blaze3d.platform.InputConstants.KEY_K, cat));
        MAP = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.girlfriend-mod.map", com.mojang.blaze3d.platform.InputConstants.KEY_M, cat));
    }

    /** Your girlfriend closest to you (that the game knows about), or null. */
    public static GirlFriendEntity mine(Minecraft mc) {
        if (mc.level == null || mc.player == null) return null;
        GirlFriendEntity best = null;
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof GirlFriendEntity g && g.isAlive() && mc.player.getUUID().equals(g.getOwnerUUID())
                && (best == null || g.distanceToSqr(mc.player) < best.distanceToSqr(mc.player))) best = g;
        }
        return best;
    }

    public static void tick(Minecraft mc) {
        if (MENU == null || mc.player == null) return;
        while (MENU.consumeClick()) {
            GirlFriendEntity g = mine(mc);
            if (g == null) {
                mc.player.connection.sendCommand("girlfriend call");
                pendingMenu = 60;
            }
            else if (g.distanceToSqr(mc.player) > 10 * 10) {
                // the menu's buttons need her within reach: call her over first, then open it
                ClientPlayNetworking.send(new GirlfriendActionPayload(g.getId(), "call", ""));
                pendingMenu = 40;
            } else mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen(g));
        }
        while (CALL.consumeClick()) {
            GirlFriendEntity g = mine(mc);
            if (g == null) mc.player.connection.sendCommand("girlfriend call"); // too far for this screen to see her: the server finds her
            else ClientPlayNetworking.send(new GirlfriendActionPayload(g.getId(), "call", ""));
        }
        while (TRAVEL.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new TravelScreen(null));
        while (MAP.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new CityMapScreen(null));
        while (FOLLOW.consumeClick()) {
            GirlFriendEntity g = mine(mc);
            if (g != null) ClientPlayNetworking.send(new GirlfriendActionPayload(g.getId(), "follow_far", ""));
        }
        if (pendingMenu > 0 && --pendingMenu % 5 == 0) {
            GirlFriendEntity g = mine(mc);
            if (g != null && g.distanceToSqr(mc.player) < 9 * 9 && mc.gui.screen() == null) {
                pendingMenu = 0;
                mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen(g));
            }
        }
    }

    private static int pendingMenu;
}
