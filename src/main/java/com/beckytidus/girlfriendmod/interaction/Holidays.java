package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.block.StorageBlockEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Holiday decorating: Christmas (all of December up to New Year's Eve), Valentine's (the day before and the day)
 * and your birthday. She walks around the house putting decorations up, then takes down only what she put up.
 */
public final class Holidays {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Holidays(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    /** What's up right now ("" none, "christmas", "valentine", "birthday"). */
    private String up = "";
    /** Decorations she placed: "pos|block id". */
    private final List<String> placed = new ArrayList<>();
    private long outfitDay = -1;
    private final Deque<Object[]> todo = new ArrayDeque<>(); // {BlockPos, BlockState} to put up, or {BlockPos, null} to take down
    private int walkTicks;

    public String save() {
        return "hol.up=" + up + "\nhol.placed=" + String.join(",", placed) + "\nhol.outfit=" + outfitDay + "\n";
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("hol.")) return false;
        switch (k) {
            case "hol.up" -> up = v;
            case "hol.placed" -> {
                for (String p : v.split(",")) if (p.contains("|")) placed.add(p);
            }
            case "hol.outfit" -> {
                try {
                    outfitDay = Long.parseLong(v.trim());
                } catch (NumberFormatException ignored) {
                }
            }
            default -> {
            }
        }
        return true;
    }

    public String current() {
        return up;
    }

    /** The holiday that should be decorated for today. */
    private String wanted(long d) {
        if (GameCalendar.isBirthday(d, gf.getProfile("birthday"))) return "birthday";
        int m = GameCalendar.month(d), dom = GameCalendar.dayOfMonth(d);
        if (m == 11 && dom <= 7) return "christmas";
        if (m == 1 && (dom == 3 || dom == 4)) return "valentine";
        return "";
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
    }

    private boolean atMainHome() {
        HomeLife.Home h = life.home().mainHome();
        return h != null && life.home().activeHome() == h && gf.inZone(gf.blockPosition());
    }

    private boolean free() {
        return !gf.isInInteraction() && !gf.isSulking() && !life.surprise().busy() && !life.trips().onTrip() && gf.getCloseness() == 0 && !gf.isFollowingOwner();
    }

    // ================================================================ tick (every second)

    private long testUntil;

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (owner.level() != gf.level() || level.getGameTime() < testUntil) return;
        long d = GameCalendar.day(level);
        if (!todo.isEmpty()) {
            work(level);
            return;
        }
        if (gf.tickCount % 100 != 0) {
            holidayLook(owner, dist, d);
            return;
        }
        String want = wanted(d);
        if (want.equals(up) || !atMainHome() || !free()) return;
        if (!up.isEmpty()) takeDown(level, dist);
        else plan(level, want, owner, dist, gf.blockPosition());
    }

    /** Walks to the next spot and puts it up / takes it down. */
    private void work(ServerLevel level) {
        if (!anyZone && (gf.isInInteraction() || gf.isSulking() || gf.getCloseness() != 0)) return;
        Object[] next = todo.peek();
        BlockPos p = (BlockPos) next[0];
        boolean far = gf.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) > 3.5 * 3.5;
        if (far && gf.isFollowingOwner()) return; // she finishes when she's back home
        if (far && walkTicks++ < 8) {
            if (walkTicks % 3 == 1) gf.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.9);
            return;
        }
        walkTicks = 0;
        todo.poll();
        if (!level.isLoaded(p)) return;
        BlockState st = (BlockState) next[1];
        if (st == null) {
            String entry = (String) next[2];
            String id = entry.substring(entry.indexOf('|') + 1);
            BlockState now = level.getBlockState(p);
            if (BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString().equals(id)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            placed.remove(entry);
        } else {
            if (!level.getBlockState(p).isAir() || !st.canSurvive(level, p)) return;
            level.setBlock(p, st, 3);
            if (st.is(ItemRegistry.PRESENT) && level.getBlockEntity(p) instanceof StorageBlockEntity be) {
                be.add(life.handmadeGift());
                be.from = "her";
            }
            placed.add(p.asLong() + "|" + BuiltInRegistries.BLOCK.getKey(st.getBlock()));
        }
        gf.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        level.playSound(null, p, st == null ? SoundEvents.WOOL_BREAK : SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        if (st != null) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0);
        if (todo.isEmpty()) finished();
    }

    private void finished() {
        if (up.isEmpty()) {
            gf.say(gf.pick("*packs the decorations into a box* All put away~ Until next time ♥", "Decorations down! *sighs* I'll miss them..."));
            return;
        }
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.CHEER, 30);
        gf.say(switch (up) {
            case "christmas" -> gf.pick("Done!! 🎄 Our home looks like a Christmas card~ Come look!", "*steps back* Ta-da~ It's officially Christmas in here! ✨");
            case "valentine" -> gf.pick("*lights the last candle* There~ Our home is all love-y now 💕", "Hearts everywhere! Happy almost-Valentine's, my love~ ♥");
            default -> gf.pick("SURPRISE!! 🎉 I decorated everything for your birthday!", "*throws confetti* Happy birthday, " + life.petName() + "!! Make a wish on the cake~ 🎂");
        });
        life.diary(switch (up) {
            case "christmas" -> "I decorated our home for Christmas. Candles, banners, the tree... it's so cozy.";
            case "valentine" -> "I decorated for Valentine's Day. Candles and hearts everywhere.";
            default -> "I decorated the whole house for his birthday!";
        });
    }

    private void takeDown(ServerLevel level, double dist) {
        String was = up;
        up = "";
        if (placed.isEmpty()) return;
        for (String e : new ArrayList<>(placed)) {
            try {
                todo.add(new Object[]{BlockPos.of(Long.parseLong(e.substring(0, e.indexOf('|')))), null, e});
            } catch (NumberFormatException ex) {
                placed.remove(e);
            }
        }
        if (dist < 24 * 24) gf.say(switch (was) {
            case "christmas" -> gf.pick("Christmas is over... *sniff* time to take the decorations down~", "Bye bye, Christmas~ *starts packing up*");
            case "valentine" -> "Valentine's is over~ but I'll love you just as much tomorrow. *starts tidying up*";
            default -> "Birthday's over~ *takes down the banners* Hope it was the best one yet ♥";
        });
    }

    // ================================================================ planning where things go

    private void plan(ServerLevel level, String kind, ServerPlayer owner, double dist, BlockPos c) {
        List<BlockPos> floor = new ArrayList<>(), walls = new ArrayList<>(), ceiling = new ArrayList<>();
        List<Direction> wallDirs = new ArrayList<>();
        var r = gf.getRandom();
        for (int tries = 0; tries < 400 && (floor.size() < 12 || walls.size() < 10 || ceiling.size() < 6); tries++) {
            BlockPos p = c.offset(r.nextInt(25) - 12, r.nextInt(5) - 2, r.nextInt(25) - 12);
            if (!(anyZone || gf.inZone(p)) || !level.isLoaded(p) || !level.getBlockState(p).isAir() || !roofed(level, p) || taken(p, floor, walls, ceiling)) continue;
            boolean onFloor = level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
            if (onFloor && level.getBlockState(p.above()).isAir() && floor.size() < 12) {
                int solid = 0, open = 0;
                boolean door = false;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockState n = level.getBlockState(p.relative(dir));
                    if (n.isAir()) open++;
                    else if (n.isFaceSturdy(level, p.relative(dir), dir.getOpposite())) solid++;
                    if (n.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) door = true;
                }
                if (solid >= 1 && open >= 2 && !door) floor.add(p.immutable());
                continue;
            }
            if (!onFloor && level.getBlockState(p.above()).isFaceSturdy(level, p.above(), Direction.DOWN) && level.getBlockState(p.below()).isAir() && ceiling.size() < 6) {
                ceiling.add(p.immutable());
                continue;
            }
            if (!onFloor && level.getBlockState(p.below()).isAir() && walls.size() < 10) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockPos w = p.relative(dir.getOpposite());
                    if (!level.getBlockState(w).isFaceSturdy(level, w, dir)) continue;
                    walls.add(p.immutable());
                    wallDirs.add(dir);
                    break;
                }
            }
        }
        if (floor.size() + walls.size() < 4) {
            if (anyZone) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK holiday spots: floor={} walls={} ceiling={}", floor.size(), walls.size(), ceiling.size());
            return;
        }
        up = kind;
        String[] bannerColors = switch (kind) {
            case "christmas" -> new String[]{"red", "green", "white"};
            case "valentine" -> new String[]{"pink", "red", "magenta"};
            default -> new String[]{"yellow", "light_blue", "lime", "pink", "orange", "purple"};
        };
        String[] candleColors = switch (kind) {
            case "christmas" -> new String[]{"red", "green", "white"};
            case "valentine" -> new String[]{"pink", "red", "magenta", "white"};
            default -> new String[]{"yellow", "light_blue", "lime", "pink", "orange"};
        };
        int fi = 0;
        // the centerpiece
        if (kind.equals("christmas") && SceneActions.find(level, c, 24, st -> st.is(ItemRegistry.CHRISTMAS_TREE)) == null && fi < floor.size()) {
            todo.add(new Object[]{floor.get(fi++), ItemRegistry.CHRISTMAS_TREE.defaultBlockState()});
        }
        if (kind.equals("birthday") && fi < floor.size()) {
            Block cake = block(r.nextBoolean() ? "pink_candle_cake" : "candle_cake");
            todo.add(new Object[]{floor.get(fi++), cake.defaultBlockState().setValue(CandleCakeBlock.LIT, true)});
            for (int i = 0; i < 2 && fi < floor.size(); i++) {
                DyeColor[] paper = {DyeColor.PINK, DyeColor.LIGHT_BLUE, DyeColor.YELLOW, DyeColor.LIME};
                todo.add(new Object[]{floor.get(fi++), ItemRegistry.PRESENT.defaultBlockState().setValue(FurnitureBlock.COLOR, paper[r.nextInt(paper.length)])
                    .setValue(FurnitureBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(r))});
            }
        }
        if (kind.equals("valentine")) {
            Block[] pots = {Blocks.POTTED_POPPY, Blocks.POTTED_PINK_TULIP, Blocks.POTTED_RED_TULIP, Blocks.POTTED_ALLIUM};
            for (int i = 0; i < 3 && fi < floor.size(); i++) todo.add(new Object[]{floor.get(fi++), pots[r.nextInt(pots.length)].defaultBlockState()});
        }
        // candles along the walls
        for (int i = 0; i < 5 && fi < floor.size(); i++) {
            Block candle = block(candleColors[r.nextInt(candleColors.length)] + "_candle");
            todo.add(new Object[]{floor.get(fi++), candle.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + r.nextInt(3)).setValue(CandleBlock.LIT, true)});
        }
        // banners on the walls
        for (int i = 0; i < walls.size() && i < 8; i++) {
            Block banner = block(bannerColors[Math.floorMod(i, bannerColors.length)] + "_wall_banner");
            todo.add(new Object[]{walls.get(i), banner.defaultBlockState().setValue(WallBannerBlock.FACING, wallDirs.get(i))});
        }
        // little lights from the ceiling
        for (int i = 0; i < ceiling.size() && i < (kind.equals("christmas") ? 6 : 3); i++) {
            todo.add(new Object[]{ceiling.get(i), (kind.equals("christmas") && i % 2 == 1 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, true)});
        }
        if (dist < 24 * 24) gf.say(switch (kind) {
            case "christmas" -> gf.pick("It's DECEMBER!! 🎄 *drags out a box of decorations* Help me decorate? Or just watch me be cute~", "Christmas time~! *hums jingle bells and starts decorating*");
            case "valentine" -> gf.pick("Valentine's is almost here~ 💕 *pulls out candles and ribbons* Don't peek!", "*humming* Time to make our home extra romantic~ ♥");
            default -> gf.pick("Don't come in yet!! I'm, um... doing nothing! *frantically decorating*", "*whispers* Shh, it's a surprise... *hangs up banners* 🎉");
        });
    }

    /** Indoors: something solid overhead (not the sky light, which lags behind fresh builds). */
    private static boolean roofed(ServerLevel level, BlockPos p) {
        for (int dy = 1; dy <= 12; dy++) if (!level.getBlockState(p.above(dy)).isAir()) return true;
        return false;
    }

    private static boolean taken(BlockPos p, List<BlockPos> a, List<BlockPos> b, List<BlockPos> c) {
        for (List<BlockPos> l : List.of(a, b, c)) for (BlockPos q : l) if (q.distManhattan(p) < 2) return true;
        return false;
    }

    // ================================================================ dressing up for the day itself

    private void holidayLook(ServerPlayer owner, double dist, long d) {
        if (d == outfitDay || dist > 12 * 12 || gf.isInInteraction() || !gf.getRelationshipTier().atLeast(com.beckytidus.girlfriendmod.util.RelationshipTier.DATING)) return;
        String h = GameCalendar.holiday(d);
        boolean bday = GameCalendar.isBirthday(d, gf.getProfile("birthday"));
        String sig;
        String line;
        if ("Christmas".equals(h)) {
            sig = "santa_lingerie:D93A3A:FFFFFF:solid;santa_hat:D93A3A:FFFFFF:solid";
            line = gf.pick("*twirls in her little Santa outfit* Ho ho ho~ Were you a good boy this year? 🎅", "Merry Christmas~ *poses* I'm your present this year ♥");
        } else if ("Valentine's Day".equals(h)) {
            sig = "sweetheart_corset_dress:A81E3C:FFFFFF:solid;heart_choker:F0569B:FFFFFF:solid";
            line = gf.pick("*spins in a red dress* Happy Valentine's Day~ Do you like it? I wore it just for you 💋", "Be my Valentine? *does a little curtsy*");
        } else if (bday) {
            sig = "sundress:F4A6C8:FFFFFF:dots;hair_bow:F0569B:FFFFFF:solid";
            line = gf.pick("*in her cutest party dress* It's your day~ Whatever you want, it's yours ♥", "*twirls* I dressed up for your party! 🎉");
        } else {
            return;
        }
        outfitDay = d;
        gf.wearTemporarily(sig, 10000);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SPIN, 30);
        gf.sayLater(line, 60);
        if (bday && owner.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, owner.getX(), owner.getY() + 1.5, owner.getZ(), 40, 0.6, 0.6, 0.6, 0.3);
    }

    private boolean anyZone;

    public int placedCount() {
        return placed.size();
    }

    /** Test hook: put up decorations right now, anywhere around her. */
    public void decorateNow(ServerLevel level, String kind, ServerPlayer owner, BlockPos centre) {
        up = "";
        placed.clear();
        todo.clear();
        anyZone = true;
        testUntil = level.getGameTime() + 600;
        try {
            for (int attempt = 0; attempt < 4 && todo.isEmpty(); attempt++) plan(level, kind, owner, 99999, centre);
        } catch (RuntimeException e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF CHECK holiday plan crashed", e);
        }
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK holiday {} planned {} things", kind, todo.size());
        for (int guard = 0; guard < 100 && !todo.isEmpty(); guard++) {
            Object[] next = todo.peek();
            gf.teleportTo(((BlockPos) next[0]).getX() + 0.5, ((BlockPos) next[0]).getY(), ((BlockPos) next[0]).getZ() + 0.5);
            walkTicks = 99;
            work(level);
        }
        anyZone = false;
    }
}
