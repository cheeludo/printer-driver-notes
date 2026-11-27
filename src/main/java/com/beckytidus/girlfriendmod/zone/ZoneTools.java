package com.beckytidus.girlfriendmod.zone;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Drawing her area: circles, rectangles, and the pink outline you see while holding the Heart Compass. */
public final class ZoneTools {
    private static final DustParticleOptions EDGE = new DustParticleOptions(0xFF5FB4, 1.3f);
    private static final DustParticleOptions FILL = new DustParticleOptions(0xFFC4E1, 0.7f);

    private ZoneTools() {
    }

    /** Your girlfriend nearest to you (within 128 blocks), or null with a message. */
    public static GirlFriendEntity yourGirlfriend(Player player) {
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(128), g -> g.isAlive() && g.isOwnedBy(player))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        if (best == null && player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("Your girlfriend needs to be nearby (within 128 blocks)."), true);
        return best;
    }

    public static List<Long> circle(BlockPos center, int r) {
        List<Long> out = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz <= r * r + r) out.add(GirlFriendEntity.column(center.getX() + dx, center.getZ() + dz));
        }
        return out;
    }

    public static List<Long> rect(BlockPos a, BlockPos b) {
        List<Long> out = new ArrayList<>();
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        if ((long) (x1 - x0 + 1) * (z1 - z0 + 1) > 40000) return out;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) out.add(GirlFriendEntity.column(x, z));
        return out;
    }

    public static void report(ServerPlayer player, GirlFriendEntity gf, int changed, boolean add) {
        player.sendSystemMessage(GirlfriendText.info((add ? "+" : "-") + changed + " · " + gf.getDisplayNameForChat() + "'s area: " + gf.getZoneSize()
            + " blocks · job: " + gf.getZoneJobName()), true);
    }

    // ---------------------------------------------------------------- highlighted blocks (block display markers)

    public static final String MARKER_TAG = "gf_zone_marker";
    private static final java.util.Map<java.util.UUID, java.util.List<net.minecraft.world.entity.Display.BlockDisplay>> MARKERS = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Integer> MARKER_KEY = new java.util.HashMap<>();

    private static boolean holdsTool(ServerPlayer p) {
        for (var s : new net.minecraft.world.item.ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            if (s.is(ItemRegistry.HEART_COMPASS) || s.is(ItemRegistry.AREA_BRUSH) || s.is(ItemRegistry.AREA_RULER) || s.is(ItemRegistry.AREA_POST)) return true;
        }
        return false;
    }

    private static void clear(java.util.UUID id) {
        var list = MARKERS.remove(id);
        MARKER_KEY.remove(id);
        if (list != null) for (var d : list) d.discard();
    }

    private static net.minecraft.nbt.ListTag floats(float... v) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (float f : v) l.add(net.minecraft.nbt.FloatTag.valueOf(f));
        return l;
    }

    private static net.minecraft.world.entity.Display.BlockDisplay marker(ServerLevel level, double x, double y, double z,
                                                                       net.minecraft.world.level.block.state.BlockState block, float h) {
        var d = new net.minecraft.world.entity.Display.BlockDisplay(net.minecraft.world.entity.EntityTypes.BLOCK_DISPLAY, level);
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.CompoundTag tr = new net.minecraft.nbt.CompoundTag();
        tr.put("left_rotation", floats(0, 0, 0, 1));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        tr.put("translation", floats(0, 0, 0));
        tr.put("scale", floats(1, h, 1));
        t.put("transformation", tr);
        net.minecraft.nbt.CompoundTag br = new net.minecraft.nbt.CompoundTag();
        br.putInt("sky", 15);
        br.putInt("block", 15);
        t.put("brightness", br);
        net.minecraft.nbt.ListTag pos = new net.minecraft.nbt.ListTag();
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(x));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(y));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(z));
        t.put("Pos", pos);
        d.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), t));
        d.setBlockState(block);
        d.setPos(x, y, z);
        d.addTag(MARKER_TAG);
        level.addFreshEntity(d);
        return d;
    }

    /** Top of the floor in column (x, z) near height {@code py}: the first solid surface with room above it. */
    private static double floorNear(ServerLevel level, int x, int py, int z) {
        // down from your feet first (so a roof or ceiling above never counts), then a step or two up
        for (int dy : new int[]{0, -1, -2, -3, -4, -5, -6, -7, -8, -9, -10, 1, 2}) {
            BlockPos p = new BlockPos(x, py + dy, z);
            var s = level.getBlockState(p);
            var shape = s.getCollisionShape(level, p);
            if (shape.isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
            return p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return Math.abs(top - py) > 12 ? py : top;
    }

    /** Anyone holding a Heart Compass / Area Brush / Area Ruler / Heart Post sees their girlfriend's area as tinted, highlighted blocks. */
    public static void tick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (tick % 200 == 0) {
            // tidy up markers left over from a previous session
            java.util.Set<net.minecraft.world.entity.Entity> live = new java.util.HashSet<>();
            MARKERS.values().forEach(live::addAll);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                for (var d : player.level().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, player.getBoundingBox().inflate(96),
                    d -> d.entityTags().contains(MARKER_TAG) && !live.contains(d))) d.discard();
            }
        }
        if (tick % 10 != 0) return;
        java.util.Set<java.util.UUID> online = new java.util.HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            GirlFriendEntity gf = null;
            if (holdsTool(player)) {
                for (GirlFriendEntity g : player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(128), g -> g.isAlive() && g.isOwnedBy(player))) {
                    if (gf == null || g.distanceToSqr(player) < gf.distanceToSqr(player)) gf = g;
                }
            }
            if (gf == null || !gf.hasZone()) {
                clear(player.getUUID());
                continue;
            }
            int key = gf.getZone().hashCode() * 31 + (player.getBlockX() >> 4) * 1009 + (player.getBlockZ() >> 4);
            if (MARKERS.containsKey(player.getUUID()) && MARKER_KEY.getOrDefault(player.getUUID(), 0) == key) continue;
            clear(player.getUUID());
            ServerLevel level = (ServerLevel) player.level();
            var edgeState = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("magenta_stained_glass")).defaultBlockState();
            var fillState = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("pink_stained_glass")).defaultBlockState();
            java.util.List<net.minecraft.world.entity.Display.BlockDisplay> list = new java.util.ArrayList<>();
            int px = player.getBlockX(), pz = player.getBlockZ();
            for (long c : gf.getZone()) {
                BlockPos p = BlockPos.of(c);
                int x = p.getX(), z = p.getZ();
                if (Math.abs(x - px) > 36 || Math.abs(z - pz) > 36) continue;
                boolean edge = !gf.getZone().contains(GirlFriendEntity.column(x + 1, z)) || !gf.getZone().contains(GirlFriendEntity.column(x - 1, z))
                    || !gf.getZone().contains(GirlFriendEntity.column(x, z + 1)) || !gf.getZone().contains(GirlFriendEntity.column(x, z - 1));
                // the floor at your level (indoors too), not the roof: look a little up and down from where you stand
                double y = floorNear(level, x, player.getBlockY(), z);
                try {
                    list.add(marker(level, x, y + 0.01, z, edge ? edgeState : fillState, edge ? 0.22f : 0.06f));
                } catch (RuntimeException e) {
                    break; // never let the highlight break the server tick
                }
                if (list.size() >= 900) break;
            }
            MARKERS.put(player.getUUID(), list);
            MARKER_KEY.put(player.getUUID(), key);
        }
        for (java.util.UUID id : new java.util.ArrayList<>(MARKERS.keySet())) if (!online.contains(id)) clear(id);
    }
}
