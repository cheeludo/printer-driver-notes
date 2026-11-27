package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pet bunnies: feed a wild rabbit carrots, a golden carrot or dandelions and it may become yours.
 * Your bunny follows you (teleports if you get too far), never despawns, and stays put if you sneak + right-click it.
 */
public final class PetBunnies {
    public static final String OWNER = "gf_bunny_owner:";
    public static final String STAY = "gf_bunny_stay";
    /** Where a sitting bunny was told to stay ("gf_bunny_at:x,y,z"), so it's put back if anything moves it. */
    public static final String AT = "gf_bunny_at:";
    private static final String[] NAMES = {"Mochi", "Clover", "Biscuit", "Bun Bun", "Cinnamon", "Marshmallow", "Pudding", "Daisy", "Peaches", "Cocoa"};

    private PetBunnies() {
    }

    public static String ownerOf(Rabbit r) {
        for (String t : r.entityTags()) if (t.startsWith(OWNER)) return t.substring(OWNER.length());
        return null;
    }

    public static boolean isFood(ItemStack s) {
        return s.is(Items.CARROT) || s.is(Items.GOLDEN_CARROT) || s.is(Items.DANDELION);
    }

    /** Make a rabbit someone's pet bunny. */
    public static void adopt(Rabbit r, ServerPlayer owner, String name) {
        r.addTag(OWNER + owner.getUUID());
        r.setPersistenceRequired();
        r.setCustomName(Component.literal(name).withColor(0xFF9FD0));
        if (r.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, r.getX(), r.getY() + 0.6, r.getZ(), 7, 0.3, 0.3, 0.3, 0);
    }

