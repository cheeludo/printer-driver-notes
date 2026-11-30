package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fast travel: little payphones at every place (put up by themselves next to where you arrive, or placed by you), and
 * the travel map, a miniature 3D model of your world: every place you've built as a tiny diorama (its real heights and
 * colours, sampled when it's built), the streets and highways between, and the payphones. Pick a payphone on the map
 * and you're there, her with you.
 * <p>
 * The miniature is cheap: each place is kept as at most 64 by 64 little columns (a height and a colour each), worked
 * out once from the ground that's loaded when it's built, saved with the world, and drawn on your side as a picture.
 */
public final class FastTravel {
    /** A payphone: where it stands and the place it's named for. */
    public record Phone(BlockPos pos, String name) {
    }

    /** A place's miniature: its corner, the size of each column (blocks), how many columns each way, and 4 bytes a column (height above the ground, r, g, b; height 255 = not seen yet). */
    public record Mini(String id, int x0, int z0, int cell, int nw, int nd, byte[] data) {
    }

    private static final List<Phone> PHONES = new ArrayList<>();
    private static final Map<String, Mini> MINIS = new HashMap<>();
    private static Path loadedFor;
    /** For tests. */
    public static int opened, travels, sampled;

    private FastTravel() {
    }

    // ---------------------------------------------------------------- the payphones

    private static Path root(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
    }

