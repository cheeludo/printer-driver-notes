package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The hospitals, police stations and fire stations do something. Walk into a hospital hurt (or sick) and the nurses
 * patch you up; walk into a police station wanted and you turn yourself in (the stars go, for a fine of emeralds if
 * you have them); walk into a fire station on fire and they hose you down. She has things to say about all of it.
 */
public final class Civic {
    public enum Kind { HOSPITAL, POLICE, FIRE }

    public record Zone(Kind kind, AABB box, String where) {
    }

    private static final Map<UUID, Long> LAST = new HashMap<>();
    public static int healed, surrendered, hosed;
    public static String lastLine = "";

    private Civic() {
    }

    /** Every civic building in the built districts (inside their walls, a little either side of the floors). */
    public static List<Zone> zones(MinecraftServer server) {
        List<Zone> out = new ArrayList<>();
        BlockPos d = Districts.origin(server, "downtown");
        if (d != null) {
            int b0 = Downtown.bx(0), b1 = Downtown.bx(1), b2 = Downtown.bx(2);
            out.add(zone(Kind.POLICE, d, b0 + 4, b0 + 4, b0 + 46, b0 + 28, 16, "downtown"));
            out.add(zone(Kind.HOSPITAL, d, b1 + 6, b0 + 4, b1 + 58, b0 + 36, 30, "downtown"));
            out.add(zone(Kind.FIRE, d, b2 + 6, b0 + 6, b2 + 46, b0 + 32, 12, "downtown"));
        }
        BlockPos i = Districts.origin(server, "industrial");
        if (i != null) {
            out.add(zone(Kind.POLICE, i, Industrial.BX[1] + 24, Industrial.BZ[1] + 14, Industrial.BX[1] + 66, Industrial.BZ[1] + 38, 16, "the industrial park"));
            out.add(zone(Kind.FIRE, i, Industrial.BX[2] + 22, Industrial.BZ[1] + 18, Industrial.BX[2] + 62, Industrial.BZ[1] + 44, 12, "the industrial park"));
            out.add(zone(Kind.HOSPITAL, i, Industrial.BX[1] + 26, Industrial.BZ[2] + 10, Industrial.BX[1] + 78, Industrial.BZ[2] + 42, 30, "the industrial park"));
        }
        BlockPos f = Districts.origin(server, "farmland");
        if (f != null) {
            out.add(zone(Kind.POLICE, f, 180, 318, 207, 337, 10, "Harvest Hollow"));
            out.add(zone(Kind.HOSPITAL, f, 212, 318, 239, 337, 10, "Harvest Hollow"));
            out.add(zone(Kind.FIRE, f, 248, 318, 281, 339, 10, "Harvest Hollow"));
        }
        return out;
    }

    private static Zone zone(Kind k, BlockPos o, int ax, int az, int bx, int bz, int h, String where) {
        return new Zone(k, new AABB(o.getX() + ax, o.getY(), o.getZ() + az, o.getX() + bx + 1, o.getY() + h, o.getZ() + bz + 1), where);
    }

    private static List<Zone> cache = List.of();
    private static long cacheAt = -1000;

    public static void forgetAll() {
        cache = List.of();
        cacheAt = -1000;
        LAST.clear();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7) return;
        if (server.getTickCount() - cacheAt > 200) {
            cache = zones(server);
            cacheAt = server.getTickCount();
        }
        if (cache.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() != server.overworld() || p.isSpectator()) continue;
            for (Zone z : cache) if (z.box.contains(p.position())) visit(p, z);
        }
    }

    /** What happens when you walk in (at most once a minute for each kind of help). */
    public static String visit(ServerPlayer p, Zone z) {
        long now = p.level().getGameTime();
        Long last = LAST.get(p.getUUID());
        switch (z.kind) {
            case HOSPITAL -> {
                boolean sick = false;
                for (MobEffectInstance e : p.getActiveEffects()) if (!e.getEffect().value().isBeneficial()) sick = true;
                if (p.getHealth() >= p.getMaxHealth() && !sick) return "fine";
                if (last != null && now - last < 1200) return "wait";
                LAST.put(p.getUUID(), now);
                p.setHealth(p.getMaxHealth());
                p.getActiveEffects().stream().filter(e -> !e.getEffect().value().isBeneficial()).map(MobEffectInstance::getEffect).toList().forEach(p::removeEffect);
                p.getFoodData().eat(6, 0.6f);
                healed++;
                p.sendSystemMessage(Component.literal("🏥 The nurses at the hospital in " + z.where + " patched you up.").withColor(0x8CF5E0), true);
                her(p, "*holds your hand the whole time* There. All better. Good boy for getting checked~", "You scared me! ...but you came straight here. Good boy.",
                    "The nurse said you'll live. I said I'll be the judge of that. *hugs you carefully*", "No more getting hurt, okay? Promise me. Good boy~");
                return "healed";
            }
            case POLICE -> {
                int stars = Wanted.stars(p);
                if (stars == 0) return "fine";
                int fine = stars * 4, paid = take(p, fine);
                Wanted.clear(p, "☆☆☆☆☆  You turned yourself in" + (paid > 0 ? " and paid " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(paid) + " emerald fine." : ". Community service it is."));
                surrendered++;
                her(p, "*sighs* You turned yourself in. That's... actually really mature. Good boy.", "Okay, we're square with the law. Let's go before you change your mind~",
                    "I'm proud of you. A little disappointed in the speeding. Mostly proud.", "Good boy for owning up~ *pats your head*");
                return "surrendered";
            }
            case FIRE -> {
                if (!p.isOnFire()) return "fine";
                p.clearFire();
                p.setRemainingFireTicks(0);
                hosed++;
                p.sendSystemMessage(Component.literal("🚒 The firefighters hosed you down.").withColor(0xFF9A6B), true);
                her(p, "YOU WERE ON FIRE. Why were you on fire?! Come here. *checks you over*", "Thank goodness for firefighters. And for you running straight here. Good boy~");
                return "hosed";
            }
        }
        return "fine";
    }

    private static int take(ServerPlayer p, int want) {
        int got = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && got < want; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.EMERALD)) continue;
            int t = Math.min(want - got, s.getCount());
            s.shrink(t);
            got += t;
        }
        return got;
    }

    private static void her(ServerPlayer p, String... lines) {
        GirlFriendEntity gf = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        if (gf == null || gf.distanceToSqr(p) > 40 * 40) return;
        lastLine = gf.pick(lines);
        gf.say(lastLine);
    }
}
