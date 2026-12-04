package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Houses she builds from his Bedrock builds (data/girlfriend-mod/blueprints/*.json, made with
 * tools/mcstructure_to_blueprint.py): she clears the spot, builds it block by block from the ground up, hangs the
 * door, then furnishes it. One build at a time; it keeps going across saves.
 */
public final class Blueprints {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Blueprints(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    // ================================================================ the blueprint files

    public record Plan(int sx, int sy, int sz, List<BlockState> palette, int[][] blocks, int[] door, Block doorBlock, Direction doorFacing, int[] inside,
                       List<Furniture> furniture) {
        /** Is (x, y, z) part of the house's footprint (it has a floor there)? */
        boolean footprint(int x, int z) {
            for (int[] b : blocks) if (b[1] == 0 && b[0] == x && b[2] == z) return true;
            return false;
        }
    }

    public record Furniture(BlockState state, BlockPos pos, boolean bed) {
    }

    private static final Map<String, Plan> PLANS = new HashMap<>();

    public static Plan plan(MinecraftServer server, String id) {
        Plan cached = PLANS.get(id);
        if (cached != null) return cached;
        Optional<Resource> res = server.getResourceManager().getResource(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "blueprints/" + id + ".json"));
        if (res.isEmpty()) {
            GirlfriendMod.LOGGER.warn("Blueprint {} is missing", id);
            return null;
        }
        try (Reader r = res.get().openAsReader()) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            JsonArray size = o.getAsJsonArray("size");
            List<BlockState> palette = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("palette")) palette.add(parseState(e.getAsString()));
            JsonArray bl = o.getAsJsonArray("blocks");
            int[][] blocks = new int[bl.size()][];
            for (int i = 0; i < bl.size(); i++) {
                JsonArray b = bl.get(i).getAsJsonArray();
                blocks[i] = new int[]{b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt(), b.get(3).getAsInt()};
            }
            int[] door = o.has("door") && !o.get("door").isJsonNull() ? ints(o.getAsJsonArray("door")) : null;
            Block doorBlock = door == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getValue(Identifier.parse(o.get("door_block").getAsString()));
            Direction doorFacing = Direction.byName(o.get("door_facing").getAsString());
            List<Furniture> furniture = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("furniture")) {
                JsonObject f = e.getAsJsonObject();
                boolean bed = f.has("bed");
                Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(f.get(bed ? "bed" : "block").getAsString()));
                if (block == Blocks.AIR) continue;
                BlockState st = block.defaultBlockState();
                if (f.has("facing") && st.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
                    st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.byName(f.get("facing").getAsString()));
                int[] p = ints(f.getAsJsonArray("pos"));
                furniture.add(new Furniture(st, new BlockPos(p[0], p[1], p[2]), bed));
            }
            Plan plan = new Plan(size.get(0).getAsInt(), size.get(1).getAsInt(), size.get(2).getAsInt(), palette, blocks, door, doorBlock,
                doorFacing == null ? Direction.EAST : doorFacing, ints(o.getAsJsonArray("inside")), furniture);
            PLANS.put(id, plan);
            return plan;
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("Blueprint {} couldn't be read: {}", id, e.toString());
            return null;
        }
    }

    private static int[] ints(JsonArray a) {
        int[] r = new int[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsInt();
        return r;
    }

    /** "minecraft:quartz_pillar[axis=x]" -> the block state. */
    static BlockState parseState(String s) {
        int br = s.indexOf('[');
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(br < 0 ? s : s.substring(0, br)));
        BlockState st = block.defaultBlockState();
        if (br < 0) return st;
        for (String kv : s.substring(br + 1, s.length() - 1).split(",")) {
            String[] p = kv.split("=");
            if (p.length != 2) continue;
            Property<?> prop = block.getStateDefinition().getProperty(p[0]);
            if (prop != null) st = with(st, prop, p[1]);
        }
        return st;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState st, Property<T> prop, String value) {
        return prop.getValue(value).map(v -> st.setValue(prop, v)).orElse(st);
    }

    // ================================================================ building

    private String building = "";
    private BlockPos origin;
    private int next, furnished;
    private boolean fast, cleared;
    /** Where the last finished house of each kind is ("beach_house" -> origin). */
    private final Map<String, BlockPos> built = new HashMap<>();

    public String save() {
        StringBuilder sb = new StringBuilder();
        if (!building.isEmpty() && origin != null)
            sb.append("bp.building=").append(building).append('|').append(origin.asLong()).append('|').append(next).append('|').append(furnished).append('|').append(fast).append('|').append(cleared).append('\n');
        built.forEach((k, v) -> sb.append("bp.built.").append(k).append('=').append(v.asLong()).append('\n'));
        return sb.toString();
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("bp.")) return false;
        try {
            if (k.equals("bp.building")) {
                String[] p = v.split("\\|");
                building = p[0];
                origin = BlockPos.of(Long.parseLong(p[1]));
                next = Integer.parseInt(p[2]);
                furnished = Integer.parseInt(p[3]);
                fast = Boolean.parseBoolean(p[4]);
                cleared = p.length > 5 && Boolean.parseBoolean(p[5]);
            } else if (k.startsWith("bp.built.")) built.put(k.substring(9), BlockPos.of(Long.parseLong(v)));
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    public boolean busy() {
        return !building.isEmpty();
    }

    public BlockPos builtAt(String id) {
        return built.get(id);
    }

    /** Where you'd stand inside a finished house, or null. */
    public BlockPos insideOf(String id) {
        BlockPos o = built.get(id);
        Plan p = gf.level().getServer() == null ? null : plan(gf.level().getServer(), id);
        return o == null || p == null ? null : o.offset(p.inside[0], p.inside[1], p.inside[2]);
    }

    /** Start building {@code id} with its middle at {@code centre} (the ground block). fast: on a trip, she's quick. */
    public boolean start(ServerLevel level, String id, BlockPos centre, boolean fast) {
        Plan p = plan(level.getServer(), id);
        if (p == null || busy()) return false;
        building = id;
        origin = new BlockPos(centre.getX() - p.sx / 2, centre.getY(), centre.getZ() - p.sz / 2);
        next = 0;
        furnished = 0;
        cleared = false;
        this.fast = fast;
        return true;
    }

    /** Test hook: finish the current build right now. */
    public void finishNow(ServerLevel level) {
        for (int guard = 0; guard < 400 && busy(); guard++) step(level, true);
    }

    /** Every second. */
    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (!busy() || origin == null || gf.level() != level) return;
        if (gf.distanceToSqr(origin.getX() + 15, origin.getY(), origin.getZ() + 15) > 64 * 64) return; // she's away: carries on when she's back
        if (gf.isInInteraction()) return;
        step(level, false);
    }

    private void step(ServerLevel level, boolean instant) {
        Plan p = plan(level.getServer(), building);
        if (p == null) {
            building = "";
            return;
        }
        if (!cleared) {
            clear(level, p);
            cleared = true;
            gf.say(gf.pick("*rolls up her sleeves* Okay! Clearing the spot first~ This is gonna be SO cute.", "*claps* Let's build! I'll do the heavy lifting, you do the cheering~"));
            return;
        }
        int perTick = instant ? 400 : fast ? 90 : 28;
        if (next < p.blocks.length) {
            BlockPos last = null;
            for (int n = 0; n < perTick && next < p.blocks.length; n++, next++) {
                int[] b = p.blocks[next];
                BlockPos at = origin.offset(b[0], b[1], b[2]);
                if (!level.isLoaded(at)) continue;
                level.setBlock(at, p.palette.get(b[3]), 2);
                last = at;
            }
            if (last != null && !instant) {
                level.playSound(null, last, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.7f, 1.1f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, last.getX() + 0.5, last.getY() + 0.8, last.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
                if (gf.distanceToSqr(last.getX(), last.getY(), last.getZ()) > 6 * 6 && gf.tickCount % 60 < 20)
                    gf.getNavigation().moveTo(last.getX() + 0.5, last.getY(), last.getZ() + 0.5, 1.0);
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                if (next >= p.blocks.length / 2 && next - perTick < p.blocks.length / 2)
                    gf.say(gf.pick("Halfway there~ *wipes her forehead* Looking good, right?!", "*hums while she builds* It's coming together~ ♥"));
            }
            if (next >= p.blocks.length) {
                hangDoor(level, p);
                if (!instant) gf.say(gf.pick("The walls are up! Now the fun part: decorating~ 🛋️", "*steps back* It's a house!! Okay, furniture time~"));
            }
            return;
        }
        if (furnished < p.furniture.size()) {
            int n = instant ? p.furniture.size() : 1;
            for (int i = 0; i < n && furnished < p.furniture.size(); i++, furnished++) place(level, p.furniture.get(furnished));
            if (!instant) {
                Furniture f = p.furniture.get(furnished - 1);
                BlockPos at = origin.offset(f.pos());
                gf.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                level.playSound(null, at, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
            }
            return;
        }
        // all done
        built.put(building, origin);
        gf.triggerEmote(Emotes.CHEER, 40);
        gf.spawnHeartParticles();
        String nice = building.replace('_', ' ');
        gf.say(gf.pick("DONE!! 🏡 Our " + nice + " is finished~ *drags you inside* Come see, come see!",
            "*flops onto the couch* Ahh~ our " + nice + "! I love it. I love YOU. Welcome home ♥"));
        life.diary("I built us " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(nice) + ". Pale wood floors, glass everywhere, a bed big enough for two. Home.");
        gf.addRelationship(4);
        building = "";
    }

    /** Hills, trees and sand inside the house's box come out first (the yard around it stays as it is). */
    private void clear(ServerLevel level, Plan p) {
        java.util.Set<Long> mine = new java.util.HashSet<>();
        for (int[] b : p.blocks) mine.add(BlockPos.asLong(b[0], b[1], b[2]));
        for (int x = 0; x < p.sx; x++) {
            for (int z = 0; z < p.sz; z++) {
                if (!p.footprint(x, z)) continue;
                for (int y = 0; y < p.sy + 6; y++) {
                    BlockPos at = origin.offset(x, y, z);
                    if (mine.contains(BlockPos.asLong(x, y, z)) || !level.isLoaded(at) || level.getBlockState(at).isAir()) continue;
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
                // and nothing hollow under the floor
                for (int d = 1; d <= 12; d++) {
                    BlockPos at = origin.offset(x, -d, z);
                    BlockState s = level.getBlockState(at);
                    if (!s.isAir() && s.getFluidState().isEmpty()) break;
                    level.setBlock(at, Blocks.DIRT.defaultBlockState(), 2);
                }
            }
        }
        level.sendParticles(ParticleTypes.POOF, origin.getX() + p.sx / 2.0, origin.getY() + 2, origin.getZ() + p.sz / 2.0, 40, p.sx / 4.0, 1.5, p.sz / 4.0, 0.02);
    }

    private void hangDoor(ServerLevel level, Plan p) {
        if (p.door == null || p.doorBlock == Blocks.AIR) return;
        BlockPos lo = origin.offset(p.door[0], p.door[1], p.door[2]);
        BlockState d = p.doorBlock.defaultBlockState().setValue(DoorBlock.FACING, p.doorFacing);
        level.setBlock(lo, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(lo.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    private void place(ServerLevel level, Furniture f) {
        BlockPos at = origin.offset(f.pos());
        if (!level.getBlockState(at).canBeReplaced()) return;
        if (f.bed()) {
            Direction facing = f.state().getValue(BedBlock.FACING);
            BlockPos head = at.relative(facing);
            if (!level.getBlockState(head).canBeReplaced()) return;
            level.setBlock(at, f.state().setValue(BedBlock.PART, BedPart.FOOT), 3);
            level.setBlock(head, f.state().setValue(BedBlock.PART, BedPart.HEAD), 3);
            return;
        }
        level.setBlock(at, f.state(), 3);
    }
}
