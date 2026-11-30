package com.beckytidus.girlfriendmod.ride;

import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.entity.PrivateJetEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Charter a private jet: the Jet Charter Card (or /girlfriend jet) brings one in beside you. Board it (she sits across
 * from you), pick a place from the list in chat (or it takes your GPS mark), and the pilot does the rest: the
 * take-off run, the climb above the clouds, the cruise, the descent and the landing right at the place. Champagne
 * at cruising height (the jet night: jet_night.json). Get out and, a minute later, it leaves.
 */
public final class PrivateJet {
    /** For tests. */
    public static int called, takeoffs, landings, offered, leftEmpty;
    public static int waitTicks = 1200, offerAfter = 400;
    /** Cruising speed (blocks a tick) and height above where it took off. */
    public static double cruiseSpeed = 1.4, cruiseHeight = 110;

    private PrivateJet() {
    }

    static GirlFriendEntity her(Entity v) {
        for (Entity e : v.getPassengers()) if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) return g;
        return null;
    }

    static ServerPlayer you(Entity v) {
        for (Entity e : v.getPassengers()) if (e instanceof ServerPlayer sp) return sp;
        return null;
    }

    public static PrivateJetEntity yours(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return null;
        for (PrivateJetEntity j : level.getEntitiesOfClass(PrivateJetEntity.class, p.getBoundingBox().inflate(256), j -> p.getUUID().equals(j.hiredBy))) return j;
        return null;
    }

    /** Where it can take you: every place with an arrival spot (the same list as the travel map). */
    public static List<Object[]> places(ServerPlayer p) {
        List<Object[]> out = new ArrayList<>(com.beckytidus.girlfriendmod.city.FastTravel.arrivals(p));
        out.removeIf(o -> ((BlockPos) o[1]).distSqr(p.blockPosition()) < 300 * 300); // (not where you already are)
        return out;
    }

    public static String call(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return "";
        if (p.getVehicle() instanceof PrivateJetEntity) return "You're already aboard~";
        PrivateJetEntity old = yours(p);
        if (old != null) old.discard();
        // beside you (to your left), nose the way you're looking, on the ground
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 at = p.position().add(new Vec3(look.z, 0, -look.x).scale(6));
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
        double y = Math.abs(top.getY() - p.getY()) <= 4 ? top.getY() : p.getY();
        PrivateJetEntity jet = new PrivateJetEntity(EntityRegistry.PRIVATE_JET, level);
        jet.snapTo(at.x, y, at.z, p.getYRot(), 0);
        jet.setYRot(p.getYRot());
        jet.hiredBy = p.getUUID();
        jet.setPhase(PrivateJetEntity.PARKED);
        level.addFreshEntity(jet);
        level.playSound(null, jet.getX(), jet.getY(), jet.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, 0.4f, 0.6f);
        called++;
        GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        if (g != null && g.distanceTo(p) < 24)
            g.say(g.pick("A PRIVATE JET?! *shakes your arm* Is this real? This is real!", "Okay. Okay. I need a minute. *fans herself* A JET.", "*gasps* Where are we going?! Anywhere? ANYWHERE?"));
        return "✈ Your private jet is ready. Right-click it to board, then pick where to fly in chat.";
    }

    /** The list of places in chat, each one clickable. */
    public static void offerPlaces(ServerPlayer p) {
        List<Object[]> list = places(p);
        p.sendSystemMessage(Component.literal("✈ Where to? (click one)").withColor(0xE8D9B0));
        if (list.isEmpty()) {
            p.sendSystemMessage(Component.literal("  No other places built yet: mark a spot on your GPS, or it'll take you on a scenic flight.").withStyle(ChatFormatting.GRAY));
            return;
        }
        MutableComponent line = Component.literal("  ");
        List<Object[]> all = com.beckytidus.girlfriendmod.city.FastTravel.arrivals(p);
        for (Object[] o : list) {
            int i = all.indexOf(o);
            for (int k = 0; k < all.size(); k++) if (all.get(k)[0].equals(o[0])) i = k;
            String cmd = "/girlfriend privatejet go " + i;
            line.append(Component.literal("[" + o[0] + "] ").withColor(0x9CC8FF).withStyle(st -> st.withClickEvent(new ClickEvent.RunCommand(cmd))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Fly to " + o[0])))));
        }
        p.sendSystemMessage(line);
    }

    /** Sets where it's flying (place number i in the list), and off it goes. Returns what to tell you. */
    public static String go(ServerPlayer p, int i) {
        if (!(p.getVehicle() instanceof PrivateJetEntity jet)) return "Board your jet first.";
        List<Object[]> all = com.beckytidus.girlfriendmod.city.FastTravel.arrivals(p);
        if (i < 0 || i >= all.size()) return "That place isn't on the list.";
        Object[] o = all.get(i);
        BlockPos b = (BlockPos) o[1];
        return goTo(jet, p, (String) o[0], b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
    }

    public static String goTo(PrivateJetEntity jet, ServerPlayer p, String name, double x, double y, double z) {
        jet.tx = x;
        jet.tz = z;
        jet.landY = y;
        jet.dest = name;
        jet.hasDest = true;
        if (jet.phase() == PrivateJetEntity.PARKED || jet.phase() == PrivateJetEntity.LANDED) {
            jet.startY = jet.getY();
            jet.cruiseY = Math.min(300, (Double.isNaN(y) ? jet.getY() : Math.max(jet.getY(), y)) + cruiseHeight);
            jet.setPhase(PrivateJetEntity.TAKEOFF);
            jet.speed = 0;
            jet.vy = 0;
            takeoffs++;
            GirlFriendEntity g = her(jet);
            if (g != null) g.say(g.pick("*grabs the armrest* Here we go here we go here we go~", "*squeezes your hand* Take-off is my favourite part!", "Bye, ground! See you in " + name + "!"));
        } else if (jet.phase() == PrivateJetEntity.DESCENT || jet.phase() == PrivateJetEntity.FINAL) jet.setPhase(PrivateJetEntity.CLIMB);
        p.sendSystemMessage(Component.literal("✈ \"Ladies and gentlemen, next stop " + name + ". Sit back and enjoy.\"").withColor(0xE8D9B0));
        return "Flying to " + name + ".";
    }

    /** Every tick (server). */
    public static void tick(PrivateJetEntity jet) {
        if (!(jet.level() instanceof ServerLevel level)) return;
        ServerPlayer p = you(jet);
        GirlFriendEntity g = her(jet);
        if (p == null && !jet.flying()) {
            jet.aboard = 0;
            if (jet.hiredBy != null && ++jet.idle >= waitTicks) {
                if (g != null) g.stopRiding();
                leftEmpty++;
                jet.discard();
            }
            return;
        }
        jet.idle = 0;
        if (p != null) {
            jet.aboard++;
            if (g == null && jet.aboard % 10 == 1 && !jet.flying()) {
                GirlFriendEntity mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
                if (mine != null && mine.distanceTo(jet) < 24 && !mine.isInInteraction() && mine.getVehicle() == null && jet.getPassengers().size() < 2) {
                    mine.teleportTo(jet.getX(), jet.getY() + 1, jet.getZ());
                    if (mine.startRiding(jet, true, true)) {
                        g = mine;
                        g.say(g.pick("*sinks into the chair across from you* Leather. Real leather. I'm never leaving.", "There's a BAR. On a PLANE. *looks at you* Marry me. Kidding! ...Unless?",
                            "*presses her face to the window* Okay I'm calm. I'm so calm."));
                    }
                }
            }
            if (jet.aboard == 20 && !jet.hasDest) {
                var mark = com.beckytidus.girlfriendmod.command.Travel.GPS.get(p.getUUID());
                if (mark != null) goTo(jet, p, mark.label().replaceAll("^[^A-Za-z]+", ""), mark.x(), Double.NaN, mark.z());
                else offerPlaces(p);
            }
            // nothing picked after a while: a scenic flight (out over the world and back)
            if (jet.aboard == 600 && !jet.hasDest && !jet.flying()) {
                Vec3 out = jet.position().add(Vec3.directionFromRotation(0, jet.getYRot()).scale(1200));
                goTo(jet, p, "the countryside", out.x, Double.NaN, out.z);
            }
            if (g != null && jet.aboard >= offerAfter && jet.phase() == PrivateJetEntity.CRUISE && !jet.offered && !g.isInInteraction() && !g.asks().busy()) {
                jet.offered = true;
                offered++;
                final GirlFriendEntity hr = g;
                hr.asks().askNow(p, hr.pick("*kicks her shoes off and holds up two glasses* Champagne at thirty thousand feet? 🥂", "We're above the CLOUDS. That deserves a toast, right? Right.",
                    "*pops up from her seat* I found the champagne! Don't ask where. Want some?"), () -> {
                    String why = date(p);
                    if (why != null) p.sendSystemMessage(Component.literal(why).withColor(0xE8D9B0), true);
                }, () -> hr.say(hr.pick("Okay~ I'll just enjoy the view then. *the view is you*", "Later then. *curls up in her seat*")));
            }
        }
        if (jet.flying()) flight(jet, level, p, g);
    }

    /** The pilot: take-off, climb, cruise, descent, landing. */
    private static void flight(PrivateJetEntity jet, ServerLevel level, ServerPlayer p, GirlFriendEntity g) {
        double dx = jet.tx - jet.getX(), dz = jet.tz - jet.getZ(), dist = Math.hypot(dx, dz);
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        int ph = jet.phase();
        switch (ph) {
            case PrivateJetEntity.TAKEOFF -> {
                // the run: faster and faster, then the nose comes up
                jet.speed = Math.min(1.0, jet.speed + 0.025);
                turn(jet, want, 1.2f);
                jet.vy = jet.speed > 0.55 ? Math.min(0.32, jet.vy + 0.02) : 0;
                if (jet.getY() > jet.startY + 14) jet.setPhase(PrivateJetEntity.CLIMB);
            }
            case PrivateJetEntity.CLIMB -> {
                jet.speed = Math.min(cruiseSpeed, jet.speed + 0.01);
                turn(jet, want, 1.2f);
                jet.vy = jet.getY() < jet.cruiseY ? 0.38 : 0;
                if (jet.getY() >= jet.cruiseY) {
                    jet.vy = 0;
                    jet.setPhase(PrivateJetEntity.CRUISE);
                    if (p != null) p.sendSystemMessage(Component.literal("✈ \"We've reached our cruising altitude. The bar is open.\"").withColor(0xE8D9B0), true);
                }
                if (dist < descentStart(jet)) jet.setPhase(PrivateJetEntity.DESCENT);
            }
            case PrivateJetEntity.CRUISE -> {
                jet.speed = Math.min(cruiseSpeed, jet.speed + 0.01);
                turn(jet, want, 0.8f);
                jet.vy = 0;
                if (dist < descentStart(jet)) {
                    jet.setPhase(PrivateJetEntity.DESCENT);
                    if (p != null) p.sendSystemMessage(Component.literal("✈ \"We're beginning our descent into " + jet.dest + ".\"").withColor(0xE8D9B0), true);
                }
            }
            case PrivateJetEntity.DESCENT -> {
                turn(jet, want, 1.5f);
                jet.speed = Math.max(0.8, jet.speed - 0.005);
                double ground = landHeight(jet, level);
                double ticks = Math.max(1, (dist - 60) / jet.speed);
                jet.vy = Math.max(-0.7, Math.min(0, (ground + 8 - jet.getY()) / ticks));
                if (dist < 70) jet.setPhase(PrivateJetEntity.FINAL);
            }
            case PrivateJetEntity.FINAL -> {
                turn(jet, want, 3f);
                double ground = landHeight(jet, level);
                jet.speed = Math.max(0.22, Math.min(jet.speed, 0.3 + dist * 0.01));
                double ticks = Math.max(1, dist / jet.speed);
                jet.vy = Math.max(-0.5, (ground - jet.getY()) / ticks);
                if (dist < 1.5 || jet.getY() <= ground + 0.05 && dist < 8) {
                    // touchdown: down on its wheels, roll to a stop
                    jet.setPos(jet.getX(), ground, jet.getZ());
                    jet.speed = 0;
                    jet.vy = 0;
                    jet.setDeltaMovement(Vec3.ZERO);
                    jet.setXRot(0);
                    jet.setPhase(PrivateJetEntity.LANDED);
                    jet.hasDest = false;
                    landings++;
                    level.playSound(null, jet.getX(), jet.getY(), jet.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.2f, 0.6f);
                    if (p != null) p.sendSystemMessage(Component.literal("✈ \"Welcome to " + jet.dest + ".\" Shift to get out, or pick somewhere else to fly.").withColor(0xE8D9B0), true);
                    if (g != null) g.say(g.pick("*claps* The pilot's amazing. Tip the pilot!", "We're here! Can we fly home the long way?", "*stretches* Best flight of my LIFE."));
                    if (p != null) offerPlaces(p);
                    return;
                }
            }
            default -> {
            }
        }
        jet.fly();
    }

    private static double landHeight(PrivateJetEntity jet, ServerLevel level) {
        if (Double.isNaN(jet.landY)) {
            int x = (int) Math.floor(jet.tx), z = (int) Math.floor(jet.tz);
            if (level.hasChunk(x >> 4, z >> 4)) jet.landY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            else return jet.getY() - 20; // (not loaded yet: keep coming down gently)
        }
        return jet.landY;
    }

    /** How far out it starts coming down (a gentle glide: about four blocks along for every one down). */
    private static double descentStart(PrivateJetEntity jet) {
        double drop = jet.getY() - (Double.isNaN(jet.landY) ? jet.startY : jet.landY);
        return Math.max(160, drop * 4.5 + 120);
    }

    private static void turn(PrivateJetEntity jet, float want, float rate) {
        float y = net.minecraft.util.Mth.approachDegrees(jet.getYRot(), want, rate);
        jet.setYRot(y);
        jet.setYBodyRot(y);
        jet.setYHeadRot(y);
    }

    /** The jet night (champagne above the clouds). Null if it started, or why not. */
    public static String date(ServerPlayer p) {
        if (!(p.getVehicle() instanceof PrivateJetEntity jet)) return "Board a private jet with her first (Jet Charter Card).";
        GirlFriendEntity g = her(jet);
        if (g == null) {
            GirlFriendEntity mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (mine == null || mine.distanceTo(jet) > 24 || jet.getPassengers().size() >= 2) return "She needs to be aboard with you.";
            mine.teleportTo(jet.getX(), jet.getY() + 1, jet.getZ());
            mine.startRiding(jet, true, true);
            g = mine;
        }
        var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("jet_night");
        if (def == null) return "Missing scene.";
        return g.startInteraction(p, def, true);
    }
}
