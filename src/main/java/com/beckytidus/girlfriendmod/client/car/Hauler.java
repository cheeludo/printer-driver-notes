package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * The car hauler's trailer (behind the semi's cab): an open steel frame with two decks of wheel tracks, three cars on
 * each, side rails in the truck's paint, posts and braces, yellow wheel straps, and the loading ramps at the back
 * (down when it's parked, folded up when it's driving). The cars themselves ride on it as passengers.
 */
public final class Hauler {
    static final Identifier STEEL = CarRenderer.car("trim_chrome"), DARK = CarRenderer.vanilla("gray_concrete"), BLACK = CarRenderer.vanilla("black_concrete"),
        STRAP = CarRenderer.vanilla("yellow_concrete");
    private static final int GLOW = 0xF000F0;
    public static volatile long drawn;

    private Hauler() {
    }

    static void trailer(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c) {
        drawn++;
        int light = s.lightCoords;
        float z0 = CarEntity.HAULER_BACK, z1 = 2.25f, lo = CarEntity.HAULER_LOW - 0.08f, hi = CarEntity.HAULER_HIGH - 0.08f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            // the main beams under the lower deck, and the tracks (two each deck, a car's wheels on each)
            for (float x : new float[]{-0.9f, 0.9f}) Quads.box(p, vc, x - 0.12f, 0.78f, z0, x + 0.12f, lo - 0.04f, z1, -1, light);
            for (float y : new float[]{lo, hi})
                for (float x : new float[]{-0.62f, 0.62f}) Quads.box(p, vc, x - 0.26f, y, z0, x + 0.26f, y + 0.08f, z1, -1, light);
            // cross members
            for (float z = z0 + 0.3f; z < z1; z += 1.2f) Quads.box(p, vc, -1.1f, lo - 0.06f, z - 0.05f, 1.1f, lo, z + 0.05f, -1, light);
            for (float z = z0 + 0.3f; z < z1; z += 1.2f) Quads.box(p, vc, -1.1f, hi - 0.06f, z - 0.05f, 1.1f, hi, z + 0.05f, -1, light);
        });
        Identifier paint = CarRenderer.paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            // the posts up each side and the top rails, in the truck's paint
            for (float x : new float[]{-1.15f, 1.15f}) {
                for (float z = z0 + 0.1f; z <= z1; z += 2.4f) Quads.box(p, vc, x - 0.06f, lo - 0.1f, z - 0.06f, x + 0.06f, hi + 0.34f, z + 0.06f, -1, light);
                Quads.box(p, vc, x - 0.07f, hi + 0.08f, z0, x + 0.07f, hi + 0.22f, z1, -1, light);
                Quads.box(p, vc, x - 0.07f, lo + 0.1f, z0, x + 0.07f, lo + 0.22f, z1, -1, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(STEEL), (p, vc) -> {
            // diagonal braces between the posts
            for (float x : new float[]{-1.15f, 1.15f})
                for (float z = z0 + 0.1f; z + 2.4f <= z1; z += 2.4f) Quads.beam(p, vc, x, lo + 0.2f, z, x, hi + 0.08f, z + 2.4f, 0.04f, -1, light);
            // the ramps: two tracks down to the road behind (when it's parked), or folded up against the back
            for (float x : new float[]{-0.62f, 0.62f}) {
                if (s.rampsDown) {
                    Quads.quad(p, vc, new float[]{x - 0.26f, lo + 0.08f, z0}, new float[]{x - 0.26f, 0.02f, CarEntity.HAULER_RAMP}, new float[]{x + 0.26f, 0.02f, CarEntity.HAULER_RAMP},
                        new float[]{x + 0.26f, lo + 0.08f, z0}, 0, 0, 1, 1, -1, light);
                    for (float t = 0.1f; t < 1; t += 0.12f) { // the grip bars across them
                        float z = z0 + (CarEntity.HAULER_RAMP - z0) * t, y = lo + 0.08f + (0.02f - lo - 0.08f) * t;
                        Quads.box(p, vc, x - 0.26f, y, z - 0.02f, x + 0.26f, y + 0.03f, z + 0.02f, -1, light);
                    }
                } else Quads.box(p, vc, x - 0.26f, lo + 0.08f, z0 - 0.12f, x + 0.26f, lo + 1.7f, z0 - 0.04f, -1, light);
            }
        });
        // yellow straps over the wheels of each car aboard
        if (s.loaded > 0)
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(STRAP), (p, vc) -> {
                for (int k = 0; k < s.loaded && k < CarEntity.HAULER_SLOTS.length; k++) {
                    float y = (k < 3 ? lo : hi) + 0.09f, z = CarEntity.HAULER_SLOTS[k % 3];
                    for (float dz : new float[]{-0.95f, 0.95f})
                        for (float x : new float[]{-0.62f, 0.62f}) Quads.box(p, vc, x - 0.06f, y, z + dz - 0.32f, x + 0.06f, y + 0.02f, z + dz + 0.32f, -1, light);
                }
            });
        // the back: a light bar, number plate, mud flaps
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(BLACK), (p, vc) -> {
            for (float x : new float[]{-1.0f, 1.0f}) Quads.box(p, vc, x - 0.25f, 0.2f, z0 + 0.4f, x + 0.25f, 0.85f, z0 + 0.45f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CarRenderer.vanilla("red_concrete")), (p, vc) -> {
            for (float x = -1.05f; x <= 1.06f; x += 0.35f) Quads.box(p, vc, x - 0.06f, hi + 0.3f, z0 - 0.02f, x + 0.06f, hi + 0.36f, z0 + 0.02f, -1, s.rampsDown ? light : GLOW);
        });
    }
}
