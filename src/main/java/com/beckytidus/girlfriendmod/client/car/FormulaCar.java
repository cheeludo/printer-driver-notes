package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * The formula car: a single-seat open-wheel racer. A long narrow nose to a wide front wing with end plates, the
 * driver in an open cockpit under the safety halo, sidepods with their intakes, the air box above the driver's head,
 * the engine cover tapering to a shark fin, a tall rear wing on its pylon, and four big bare slicks out in the air.
 * Faces +z; about 3.4 long.
 */
public final class FormulaCar {
    static final Identifier CARBON = CarRenderer.car("carbon"), TIRE = CarRenderer.car("tire"), CHROME = CarRenderer.car("trim_chrome"),
        DARK = CarRenderer.vanilla("black_concrete"), WHITE = CarRenderer.car("paint_white"), SEAT = CarRenderer.vanilla("black_wool"),
        TAIL = CarRenderer.vanilla("red_concrete");
    static final float FZ = 1.05f, RZ = -1.1f, FR = 0.27f, RR = 0.3f, TRACK = 0.78f;
    public static volatile long drawn;

    private FormulaCar() {
    }

    /** The tub and nose: z, bottom, shoulder, top, half-widths (see {@link GtCar#ring}). */
    static final float[][] TUB = {
        {-1.42f, 0.16f, 0.36f, 0.42f, 0.16f, 0.16f, 0.1f},
        {-1.0f, 0.14f, 0.48f, 0.6f, 0.3f, 0.3f, 0.18f},
        {-0.55f, 0.12f, 0.5f, 0.66f, 0.36f, 0.36f, 0.22f},
        {-0.1f, 0.12f, 0.5f, 0.56f, 0.34f, 0.34f, 0.3f},
        {0.45f, 0.12f, 0.46f, 0.52f, 0.3f, 0.3f, 0.26f},
        {1.0f, 0.18f, 0.38f, 0.42f, 0.18f, 0.18f, 0.14f},
        {1.62f, 0.2f, 0.28f, 0.3f, 0.08f, 0.08f, 0.06f},
    };
    /** The sidepods either side of the tub. */
    static final float[][] POD = {
        {-0.95f, 0.14f, 0.3f, 0.34f, 0.12f, 0.12f, 0.1f},
        {-0.4f, 0.14f, 0.38f, 0.44f, 0.18f, 0.18f, 0.16f},
        {0.2f, 0.14f, 0.4f, 0.46f, 0.2f, 0.2f, 0.18f},
    };

