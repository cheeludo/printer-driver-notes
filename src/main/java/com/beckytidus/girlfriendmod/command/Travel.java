package com.beckytidus.girlfriendmod.command;

import com.beckytidus.girlfriendmod.city.AirportBuilder;
import com.beckytidus.girlfriendmod.city.CityBuilder;
import com.beckytidus.girlfriendmod.city.CityLife;
import com.beckytidus.girlfriendmod.entity.Valet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Everywhere you can go in one click (she comes along): your home, the city, the penthouse, the casino, the airport,
 * plus calling your car or jet over. Shown in the travel menu (K) and as clickable chat links (/girlfriend travel).
 */
public final class Travel {
    /** One row: what to run, what it says, whether it exists yet, and a short note (distance or what clicking builds). */
    public record Spot(String command, String label, boolean ready, String note, double x, double z) {
        Spot(String command, String label, boolean ready, String note) {
            this(command, label, ready, note, Double.NaN, Double.NaN);
        }

        boolean placed() {
            return ready && !Double.isNaN(x);
        }
    }

    private Travel() {
    }

    private static String far(ServerPlayer p, double x, double z) {
        int d = (int) Math.hypot(x - p.getX(), z - p.getZ());
        return d < 1000 ? d + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000.0);
    }

    public static List<Spot> spots(ServerPlayer p) {
        var server = p.level().getServer();
        List<Spot> out = new ArrayList<>();
        GirlFriendCommand.loadHomes(server);
        String h = GirlFriendCommand.HOMES.get(p.getUUID());
        if (h != null) {
            String[] f = h.split("\\|");
            out.add(new Spot("home", "⌂ Home", true, far(p, Double.parseDouble(f[1]), Double.parseDouble(f[3])), Double.parseDouble(f[1]), Double.parseDouble(f[3])));
        } else out.add(new Spot("sethome", "⌂ Home", false, "set it here"));
        var place = CityLife.place(server);
        if (place != null && place.span() > 0) {
            BlockPos c = cityStreet(place);
            out.add(new Spot("gocity", "🏙 The city", true, far(p, c.getX(), c.getZ()), c.getX() + 0.5, c.getZ() + 0.5));
        } else out.add(new Spot("city", "🏙 The city", false, "build one here"));
        BlockPos ph = CityBuilder.loadPenthouse(server);
        if (ph != null) out.add(new Spot("penthouse", "🌇 Penthouse", true, far(p, ph.getX(), ph.getZ()), ph.getX() + 0.5, ph.getZ() + 0.5));
        else out.add(new Spot("", "🌇 Penthouse", false, "with a city"));
        if (place != null && place.casino() != null) out.add(new Spot("casino", "🎰 Casino & bar", true, far(p, place.casino().getX(), place.casino().getZ()), place.casino().getX() + 0.5, place.casino().getZ() + 0.5));
        else out.add(new Spot("casino", "🎰 Casino & bar", false, "build one here"));
        BlockPos beach = com.beckytidus.girlfriendmod.city.Marina.load(server);
        if (beach != null) out.add(new Spot("beach", "🏖 Beach & yacht", true, far(p, beach.getX(), beach.getZ()), beach.getX() + 0.5, beach.getZ() + 0.5));
        else out.add(new Spot("beach", "🏖 Beach & yacht", false, "build one here"));
        BlockPos club = com.beckytidus.girlfriendmod.city.Club.load(server);
        if (club != null) out.add(new Spot("club", "🪩 Nightclub", true, far(p, club.getX(), club.getZ()), club.getX() + 0.5, club.getZ() + 0.5));
        else out.add(new Spot("club", "🪩 Nightclub", false, "build one here"));
        BlockPos gar = com.beckytidus.girlfriendmod.city.Garage.load(server);
        if (gar != null) out.add(new Spot("garage", "🔧 Pink Customs", true, far(p, gar.getX(), gar.getZ()), gar.getX() + 0.5, gar.getZ() + 0.5));
        else out.add(new Spot("garage", "🔧 Pink Customs", false, "build one here"));
        var listed = new java.util.ArrayList<>(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.ALL));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.FAR));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.EXTRA));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.TOWNS));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.COAST));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.MORE));
        listed.addAll(java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.MORE_FAR));
        for (var k : listed) {
            BlockPos d = com.beckytidus.girlfriendmod.city.Districts.load(server, k.id());
            if (d != null) out.add(new Spot(k.id(), k.label(), true, far(p, d.getX(), d.getZ()), d.getX() + 0.5, d.getZ() + 0.5));
            else out.add(new Spot(k.id(), k.label(), false, "build one"));
        }
        BlockPos ap = AirportBuilder.load(server);
        if (ap != null) out.add(new Spot("airport", "✈ Airport", true, far(p, ap.getX(), ap.getZ()), ap.getX() + 0.5, ap.getZ() + 0.5));
        else out.add(new Spot("airport", "✈ Airport", false, place != null && place.span() > 0 ? "build one by the city" : "build one here"));
        var car = Valet.ride(p, "car");
        out.add(new Spot("car", "🚗 Bring my car", car != null, car == null ? "drive one first" : far(p, car.x(), car.z()) + " away"));
        var jet = Valet.ride(p, "jet");
        out.add(new Spot("jet", "🛩 Bring my jet", jet != null, jet == null ? "fly one first" : far(p, jet.x(), jet.z()) + " away"));
        // the rides: a limo with a driver, a chartered jet, the train (one click, no items needed)
        out.add(new Spot("limo", "🥂 Call a limo", true, "a driver, champagne"));
        out.add(new Spot("privatejet", "✈ Charter a private jet", true, "fly to any place"));
        boolean rails = com.beckytidus.girlfriendmod.city.Railway.built(p.level().getServer()) != null;
        out.add(new Spot("train", "🚆 Take the train", rails, rails ? "the nearest train" : "/girlfriend rails lays the railway"));
        out.add(new Spot("date", "♥ Date night", true, com.beckytidus.girlfriendmod.city.DateNight.on(p) ? "on (stop)" : "her pick"));
        boolean city = place != null && place.span() > 0;
        out.add(new Spot("job", "📦 Courier job", city, !city ? "needs a city" : com.beckytidus.girlfriendmod.city.Courier.working(p) ? "on (stop)" : "emeralds"));
        return out;
    }

    /** A spot on a street in the middle of the city (on the road, between two junctions). */
    public static BlockPos cityStreet(CityLife.Place place) {
        int size = Math.max(1, (place.span() - CityBuilder.ROAD) / CityBuilder.P);
        int k = size / 2;
        return new BlockPos(place.x0() + k * CityBuilder.P + 3, place.ground() + 1, place.z0() + k * CityBuilder.P + CityBuilder.ROAD + 13);
    }

    /** The menu's data: one "command|label|ready|note" line per spot. */
    public static String data(ServerPlayer p) {
        StringBuilder b = new StringBuilder();
        for (Spot s : spots(p)) {
            if (b.length() > 0) b.append('\n');
            b.append(s.command()).append('|').append(s.label()).append('|').append(s.ready() ? "1" : "0").append('|').append(s.note()).append('|').append(s.placed() ? "1" : "0");
        }
        return b.toString();
    }

    /** The same list in chat, every place a link. */
    public static void chat(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("Where to? (click one, or press K for the travel menu)").withStyle(s -> s.withColor(0xFF7EB6)));
        for (Spot s : spots(p)) {
            MutableComponent line = Component.literal("  " + s.label()).withStyle(st -> st.withColor(s.ready() ? 0xFFFFFF : 0x9A8FA0));
            line.append(Component.literal("  " + s.note()).withStyle(st -> st.withColor(0xA99BB0)));
            if (!s.command().isEmpty() && (s.ready() || !s.command().equals("car") && !s.command().equals("jet"))) {
                String cmd = "/girlfriend " + s.command();
                line.withStyle(st -> st.withClickEvent(new ClickEvent.RunCommand(cmd))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(s.ready() ? "Go" : "Build it"))));
            }
            p.sendSystemMessage(line);
        }
    }

    /** Each player's GPS mark (x, z, label), for the minimap and for her when she drives. */
    public static final java.util.Map<java.util.UUID, Spot> GPS = new java.util.HashMap<>();

    /** Marks one of the travel spots on your GPS (or clears it with "clear"). Returns what to tell you. */
    public static String gps(ServerPlayer p, String id) {
        if (id.equals("clear")) {
            GPS.remove(p.getUUID());
            sendGps(p, null);
            return "GPS cleared.";
        }
        for (Spot s : spots(p)) {
            if (s.command().equals(id) && s.placed()) {
                GPS.put(p.getUUID(), s);
                sendGps(p, s);
                return "GPS set: " + s.label().replaceAll("^[^A-Za-z]+", "") + " (" + s.note() + ").";
            }
        }
        return "That place isn't built yet.";
    }

    /** A pin anywhere (dropped on the city map). */
    public static String gpsAt(ServerPlayer p, double x, double z, String label) {
        String l = label.length() > 28 ? label.substring(0, 28) : label;
        Spot s = new Spot("pin", "📍 " + l, true, "", x + 0.5, z + 0.5);
        GPS.put(p.getUUID(), s);
        sendGps(p, s);
        return "GPS set: " + l + " (" + far(p, x, z) + ").";
    }

    /** The city map's data: the grid, what's on each block, and the places with where they are. */
    public static String mapData(ServerPlayer p) {
        var server = p.level().getServer();
        StringBuilder b = new StringBuilder();
        var place = CityLife.place(server);
        if (place != null && place.span() > 0) {
            int size = (place.span() - CityBuilder.ROAD) / CityBuilder.P;
            b.append("city|").append(place.x0()).append('|').append(place.z0()).append('|').append(size).append('|').append(CityBuilder.P).append('|')
                .append(CityBuilder.ROAD).append('|').append(CityBuilder.CELL).append('\n');
            var lots = CityBuilder.loadLots(server);
            if (lots.size() == size * size) b.append("lots|").append(String.join(",", lots)).append('\n');
        }
        for (Spot s : spots(p)) {
            if (!s.placed()) continue;
            b.append("spot|").append(s.command()).append('|').append(s.label()).append('|').append((int) s.x()).append('|').append((int) s.z()).append('\n');
        }
        return b.toString();
    }

    static void sendGps(ServerPlayer p, Spot s) {
        String data = s == null ? "" : s.x() + "|" + s.z() + "|" + s.label().replaceAll("^[^A-Za-z]+", "");
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__gps__", "", "", data));
    }
}
