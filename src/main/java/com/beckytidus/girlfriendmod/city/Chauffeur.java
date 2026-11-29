package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.command.Travel;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * "Let her drive": she slides into the driver's seat and takes you to your GPS mark through the city streets, keeping to
 * her lane, stopping at red lights and for anyone in the way. When you get there she pulls over and you swap back.
 * Get out (Shift) at any time to stop.
 */
public final class Chauffeur {
    /** For tests. */
    public static int trips, arrivals;

    private Chauffeur() {
    }

    private static GirlFriendEntity her(CarEntity car, ServerPlayer p) {
        for (Entity e : car.getPassengers()) if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) return g;
        for (GirlFriendEntity g : car.level().getEntitiesOfClass(GirlFriendEntity.class, car.getBoundingBox().inflate(12), g -> !(g instanceof FriendEntity) && g.isOwnedBy(p)))
            return g;
        return null;
    }

    /** Returns what to tell you. */
    public static String start(ServerPlayer p) {
        if (!(p.getVehicle() instanceof CarEntity car)) return "Get in a car with her first.";
        if (car.isTraffic() && car.trafficDriver().chauffeur) return "She's already driving~";
        var mark = Travel.GPS.get(p.getUUID());
        if (mark == null) return "Mark somewhere on your GPS first (📍 in the travel menu, K).";
        GirlFriendEntity g = her(car, p);
        if (g == null) return "She needs to be with you.";
        if (Traffic.grid(p.level().getServer()) == null) return "She only knows the city's streets: build a city first.";
        var d = Traffic.chauffeur(car, mark.x(), mark.z());
        if (d == null) return "Get onto one of the city's streets first.";
        // swap seats: her at the wheel, you beside her
        car.ejectPassengers();
        g.startRiding(car, true, true);
        p.startRiding(car, true, true);
        car.makeTraffic(d);
        trips++;
        g.say(g.pick("Buckle up, I'm driving~", "Sit back, handsome. I know the way.", "Ooh, my turn! Hands where I can see them.", "Next stop: " + mark.label().replaceAll("^[^A-Za-z]+", "") + "!"));
        return "She's driving you to " + mark.label().replaceAll("^[^A-Za-z]+", "") + ". Shift to get out any time.";
    }

    /** You're there: she pulls up, and you swap back so you're driving again. */
    public static void arrive(CarEntity car) {
        GirlFriendEntity g = null;
        ServerPlayer p = null;
        for (Entity e : car.getPassengers()) {
            if (e instanceof GirlFriendEntity gg && !(gg instanceof FriendEntity)) g = gg;
            if (e instanceof ServerPlayer sp) p = sp;
        }
        car.clearTraffic();
        arrivals++;
        if (p != null) {
            car.ejectPassengers();
            p.startRiding(car, true, true);
            if (g != null) g.startRiding(car, true, true);
            Travel.GPS.remove(p.getUUID());
            p.sendSystemMessage(Component.literal("📍 You're here. Back to you at the wheel.").withColor(0xFF7EB6), true);
        }
        if (g != null) g.say(g.pick("We're here~ Door to door service.", "Ta-da! And not a single scratch.", "Parked! You may now kiss the driver.", "Here we are. Was I good?"));
    }

    /** Stop (you got out, or she couldn't find the way). */
    public static void stop(CarEntity car, boolean youGotOut) {
        car.clearTraffic();
        for (Entity e : car.getPassengers())
            if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity))
                g.say(youGotOut ? g.pick("Hey! Where are you going?", "Okay, I'll wait here then~") : g.pick("Hmm, I don't know this way. You drive?", "I'm lost. Your turn~"));
    }
}
