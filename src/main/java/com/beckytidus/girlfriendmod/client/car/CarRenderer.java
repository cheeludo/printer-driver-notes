package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

/**
 * The little convertible, drawn from boxes: a rounded body in its paint colour, chrome bumpers, a windshield,
 * two white seats, a steering wheel that turns with you, front wheels that steer and all four wheels rolling.
 * The car faces +z in its own space.
 */
@Environment(EnvType.CLIENT)
public class CarRenderer extends EntityRenderer<CarEntity, CarRenderer.State> {
    /** One of the mod's car textures (paint, chrome, glass, rubber, carbon: each with a LabPBR map for shaders). */
    static Identifier car(String n) {
        return Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/car/" + n + ".png");
    }

    /** The car's paint: its colour in gloss, or the gold or chrome finish. */
    static Identifier paint(State s) {
        return car(s.finish == CarEntity.GOLD ? "paint_gold" : s.finish == CarEntity.CHROME ? "paint_chrome" : "paint_" + s.color.getSerializedName());
    }

    static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier TIRE = car("tire"), CHROME = car("trim_chrome"), SEAT = vanilla("white_wool"), DARK = vanilla("gray_concrete"),
        GLASS = vanilla("glass"), LIGHT = vanilla("white_concrete"), TAIL = vanilla("red_concrete"), HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png");
    private static final int GLOW = 0xF000F0;

    public static class State extends EntityRenderState {
        float yaw, spin, steer;
        DyeColor color = DyeColor.PINK;
        boolean hasDriver;
        int kind, glow = -1, finish;
        /** The car hauler: whether its ramps are down (parked, nobody at the wheel) and how many cars it carries. */
        boolean rampsDown;
        int loaded;
        float age;
        boolean police;
        /** The limo: you're in it (draw the cabin around you), her seat, the sunroof, a hired driver at the wheel. */
        boolean cabin, sunroof, driver;
    }

