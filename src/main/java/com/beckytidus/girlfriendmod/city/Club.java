package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Night Heart Club: a dark room with a glowing dance floor that changes colour to the beat, a DJ booth under a big
 * screen, a bar, lounge couches and a disco ball. While you're inside there's music (a little note-block dance track),
 * the floor lights up in patterns, a few girls dance, the bartender pours drinks, and she comes out on the floor to dance
 * with you. One lot (26 x 26), the door on its south side.
 */
public final class Club {
    /** Where the dance floor starts (north-west corner, at floor level), the booth, the bar and the door. */
    public static BlockPos lastFloor, lastBooth, lastBar, lastDoor;
    public static final int FLOOR = 10;
    /** For tests. */
    public static int beats, patternChanges, herDances;

    private Club() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    static void build(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState black = mc("black_concrete"), purple = mc("purple_stained_glass"), roof = mc("black_concrete"), neon = mc("pearlescent_froglight"),
            pink = mc("magenta_concrete"), lantern = mc("sea_lantern"), wood = mc("dark_oak_planks");
        for (int x = x0; x < x0 + CityBuilder.CELL; x++) for (int z = z0; z < z0 + CityBuilder.CELL; z++) {
            b.set(x, g, z, z >= z0 + 24 ? mc("polished_blackstone") : wood);
            for (int y = g + 1; y <= g + 12; y++) b.set(x, y, z, CityBuilder.AIR);
        }
        // the shell: black walls with purple glass stripes, a neon line, the roof
        for (int x = x0 + 1; x <= x0 + 24; x++) {
            for (int z = z0 + 1; z <= z0 + 23; z++) {
                boolean edge = x == x0 + 1 || x == x0 + 24 || z == z0 + 1 || z == z0 + 23;
                if (edge) for (int y = g + 1; y <= g + 8; y++) {
                    boolean door = z == z0 + 23 && x >= x0 + 11 && x <= x0 + 14 && y <= g + 3;
                    b.set(x, y, z, door ? CityBuilder.AIR : y == g + 7 ? pink : (y == g + 4 && (x + z) % 2 == 0) ? purple : black);
                }
                b.set(x, g + 9, z, edge ? pink : roof);
                // ceiling lights: little coloured spots
                if (!edge && (x - x0) % 5 == 2 && (z - z0) % 5 == 2) b.set(x, g + 8, z, (x + z) % 2 == 0 ? mc("ochre_froglight") : mc("verdant_froglight"));
            }
        }
        // the dance floor: coloured glass over lights (the colours change with the music while you're here)
        int fx = x0 + 8, fz = z0 + 7;
        lastFloor = new BlockPos(fx, g, fz);
        for (int x = 0; x < FLOOR; x++) for (int z = 0; z < FLOOR; z++) {
            b.set(fx + x, g - 1, fz + z, lantern);
            b.set(fx + x, g, fz + z, mc(GLASS[Math.floorMod(x + z, GLASS.length)]));
        }
        // the disco ball over the middle
        for (int y = g + 6; y <= g + 8; y++) b.set(fx + 5, y, fz + 5, mc("iron_chain"));
        b.set(fx + 5, g + 5, fz + 5, mc("sea_lantern"));
        // the DJ booth on a little stage at the north wall, under the big screen
        for (int x = x0 + 8; x <= x0 + 17; x++) for (int z = z0 + 2; z <= z0 + 4; z++) b.set(x, g + 1, z, mc("polished_blackstone_slab"));
        Ads.board(b, "billboard", x0 + 13, g + 3, z0 + 2, Direction.SOUTH, 5);
        String[][] booth = {{"amplifier", "12", "4"}, {"gaming_desk", "13", "4"}, {"speaker", "8", "4"}, {"speaker", "17", "4"}, {"subwoofer", "9", "4"}, {"subwoofer", "16", "4"}};
        for (String[] k : booth) {
            BlockState st = CityBuilder.mod(k[0]);
            if (st != null) b.set(x0 + Integer.parseInt(k[1]), g + 2, z0 + Integer.parseInt(k[2]), CityBuilder.facing(st, Direction.SOUTH));
        }
        lastBooth = new BlockPos(x0 + 13, g + 2, z0 + 3);
        // the bar along the east wall, with stools
        BlockState counter = CityBuilder.mod("kitchen_counter"), stool = CityBuilder.mod("bar_stool");
        for (int z = z0 + 8; z <= z0 + 17; z++) {
            if (counter != null) b.set(x0 + 21, g + 1, z, CityBuilder.facing(counter, Direction.WEST));
            if (stool != null && z % 2 == 0) b.set(x0 + 20, g + 1, z, CityBuilder.facing(stool, Direction.EAST));
            b.set(x0 + 23, g + 2, z, z % 2 == 0 ? neon : mc("magenta_stained_glass"));
        }
        lastBar = new BlockPos(x0 + 22, g + 1, z0 + 12);
        // lounge: couches and little tables along the west wall
        BlockState couch = CityBuilder.mod("couch"), table = CityBuilder.mod("side_table"), plant = CityBuilder.mod("big_plant");
        for (int z = z0 + 6; z <= z0 + 18; z++) {
            if (couch != null && z % 4 != 0) b.set(x0 + 2, g + 1, z, CityBuilder.facing(couch, Direction.EAST));
            if (table != null && z % 4 == 2) b.set(x0 + 4, g + 1, z, table);
        }
        if (plant != null) {
            b.set(x0 + 2, g + 1, z0 + 21, plant);
            b.set(x0 + 23, g + 1, z0 + 21, plant);
        }
        // outside: the sign over the door, a velvet rope, lamps
        Ads.board(b, "billboard", x0 + 13, g + 9, z0 + 24, Direction.SOUTH, 5);
        for (int x : new int[]{x0 + 8, x0 + 17}) {
            b.set(x, g + 1, z0 + 25, mc("gold_block"));
            b.set(x, g + 2, z0 + 25, mc("lantern"));
        }
        for (int x = x0 + 9; x <= x0 + 10; x++) b.set(x, g + 1, z0 + 25, mc("red_carpet"));
        for (int x = x0 + 15; x <= x0 + 16; x++) b.set(x, g + 1, z0 + 25, mc("red_carpet"));
        lastDoor = new BlockPos(x0 + 12, g + 1, z0 + 25);
    }