    static void draw(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c) {
        drawn++;
        int light = s.lightCoords;
        Identifier paint = CarRenderer.paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            GtCar.loft(p, vc, TUB, -1, light);
            GtCar.cap(p, vc, TUB[0], -1, light);
            GtCar.cap(p, vc, TUB[TUB.length - 1], -1, light);
            for (float sx : new float[]{1, -1}) GtCar.loft(p, vc, POD, sx * 0.48f, -1, light);
            // the air box over the driver's head, and the shark fin running back from it
            Quads.box(p, vc, -0.1f, 0.66f, -0.5f, 0.1f, 0.86f, -0.28f, -1, light);
            Quads.box(p, vc, -0.015f, 0.42f, -1.38f, 0.015f, 0.8f, -0.5f, -1, light);
            // the rear wing's end plates
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx > 0 ? 0.42f : -0.45f, 0.5f, -1.62f, sx > 0 ? 0.45f : -0.42f, 0.98f, -1.28f, -1, light);
            // the front wing's end plates
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx > 0 ? 0.74f : -0.77f, 0.06f, 1.52f, sx > 0 ? 0.77f : -0.74f, 0.24f, 1.9f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CARBON), (p, vc) -> {
            // the front wing: three stacked elements across the full width, curving up at the ends
            for (int k = 0; k < 3; k++) {
                float y = 0.08f + k * 0.05f, z0 = 1.86f - k * 0.08f, z1 = z0 - 0.14f;
                Quads.quad(p, vc, new float[]{-0.75f, y + 0.03f, z0}, new float[]{-0.75f, y, z1}, new float[]{0.75f, y, z1}, new float[]{0.75f, y + 0.03f, z0}, 0, 0, 1, 1, -1, light);
            }
            // the rear wing: a main plane and a flap above, on a single pylon
            Quads.quad(p, vc, new float[]{-0.43f, 0.86f, -1.3f}, new float[]{-0.43f, 0.82f, -1.5f}, new float[]{0.43f, 0.82f, -1.5f}, new float[]{0.43f, 0.86f, -1.3f}, 0, 0, 1, 1, -1, light);
            Quads.quad(p, vc, new float[]{-0.43f, 0.95f, -1.46f}, new float[]{-0.43f, 0.92f, -1.6f}, new float[]{0.43f, 0.92f, -1.6f}, new float[]{0.43f, 0.95f, -1.46f}, 0, 0, 1, 1, -1, light);
            Quads.box(p, vc, -0.03f, 0.4f, -1.46f, 0.03f, 0.84f, -1.36f, -1, light);
            // the floor (plank) and the diffuser under the back
            Quads.box(p, vc, -0.62f, 0.08f, -1.2f, 0.62f, 0.12f, 0.75f, -1, light);
            for (float x = -0.36f; x <= 0.37f; x += 0.18f) Quads.box(p, vc, x - 0.01f, 0.12f, -1.5f, x + 0.01f, 0.28f, -1.2f, -1, light);
            // the suspension arms out to the wheels (two each)
            for (float z : new float[]{FZ, RZ})
                for (float sx : new float[]{1, -1}) {
                    float wx = sx * TRACK;
                    Quads.beam(p, vc, sx * 0.25f, 0.24f, z + 0.12f, wx, z == FZ ? FR : RR, z, 0.025f, -1, light);
                    Quads.beam(p, vc, sx * 0.25f, 0.36f, z - 0.12f, wx, (z == FZ ? FR : RR) + 0.05f, z, 0.025f, -1, light);
                }
            // the halo over the cockpit: a hoop from behind the driver to a single post in front
            Quads.beam(p, vc, -0.2f, 0.66f, -0.28f, -0.17f, 0.76f, 0.05f, 0.03f, -1, light);
            Quads.beam(p, vc, 0.2f, 0.66f, -0.28f, 0.17f, 0.76f, 0.05f, 0.03f, -1, light);
            Quads.beam(p, vc, -0.17f, 0.76f, 0.05f, 0.17f, 0.76f, 0.05f, 0.03f, -1, light);
            Quads.beam(p, vc, 0, 0.76f, 0.07f, 0, 0.54f, 0.25f, 0.035f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            // the cockpit's opening (a dark rim), the sidepods' intakes, the air box's mouth
            Quads.box(p, vc, -0.21f, 0.555f, -0.3f, 0.21f, 0.565f, 0.28f, -1, light);
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.48f - 0.15f, 0.2f, 0.29f, sx * 0.48f + 0.15f, 0.42f, 0.31f, -1, light);
            Quads.box(p, vc, -0.07f, 0.68f, -0.275f, 0.07f, 0.82f, -0.27f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            // the number on the nose and a stripe down the engine cover
            Quads.box(p, vc, -0.06f, 0.425f, 0.75f, 0.06f, 0.43f, 0.95f, -1, light);
            Quads.box(p, vc, -0.02f, 0.805f, -1.3f, 0.02f, 0.81f, -0.55f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            Quads.box(p, vc, -0.16f, 0.14f, -0.26f, 0.16f, 0.24f, 0.2f, -1, light);
            Quads.box(p, vc, -0.17f, 0.24f, -0.3f, 0.17f, 0.56f, -0.24f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> Quads.box(p, vc, -0.04f, 0.32f, -1.44f, 0.04f, 0.4f, -1.42f, -1, s.hasDriver ? 0xF000F0 : light));
        // the steering wheel (small, squared off) in front of the driver
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            float a = s.steer * 1.2f;
            float cx = (float) Math.cos(a) * 0.1f, cy = (float) Math.sin(a) * 0.1f;
            Quads.beam(p, vc, -cx, 0.5f - cy, 0.2f, cx, 0.5f + cy, 0.2f, 0.04f, -1, light);
        });
        // the wheels: big bare slicks, the back ones wider
        for (float z : new float[]{RZ, FZ})
            for (float sx : new float[]{1, -1}) {
                boolean rear = z < 0;
                float r = rear ? RR : FR, hw = rear ? 0.17f : 0.13f;
                pose.pushPose();
                pose.translate(sx * TRACK, r, z);
                if (!rear) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / r));
                float rr = r;
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
                    for (int i = 0; i < 16; i++) {
                        double a0 = i * Math.PI / 8, a1 = a0 + Math.PI / 8;
                        float y0 = (float) Math.cos(a0) * rr, z0 = (float) Math.sin(a0) * rr, y1 = (float) Math.cos(a1) * rr, z1 = (float) Math.sin(a1) * rr;
                        Quads.quad(p, vc, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{hw, y1, z1}, new float[]{hw, y0, z0}, 0, 0, 1, 0.2f, -1, light);
                        Quads.quad(p, vc, new float[]{-hw, 0, 0}, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{-hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
                        Quads.quad(p, vc, new float[]{hw, 0, 0}, new float[]{hw, y0, z0}, new float[]{hw, y1, z1}, new float[]{hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
                    }
                });
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
                    float hx = sx * (hw + 0.004f), ri = rr * 0.6f;
                    for (int i = 0; i < 6; i++) {
                        double a = i * Math.PI / 3;
                        Quads.beam(p, vc, hx, 0, 0, hx, (float) Math.cos(a) * ri, (float) Math.sin(a) * ri, 0.04f, -1, light);
                    }
                });
                pose.popPose();
            }
    }
}
