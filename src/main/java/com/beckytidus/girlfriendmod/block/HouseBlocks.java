package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.ModSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The house furniture with a little behaviour of their own. */
public final class HouseBlocks {
    private HouseBlocks() {
    }

    /** Kitchen / bathroom sink: fill a bucket (endless water in your kitchen). */
    public static class Sink extends FurnitureBlock {
        public Sink(Properties p, boolean connects, double[]... boxes) {
            super(p, connects, false, null, boxes);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (stack.is(Items.BUCKET)) {
                if (!level.isClientSide()) {
                    stack.shrink(1);
                    ItemStack water = new ItemStack(Items.WATER_BUCKET);
                    if (!player.getInventory().add(water)) player.drop(water, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1f, 1f);
                }
                return InteractionResult.SUCCESS;
            }
            if (stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.DIRTY_PLATES)) {
                if (!level.isClientSide()) washPlates(stack, (ServerLevel) level, pos, player, hand);
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.GLASS_BOTTLE)) {
                if (!level.isClientSide()) {
                    stack.shrink(1);
                    ItemStack water = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER);
                    if (!player.getInventory().add(water)) player.drop(water, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
                }
                return InteractionResult.SUCCESS;
            }
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }

        /** Wash the dirty plates you're holding: they come out clean, and she's grateful (a little closer each time). */
        public static void washPlates(ItemStack stack, ServerLevel level, BlockPos pos, Player player, InteractionHand hand) {
            int n = stack.getCount();
            player.setItemInHand(hand, new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE.asItem(), n));
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1.2f);
            level.playSound(null, pos, SoundEvents.DECORATED_POT_HIT, SoundSource.BLOCKS, 0.5f, 1.6f);
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 24, 0.2, 0.05, 0.2, 0.08);
            level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 12, 0.18, 0.04, 0.18, 0.02);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp)
                sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("*washes " + (n == 1 ? "the plate" : n + " plates") + "* Sparkling clean").withColor(0x9FD8FF), true);
            GirlFriendEntity gf = nearestGirlfriend(level, player, 12);
            if (gf != null) {
                gf.addRelationship(1);
                gf.setMoodLevel(gf.getMoodLevel() + 4);
                gf.say(gf.pick("You did the dishes? *hugs you from behind* My hero~", "*grabs a towel and dries them next to you* Team work ♥",
                    "A man who washes the plates... I'm keeping you.", "*kisses your cheek* Thank you, baby. Really.", "Ooh, look at you being all domestic~"));
            }
            plateWashes++;
        }

        /** For tests: how many times plates were washed. */
        public static int plateWashes;

        /** Empty hand: wash your hands (and she might wash hers with you). */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                ServerLevel sl = (ServerLevel) level;
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.5f, 1.4f);
                sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 14, 0.18, 0.05, 0.18, 0.05);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 5, 0.15, 0.02, 0.15, 0.01);
                player.clearFire();
                if (player instanceof net.minecraft.server.level.ServerPlayer sp)
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("*washes hands* Squeaky clean~").withColor(0x9FD8FF), true);
                GirlFriendEntity gf = nearestGirlfriend(level, player, 8);
                if (gf != null && gf.getRandom().nextInt(3) == 0)
                    gf.say(gf.pick("*squeezes in next to you and washes her hands too* Bubbles~", "*flicks water at you* Oops~", "Good boy, washing your hands~"));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** The toilet: right-click to flush. */
    public static class Toilet extends FurnitureBlock {
        public Toilet(Properties p, double[]... boxes) {
            super(p, false, true, null, boxes);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                ServerLevel sl = (ServerLevel) level;
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.BLOCKS, 1f, 1.2f);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7f, 0.7f);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.6, 12, 0.15, 0.02, 0.15, 0.02);
                sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.6, 8, 0.12, 0.02, 0.12, 0.02);
                GirlFriendEntity gf = nearestGirlfriend(level, player, 10);
                if (gf != null && gf.getRandom().nextInt(4) == 0)
                    gf.say(gf.pick("...and the seat goes DOWN, mister~", "*from the other room* Did you wash your hands?", "Thank you for flushing. Romance isn't dead~"));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Coffee maker: a cup of coffee — speed and haste for a few minutes. */
    public static class CoffeeMaker extends FurnitureBlock {
        public CoffeeMaker(Properties p, double[]... boxes) {
            super(p, false, true, null, boxes);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, 0));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 3600, 0));
                player.getFoodData().eat(1, 0.2f);
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 1.4f);
                ((ServerLevel) level).sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
                GirlFriendEntity gf = nearestGirlfriend(level, player, 12);
                if (gf != null && gf.getRandom().nextInt(2) == 0)
                    gf.say(gf.pick("Coffee? Make me one too~ ☕", "*steals a sip* Mmm. Okay that's mine now.", "Don't drink too much! ...okay one more."));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Piano (play notes: where you click picks the pitch), karaoke mic (she sings), telescope (she shows you the stars). */
    public static class Perform extends FurnitureBlock {
        private final String mode;

        public Perform(Properties p, String mode, double[]... boxes) {
            super(p, false, mode.equals("karaoke"), null, boxes);
            this.mode = mode;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ServerLevel sl = (ServerLevel) level;
            GirlFriendEntity gf = nearestGirlfriend(level, player, 16);
            switch (mode) {
                case "piano" -> {
                    double along = hit.getLocation().x - pos.getX() + hit.getLocation().z - pos.getZ();
                    int[] scale = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};
                    int note = scale[(int) Math.max(0, Math.min(scale.length - 1, Math.floor(Math.abs(along % 1.0) * scale.length)))];
                    float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
                    sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 1f, pitch);
                    sl.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 1, 0.3, 0.1, 0.3, note / 24.0);
                    if (gf != null && gf.getRandom().nextInt(12) == 0) {
                        gf.triggerEmote(Emotes.DANCE, 40);
                        gf.say(gf.pick("*sways to your music* That's beautiful~", "Play me a love song!", "*sits next to you on the bench* Teach me?"));
                    }
                }
                case "karaoke" -> {
                    if (gf == null) return InteractionResult.SUCCESS;
                    if (player.isShiftKeyDown()) {
                        // your turn: you sing, she rates you (generously), then asks you to rate her
                        for (int i = 0; i < 5; i++) sl.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 2.2, player.getZ(), 1, 0.4, 0.2, 0.4, gf.getRandom().nextDouble());
                        sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.RECORDS, 1f, 0.7f + gf.getRandom().nextFloat() * 0.5f);
                        int score = 7 + gf.getRandom().nextInt(4);
                        gf.triggerEmote(Emotes.CHEER, 40);
                        gf.say(gf.pick("*holds up a sign* " + score + "/10!! Your voice gives me butterflies~", "*squeals* ENCORE! " + score + "/10, and the missing points are because I'm jealous of the mic.",
                            "Awww, you sang for me?? " + score + "/10, 100/10 for cuteness 🥺", "*fans herself* " + score + "/10... okay 11. Don't tell anyone."));
                        com.beckytidus.girlfriendmod.util.Later.run(120, () -> gf.ask("Okay, my turn was earlier~ how many points do I get? 10/10? 🥺",
                            () -> {
                                gf.spawnHeartParticles();
                                gf.say("*bows* Thank you, thank you~ I'll be here all night ♥");
                            }, () -> gf.say("WHAT. *gasps* Rematch. RIGHT now. 😤")));
                        gf.life().diary("Karaoke night! He sang for me. I gave him " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(score) + ". (It was a 10.)");
                        return InteractionResult.SUCCESS;
                    }
                    gf.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
                    gf.triggerEmote(Emotes.DANCE, 80);
                    for (int i = 0; i < 6; i++) sl.sendParticles(ParticleTypes.NOTE, gf.getX(), gf.getY() + 2.2, gf.getZ(), 1, 0.4, 0.2, 0.4, gf.getRandom().nextDouble());
                    sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.RECORDS, 1f, 0.8f + gf.getRandom().nextFloat() * 0.6f);
                    gf.say(gf.pick("♪ You're the block to my craft, the redstone to my lamp~ ♪", "♪ I'd mine a thousand diamonds just to see you smile~ ♪",
                        "♪ Baby, you're my home, my spawn point, my everything~ ♪", "♪ Through the Nether and the End, I'd follow you, my friend... my LOVE ♪",
                        "*taps the mic* Is this on? ...This one's for you, " + gf.petName() + " ♥", "♪ Sunrise, sunset, every day with you is the best~ ♪"));
                }
                default -> {
                    if (gf == null) {
                        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.01);
                        return InteractionResult.SUCCESS;
                    }
                    String memory = gf.life().memoryLine();
                    gf.say(gf.pick("See those stars? That's \"The Two of Us.\" I named it just now~", "That bright one is ours. I decided.",
                        "Look! A shooting star! Make a wish! ...I wished for more nights like this.", "Every star is a reason I love you. I'll need a bigger sky.")
                        + (memory != null && gf.getRandom().nextBoolean() ? " ...and that one's for this memory: " + memory : ""));
                    gf.triggerEmote(Emotes.HAPPY, 40);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Calendar / Love Sign: opens a screen on the client. */
    public static class Opens extends FurnitureBlock {
        public static java.util.function.BiConsumer<String, BlockPos> openScreen = (k, p) -> {
        };
        private final String kind;

        public Opens(Properties p, String kind, boolean dyeable, double[]... boxes) {
            super(p, false, dyeable, null, boxes);
            this.kind = kind;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) openScreen.accept(kind, pos);
            return InteractionResult.SUCCESS;
        }
    }

    /** Sunroof Glass / Grow Light: plants below grow faster (5x by default; see settings.json). */
    public static class Growth extends FurnitureBlock {
        public Growth(Properties p, double[]... boxes) {
            super(p, false, false, null, boxes);
        }

        @Override
        public boolean isRandomlyTicking(BlockState state) {
            return true;
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            int extra = ModSettings.sunroofGrowthMultiplier - 1;
            if (extra <= 0) return;
            // boost a few plants in a small area under it (so one roof pane covers its own column and the ones beside it)
            for (int n = 0; n < 3; n++) {
                BlockPos col = pos.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
                for (int dy = 1; dy <= 12; dy++) {
                    BlockPos p = col.below(dy);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || st.getBlock() instanceof Growth) continue;
                    if (st.isRandomlyTicking() && (st.getBlock() instanceof BonemealableBlock || st.is(net.minecraft.tags.BlockTags.CROPS)
                        || st.is(net.minecraft.tags.BlockTags.SAPLINGS) || st.getBlock() instanceof net.minecraft.world.level.block.SugarCaneBlock
                        || st.getBlock() instanceof net.minecraft.world.level.block.CactusBlock || st.getBlock() instanceof net.minecraft.world.level.block.NetherWartBlock)) {
                        for (int i = 0; i < extra; i++) {
                            BlockState now = level.getBlockState(p);
                            if (!now.isRandomlyTicking()) break;
                            now.randomTick(level, p, random);
                        }
                        if (random.nextInt(4) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0);
                    }
                    break;
                }
            }
        }
    }

    /** Hot tub: bubbles and steam. */
    public static class HotTub extends FurnitureBlock {
        /** Joined to another hot tub on that side (no wall there), so tubs side by side make one big tub. */
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty NORTH = net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH,
            EAST = net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, SOUTH = net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH,
            WEST = net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;

        public HotTub(Properties p, double[]... boxes) {
            super(p, false, false, "hot_tub", boxes);
            registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(NORTH, EAST, SOUTH, WEST);
        }

        private BlockState joined(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
            return state.setValue(NORTH, level.getBlockState(pos.north()).is(this)).setValue(EAST, level.getBlockState(pos.east()).is(this))
                .setValue(SOUTH, level.getBlockState(pos.south()).is(this)).setValue(WEST, level.getBlockState(pos.west()).is(this));
        }

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
            BlockState st = super.getStateForPlacement(context);
            return st == null ? null : joined(st, context.getLevel(), context.getClickedPos());
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
                                         net.minecraft.core.Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
            return direction.getAxis().isHorizontal() ? joined(state, level, pos) : state;
        }

        /** Planks re-wood the whole tub at once. */
        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            Wood wood = Wood.ofPlanks(stack);
            if (wood == null) return super.useItemOn(stack, state, level, pos, player, hand, hit);
            if (!level.isClientSide()) {
                java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>(java.util.List.of(pos));
                java.util.Set<BlockPos> seen = new java.util.HashSet<>();
                while (!todo.isEmpty() && seen.size() < 64) {
                    BlockPos q = todo.poll();
                    if (!seen.add(q) || !level.getBlockState(q).is(this)) continue;
                    level.setBlock(q, level.getBlockState(q).setValue(WOOD, wood), 3);
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) todo.add(q.relative(d));
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.5, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.02, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 0, 0.03, 0);
        }
    }
}
