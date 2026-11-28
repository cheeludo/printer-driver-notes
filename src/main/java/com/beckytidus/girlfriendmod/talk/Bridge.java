package com.beckytidus.girlfriendmod.talk;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Her {@link World} in the game: you, her, and where you both are. She may be unloaded (texting from home). */
public final class Bridge implements World {
    private final GirlFriendEntity gf;
    private final ServerPlayer player;
    private final Mind mind;
    private final String name, herActivity;
    private final long seed;
    private final Random random;

    public Bridge(GirlFriendEntity gf, ServerPlayer player, Mind mind, String fallbackName, String fallbackActivity, long seed) {
        this.gf = gf;
        this.player = player;
        this.mind = mind;
        this.name = gf != null ? gf.getDisplayNameForChat() : fallbackName;
        this.herActivity = gf != null ? com.beckytidus.girlfriendmod.phone.PhoneServer.activityOf(gf) : fallbackActivity;
        this.seed = gf != null ? gf.getUUID().getMostSignificantBits() : seed;
        this.random = new Random(player.getRandom().nextLong());
    }

    /** Her talking to you, with her mind. */
    public static Brain brain(GirlFriendEntity gf, ServerPlayer player) {
        Mind m = Mind.of(gf.getUUID());
        Mind.own(player.getUUID(), gf.getUUID());
        return new Brain(new Bridge(gf, player, m, "", "", 0), m);
    }

    @Override
    public String herName() {
        return name;
    }

    @Override
    public String pet() {
        if (gf != null) return gf.life().petName();
        return mind.lastTier >= 2 ? (random.nextBoolean() ? "baby" : "babe") : "you";
    }

    @Override
    public String hisName() {
        return gf != null ? gf.callName(player) : player.getName().getString();
    }

    @Override
    public int tier() {
        return gf != null ? Math.min(5, gf.getRelationshipTier().ordinal()) : mind.lastTier;
    }

    @Override
    public int mood() {
        return gf != null ? gf.getMoodLevel() : mind.lastMood;
    }

    @Override
    public boolean clingy() {
        return gf != null && gf.isClingy();
    }

    private ServerLevel level() {
        return (ServerLevel) player.level();
    }

    @Override
    public long day() {
        return GameCalendar.day(level());
    }

    @Override
    public long time() {
        return level().getOverworldClockTime() % 24000L;
    }

    @Override
    public String weather() {
        ServerLevel l = level();
        BlockPos p = player.blockPosition();
        if (l.isThundering() && l.isRainingAt(p.above())) return "thunder";
        if (l.isRaining()) {
            if (l.getBiome(p).value().coldEnoughToSnow(p, l.getSeaLevel())) return "snow";
            if (l.isRainingAt(p.above())) return "rain";
        }
        return "clear";
    }

    @Override
    public String biome() {
        String b = level().getBiome(player.blockPosition()).getRegisteredName();
        int c = b.indexOf(':');
        return (c >= 0 ? b.substring(c + 1) : b).replace('_', ' ');
    }

    @Override
    public String dimension() {
        if (player.level().dimension() == Level.NETHER) return "nether";
        if (player.level().dimension() == Level.END) return "end";
        return "overworld";
    }

    @Override
    public String hisActivity() {
        return Senses.activity(player);
    }

    @Override
    public String herRoutine() {
        return gf != null ? gf.getRoutineStatus() : "";
    }

    @Override
    public String herActivity() {
        return herActivity;
    }

    @Override
    public boolean together() {
        return gf != null && gf.level() == player.level() && gf.distanceToSqr(player) < 24 * 24;
    }

    @Override
    public float hisHealth() {
        return player.getHealth() / Math.max(1f, player.getMaxHealth());
    }

    @Override
    public float hisHunger() {
        return player.getFoodData().getFoodLevel() / 20f;
    }

    @Override
    public boolean underground() {
        return player.getY() < 50 && !level().canSeeSky(player.blockPosition());
    }

    @Override
    public String nearbyMob() {
        var mobs = level().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, player.getBoundingBox().inflate(12), e -> e.isAlive());
        if (mobs.isEmpty()) return "";
        mobs.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        return mobs.get(0).getType().getDescription().getString().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public List<String> memories() {
        if (gf == null) return List.of();
        return gf.life().memories();
    }

    @Override
    public String profile(String key) {
        return gf != null ? gf.getProfile(key) : "";
    }

    @Override
    public long seed() {
        return seed;
    }

    @Override
    public Random random() {
        return random;
    }

    @Override
    public String topicLine(String text) {
        if (gf == null) return null;
        return com.beckytidus.girlfriendmod.dialogue.DialogueData.pickReply(text, gf, random.nextFloat());
    }
}