    public CarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.1f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CarEntity car, State state, float pt) {
        super.extractRenderState(car, state, pt);
        state.yaw = Mth.rotLerp(pt, car.yRotO, car.getYRot());
        state.spin = Mth.lerp(pt, car.wheelSpinO, car.wheelSpin);
        state.steer = Mth.lerp(pt, car.steerO, car.steer);
        state.color = car.getColor();
        state.finish = car.getFinish();
        state.rampsDown = car.getControllingPassenger() == null;
        state.loaded = car.carsAboard();
        state.hasDriver = car.getControllingPassenger() != null;
        state.kind = car.kind;
        state.glow = car.getUnderglow();
        state.age = car.tickCount + pt;
        state.police = car.isPolice();
        if (car.isLimo()) {
            state.cabin = com.beckytidus.girlfriendmod.client.ride.CabinRenderer.riding(car);
            state.sunroof = car.sunroofOpen();
            state.driver = car.isRental();
        }
    }

    /** How many cars have actually been drawn (the tests read this to know a car is really on screen). */
    public static volatile long drawn;

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        drawn++;
        if (s.kind == CarEntity.LIMO) {
            if (s.cabin) {
                // you're in the back: the whole cabin around you (the walls between an outside camera and you left out)
                var cab = com.beckytidus.girlfriendmod.ride.Cabin.limo();
                int hidden = com.beckytidus.girlfriendmod.client.ride.CabinRenderer.hidden(cab, camera.pos, s.x, s.y, s.z, s.yaw);
                pose.pushPose();
                pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
                com.beckytidus.girlfriendmod.client.ride.CabinRenderer.draw(cab, pose, c, s.lightCoords, s.age, hidden, s.sunroof);
                wheels(s, pose, c, s.lightCoords, 0.86f, 2.7f, 0.3f);
                pose.popPose();
            } else limo(s, pose, c);
            super.submit(s, pose, c, camera);
            return;
        }
        if (s.glow >= 0) underglow(s, pose, c);
        if (s.kind == 3) muscle(s, pose, c);
        else if (s.kind == 1) sports(s, pose, c);
        else if (s.kind == 2) van(s, pose, c);
        else if (s.kind == 4 || s.kind == CarEntity.HAULER) semi(s, pose, c);
        else if (s.kind == 5) tractor(s, pose, c);
        else if (s.kind == CarEntity.FORMULA) {
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
            FormulaCar.draw(s, pose, c);
            pose.popPose();
        } else if (s.kind == CarEntity.WIDEBODY) {
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
            WidebodyCar.draw(s, pose, c);
            pose.popPose();
        } else if (s.kind == CarEntity.GT) {
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
            GtCar.draw(s, pose, c);
            pose.popPose();
        }
        else convertible(s, pose, c);
        if (s.police) police(s, pose, c);
        super.submit(s, pose, c, camera);
    }

    private void convertible(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        // ---- body: a low tub with a rounded nose and tail
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.82f, 0.22f, -1.38f, 0.82f, 0.52f, 1.38f, -1, light);         // the floor pan / lower body
            Quads.box(p, vc, -0.8f, 0.52f, 0.45f, 0.8f, 0.78f, 1.32f, -1, light);           // hood
            Quads.box(p, vc, -0.72f, 0.52f, 1.32f, 0.72f, 0.72f, 1.44f, -1, light);         // nose
            Quads.box(p, vc, -0.8f, 0.52f, -1.32f, 0.8f, 0.76f, -0.62f, -1, light);         // trunk
            Quads.box(p, vc, -0.72f, 0.52f, -1.44f, 0.72f, 0.7f, -1.32f, -1, light);        // tail
            Quads.box(p, vc, -0.82f, 0.52f, -0.62f, -0.7f, 0.82f, 0.45f, -1, light);        // left door
            Quads.box(p, vc, 0.7f, 0.52f, -0.62f, 0.82f, 0.82f, 0.45f, -1, light);          // right door
            // fenders over the wheels
            for (float z : new float[]{-0.95f, 0.95f})
                for (float x : new float[]{-0.86f, 0.86f}) Quads.box(p, vc, x - 0.06f, 0.5f, z - 0.3f, x + 0.06f, 0.56f, z + 0.3f, -1, light);
        });
        // ---- chrome: bumpers, door handles, the windshield frame
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.78f, 0.3f, 1.42f, 0.78f, 0.4f, 1.5f, -1, light);
            Quads.box(p, vc, -0.78f, 0.3f, -1.5f, 0.78f, 0.4f, -1.42f, -1, light);
            Quads.box(p, vc, -0.84f, 0.7f, 0.05f, -0.82f, 0.73f, 0.2f, -1, light);
            Quads.box(p, vc, 0.82f, 0.7f, 0.05f, 0.84f, 0.73f, 0.2f, -1, light);
            Quads.beam(p, vc, -0.76f, 0.78f, 0.45f, -0.7f, 1.18f, 0.32f, 0.04f, -1, light);
            Quads.beam(p, vc, 0.76f, 0.78f, 0.45f, 0.7f, 1.18f, 0.32f, 0.04f, -1, light);
            Quads.beam(p, vc, -0.7f, 1.18f, 0.32f, 0.7f, 1.18f, 0.32f, 0.04f, -1, light);
        });
        // ---- windshield
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) ->
            Quads.quad(p, vc, new float[]{-0.72f, 1.17f, 0.33f}, new float[]{-0.74f, 0.79f, 0.45f}, new float[]{0.74f, 0.79f, 0.45f}, new float[]{0.72f, 1.17f, 0.33f}, 0, 0, 1, 1, -1, light));
        // ---- the cabin: dashboard, seats (driver on the left = +x), the steering wheel
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.7f, 0.52f, 0.3f, 0.7f, 0.8f, 0.45f, -1, light);             // dash
            Quads.box(p, vc, -0.7f, 0.22f, -0.62f, 0.7f, 0.3f, 0.45f, -1, light);           // floor
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            for (float x : new float[]{-0.36f, 0.36f}) {
                Quads.box(p, vc, x - 0.25f, 0.3f, -0.45f, x + 0.25f, 0.42f, 0.12f, -1, light);   // cushion
                Quads.box(p, vc, x - 0.25f, 0.42f, -0.6f, x + 0.25f, 1.0f, -0.46f, -1, light);   // back
                Quads.box(p, vc, x - 0.13f, 1.0f, -0.6f, x + 0.13f, 1.12f, -0.5f, -1, light);    // headrest
            }
        });
        pose.pushPose();
        pose.translate(0.36f, 0.86f, 0.3f);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(-62)));
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 80)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            float r = 0.13f, w = 0.025f;
            for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                Quads.beam(p, vc, (float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r, w, -1, light);
            }
            Quads.beam(p, vc, -r, 0, 0, r, 0, 0, w * 0.8f, -1, light);
            Quads.beam(p, vc, 0, 0, 0, 0, -0.18f, 0, 0.03f, -1, light); // the column
        });
        pose.popPose();
        // ---- lights (headlights glow) and a little heart on the hood
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.62f, 0.56f, 1.43f, -0.42f, 0.66f, 1.46f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.42f, 0.56f, 1.43f, 0.62f, 0.66f, 1.46f, 0xFFFFF6D8, GLOW);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -0.64f, 0.56f, -1.46f, -0.44f, 0.64f, -1.43f, -1, s.hasDriver ? GLOW : light);
            Quads.box(p, vc, 0.44f, 0.56f, -1.46f, 0.64f, 0.64f, -1.43f, -1, s.hasDriver ? GLOW : light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) ->
            Quads.quad(p, vc, new float[]{-0.15f, 0.785f, 1.1f}, new float[]{-0.15f, 0.785f, 0.8f}, new float[]{0.15f, 0.785f, 0.8f}, new float[]{0.15f, 0.785f, 1.1f}, 0, 0, 1, 1, -1, light));
        wheels(s, pose, c, light, 0.8f, 0.95f, 0.24f);
        pose.popPose();
    }

    /** Police: a black band down the sides and a light bar on the roof, flashing red and blue. */
    private static void police(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        float roof = s.kind == 1 ? 1.0f : s.kind == 3 ? 1.14f : s.kind == 2 ? 2.3f : 1.2f, rz = s.kind == 1 ? -0.15f : s.kind == 3 ? -0.2f : s.kind == 2 ? 0.6f : 0.32f;
        float hw = s.kind == 2 ? 0.96f : s.kind == 3 ? 0.91f : 0.85f, hl = s.kind == 3 ? 1.6f : s.kind == 2 ? 1.9f : 1.3f;
        boolean flip = ((int) (s.age / 4)) % 2 == 0;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            Quads.box(p, vc, -hw - 0.005f, 0.22f, -hl, -hw + 0.01f, 0.4f, hl, -1, light);
            Quads.box(p, vc, hw - 0.01f, 0.22f, -hl, hw + 0.005f, 0.4f, hl, -1, light);
            Quads.box(p, vc, -0.5f, roof, rz - 0.09f, 0.5f, roof + 0.05f, rz + 0.09f, -1, light); // the bar's base
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.46f, roof + 0.05f, rz - 0.07f, -0.04f, roof + 0.15f, rz + 0.07f, flip ? 0xFFFF2A2A : 0xFF5A1010, flip ? GLOW : light);
            Quads.box(p, vc, 0.04f, roof + 0.05f, rz - 0.07f, 0.46f, roof + 0.15f, rz + 0.07f, flip ? 0xFF10184A : 0xFF2A5CFF, flip ? light : GLOW);
        });
        pose.popPose();
    }

    /** Neon underglow: a bright strip under the body and a soft pool of colour on the road, gently pulsing. */
    private static void underglow(State s, PoseStack pose, SubmitNodeCollector c) {
        int rgb = DyeColor.byId(s.glow).getTextureDiffuseColor() & 0xFFFFFF;
        float pulse = 0.75f + 0.25f * (float) Math.sin(s.age * 0.15f);
        int strip = (0xE0 << 24) | rgb, pool = ((int) (0x70 * pulse) << 24) | rgb, halo = ((int) (0x34 * pulse) << 24) | rgb;
        float hw = s.kind == 2 ? 0.95f : 0.85f, hl = s.kind == 2 ? 1.9f : 1.45f;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -hw + 0.05f, 0.14f, -hl + 0.1f, hw - 0.05f, 0.18f, hl - 0.1f, strip, GLOW);
            Quads.box(p, vc, -hw - 0.25f, 0.015f, -hl - 0.3f, hw + 0.25f, 0.02f, hl + 0.3f, pool, GLOW);
            Quads.box(p, vc, -hw - 0.7f, 0.01f, -hl - 0.75f, hw + 0.7f, 0.012f, hl + 0.75f, halo, GLOW);
        });
        pose.popPose();
    }

    /** Four wheels: the front ones steer, all of them roll. */
    private static void wheels(State s, PoseStack pose, SubmitNodeCollector c, int light, float wx, float wz, float r) {
        for (float z : new float[]{-wz, wz}) {
            for (float x : new float[]{-wx, wx}) {
                pose.pushPose();
                pose.translate(x, r, z);
                if (z > 0) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / r));
                pose.scale(r / 0.24f, r / 0.24f, 1);
                wheel(pose, c, light);
                pose.popPose();
            }
        }
    }

    /** The steering wheel in front of the driver (left seat). */
    private static void steeringWheel(State s, PoseStack pose, SubmitNodeCollector c, int light, float x, float y, float z, float tilt) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(tilt)));
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 80)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            float r = 0.13f, w = 0.025f;
            for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                Quads.beam(p, vc, (float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r, w, -1, light);
            }
            Quads.beam(p, vc, -r, 0, 0, r, 0, 0, w * 0.8f, -1, light);
        });
        pose.popPose();
    }

    private static void seats(SubmitNodeCollector c, PoseStack pose, int light, float y, float z, float side, Identifier tex) {
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(tex), (p, vc) -> {
            for (float x : new float[]{-side, side}) {
                Quads.box(p, vc, x - 0.24f, y - 0.12f, z - 0.3f, x + 0.24f, y, z + 0.28f, -1, light);
                Quads.box(p, vc, x - 0.24f, y, z - 0.44f, x + 0.24f, y + 0.6f, z - 0.3f, -1, light);
            }
        });
    }

    /**
     * The muscle car: a big early-seventies American coupe of no particular make. Long flat hood with a scoop, a full-width
     * black grille with chrome trim (hidden headlights behind it), a fastback roof with tinted glass, a long rear deck,
     * a full-width red taillight bar, fat rear tyres and chrome bumpers. Black unless you dye it.
     */
    private void muscle(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.9f, 0.2f, -1.75f, 0.9f, 0.56f, 1.85f, -1, light);            // the long body
            Quads.box(p, vc, -0.88f, 0.56f, 0.25f, 0.88f, 0.66f, 1.8f, -1, light);           // the long flat hood
            Quads.box(p, vc, -0.88f, 0.56f, -1.72f, 0.88f, 0.7f, -0.95f, -1, light);         // the rear deck
            Quads.box(p, vc, -0.78f, 1.08f, -0.55f, 0.78f, 1.14f, 0.15f, -1, light);         // roof
            Quads.box(p, vc, -0.88f, 0.56f, -0.95f, -0.78f, 0.95f, 0.25f, -1, light);        // sides of the cabin
            Quads.box(p, vc, 0.78f, 0.56f, -0.95f, 0.88f, 0.95f, 0.25f, -1, light);
            Quads.box(p, vc, -0.22f, 0.66f, 0.7f, 0.22f, 0.8f, 1.35f, -1, light);            // hood scoop
            // the fastback: the roof sloping down to the deck
            for (int k = 0; k < 4; k++) {
                float z0 = -0.55f - k * 0.1f, y1 = 1.14f - k * 0.11f;
                Quads.box(p, vc, -0.78f, 0.7f, z0 - 0.1f, -0.7f, y1, z0, -1, light);
                Quads.box(p, vc, 0.7f, 0.7f, z0 - 0.1f, 0.78f, y1, z0, -1, light);
            }
            // flared rear fenders over the fat tyres
            for (float x : new float[]{-0.94f, 0.94f}) Quads.box(p, vc, x - 0.04f, 0.4f, -1.45f, x + 0.04f, 0.6f, -0.65f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            Quads.box(p, vc, -0.86f, 0.3f, 1.84f, 0.86f, 0.56f, 1.88f, -1, light);           // the full-width black grille
            Quads.box(p, vc, -0.76f, 0.6f, -1.73f, 0.76f, 0.68f, -1.72f, -1, light);         // between the tail lights
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.92f, 0.24f, 1.86f, 0.92f, 0.32f, 1.96f, -1, light);          // front bumper
            Quads.box(p, vc, -0.92f, 0.24f, -1.86f, 0.92f, 0.34f, -1.76f, -1, light);        // rear bumper
            Quads.box(p, vc, -0.86f, 0.56f, 1.85f, 0.86f, 0.58f, 1.9f, -1, light);           // grille trim, top
            Quads.box(p, vc, -0.86f, 0.28f, 1.85f, 0.86f, 0.3f, 1.9f, -1, light);            // and bottom
            Quads.box(p, vc, -0.02f, 0.3f, 1.86f, 0.02f, 0.56f, 1.9f, -1, light);            // the split in the middle
            Quads.beam(p, vc, -0.76f, 0.66f, 0.25f, -0.74f, 1.08f, 0.15f, 0.03f, -1, light); // windshield pillars
            Quads.beam(p, vc, 0.76f, 0.66f, 0.25f, 0.74f, 1.08f, 0.15f, 0.03f, -1, light);
            Quads.box(p, vc, -0.2f, 0.8f, 1.34f, 0.2f, 0.82f, 1.36f, -1, light);             // scoop lip
            Quads.box(p, vc, -0.82f, 0.62f, 1.6f, -0.72f, 0.66f, 1.7f, -1, light);           // a gas cap / badge
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-0.74f, 1.08f, 0.15f}, new float[]{-0.76f, 0.66f, 0.25f}, new float[]{0.76f, 0.66f, 0.25f}, new float[]{0.74f, 1.08f, 0.15f}, 0, 0, 1, 1, 0xFF7A8A9A, light);
            Quads.quad(p, vc, new float[]{0.74f, 1.1f, -0.55f}, new float[]{0.74f, 0.72f, -0.95f}, new float[]{-0.74f, 0.72f, -0.95f}, new float[]{-0.74f, 1.1f, -0.55f}, 0, 0, 1, 1, 0xFF7A8A9A, light);
            for (float x : new float[]{-0.885f, 0.885f})
                Quads.quad(p, vc, new float[]{x, 1.05f, 0.1f}, new float[]{x, 0.7f, 0.2f}, new float[]{x, 0.7f, -0.8f}, new float[]{x, 1.0f, -0.55f}, 0, 0, 1, 1, 0xFF7A8A9A, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) ->
            Quads.box(p, vc, -0.84f, 0.48f, -1.77f, 0.84f, 0.58f, -1.74f, -1, s.hasDriver ? GLOW : light));      // the full-width taillight bar
        seats(c, pose, light, 0.52f, -0.25f, 0.34f, TIRE);
        steeringWheel(s, pose, c, light, 0.34f, 0.85f, 0.15f, -55);
        // fat tyres at the back, normal ones up front
        for (float z : new float[]{-1.05f, 1.15f}) {
            for (float x : new float[]{-0.84f, 0.84f}) {
                float r = z < 0 ? 0.32f : 0.28f;
                pose.pushPose();
                pose.translate(x, r, z);
                if (z > 0) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / r));
                pose.scale(r / 0.24f * (z < 0 ? 1.25f : 1f), r / 0.24f, 1);
                wheel(pose, c, light);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    /** The sports car: long and low, a fastback roof with tinted glass, racing stripes, a spoiler, big chrome rims. */
    private void sports(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.84f, 0.16f, -1.45f, 0.84f, 0.48f, 1.45f, -1, light);           // body
            Quads.box(p, vc, -0.8f, 0.48f, 0.55f, 0.8f, 0.58f, 1.4f, -1, light);             // long low hood
            Quads.box(p, vc, -0.8f, 0.48f, -1.42f, 0.8f, 0.62f, -0.75f, -1, light);          // rear deck
            Quads.box(p, vc, -0.72f, 0.95f, -0.45f, 0.72f, 1.0f, 0.15f, -1, light);          // roof
            Quads.box(p, vc, -0.86f, 0.9f, -1.5f, 0.86f, 0.96f, -1.3f, -1, light);           // spoiler wing
            Quads.box(p, vc, -0.6f, 0.62f, -1.42f, -0.54f, 0.9f, -1.36f, -1, light);        // spoiler posts
            Quads.box(p, vc, 0.54f, 0.62f, -1.42f, 0.6f, 0.9f, -1.36f, -1, light);
            Quads.box(p, vc, -0.84f, 0.4f, 1.42f, 0.84f, 0.5f, 1.52f, -1, light);            // nose
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            // racing stripes over the hood, roof and deck
            for (float x : new float[]{-0.18f, 0.08f}) {
                Quads.box(p, vc, x, 0.581f, 0.55f, x + 0.1f, 0.585f, 1.4f, 0xFFFFFFFF, light);
                Quads.box(p, vc, x, 1.001f, -0.45f, x + 0.1f, 1.005f, 0.15f, 0xFFFFFFFF, light);
                Quads.box(p, vc, x, 0.621f, -1.42f, x + 0.1f, 0.625f, -0.75f, 0xFFFFFFFF, light);
            }
            Quads.box(p, vc, -0.7f, 0.42f, 1.5f, -0.4f, 0.48f, 1.53f, 0xFFFFF6D8, GLOW);   // slim headlights
            Quads.box(p, vc, 0.4f, 0.42f, 1.5f, 0.7f, 0.48f, 1.53f, 0xFFFFF6D8, GLOW);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> Quads.box(p, vc, -0.78f, 0.5f, -1.48f, 0.78f, 0.56f, -1.45f, -1, s.hasDriver ? GLOW : light));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-0.72f, 0.95f, 0.15f}, new float[]{-0.78f, 0.58f, 0.55f}, new float[]{0.78f, 0.58f, 0.55f}, new float[]{0.72f, 0.95f, 0.15f}, 0, 0, 1, 1, 0xFFB8C8E0, light);
            Quads.quad(p, vc, new float[]{-0.72f, 0.95f, -0.45f}, new float[]{-0.78f, 0.62f, -0.75f}, new float[]{0.78f, 0.62f, -0.75f}, new float[]{0.72f, 0.95f, -0.45f}, 0, 0, 1, 1, 0xFFB8C8E0, light);
            for (float x : new float[]{-0.8f, 0.8f})
                Quads.quad(p, vc, new float[]{x, 0.95f, -0.45f}, new float[]{x, 0.58f, -0.7f}, new float[]{x, 0.58f, 0.55f}, new float[]{x, 0.95f, 0.15f}, 0, 0, 1, 1, 0xFFB8C8E0, light);
        });
        seats(c, pose, light, 0.3f, -0.15f, 0.34f, vanilla("black_wool"));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> Quads.box(p, vc, -0.72f, 0.4f, 0.32f, 0.72f, 0.62f, 0.5f, -1, light));
        steeringWheel(s, pose, c, light, 0.34f, 0.6f, 0.26f, -70);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> Quads.box(p, vc, -0.3f, 0.18f, -1.52f, -0.18f, 0.26f, -1.45f, -1, light)); // exhaust
        wheels(s, pose, c, light, 0.82f, 1.0f, 0.26f);
        pose.popPose();
    }

    /** The van: a tall box with a big windshield, two front seats and a cargo hold behind them, rear doors with a heart. */
    private void van(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.92f, 0.28f, -1.6f, 0.92f, 2.0f, 0.0f, -1, light);            // the cargo box
            Quads.box(p, vc, -0.92f, 1.9f, 0.0f, 0.92f, 2.0f, 0.85f, -1, light);             // the cab roof
            for (float x : new float[]{-0.92f, 0.84f}) {
                Quads.box(p, vc, x, 0.28f, 0.0f, x + 0.08f, 1.1f, 0.85f, -1, light);          // cab doors (below the windows)
                Quads.box(p, vc, x, 1.75f, 0.0f, x + 0.08f, 1.9f, 0.85f, -1, light);
                Quads.box(p, vc, x, 1.1f, 0.0f, x + 0.08f, 1.75f, 0.2f, -1, light);
            }
            Quads.box(p, vc, -0.84f, 0.28f, 0.0f, 0.84f, 0.36f, 0.85f, -1, light);           // the cab floor
            Quads.box(p, vc, -0.9f, 0.28f, 0.85f, 0.9f, 0.95f, 1.6f, -1, light);             // the nose
            Quads.box(p, vc, -0.92f, 1.9f, 0.85f, 0.92f, 2.0f, 1.05f, -1, light);            // the windshield's top edge
            for (float x : new float[]{-0.92f, 0.82f}) Quads.box(p, vc, x, 0.95f, 0.85f, x + 0.1f, 1.95f, 1.05f, -1, light); // pillars
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-0.82f, 1.9f, 1.04f}, new float[]{-0.82f, 0.96f, 1.5f}, new float[]{0.82f, 0.96f, 1.5f}, new float[]{0.82f, 1.9f, 1.04f}, 0, 0, 1, 1, 0xFFC8D8E8, light);
            for (float x : new float[]{-0.921f, 0.921f})
                Quads.quad(p, vc, new float[]{x, 1.75f, 0.2f}, new float[]{x, 1.1f, 0.2f}, new float[]{x, 1.1f, 0.84f}, new float[]{x, 1.75f, 0.84f}, 0, 0, 1, 1, 0xFFC8D8E8, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.88f, 0.3f, 1.6f, 0.88f, 0.42f, 1.7f, -1, light);
            Quads.box(p, vc, -0.88f, 0.3f, -1.7f, 0.88f, 0.42f, -1.6f, -1, light);
            Quads.box(p, vc, -0.01f, 0.5f, -1.62f, 0.01f, 1.9f, -1.6f, -1, light);            // the rear doors' seam
            Quads.box(p, vc, -0.14f, 1.05f, -1.63f, -0.06f, 1.1f, -1.6f, -1, light);          // handles
            Quads.box(p, vc, 0.06f, 1.05f, -1.63f, 0.14f, 1.1f, -1.6f, -1, light);
            Quads.box(p, vc, -0.93f, 1.15f, -0.3f, -0.92f, 1.2f, -0.1f, -1, light);          // a sliding door's handle
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.8f, 0.62f, 1.6f, -0.5f, 0.8f, 1.63f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.5f, 0.62f, 1.6f, 0.8f, 0.8f, 1.63f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, -0.92f, 1.45f, -1.4f, 0.92f, 1.52f, -0.4f, 0xFFFFFFFF, light);   // a white side stripe
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -0.9f, 0.8f, -1.63f, -0.72f, 1.2f, -1.6f, -1, s.hasDriver ? GLOW : light);
            Quads.box(p, vc, 0.72f, 0.8f, -1.63f, 0.9f, 1.2f, -1.6f, -1, s.hasDriver ? GLOW : light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) ->
            Quads.quad(p, vc, new float[]{0.3f, 1.65f, -1.605f}, new float[]{0.3f, 1.35f, -1.605f}, new float[]{-0.3f, 1.35f, -1.605f}, new float[]{-0.3f, 1.65f, -1.605f}, 0, 0, 1, 1, -1, light));
        seats(c, pose, light, 0.62f, 0.45f, 0.42f, SEAT);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> Quads.box(p, vc, -0.84f, 0.85f, 0.85f, 0.84f, 1.05f, 1.15f, -1, light));
        steeringWheel(s, pose, c, light, 0.42f, 1.08f, 0.8f, -50);
        wheels(s, pose, c, light, 0.84f, 1.15f, 0.3f);
        pose.popPose();
    }

    /** One wheel on each side at (±x, z): radius r, width w (the default tire is 0.2 wide), front ones steer. */
    private static void axle(State s, PoseStack pose, SubmitNodeCollector c, int light, float x, float z, float r, float w, boolean steers) {
        for (float sx : new float[]{-x, x}) {
            pose.pushPose();
            pose.translate(sx, r, z);
            if (steers) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
            pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin * 0.24f / r));
            pose.scale(w / 0.2f, r / 0.24f, r / 0.24f);
            wheel(pose, c, light);
            pose.popPose();
        }
    }

    /**
     * The semi: a long-nose cab in its paint colour (chrome grille, twin stacks, fuel tanks, a sleeper) pulling a white
     * box trailer with a stripe down each side. Eighteen wheels. The cab is at the front (+z), the trailer behind.
     */
    private void semi(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.95f, 0.55f, 0.6f, 0.95f, 0.95f, 5.2f, -1, light);           // the cab's frame rails
            if (s.kind == 4) Quads.box(p, vc, -1.0f, 0.95f, -7.4f, 1.0f, 1.35f, 2.4f, -1, light); // the trailer's chassis
            Quads.box(p, vc, -0.5f, 0.95f, 1.2f, 0.5f, 1.05f, 2.3f, -1, light);             // the fifth wheel
            Quads.box(p, vc, -1.05f, 0.85f, 4.4f, 1.05f, 2.1f, 4.42f, -1, light);           // the firewall seen through the glass
            Quads.box(p, vc, -1.1f, 0.6f, -7.5f, 1.1f, 0.75f, -7.4f, -1, light);           // the rear bumper
        });
        if (s.kind == CarEntity.HAULER) Hauler.trailer(s, pose, c);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -1.15f, 0.95f, 2.7f, 1.15f, 3.05f, 4.4f, -1, light);           // the cab
            Quads.box(p, vc, -1.1f, 3.05f, 2.7f, 1.1f, 3.55f, 3.8f, -1, light);             // the sleeper's roof fairing
            Quads.box(p, vc, -0.95f, 0.95f, 4.4f, 0.95f, 2.0f, 5.55f, -1, light);           // the long hood
            Quads.box(p, vc, -1.15f, 0.95f, 4.4f, -0.95f, 1.35f, 5.3f, -1, light);          // fenders over the front wheels
            Quads.box(p, vc, 0.95f, 0.95f, 4.4f, 1.15f, 1.35f, 5.3f, -1, light);
        });
        if (s.kind == 4) {
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(vanilla("white_concrete")), (p, vc) -> {
                Quads.box(p, vc, -1.25f, 1.35f, -7.35f, 1.25f, 4.05f, 2.3f, -1, light);     // the box trailer
            });
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
                Quads.box(p, vc, -1.27f, 2.4f, -7.0f, 1.27f, 2.75f, 1.9f, -1, light);       // its stripe
            });
        }
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.8f, 1.0f, 5.55f, 0.8f, 1.95f, 5.62f, -1, light);            // the grille
            Quads.box(p, vc, -1.15f, 0.6f, 5.5f, 1.15f, 0.95f, 5.75f, -1, light);           // the bumper
            for (float x : new float[]{-1.22f, 1.22f}) {
                Quads.box(p, vc, x - 0.08f, 1.0f, 2.45f, x + 0.08f, 4.1f, 2.61f, -1, light); // the stacks
                Quads.box(p, vc, x - 0.2f, 0.6f, 1.0f, x + 0.2f, 1.1f, 2.3f, -1, light);    // the fuel tanks
                Quads.box(p, vc, x - 0.03f, 2.2f, 4.42f, x + 0.03f, 2.9f, 4.5f, -1, light);  // the mirror arms
            }
            Quads.box(p, vc, -1.3f, 2.4f, 4.3f, -1.22f, 2.9f, 4.45f, -1, light);           // the mirrors
            Quads.box(p, vc, 1.22f, 2.4f, 4.3f, 1.3f, 2.9f, 4.45f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) -> {
            Quads.quad(p, vc, new float[]{-1.05f, 2.95f, 4.41f}, new float[]{-1.05f, 2.1f, 4.41f}, new float[]{1.05f, 2.1f, 4.41f}, new float[]{1.05f, 2.95f, 4.41f}, 0, 0, 1, 1, -1, light);
            for (float x : new float[]{-1.16f, 1.16f})
                Quads.quad(p, vc, new float[]{x, 2.95f, 4.3f}, new float[]{x, 2.1f, 4.3f}, new float[]{x, 2.1f, 3.5f}, new float[]{x, 2.95f, 3.5f}, 0, 0, 1, 1, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.9f, 1.4f, 5.6f, -0.6f, 1.6f, 5.64f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.6f, 1.4f, 5.6f, 0.9f, 1.6f, 5.64f, 0xFFFFF6D8, GLOW);
            for (float x = -0.9f; x <= 0.91f; x += 0.45f) Quads.box(p, vc, x - 0.05f, 3.55f, 3.75f, x + 0.05f, 3.62f, 3.82f, 0xFFFFB040, GLOW); // cab lights
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -1.15f, 1.5f, -7.42f, -0.85f, 1.7f, -7.37f, -1, s.hasDriver ? GLOW : light);
            Quads.box(p, vc, 0.85f, 1.5f, -7.42f, 1.15f, 1.7f, -7.37f, -1, s.hasDriver ? GLOW : light);
        });
        seats(c, pose, light, 1.55f, 3.5f, 0.52f, SEAT);
        steeringWheel(s, pose, c, light, 0.52f, 2.05f, 4.1f, -55);
        axle(s, pose, c, light, 1.0f, 4.95f, 0.52f, 0.32f, true);
        for (float z : new float[]{2.2f, 1.2f, -5.6f, -6.7f}) axle(s, pose, c, light, 0.95f, z, 0.52f, 0.5f, false);
        pose.popPose();
    }

    /**
     * The tractor: a narrow hood over the engine, a single seat under a roll bar with a sun canopy, a tall exhaust,
     * small steering wheels in front and huge ridged wheels at the back under round fenders. Green unless you dye it.
     */
    private void tractor(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.42f, 0.75f, 0.1f, 0.42f, 1.55f, 2.05f, -1, light);          // the hood
            Quads.box(p, vc, -0.5f, 0.7f, -1.2f, 0.5f, 1.15f, 0.15f, -1, light);            // the body under the seat
            for (float x : new float[]{-0.95f, 0.72f}) Quads.box(p, vc, x, 1.55f, -1.35f, x + 0.23f, 1.65f, 0.05f, -1, light); // the fender tops
            for (float x : new float[]{-0.95f, 0.72f}) Quads.box(p, vc, x, 0.9f, 0.0f, x + 0.23f, 1.6f, 0.08f, -1, light);     // their fronts
            Quads.box(p, vc, -0.85f, 2.95f, -1.15f, 0.85f, 3.05f, 0.35f, -1, light);         // the sun canopy
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.38f, 0.8f, 2.05f, 0.38f, 1.5f, 2.12f, -1, light);           // the grille
            Quads.box(p, vc, -0.3f, 0.45f, -1.0f, 0.3f, 0.75f, 2.1f, -1, light);            // the frame underneath
            Quads.box(p, vc, -0.7f, 0.5f, 1.5f, 0.7f, 0.62f, 1.7f, -1, light);              // the front axle
            Quads.box(p, vc, -0.9f, 0.85f, -0.65f, 0.9f, 0.95f, -0.5f, -1, light);          // the rear axle housing
            for (float x : new float[]{-0.78f, 0.74f}) for (float z : new float[]{-1.15f, 0.25f})
                Quads.box(p, vc, x, 1.15f, z, x + 0.04f, 2.95f, z + 0.04f, -1, light);        // the roll bar posts
            Quads.box(p, vc, -0.35f, 1.15f, -1.0f, 0.35f, 1.25f, -0.2f, -1, light);         // the platform
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, 0.18f, 1.55f, 1.55f, 0.28f, 2.65f, 1.65f, -1, light);          // the exhaust
            Quads.box(p, vc, 0.16f, 2.65f, 1.53f, 0.3f, 2.72f, 1.67f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(vanilla("black_concrete")), (p, vc) -> {
            Quads.box(p, vc, -0.26f, 1.25f, -0.7f, 0.26f, 1.37f, -0.2f, -1, light);         // the seat
            Quads.box(p, vc, -0.26f, 1.37f, -0.85f, 0.26f, 1.8f, -0.72f, -1, light);        // its back
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.36f, 1.42f, 2.1f, -0.2f, 1.52f, 2.14f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.2f, 1.42f, 2.1f, 0.36f, 1.52f, 2.14f, 0xFFFFF6D8, GLOW);
        });
        steeringWheel(s, pose, c, light, 0f, 1.75f, 0.1f, -35);
        axle(s, pose, c, light, 0.66f, 1.6f, 0.42f, 0.22f, true);
        axle(s, pose, c, light, 0.84f, -0.58f, 0.82f, 0.42f, false);
        pose.popPose();
    }

    private static final Identifier TINT = vanilla("black_stained_glass");
    public static volatile long limosDrawn;

    /** The stretch limo from outside: long and black, chrome trim, dark windows all the way down, the driver in his cap. */
    private void limo(State s, PoseStack pose, SubmitNodeCollector c) {
        limosDrawn++;
        int light = s.lightCoords;
        float W = com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HALF_W, L = com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HALF_L, R = com.beckytidus.girlfriendmod.ride.Cabin.LIMO_ROOF;
        float sx = com.beckytidus.girlfriendmod.ride.Cabin.SUNROOF_X, sz0 = com.beckytidus.girlfriendmod.ride.Cabin.SUNROOF_Z0, sz1 = com.beckytidus.girlfriendmod.ride.Cabin.SUNROOF_Z1;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = paint(s);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -W, 0.22f, -L + 0.05f, W, 0.95f, 2.55f, -1, light);              // the long body
            Quads.box(p, vc, -W + 0.02f, 0.3f, 2.55f, W - 0.02f, 0.92f, L - 0.08f, -1, light); // the hood
            Quads.box(p, vc, -W + 0.04f, 0.92f, 2.9f, W - 0.04f, 0.96f, L - 0.1f, -1, light);  // its crown
            Quads.box(p, vc, -W, 0.95f, -L + 0.05f, W, 1.02f, -2.95f, -1, light);              // the trunk lid
            // pillars between the windows and the roof (with the sunroof cut out)
            for (float z : new float[]{-2.83f, -1.05f, 1.21f}) Quads.box(p, vc, -W, 0.95f, z - 0.1f, W, 1.48f, z + 0.1f, -1, light);
            Quads.box(p, vc, -W, 1.48f, -2.95f, W, R, sz0, -1, light);
            Quads.box(p, vc, -W, 1.48f, sz1, W, R, 2.45f, -1, light);
            Quads.box(p, vc, -W, 1.48f, sz0, -sx, R, sz1, -1, light);
            Quads.box(p, vc, sx, 1.48f, sz0, W, R, sz1, -1, light);
            if (!s.sunroof) Quads.box(p, vc, -sx, R - 0.04f, sz0, sx, R - 0.01f, sz1, -1, light);
            for (float x : new float[]{-W - 0.02f, W - 0.06f}) Quads.box(p, vc, x, 0.55f, 2.2f, x + 0.08f, 0.82f, 3.25f, -1, light); // front fenders
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -W - 0.01f, 0.93f, -L + 0.1f, W + 0.01f, 0.96f, 2.5f, -1, light);         // the belt line
            Quads.box(p, vc, -W - 0.015f, 0.36f, -L + 0.2f, W + 0.015f, 0.4f, L - 0.3f, -1, light);    // rocker trim
            Quads.box(p, vc, -0.82f, 0.28f, L - 0.06f, 0.82f, 0.42f, L + 0.04f, -1, light);           // front bumper
            Quads.box(p, vc, -0.82f, 0.28f, -L - 0.04f, 0.82f, 0.42f, -L + 0.06f, -1, light);         // rear bumper
            Quads.box(p, vc, -0.4f, 0.5f, L - 0.09f, 0.4f, 0.86f, L - 0.06f, -1, light);              // the grille
            Quads.box(p, vc, -0.03f, 0.96f, L - 0.3f, 0.03f, 1.06f, L - 0.2f, -1, light);             // the hood ornament
            for (float z : new float[]{-1.5f, 0.4f, 1.8f})
                for (float x : new float[]{-W - 0.03f, W}) Quads.box(p, vc, x, 0.82f, z, x + 0.03f, 0.85f, z + 0.16f, -1, light); // door handles
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            for (float i = -0.36f; i <= 0.37f; i += 0.12f) Quads.box(p, vc, i - 0.02f, 0.52f, L - 0.085f, i + 0.02f, 0.84f, L - 0.075f, -1, light); // grille bars
            // the driver, seen through the windshield: shoulders, head, cap
            if (s.driver) {
                Quads.box(p, vc, 0.3f, 0.95f, 1.7f, 0.62f, 1.15f, 1.92f, -1, light);
                Quads.box(p, vc, 0.34f, 1.38f, 1.7f, 0.58f, 1.45f, 1.96f, -1, light);
            }
        });
        if (s.driver) c.submitCustomGeometry(pose, RenderTypes.entityCutout(vanilla("white_terracotta")), (p, vc) ->
            Quads.box(p, vc, 0.36f, 1.15f, 1.72f, 0.56f, 1.38f, 1.92f, 0xFFE8C4A6, light));
        // dark windows all round, the windshield, the back window
        c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(TINT), (p, vc) -> {
            Quads.box(p, vc, -W + 0.01f, 0.95f, -2.95f, W - 0.01f, 1.48f, 2.45f, -1, light);
            Quads.quad(p, vc, new float[]{-W + 0.04f, R, 2.45f}, new float[]{-W + 0.04f, 0.95f, 3.0f}, new float[]{W - 0.04f, 0.95f, 3.0f}, new float[]{W - 0.04f, R, 2.45f}, 0, 0, 1, 1, 0xC0FFFFFF, light);
            Quads.quad(p, vc, new float[]{-W + 0.04f, R, -2.95f}, new float[]{-W + 0.04f, 1.02f, -3.35f}, new float[]{W - 0.04f, 1.02f, -3.35f}, new float[]{W - 0.04f, R, -2.95f}, 0, 0, 1, 1, -1, light);
            for (float x : new float[]{-W, W}) // the side triangles of the windshield
                Quads.quad(p, vc, new float[]{x, R, 2.45f}, new float[]{x, 0.95f, 2.45f}, new float[]{x, 0.95f, 3.0f}, new float[]{x, 0.95f, 3.0f}, 0, 0, 1, 1, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.86f, 0.6f, L - 0.1f, -0.52f, 0.74f, L - 0.04f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.52f, 0.6f, L - 0.1f, 0.86f, 0.74f, L - 0.04f, 0xFFFFF6D8, GLOW);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -0.92f, 0.62f, -L + 0.0f, -0.6f, 0.8f, -L + 0.06f, -1, GLOW);
            Quads.box(p, vc, 0.6f, 0.62f, -L + 0.0f, 0.92f, 0.8f, -L + 0.06f, -1, GLOW);
        });
        wheels(s, pose, c, light, 0.86f, 2.7f, 0.3f);
        pose.popPose();
    }

    private static void wheel(PoseStack pose, SubmitNodeCollector c, int light) {
        float r = 0.24f, hw = 0.1f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> tire(p, vc, r, hw, light));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -hw - 0.005f, -0.1f, -0.1f, hw + 0.005f, 0.1f, 0.1f, -1, light);
            Quads.box(p, vc, -hw - 0.01f, -0.03f, -0.16f, hw + 0.01f, 0.03f, 0.16f, -1, light); // spokes (they show the roll)
        });
    }

    /** An octagonal tire around the x axis. */
    private static void tire(PoseStack.Pose p, VertexConsumer vc, float r, float hw, int light) {
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4 + Math.PI / 8, a1 = a0 + Math.PI / 4;
            float y0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, y1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            Quads.quad(p, vc, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{hw, y1, z1}, new float[]{hw, y0, z0}, 0, 0, 1, 0.2f, -1, light);
            Quads.quad(p, vc, new float[]{-hw, 0, 0}, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{-hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
            Quads.quad(p, vc, new float[]{hw, 0, 0}, new float[]{hw, y0, z0}, new float[]{hw, y1, z1}, new float[]{hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
        }
    }
}
