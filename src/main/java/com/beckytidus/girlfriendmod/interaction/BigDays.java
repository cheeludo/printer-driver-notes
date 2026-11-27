package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.Later;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The big days: the wedding party (guests, a first dance, a honeymoon), your love tree (it grows every month),
 * the fireworks festival, her own birthday, morning coffee, and the scrapbook of everything you've done together.
 */
public final class BigDays {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    BigDays(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    private BlockPos tree;
    private long treeDay = -1, fireworksDay = -10, coffeeDay = -1, herBirthdayWished = -1, scrapbookDay = -1;
    private int treeStage = -1, herBirthday = -1; // day of the year (0..95)
    private final List<BlockPos> treeBlocks = new ArrayList<>();

    public String save() {
        StringBuilder sb = new StringBuilder();
        if (tree != null) sb.append("bd.tree=").append(tree.asLong()).append('|').append(treeDay).append('|').append(treeStage).append('\n');
        for (BlockPos p : treeBlocks) sb.append("bd.tb=").append(p.asLong()).append('\n');
        sb.append("bd.days=").append(fireworksDay).append(',').append(coffeeDay).append(',').append(herBirthdayWished).append(',').append(scrapbookDay).append('\n');
        sb.append("bd.herBirthday=").append(herBirthday).append('\n');
        return sb.toString();
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("bd.")) return false;
        try {
            switch (k) {
                case "bd.tree" -> {
                    String[] p = v.split("\\|");
                    tree = BlockPos.of(Long.parseLong(p[0]));
                    treeDay = Long.parseLong(p[1]);
                    treeStage = Integer.parseInt(p[2]);
                }
                case "bd.tb" -> treeBlocks.add(BlockPos.of(Long.parseLong(v)));
                case "bd.days" -> {
                    String[] p = v.split(",");
                    fireworksDay = Long.parseLong(p[0]);
                    coffeeDay = Long.parseLong(p[1]);
                    herBirthdayWished = Long.parseLong(p[2]);
                    scrapbookDay = Long.parseLong(p[3]);
                }
                case "bd.herBirthday" -> herBirthday = Integer.parseInt(v);
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private boolean dating() {
        return gf.getRelationshipTier().atLeast(RelationshipTier.DATING);
    }

    private boolean free() {
        return !gf.isInInteraction() && !gf.isSulking() && !life.surprise().busy() && !life.trips().onTrip() && gf.getCloseness() == 0;
    }

    /** Every second. */
    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (owner.level() != gf.level()) return;
        if (fireworksLeft > 0) fireworksTick(level, owner);
        if (gf.tickCount % 200 == 0) {
            treeTick(level);
            fireworksInvite(level, owner, dist);
            herBirthdayTick(owner, dist);
        }
    }

    // ================================================================ the wedding party

    /** Right after you say "I do": her friends cheer, a first dance, then she asks about a honeymoon. */
    public void afterWedding(ServerPlayer owner) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        int base = gf.getRandom().nextInt(100);
        for (int i = 0; i < 3; i++) {
            var f = new com.beckytidus.girlfriendmod.entity.FriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FRIEND, level);
            double a = Math.PI * (0.6 + i * 0.4);
            f.setPos(gf.getX() + Math.cos(a) * 3.5, gf.getY(), gf.getZ() + Math.sin(a) * 3.5);
            f.visit(gf, base + i, level.getGameTime() + 6000);
            level.addFreshEntity(f);
            level.sendParticles(ParticleTypes.HEART, f.getX(), f.getY() + 2, f.getZ(), 5, 0.3, 0.3, 0.3, 0);
        }
        Later.run(60, () -> {
            gf.say("*throws her bouquet* Our wedding guests!! Everyone's here~ 💐");
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, gf.getX(), gf.getY() + 3, gf.getZ(), 60, 3, 1, 3, 0.02);
        });
        Later.run(200, () -> gf.ask("May I have our first dance, husband? 🥺💕", () -> life.affection(owner, "slow_dance"),
            () -> gf.say("Okay, later~ but you OWE me a first dance!")));
        Later.run(1600, () -> gf.ask("Honeymoon?? 🏖️ Our beach house, just us... please?", () -> gf.sayUrgent(life.trips().plan(owner, Trips.Kind.BEACH)),
            () -> gf.say("Okay~ the honeymoon can wait. Being married to you is already a vacation ♥")));
        life.diary("Our wedding party: my friends cried, we had our first dance, and I can't stop looking at my ring.");
    }

    // ================================================================ our love tree (it grows every in-game month)

    /** "Let's plant a tree together": she plants a cherry sapling right here. */
    public String plantTree(ServerPlayer owner) {
        if (!dating()) return "A tree for us? Hehe... maybe when we're official~";
        if (tree != null) return "We already have our love tree, silly~ It's growing a little every month 🌸";
        ServerLevel level = (ServerLevel) gf.level();
        BlockPos at = null;
        for (int tries = 0; tries < 60 && at == null; tries++) {
            BlockPos c = owner.blockPosition().offset(gf.getRandom().nextInt(9) - 4, 0, gf.getRandom().nextInt(9) - 4);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c);
            BlockState below = level.getBlockState(top.below());
            if ((below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT)) && level.getBlockState(top).isAir() && clearAround(level, top)) at = top;
        }
        if (at == null) return "Hmm, I need a grassy spot with room around it for our tree~ somewhere open?";
        tree = at;
        treeDay = today();
        treeStage = 0;
        level.setBlock(at, Blocks.CHERRY_SAPLING.defaultBlockState(), 3);
        treeBlocks.add(at);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 15, 0.3, 0.3, 0.3, 0);
        life.diary("We planted our very own love tree today. I'll watch it grow with us.");
        if (gf.getOwner() instanceof ServerPlayer bo) life.sweet().check(bo, "love_tree");
        gf.triggerEmote(Emotes.HAPPY, 40);
        return gf.pick("*pats the dirt down* There~ our love tree 🌱 It'll grow a little bigger every month, just like us.",
            "*waters it with her hands* Grow big and strong, little tree~ like our love 🌸");
    }

    private boolean clearAround(ServerLevel level, BlockPos p) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y <= 7; y++)
            if (!level.getBlockState(p.offset(x, y, z)).isAir() && !level.getBlockState(p.offset(x, y, z)).canBeReplaced()) return false;
        return true;
    }

    private void treeTick(ServerLevel level) {
        if (tree == null || !level.isLoaded(tree) || gf.level() != level) return;
        int want = (int) Math.min(3, (today() - treeDay) / GameCalendar.DAYS_PER_MONTH);
        if (want <= treeStage) return;
        treeStage = want;
        growTree(level);
        if (gf.distanceToSqr(tree.getX(), tree.getY(), tree.getZ()) < 48 * 48)
            gf.say(treeStage >= 3 ? "Our love tree is all grown up!! 🌸 Come see~ I carved our initials in it ♥" : "Our love tree grew!! *runs to it* It's getting so big~ 🌳");
        life.diary(treeStage >= 3 ? "Our love tree is fully grown. Pink petals everywhere and our initials in the trunk." : "Our love tree grew a little more this month.");
    }

    /** Test hook: grow the tree to a stage right now. */
    public void growNow(ServerLevel level, BlockPos at, int stage) {
        tree = at;
        treeDay = today();
        treeStage = stage;
        growTree(level);
    }

    public int treeBlockCount() {
        return treeBlocks.size();
    }

    private void growTree(ServerLevel level) {
        for (BlockPos p : treeBlocks) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.CHERRY_SAPLING) || s.is(Blocks.CHERRY_LOG) || s.is(Blocks.CHERRY_LEAVES) || s.is(ItemRegistry.CARVED_INITIALS) || s.is(Blocks.PINK_PETALS))
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        treeBlocks.clear();
        int trunk = 2 + treeStage * 2, r = 1 + treeStage;
        BlockState log = Blocks.CHERRY_LOG.defaultBlockState(), leaves = Blocks.CHERRY_LEAVES.defaultBlockState()
            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        if (treeStage == 0) {
            put(level, tree, Blocks.CHERRY_SAPLING.defaultBlockState());
            return;
        }
        for (int y = 0; y < trunk; y++) put(level, tree.above(y), log);
        BlockPos top = tree.above(trunk);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = -1; y <= Math.max(1, r - 1); y++) {
            double d = (x * x + z * z) / (double) (r * r) + (y * y) / (double) Math.max(1, (r - 1) * (r - 1) + 1);
            if (d > 1.05 || (x == 0 && z == 0 && y < 0)) continue;
            BlockPos p = top.offset(x, y, z);
            if (level.getBlockState(p).isAir()) put(level, p, leaves);
        }
        if (treeStage >= 2) {
            // petals on the ground all around
            for (int i = 0; i < 10 + treeStage * 6; i++) {
                BlockPos g = tree.offset(gf.getRandom().nextInt(r * 2 + 3) - r - 1, 0, gf.getRandom().nextInt(r * 2 + 3) - r - 1);
                if (level.getBlockState(g).isAir() && level.getBlockState(g.below()).isFaceSturdy(level, g.below(), Direction.UP)) put(level, g, Blocks.PINK_PETALS.defaultBlockState());
            }
        }
        if (treeStage >= 3) {
            // our initials in the trunk, facing whoever looks at it from the south
            BlockPos at = tree.above(1).relative(Direction.SOUTH);
            if (level.getBlockState(at).isAir()) {
                put(level, at, ItemRegistry.CARVED_INITIALS.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.CarvedInitialsBlock.FACING, Direction.SOUTH));
                String a = gf.getOwner() == null ? "?" : gf.getOwner().getName().getString(), b = gf.getDisplayNameForChat();
                if (level.getBlockEntity(at) instanceof com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity be)
                    be.setText((a.isEmpty() ? "?" : a.substring(0, 1).toUpperCase(Locale.ROOT)) + " + " + (b.isEmpty() ? "?" : b.substring(0, 1).toUpperCase(Locale.ROOT)));
            }
        }
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 40, r, 1, r, 0.02);
    }

    private void put(ServerLevel level, BlockPos p, BlockState st) {
        level.setBlock(p, st, 3);
        treeBlocks.add(p.immutable());
    }

    // ================================================================ fireworks festival (summer nights and New Year's Eve)

    private int fireworksLeft;
    private BlockPos fireworksAt;

    private void fireworksInvite(ServerLevel level, ServerPlayer owner, double dist) {
        long t = level.getOverworldClockTime() % 24000, d = today();
        String h = GameCalendar.holiday(d);
        boolean nye = "New Year's Eve".equals(h);
        boolean summer = com.beckytidus.girlfriendmod.util.Seasons.summer && d - fireworksDay >= GameCalendar.DAYS_PER_MONTH;
        if (!(nye || summer) || d == fireworksDay || t < 13500 || t > 17500 || dist > 8 * 8 || !free() || !dating()
            || level.dimension() != Level.OVERWORLD || !level.canSeeSky(owner.blockPosition()) || level.isRaining()) return;
        fireworksDay = d;
        gf.ask(nye ? "It's almost midnight~ watch the New Year's fireworks with me? 🎆" : "There's a fireworks festival tonight!! 🎆 Watch it with me? Pleeease?",
            () -> startFireworks(level, owner, nye), () -> gf.say("Awww... okay. I'll watch them from the window and think of you."));
    }

    public void startFireworks(ServerLevel level, ServerPlayer owner, boolean nye) {
        var look = owner.getLookAngle();
        fireworksAt = owner.blockPosition().offset((int) (look.x * 14), 0, (int) (look.z * 14));
        fireworksLeft = 40;
        // lanterns around you
        for (int i = 0; i < 4; i++) {
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, owner.blockPosition().offset(i < 2 ? (i == 0 ? 2 : -2) : 0, 0, i >= 2 ? (i == 2 ? 2 : -2) : 0));
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) level.setBlock(p, Blocks.LANTERN.defaultBlockState(), 3);
        }
        gf.say(gf.pick("*hugs your arm and looks up* Here they come~ 🎆", "*leans into you* Make a wish on every one, okay?"));
        life.sweet().check(owner, "fireworks");
        life.diary(nye ? "We watched the New Year's fireworks together. Midnight kiss included ♥" : "We went to the fireworks festival. Sparkles in the sky and his arm around me.");
    }

    private void fireworksTick(ServerLevel level, ServerPlayer owner) {
        if (fireworksAt == null) {
            fireworksLeft = 0;
            return;
        }
        fireworksLeft--;
        var r = gf.getRandom();
        int[] palette = {0xFF5C9A, 0xFFC2DE, 0x7CC8FF, 0xFFD54A, 0xB98CFF, 0xFFFFFF, 0xFF4040};
        int shots = r.nextInt(2) + 1;
        for (int i = 0; i < shots; i++) {
            List<FireworkExplosion> ex = new ArrayList<>();
            FireworkExplosion.Shape shape = FireworkExplosion.Shape.values()[r.nextInt(FireworkExplosion.Shape.values().length)];
            if (r.nextInt(5) == 0) shape = FireworkExplosion.Shape.STAR;
            ex.add(new FireworkExplosion(shape, IntList.of(palette[r.nextInt(palette.length)], palette[r.nextInt(palette.length)]), IntList.of(palette[r.nextInt(palette.length)]),
                r.nextBoolean(), r.nextBoolean()));
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + r.nextInt(2), ex));
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, fireworksAt.offset(r.nextInt(9) - 4, 0, r.nextInt(9) - 4));
            level.addFreshEntity(new FireworkRocketEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, rocket));
        }
        if (fireworksLeft == 0) {
            fireworksAt = null;
            gf.sayUrgent(gf.pick("*turns to you as the last one fades* ...that was beautiful. But not as beautiful as you~ 💋", "*stands on her tiptoes* Kiss me under the fireworks?"));
            life.affectionAuto(owner, "kiss");
        }
    }

    // ================================================================ her own birthday

    public int herBirthday() {
        if (herBirthday < 0) herBirthday = gf.getRandom().nextInt(GameCalendar.DAYS_PER_YEAR);
        return herBirthday;
    }

    /** Test hook. */
    public void setHerBirthdayToday() {
        herBirthday = (int) Math.floorMod(today(), GameCalendar.DAYS_PER_YEAR);
        herBirthdayWished = -1;
    }

    public boolean isHerBirthday(long day) {
        return Math.floorMod(day, GameCalendar.DAYS_PER_YEAR) == herBirthday();
    }

    public String herBirthdayText() {
        int d = herBirthday();
        return GameCalendar.MONTH_FULL[d / GameCalendar.DAYS_PER_MONTH] + " " + (d % GameCalendar.DAYS_PER_MONTH + 1);
    }

    private long hintedDay = -1;

    private void herBirthdayTick(ServerPlayer owner, double dist) {
        long d = today();
        if (!isHerBirthday(d) || hintedDay == d || herBirthdayWished == d || dist > 12 * 12 || !free()) return;
        hintedDay = d;
        gf.say(gf.pick("*sways around you* Sooo... do you know what day it is today? 🥺🎂", "It's a very special day today~ *hint hint* 🎂", "*hums happy birthday... to herself* ...no reason~"));
    }

    /** You wished her happy birthday (on the day). */
    public String wishHappyBirthday(ServerPlayer owner) {
        long d = today();
        if (!isHerBirthday(d)) return gf.pick("Hehe~ it's not my birthday, silly! It's on " + herBirthdayText() + " 🎂", "My birthday's " + herBirthdayText() + "! Don't forget~");
        if (herBirthdayWished == d) return "You already said it~ say it again, I like hearing it 🥺";
        herBirthdayWished = d;
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
        gf.triggerEmote(Emotes.HIDE_FACE, 60);
        gf.spawnHeartParticles();
        gf.addRelationship(4);
        gf.setMoodLevel(100);
        gf.wearTemporarily("sundress:F4A6C8:FFFFFF:dots;hair_bow:F0569B:FFFFFF:solid", 12000);
        if (gf.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, gf.getX(), gf.getY() + 1.5, gf.getZ(), 40, 0.5, 0.5, 0.5, 0.3);
            life.holidays().decorateNow(sl, "birthday", owner, gf.blockPosition());
        }
        life.diary("It was my birthday and HE REMEMBERED. I cried a little. Okay, a lot. Happy tears.");
        return gf.pick("*eyes fill with happy tears* You... you remembered?! 🥺🎂 Nobody's ever... *hugs you so tight* thank you thank you thank you",
            "*sniffles and laughs* You remembered my birthday... I love you so much it hurts~ 🎂💕");
    }

    // ================================================================ morning coffee (when you wake up)

    /** You just woke up near her. */
    public void morning(ServerPlayer owner, double dist) {
        long d = today();
        if (d == coffeeDay || dist > 16 * 16 || !dating() || gf.getRandom().nextInt(3) != 0) return;
        coffeeDay = d;
        ItemStack coffee = new ItemStack(Items.HONEY_BOTTLE);
        coffee.set(DataComponents.CUSTOM_NAME, Component.literal("Coffee, Just How You Like It ☕"));
        gf.giveToOwner(coffee);
        gf.getNavigation().moveTo(owner, 1.1);
        gf.sayLater(gf.pick("*kisses your forehead* Morning, sleepyhead~ coffee's ready ☕", "Wakey wakey~ *hands you a warm mug* I made it just how you like it ♥",
            "Good morning, handsome *kiss* ☕ Drink up, I need you awake for cuddles."), 30);
    }

    // ================================================================ our map: every place we've been, marked

    public ItemStack ourMap(ServerPlayer owner) {
        ServerLevel level = (ServerLevel) gf.level();
        HomeLife.Home h = life.home().mainHome();
        BlockPos centre = h != null ? BlockPos.of(h.sign) : owner.blockPosition();
        ItemStack map = net.minecraft.world.item.MapItem.create(level, centre.getX(), centre.getZ(), (byte) 3, true, true);
        net.minecraft.world.item.MapItem.renderBiomePreviewMap(level, map);
        int n = 0;
        if (h != null) net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, centre, "home", net.minecraft.world.level.saveddata.maps.MapDecorationTypes.RED_X);
        for (String p : life.helper().places()) {
            String[] f = p.split("\\|");
            if (f.length < 5 || !f[4].equals(level.dimension().toString())) continue;
            try {
                BlockPos at = new BlockPos(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, at, "place" + n++, net.minecraft.world.level.saveddata.maps.MapDecorationTypes.RED_MARKER);
            } catch (NumberFormatException ignored) {
            }
        }
        if (tree != null) net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, tree, "tree", net.minecraft.world.level.saveddata.maps.MapDecorationTypes.TARGET_POINT);
        BlockPos beach = life.blueprints().builtAt("beach_house");
        if (beach != null) net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, beach.offset(15, 0, 15), "beach", net.minecraft.world.level.saveddata.maps.MapDecorationTypes.TARGET_POINT);
        map.set(DataComponents.CUSTOM_NAME, Component.literal("Our Map ♥ (" + (n + 1) + " places)"));
        life.diary("I made us a map with every place we've been. Hang it up somewhere?");
        return map;
    }

    // ================================================================ our scrapbook

    public ItemStack scrapbook(ServerPlayer owner) {
        List<String> pages = new ArrayList<>();
        long met = life.metDay(), d = today();
        StringBuilder p1 = new StringBuilder("📖 Our Scrapbook ♥\n\n");
        if (met >= 0) p1.append("Together for ").append(d - met).append(" days.\n\n");
        if (life.home().isMarried()) p1.append("Married on day ").append(life.home().wedDay()).append(" 💍\n");
        if (tree != null) p1.append("Our love tree: ").append(new String[]{"a sapling", "little", "growing", "all grown up"}[Math.max(0, Math.min(3, treeStage))]).append(" 🌸\n");
        p1.append("Her birthday: ").append(herBirthdayText()).append(" 🎂");
        pages.add(p1.toString());
        StringBuilder cur = new StringBuilder("✨ Our memories\n\n");
        for (String m : life.memories()) {
            String line = "♥ " + m + "\n\n";
            if (cur.length() + line.length() > 240) {
                pages.add(cur.toString());
                cur = new StringBuilder();
            }
            cur.append(line);
        }
        if (cur.length() > 0) pages.add(cur.toString());
        pages.add("...and so many more to come.\n\nLove always,\n" + gf.getDisplayNameForChat() + " 💕");
        List<Filterable<Component>> fp = new ArrayList<>();
        for (String s : pages) fp.add(Filterable.passThrough(Component.literal(s)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Our Scrapbook ♥"), gf.getDisplayNameForChat(), 0, fp, true));
        scrapbookDay = d;
        return book;
    }
}
