package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * The GT race car: a mid-90s endurance GT, the short-tail kind. A low wedge with a long front overhang, round wheel
 * arches over wide slicks, a bubble cabin with the driver in the middle (and a passenger seat set back on the right),
 * the air scoop on the roof, a big intake behind each door, louvres over the engine, a carbon splitter and a wide
 * wing on two posts. Race number roundels on the doors and the nose. Its own paint (see {@link CarRenderer#paint}),
 * so it shines under shaders.
 * <p>
 * The car faces +z; +x is its left. About 3.1 long and 1.75 wide, the wheels 2.0 apart.
 */
public final class GtCar {
    static final Identifier CARBON = CarRenderer.car("carbon"), TIRE = CarRenderer.car("tire"), CHROME = CarRenderer.car("trim_chrome"),
        GLASS = CarRenderer.car("glass"), DARK = CarRenderer.vanilla("black_concrete"), WHITE = CarRenderer.car("paint_white"),
        SEAT = CarRenderer.vanilla("black_wool"), LIGHT = CarRenderer.vanilla("white_concrete"), TAIL = CarRenderer.vanilla("red_concrete"),
        CAGE = CarRenderer.vanilla("light_gray_concrete");
    static final float WX = 0.8f, WZ = 1.0f, WR = 0.28f, WHW = 0.15f;
    private static final int GLOW = 0xF000F0;

    /** Drawn: for tests (how many times the race car's body was drawn). */
    public static volatile long drawn;

    private GtCar() {
    }

    /**
     * The body's cross-sections, rear to front: z, then the bottom edge's height, the shoulder's, the top's, and the
     * half-widths at the bottom, the shoulder and the top. Where a wheel is, the bottom edge rises into an arch.
     */
    static final float[][] BODY = {
        {-1.56f, 0.26f, 0.58f, 0.64f, 0.78f, 0.8f, 0.7f},
        {-1.48f, 0.18f, 0.62f, 0.68f, 0.84f, 0.86f, 0.74f},
        {-1.33f, 0.24f, 0.64f, 0.69f, 0.86f, 0.88f, 0.76f},
        {-1.24f, 0.46f, 0.65f, 0.7f, 0.87f, 0.89f, 0.76f},
        {-1.12f, 0.57f, 0.66f, 0.7f, 0.88f, 0.89f, 0.76f},
        {-0.88f, 0.57f, 0.66f, 0.71f, 0.88f, 0.89f, 0.76f},
        {-0.76f, 0.46f, 0.66f, 0.71f, 0.87f, 0.88f, 0.75f},
        {-0.66f, 0.18f, 0.65f, 0.7f, 0.86f, 0.87f, 0.74f},
        {0.62f, 0.18f, 0.64f, 0.68f, 0.84f, 0.85f, 0.74f},
        {0.72f, 0.42f, 0.63f, 0.66f, 0.86f, 0.87f, 0.76f},
        {0.86f, 0.56f, 0.61f, 0.64f, 0.88f, 0.88f, 0.78f},
        {1.14f, 0.56f, 0.57f, 0.6f, 0.88f, 0.88f, 0.76f},
        {1.28f, 0.42f, 0.52f, 0.55f, 0.86f, 0.86f, 0.72f},
        {1.42f, 0.16f, 0.44f, 0.48f, 0.82f, 0.8f, 0.66f},
        {1.56f, 0.16f, 0.34f, 0.38f, 0.74f, 0.7f, 0.56f},
    };

    static void draw(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c) {
        drawn++;
        int light = s.lightCoords;
        Identifier paint = CarRenderer.paint(s);
        // ---- the body shell, the cabin's roof and pillars, the mirrors (all in the paint)
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            loft(p, vc, BODY, -1, light);
            cap(p, vc, BODY[0], -1, light);
            cap(p, vc, BODY[BODY.length - 1], -1, light);
            // the deck between the cabin and the tail: the engine cover sloping down from the roof
            Quads.quad(p, vc, new float[]{0.5f, 0.97f, -0.36f}, new float[]{0.7f, 0.71f, -0.98f}, new float[]{-0.7f, 0.71f, -0.98f}, new float[]{-0.5f, 0.97f, -0.36f}, 0, 0, 1, 1, -1, light);
            for (float sx : new float[]{1, -1}) // its flanks (the buttresses down either side of the rear window)
                Quads.quad(p, vc, new float[]{sx * 0.5f, 0.97f, -0.36f}, new float[]{sx * 0.7f, 0.71f, -0.98f}, new float[]{sx * 0.75f, 0.69f, -0.62f}, new float[]{sx * 0.62f, 0.72f, -0.3f}, 0, 0, 1, 1, -1, light);
            // the roof
            Quads.quad(p, vc, new float[]{-0.5f, 0.97f, -0.36f}, new float[]{-0.52f, 0.99f, 0.2f}, new float[]{0.52f, 0.99f, 0.2f}, new float[]{0.5f, 0.97f, -0.36f}, 0, 0, 1, 1, -1, light);
            // the A-pillars, from the roof down to the scuttle
            for (float sx : new float[]{1, -1}) Quads.beam(p, vc, sx * 0.53f, 0.98f, 0.2f, sx * 0.72f, 0.67f, 0.62f, 0.04f, -1, light);
            // the door tops (the cabin's sides below the windows)
            for (float sx : new float[]{1, -1})
                Quads.quad(p, vc, new float[]{sx * 0.75f, 0.7f, -0.62f}, new float[]{sx * 0.62f, 0.72f, -0.3f}, new float[]{sx * 0.72f, 0.67f, 0.62f}, new float[]{sx * 0.76f, 0.68f, 0.62f}, 0, 0, 1, 1, -1, light);
            // the roof scoop
            Quads.box(p, vc, -0.13f, 0.99f, -0.32f, 0.13f, 1.1f, 0.06f, -1, light);
            // mirrors on little stalks by the A-pillars
            for (float sx : new float[]{1, -1}) {
                Quads.beam(p, vc, sx * 0.74f, 0.7f, 0.5f, sx * 0.86f, 0.78f, 0.46f, 0.025f, -1, light);
                Quads.box(p, vc, sx > 0 ? 0.84f : -0.98f, 0.74f, 0.4f, sx > 0 ? 0.98f : -0.84f, 0.83f, 0.5f, -1, light);
            }
            // the wing's end plates
            for (float sx : new float[]{1, -1})
                Quads.box(p, vc, sx > 0 ? 0.82f : -0.85f, 0.72f, -1.62f, sx > 0 ? 0.85f : -0.82f, 1.02f, -1.28f, -1, light);
        });
        // ---- carbon: the splitter, the dive planes, the wing and its posts, the diffuser, the sills
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CARBON), (p, vc) -> {
            Quads.box(p, vc, -0.8f, 0.1f, 1.3f, 0.8f, 0.14f, 1.66f, -1, light);           // splitter
            for (float sx : new float[]{1, -1}) {
                Quads.quad(p, vc, new float[]{sx * 0.7f, 0.3f, 1.5f}, new float[]{sx * 0.86f, 0.3f, 1.42f}, new float[]{sx * 0.86f, 0.32f, 1.28f}, new float[]{sx * 0.7f, 0.33f, 1.38f}, 0, 0, 1, 1, -1, light); // dive planes
                Quads.box(p, vc, sx > 0 ? 0.84f : -0.89f, 0.14f, -0.62f, sx > 0 ? 0.89f : -0.84f, 0.22f, 0.6f, -1, light); // sill
            }
            // the wing: a curved element on two swan-neck posts, a gurney flap on the back edge
            Quads.quad(p, vc, new float[]{-0.82f, 0.94f, -1.3f}, new float[]{-0.82f, 0.98f, -1.42f}, new float[]{0.82f, 0.98f, -1.42f}, new float[]{0.82f, 0.94f, -1.3f}, 0, 0, 1, 1, -1, light);
            Quads.quad(p, vc, new float[]{-0.82f, 0.98f, -1.42f}, new float[]{-0.82f, 0.97f, -1.58f}, new float[]{0.82f, 0.97f, -1.58f}, new float[]{0.82f, 0.98f, -1.42f}, 0, 0, 1, 1, -1, light);
            Quads.box(p, vc, -0.82f, 0.97f, -1.6f, 0.82f, 1.02f, -1.58f, -1, light);
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.36f - 0.025f, 0.66f, -1.46f, sx * 0.36f + 0.025f, 0.97f, -1.36f, -1, light);
            // the diffuser: fins under the tail
            Quads.box(p, vc, -0.7f, 0.12f, -1.6f, 0.7f, 0.16f, -1.25f, -1, light);
            for (float x = -0.6f; x <= 0.61f; x += 0.2f) Quads.box(p, vc, x - 0.01f, 0.16f, -1.6f, x + 0.01f, 0.27f, -1.3f, -1, light);
        });
        // ---- the dark bits: the floor, the inside of the arches, the intakes, vents, louvres, door shut lines
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.7f, 0.14f, -1.45f, 0.7f, 0.2f, 1.4f, -1, light);        // the floor
            for (float z : new float[]{-WZ, WZ}) Quads.box(p, vc, -0.64f, 0.2f, z - 0.3f, 0.64f, 0.58f, z + 0.3f, -1, light); // the wheel wells
            // the nose: a wide central intake and two brake ducts
            Quads.box(p, vc, -0.3f, 0.18f, 1.5f, 0.3f, 0.3f, 1.575f, -1, light);
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.5f - 0.1f, 0.2f, 1.47f, sx * 0.5f + 0.1f, 0.28f, 1.55f, -1, light);
            // two vents on the bonnet, the louvres over the engine
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.3f - 0.14f, 0.595f, 0.96f, sx * 0.3f + 0.14f, 0.605f, 1.16f, -1, light);
            for (int i = 0; i < 6; i++) {
                float z = -0.5f - i * 0.075f, y = 0.97f - (0.26f * (i * 0.075f + 0.14f) / 0.62f);
                Quads.box(p, vc, -0.36f, y - 0.005f, z - 0.02f, 0.36f, y + 0.012f, z + 0.02f, -1, light);
            }
            // the big intakes behind the doors, and the door shut lines
            for (float sx : new float[]{1, -1}) {
                float x0 = sx > 0 ? 0.865f : -0.875f, x1 = sx > 0 ? 0.875f : -0.865f;
                Quads.box(p, vc, x0, 0.34f, -0.62f, x1, 0.6f, -0.34f, -1, light);
                Quads.box(p, vc, x0, 0.24f, -0.3f, x1, 0.64f, -0.28f, -1, light);
                Quads.box(p, vc, x0, 0.24f, 0.58f, x1, 0.64f, 0.6f, -1, light);
                Quads.box(p, vc, x0, 0.24f, -0.3f, x1, 0.26f, 0.6f, -1, light);
            }
            // the roof scoop's mouth
            Quads.box(p, vc, -0.1f, 1.0f, 0.06f, 0.1f, 1.08f, 0.065f, -1, light);
        });
        // ---- glass: the windscreen, the side windows, the little rear window
        c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-0.52f, 0.98f, 0.2f}, new float[]{-0.72f, 0.67f, 0.62f}, new float[]{0.72f, 0.67f, 0.62f}, new float[]{0.52f, 0.98f, 0.2f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
            for (float sx : new float[]{1, -1})
                Quads.quad(p, vc, new float[]{sx * 0.52f, 0.97f, -0.3f}, new float[]{sx * 0.62f, 0.72f, -0.3f}, new float[]{sx * 0.72f, 0.67f, 0.6f}, new float[]{sx * 0.53f, 0.98f, 0.18f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
            Quads.quad(p, vc, new float[]{-0.4f, 0.95f, -0.38f}, new float[]{-0.44f, 0.86f, -0.56f}, new float[]{0.44f, 0.86f, -0.56f}, new float[]{0.4f, 0.95f, -0.38f}, 0, 0, 1, 1, 0xFF9DB4CC, light);
        });
        // ---- lights: twin headlamps each side under their covers, round tail lamps
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            for (float sx : new float[]{1, -1})
                for (int k = 0; k < 2; k++) {
                    float x = sx * (0.5f + k * 0.13f);
                    Quads.box(p, vc, x - 0.055f, 0.46f - k * 0.02f, 1.36f - k * 0.04f, x + 0.055f, 0.5f - k * 0.02f, 1.4f - k * 0.04f, 0xFFFFF6D8, GLOW);
                }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            for (float sx : new float[]{1, -1})
                for (int k = 0; k < 2; k++) {
                    float x = sx * (0.46f + k * 0.18f);
                    Quads.box(p, vc, x - 0.07f, 0.48f, -1.575f, x + 0.07f, 0.56f, -1.555f, -1, s.hasDriver ? GLOW : light);
                }
            Quads.box(p, vc, -0.04f, 0.2f, 1.6f, 0.04f, 0.26f, 1.66f, -1, light); // the tow hook
        });
        // ---- chrome: the exhaust, the fuel filler, the bonnet pins
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.09f, 0.28f, -1.6f, 0.09f, 0.36f, -1.5f, -1, light);
            Quads.box(p, vc, 0.62f, 0.705f, 0.08f, 0.74f, 0.712f, 0.2f, -1, light);
            for (float sx : new float[]{1, -1}) Quads.box(p, vc, sx * 0.58f - 0.02f, 0.555f, 1.26f, sx * 0.58f + 0.02f, 0.565f, 1.3f, -1, light);
        });
        // ---- the race number: a white roundel on each door and on the nose, the number in black
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            for (float sx : new float[]{1, -1}) roundelSide(p, vc, sx * 0.872f, 0.45f, 0.16f, 0.15f, sx, -1, light);
            roundelTop(p, vc, 0, 0.6f, 0.86f, 0.12f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            for (float sx : new float[]{1, -1}) numberSide(p, vc, sx * (0.872f + 0.006f), 0.45f, 0.16f, 0.09f, sx, light);
            numberTop(p, vc, 0, 0.606f, 0.86f, 0.07f, light);
        });
        // ---- inside: the driver's bucket seat in the middle, the passenger's set back on the right, the roll cage
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            seat(p, vc, 0, 0.02f, light);
            seat(p, vc, -0.44f, -0.34f, light);
            Quads.box(p, vc, -0.6f, 0.56f, 0.5f, 0.6f, 0.68f, 0.64f, -1, light); // the dash
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CAGE), (p, vc) -> {
            for (float sx : new float[]{1, -1}) {
                Quads.beam(p, vc, sx * 0.48f, 0.2f, -0.3f, sx * 0.48f, 0.94f, -0.3f, 0.03f, -1, light);
                Quads.beam(p, vc, sx * 0.48f, 0.94f, -0.3f, sx * 0.5f, 0.95f, 0.18f, 0.03f, -1, light);
            }
            Quads.beam(p, vc, -0.48f, 0.94f, -0.3f, 0.48f, 0.94f, -0.3f, 0.03f, -1, light);
            Quads.beam(p, vc, -0.48f, 0.3f, -0.3f, 0.48f, 0.94f, -0.3f, 0.03f, -1, light); // the diagonal
        });
        // the steering wheel in front of the middle seat
        pose.pushPose();
        pose.translate(0, 0.66f, 0.34f);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(-68)));
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 80)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            float r = 0.12f, w = 0.025f;
            for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                Quads.beam(p, vc, (float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r, w, -1, light);
            }
            Quads.beam(p, vc, -r, 0, 0, r, 0, 0, w * 0.8f, -1, light);
        });
        pose.popPose();
        wheels(s, pose, c, light);
    }

    /** The shell: quads between each cross-section and the next, round the six points of the section. */
    static void loft(PoseStack.Pose p, VertexConsumer vc, float[][] st, int color, int light) {
        for (int i = 0; i + 1 < st.length; i++) {
            float[][] a = ring(st[i]), b = ring(st[i + 1]);
            for (int k = 0; k + 1 < a.length; k++) Quads.quad(p, vc, a[k], b[k], b[k + 1], a[k + 1], 0, 0, 1, 1, color, light);
        }
    }

    /** The same shell moved dx across (a sidepod beside the tub). */
    static void loft(PoseStack.Pose p, VertexConsumer vc, float[][] st, float dx, int color, int light) {
        for (int i = 0; i + 1 < st.length; i++) {
            float[][] a = shift(ring(st[i]), dx), b = shift(ring(st[i + 1]), dx);
            for (int k = 0; k + 1 < a.length; k++) Quads.quad(p, vc, a[k], b[k], b[k + 1], a[k + 1], 0, 0, 1, 1, color, light);
        }
        for (float[] end : new float[][]{st[0], st[st.length - 1]}) {
            float[][] r = shift(ring(end), dx);
            Quads.quad(p, vc, r[0], r[1], r[4], r[5], 0, 0, 1, 1, color, light);
            Quads.quad(p, vc, r[1], r[2], r[3], r[4], 0, 0, 1, 1, color, light);
        }
    }

    static float[][] shift(float[][] pts, float dx) {
        for (float[] q : pts) q[0] += dx;
        return pts;
    }

    /** An end of the shell, closed flat. */
    static void cap(PoseStack.Pose p, VertexConsumer vc, float[] st, int color, int light) {
        float[][] r = ring(st);
        Quads.quad(p, vc, r[0], r[1], r[4], r[5], 0, 0, 1, 1, color, light);
        Quads.quad(p, vc, r[1], r[2], r[3], r[4], 0, 0, 1, 1, color, light);
    }

    /** A cross-section's six points, from the left bottom over the top to the right bottom. */
    static float[][] ring(float[] s) {
        float z = s[0];
        return new float[][]{{s[4], s[1], z}, {s[5], s[2], z}, {s[6], s[3], z}, {-s[6], s[3], z}, {-s[5], s[2], z}, {-s[4], s[1], z}};
    }

    /** A bucket seat facing forward at (x, z): the shell, the cushion, the headrest. */
    private static void seat(PoseStack.Pose p, VertexConsumer vc, float x, float z, int light) {
        Quads.box(p, vc, x - 0.2f, 0.2f, z - 0.26f, x + 0.2f, 0.3f, z + 0.22f, -1, light);
        Quads.box(p, vc, x - 0.21f, 0.3f, z - 0.32f, x + 0.21f, 0.86f, z - 0.24f, -1, light);
        for (float sx : new float[]{-1, 1}) Quads.box(p, vc, x + sx * 0.2f - 0.02f, 0.28f, z - 0.3f, x + sx * 0.2f + 0.02f, 0.62f, z + 0.1f, -1, light);
    }

    /** A disc on the car's side (an octagon facing out along x). */
    private static void roundelSide(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float r, float sx, int color, int light) {
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4 + Math.PI / 8, a1 = a0 + Math.PI / 4;
            Quads.quad(p, vc, new float[]{x, y, z}, new float[]{x, y + (float) Math.sin(a0) * r, z + (float) Math.cos(a0) * r},
                new float[]{x, y + (float) Math.sin(a1) * r, z + (float) Math.cos(a1) * r}, new float[]{x, y, z}, 0, 0, 1, 1, color, light);
        }
    }

    /** A disc lying on the bonnet. */
    private static void roundelTop(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float r, int color, int light) {
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4 + Math.PI / 8, a1 = a0 + Math.PI / 4;
            Quads.quad(p, vc, new float[]{x, y, z}, new float[]{x + (float) Math.cos(a0) * r, y, z + (float) Math.sin(a0) * r},
                new float[]{x + (float) Math.cos(a1) * r, y, z + (float) Math.sin(a1) * r}, new float[]{x, y, z}, 0, 0, 1, 1, color, light);
        }
    }

    /** The race number: 7, in strokes, reading the right way from outside each side (h = its height). */
    private static void numberSide(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float h, float sx, int light) {
        // seen from the left (+x) the front of the car is on the viewer's right; from the right it's on their left
        float w = h * 0.6f, t = h * 0.16f, top = y + h / 2, l = z + sx * w / 2, r = z - sx * w / 2;
        float a = Math.min(l, r), b = Math.max(l, r);
        float x0 = Math.min(x, x + sx * 0.002f), x1 = Math.max(x, x + sx * 0.002f);
        Quads.box(p, vc, x0, top - t, a, x1, top, b, -1, light);                          // the top bar
        Quads.beam(p, vc, x, top - t / 2, r - sx * t / 2, x, y - h / 2, (l + r) / 2, t * 0.9f, -1, light); // the stroke down
    }

    private static void numberTop(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float h, int light) {
        // read from the front: the top of the number toward the nose... from the driver's seat it reads upright
        float w = h * 0.6f, t = h * 0.16f;
        Quads.box(p, vc, x - w / 2, y, z + h / 2 - t, x + w / 2, y + 0.002f, z + h / 2, -1, light);
        Quads.beam(p, vc, x - w / 2 + t / 2, y + 0.001f, z + h / 2 - t / 2, x, y + 0.001f, z - h / 2, t * 0.9f, -1, light);
    }

    /** Wide slicks on five-spoke rims, the fronts steering. */
    private static void wheels(CarRenderer.State s, PoseStack pose, SubmitNodeCollector c, int light) {
        for (float z : new float[]{-WZ, WZ})
            for (float x : new float[]{-WX, WX}) {
                pose.pushPose();
                pose.translate(x, WR, z);
                if (z > 0) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / WR));
                float side = x > 0 ? 1 : -1;
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
                    for (int i = 0; i < 16; i++) {
                        double a0 = i * Math.PI / 8, a1 = a0 + Math.PI / 8;
                        float y0 = (float) Math.cos(a0) * WR, z0 = (float) Math.sin(a0) * WR, y1 = (float) Math.cos(a1) * WR, z1 = (float) Math.sin(a1) * WR;
                        Quads.quad(p, vc, new float[]{-WHW, y0, z0}, new float[]{-WHW, y1, z1}, new float[]{WHW, y1, z1}, new float[]{WHW, y0, z0}, 0, 0, 1, 0.2f, -1, light);
                        // the sidewalls (a ring: the rim fills the middle)
                        float ri = WR * 0.66f;
                        for (float hx : new float[]{-WHW, WHW})
                            Quads.quad(p, vc, new float[]{hx, y0, z0}, new float[]{hx, y1, z1}, new float[]{hx, y1 * ri / WR, z1 * ri / WR}, new float[]{hx, y0 * ri / WR, z0 * ri / WR}, 0, 0, 0.3f, 0.3f, -1, light);
                    }
                });
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
                    float ri = WR * 0.66f, hx = side * (WHW - 0.01f);
                    for (int i = 0; i < 16; i++) { // the rim's barrel
                        double a0 = i * Math.PI / 8, a1 = a0 + Math.PI / 8;
                        Quads.quad(p, vc, new float[]{hx, (float) Math.cos(a0) * ri, (float) Math.sin(a0) * ri}, new float[]{hx, (float) Math.cos(a1) * ri, (float) Math.sin(a1) * ri},
                            new float[]{-hx * 0.2f, (float) Math.cos(a1) * ri, (float) Math.sin(a1) * ri}, new float[]{-hx * 0.2f, (float) Math.cos(a0) * ri, (float) Math.sin(a0) * ri}, 0, 0, 1, 1, 0xFF9A9EA6, light);
                    }
                    for (int i = 0; i < 5; i++) { // five spokes out from the centre lock
                        double a = i * Math.PI * 2 / 5;
                        Quads.beam(p, vc, hx, 0, 0, hx, (float) Math.cos(a) * ri, (float) Math.sin(a) * ri, 0.05f, -1, light);
                    }
                });
                c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> { // the centre-lock nut
                    float hx = side * (WHW + 0.005f);
                    Quads.box(p, vc, Math.min(hx, hx - side * 0.03f), -0.035f, -0.035f, Math.max(hx, hx - side * 0.03f), 0.035f, 0.035f, -1, light);
                });
                pose.popPose();
            }
    }
}
