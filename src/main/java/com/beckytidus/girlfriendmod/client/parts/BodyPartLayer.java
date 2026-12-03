package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.client.anim.PlayerAnimHolder;
import com.beckytidus.girlfriendmod.client.render.GirlfriendRenderState;
import com.beckytidus.girlfriendmod.content.BodyPart;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Draws the extra shapes from parts/*.json on her (and, if a part says so, on players). */
@Environment(EnvType.CLIENT)
public class BodyPartLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** For tests: outer-layer shells drawn over her bust (round figure on). */
    public static volatile long bustShells;
    private static final Map<BodyPart, Model<AvatarRenderState>> MODELS = new IdentityHashMap<>();
    private static int builtForVersion = -1;
    private final boolean girlfriend;

    public BodyPartLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, boolean girlfriend) {
        super(parent);
        this.girlfriend = girlfriend;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Map<String, BodyPart> parts = GirlfriendContent.parts();
        if (parts.isEmpty() || state.skin == null) return;
        InteractionDef.Stage stage;
        GirlfriendRenderState g = state instanceof GirlfriendRenderState gs ? gs : null;
        if (g != null) {
            if (!girlfriend) return;
            stage = g.stage;
        } else {
            if (girlfriend) return;
            stage = state instanceof PlayerAnimHolder h ? h.girlfriendMod$getStage() : null;
        }
        if (builtForVersion != GirlfriendContent.version()) {
            MODELS.clear();
            builtForVersion = GirlfriendContent.version();
        }
        PlayerModel m = getParentModel();
        ModelPart[] bones = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        Identifier texture = state.skin.body().texturePath();
        if (g != null) drawFigure(poseStack, collector, light, state, g, m, texture);
        for (BodyPart part : parts.values()) {
            if (girlfriend ? !part.appliesToGirlfriend() : !part.appliesToPlayer()) continue;
            boolean roundBust = g != null && "bust".equals(part.id) && FigureLook.isRound() && (stage == null || !stage.hideParts.contains(part.id));
            if (!roundBust && !visible(part, stage)) continue;
            float size = g == null || part.sizeSetting == null ? 1f
                : "rear".equals(part.sizeSetting) ? g.rearSize : "bust".equals(part.sizeSetting) ? g.bustSize : 1f;
            float s = part.sizeSetting == null ? 1f : Math.clamp(size, 0f, com.beckytidus.girlfriendmod.entity.GirlFriendEntity.MAX_FIGURE);
            if (part.sizeSetting != null && s <= 0.001f) continue;
            ModelPart bone = bones[part.bone.ordinal()];
            if (!bone.visible) continue;
            poseStack.pushPose();
            bone.translateAndRotate(poseStack);
            poseStack.translate(part.pivot[0] / 16f, part.pivot[1] / 16f, part.pivot[2] / 16f);
            if (part.rotation[2] != 0) poseStack.rotateDegrees(Axis.ZP, part.rotation[2]);
            if (part.rotation[1] != 0) poseStack.rotateDegrees(Axis.YP, part.rotation[1]);
            if (part.rotation[0] != 0) poseStack.rotateDegrees(Axis.XP, part.rotation[0]);
            if (part.sizeSetting != null) {
                // past 2 she keeps growing, a little less in height so the shape stays round
                float sw = s <= 2 ? s : 2 + (s - 2) * 0.85f, sh = s <= 2 ? s : 2 + (s - 2) * 0.6f;
                float sx = lerp(part.scaleAtMin[0], part.scaleAtMax[0], sw), sy = lerp(part.scaleAtMin[1], part.scaleAtMax[1], sh);
                float sz = Math.max(0.01f, lerp(part.scaleAtMin[2], part.scaleAtMax[2], sw));
                if (roundBust) {
                    // the round look: as tall and deep as it is wide, so it stays round from the side too (not a flat disc),
                    // and it stays up on her chest instead of sliding down as it grows
                    // two separate rounds, each about as wide as tall, kept within her torso's width (nothing peeks out
                    // beside her arms from behind); they grow forward instead of sideways
                    sx = Math.min(sx, 1.0f);
                    float ry = 0.7f + 0.19f * sw, rz = 0.55f + 0.55f * sw;
                    poseStack.translate(0, 3.5f * (sx - ry) / 16f, 0);
                    sy = ry;
                    sz = rz;
                }
                // her bust shape (natural, round, teardrop, perky, full & forward): its proportions, how high it sits and its tilt
                if ("bust".equals(part.id) && g != null && g.bustShape != 0) {
                    float[] bs = com.beckytidus.girlfriendmod.content.FigureShapes.bust(g.bustShape);
                    sx *= bs[0];
                    sy *= bs[1];
                    sz *= bs[2];
                    poseStack.translate(0, bs[3] / 16f, 0);
                    if (bs[4] != 0) poseStack.rotateDegrees(Axis.XP, bs[4]);
                }
                // never deeper than her body: if the back of the shape would come out of her back, move it forward
                float back = 0;
                for (BodyPart.Sphere sph : part.spheres) back = Math.max(back, sph.center()[2] + sph.radius()[2]);
                float over = part.pivot[2] + sz * back - 1.6f;
                if (!part.spheres.isEmpty() && over > 0) poseStack.translate(0, 0, -over / 16f);
                poseStack.scale(sx, sy, sz);
            }
            if (!part.cubes.isEmpty()) renderColoredCutoutModel(model(part), texture, poseStack, collector, light, state, -1, 1);
            if (!part.spheres.isEmpty()) {
                int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
                float squish = part.squish && g != null ? g.squish : 0f;
                float bodyZ = -part.pivot[2];
                // fuller figure, deeper shading (none on parts without a size slider)
                float shade = part.sizeSetting == null ? 0f : Math.min(1.3f, 0.45f + 0.28f * s);
                float pullX = 1f;
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture),
                    (pose, vc) -> { for (BodyPart.Sphere sp : part.spheres) Spheres.draw(pose, vc, sp, light, overlay, squish, bodyZ, shade, pullX); });
                if (roundBust) {
                    // what she wears over her top (a jacket, a dress's outer layer) wraps round her bust too, instead of
                    // cutting flat across it: a shell a little bigger, from the outer layer's pixels (see-through where it's empty)
                    java.util.List<BodyPart.Sphere> shells = new java.util.ArrayList<>();
                    for (BodyPart.Sphere sp : part.spheres)
                        shells.add(new BodyPart.Sphere(sp.center(), new float[]{sp.radius()[0] + 0.3f, sp.radius()[1] + 0.3f, sp.radius()[2] + 0.3f}, sp.u(), sp.v() + 16, sp.uw(), sp.vh(), sp.flipX(), sp.segments()));
                    bustShells++;
                    collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture),
                        (pose, vc) -> { for (BodyPart.Sphere sp : shells) Spheres.draw(pose, vc, sp, light, overlay, squish, bodyZ, shade, pullX); });
                }
            }
            poseStack.popPose();
        }
    }

    private static final Identifier NAIL = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/nail.png");

    /** Her curvy torso and thighs (FigureModel), in place of the plain body and legs. */
    private static void drawFigure(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, GirlfriendRenderState g, PlayerModel m,
                                   Identifier texture) {
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
        FigureModel.Shape shape = new FigureModel.Shape(g.hipsSize, g.waistSize, g.rearSize, g.thighSize, g.bellyShape);
        // the torso itself stays flat at the back; her rear is two smooth round shapes instead of stepped blocks
        FigureModel.Shape flatBack = new FigureModel.Shape(g.hipsSize, g.waistSize, 0f, g.thighSize, g.bellyShape);
        if (m.body.visible) {
            poseStack.pushPose();
            m.body.translateAndRotate(poseStack);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, vc) -> FigureModel.torso(pose, vc, flatBack, false, light, overlay));
            BodyPart.Sphere[] lobes = FigureModel.rearLobes(shape, FigureModel.separateBottoms(texture), g.rearShape);
            if (lobes.length > 0) {
                float shade = Math.min(1.1f, 0.4f + 0.25f * g.rearSize);
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture),
                    (pose, vc) -> { for (BodyPart.Sphere sp : lobes) Spheres.draw(pose, vc, sp, light, overlay, 0f, 0f, shade); });
            }
            // her outer layer without its back: the hair down her back is drawn as its own swinging panel instead
            float sx = g.hairSwingX, sz = g.hairSwingZ;
            collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, vc) -> FigureModel.torso(pose, vc, shape, true, true, light, overlay));
            collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, vc) -> FigureModel.hairPanel(pose, vc, shape, sx, sz, light, overlay));
            // a tie-front top's knot: real cloth tied under her bust (wherever her bust's size and shape put it)
            if (g.knot) {
                float[] kc = KnotModel.centre(g.bustSize, com.beckytidus.girlfriendmod.content.FigureShapes.paintedBust(g.bustShape), FigureLook.isRound());
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, vc) -> KnotModel.draw(pose, vc, kc[0], kc[1], light, overlay));
            }
            // a skirt that flows: real cloth round her hips
            if (g.skirtLength > 0) {
                int len = g.skirtLength, layer = g.skirtLayer;
                float full = g.skirtFullness, twist = g.skirtTwist, legR = m.rightLeg.xRot, legL = m.leftLeg.xRot;
                float[] flare = g.skirtFlare.clone();
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture),
                    (pose, vc) -> SkirtModel.draw(pose, vc, shape, len, layer, full, flare, twist, legR, legL, light, overlay));
            }
            poseStack.popPose();
        }
        // her hands and feet: shaped (HandsFeet), and nail polish where they're bare
        boolean pretty = g.handsFeet == 1;
        int polish = g.nailColor > 0 && g.nailColor < com.beckytidus.girlfriendmod.content.FigureShapes.NAIL_RGB.length
            ? com.beckytidus.girlfriendmod.content.FigureShapes.NAIL_RGB[g.nailColor] : -1;
        int[] bare = pretty ? HandsFeet.bare(texture) : new int[]{0, 0};
        // separate toes on bare feet only (in shoes they looked like toe shoes)
        boolean toes = bare[1] == 1;
        int jewel = pretty && g.jewelry > 0 && g.jewelry < com.beckytidus.girlfriendmod.content.FigureShapes.JEWELRY_RGB.length
            ? com.beckytidus.girlfriendmod.content.FigureShapes.JEWELRY_RGB[g.jewelry] : -1;
        ModelPart[] legs = {m.rightLeg, m.leftLeg};
        for (int i = 0; i < 2; i++) {
            if (!legs[i].visible) continue;
            int side = i == 0 ? -1 : 1;
            poseStack.pushPose();
            legs[i].translateAndRotate(poseStack);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, vc) -> FigureModel.leg(pose, vc, shape, side, false, pretty, toes, light, overlay));
            collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, vc) -> FigureModel.leg(pose, vc, shape, side, true, pretty, light, overlay));
            if (pretty && polish >= 0 && bare[1] == 1)
                collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(NAIL), (pose, vc) -> HandsFeet.toeNails(pose, vc, side, polish, light, overlay));
            if (jewel >= 0)
                collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(NAIL), (pose, vc) -> HandsFeet.anklet(pose, vc, shape, side, jewel, light, overlay));
            poseStack.popPose();
        }
        if (pretty) {
            ModelPart[] arms = {m.rightArm, m.leftArm};
            for (int i = 0; i < 2; i++) {
                if (!arms[i].visible) continue;
                int side = i == 0 ? -1 : 1;
                poseStack.pushPose();
                arms[i].translateAndRotate(poseStack);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, vc) -> HandsFeet.arm(pose, vc, side, false, light, overlay));
                collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, vc) -> HandsFeet.arm(pose, vc, side, true, light, overlay));
                if (polish >= 0 && bare[0] == 1)
                    collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(NAIL), (pose, vc) -> HandsFeet.handNails(pose, vc, side, polish, light, overlay));
                if (jewel >= 0)
                    collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(NAIL), (pose, vc) -> HandsFeet.handJewelry(pose, vc, side, jewel, light, overlay));
                poseStack.popPose();
            }
        }
    }

    private static boolean visible(BodyPart part, InteractionDef.Stage stage) {
        if (stage != null) {
            if (stage.hideParts.contains(part.id)) return false;
            if (stage.showParts.contains(part.id)) return true;
        }
        return part.defaultVisible;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static Model<AvatarRenderState> model(BodyPart part) {
        return MODELS.computeIfAbsent(part, p -> {
            if (p.cubes.isEmpty()) return null;
            List<ModelPart.Cube> cubes = new ArrayList<>();
            for (BodyPart.Cube c : p.cubes) {
                cubes.add(new ModelPart.Cube(c.u(), c.v(), c.origin()[0], c.origin()[1], c.origin()[2], c.size()[0], c.size()[1], c.size()[2],
                    c.inflate(), c.inflate(), c.inflate(), c.mirror(), 64f, 64f, EnumSet.allOf(Direction.class)));
            }
            ModelPart root = new ModelPart(cubes, Map.of());
            return new Model<AvatarRenderState>(root, RenderTypes::entityCutout) {
            };
        });
    }
}
