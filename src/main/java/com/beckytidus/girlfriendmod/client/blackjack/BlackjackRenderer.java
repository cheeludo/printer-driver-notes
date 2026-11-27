package com.beckytidus.girlfriendmod.client.blackjack;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.block.BlackjackTableBlock;
import com.beckytidus.girlfriendmod.block.BlackjackTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The hand in play, laid on the felt: the dealer's cards by the rack, yours in front of your seat, hers in front of
 * hers, and the chips you bet on the circles. While a game is on, bar stools appear at the seats.
 */
@Environment(EnvType.CLIENT)
public class BlackjackRenderer implements BlockEntityRenderer<BlackjackTableBlockEntity, BlackjackRenderer.State> {
    public static final Identifier CARDS = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/blackjack_cards.png");
    private static final Identifier LEATHER = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/block/blackjack_leather.png");
    private static final Identifier WOOD = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/block/blackjack_wood.png");
    private static final float FELT = 14.05f / 16f, CW = 0.2f, CH = 0.29f;
    private static final String RANKS = "A,2,3,4,5,6,7,8,9,10,J,Q,K";
    private static final String SUITS = "SHDC";

    public static class State extends BlockEntityRenderState {
        String hand = "";
        Direction facing = Direction.NORTH;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BlackjackTableBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.hand = be.hand;
        state.facing = be.getBlockState().hasProperty(BlackjackTableBlock.FACING) ? be.getBlockState().getValue(BlackjackTableBlock.FACING) : Direction.NORTH;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hand.isEmpty()) return;
        String[] f = state.hand.split("\\|", -1);
        if (f.length < 7) return;
        int bet = parse(f[1]), herBet = parse(f[2]);
        String role = f[3];
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        // local +z = toward the dealer, +x = your left
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot())));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CARDS), (p, vc) -> {
            row(p, vc, f[4], 0, 1.02f, light);
            row(p, vc, f[5], 0, -0.06f, light);
            if (!f[6].isEmpty()) row(p, vc, f[6], 1.0f, -0.06f, light);
            chips(p, vc, bet, 0, -0.36f, light);
            chips(p, vc, herBet, 1.0f, -0.36f, light);
        });
        // bar stools at the seats
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(LEATHER), (p, vc) -> {
            box(p, vc, -0.26f, 0.48f, -1.26f, 0.26f, 0.56f, -0.74f, light);
            if (!role.equals("lap") && !role.equals("solo")) box(p, vc, 0.59f, 0.48f, -1.26f, 1.11f, 0.56f, -0.74f, light);
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WOOD), (p, vc) -> {
            box(p, vc, -0.05f, 0, -1.05f, 0.05f, 0.48f, -0.95f, light);
            box(p, vc, -0.2f, 0, -1.2f, 0.2f, 0.04f, -0.8f, light);
            if (!role.equals("lap") && !role.equals("solo")) {
                box(p, vc, 0.8f, 0, -1.05f, 0.9f, 0.48f, -0.95f, light);
                box(p, vc, 0.65f, 0, -1.2f, 1.05f, 0.04f, -0.8f, light);
            }
        });
        pose.popPose();
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** A fanned row of cards centred on (cx, cz). */
    private static void row(PoseStack.Pose p, VertexConsumer vc, String list, float cx, float cz, int light) {
        if (list.isEmpty()) return;
        String[] cards = list.split(",");
        float step = 0.13f;
        float start = cx + (cards.length - 1) * step / 2f;
        for (int i = 0; i < cards.length; i++) {
            int[] cell = cell(cards[i]);
            float x = start - i * step, z = cz - i * 0.02f;
            card(p, vc, x, FELT + 0.0015f * i, z, cell[0], cell[1], light);
        }
    }

    /** Atlas cell (column, row) for a card code like "10H"; "??" is the card back. */
    private static int[] cell(String code) {
        if (code.startsWith("?") || code.length() < 2) return new int[]{13, 0};
        String r = code.substring(0, code.length() - 1);
        int col = java.util.Arrays.asList(RANKS.split(",")).indexOf(r);
        int row = SUITS.indexOf(code.charAt(code.length() - 1));
        return col < 0 || row < 0 ? new int[]{13, 0} : new int[]{col, row};
    }

    private static void card(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, int col, int row, int light) {
        float u0 = col * 32f / 448f, u1 = (col + 1) * 32f / 448f, v0 = row * 48f / 240f, v1 = (row + 1) * 48f / 240f;
        // top of the card toward the dealer, readable from your seat
        float l = x + CW / 2, r = x - CW / 2, t = z + CH / 2, b = z - CH / 2;
        quadUp(p, vc, l, r, t, b, y, u0, u1, v0, v1, light);
    }

    private static void chips(PoseStack.Pose p, VertexConsumer vc, int amount, float x, float z, int light) {
        if (amount <= 0) return;
        int[] values = {100, 50, 25, 10, 5};
        int[] colors = {4, 3, 2, 1, 0};
        int n = 0;
        for (int k = 0; k < values.length && n < 12; k++) {
            while (amount >= values[k] && n < 12) {
                amount -= values[k];
                float u0 = colors[k] * 32f / 448f, u1 = (colors[k] + 1) * 32f / 448f, v0 = 4 * 48f / 240f, v1 = (4 * 48f + 32f) / 240f;
                float s = 0.065f, y = FELT + 0.004f + n * 0.018f;
                quadUp(p, vc, x + s, x - s, z + s, z - s, y, u0, u1, v0, v1, light);
                n++;
            }
        }
    }

    /** A flat quad facing up (and down, so it's never culled away). */
    private static void quadUp(PoseStack.Pose p, VertexConsumer vc, float l, float r, float t, float b, float y,
                               float u0, float u1, float v0, float v1, int light) {
        v(p, vc, l, y, t, u0, v0, light, 1);
        v(p, vc, l, y, b, u0, v1, light, 1);
        v(p, vc, r, y, b, u1, v1, light, 1);
        v(p, vc, r, y, t, u1, v0, light, 1);
        v(p, vc, r, y, t, u1, v0, light, -1);
        v(p, vc, r, y, b, u1, v1, light, -1);
        v(p, vc, l, y, b, u0, v1, light, -1);
        v(p, vc, l, y, t, u0, v0, light, -1);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float vv, int light, int ny) {
        vc.addVertex(p, x, y, z).setColor(-1).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, ny, 0);
    }

    /** A textured box (each face shows the whole texture), drawn from both sides. */
    private static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        float[][][] faces = {
            {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {0, 1, 0}},
            {{x0, y0, z1}, {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {0, -1, 0}},
            {{x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {0, 0, 1}},
            {{x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}, {0, 0, -1}},
            {{x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}, {1, 0, 0}},
            {{x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {-1, 0, 0}},
        };
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (float[][] fc : faces) {
            for (int side = 0; side < 2; side++) {
                for (int k = 0; k < 4; k++) {
                    int i = side == 0 ? k : 3 - k;
                    float s = side == 0 ? 1 : -1;
                    vc.addVertex(p, fc[i][0], fc[i][1], fc[i][2]).setColor(-1).setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(p, fc[4][0] * s, fc[4][1] * s, fc[4][2] * s);
                }
            }
        }
    }
}
