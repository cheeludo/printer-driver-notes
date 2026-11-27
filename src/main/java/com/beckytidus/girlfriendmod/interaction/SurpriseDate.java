package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Now and then, on an evening when you're home, she sneaks off and sets up a little date somewhere pretty: a blanket,
 * candles, a cake and flowers. Then she tells you to come find her. When you get there, the date starts; afterwards
 * she packs everything away. If you never come, she packs up a bit sad.
 */
public final class SurpriseDate {
    private enum Phase { IDLE, SETTING_UP, WAITING, ON_DATE }

    private final GirlFriendEntity gf;
    private final LifeEvents life;
    private Phase phase = Phase.IDLE;
    private BlockPos spot;
    private int ticks;
    private long lastDay = -3;
    private boolean wasFollowing;
    /** Tonight is our anniversary: after the date, a slow dance. */
    private boolean anniv;
    private final List<BlockPos> placed = new ArrayList<>();

    SurpriseDate(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    public boolean busy() {
        return phase != Phase.IDLE;
    }

    String save() {
        StringBuilder b = new StringBuilder("surpriseDay=").append(lastDay).append('\n');
        for (BlockPos p : placed) b.append("surpriseProp=").append(p.asLong()).append('\n');
        return b.toString();
    }

    boolean load(String k, String v) {
        try {
            if (k.equals("surpriseDay")) lastDay = Long.parseLong(v);
            else if (k.equals("surpriseProp")) placed.add(BlockPos.of(Long.parseLong(v)));
            else return false;
        } catch (NumberFormatException ignored) {
        }
        return true;
    }

    /** Called about once a second (every 20 ticks) on the server. */
    void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (phase == Phase.IDLE && !placed.isEmpty()) packUp(level); // left over from before a reload
        switch (phase) {
            case IDLE -> maybeStart(level, owner, dist);
            case SETTING_UP -> setUp(level, owner);
            case WAITING -> waitForYou(level, owner);
            case ON_DATE -> {
                if (gf.getSession() == null && ++ticks > 2) finish(level, owner, true);
            }
        }
    }

    private void maybeStart(ServerLevel level, ServerPlayer owner, double dist) {
        long day = GameCalendar.day(level);
        long t = level.getOverworldClockTime() % 24000;
        if (day - lastDay < 3 || t < 10500 || t > 12200 || gf.getRandom().nextInt(40) != 0) return;
        if (owner.level() != level || dist > 40 * 40 || gf.isInInteraction() || gf.isSulking() || gf.isPassenger() || gf.getCloseness() != 0) return;
        if (!gf.getRelationshipTier().atLeast(com.beckytidus.girlfriendmod.util.RelationshipTier.DATING)) return;
        if (System.getProperty("fabric.client.gametest") != null || System.getenv("GF_SMOKE_TEST") != null) return;
        BlockPos s = findSpot(level, owner);
        if (s == null) return;
        lastDay = day;
        start(level, owner, s);
    }

    /** Begin setting up a surprise at {@code s} (also used by tests). */
    public void start(ServerLevel level, ServerPlayer owner, BlockPos s) {
        spot = s;
        phase = Phase.SETTING_UP;
        ticks = 0;
        wasFollowing = gf.isFollowingOwner();
        gf.setFollowingQuiet(false);
        if (gf.isSitting()) gf.setSittingState(false);
        gf.say(gf.pick("Wait here, okay? Don't follow me!! 🙈", "*grabs a basket and runs off* No peeking~!", "I need to go do... a thing. Stay! Good boy~"));
    }

    /** The anniversary evening: she sets up a date (nearby, or wherever there's room) and then asks you to dance. */
    public void anniversary(ServerLevel level, ServerPlayer owner) {
        if (busy()) return;
        BlockPos s = findSpot(level, owner);
        if (s == null) s = gf.blockPosition();
        start(level, owner, s);
        anniv = true;
        gf.say(gf.pick("It's our anniversary... I have a surprise. Wait here and don't peek!! 💕", "*in a red dress* Happy anniversary~ Give me a minute... no following!"));
    }

