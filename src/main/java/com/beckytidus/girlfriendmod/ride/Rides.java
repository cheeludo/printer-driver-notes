package com.beckytidus.girlfriendmod.ride;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** What the limo, the private jet and the train share: scenes that need you both aboard, and where she sits. */
public final class Rides {
    private Rides() {
    }

    /** Is this one of the rides (with a cabin)? */
    public static String kindOf(Entity vehicle) {
        if (vehicle instanceof CarEntity c && c.isLimo()) return "limo";
        if (vehicle instanceof Seated s) return s.rideKind();
        return null;
    }

    /** A ride with seats she can move between. */
    public interface Seated {
        String rideKind();

        void setHerBeside(boolean beside);

        boolean herBeside();
    }

    /** For a scene that needs a ride ("needs_ride"): null if you're both aboard (she hops in if she's close), or why not. */
    public static String check(String kind, GirlFriendEntity gf, ServerPlayer player) {
        Entity v = player.getVehicle();
        if (v == null || !kind.equals(kindOf(v))) return switch (kind) {
            case "limo" -> "Get in the back of a limo with her first (Limo Service Card).";
            case "jet" -> "Board a private jet with her first (Jet Charter Card).";
            case "train" -> "Get on a train with her first (at a station).";
            default -> "You need to be riding the " + kind + ".";
        };
        if (gf.getVehicle() != v) {
            if (gf.distanceTo(player) > 24 || v.getPassengers().size() >= maxSeats(v)) return "She needs to be aboard with you.";
            gf.teleportTo(v.getX(), v.getY(), v.getZ());
            if (!gf.startRiding(v, true, true)) return "She needs to be aboard with you.";
        }
        return null;
    }

    private static int maxSeats(Entity v) {
        return v instanceof CarEntity ? 2 : 4;
    }

    /** She moves to the seat beside you (true) or back across from you. */
    public static void seat(GirlFriendEntity gf, boolean beside) {
        Entity v = gf.getVehicle();
        if (v instanceof CarEntity c && c.isLimo()) c.setHerBeside(beside);
        else if (v instanceof Seated s) s.setHerBeside(beside);
    }

    /** Is she sitting across from you (facing back down the cabin) in a ride? */
    public static boolean across(Entity rider) {
        Entity v = rider.getVehicle();
        if (v instanceof CarEntity c && c.isLimo()) return !c.herBeside();
        if (v instanceof Seated s) return !s.herBeside();
        return false;
    }

    public static void sunroof(GirlFriendEntity gf, boolean open) {
        if (gf.getVehicle() instanceof CarEntity c && c.isLimo()) c.setSunroof(open);
    }
}
