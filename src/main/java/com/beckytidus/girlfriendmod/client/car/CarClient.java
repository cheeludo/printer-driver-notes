package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.world.entity.Entity;

/** The car on the client: its renderer, and which animation the people in it play (driving / riding along). */
@Environment(EnvType.CLIENT)
public final class CarClient {
    private CarClient() {
    }

    public static void register() {
        EntityRendererRegistry.register(EntityRegistry.CAR, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.SPORTS_CAR, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.VAN, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.SEMI, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.TRACTOR, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.LIMO, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.PRIVATE_JET, com.beckytidus.girlfriendmod.client.ride.PrivateJetRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.TRAIN_CAR, com.beckytidus.girlfriendmod.client.ride.TrainRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.MUSCLE_CAR, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.GT_CAR, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.CAR_HAULER, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.WIDEBODY, CarRenderer::new);
        EntityRendererRegistry.register(EntityRegistry.FORMULA, CarRenderer::new);
    }

    /** The animation for someone sitting in a car (null = not in one): the driver steers, the passenger rides along. */
    public static String seatAnimation(Entity who, boolean girlfriend) {
        if (who.getVehicle() instanceof com.beckytidus.girlfriendmod.ride.Rides.Seated seated)
            return girlfriend ? (seated.herBeside() ? "couch_sit_gf" : "limo_sit_gf") : seated.herBeside() ? "couch_sit_player" : "limo_sit_player";
        if (!(who.getVehicle() instanceof CarEntity car)) return null;
        if (car.isLimo()) return girlfriend ? (car.herBeside() ? "couch_sit_gf" : "limo_sit_gf") : car.herBeside() ? "couch_sit_player" : "limo_sit_player";
        if (car.isDriveIn()) return girlfriend ? "couch_relax_gf" : car.getControllingPassenger() == who ? "couch_sit_player" : "car_ride_player"; // snuggled up for the movie
        if (girlfriend) {
            long t = who.level().getOverworldClockTime() % 24000;
            return t > 14000 && t < 22500 ? "couch_relax_gf" : "car_ride_gf"; // late at night she dozes on your shoulder
        }
        return car.getControllingPassenger() == who ? (Math.abs(car.steer) > 0.1f ? (car.steer > 0 ? "car_steer_left_player" : "car_steer_right_player") : "car_drive_player") : "car_ride_player";
    }
}