    private static void load(MinecraftServer server) {
        Path r = root(server);
        if (r.equals(loadedFor)) return;
        loadedFor = r;
        PHONES.clear();
        MINIS.clear();
        try {
            Path f = r.resolve("girlfriend_payphones.txt");
            if (Files.exists(f)) for (String line : Files.readAllLines(f)) {
                String[] p = line.split("\\|", 2);
                String[] xyz = p[0].trim().split(" ");
                if (xyz.length == 3) PHONES.add(new Phone(new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])), p.length > 1 ? p[1] : "Payphone"));
            }
            Path dir = r.resolve("girlfriend_minimap");
            if (Files.isDirectory(dir)) try (var files = Files.list(dir)) {
                for (Path f2 : (Iterable<Path>) files::iterator) {
                    byte[] all = Files.readAllBytes(f2);
                    if (all.length < 20) continue;
                    var in = java.nio.ByteBuffer.wrap(all);
                    int x0 = in.getInt(), z0 = in.getInt(), cell = in.getInt(), nw = in.getInt(), nd = in.getInt();
                    byte[] data = new byte[all.length - 20];
                    in.get(data);
                    if (data.length != nw * nd * 4) continue;
                    String id = f2.getFileName().toString().replace(".bin", "");
                    MINIS.put(id, new Mini(id, x0, z0, cell, nw, nd, data));
                }
            }
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[fast travel] couldn't read the saved map", e);
        }
    }

    private static void savePhones(MinecraftServer server) {
        StringBuilder b = new StringBuilder();
        for (Phone p : PHONES) b.append(p.pos.getX()).append(' ').append(p.pos.getY()).append(' ').append(p.pos.getZ()).append('|').append(p.name).append('\n');
        try {
            Files.writeString(root(server).resolve("girlfriend_payphones.txt"), b.toString());
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[fast travel] couldn't save the payphones", e);
        }
    }

    public static List<Phone> phones(MinecraftServer server) {
        load(server);
        return new ArrayList<>(PHONES);
    }

    /** A payphone put up (by you, or for a place). */
    public static void added(MinecraftServer server, BlockPos pos, String name) {
        load(server);
        PHONES.removeIf(p -> p.pos.equals(pos));
        PHONES.add(new Phone(pos.immutable(), name));
        savePhones(server);
    }

    public static void removed(MinecraftServer server, BlockPos pos) {
        load(server);
        if (PHONES.removeIf(p -> p.pos.equals(pos))) savePhones(server);
    }

    /** A place's name for its payphone: the words, no picture. */
    static String plain(String label) {
        String s = label.replaceAll("[^\\p{L}\\p{N} '&.-]", "").trim().replaceAll(" +", " ");
        return s.isEmpty() ? "Payphone" : s;
    }

    /** Every place you can arrive at: {name, x, y, z} (its arrival spot). */
    public static List<Object[]> arrivals(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        List<Object[]> out = new ArrayList<>();
        var place = CityLife.place(server);
        if (place != null && place.span() > 0) {
            BlockPos c = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
            out.add(new Object[]{"The city", c});
        }
        BlockPos beach = Marina.load(server);
        if (beach != null) out.add(new Object[]{"Beach", beach});
        BlockPos club = Club.load(server);
        if (club != null) out.add(new Object[]{"Nightclub", club});
        BlockPos gar = Garage.load(server);
        if (gar != null) out.add(new Object[]{"Pink Customs", gar});
        BlockPos ap = AirportBuilder.load(server);
        if (ap != null) out.add(new Object[]{"Airport", ap});
        for (Districts.Kind k : Districts.everything()) {
            BlockPos d = Districts.load(server, k.id());
            if (d != null) out.add(new Object[]{plain(k.label()), d});
        }
        return out;
    }

    /** Puts up a payphone by every place that hasn't got one yet (beside the arrival spot, off the road). Returns how many went up. */
    public static int ensure(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        load(server);
        ServerLevel level = server.overworld();
        BlockState phone = CityBuilder.mod("payphone");
        if (phone == null || phone.isAir()) return 0;
        int made = 0;
        for (Object[] a : arrivals(p)) {
            String name = (String) a[0];
            BlockPos at = (BlockPos) a[1];
            boolean has = false;
            for (Phone ph : PHONES) if (ph.pos.distSqr(at) < 40 * 40 || ph.name.equals(name)) has = true;
            if (has) continue;
            BlockPos spot = freeSpot(level, at);
            if (spot == null) continue;
            level.setBlock(spot, phone.setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, facingToward(spot, at)), 3);
            PHONES.add(new Phone(spot, name));
            made++;
        }
        if (made > 0) savePhones(server);
        return made;
    }

    private static Direction facingToward(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dz > 0 ? Direction.SOUTH : dz < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /** A spot near (at) with room for a payphone, standing on something that isn't road (so it never blocks traffic). */
    private static BlockPos freeSpot(ServerLevel level, BlockPos at) {
        for (int r = 2; r <= 12; r++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -2; dy <= 3; dy++) {
                        BlockPos p = at.offset(dx, dy, dz);
                        if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
                        BlockState below = level.getBlockState(p.below());
                        if (below.isAir() || !below.isSolidRender()) continue;
                        String n = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(below.getBlock()).getPath();
                        if (Highways.SURFACE.contains(n) || n.contains("water")) continue;
                        return p;
                    }
                }
        return null;
    }

    // ---------------------------------------------------------------- the miniature

    /** Works out the miniature of every place this build covered much of (a tenth of its ground or more), from what's loaded right now. */
    public static void touched(ServerLevel level, java.util.Set<Long> chunks) {
        if (chunks.isEmpty() || level != level.getServer().overworld()) return;
        for (WorldMap.Box b : WorldMap.boxes(level.getServer())) {
            int in = 0, all = 0;
            for (int cx = b.x0() >> 4; cx <= (b.x1() - 1) >> 4; cx++)
                for (int cz = b.z0() >> 4; cz <= (b.z1() - 1) >> 4; cz++) {
                    all++;
                    if (chunks.contains((long) cx & 0xFFFFFFFFL | ((long) cz & 0xFFFFFFFFL) << 32)) in++;
                }
            if (all > 0 && in * 10 >= all) sample(level, b);
        }
    }

    /** One place's miniature, from the ground that's loaded (the rest kept as it was). */
    public static Mini sample(ServerLevel level, WorldMap.Box b) {
        MinecraftServer server = level.getServer();
        load(server);
        int w = b.x1() - b.x0(), d = b.z1() - b.z0();
        int cell = Math.max(4, (int) Math.ceil(Math.max(w, d) / 64.0));
        int nw = Math.max(1, (w + cell - 1) / cell), nd = Math.max(1, (d + cell - 1) / cell);
        Mini old = MINIS.get(b.id());
        byte[] data = new byte[nw * nd * 4];
        if (old != null && old.x0 == b.x0() && old.z0 == b.z0() && old.cell == cell && old.nw == nw && old.nd == nd) System.arraycopy(old.data, 0, data, 0, data.length);
        else for (int i = 0; i < nw * nd; i++) data[i * 4] = (byte) 255;
        var place = CityLife.place(server);
        int g = place != null ? place.ground() : level.getSeaLevel();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < nw; i++)
            for (int j = 0; j < nd; j++) {
                int x = b.x0() + i * cell + cell / 2, z = b.z0() + j * cell + cell / 2;
                if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
                // the tallest thing in the column's square (a few samples), and the colour on top of it
                int best = Integer.MIN_VALUE, bx = x, bz = z;
                int step = Math.max(1, cell / 3);
                for (int sx = b.x0() + i * cell; sx < b.x0() + (i + 1) * cell && sx < b.x1(); sx += step)
                    for (int sz = b.z0() + j * cell; sz < b.z0() + (j + 1) * cell && sz < b.z1(); sz += step) {
                        if (level.getChunkSource().getChunkNow(sx >> 4, sz >> 4) == null) continue;
                        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, sx, sz) - 1;
                        if (y > best) {
                            best = y;
                            bx = sx;
                            bz = sz;
                        }
                    }
                if (best == Integer.MIN_VALUE) continue;
                q.set(bx, best, bz);
                BlockState st = level.getBlockState(q);
                MapColor mc = st.getMapColor(level, q);
                int rgb = mc == MapColor.NONE ? 0x7A7A7A : mc.col;
                int k = (i + j * nw) * 4;
                data[k] = (byte) Math.clamp(best - g, 0, 254);
                data[k + 1] = (byte) (rgb >> 16);
                data[k + 2] = (byte) (rgb >> 8);
                data[k + 3] = (byte) rgb;
            }
        Mini m = new Mini(b.id(), b.x0(), b.z0(), cell, nw, nd, data);
        MINIS.put(b.id(), m);
        sampled++;
        try {
            Path dir = root(server).resolve("girlfriend_minimap");
            Files.createDirectories(dir);
            var out = java.nio.ByteBuffer.allocate(20 + data.length);
            out.putInt(m.x0).putInt(m.z0).putInt(cell).putInt(nw).putInt(nd).put(data);
            Files.write(dir.resolve(b.id() + ".bin"), out.array());
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[fast travel] couldn't save the map of {}", b.id(), e);
        }
        return m;
    }

    public static Mini mini(MinecraftServer server, String id) {
        load(server);
        return MINIS.get(id);
    }

    // ---------------------------------------------------------------- opening the map, and going

    /** Opens the travel map on your screen. */
    public static void open(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        load(server);
        ensure(p);
        ServerLevel level = server.overworld();
        List<WorldMap.Box> boxes = WorldMap.boxes(server);
        // (a place built before the map existed: worked out now from whatever of it is loaded)
        for (WorldMap.Box b : boxes) if (!MINIS.containsKey(b.id())) sample(level, b);
        var place = CityLife.place(server);
        int g = place != null ? place.ground() : level.getSeaLevel();
        StringBuilder h = new StringBuilder();
        h.append("G|").append(g).append('\n');
        h.append("Y|").append((int) p.getX()).append('|').append((int) p.getZ()).append('\n');
        var her = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        if (her != null) h.append("H|").append((int) her.getX()).append('|').append((int) her.getZ()).append('\n');
        List<Phone> ph = phones(server);
        for (int i = 0; i < ph.size(); i++) {
            Phone f = ph.get(i);
            h.append("P|").append(i).append('|').append(f.pos.getX()).append('|').append(f.pos.getY()).append('|').append(f.pos.getZ()).append('|').append(f.name.replace("|", " ")).append('\n');
        }
        // the streets round the city and the highways out to everything else
        List<WorldMap.Box> metro = WorldMap.metro(boxes);
        if (metro.size() >= 2) for (WorldMap.Line l : WorldMap.plan(metro))
            h.append("S|").append(l.alongX() ? l.a() : l.fixed()).append('|').append(l.alongX() ? l.fixed() : l.a()).append('|')
                .append(l.alongX() ? l.b() : l.fixed()).append('|').append(l.alongX() ? l.fixed() : l.b()).append('\n');
        Highways.Plan hp = WorldMap.lastPlan;
        if (hp == null) {
            List<WorldMap.Box> far = new ArrayList<>(boxes);
            far.removeAll(metro);
            if (!far.isEmpty() && !metro.isEmpty()) hp = Highways.plan(far, WorldMap.ring(metro));
        }
        if (hp != null) for (Highways.Road r : hp.roads())
            for (Highways.P[] seg : r.pieces())
                h.append("R|").append((int) seg[0].x()).append('|').append((int) seg[0].z()).append('|').append((int) seg[1].x()).append('|').append((int) seg[1].z()).append('|').append(r.bumps().isEmpty() ? 0 : 1).append('\n');
        Map<String, String> names = WorldMap.names();
        names.put("airport", "Airport");
        names.put("beach", "Beach");
        names.put("club", "Nightclub");
        names.put("garage", "Pink Customs");
        for (WorldMap.Box b : boxes) h.append("L|").append(b.id()).append('|').append(plain(names.getOrDefault(b.id(), b.id()))).append('|')
            .append(b.x0()).append('|').append(b.z0()).append('|').append(b.x1()).append('|').append(b.z1()).append('\n');
        String head = h.length() > 31000 ? h.substring(0, 31000) : h.toString();
        ServerPlayNetworking.send(p, new PhonePayloads.Message("__ftmap_begin__", "", "", head));
        for (WorldMap.Box b : boxes) {
            Mini m = MINIS.get(b.id());
            if (m == null) continue;
            String body = m.id + "|" + m.x0 + "|" + m.z0 + "|" + m.cell + "|" + m.nw + "|" + m.nd + "|" + Base64.getEncoder().encodeToString(m.data);
            if (body.length() <= 32000) ServerPlayNetworking.send(p, new PhonePayloads.Message("__ftmap_place__", "", "", body));
        }
        ServerPlayNetworking.send(p, new PhonePayloads.Message("__ftmap_end__", "", "", ""));
        opened++;
    }

    /** Off to payphone number i (as the map numbered them). Returns what to tell you. */
    public static String go(ServerPlayer p, int i) {
        MinecraftServer server = p.level().getServer();
        List<Phone> ph = phones(server);
        if (i < 0 || i >= ph.size()) return "That payphone's gone.";
        Phone f = ph.get(i);
        ServerLevel level = server.overworld();
        BlockPos at = f.pos;
        // stand in front of it (its facing side), on the ground
        BlockState st = level.getBlockState(at);
        Direction face = st.hasProperty(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING) ? st.getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING) : Direction.SOUTH;
        BlockPos stand = at.relative(face, 2);
        var her = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        p.stopRiding();
        p.teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), face.getOpposite().toYRot(), 0, true);
        if (her != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(her, p);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.6f);
        travels++;
        return "☎ " + f.name + ".";
    }
}