    /** Tests: set everything up right away at {@code s}. */
    public void setUpNow(ServerLevel level, ServerPlayer owner, BlockPos s) {
        start(level, owner, s);
        gf.teleportTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        ticks = 600;
        setUp(level, owner);
    }

    /** Tests: pack up and stop. */
    public void cancel(ServerLevel level) {
        packUp(level);
        if (phase != Phase.IDLE) gf.setFollowingQuiet(wasFollowing);
        phase = Phase.IDLE;
    }

    private BlockPos findSpot(ServerLevel level, ServerPlayer owner) {
        Object sunset = gf.sunsetSpotIfHere();
        if (sunset instanceof net.minecraft.world.phys.Vec3 v && v.distanceTo(owner.position()) < 64) {
            BlockPos p = BlockPos.containing(v);
            if (open(level, p)) return p;
        }
        BlockPos home = gf.blockPosition();
        for (int tries = 0; tries < 40; tries++) {
            double a = gf.getRandom().nextDouble() * Math.PI * 2, r = 8 + gf.getRandom().nextInt(12);
            int x = home.getX() + (int) (Math.cos(a) * r), z = home.getZ() + (int) (Math.sin(a) * r);
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(p.getY() - home.getY()) > 6) continue;
            if (open(level, p)) return p;
        }
        return null;
    }

    /** A 3x3 of open, natural ground under the sky. */
    private static boolean open(ServerLevel level, BlockPos p) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos q = p.offset(dx, 0, dz);
            BlockState below = level.getBlockState(q.below());
            if (!below.isFaceSturdy(level, q.below(), Direction.UP) || below.is(Blocks.WATER) || below.is(Blocks.LAVA)) return false;
            if (!level.getBlockState(q).canBeReplaced() || !level.getBlockState(q.above()).isAir() || !level.canSeeSky(q.above())) return false;
            if (!level.getBlockState(q).isAir() && !level.getBlockState(q).canBeReplaced()) return false;
        }
        return true;
    }

    private void setUp(ServerLevel level, ServerPlayer owner) {
        ticks += 20;
        double d = gf.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        if (d > 2.5 * 2.5 && ticks < 600) {
            gf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
            return;
        }
        if (d > 2.5 * 2.5) gf.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        gf.getNavigation().stop();
        lay(level);
        phase = Phase.WAITING;
        ticks = 0;
        String where = (int) Math.sqrt(owner.distanceToSqr(spot.getX(), spot.getY(), spot.getZ())) + " blocks " + Helper.compass(spot.getX() - owner.getX(), spot.getZ() - owner.getZ());
        String msg = gf.pick("Okay!! Close your eyes and come find me~ I'm " + where + " of you 💕", "Ready! Come " + where + "... I have a surprise for you 🙈",
            "Follow the candles~ I'm " + where + " of you ♥");
        if (owner.distanceToSqr(gf) < 20 * 20) gf.sayUrgent(msg);
        else PhoneServer.textFromHer(owner, gf, msg);
    }

    /** Blanket, candles, a cake, flowers. Only into empty spots; everything is remembered and taken back later. */
    private void lay(ServerLevel level) {
        Block blanket = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "picnic_blanket"));
        put(level, spot, blanket.defaultBlockState());
        put(level, spot.east(), blanket.defaultBlockState());
        BlockState candle = candle("pink_candle", 3);
        put(level, spot.north().west(), candle);
        put(level, spot.north().east(2), candle);
        put(level, spot.south().west(), candle("white_candle", 2));
        put(level, spot.south().east(2), Blocks.POTTED_POPPY.defaultBlockState());
        put(level, spot.north(), Blocks.CAKE.defaultBlockState());
        put(level, spot.north().east(), Blocks.POTTED_ALLIUM.defaultBlockState());
        level.sendParticles(ParticleTypes.HEART, spot.getX() + 1, spot.getY() + 0.8, spot.getZ() + 0.5, 10, 0.8, 0.3, 0.8, 0);
    }

    /** A lit candle (looked up by name, so it works whatever the candle blocks are called in code). */
    private static BlockState candle(String name, int count) {
        BlockState st = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name)).defaultBlockState();
        if (st.hasProperty(BlockStateProperties.CANDLES)) st = st.setValue(BlockStateProperties.CANDLES, count);
        if (st.hasProperty(BlockStateProperties.LIT)) st = st.setValue(BlockStateProperties.LIT, true);
        return st.isAir() ? Blocks.TORCH.defaultBlockState() : st;
    }

    private void put(ServerLevel level, BlockPos p, BlockState st) {
        BlockState here = level.getBlockState(p);
        if (!(here.isAir() || here.canBeReplaced()) || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return;
        level.setBlock(p, st, 3);
        placed.add(p.immutable());
    }

    private void waitForYou(ServerLevel level, ServerPlayer owner) {
        ticks += 20;
        gf.getNavigation().stop();
        if (gf.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 4) gf.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        gf.getLookControl().setLookAt(owner, 30, 30);
        if (ticks % 200 == 0 && gf.getRandom().nextBoolean()) level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 2, 0.3, 0.1, 0.3, 0);
        if (owner.level() == level && owner.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) < 4 * 4) {
            gf.say(gf.pick("SURPRISE!! 💕 *jumps into your arms* Do you like it?", "*covers your eyes then lets go* Ta-da~! A date, just for us ♥",
                "You found me~! I made all this for you. Sit with me?"));
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
            var def = GirlfriendContent.interaction("date_picnic");
            String why = def == null ? "no date" : gf.startInteraction(owner, def, true);
            if (why == null) {
                phase = Phase.ON_DATE;
                ticks = 0;
            } else finish(level, owner, true);
            return;
        }
        if (ticks > 4800) {
            // he never came
            String msg = gf.pick("...I guess you were busy. I'll pack it up. 🥺", "The candles burned out... it's okay. Maybe next time? 💔");
            if (owner.distanceToSqr(gf) < 24 * 24) gf.sayUrgent(msg);
            else PhoneServer.textFromHer(owner, gf, msg);
            gf.setMoodLevel(Math.max(0, gf.getMoodLevel() - 10));
            finish(level, owner, false);
        }
    }

    private void finish(ServerLevel level, ServerPlayer owner, boolean happy) {
        packUp(level);
        phase = Phase.IDLE;
        gf.setFollowingQuiet(wasFollowing);
        if (anniv && happy) {
            // the anniversary ends with a slow dance under the stars
            anniv = false;
            var dance = GirlfriendContent.interaction("slow_dance");
            if (dance != null && !gf.isInInteraction()) {
                gf.say("*takes both your hands* One more thing... dance with me? It's our anniversary~ 💃");
                com.beckytidus.girlfriendmod.util.Later.run(40, () -> {
                    if (!gf.isInInteraction() && owner.isAlive() && owner.distanceToSqr(gf) < 8 * 8) gf.startInteraction(owner, dance, true);
                });
            }
            life.diary("Our anniversary date: candles, cake, and a slow dance under the stars.");
        }
        anniv = false;
        if (happy) {
            gf.setMoodLevel(Math.min(100, gf.getMoodLevel() + 20));
            gf.addRelationship(3);
            life.diary("I set up a surprise date and he found me. Candles, cake, us. Best night ever.");
        }
    }

    private void packUp(ServerLevel level) {
        for (BlockPos p : placed) {
            BlockState st = level.getBlockState(p);
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
            if (id.equals("picnic_blanket") || id.endsWith("candle") || st.is(Blocks.CAKE) || id.startsWith("potted_")) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        placed.clear();
    }
}
