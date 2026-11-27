package com.beckytidus.girlfriendmod.client.furniture;

import com.beckytidus.girlfriendmod.block.PoolTableBlock;
import com.beckytidus.girlfriendmod.block.PoolTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/** The 3x6 pool table: wooden body and rails, felt in your colour, six pockets, racked balls, the cue ball and a cue. */
@Environment(EnvType.CLIENT)
public class PoolTableRenderer implements BlockEntityRenderer<PoolTableBlockEntity, PoolTableRenderer.State> {
    private static final float HW = 1.45f, HL = 2.95f, TOP = 0.86f, RAIL = 0.16f;
    /** Ball colours by number (0 = cue ball, 8 = black, 9-15 = the same colours as stripes). */
    private static final String[] BALLS = {"white", "yellow", "blue", "red", "purple", "orange", "green", "brown", "black", "yellow", "blue", "red", "purple", "orange", "green", "brown"};

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        DyeColor color = DyeColor.GREEN;
        com.beckytidus.girlfriendmod.block.FurnitureBlock.Wood wood = com.beckytidus.girlfriendmod.block.FurnitureBlock.Wood.DARK_OAK;
        final float[] bx = new float[16], bz = new float[16];
        final boolean[] in = new boolean[16];
        /** The cue: aiming (your look, drawn back by power) or resting on the table. */
        boolean aiming;
        float aimX, aimZ, pull;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void extractRenderState(PoolTableBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        var bs = be.getBlockState();
        if (bs.hasProperty(PoolTableBlock.FACING)) state.facing = bs.getValue(PoolTableBlock.FACING);
        if (bs.hasProperty(PoolTableBlock.COLOR)) state.color = bs.getValue(PoolTableBlock.COLOR);
        if (bs.hasProperty(PoolTableBlock.WOOD)) state.wood = bs.getValue(PoolTableBlock.WOOD);
        // glide from the last position to the new one over one tick (updates come 20 times a second)
        float t = be.updatedAt == 0 ? 1f : Math.min(1f, (System.nanoTime() - be.updatedAt) / 50_000_000f);
        for (int i = 0; i < 16; i++) {
            boolean jump = Math.abs(be.x[i] - be.prevX[i]) > 0.6f || Math.abs(be.z[i] - be.prevZ[i]) > 0.6f; // a re-rack: no gliding
            state.bx[i] = jump ? be.x[i] : be.prevX[i] + (be.x[i] - be.prevX[i]) * t;
            state.bz[i] = jump ? be.z[i] : be.prevZ[i] + (be.z[i] - be.prevZ[i]) * t;
            state.in[i] = be.in[i];
        }
        state.aiming = false;
        var mc = net.minecraft.client.Minecraft.getInstance();
        var you = mc.player;
        if (you != null && you.isUsingItem() && you.getUseItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.POOL_CUE)
            && com.beckytidus.girlfriendmod.item.PoolCueItem.canAim(be, you) && com.beckytidus.girlfriendmod.item.PoolCueItem.nearestTable(be.getLevel(), you) == be) {
            var look = you.getViewVector(partialTick);
            double[] d = be.toLocalDir(look.x, look.z);
            double l = Math.sqrt(d[0] * d[0] + d[1] * d[1]);
            if (l > 1e-3) {
                state.aiming = true;
                state.aimX = (float) (d[0] / l);
                state.aimZ = (float) (d[1] / l);
                state.pull = Math.min(1f, you.getTicksUsingItem(partialTick) / (float) com.beckytidus.girlfriendmod.item.PoolCueItem.FULL_POWER_TICKS);
            }
        }
    }

    private static Identifier tex(String path) {
        return Identifier.withDefaultNamespace("textures/block/" + path + ".png");
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        Direction f = state.facing;
        pose.pushPose();
        pose.translate(0.5 + f.getStepX() * 2.5, 0, 0.5 + f.getStepZ() * 2.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-f.toYRot() + 180)));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex(state.wood.getSerializedName() + "_planks")), (p, vc) -> {
            // body and apron
            Quads.box(p, vc, -HW + 0.1f, 0.55f, -HL + 0.1f, HW - 0.1f, TOP - 0.04f, HL - 0.1f, -1, light);
            // six chunky legs
            for (float x : new float[]{-HW + 0.3f, HW - 0.3f})
                for (float z : new float[]{-HL + 0.35f, 0, HL - 0.35f}) Quads.box(p, vc, x - 0.13f, 0, z - 0.13f, x + 0.13f, 0.56f, z + 0.13f, -1, light);
            // the rails around the top
            Quads.box(p, vc, -HW, TOP - 0.06f, -HL, HW, TOP + 0.09f, -HL + RAIL, -1, light);
            Quads.box(p, vc, -HW, TOP - 0.06f, HL - RAIL, HW, TOP + 0.09f, HL, -1, light);
            Quads.box(p, vc, -HW, TOP - 0.06f, -HL + RAIL, -HW + RAIL, TOP + 0.09f, HL - RAIL, -1, light);
            Quads.box(p, vc, HW - RAIL, TOP - 0.06f, -HL + RAIL, HW, TOP + 0.09f, HL - RAIL, -1, light);
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex(state.color.getSerializedName() + "_wool")), (p, vc) -> {
            // felt bed and the cushions
            Quads.box(p, vc, -HW + RAIL, TOP - 0.05f, -HL + RAIL, HW - RAIL, TOP, HL - RAIL, -1, light);
            float c = 0.06f;
            Quads.box(p, vc, -HW + RAIL, TOP, -HL + RAIL, HW - RAIL, TOP + 0.05f, -HL + RAIL + c, -1, light);
            Quads.box(p, vc, -HW + RAIL, TOP, HL - RAIL - c, HW - RAIL, TOP + 0.05f, HL - RAIL, -1, light);
            Quads.box(p, vc, -HW + RAIL, TOP, -HL + RAIL, -HW + RAIL + c, TOP + 0.05f, HL - RAIL, -1, light);
            Quads.box(p, vc, HW - RAIL - c, TOP, -HL + RAIL, HW - RAIL, TOP + 0.05f, HL - RAIL, -1, light);
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex("black_concrete")), (p, vc) -> {
            float s = 0.11f, y = TOP + 0.002f;
            float[][] pockets = {{-HW + RAIL + 0.04f, -HL + RAIL + 0.04f}, {HW - RAIL - 0.04f, -HL + RAIL + 0.04f}, {-HW + RAIL + 0.02f, 0}, {HW - RAIL - 0.02f, 0},
                {-HW + RAIL + 0.04f, HL - RAIL - 0.04f}, {HW - RAIL - 0.04f, HL - RAIL - 0.04f}};
            for (float[] k : pockets) Quads.box(p, vc, k[0] - s, y - 0.02f, k[1] - s, k[0] + s, y + 0.055f, k[1] + s, -1, light);
        });
        // the balls (stripes: white with a coloured band)
        float r = PoolTableBlockEntity.R;
        for (int i = 0; i < 16; i++) {
            if (state.in[i]) continue;
            final float x = state.bx[i], z = state.bz[i];
            if (i >= 9) {
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex("white_concrete")), (p, vc) ->
                    Quads.box(p, vc, x - r, TOP, z - r, x + r, TOP + 2 * r, z + r, -1, light));
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex(BALLS[i] + "_concrete")), (p, vc) ->
                    Quads.box(p, vc, x - r - 0.002f, TOP + r * 0.55f, z - r - 0.002f, x + r + 0.002f, TOP + r * 1.45f, z + r + 0.002f, -1, light));
            } else {
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex(BALLS[i] + "_concrete")), (p, vc) ->
                    Quads.box(p, vc, x - r, TOP, z - r, x + r, TOP + 2 * r, z + r, -1, light));
            }
        }
        final float cx = state.bx[0], cz = state.bz[0];
        if (state.aiming && !state.in[0]) {
            // the cue behind the ball, drawn back by how hard you'll hit, and a dotted guide ahead
            float back = 0.08f + state.pull * 0.35f, ax = state.aimX, az = state.aimZ, y = TOP + r;
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex("stripped_birch_log")), (p, vc) ->
                Quads.beam(p, vc, cx - ax * back, y + 0.02f, cz - az * back, cx - ax * (back + 1.5f), y + 0.25f, cz - az * (back + 1.5f), 0.03f, -1, light));
            // the guide: where the cue ball goes, the ball it hits and where that ball goes (or the bounce off a cushion)
            final float[] bx = state.bx.clone(), bz = state.bz.clone();
            final boolean[] in = state.in.clone();
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex("white_concrete")), (p, vc) -> {
                float hw = PoolTableBlockEntity.HALF_W - r, hl = PoolTableBlockEntity.HALF_L - r;
                float best = Float.MAX_VALUE;
                int hit = -1;
                for (int j = 1; j < 16; j++) {
                    if (in[j]) continue;
                    float ox = cx - bx[j], oz = cz - bz[j];
                    float b = ox * ax + oz * az, c = ox * ox + oz * oz - 4 * r * r;
                    float disc = b * b - c;
                    if (disc < 0) continue;
                    float t = -b - (float) Math.sqrt(disc);
                    if (t > 0 && t < best) {
                        best = t;
                        hit = j;
                    }
                }
                float tw = Float.MAX_VALUE;
                if (ax > 1e-4) tw = Math.min(tw, (hw - cx) / ax);
                if (ax < -1e-4) tw = Math.min(tw, (-hw - cx) / ax);
                if (az > 1e-4) tw = Math.min(tw, (hl - cz) / az);
                if (az < -1e-4) tw = Math.min(tw, (-hl - cz) / az);
                float end = Math.min(best, tw);
                for (float t = 0.1f; t < end; t += 0.09f) dot(p, vc, cx + ax * t, cz + az * t, 0.011f, light);
                float ex = cx + ax * end, ez = cz + az * end;
                if (hit >= 0 && best <= tw) {
                    // ghost ball where the cue ball touches it
                    for (int k = 0; k < 12; k++) {
                        double a = k * Math.PI / 6;
                        dot(p, vc, ex + (float) Math.cos(a) * r, ez + (float) Math.sin(a) * r, 0.008f, light);
                    }
                    float nx = bx[hit] - ex, nz = bz[hit] - ez, nl = (float) Math.sqrt(nx * nx + nz * nz);
                    if (nl > 1e-4) {
                        nx /= nl;
                        nz /= nl;
                        for (float t = 0.12f; t < 0.9f; t += 0.07f) {
                            float gx = bx[hit] + nx * t, gz = bz[hit] + nz * t;
                            if (Math.abs(gx) > hw + r || Math.abs(gz) > hl + r) break;
                            dot(p, vc, gx, gz, 0.014f, light);
                        }
                    }
                } else {
                    // one bounce off the cushion
                    float rx = Math.abs(Math.abs(ex) - hw) < 1e-3 ? -ax : ax, rz = Math.abs(Math.abs(ez) - hl) < 1e-3 ? -az : az;
                    for (float t = 0.09f; t < 0.7f; t += 0.09f) {
                        float gx = ex + rx * t, gz = ez + rz * t;
                        if (Math.abs(gx) > hw || Math.abs(gz) > hl) break;
                        dot(p, vc, gx, gz, 0.009f, light);
                    }
                }
            });
        } else {
            // a cue lying along the side rail
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex("stripped_birch_log")), (p, vc) ->
                Quads.beam(p, vc, HW - 0.08f, TOP + 0.12f, -1.0f, HW - 0.08f, TOP + 0.12f, 0.6f, 0.035f, -1, light));
        }
        pose.popPose();
    }

    private static void dot(com.mojang.blaze3d.vertex.PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer vc, float x, float z, float s, int light) {
        Quads.box(p, vc, x - s, TOP + 0.003f, z - s, x + s, TOP + 0.008f, z + s, -1, light);
    }
}
