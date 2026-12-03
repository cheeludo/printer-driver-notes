package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * When she asks you something she walks right up to you, your camera turns to her, and a Yes / No prompt appears on
 * your screen (mouse free) so you can answer her face to face.
 */
public class Asks {
    private final GirlFriendEntity gf;
    private String question;
    private Runnable onYes, onNo;
    private int seq;
    private boolean shown;
    private int ticks;
    /** Ticks the question has waited because you were driving (or riding, flying...). */
    private int waited;
    /** Questions held back while you were in a vehicle (for tests). */
    public static int heldForRide;
    /** How long a question waits for you to get out before she lets it go (two minutes). */
    public static final int RIDE_WAIT = 2400;

    /** You're driving, flying, riding or sitting in something: no prompts on your screen (it would take the controls). */
    public static boolean riding(ServerPlayer owner) {
        return owner != null && owner.isPassenger();
    }

    public Asks(GirlFriendEntity gf) {
        this.gf = gf;
    }

    /** The current question's number (answer(owner, seq, yes) needs it). */
    public int seq() {
        return seq;
    }

    public boolean busy() {
        return question != null;
    }

    /** Ask the owner a yes/no question. Returns false if she's already asking something. */
    public boolean ask(ServerPlayer owner, String question, Runnable onYes, Runnable onNo) {
        if (this.question != null || owner == null) return false;
        this.question = question;
        this.onYes = onYes;
        this.onNo = onNo;
        this.seq++;
        this.shown = false;
        this.ticks = 0;
        this.waited = 0;
        if (!riding(owner)) gf.getNavigation().moveTo(owner, 1.1);
        return true;
    }

    /** Ask right away (she's already next to you, e.g. cuddling in bed). */
    public boolean askNow(ServerPlayer owner, String question, Runnable onYes, Runnable onNo) {
        if (!ask(owner, question, onYes, onNo)) return false;
        if (riding(owner)) return true; // (asked once you're out)
        gf.getNavigation().stop();
        shown = true;
        ticks = 0;
        ServerPlayNetworking.send(owner, new PhonePayloads.Ask(gf.getId(), seq, question));
        return true;
    }

    public void tick() {
        if (question == null || !(gf.getOwner() instanceof ServerPlayer owner)) return;
        if (shown && riding(owner)) {
            // you got in while it was up: take it off your screen, ask again when you're out
            ServerPlayNetworking.send(owner, new PhonePayloads.Ask(gf.getId(), seq, "__close__"));
            shown = false;
            ticks = 0;
        }
        if (!shown && riding(owner)) {
            // in a car / plane / on a horse: it waits until you're out (and goes away if that takes too long)
            if (waited++ == 0) heldForRide++;
            if (waited > RIDE_WAIT) cancel(owner, true);
            return;
        }
        ticks++;
        if (owner.level() != gf.level() || gf.isInInteraction() && !shown) {
            if (ticks > 40) cancel(owner, false);
            return;
        }
        double d = gf.distanceToSqr(owner);
        if (!shown) {
            if (d > 2.4 * 2.4) {
                if (ticks % 10 == 0) gf.getNavigation().moveTo(owner, 1.1);
                if (ticks > 160 && d < 40 * 40) {
                    // she rushes over
                    var look = owner.getLookAngle();
                    gf.teleportTo(owner.getX() + look.x * 1.6, owner.getY(), owner.getZ() + look.z * 1.6);
                } else if (ticks > 400) {
                    cancel(owner, false);
                }
                return;
            }
            gf.getNavigation().stop();
            shown = true;
            ticks = 0;
            gf.triggerEmote(Emotes.BEG, 60);
            ServerPlayNetworking.send(owner, new PhonePayloads.Ask(gf.getId(), seq, question));
        }
        if (!gf.isInInteraction()) {
            gf.getLookControl().setLookAt(owner);
            if (d > 3.5 * 3.5 && ticks % 10 == 0) gf.getNavigation().moveTo(owner, 1.0);
        }
        if (ticks > 1200) answer(owner, seq, false); // a minute without an answer
    }

    public void answer(ServerPlayer owner, int seq, boolean yes) {
        if (question == null || seq != this.seq) return;
        Runnable r = yes ? onYes : onNo;
        question = null;
        onYes = onNo = null;
        if (r != null) r.run();
    }

    /** Answered some other way (chat), or no longer relevant: close the prompt. */
    public void cancel(ServerPlayer owner, boolean silent) {
        if (question == null) return;
        boolean wasShown = shown;
        question = null;
        onYes = onNo = null;
        if (wasShown && owner != null) ServerPlayNetworking.send(owner, new PhonePayloads.Ask(gf.getId(), seq, "__close__"));
    }
}
