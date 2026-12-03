package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * A round minimap in the top-right corner whenever you're in a car: it turns with you (up is the way you're driving),
 * streets in light grey, buildings dark, grass green, water blue; other cars are yellow dots, she's a pink one, and
 * your speed sits underneath.
 */
@Environment(EnvType.CLIENT)
public final class Minimap {
    private static final int N = 96;
    private static final Identifier TEX = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "minimap");
    private static DynamicTexture texture;
    private static long lastDraw;
    /** For tests: how many times it was drawn. */
    public static int frames;
    public static boolean enabled = true;

    private Minimap() {
    }

    private static int roadOrColor(net.minecraft.client.multiplayer.ClientLevel level, BlockPos.MutableBlockPos p, int baseY) {
        BlockState st = level.getBlockState(p);
        String n = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        if (n.equals("black_concrete") || n.equals("polished_blackstone") || n.equals("polished_blackstone_slab")) return 0xFFB9BCC6; // streets and highways
        if ((n.equals("yellow_concrete") || n.equals("white_concrete")) && p.getY() <= baseY + 1) return 0xFFE8E2C0;  // road lines
        if (p.getY() > baseY + 3) return 0xFF39405A;                                                                      // buildings
        if (st.is(Blocks.WATER)) return 0xFF3A7BD5;
        MapColor mc = st.getMapColor(level, p);
        if (mc == MapColor.GRASS || mc == MapColor.PLANT || mc == MapColor.COLOR_GREEN) return 0xFF2F5E3C;
        int rgb = mc == MapColor.NONE ? 0x55606A : mc.col;
        int r = ((rgb >> 16) & 255) * 3 / 5, g = ((rgb >> 8) & 255) * 3 / 5, b = (rgb & 255) * 3 / 5;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void redraw(Minecraft mc, Entity car) {
        var level = mc.level;
        NativeImage img = new NativeImage(N, N, true);
        double yaw = Math.toRadians(car.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
        int baseY = (int) Math.floor(car.getY()) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double scale = 1.0;
        int half = N / 2;
        for (int py = 0; py < N; py++) {
            for (int px = 0; px < N; px++) {
                int dx = px - half, dy = py - half;
                double d2 = dx * dx + dy * dy;
                int argb;
                if (d2 > (half - 1) * (half - 1)) argb = 0;
                else if (d2 > (half - 3) * (half - 3)) argb = 0xFF1A1420;                // the rim
                else {
                    double wx = car.getX() + (rx * dx + fx * -dy) * scale, wz = car.getZ() + (rz * dx + fz * -dy) * scale;
                    int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
                    if (!level.hasChunk(bx >> 4, bz >> 4)) argb = 0xFF16121C;
                    else {
                        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                        p.set(bx, y, bz);
                        argb = roadOrColor(level, p, baseY);
                    }
                }
                img.setPixel(px, py, argb);
            }
        }
        if (texture != null) mc.getTextureManager().release(TEX);
        texture = new DynamicTexture(() -> "girlfriend minimap", img);
        mc.getTextureManager().register(TEX, texture);
    }

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null || mc.level == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        if (!(mc.player.getVehicle() instanceof CarEntity car)) return;
        long now = mc.level.getGameTime();
        if (texture == null || now - lastDraw >= 3 || now < lastDraw) {
            lastDraw = now;
            redraw(mc, car);
        }
        frames++;
        int w = mc.getWindow().getGuiScaledWidth();
        int x = w - N - 6, y = 6 + (mc.player.getActiveEffects().isEmpty() ? 0 : 26);
        g.blit(TEX, x, y, x + N, y + N, 0f, 1f, 0f, 1f);
        int cx = x + N / 2, cy = y + N / 2;
        double yaw = Math.toRadians(car.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
        // dots: other cars, her
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == car || e == mc.player) continue;
            boolean her = e instanceof GirlFriendEntity gf && mc.player.getUUID().equals(gf.getOwnerUUID()) && e.getVehicle() != car;
            boolean other = e instanceof CarEntity || e instanceof com.beckytidus.girlfriendmod.entity.JetEntity;
            if (!her && !other) continue;
            double ox = e.getX() - car.getX(), oz = e.getZ() - car.getZ();
            double sx = ox * rx + oz * rz, sy = -(ox * fx + oz * fz);
            if (sx * sx + sy * sy > (N / 2.0 - 5) * (N / 2.0 - 5)) {
                if (!her) continue;
                double len = Math.sqrt(sx * sx + sy * sy), k = (N / 2.0 - 6) / len; // pin her to the rim when she's far
                sx *= k;
                sy *= k;
            }
            int px = cx + (int) Math.round(sx), py = cy + (int) Math.round(sy);
            int col = her ? 0xFFFF5FA8 : 0xFFFFD54A;
            if (e instanceof CarEntity pc && pc.isPolice()) col = (frames / 8) % 2 == 0 ? 0xFFFF3030 : 0xFF3A6BFF;
            g.fill(px - (her ? 2 : 1), py - (her ? 2 : 1), px + (her ? 2 : 2), py + (her ? 2 : 2), 0xFF000000);
            g.fill(px - 1, py - 1, px + (her ? 2 : 1), py + (her ? 2 : 1), col);
        }
        // the GPS mark: a pink diamond (pinned to the rim while it's far) and its distance under the speed
        if (Gps.active) {
            double ox = Gps.x - car.getX(), oz = Gps.z - car.getZ();
            double sx = ox * rx + oz * rz, sy = -(ox * fx + oz * fz);
            double len = Math.sqrt(sx * sx + sy * sy), lim = N / 2.0 - 6;
            if (len > lim) {
                sx *= lim / len;
                sy *= lim / len;
            }
            int px = cx + (int) Math.round(sx), py = cy + (int) Math.round(sy);
            for (int k = 0; k <= 3; k++) {
                g.fill(px - (3 - k) - 1, py - k - 1, px + (3 - k) + 2, py - k, 0xFF000000);
                g.fill(px - (3 - k) - 1, py + k, px + (3 - k) + 2, py + k + 1, 0xFF000000);
            }
            for (int k = 0; k <= 2; k++) {
                g.fill(px - (2 - k), py - k, px + (2 - k) + 1, py - k + 1, 0xFFFF4FA0);
                g.fill(px - (2 - k), py + k, px + (2 - k) + 1, py + k + 1, 0xFFFF4FA0);
            }
        }
        // you: a white arrow in the middle, pointing up
        g.fill(cx, cy - 4, cx + 1, cy + 3, 0xFFFFFFFF);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 2, 0xFFFFFFFF);
        g.fill(cx - 2, cy, cx + 3, cy + 2, 0xFFFFFFFF);
        // north on the rim
        double sxN = -rz, syN = fz;
        double l = Math.sqrt(sxN * sxN + syN * syN);
        int npx = cx + (int) Math.round(sxN / l * (N / 2.0 - 6)), npy = cy + (int) Math.round(syN / l * (N / 2.0 - 6));
        g.fill(npx - 4, npy - 5, npx + 4, npy + 5, 0xC0000000);
        g.text(mc.font, "N", npx - 2, npy - 4, 0xFFFF7EB6, false);
        // speed underneath
        double bps = Math.sqrt(Math.pow(car.getX() - car.xo, 2) + Math.pow(car.getZ() - car.zo, 2)) * 20;
        String sp = (int) Math.round(bps * 3.6) + " km/h";
        if (Gps.active) {
            int d = (int) Gps.distance(mc);
            sp += "  ·  📍 " + Gps.shown(mc) + " " + (d < 1000 ? d + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000.0));
        }
        int tw = mc.font.width(sp);
        // a hint: she can drive you there
        boolean herIn = false;
        for (Entity e : car.getPassengers()) if (e instanceof GirlFriendEntity) herIn = true;
        if (Gps.active && herIn && car.getControllingPassenger() == mc.player) {
            String hint = "N: let her drive";
            g.text(mc.font, hint, x + N / 2 - mc.font.width(hint) / 2, y + N + 17, 0xFFFF9FCF, true);
        }
        if (Gps.wanted > 0) {
            // wanted stars along the top of the map
            String st = com.beckytidus.girlfriendmod.city.Wanted.starText(Gps.wanted);
            int sw = mc.font.width(st);
            g.fill(x + N / 2 - sw / 2 - 3, y + 1, x + N / 2 + sw / 2 + 3, y + 12, 0xB0000000);
            g.text(mc.font, st, x + N / 2 - sw / 2, y + 3, Gps.starColor(), false);
        }
        if (Gps.wanted > 0 && Gps.searching) {
            // the search area: a dotted red ring round where they last saw you (the part of it on the map)
            for (int a = 0; a < 360; a += 3) {
                double wx = Gps.searchX + Math.cos(Math.toRadians(a)) * Gps.searchR, wz = Gps.searchZ + Math.sin(Math.toRadians(a)) * Gps.searchR;
                double ox = wx - car.getX(), oz = wz - car.getZ();
                double sx = ox * rx + oz * rz, sy = -(ox * fx + oz * fz);
                if (sx * sx + sy * sy > (N / 2.0 - 4) * (N / 2.0 - 4)) continue;
                int px = cx + (int) Math.round(sx), py = cy + (int) Math.round(sy);
                g.fill(px, py, px + 1, py + 1, 0xC0FF4040);
            }
        }
        int tx = Math.min(x + N / 2 - tw / 2, w - tw - 6);
        g.fill(tx - 4, y + N + 2, tx + tw + 4, y + N + 14, 0x90000000);
        g.text(mc.font, sp, tx, y + N + 4, 0xFFFFFFFF, false);
    }
}