    public static String randomName(net.minecraft.util.RandomSource r) {
        return NAMES[r.nextInt(NAMES.length)];
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(entity instanceof Rabbit rabbit)) return InteractionResult.PASS;
            ItemStack held = player.getItemInHand(hand);
            String owner = ownerOf(rabbit);
            if (owner == null) {
                if (!isFood(held)) return InteractionResult.PASS;
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                if (!player.getAbilities().instabuild) held.shrink(1);
                ServerLevel sl = (ServerLevel) level;
                int chance = held.is(Items.GOLDEN_CARROT) ? 1 : 3;
                if (rabbit.getRandom().nextInt(chance) == 0 && player instanceof ServerPlayer sp) {
                    adopt(rabbit, sp, randomName(rabbit.getRandom()));
                    sl.playSound(null, rabbit.blockPosition(), SoundEvents.RABBIT_AMBIENT, SoundSource.NEUTRAL, 1f, 1.4f);
                    sp.sendSystemMessage(Component.literal(rabbit.getCustomName().getString() + " is your bunny now! (sneak + right-click: sit / follow)").withColor(0xFF9FD0), true);
                    for (GirlFriendEntity gf : sl.getEntitiesOfClass(GirlFriendEntity.class, sp.getBoundingBox().inflate(16), g -> g.isOwnedBy(sp))) {
                        gf.say(gf.pick("A BUNNY!! *squeals* Can I hold it? Pleeease?", "Oh my gosh, it's so tiny and fluffy... we're keeping it. Forever.",
                            "*gently pets the bunny* Hi, " + rabbit.getCustomName().getString() + "~ I'm your mommy now. ...and that's your daddy. Or, um, other mommy~"));
                        gf.life().diary("We tamed a bunny named " + rabbit.getCustomName().getString() + "!! I'm in love. (Still more in love with him though.)");
                    }
                } else {
                    sl.sendParticles(ParticleTypes.SMOKE, rabbit.getX(), rabbit.getY() + 0.5, rabbit.getZ(), 4, 0.2, 0.2, 0.2, 0);
                }
                return InteractionResult.SUCCESS;
            }
            if (!owner.equals(player.getStringUUID())) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (isFood(held)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                rabbit.heal(4);
                if (rabbit.getRandom().nextInt(4) == 0)
                    for (GirlFriendEntity gf : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(12), g -> g.isOwnedBy(player))) {
                        gf.say(gf.pick("Hey! I'm cuter than the bunny. ...okay, it's close.", "*pouts* Pet ME like that~", "Spoiling " + rabbit.getName().getString() + " again? ...fine, " + rabbit.getName().getString() + " IS adorable."));
                        break;
                    }
                ((ServerLevel) level).sendParticles(ParticleTypes.HEART, rabbit.getX(), rabbit.getY() + 0.6, rabbit.getZ(), 3, 0.2, 0.2, 0.2, 0);
                return InteractionResult.SUCCESS;
            }
            if (player.isShiftKeyDown()) {
                toggleStay(rabbit, player);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    /** Sneak + right-click: sit here / follow me again. */
    public static void toggleStay(Rabbit rabbit, net.minecraft.world.entity.player.Player player) {
        boolean stay = !rabbit.entityTags().contains(STAY);
        if (stay) rabbit.addTag(STAY);
        else rabbit.removeTag(STAY);
        sit(rabbit, stay);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[girlfriend] bunny {} -> {} (noAi={}, onGround={})", rabbit.getName().getString(), stay ? "sit" : "follow", rabbit.isNoAi(), rabbit.onGround());
        if (player instanceof ServerPlayer sp)
            sp.sendSystemMessage(Component.literal(rabbit.getName().getString() + (stay ? " sits and stays here." : " will follow you.")).withColor(0xFF9FD0), true);
    }

    /** Sitting: the bunny stops hopping around (no AI while it sits, so it stays exactly where it is). */
    private static void sit(Rabbit r, boolean sit) {
        for (String t : java.util.List.copyOf(r.entityTags())) if (t.startsWith(AT)) r.removeTag(t);
        if (sit) r.addTag(AT + (int) Math.floor(r.getX()) + "," + (int) Math.floor(r.getY()) + "," + (int) Math.floor(r.getZ()));
        r.getNavigation().stop();
        r.setDeltaMovement(0, r.getDeltaMovement().y, 0);
        r.setNoAi(sit && r.onGround());
    }

    /** Bunnies follow their owner, or sit where you told them to. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            String id = OWNER + p.getUUID();
            // sitting bunnies: settle down once they've landed; never left floating if the ground goes away
            for (Rabbit r : p.level().getEntitiesOfClass(Rabbit.class, p.getBoundingBox().inflate(64), r -> r.entityTags().contains(id) && r.entityTags().contains(STAY))) {
                // put back if it wandered off (pushed, knocked back, or its AI got switched back on)
                for (String t : r.entityTags()) {
                    if (!t.startsWith(AT)) continue;
                    String[] f = t.substring(AT.length()).split(",");
                    try {
                        double x = Integer.parseInt(f[0]) + 0.5, y = Integer.parseInt(f[1]), z = Integer.parseInt(f[2]) + 0.5;
                        if (r.distanceToSqr(x, y, z) > 2.5 * 2.5) {
                            r.teleportTo(x, y, z);
                            r.getNavigation().stop();
                        }
                    } catch (RuntimeException ignored) {
                    }
                }
                if (!r.isNoAi() && r.onGround()) {
                    r.getNavigation().stop();
                    r.setDeltaMovement(0, r.getDeltaMovement().y, 0);
                    r.setNoAi(true);
                }
                else if (r.isNoAi() && r.level().getBlockState(r.blockPosition().below()).getCollisionShape(r.level(), r.blockPosition().below()).isEmpty()
                    && r.level().getBlockState(r.blockPosition()).getCollisionShape(r.level(), r.blockPosition()).isEmpty()) r.setNoAi(false);
            }
            for (Rabbit r : p.level().getEntitiesOfClass(Rabbit.class, p.getBoundingBox().inflate(48), r -> r.entityTags().contains(id) && !r.entityTags().contains(STAY))) {
                double d = r.distanceToSqr(p);
                if (d > 24 * 24 && p.onGround()) r.teleportTo(p.getX() + r.getRandom().nextInt(3) - 1, p.getY(), p.getZ() + r.getRandom().nextInt(3) - 1);
                else if (d > 4 * 4) r.getNavigation().moveTo(p, 1.4);
            }
        }
    }
}
