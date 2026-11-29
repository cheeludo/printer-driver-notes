package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.block.CustomsPadBlock;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeColor;

/** What the Pink Customs menu asks for: a new paint job, neon underglow, or a different horn. */
public final class Customs {
    /** For tests. */
    public static int jobs;

    private Customs() {
    }

    /** Applies one change; returns what to tell you. */
    public static String apply(ServerPlayer player, String what, String value) {
        if (!(player.getVehicle() instanceof CarEntity car)) return "Drive a car onto the Pink Customs pad first.";
        if (!player.getAbilities().instabuild && !CustomsPadBlock.near(player.level(), car.blockPosition())) return "Park on the Pink Customs pad first.";
        String done;
        switch (what) {
            case "paint" -> {
                DyeColor c = DyeColor.byName(value, null);
                if (c == null) return "Unknown colour.";
                car.setColor(c);
                done = "Fresh paint: " + c.getSerializedName().replace('_', ' ') + ".";
                if (Wanted.respray(player)) done += " The cops have lost you.";
                player.level().playSound(null, car.blockPosition(), SoundEvents.DYE_USE, SoundSource.NEUTRAL, 1f, 1f);
            }
            case "underglow" -> {
                if (value.equals("off")) {
                    car.setUnderglow(-1);
                    done = "Underglow off.";
                } else {
                    DyeColor c = DyeColor.byName(value, null);
                    if (c == null) return "Unknown colour.";
                    car.setUnderglow(c.getId());
                    done = "Neon underglow: " + c.getSerializedName().replace('_', ' ') + ".";
                }
                player.level().playSound(null, car.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.6f, 1.6f);
            }
            case "horn" -> {
                int h;
                try {
                    h = Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    return "Unknown horn.";
                }
                car.setHorn(h);
                car.honk();
                done = "Horn: " + CarEntity.HORNS[car.getHorn()] + ".";
            }
            default -> {
                return "Paint, underglow or horn?";
            }
        }
        jobs++;
        // she has opinions (if she's in the car)
        for (var e : car.getPassengers())
            if (e instanceof GirlFriendEntity g && g.getRandom().nextInt(2) == 0)
                g.say(switch (what) {
                    case "paint" -> g.pick("Ooh, I love this colour on it.", "It's like a whole new car!", "Pretty. Like me~");
                    case "underglow" -> g.pick("Neon! We're going to look SO good at night.", "Underglow! Okay, now we're famous.", "It glows! I love it.");
                    default -> g.pick("Hehe, beep beep~", "That horn is so you.", "Do it again!");
                });
        return done;
    }
}
