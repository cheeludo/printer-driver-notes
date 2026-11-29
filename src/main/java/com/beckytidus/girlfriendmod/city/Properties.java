package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.command.GirlFriendCommand;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Buy the city's businesses with emeralds (/girlfriend properties, or the button in the travel menu): the gas station,
 * Pink Customs, the beach bar, the Night Heart Club and the casino. Each one pays you emeralds every morning (handed to
 * you when you're around; saved up while you're away). She is very impressed.
 */
public final class Properties {
    public record Biz(String id, String name, int price, int income) {
    }

    public static final Biz[] ALL = {new Biz("gas", "Gas station", 20, 3), new Biz("customs", "Pink Customs", 30, 4), new Biz("beach", "Beach bar", 30, 5),
        new Biz("club", "Night Heart Club", 45, 7), new Biz("casino", "Casino", 80, 12)};
    private static final Map<UUID, Set<String>> OWNED = new HashMap<>();
    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    private static long lastDay = -1;
    private static Path loadedFrom;
    /** For tests. */
    public static int bought, paydays;

    private Properties() {
    }

    static Biz biz(String id) {
        for (Biz b : ALL) if (b.id().equals(id)) return b;
        return null;
    }

    public static Set<String> owned(ServerPlayer p) {
        load(p.level().getServer());
        return OWNED.getOrDefault(p.getUUID(), Set.of());
    }

    /** Whether it's been built in this world (you can only buy what's there). */
    static boolean built(MinecraftServer server, String id) {
        var place = CityLife.place(server);
        return switch (id) {
            case "gas" -> place != null && place.span() > 0;
            case "customs" -> Garage.load(server) != null;
            case "beach" -> Marina.load(server) != null;
            case "club" -> Club.load(server) != null;
            case "casino" -> place != null && place.casino() != null;
            default -> false;
        };
    }

