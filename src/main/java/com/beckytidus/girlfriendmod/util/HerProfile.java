package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One girl across all your worlds. Her whole self (memories, diary, relationship, clothes, pockets, talk brain) is
 * kept in config/girlfriend-mod/her/&lt;your uuid&gt;.dat, saved every few minutes and when you leave. Any world you join
 * that doesn't have her yet gets her (she finds you), and in a world where an older copy of her lives, that copy
 * catches up with everything she lived through elsewhere. Things that belong to one world (her homes, her corner,
 * the love tree, work zones) stay with that world.
 */
public final class HerProfile {
    private HerProfile() {
    }

    public record Saved(String soul, long stamp, CompoundTag entity) {
    }

    private static final Map<UUID, Saved> CACHE = new HashMap<>();

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("her");
    }

    private static Path file(UUID owner) {
        return dir().resolve(owner + ".dat");
    }

    /** Scenes turn this on to test saving and loading her for real. */
    public static boolean forceForTest;

    private static boolean testing() {
        if (forceForTest) return false;
        return System.getProperty("fabric.client.gametest") != null || System.getProperty("girlfriend.scenes") != null || System.getenv("GF_SMOKE_TEST") != null;
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            Later.run(100, () -> arrive(server, player));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> saveAllOf(server, handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> saveAllOf(server, null));
    }

    public static Saved peek(UUID owner) {
        if (owner == null) return null;
        Saved c = CACHE.get(owner);
        if (c != null) return c;
        Path f = file(owner);
        if (!Files.exists(f)) return null;
        try {
            CompoundTag root = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
            Saved s = new Saved(root.getStringOr("soul", ""), root.getLongOr("stamp", 0L), root.getCompoundOrEmpty("entity"));
            CACHE.put(owner, s);
            return s;
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("Couldn't read her profile: {}", e.toString());
            return null;
        }
    }

    /** Writes her whole self to the profile. */
    public static synchronized void save(GirlFriendEntity gf) {
        if (gf instanceof FriendEntity || gf.getOwnerUUID() == null || gf.isRemoved() && gf.getRemovalReason() != null && gf.getRemovalReason().shouldDestroy()) return;
        if (testing()) return;
        try {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, gf.registryAccess());
            gf.saveWithoutId(out);
            CompoundTag entity = out.buildResult();
            entity.remove("UUID");
            long stamp = System.currentTimeMillis();
            CompoundTag root = new CompoundTag();
            root.putString("soul", gf.soul());
            root.putLong("stamp", stamp);
            root.putString("name", gf.getDisplayNameForChat());
            root.put("entity", entity);
            Files.createDirectories(dir());
            Path f = file(gf.getOwnerUUID()), tmp = f.resolveSibling(f.getFileName() + "." + System.nanoTime() + ".tmp"); // (leaving and stopping both save: never the same temp file)
            NbtIo.writeCompressed(root, tmp);
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            CACHE.put(gf.getOwnerUUID(), new Saved(gf.soul(), stamp, entity));
            gf.setHerStamp(stamp);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("Couldn't save her profile: {}", e.toString());
        }
    }

    private static void saveAllOf(MinecraftServer server, UUID owner) {
        for (ServerLevel level : server.getAllLevels())
            for (var e : level.getAllEntities())
                if (e instanceof GirlFriendEntity gf && !(gf instanceof FriendEntity) && gf.getOwnerUUID() != null
                    && (owner == null || owner.equals(gf.getOwnerUUID()))
                    && decide(peek(gf.getOwnerUUID()), gf.soul(), gf.herStamp()) != Step.LEAVE) save(gf);
    }

    /** Called from her tick: catch up with the profile if she lived more elsewhere, or save. */
    public static void tick(GirlFriendEntity gf) {
        if (gf instanceof FriendEntity || gf.getOwnerUUID() == null || testing()) return;
        if (gf.tickCount % 100 == 37) {
            markWorld(gf);
            Saved s = peek(gf.getOwnerUUID());
            if (s == null) {
                // the very first save: if you have more than one girl here, the one who loves you most becomes "her"
                boolean best = true;
                for (GirlFriendEntity o : gf.level().getEntitiesOfClass(GirlFriendEntity.class, gf.getBoundingBox().inflate(512),
                    g -> g != gf && !(g instanceof FriendEntity) && gf.getOwnerUUID().equals(g.getOwnerUUID()))) {
                    if (o.getRelationshipLevel() > gf.getRelationshipLevel() || o.getRelationshipLevel() == gf.getRelationshipLevel() && o.getId() < gf.getId()) best = false;
                }
                if (best) save(gf);
            }
            else if (decide(s, gf.soul(), gf.herStamp()) == Step.CATCH_UP) {
                gf.becomeProfile(s.entity());
                gf.setSoul(s.soul());
                gf.setHerStamp(s.stamp());
                GirlfriendMod.LOGGER.info("[girlfriend] caught up with her profile ({})", s.soul());
            }
        }
        if (gf.tickCount % 6000 == 3001 && decide(peek(gf.getOwnerUUID()), gf.soul(), gf.herStamp()) != Step.LEAVE) save(gf);
    }

    public enum Step { SAVE, CATCH_UP, LEAVE }

    /**
     * What a girl of yours in this world does with the profile: catch up with it (the same her lived more elsewhere),
     * save to it (she's the her of the profile, or there's none yet), or LEAVE it alone: she's a different girl (another
     * soul, like one from an older world before profiles). A different girl once overwrote the profile with herself
     * and then turned up in a new world in place of the one he meant.
     */
    public static Step decide(Saved s, String soul, long herStamp) {
        if (s == null || s.soul().isEmpty()) return Step.SAVE;
        if (!s.soul().equals(soul)) return Step.LEAVE;
        return s.stamp() > herStamp + 2000 ? Step.CATCH_UP : Step.SAVE;
    }

    // ---------------------------------------------------------------- which worlds have her

    private static Path marker(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("girlfriend-mod-her.txt");
    }

    private static final Map<Path, Set<String>> MARKS = new HashMap<>();

    private static Set<String> marks(MinecraftServer server) {
        Path f = marker(server);
        return MARKS.computeIfAbsent(f, k -> {
            Set<String> s = new HashSet<>();
            try {
                if (Files.exists(f)) for (String l : Files.readAllLines(f)) if (!l.isBlank()) s.add(l.strip());
            } catch (Exception ignored) {
            }
            return s;
        });
    }

    private static void markWorld(GirlFriendEntity gf) {
        if (!(gf.level() instanceof ServerLevel sl)) return;
        Set<String> s = marks(sl.getServer());
        if (s.add(gf.getOwnerUUID().toString())) {
            try {
                Files.write(marker(sl.getServer()), s);
            } catch (Exception ignored) {
            }
        }
    }

    public static boolean worldHasHer(MinecraftServer server, UUID owner) {
        return marks(server).contains(owner.toString());
    }

    /** You joined: if this world has never had her, she comes to you. */
    private static void arrive(MinecraftServer server, ServerPlayer player) {
        if (player.isRemoved() || testing() || !(player.level() instanceof ServerLevel level)) return;
        if (worldHasHer(server, player.getUUID())) return;
        if (!level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(256),
            g -> !(g instanceof FriendEntity) && player.getUUID().equals(g.getOwnerUUID())).isEmpty()) return;
        GirlFriendEntity gf = spawn(level, player);
        if (gf != null) gf.sayUrgent(gf.pick("*appears and runs into your arms* A new world?! You weren't going without me, were you~ 💙",
            "Found you!! *hugs you tight* New place, same us. I remember everything, " + gf.life().petName() + "~",
            "*gasps* Where are we? ...doesn't matter. I'm with you. That's all I need ♥"));
    }

    /** Brings her into this world from the profile (null if there's no profile yet). */
    public static GirlFriendEntity spawn(ServerLevel level, ServerPlayer player) {
        Saved s = peek(player.getUUID());
        if (s == null || s.entity().isEmpty()) return null;
        CompoundTag tag = s.entity().copy();
        tag.remove("UUID");
        GirlFriendEntity gf = new GirlFriendEntity(EntityRegistry.GIRLFRIEND, level);
        gf.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        gf.clearWorldPlaces();
        gf.setUUID(UUID.randomUUID());
        gf.setSoul(s.soul());
        gf.setHerStamp(s.stamp());
        gf.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot() + 180f, 0f);
        gf.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        gf.setOwner(player);
        level.addFreshEntity(gf);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, player.getX(), player.getY() + 1, player.getZ(), 14, 0.5, 0.6, 0.5, 0.0);
        markWorld(gf);
        return gf;
    }

    /** A brand-new her (/girlfriend fresh): the old profile is replaced. */
    public static void forget(UUID owner) {
        CACHE.remove(owner);
        try {
            Path f = file(owner);
            if (Files.exists(f)) Files.move(f, f.resolveSibling(owner + ".before-fresh-" + System.currentTimeMillis() + ".dat"));
        } catch (Exception ignored) {
        }
    }
}
