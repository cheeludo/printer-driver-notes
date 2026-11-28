package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Her everyday routine at home: morning coffee, yoga, watering the plants, reading, tidying, music, phone calls with a
 * friend, cooking dinner, her journal, the sunset from the window. She walks to the right spot (the coffee machine, a
 * flower pot, the bookshelf...), plays the matching animation, sometimes says something, and shows what she's doing
 * ("June · watering the plants") when you look at her. Only when she isn't following you, in a scene or working.
 */
public final class Routine {
    /** One thing she does: when (day ticks, 0 = 6am), where (block names containing any of these, or "" = right here), how. */
    public record Activity(String id, String status, int from, int to, String[] blocks, int emote, int emoteTicks, int seconds, int weight) {
        boolean anywhere() {
            return blocks.length == 0;
        }
    }

    private static String[] at(String... names) {
        return names;
    }

    public static final List<Activity> ALL = List.of(
        new Activity("coffee", "having her morning coffee", 0, 5000, at("coffee", "kitchen_counter", "counter", "fridge", "stove", "cafe"), Emotes.SIP, 56, 14, 5),
        new Activity("yoga", "doing morning yoga", 0, 3500, at(), Emotes.YOGA, 70, 12, 2),
        new Activity("get_ready", "getting ready for the day", 0, 6000, at("vanity", "mirror", "dresser", "wardrobe"), Emotes.BRUSH_HAIR, 48, 12, 3),
        new Activity("plants", "watering the plants", 1000, 11000, at("potted_", "flower_pot", "planter", "plant", "flower_box"), Emotes.WATER_PLANTS, 60, 12, 4),
        new Activity("garden", "tending the garden", 1000, 10000, at("farmland"), Emotes.WATER_PLANTS, 60, 14, 2),
        new Activity("workout", "working out", 2000, 8000, at(), Emotes.JUMPING_JACKS, 48, 10, 1),
        new Activity("tidy", "tidying up", 3000, 12000, at("couch", "sofa", "rug", "carpet", "table", "shelf"), Emotes.SWEEP, 48, 14, 3),
        new Activity("read", "reading a book", 4000, 14500, at("bookshelf", "bookcase", "lectern", "armchair", "couch", "sofa", "beanbag"), Emotes.READ_BOOK, 80, 20, 4),
        new Activity("music", "listening to music", 5000, 13500, at("hifi", "amp", "speaker", "jukebox", "radio", "record"), Emotes.HEAD_BOB, 50, 14, 3),
        new Activity("phone", "scrolling on her phone", 0, 16000, at(), Emotes.PHONE_CHECK, 60, 10, 2),
        new Activity("call", "on the phone with a friend", 6000, 12500, at(), Emotes.PHONE_CALL, 70, 14, 2),
        new Activity("cook", "making dinner", 10500, 13000, at("stove", "oven", "cooktop", "smoker", "furnace", "kitchen"), Emotes.STIR, 40, 18, 5),
        new Activity("journal", "writing in her journal", 12000, 16500, at("desk", "lectern", "table", "nightstand"), Emotes.WRITE, 40, 14, 3),
        new Activity("sunset", "watching the sunset", 11500, 13300, at("glass", "window"), Emotes.LOOK_UP, 60, 14, 4),
        new Activity("sleepy", "getting sleepy", 14500, 18000, at("bed"), Emotes.RUB_EYES, 40, 8, 2)
    );

    private final LifeEvents life;
    private final GirlFriendEntity gf;
    private Activity doing;
    private BlockPos spot;
    private int walkTicks, doTicks;
    private boolean arrived;
    private long nextAt;
    private String lastId = "";

    public Routine(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    /** What she's doing right now ("" when nothing). */
    public String status() {
        return doing == null ? "" : doing.status();
    }

    public String id() {
        return doing == null ? "" : doing.id();
    }

    private boolean free() {
        return !gf.isFollowingOwner() && !gf.isInInteraction() && !gf.isSitting() && !gf.isSleeping() && !gf.isPassenger()
            && !life.isWatchingTv() && !life.busyWithHobby() && (!gf.isZoneWorking() || gf.getZoneJob() == GirlFriendEntity.JOB_LOUNGE);
    }

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (doing != null) {
            if (!free()) {
                stop();
                return;
            }
            step(level, owner, dist);
            return;
        }
        if (gf.tickCount % 100 != 37 || level.getGameTime() < nextAt || !free()) return;
        if (dist > 96 * 96 || gf.getRandom().nextInt(3) != 0) return;
        start(level, pick(level), dist);
    }

    /** Starts one activity now (also used by the tests). Returns false if there's nowhere to do it. */
    public boolean start(ServerLevel level, Activity a, double dist) {
        if (a == null) return false;
        BlockPos p = a.anywhere() ? gf.blockPosition() : find(level, a);
        if (p == null) return false;
        doing = a;
        spot = p;
        walkTicks = 0;
        doTicks = 0;
        arrived = a.anywhere();
        lastId = a.id();
        gf.setRoutineStatus(a.status());
        return true;
    }

    public void stop() {
        doing = null;
        spot = null;
        gf.setRoutineStatus("");
        nextAt = gf.level().getGameTime() + 900 + gf.getRandom().nextInt(1500);
    }

    private Activity pick(ServerLevel level) {
        long t = level.getOverworldClockTime() % 24000L;
        List<Activity> ok = new ArrayList<>();
        int total = 0;
        for (Activity a : ALL) {
            if (t < a.from() || t >= a.to() || a.id().equals(lastId)) continue;
            if (!a.anywhere() && find(level, a) == null) continue;
            if (a.id().equals("garden") && !level.canSeeSky(gf.blockPosition())) continue;
            ok.add(a);
            total += a.weight();
        }
        if (ok.isEmpty()) return null;
        int roll = gf.getRandom().nextInt(total);
        for (Activity a : ok) {
            roll -= a.weight();
            if (roll < 0) return a;
        }
        return ok.get(0);
    }

    private BlockPos find(ServerLevel level, Activity a) {
        return SceneActions.find(level, gf.blockPosition(), 12, st -> matches(st, a));
    }

    private static boolean matches(BlockState st, Activity a) {
        if (st.isAir()) return false;
        String path = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        for (String b : a.blocks()) if (path.contains(b)) return true;
        return false;
    }

    private void step(ServerLevel level, ServerPlayer owner, double dist) {
        if (!arrived) {
            walkTicks += 20;
            double d = gf.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            if (d < 2.6 * 2.6 || walkTicks > 120) {
                arrived = true;
                gf.getNavigation().stop();
            } else {
                if (walkTicks % 60 == 20 || !gf.getNavigation().isInProgress())
                    gf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.8);
                return;
            }
        }
        // there: face it, do the thing, now and then say something about it
        if (!doing.anywhere()) gf.getLookControl().setLookAt(spot.getX() + 0.5, spot.getY() + 0.6, spot.getZ() + 0.5);
        if (doTicks == 0 && dist < 16 * 16 && gf.getRandom().nextInt(2) == 0) {
            String line = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, owner).line("daily." + doing.id());
            if (!line.isEmpty()) gf.say(line);
        }
        if (gf.getEmoteTicks() <= 20) gf.triggerEmote(doing.emote(), doing.emoteTicks() + 20);
        doTicks += 20;
        if (doTicks >= doing.seconds() * 20) {
            if (doing.id().equals("journal")) life.diary(gf.pick("Quiet evening. Wrote a little about today.", "I wrote about us in my journal tonight. Just good things."));
            stop();
        }
    }
}
