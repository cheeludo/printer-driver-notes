package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Trips together: you pick a kind (beach, mountains, forest, snow) and she finds a real one in the world, packs a bag,
 * hands you a trip compass and comes along. When you get there she changes into the right clothes, keeps a souvenir,
 * posts a trip photo and does something fun there; at night she pitches a tent with a campfire and you sleep out.
 * The next morning (or when you head home) she packs it all up.
 */
public final class Trips {
    public enum Kind {
        BEACH("the beach", "Beach"), MOUNTAINS("the mountains", "Mountains"), FOREST("the forest", "Forest"), SNOW("the snow", "Snowy Getaway");

        final String said, title;

        Kind(String said, String title) {
            this.said = said;
            this.title = title;
        }
    }

    private enum Phase { IDLE, TRAVEL, THERE }

    private final GirlFriendEntity gf;
    private final LifeEvents life;
    private Phase phase = Phase.IDLE;
    private Kind kind;
    private BlockPos dest;
    private boolean activityDone, camped, sleptOut;
    private long arrivedDay = -1;
    private int ticks, nagTicks;
    private final List<BlockPos> camp = new ArrayList<>();

    Trips(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    public boolean onTrip() {
        return phase != Phase.IDLE;
    }

    String save() {
        StringBuilder b = new StringBuilder();
        for (BlockPos p : camp) b.append("tripCamp=").append(p.asLong()).append('\n');
        return b.toString();
    }

    boolean load(String k, String v) {
        if (!k.equals("tripCamp")) return false;
        try {
            camp.add(BlockPos.of(Long.parseLong(v)));
        } catch (NumberFormatException ignored) {
        }
        return true;
    }

    /** Which trip the words ask for (null if they don't ask for one). */
    public static Kind wanted(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (!t.matches(".*\\b(trip|vacation|getaway|holiday|go away together|travel)\\b.*")) return null;
        if (t.matches(".*\\b(beach|ocean|sea|coast|swim)\\b.*")) return Kind.BEACH;
        if (t.matches(".*\\b(mountain|mountains|peak|hike|hiking)\\b.*")) return Kind.MOUNTAINS;
        if (t.matches(".*\\b(snow|snowy|winter|ice|cold|ski)\\b.*")) return Kind.SNOW;
        if (t.matches(".*\\b(forest|woods|camping|camp)\\b.*")) return Kind.FOREST;
        return Kind.values()[(int) (Math.random() * Kind.values().length)];
    }

    /** Plan a trip of this kind: find a real place, pack, hand you the compass. Returns what she says. */
    public String plan(ServerPlayer you, Kind k) {
        if (phase != Phase.IDLE) return "We're already on a trip, silly~ Say \"let's go home\" to end it.";
        ServerLevel level = (ServerLevel) gf.level();
        if (level != level.getServer().overworld()) return "Let's plan trips back in the overworld~";
        // start the search a good walk away, in a random direction, so it's a real trip
        double a = gf.getRandom().nextDouble() * Math.PI * 2;
        BlockPos from = you.blockPosition().offset((int) (Math.cos(a) * 280), 0, (int) (Math.sin(a) * 280));
        Predicate<Holder<Biome>> fits = switch (k) {
            case BEACH -> h -> h.is(BiomeTags.IS_BEACH);
            case MOUNTAINS -> h -> h.is(BiomeTags.IS_MOUNTAIN);
            case FOREST -> h -> h.is(BiomeTags.IS_FOREST);
            case SNOW -> h -> {
                String n = h.getRegisteredName();
                return n.contains("snowy") || n.contains("frozen") || n.contains("ice_spikes");
            };
        };
        BlockPos house = k == Kind.BEACH ? life.blueprints().builtAt("beach_house") : null;
        var found = house != null ? null : level.findClosestBiome3d(fits, from, 3200, 32, 64);
        if (house == null && found == null) return "Hmm, I couldn't find " + k.said + " anywhere near here... somewhere else?";
        kind = k;
        dest = house != null ? house.offset(15, 0, 15) : new BlockPos(found.getFirst().getX(), 64, found.getFirst().getZ());
        phase = Phase.TRAVEL;
        activityDone = camped = sleptOut = false;
        ticks = nagTicks = 0;
        if (!gf.isFollowingOwner()) gf.setFollowingQuiet(true);
        if (gf.isSitting()) gf.setSittingState(false);
        ItemStack map = new ItemStack(Items.COMPASS);
        map.set(DataComponents.LODESTONE_TRACKER, new net.minecraft.world.item.component.LodestoneTracker(
            java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), dest)), false));
        map.set(DataComponents.CUSTOM_NAME, Component.literal("Our trip: " + k.title + " ♥").withColor(0xFF9FD0));
        gf.giveToOwner(map);
        int dist = (int) Math.sqrt(you.distanceToSqr(dest.getX(), you.getY(), dest.getZ()));
        life.diary("We're going on a trip to " + k.said + "! I packed snacks.");
        return gf.pick("*zips up a little suitcase* We're going to " + k.said + "!! It's about " + dist + " blocks " + Helper.compass(dest.getX() - you.getX(), dest.getZ() - you.getZ())
                + ". I gave you the compass~ Lead the way!",
            "Road trip!! " + k.title + ", here we come~ *hands you a compass* It's " + dist + " blocks away. I'll bring the snacks!");
    }

    /** Tests: arrive at a trip right here and pitch the tent. */
    public void testArriveAndCamp(ServerLevel level, ServerPlayer you, Kind k) {
        kind = k;
        dest = you.blockPosition();
        phase = Phase.TRAVEL;
        arrive(level, you);
        pitchCamp(level, you);
    }

    /** Ends the trip ("let's go home"). */
    public void goHome(ServerPlayer you) {
        if (phase == Phase.IDLE) return;
        finish((ServerLevel) gf.level(), you, phase == Phase.THERE);
    }

    /** About once a second. */
    void tick(ServerLevel level, ServerPlayer you, double dist) {
        if (phase == Phase.IDLE) {
            if (!camp.isEmpty()) packCamp(level);
            return;
        }
        ticks += 20;
        if (you.level() != level) return;
        double toDest = Math.sqrt(you.distanceToSqr(dest.getX() + 0.5, you.getY(), dest.getZ() + 0.5));
        if (phase == Phase.TRAVEL) {
            if (++nagTicks % 90 == 0 && dist < 16 * 16) {
                gf.say(gf.pick("Are we there yet? ...okay, " + (int) toDest + " more blocks~", "*swings your hand* " + (int) toDest + " blocks to go! I'm so excited~",
                    "Snack break? No? Okay, onward! " + (int) toDest + " blocks~"));
            }
            if (toDest < 28 && dist < 20 * 20) arrive(level, you);
            return;
        }
        // there: things to do, camping at night, home in the morning
        if (toDest > 220) {
            finish(level, you, true);
            return;
        }
        long t = level.getOverworldClockTime() % 24000;
        if (!activityDone && ticks > 200 && !gf.isInInteraction() && dist < 8 * 8 && t < 12000) {
            activityDone = true;
            String scene = switch (kind) {
                case BEACH -> "beach_day";
                case MOUNTAINS -> "date_stargaze";
                case FOREST -> "date_picnic";
                case SNOW -> null;
            };
            if (scene == null) {
                gf.say("*packs a snowball with a grin* ...Snowball fight?");
                gf.giveToOwner(new ItemStack(Items.SNOWBALL, 16));
            } else {
                var def = GirlfriendContent.interaction(scene);
                if (def != null) gf.startInteraction(you, def, true);
            }
        }
        if (!camped && (t > 12500 || t < 500) && !gf.isInInteraction() && dist < 12 * 12) pitchCamp(level, you);
        if (camped && you.isSleeping()) sleptOut = true;
        if (camped && sleptOut && t > 500 && t < 6000) finish(level, you, true); // the morning after
    }

    private void arrive(ServerLevel level, ServerPlayer you) {
        phase = Phase.THERE;
        arrivedDay = GameCalendar.day(level);
        ticks = 0;
        gf.wearTemporarily(switch (kind) {
            case BEACH -> "bikini:F48FB1:FFFFFF:solid;beach_sandals:FFFFFF:FFFFFF:solid";
            case MOUNTAINS -> "hoodie:8A5AC8:FFFFFF:solid;cargo_pants:7A5236:FFFFFF:solid;boots:3C3C44:FFFFFF:solid";
            case FOREST -> "flannel_overshirt:D93A3A:3C3C44:plaid;denim_jeans:4A7FE0:FFFFFF:solid;boots:7A5236:FFFFFF:solid";
            case SNOW -> "snow_bunny_outfit:FFFFFF:FFFFFF:solid;knit_scarf:F0569B:FFFFFF:solid";
        }, 24000 * 2);
        gf.say(switch (kind) {
            case BEACH -> "WE'RE HERE!! *kicks off her shoes and runs into the sand* The ocean!! 🌊";
            case MOUNTAINS -> "*catches her breath* Look at this view... we're on top of the world~ 🏔️";
            case FOREST -> "*breathes in* It smells like pine and adventure~ 🌲 Let's explore!";
            case SNOW -> "*spins in the snow* It's a winter wonderland!! ❄️ Hold me, I'm cold~";
        });
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.CHEER, 60);
        // the first beach trip: she builds your beach house right here (later trips come back to it)
        if (kind == Kind.BEACH && life.blueprints().builtAt("beach_house") == null && !life.blueprints().busy()) {
            BlockPos spot = beachHouseSpot(level, gf.blockPosition());
            if (spot != null && life.blueprints().start(level, "beach_house", spot, true))
                gf.sayLater("Oh! And guess what~ I'm building us our own BEACH HOUSE. Right here. So we can come back anytime 🏖️💕", 80);
        }
        // a souvenir and a trip photo
        ItemStack souvenir = switch (kind) {
            case BEACH -> named(Items.NAUTILUS_SHELL, "Seashell from our Beach Trip");
            case MOUNTAINS -> named(Items.AMETHYST_SHARD, "Mountain Crystal from our Trip");
            case FOREST -> named(Items.POPPY, "Pressed Flower from the Forest");
            case SNOW -> named(Items.SNOWBALL, "Snow Globe Snowball (never melts)");
        };
        gf.giveToOwner(souvenir);
        PhoneServer.postFromHer(gf, you, switch (kind) {
            case BEACH -> "Beach day with my favorite person 🌊☀️ #trip";
            case MOUNTAINS -> "On top of the world with him 🏔️💕 #trip";
            case FOREST -> "Lost in the woods (on purpose) 🌲 #trip";
            case SNOW -> "Snow date!! ❄️ He kept me warm 🥰 #trip";
        });
        life.diary("Our trip to " + kind.said + "! I kept a souvenir and took the cutest picture.");
    }

    /** A tent (two wool slopes and a back), a campfire in front and a bed inside, all packed away afterwards. */
    /** A flat, dry 30x30 spot near the sea for the beach house (the ground block in its middle), or null. */
    static BlockPos beachHouseSpot(ServerLevel level, BlockPos near) {
        for (int ring = 0; ring <= 12; ring++) {
            for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                int cx = near.getX() + dx * 8, cz = near.getZ() + dz * 8;
                int[] hs = new int[25];
                boolean ok = true;
                int i = 0;
                for (int a = 0; a < 5 && ok; a++) for (int b = 0; b < 5 && ok; b++) {
                    int x = cx - 14 + a * 7, z = cz - 14 + b * 7;
                    if (!level.hasChunk(x >> 4, z >> 4)) {
                        ok = false;
                        break;
                    }
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos top = new BlockPos(x, h - 1, z);
                    if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.above()).isEmpty()) ok = false;
                    hs[i++] = h;
                }
                if (!ok) continue;
                java.util.Arrays.sort(hs);
                if (hs[24] - hs[0] > 3) continue;
                return new BlockPos(cx, hs[12] - 1, cz);
            }
        }
        return null;
    }

    private void pitchCamp(ServerLevel level, ServerPlayer you) {
        BlockPos house = kind == Kind.BEACH ? life.blueprints().builtAt("beach_house") : null;
        if (kind == Kind.BEACH && house == null && life.blueprints().busy()) {
            life.blueprints().finishNow(level); // she hurries to finish it before bed
            house = life.blueprints().builtAt("beach_house");
        }
        if (house != null && house.distSqr(gf.blockPosition()) < 80 * 80) {
            camped = true;
            gf.say(gf.pick("No tent tonight~ we have our BEACH HOUSE 🏖️ *takes your hand* The bed's waiting for us~",
                "Bedtime in our beach house~ I can hear the waves from the bed. Come cuddle? ♥"));
            BlockPos in = life.blueprints().insideOf("beach_house");
            if (in != null) gf.getNavigation().moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 1.0);
            return;
        }
        BlockPos base = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gf.blockPosition());
        Direction f = Direction.fromYRot(you.getYRot());
        Direction side = f.getClockWise();
        BlockState wool = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("pink_wool")).defaultBlockState();
        // tent: 3 deep (along f), 3 wide, 2 high, open at the front
        for (int d = 0; d < 3; d++) {
            BlockPos row = base.relative(f, 2 + d);
            put(level, row.relative(side), wool);
            put(level, row.relative(side.getOpposite()), wool);
            put(level, row.above(), wool);
            if (d == 2) put(level, row, wool);
        }
        var bed = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("pink_bed"));
        BlockPos foot = base.relative(f, 2), head = base.relative(f, 3);
        if (level.getBlockState(foot).canBeReplaced() && level.getBlockState(head).canBeReplaced()
            && level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP) && level.getBlockState(head.below()).isFaceSturdy(level, head.below(), Direction.UP)) {
            BlockState b = bed.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, f);
            level.setBlock(foot, b.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
            level.setBlock(head, b.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
            camp.add(foot);
            camp.add(head);
        }
        put(level, base.relative(f.getOpposite()), Blocks.CAMPFIRE.defaultBlockState());
        camped = true;
        gf.say(gf.pick("*hammers in the last tent peg* Ta-da! Our little home for tonight~ ⛺ I lit a fire too.",
            "Camp's ready! *pats the sleeping bag* Come sit by the fire with me, then cuddles in the tent~"));
        var def = GirlfriendContent.interaction("camping");
        if (def != null && !gf.isInInteraction()) gf.startInteraction(you, def, true);
    }

    private void put(ServerLevel level, BlockPos p, BlockState st) {
        if (!level.getBlockState(p).canBeReplaced()) return;
        level.setBlock(p, st, 3);
        camp.add(p.immutable());
    }

    private void packCamp(ServerLevel level) {
        for (BlockPos p : camp) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().equals("pink_wool") || s.is(Blocks.CAMPFIRE) || s.getBlock() instanceof net.minecraft.world.level.block.BedBlock)
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        }
        camp.clear();
    }

    private void finish(ServerLevel level, ServerPlayer you, boolean happy) {
        packCamp(level);
        phase = Phase.IDLE;
        gf.wearTemporarily("", 0);
        if (happy) {
            gf.say(gf.pick("*packs up the tent* Best. Trip. Ever. Can we go again soon? 💕", "Home time~ *holds your hand* Thank you for taking me. I'll remember this forever."));
            gf.setMoodLevel(Math.min(100, gf.getMoodLevel() + 25));
            gf.addRelationship(4);
            life.diary("We came home from our trip to " + kind.said + ". " + (camped ? "We slept under the stars in a little tent." : "") + " Best trip ever.");
        } else gf.say("Okay, trip's off~ Another time ♥");
    }

    private static ItemStack named(net.minecraft.world.item.Item item, String name) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name).withColor(0xFF9FD0));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }
}
