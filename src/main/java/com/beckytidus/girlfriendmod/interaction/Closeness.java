package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Being close while you move around: holding hands as you walk (she stays at your right side, matching your pace),
 * a princess carry (in your arms) or a piggyback ride. Sneak to let go / put her down.
 */
public final class Closeness {
    public static final int NONE = 0, HAND = 1, PRINCESS = 2, PIGGYBACK = 3, SKATE = 4;

    private Closeness() {
    }

    public static String animGirl(int mode) {
        return switch (mode) {
            case HAND -> "romance_hand_gf";
            case SKATE -> "skate_hand_gf";
            case PRINCESS -> "carry_princess_gf";
            case PIGGYBACK -> "carry_piggy_gf";
            default -> null;
        };
    }

    public static String animPlayer(int mode) {
        return switch (mode) {
            case HAND -> "romance_hand_player";
            case SKATE -> "skate_hand_player";
            case PRINCESS -> "carry_princess_player";
            case PIGGYBACK -> "carry_piggy_player";
            default -> null;
        };
    }

    /** Start (or switch) holding hands / carrying her. Returns why not, or null. */
    public static String start(GirlFriendEntity gf, ServerPlayer you, int mode) {
        if (!gf.isOwnedBy(you)) return null;
        if (gf.isInInteraction() || gf.isSulking()) return gf.getDisplayNameForChat() + " is busy right now~";
        if (gf.distanceToSqr(you) > 6 * 6) return gf.getDisplayNameForChat() + " needs to be next to you~";
        if (mode != HAND && mode != SKATE && (you.isInWater() || you.isFallFlying() || you.isPassenger() || you.isSleeping() || gf.isPassenger())) return "Not right now~";
        stop(gf, you, false);
        gf.getNavigation().stop();
        if (gf.isSitting()) gf.toggleSit();
        gf.setCloseness(mode, you.getId());
        if (mode == PRINCESS || mode == PIGGYBACK) gf.setNoGravity(true); // held up in your arms / on your back
        gf.say(switch (mode) {
            case HAND -> gf.pick("*laces her fingers with yours* ♥", "*takes your hand and swings it a little* Lead the way~", "*holds your hand tight* Don't let go, okay?");
            case SKATE -> gf.pick("*grabs your hand on the ice* Don't let me fall! ...Okay, maybe a little.", "*wobbles, then laces her fingers through yours* Skate with me~",
                "*glides up beside you and takes your hand* Race you- no wait, slow, SLOW-");
            case PRINCESS -> gf.pick("*squeals as you scoop her up* Eee! My prince~ 💕", "*wraps her arms around your neck* Carry me forever?", "*kicks her feet happily* I'm a princess now~");
            case PIGGYBACK -> gf.pick("*hops onto your back* Giddy up~!", "*hugs your neck from behind* Piggyback!! Yay~", "*rests her chin on your shoulder* Comfy... onward!");
            default -> "";
        });
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
        return null;
    }

    /** Let go / put her down. */
    public static void stop(GirlFriendEntity gf, Player you, boolean say) {
        int mode = gf.getCloseness();
        if (mode == NONE) return;
        gf.setCloseness(NONE, -1);
        gf.setNoGravity(false);
        if (mode == PRINCESS || mode == PIGGYBACK) {
            if (you != null) {
                Vec3 side = Vec3.directionFromRotation(0, you.getYRot() + 90).scale(0.8);
                Vec3 at = you.position().add(side);
                gf.snapTo(at.x, you.getY(), at.z, you.getYRot(), 0);
            }
        }
        if (say) gf.say(switch (mode) {
            case HAND -> gf.pick("*lets go... then grabs your pinky* Hehe~", "*squeezes your hand once before letting go*");
            case SKATE -> gf.pick("*lets go and spins once* Ta-da~", "*glides to the boards, laughing* That was so fun.");
            default -> gf.pick("*hops down and kisses your cheek* My hero~", "*slides down* Thank you for the ride, baby~", "Aww, over already? ...okay~");
        });
    }

    /** Every tick on the server while she's close to you. */
    public static void tick(GirlFriendEntity gf) {
        int mode = gf.getCloseness();
        if (mode == NONE) return;
        if (!(gf.level().getEntity(gf.getClosenessPartner()) instanceof ServerPlayer you) || !you.isAlive() || gf.isInInteraction()) {
            stop(gf, null, false);
            return;
        }
        if (you.isShiftKeyDown()) {
            stop(gf, you, true);
            return;
        }
        if (mode == HAND || mode == SKATE) {
            if (gf.distanceToSqr(you) > 7 * 7 || you.isPassenger() || you.isFallFlying() || you.level() != gf.level()) {
                stop(gf, you, false);
                return;
            }
            gf.getNavigation().stop();
            // at your right side, a step apart, facing where you face
            float yaw = you.getYRot();
            Vec3 right = Vec3.directionFromRotation(0, yaw + 90).scale(0.62);
            Vec3 want = you.position().add(right);
            BlockPos feet = BlockPos.containing(want);
            boolean blocked = !gf.level().getBlockState(feet).getCollisionShape(gf.level(), feet).isEmpty()
                || !gf.level().getBlockState(feet.above()).getCollisionShape(gf.level(), feet.above()).isEmpty();
            if (blocked) want = you.position().add(Vec3.directionFromRotation(0, yaw).scale(-0.75)); // a narrow spot: just behind you
            Vec3 now = gf.position();
            Vec3 next = now.add(want.subtract(now).scale(0.45));
            gf.setPos(next.x, Math.abs(you.getY() - now.y) < 1.2 ? you.getY() : next.y, next.z);
            gf.setYRot(yaw);
            gf.setYBodyRot(yaw);
            gf.setYHeadRot(yaw + (gf.tickCount % 200 < 30 ? -35 : 0)); // she glances over at you now and then
            gf.fallDistance = 0;
        } else {
            if (gf.distanceToSqr(you) > 6 * 6 || you.level() != gf.level() || you.isInWater() || you.isFallFlying() || you.isSleeping() || you.isPassenger()) {
                stop(gf, you, false);
                return;
            }
            // held: she moves with you every tick (drawn exactly in place on the client)
            gf.getNavigation().stop();
            Vec3 at = you.position().add(rideOffset(mode, you.getYRot()));
            gf.setPos(at.x, at.y, at.z);
            gf.setDeltaMovement(Vec3.ZERO);
            gf.fallDistance = 0;
            float yaw = you.getYRot() + (mode == PRINCESS ? 90 : 0);
            gf.setYRot(yaw);
            gf.setYBodyRot(yaw);
            gf.setYHeadRot(mode == PRINCESS ? you.getYRot() + 60 : you.getYRot());
        }
    }

    /** Where she rides on you, as an offset from your feet (forward, up, right in your own frame). */
    public static Vec3 rideOffset(int mode, float yourYaw) {
        double fwd, up, right;
        if (mode == PRINCESS) {
            fwd = 0.45;
            up = 0.95;
            right = 0.3;
        } else {
            fwd = -0.36;
            up = 0.58;
            right = 0;
        }
        Vec3 f = Vec3.directionFromRotation(0, yourYaw), r = Vec3.directionFromRotation(0, yourYaw + 90);
        return f.scale(fwd).add(r.scale(right)).add(0, up, 0);
    }
}
