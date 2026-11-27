package com.beckytidus.girlfriendmod.phone;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The live picture for video calls: she sits down on the nearest couch (or stays where she is), and a little camera in
 * front of her looks at the real room: every pixel is a ray into the world, coloured by the block it hits (its map colour,
 * shaded by the side it hits, the light there and the distance). Small and blocky, but it's really where she is.
 */
public final class VideoCam {
    public static final int W = 56, H = 42;

    private VideoCam() {
    }

    /** When the call starts: she settles on the nearest couch, if there's one close by. */
    public static void sitForCall(GirlFriendEntity gf) {
        if (gf.isInInteraction() || gf.isPassenger() || gf.isFollowingOwner()) return;
        BlockPos couch = com.beckytidus.girlfriendmod.interaction.SceneActions.find((ServerLevel) gf.level(), gf.blockPosition(), 12, st ->
            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("couch"));
        if (couch == null) return;
        BlockState st = gf.level().getBlockState(couch);
        Direction facing = st.hasProperty(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING) ? st.getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING) : Direction.NORTH;
        float yaw = facing.getOpposite().toYRot();
        gf.getNavigation().stop();
        gf.snapTo(couch.getX() + 0.5, couch.getY() + 0.5, couch.getZ() + 0.5, yaw, 0);
        gf.setYBodyRot(yaw);
        gf.setYHeadRot(yaw);
        if (!gf.isSitting()) gf.setSittingState(true);
    }

    /** One frame, as 0xRRGGBB pixels, row by row from the top. */
    public static int[] capture(GirlFriendEntity gf) {
        ServerLevel level = (ServerLevel) gf.level();
        // the camera: in front of her face, a little above, looking back at her
        Vec3 look = Vec3.directionFromRotation(0, gf.getYHeadRot());
        Vec3 eye = gf.position().add(0, gf.isSitting() ? 1.0 : 1.45, 0);
        Vec3 cam = eye.add(look.scale(2.6)).add(0, 0.25, 0);
        // pull the camera back in if a wall is in the way
        BlockHitResult back = level.clip(new ClipContext(eye, cam, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, gf));
        if (back.getType() == HitResult.Type.BLOCK) cam = back.getLocation().add(look.scale(-0.25));
        Vec3 fwd = eye.subtract(cam).normalize();
        Vec3 right = fwd.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(fwd).normalize();
        double fov = Math.tan(Math.toRadians(70) / 2), aspect = (double) W / H;
        long time = level.getOverworldClockTime() % 24000;
        int sky = time > 13000 && time < 23000 ? 0x1C2244 : 0x8EC3F5;
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double u = ((x + 0.5) / W * 2 - 1) * fov * aspect, v = (1 - (y + 0.5) / H * 2) * fov;
                Vec3 dir = fwd.add(right.scale(u)).add(up.scale(v)).normalize();
                Vec3 end = cam.add(dir.scale(16));
                BlockHitResult hit = level.clip(new ClipContext(cam, end, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, gf));
                if (hit.getType() != HitResult.Type.BLOCK) {
                    px[y * W + x] = sky;
                    continue;
                }
                BlockPos p = hit.getBlockPos();
                BlockState st = level.getBlockState(p);
                int c = st.getFluidState().isEmpty() ? st.getMapColor(level, p).col : 0x3F76E4;
                if (c == 0) c = 0x7F7F7F;
                double shade = switch (hit.getDirection()) {
                    case UP -> 1.0;
                    case DOWN -> 0.55;
                    case NORTH, SOUTH -> 0.82;
                    default -> 0.7;
                };
                int light = Math.max(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p.relative(hit.getDirection())),
                    time > 13000 && time < 23000 ? 2 : level.getBrightness(net.minecraft.world.level.LightLayer.SKY, p.relative(hit.getDirection())));
                double dist = hit.getLocation().distanceTo(cam);
                double k = shade * (0.35 + 0.65 * light / 15.0) * Math.max(0.55, 1 - dist / 30);
                // a little texture so flat walls don't look like paper
                k *= 0.94 + 0.06 * (((p.getX() * 7 + p.getY() * 13 + p.getZ() * 5) & 3) / 3.0);
                int r = (int) Math.min(255, ((c >> 16) & 0xFF) * k), g = (int) Math.min(255, ((c >> 8) & 0xFF) * k), b = (int) Math.min(255, (c & 0xFF) * k);
                px[y * W + x] = (r << 16) | (g << 8) | b;
            }
        }
        return px;
    }

    /** Pixels as text (base64 of RGB bytes), to send along with a phone message. */
    public static String encode(int[] px) {
        byte[] b = new byte[px.length * 3];
        for (int i = 0; i < px.length; i++) {
            b[i * 3] = (byte) (px[i] >> 16);
            b[i * 3 + 1] = (byte) (px[i] >> 8);
            b[i * 3 + 2] = (byte) px[i];
        }
        return java.util.Base64.getEncoder().encodeToString(b);
    }

    public static int[] decode(String s) {
        try {
            byte[] b = java.util.Base64.getDecoder().decode(s);
            int[] px = new int[b.length / 3];
            for (int i = 0; i < px.length; i++) px[i] = ((b[i * 3] & 0xFF) << 16) | ((b[i * 3 + 1] & 0xFF) << 8) | (b[i * 3 + 2] & 0xFF);
            return px;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
