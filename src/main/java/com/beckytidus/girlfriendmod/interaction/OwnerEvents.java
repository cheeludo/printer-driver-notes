package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;

import java.util.Optional;
import java.util.UUID;

/** Your death (inside jokes + she rescues your things) and her compass. */
public final class OwnerEvents {
    private static final java.util.Map<UUID, Long> LAST_CHEER = new java.util.HashMap<>();

    private OwnerEvents() {
    }

    /** Where each player was a moment ago (to know who was right next to them when they went through a portal). */
    private static final java.util.Map<java.util.UUID, net.minecraft.world.phys.Vec3> LAST_SPOT = new java.util.HashMap<>();

    /**
     * Through a portal (Nether, End, back home): if she was following you and close by, she comes with you, a step
     * behind you, instead of being left on the other side.
     */
    public static int bringAlong(ServerPlayer player, ServerLevel from, ServerLevel to) {
        net.minecraft.world.phys.Vec3 was = LAST_SPOT.getOrDefault(player.getUUID(), player.position());
        int n = 0;
        for (GirlFriendEntity gf : from.getEntitiesOfClass(GirlFriendEntity.class, new net.minecraft.world.phys.AABB(was, was).inflate(24),
            g -> g.isAlive() && !(g instanceof FriendEntity) && g.isOwnedBy(player) && g.isFollowingOwner() && !g.isInInteraction() && !g.isPassenger())) {
            net.minecraft.world.phys.Vec3 look = player.getLookAngle();
            double x = player.getX() - look.x * 1.5, z = player.getZ() - look.z * 1.5;
            String key = to.dimension().toString(); // "ResourceKey[minecraft:dimension / minecraft:the_nether]"
            String dim = key.substring(key.lastIndexOf(" / ") + 3).replace("]", "").trim();
            String cmd = String.format(java.util.Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f", dim, gf.getUUID(), x, player.getY(), z);
            to.getServer().getCommands().performPrefixedCommand(to.getServer().createCommandSourceStack().withSuppressedOutput(), cmd);
            n++;
        }
        return n;
    }

    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 10 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) LAST_SPOT.put(p.getUUID(), p.position());
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
            int n = bringAlong(player, origin, destination);
            if (n > 0) for (GirlFriendEntity gf : destination.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(8), g -> g.isOwnedBy(player)))
                gf.say(gf.pick("Wait for me~! *hops through after you*", "Where you go, I go.", "Ooh, where are we? *holds your arm*"));
        });
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return;
            for (GirlFriendEntity gf : sl.getEntitiesOfClass(GirlFriendEntity.class, sp.getBoundingBox().inflate(32), g -> g.isAlive() && !(g instanceof FriendEntity) && g.isOwnedBy(sp)))
                gf.life().helper().onLogBroken(sl, pos, state);
        });
        // you beat a monster near her: she cheers you on (now and then)
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof net.minecraft.world.entity.monster.Enemy) || !(source.getEntity() instanceof ServerPlayer hero)) return;
            long now = hero.level().getGameTime();
            if (now - LAST_CHEER.getOrDefault(hero.getUUID(), -10_000L) < 2400 || hero.getRandom().nextInt(3) != 0) return;
            for (GirlFriendEntity gf : ((ServerLevel) hero.level()).getEntitiesOfClass(GirlFriendEntity.class, hero.getBoundingBox().inflate(16),
                g -> g.isAlive() && !(g instanceof FriendEntity) && g.isOwnedBy(hero) && !g.isInInteraction())) {
                LAST_CHEER.put(hero.getUUID(), now);
                gf.say(gf.pick("My hero~ Good boy!", "*claps* Good boy! You got it!", "That's my good boy~ You okay?", "Wow... good boy. Come here, let me check you're not hurt.",
                    "Who's my brave boy? You are~"));
                break;
            }
        });
        // after you respawn: where you died, so you can go get your things
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            String[] d = DEATHS.remove(newPlayer.getUUID());
            if (alive || d == null) return;
            String here = newPlayer.level().dimension().toString();
            boolean same = here.equals(d[0]);
            int x = Integer.parseInt(d[1]), y = Integer.parseInt(d[2]), z = Integer.parseInt(d[3]);
            String where = same ? (int) Math.sqrt(newPlayer.blockPosition().distSqr(new net.minecraft.core.BlockPos(x, y, z))) + " blocks away"
                : "in " + d[0].substring(d[0].lastIndexOf(" / ") + 3).replace("]", "").replace("minecraft:", "").replace('_', ' ');
            newPlayer.sendSystemMessage(com.beckytidus.girlfriendmod.util.GirlfriendText.info("You died at " + x + ", " + y + ", " + z + " (" + where
                + "). Your things stay there for about 5 minutes. She'll go looking for them if she's close."));
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player)) return;
            DEATHS.put(player.getUUID(), new String[]{player.level().dimension().toString(), String.valueOf(player.getBlockX()), String.valueOf(player.getBlockY()),
                String.valueOf(player.getBlockZ())});
            ServerLevel level = (ServerLevel) player.level();
            String how = source.getMsgId();
            if (source.getEntity() != null && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(source.getEntity().getType()).getPath().equals("creeper")) how = "creeper";
            for (GirlFriendEntity gf : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(512),
                g -> g.isAlive() && !(g instanceof FriendEntity) && g.isOwnedBy(player))) {
                gf.life().home().onOwnerDied(how);
                gf.life().home().startRescue(level, player.blockPosition());
                // her part of the world stays loaded until you're back on your feet (with you dead nothing kept it loaded:
                // she was put away with it, left behind where you died while you respawned far off)
                int cx = gf.getBlockX() >> 4, cz = gf.getBlockZ() >> 4;
                level.setChunkForced(cx, cz, true);
                AFTER_DEATH_HER.put(player.getUUID(), new AfterDeath(level.dimension(), gf.getUUID(), cx, cz, true, level.getGameTime()));
            }
        });
    }

    // ---------------------------------------------------------------- after you die

    /** You died: where she is (her chunk kept loaded) until she's back with you. */
    record AfterDeath(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, UUID her, int cx, int cz, boolean weForced, long since) {
    }

    static final java.util.Map<UUID, AfterDeath> AFTER_DEATH_HER = new java.util.concurrent.ConcurrentHashMap<>();
    /** For tests: times she caught up with you after you respawned far away. */
    public static int caughtUp;

    /**
     * Every tick: once you're alive again, she comes to you (after picking up your things where you died, if she's doing
     * that); her chunk is let go. If she was told to wait, she stays where she is.
     */
    public static void tickAfterDeath(MinecraftServer server) {
        if (AFTER_DEATH_HER.isEmpty()) return;
        for (var it = AFTER_DEATH_HER.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            AfterDeath a = e.getValue();
            ServerLevel level = server.getLevel(a.dim());
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            boolean stale = level == null || level.getGameTime() - a.since > 20 * 60 * 10; // (ten minutes: give up)
            if (!stale && (p == null || !p.isAlive())) continue; // still dead (or logged off): wait
            GirlFriendEntity gf = level == null ? null : level.getEntity(a.her()) instanceof GirlFriendEntity g ? g : null;
            if (!stale && gf != null && gf.isAlive() && gf.life().home().rescuing()) continue; // she's still picking your things up
            boolean far = gf != null && (gf.level() != p.level() || gf.distanceToSqr(p) > 24 * 24);
            // (the scene her rescue started as you went down, or a seat, can't go on with you far away: it ends)
            if (!stale && far && gf.isAlive() && gf.isFollowingOwner()) {
                if (gf.getSession() != null) gf.getSession().stop(p);
                if (gf.isPassenger()) gf.stopRiding();
            }
            if (!stale && gf != null && gf.isAlive() && gf.isFollowingOwner() && gf.getSession() == null && !gf.isPassenger() && far) {
                net.minecraft.world.phys.Vec3 look = p.getLookAngle();
                double x = p.getX() - look.x * 1.6, z = p.getZ() - look.z * 1.6;
                gf.teleportTo((ServerLevel) p.level(), x, p.getY(), z, java.util.Set.of(), p.getYRot(), 0, true);
                caughtUp++;
                GirlFriendEntity there = ((ServerLevel) p.level()).getEntity(a.her()) instanceof GirlFriendEntity g2 ? g2 : gf;
                there.say(there.pick("*runs up, out of breath* There you are!! Don't scare me like that.", "*throws her arms around you* You're okay. You're okay.",
                    "Found you~ *catches her breath* I wasn't going to leave you on your own."));
            }
            if (a.weForced() && level != null) level.setChunkForced(a.cx(), a.cz(), false);
            it.remove();
        }
    }

    // ---------------------------------------------------------------- her compass

    public static final String COMPASS_TAG = "girlfriend_compass";
    /** Where each player last died: dimension, x, y, z. */
    private static final java.util.Map<java.util.UUID, String[]> DEATHS = new java.util.HashMap<>();

    /** Right-click her with a plain compass: it becomes "<Name>'s Compass ♥" and always points to her. */
    public static boolean makeCompass(ServerPlayer player, GirlFriendEntity gf, ItemStack held) {
        if (!held.is(Items.COMPASS) || held.has(DataComponents.LODESTONE_TRACKER) || held.has(DataComponents.CUSTOM_DATA)) return false;
        ItemStack compass = held.split(1);
        CompoundTag tag = new CompoundTag();
        tag.putString(COMPASS_TAG, gf.getUUID().toString());
        compass.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        compass.set(DataComponents.CUSTOM_NAME, Component.literal(gf.getDisplayNameForChat() + "'s Compass ♥"));
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(gf.level().dimension(), gf.blockPosition())), false));
        if (!player.getInventory().add(compass)) player.drop(compass, false, net.minecraft.util.Prediction.SERVER_ONLY);
        gf.say(gf.pick("A compass that always points to me? *giggles* Now you'll never lose me~", "*kisses the compass* There. Now it knows the way to my heart."));
        gf.spawnHeartParticles();
        return true;
    }

    public static void tickCompasses(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.is(Items.COMPASS)) continue;
                CustomData data = s.get(DataComponents.CUSTOM_DATA);
                if (data == null) continue;
                String id = data.copyTag().getStringOr(COMPASS_TAG, "");
                if (id.isEmpty()) continue;
                GlobalPos target = null;
                try {
                    UUID uuid = UUID.fromString(id);
                    for (ServerLevel l : server.getAllLevels()) {
                        if (l.getEntity(uuid) instanceof GirlFriendEntity g) {
                            target = GlobalPos.of(l.dimension(), g.blockPosition());
                            break;
                        }
                    }
                } catch (IllegalArgumentException ignored) {
                }
                if (target == null) target = PhoneServer.lastKnown(player.getUUID());
                if (target != null) s.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(target), false));
            }
        }
    }
}
