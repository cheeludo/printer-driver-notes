package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * The widebody classic: an air-cooled, rear-engined 80s coupe with a bolt-on widebody kit. Big riveted flares over
 * every wheel, a low stance on deep-dish wheels, round headlights up on the front wings, a carbon lip, a ducktail with
 * a big wing on top, the full-width red light bar across the tail, a banner across the top of the windscreen. Gold by
 * default (see {@link com.beckytidus.girlfriendmod.entity.CarEntity#WIDEBODY}).
 * <p>
 * Faces +z; +x is its left (the driver's side). About 2.95 long, 1.96 across the flares.
 */
public final class WidebodyCar {
    static final Identifier CARBON = CarRenderer.car("carbon"), TIRE = CarRenderer.car("tire"), CHROME = CarRenderer.car("trim_chrome"),
        GOLD = CarRenderer.car("trim_gold"), DARK = CarRenderer.vanilla("black_concrete"), SEAT = CarRenderer.vanilla("brown_wool"),
        LIGHT = CarRenderer.vanilla("white_concrete"), TAIL = CarRenderer.vanilla("red_concrete"), GLASS = CarRenderer.car("glass");
    static final float FZ = 0.92f, RZ = -0.95f, WR = 0.27f;
    private static final int GLOW = 0xF000F0;
    public static volatile long drawn;

    private WidebodyCar() {
    }

    /** The body under the flares: z, bottom, shoulder, top heights, then the half-widths (see {@link GtCar#ring}). */
    static final float[][] BODY = {
        {-1.47f, 0.2f, 0.5f, 0.6f, 0.72f, 0.74f, 0.66f},
        {-1.38f, 0.17f, 0.56f, 0.64f, 0.76f, 0.78f, 0.7f},
        {-0.6f, 0.17f, 0.6f, 0.66f, 0.77f, 0.79f, 0.72f},
        {0.6f, 0.17f, 0.6f, 0.64f, 0.76f, 0.78f, 0.72f},
        {1.2f, 0.17f, 0.5f, 0.55f, 0.74f, 0.76f, 0.68f},
        {1.42f, 0.18f, 0.38f, 0.44f, 0.7f, 0.7f, 0.6f},
        {1.48f, 0.2f, 0.32f, 0.36f, 0.64f, 0.62f, 0.52f},
    };

    /** A flare round a wheel at z0 (length half-length, out to half-width w): its arch rises over the tyre. */
    static float[][] flare(float z0, float half, float w, float top) {
        int n = 9;
        float[][] st = new float[n][];
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f), z = z0 - half + 2 * half * t;
            float k = (float) Math.sin(Math.PI * t);                        // 0 at the ends, 1 over the wheel
            float arch = 0.2f + 0.38f * (float) Math.sqrt(Math.max(0, 1 - Math.pow((z - z0) / (half * 0.82f), 2)));
            st[i] = new float[]{z, Math.max(0.2f, arch), top - 0.05f * (1 - k), top, 0.74f + (w - 0.74f) * k, 0.74f + (w - 0.74f) * k, 0.7f + (w - 0.78f) * k};
        }
        return st;
    }

    static final float[][] FRONT_FLARE = flare(FZ, 0.46f, 0.93f, 0.58f), REAR_FLARE = flare(RZ, 0.5f, 0.99f, 0.64f);

    static void draw(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c) {
        drawn++;
        int light = s.lightCoords;
        Identifier paint = CarRenderer.paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            GtCar.loft(p, vc, BODY, -1, light);
            GtCar.cap(p, vc, BODY[0], -1, light);
            GtCar.cap(p, vc, BODY[BODY.length - 1], -1, light);
            for (float[][] fl : new float[][][]{FRONT_FLARE, REAR_FLARE}) {
                GtCar.loft(p, vc, fl, -1, light);
                GtCar.cap(p, vc, fl[0], -1, light);
                GtCar.cap(p, vc, fl[fl.length - 1], -1, light);
            }
            // the cabin: the roof's long curve down to the tail (the fastback), the pillars, the doors' tops
            float[][] roof = {{0.74f, 0.62f, 0.62f}, {0.4f, 0.97f, 0.56f}, {0.0f, 1.01f, 0.57f}, {-0.45f, 0.95f, 0.6f}, {-0.9f, 0.78f, 0.66f}, {-1.32f, 0.64f, 0.68f}};
            for (int i = 1; i + 1 < roof.length; i++) { // (the windscreen is the first span, glass)
                float[] a = roof[i], b = roof[i + 1];
                if (i == 3) continue; // (the rear window)
                Quads.quad(p, vc, new float[]{-a[2], a[1], a[0]}, new float[]{-b[2], b[1], b[0]}, new float[]{b[2], b[1], b[0]}, new float[]{a[2], a[1], a[0]}, 0, 0, 1, 1, -1, light);
            }
            for (float sx : new float[]{1, -1}) {
                Quads.beam(p, vc, sx * 0.56f, 0.97f, 0.4f, sx * 0.68f, 0.63f, 0.74f, 0.04f, -1, light);   // A-pillar
                Quads.beam(p, vc, sx * 0.6f, 0.95f, -0.45f, sx * 0.74f, 0.63f, -0.6f, 0.06f, -1, light); // B / C pillar
                // the rear side of the roof down to the wings (the quarter panel round the little window)
                Quads.quad(p, vc, new float[]{sx * 0.6f, 0.95f, -0.45f}, new float[]{sx * 0.66f, 0.78f, -0.9f}, new float[]{sx * 0.74f, 0.64f, -0.9f}, new float[]{sx * 0.74f, 0.64f, -0.6f}, 0, 0, 1, 1, -1, light);
            }
            // the ducktail: a lip kicked up off the engine lid
            Quads.quad(p, vc, new float[]{-0.66f, 0.64f, -1.3f}, new float[]{-0.68f, 0.72f, -1.5f}, new float[]{0.68f, 0.72f, -1.5f}, new float[]{0.66f, 0.64f, -1.3f}, 0, 0, 1, 1, -1, light);
            // the wing on top: a big flat plane on two uprights, with end plates
            Quads.box(p, vc, -0.88f, 1.02f, -1.56f, 0.88f, 1.06f, -1.24f, -1, light);
            for (float sx : new float[]{1, -1}) {
                Quads.box(p, vc, sx * 0.3f - 0.03f, 0.7f, -1.46f, sx * 0.3f + 0.03f, 1.02f, -1.34f, -1, light);
                Quads.box(p, vc, sx > 0 ? 0.86f : -0.9f, 0.94f, -1.58f, sx > 0 ? 0.9f : -0.86f, 1.12f, -1.22f, -1, light);
            }
            // round mirrors on the doors
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx > 0 ? 0.8f : -0.94f, 0.68f, 0.5f, sx > 0 ? 0.94f : -0.8f, 0.78f, 0.58f, -1, light);
        });
        // ---- the flares' rivets, the wheel-arch lips
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            for (float[][] fl : new float[][][]{FRONT_FLARE, REAR_FLARE})
                for (int i = 1; i + 1 < fl.length; i++) {
                    float[] st = fl[i];
                    for (float sx : new float[]{1, -1}) {
                        float x = sx * (st[4] + 0.004f), y = st[1] + 0.035f;
                        Quads.box(p, vc, Math.min(x, x + sx * 0.012f), y - 0.012f, st[0] - 0.012f, Math.max(x, x + sx * 0.012f), y + 0.012f, st[0] + 0.012f, -1, light);
                    }
                }
            // door handles, the window trim, the exhausts
            for (float sx : new float[]{1, -1}) {
                Quads.box(p, vc, sx > 0 ? 0.785f : -0.8f, 0.53f, -0.2f, sx > 0 ? 0.8f : -0.785f, 0.56f, -0.06f, -1, light);
                Quads.beam(p, vc, sx * 0.69f, 0.64f, 0.72f, sx * 0.75f, 0.65f, -0.6f, 0.015f, -1, light);
            }
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.42f - 0.07f, 0.22f, -1.55f, sx * 0.42f + 0.07f, 0.3f, -1.44f, -1, light);
        });
        // ---- carbon: the front lip and canards, the side skirts, the rear diffuser
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CARBON), (p, vc) -> {
            Quads.box(p, vc, -0.72f, 0.12f, 1.36f, 0.72f, 0.16f, 1.6f, -1, light);
            for (float sx : new float[]{1, -1}) {
                Quads.quad(p, vc, new float[]{sx * 0.6f, 0.28f, 1.5f}, new float[]{sx * 0.78f, 0.28f, 1.36f}, new float[]{sx * 0.78f, 0.3f, 1.24f}, new float[]{sx * 0.6f, 0.31f, 1.4f}, 0, 0, 1, 1, -1, light);
                Quads.box(p, vc, sx > 0 ? 0.76f : -0.86f, 0.13f, -0.44f, sx > 0 ? 0.86f : -0.76f, 0.21f, 0.44f, -1, light);
            }
            Quads.box(p, vc, -0.66f, 0.13f, -1.56f, 0.66f, 0.17f, -1.3f, -1, light);
        });
        // ---- dark: the floor, the wheel wells, the engine lid's grille, the bumper's vents, the windscreen banner
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.68f, 0.14f, -1.4f, 0.68f, 0.18f, 1.4f, -1, light);
            for (float z : new float[]{FZ, RZ}) Quads.box(p, vc, -0.6f, 0.18f, z - 0.3f, 0.6f, 0.55f, z + 0.3f, -1, light);
            for (int i = 0; i < 6; i++) {
                float z = -1.0f - i * 0.05f, y = 0.78f - (0.14f * (i * 0.05f + 0.1f) / 0.42f);
                Quads.box(p, vc, -0.32f, y - 0.004f, z - 0.015f, 0.32f, y + 0.012f, z + 0.015f, -1, light);
            }
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.4f - 0.16f, 0.2f, 1.47f, sx * 0.4f + 0.16f, 0.29f, 1.5f, -1, light);
            Quads.quad(p, vc, new float[]{-0.555f, 0.965f, 0.405f}, new float[]{-0.58f, 0.9f, 0.47f}, new float[]{0.58f, 0.9f, 0.47f}, new float[]{0.555f, 0.965f, 0.405f}, 0, 0, 1, 1, -1, light);
        });
        // ---- glass: the windscreen, the side and quarter windows, the rear window
        c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-0.56f, 0.97f, 0.4f}, new float[]{-0.62f, 0.62f, 0.74f}, new float[]{0.62f, 0.62f, 0.74f}, new float[]{0.56f, 0.97f, 0.4f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
            Quads.quad(p, vc, new float[]{-0.6f, 0.95f, -0.45f}, new float[]{-0.66f, 0.78f, -0.9f}, new float[]{0.66f, 0.78f, -0.9f}, new float[]{0.6f, 0.95f, -0.45f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
            for (float sx : new float[]{1, -1}) {
                Quads.quad(p, vc, new float[]{sx * 0.57f, 0.99f, 0.36f}, new float[]{sx * 0.69f, 0.64f, 0.7f}, new float[]{sx * 0.75f, 0.64f, -0.56f}, new float[]{sx * 0.6f, 0.95f, -0.42f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
            }
        });
        // ---- lights: the round headlamps on the wings (chrome rings), the indicators, the full-width tail bar
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            for (float sx : new float[]{1, -1}) disc(p, vc, sx * 0.5f, 0.5f, 1.3f, 0.1f, 0xFFFFF6D8, GLOW);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
            for (float sx : new float[]{1, -1}) ring(p, vc, sx * 0.5f, 0.5f, 1.295f, 0.1f, 0.125f, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -0.66f, 0.44f, -1.485f, 0.66f, 0.54f, -1.47f, -1, s.hasDriver ? GLOW : light);
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.62f - 0.06f, 0.3f, 1.465f, sx * 0.62f + 0.06f, 0.36f, 1.49f, 0xFFFFA020, light); // (amber)
        });
        // ---- inside: two leather seats, the wheel on the left
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            for (float x : new float[]{-0.34f, 0.34f}) {
                Quads.box(p, vc, x - 0.22f, 0.2f, -0.5f, x + 0.22f, 0.3f, 0.02f, -1, light);
                Quads.box(p, vc, x - 0.22f, 0.3f, -0.58f, x + 0.22f, 0.84f, -0.48f, -1, light);
            }
            Quads.box(p, vc, -0.66f, 0.5f, 0.5f, 0.66f, 0.64f, 0.68f, -1, light); // the dash
        });
        pose.pushPose();
        pose.translate(0.34f, 0.62f, 0.38f);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(-66)));
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 80)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            float r = 0.13f, w = 0.025f;
            for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                Quads.beam(p, vc, (float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r, w, -1, light);
            }
        });
        pose.popPose();
        wheels(s, pose, c, light);
    }

    /** A glowing disc facing forward (a headlamp). */
    private static void disc(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float r, int color, int light) {
        for (int i = 0; i < 12; i++) {
            double a0 = i * Math.PI / 6, a1 = a0 + Math.PI / 6;
            Quads.quad(p, vc, new float[]{x, y, z}, new float[]{x + (float) Math.cos(a0) * r, y + (float) Math.sin(a0) * r, z},
                new float[]{x + (float) Math.cos(a1) * r, y + (float) Math.sin(a1) * r, z}, new float[]{x, y, z}, 0, 0, 1, 1, color, light);
        }
    }

    /** A flat ring facing forward (a lamp's bezel). */
    private static void ring(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float r0, float r1, int light) {
        for (int i = 0; i < 12; i++) {
            double a0 = i * Math.PI / 6, a1 = a0 + Math.PI / 6;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            Quads.quad(p, vc, new float[]{x + c0 * r0, y + s0 * r0, z}, new float[]{x + c0 * r1, y + s0 * r1, z}, new float[]{x + c1 * r1, y + s1 * r1, z}, new float[]{x + c1 * r0, y + s1 * r0, z}, 0, 0, 1, 1, -1, light);
        }
    }

    /** Deep-dish wheels: a polished lip, gold mesh centres, a black tyre stretched a little; wider at the back. */
    private static void wheels(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c, int light) {
        for (float z : new float[]{RZ, FZ})
            for (float x : new float[]{-0.84f, 0.84f}) {
                boolean rear = z < 0;
                float hw = rear ? 0.17f : 0.14f, wx = rear ? 0.86f : 0.8f;
                float side = x > 0 ? 1 : -1;
                pose.pushPose();
                pose.translate(side * wx, WR, z);
                if (!rear) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / WR));
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
                    for (int i = 0; i < 16; i++) {
                        double a0 = i * Math.PI / 8, a1 = a0 + Math.PI / 8;
                        float y0 = (float) Math.cos(a0) * WR, z0 = (float) Math.sin(a0) * WR, y1 = (float) Math.cos(a1) * WR, z1 = (float) Math.sin(a1) * WR;
                        Quads.quad(p, vc, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{hw, y1, z1}, new float[]{hw, y0, z0}, 0, 0, 1, 0.2f, -1, light);
                        float ri = WR * 0.74f;
                        for (float hx : new float[]{-hw, hw})
                            Quads.quad(p, vc, new float[]{hx, y0, z0}, new float[]{hx, y1, z1}, new float[]{hx, y1 * ri / WR, z1 * ri / WR}, new float[]{hx, y0 * ri / WR, z0 * ri / WR}, 0, 0, 0.3f, 0.3f, -1, light);
                    }
                });
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
                    // the polished lip, then the dish stepping in to the centre
                    float r0 = WR * 0.74f, r1 = WR * 0.62f, hx = side * (hw - 0.005f), hd = side * (hw - 0.07f);
                    for (int i = 0; i < 16; i++) {
                        double a0 = i * Math.PI / 8, a1 = a0 + Math.PI / 8;
                        float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                        Quads.quad(p, vc, new float[]{hx, c0 * r0, s0 * r0}, new float[]{hx, c1 * r0, s1 * r0}, new float[]{hx, c1 * r1, s1 * r1}, new float[]{hx, c0 * r1, s0 * r1}, 0, 0, 1, 1, -1, light);
                        Quads.quad(p, vc, new float[]{hx, c0 * r1, s0 * r1}, new float[]{hx, c1 * r1, s1 * r1}, new float[]{hd, c1 * r1, s1 * r1}, new float[]{hd, c0 * r1, s0 * r1}, 0, 0, 1, 1, -1, light);
                    }
                });
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
                    float r1 = WR * 0.62f, hd = side * (hw - 0.07f);
                    for (int i = 0; i < 10; i++) { // the mesh: crossed spokes
                        double a = i * Math.PI / 5;
                        Quads.beam(p, vc, hd, 0, 0, hd, (float) Math.cos(a) * r1, (float) Math.sin(a) * r1, 0.03f, -1, light);
                        Quads.beam(p, vc, hd, (float) Math.cos(a) * r1 * 0.5f, (float) Math.sin(a) * r1 * 0.5f, hd, (float) Math.cos(a + Math.PI / 5) * r1, (float) Math.sin(a + Math.PI / 5) * r1, 0.02f, -1, light);
                    }
                    Quads.box(p, vc, Math.min(hd, hd + side * 0.03f), -0.04f, -0.04f, Math.max(hd, hd + side * 0.03f), 0.04f, 0.04f, -1, light);
                });
                pose.popPose();
            }
    }
}
