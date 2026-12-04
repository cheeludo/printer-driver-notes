package com.beckytidus.girlfriendmod.ride;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.HeliEntity;
import com.beckytidus.girlfriendmod.entity.JetEntity;
import com.beckytidus.girlfriendmod.entity.PrivateJetEntity;
import com.beckytidus.girlfriendmod.entity.SkyPlaneEntity;
import com.beckytidus.girlfriendmod.entity.TrainCarEntity;
import net.minecraft.world.entity.Entity;

/**
 * Seats in the mod's cars, jets, planes and trains sit out past the vehicle's own hitbox (the cockpit is up front),
 * so with the nose against a wall or a low ceiling a rider's head can be "inside" a block. Nobody suffocates in
 * their seat: in-wall damage is ignored while riding one of them.
 */
public final class SeatSafety {
    private SeatSafety() {
    }

    /** For tests: in-wall hits stopped so far. */
    public static int stopped;

    /** Is this vehicle one of ours (a seat that keeps its rider safe from walls)? */
    public static boolean ours(Entity vehicle) {
        return vehicle instanceof JetEntity || vehicle instanceof CarEntity || vehicle instanceof HeliEntity
            || vehicle instanceof PrivateJetEntity || vehicle instanceof SkyPlaneEntity || vehicle instanceof TrainCarEntity;
    }

    /** Should this hit be ignored? (in-wall damage to someone riding one of our vehicles) */
    public static boolean ignore(Entity hurt, boolean inWall) {
        if (!inWall || hurt == null || !ours(hurt.getVehicle())) return false;
        stopped++;
        return true;
    }
}