    static int emeralds(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Items.EMERALD)) n += s.getCount();
            else if (s.is(Items.EMERALD_BLOCK)) n += s.getCount() * 9;
        }
        return n;
    }

    /** Takes {@code n} emeralds (breaking emerald blocks for change). */
    static void take(ServerPlayer p, int n) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.EMERALD)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(Items.EMERALD_BLOCK)) continue;
            while (n > 0 && !s.isEmpty()) {
                s.shrink(1);
                int change = 9 - Math.min(9, n);
                n -= Math.min(9, n);
                if (change > 0) give(p, change);
            }
        }
        inv.setChanged();
    }

    static void give(ServerPlayer p, int n) {
        while (n > 0) {
            int c = Math.min(64, n);
            ItemStack em = new ItemStack(Items.EMERALD, c);
            if (!p.getInventory().add(em)) p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), em);
            n -= c;
        }
    }

    /** Buys one. Returns what to tell you. */
    public static String buy(ServerPlayer p, String id) {
        MinecraftServer server = p.level().getServer();
        load(server);
        Biz b = biz(id);
        if (b == null) return "There's no business called that.";
        Set<String> mine = OWNED.computeIfAbsent(p.getUUID(), u -> new LinkedHashSet<>());
        if (mine.contains(id)) return "You already own the " + b.name() + ".";
        if (!built(server, id)) return "There's no " + b.name() + " in this world yet.";
        int have = emeralds(p);
        if (!p.getAbilities().instabuild && have < b.price()) return "The " + b.name() + " costs " + b.price() + " emeralds; you have " + have + ".";
        if (!p.getAbilities().instabuild) take(p, b.price());
        mine.add(id);
        bought++;
        save(server);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.2f);
        GirlFriendEntity g = GirlFriendCommand.findMine(p);
        if (g != null && g.distanceTo(p) < 32) g.say(switch (id) {
            case "club" -> g.pick("We own a NIGHTCLUB?! I'm telling everyone.", "Our club! VIP section, forever~");
            case "casino" -> g.pick("We own the CASINO? The house always wins... and we're the house!", "A casino mogul. My boyfriend. Wow.");
            case "beach" -> g.pick("Our own beach bar! Free piña coladas for me, right?", "Sunsets and a bar. Best purchase ever.");
            case "customs" -> g.pick("Pink Customs is OURS? It's literally pink. I love it.", "Free paint jobs forever~");
            default -> g.pick("A gas station! ...Okay, it's a start. Slushies for life!", "Business owner! I'm so proud of you.");
        });
        if (g != null) com.beckytidus.girlfriendmod.phone.PhoneServer.postFromHer(g, p, "Guess who owns the " + b.name() + " now? 🏢✨");
        return "🏢 You bought the " + b.name() + " for " + b.price() + " emeralds. It pays " + b.income() + " emeralds every morning.";
    }

    /** The list in chat, with a [Buy] link on each. */
    public static void list(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Set<String> mine = owned(p);
        int income = 0;
        for (String id : mine) income += biz(id) == null ? 0 : biz(id).income();
        p.sendSystemMessage(Component.literal("🏢 Properties  (you have " + emeralds(p) + " emeralds" + (income > 0 ? ", earning " + income + " a day" : "") + ")").withColor(0xFF7EB6));
        for (Biz b : ALL) {
            boolean own = mine.contains(b.id()), there = built(server, b.id());
            MutableComponent line = Component.literal("  " + b.name()).withStyle(s -> s.withColor(own ? 0x8CF5A0 : there ? 0xFFFFFF : 0x9A8FA0));
            line.append(Component.literal("  " + (own ? "owned · +" + b.income() + "/day" : there ? b.price() + " emeralds · +" + b.income() + "/day" : "not built yet"))
                .withStyle(s -> s.withColor(0xA99BB0)));
            if (!own && there) {
                String cmd = "/girlfriend buy " + b.id();
                line.append(Component.literal("  [Buy]").withStyle(s -> s.withColor(0xFFE08A).withClickEvent(new ClickEvent.RunCommand(cmd))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("Buy the " + b.name() + " for " + b.price() + " emeralds")))));
            }
            p.sendSystemMessage(line);
        }
    }

    // ---------------------------------------------------------------- paydays

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 200 != 17) return;
        load(server);
        long day = com.beckytidus.girlfriendmod.util.GameCalendar.day(server.overworld());
        if (lastDay < 0) {
            lastDay = day;
            save(server);
        } else if (day > lastDay) {
            payday(server, (int) Math.min(7, day - lastDay));
            lastDay = day;
            save(server);
        }
        // hand over anything saved up for someone who's back
        if (!PENDING.isEmpty()) for (ServerPlayer p : server.getPlayerList().getPlayers()) handOver(p);
    }

    /** Every business pays its owner (for {@code days} days). Public for tests. */
    public static void payday(MinecraftServer server, int days) {
        load(server);
        paydays++;
        for (var e : OWNED.entrySet()) {
            int total = 0;
            for (String id : e.getValue()) {
                Biz b = biz(id);
                if (b != null) total += b.income() * days;
            }
            if (total > 0) PENDING.merge(e.getKey(), total, Integer::sum);
        }
        save(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) handOver(p);
    }

    private static void handOver(ServerPlayer p) {
        Integer n = PENDING.remove(p.getUUID());
        if (n == null || n <= 0) return;
        give(p, n);
        save(p.level().getServer());
        p.sendSystemMessage(Component.literal("💰 Your businesses made " + n + " emeralds.").withColor(0x8CF5A0));
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.0f);
    }

    // ---------------------------------------------------------------- saving

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_properties.txt");
    }

    static void load(MinecraftServer server) {
        Path f = file(server);
        if (f.equals(loadedFrom)) return;
        loadedFrom = f;
        OWNED.clear();
        PENDING.clear();
        lastDay = -1;
        try {
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f)) {
                if (line.startsWith("day=")) {
                    lastDay = Long.parseLong(line.substring(4).trim());
                    continue;
                }
                String[] p = line.split("\\|", -1);
                if (p.length < 3) continue;
                UUID u = UUID.fromString(p[0]);
                Set<String> s = new LinkedHashSet<>();
                for (String id : p[1].split(",")) if (biz(id) != null) s.add(id);
                if (!s.isEmpty()) OWNED.put(u, s);
                int pend = Integer.parseInt(p[2].trim());
                if (pend > 0) PENDING.put(u, pend);
            }
        } catch (Exception ignored) {
        }
    }

    static void save(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        out.add("day=" + lastDay);
        Set<UUID> all = new LinkedHashSet<>(OWNED.keySet());
        all.addAll(PENDING.keySet());
        for (UUID u : all)
            out.add(u + "|" + String.join(",", OWNED.getOrDefault(u, Set.of())) + "|" + PENDING.getOrDefault(u, 0));
        try {
            Files.write(file(server), out);
        } catch (Exception ignored) {
        }
    }

    /** For tests: forget the cached copy and read the file again. */
    public static void reload() {
        loadedFrom = null;
    }
}