    static final String[] GLASS = {"magenta_stained_glass", "light_blue_stained_glass", "pink_stained_glass", "purple_stained_glass", "cyan_stained_glass", "yellow_stained_glass"};

    /** A club on its own (no city), where you stand; its door opens to the south. */
    public static void buildHere(ServerLevel level, BlockPos at, Runnable done) {
        int x0 = at.getX() - 13, z0 = at.getZ() - 28;
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        steps.add(b -> {
            CityBuilder.materials();
            build(b, x0, z0, g);
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, null, null);
        job.done = () -> {
            save(level);
            done.run();
        };
    }

    // ---------------------------------------------------------------- remembering it

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_club.txt");
    }

    public static void save(ServerLevel level) {
        if (lastFloor == null) return;
        try {
            Files.writeString(file(level.getServer()), String.join(" ", pos(lastFloor), pos(lastBooth), pos(lastBar), pos(lastDoor)));
        } catch (Exception ignored) {
        }
    }

    private static String pos(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static Path loadedFrom;

    /** Reads the saved club (once per world). Returns the door, or null. */
    public static BlockPos load(MinecraftServer server) {
        Path f = file(server);
        if (!f.equals(loadedFrom)) {
            loadedFrom = f;
            try {
                String[] p = Files.readString(f).trim().split("\\s+");
                int[] v = new int[12];
                for (int i = 0; i < 12; i++) v[i] = Integer.parseInt(p[i]);
                lastFloor = new BlockPos(v[0], v[1], v[2]);
                lastBooth = new BlockPos(v[3], v[4], v[5]);
                lastBar = new BlockPos(v[6], v[7], v[8]);
                lastDoor = new BlockPos(v[9], v[10], v[11]);
            } catch (Exception e) {
                lastFloor = lastBooth = lastBar = lastDoor = null;
            }
        }
        return lastDoor;
    }

    /** Forget the cached copy (after building a new one, the file is the truth). */
    public static void reload() {
        loadedFrom = null;
    }

    // ---------------------------------------------------------------- the night itself

    private static long step;
    /** The beat: 16 steps of eighth notes (5 ticks each, about 120 bpm). */
    private static final int[] BASS = {0, -1, 0, -1, 3, -1, 3, -1, 5, -1, 5, -1, 7, -1, 5, -1};
    private static final int[] LEAD = {12, -1, 15, -1, 17, 15, -1, 12, 10, -1, 12, -1, 15, -1, -1, -1};

    private static float pitch(int semis) {
        return (float) Math.pow(2, (semis - 12) / 12.0);
    }

    /** Every tick: if someone's inside, play the music, light the floor, keep the dancers dancing and bring her onto the floor. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        BlockPos door = load(server);
        if (door == null || lastFloor == null) return;
        ServerLevel level = server.overworld();
        AABB room = new AABB(lastFloor.getX() - 8, lastFloor.getY() - 1, lastFloor.getZ() - 6, lastFloor.getX() + 18, lastFloor.getY() + 9, lastFloor.getZ() + 18);
        List<ServerPlayer> inside = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level && room.contains(p.position())) inside.add(p);
        if (inside.isEmpty() || !level.hasChunkAt(lastFloor)) return;
        step++;
        int s = (int) (step % 16);
        // the music (from the booth)
        double bx = lastBooth.getX() + 0.5, by = lastBooth.getY() + 1, bz = lastBooth.getZ() + 0.5;
        if (s % 4 == 0) level.playSound(null, bx, by, bz, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.RECORDS, 1.6f, 0.8f);
        if (s % 2 == 1) level.playSound(null, bx, by, bz, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.RECORDS, 0.7f, 1.4f);
        if (s % 8 == 4) level.playSound(null, bx, by, bz, SoundEvents.NOTE_BLOCK_SNARE.value(), SoundSource.RECORDS, 0.9f, 1.0f);
        int bar = (int) (step / 16 % 4);
        if (BASS[s] >= 0) level.playSound(null, bx, by, bz, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.RECORDS, 1.3f, pitch(BASS[s] + (bar == 3 ? 2 : 0)));
        if (bar >= 2 && LEAD[s] >= 0) level.playSound(null, bx, by, bz, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.RECORDS, 0.8f, pitch(LEAD[s] - 12));
        beats++;
        // the floor: a new pattern on every beat
        if (s % 2 == 0) {
            int pattern = (int) (step / 32 % 3);
            for (int x = 0; x < FLOOR; x++) for (int z = 0; z < FLOOR; z++) {
                int c = switch (pattern) {
                    case 0 -> (x + z + (int) step / 2) % GLASS.length;                                          // diagonal stripes
                    case 1 -> (Math.max(Math.abs(x * 2 - 9), Math.abs(z * 2 - 9)) / 2 + (int) step / 2) % GLASS.length; // rings from the middle
                    default -> ((x / 2 + z / 2) % 2 == (step / 2 % 2) ? 0 : 3);                                // a flashing checkerboard
                };
                BlockPos p = lastFloor.offset(x, 0, z);
                BlockState want = mc(GLASS[c]);
                if (level.getBlockState(p) != want && !level.getBlockState(p).isAir()) level.setBlock(p, want, 2);
            }
            patternChanges++;
        }
        if (step % 8 != 0) return;
        // the girls dancing, and the bartender
        fill(level);
        for (FriendEntity f : level.getEntitiesOfClass(FriendEntity.class, room, f -> f.isStranger() && f.role() == FriendEntity.PATRON))
            if (f.getRandom().nextInt(2) == 0) f.triggerEmote(DANCES[f.getRandom().nextInt(DANCES.length)], 40);
        // her: if you're on the floor, she comes and dances with you
        for (ServerPlayer p : inside) {
            boolean onFloor = p.getX() >= lastFloor.getX() && p.getX() < lastFloor.getX() + FLOOR && p.getZ() >= lastFloor.getZ() && p.getZ() < lastFloor.getZ() + FLOOR;
            if (!onFloor) continue;
            for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, room.inflate(16), g -> !(g instanceof FriendEntity) && g.isOwnedBy(p) && !g.isPassenger())) {
                if (g.isInInteraction()) continue;
                if (g.distanceTo(p) > 2.5) g.getNavigation().moveTo(p.getX() + 1, p.getY(), p.getZ(), 1.1);
                else {
                    g.getLookControl().setLookAt(p);
                    g.triggerEmote(DANCES[g.getRandom().nextInt(DANCES.length)], 40);
                    herDances++;
                    if (g.getRandom().nextInt(6) == 0) g.say(g.pick("This song!!", "Dance with me~", "Spin me! Spin me!", "Okay, you can dance. I didn't know you could dance.",
                        "Nobody's watching. Well, everybody's watching. I don't care~", "*pulls you closer* Mine."));
                }
            }
        }
    }

    static final int[] DANCES = {Emotes.byName("dance"), Emotes.byName("bounce"), Emotes.byName("wiggle"), Emotes.byName("spin"), Emotes.byName("head_bob"), Emotes.byName("shuffle"),
        Emotes.byName("cheer")};

    /** Keeps a few dancers on the floor and a bartender behind the bar while you're here. */
    private static void fill(ServerLevel level) {
        AABB room = new AABB(lastFloor.getX() - 8, lastFloor.getY() - 1, lastFloor.getZ() - 6, lastFloor.getX() + 18, lastFloor.getY() + 9, lastFloor.getZ() + 18);
        List<FriendEntity> here = level.getEntitiesOfClass(FriendEntity.class, room, FriendEntity::isStranger);
        int dancers = 0;
        boolean bartender = false;
        for (FriendEntity f : here) {
            if (f.role() == FriendEntity.PATRON) dancers++;
            if (f.role() == FriendEntity.BARTENDER) bartender = true;
        }
        if (!bartender) FriendEntity.stranger(level, lastBar.west(2), lastBar.west(2), FriendEntity.BARTENDER, 0);
        var r = level.getRandom();
        for (int i = dancers; i < 5; i++) {
            BlockPos at = lastFloor.offset(1 + r.nextInt(FLOOR - 2), 1, 1 + r.nextInt(FLOOR - 2));
            FriendEntity.stranger(level, at, lastFloor.offset(FLOOR / 2, 1, FLOOR / 2), FriendEntity.PATRON, 4);
        }
    }
}
