package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.block.LitFurnitureBlock;
import com.beckytidus.girlfriendmod.block.TvBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;

/** Side effects that interaction events can trigger with "action": "...". */
public final class SceneActions {
    private SceneActions() {
    }

    private static net.minecraft.world.item.ItemStack pillow() {
        net.minecraft.world.item.ItemStack p = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_wool")));
        p.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Pillow"));
        return p;
    }

    private static boolean isPillow(net.minecraft.world.item.ItemStack s) {
        return !s.isEmpty() && s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && "Pillow".equals(s.getHoverName().getString())
            && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("white_wool");
    }

    /** When a scene ends: take back anything it handed out. */
    /** Blankets a scene laid out, taken away again when it ends. */
    private static final java.util.Map<java.util.UUID, java.util.List<BlockPos>> BLANKETS = new java.util.HashMap<>();

    private static void layBlanket(GirlFriendEntity gf, ServerPlayer player, ServerLevel level) {
        net.minecraft.world.level.block.Block blanket = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "picnic_blanket"));
        java.util.List<BlockPos> laid = BLANKETS.computeIfAbsent(gf.getUUID(), k -> new java.util.ArrayList<>());
        BlockPos a = gf.blockPosition(), b = player.blockPosition();
        java.util.Set<BlockPos> spots = new java.util.LinkedHashSet<>();
        spots.add(a);
        spots.add(b);
        spots.add(BlockPos.containing((gf.getX() + player.getX()) / 2, gf.getY(), (gf.getZ() + player.getZ()) / 2));
        for (BlockPos p : spots) {
            BlockState here = level.getBlockState(p);
            boolean free = here.isAir() || here.canBeReplaced();
            if (!free || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            BlockState st = blanket.defaultBlockState();
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
                st = st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, gf.getDirection());
            level.setBlock(p, st, 3);
            laid.add(p.immutable());
        }
        level.playSound(null, a, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 1f);
    }

    /** A controller handed out for a gaming scene (marked, so only those get taken back). */
    private static net.minecraft.world.item.ItemStack controller() {
        net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(ItemRegistry.GAME_CONTROLLER);
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("gf_scene", true);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
        return s;
    }

    /** Something a scene handed out (a flute, a controller): marked so it's taken back when the scene ends. */
    static net.minecraft.world.item.ItemStack sceneItem(net.minecraft.world.item.Item item) {
        net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(item);
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("gf_scene", true);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
        return s;
    }

    public static boolean isSceneItem(net.minecraft.world.item.ItemStack s) {
        if (s.isEmpty()) return false;
        var data = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr("gf_scene", false);
    }

    private static boolean isSceneController(net.minecraft.world.item.ItemStack s) {
        if (isSceneItem(s)) return true;
        if (!s.is(ItemRegistry.GAME_CONTROLLER)) return false;
        var data = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr("gf_scene", false);
    }

    private static void handControllers(GirlFriendEntity gf, ServerPlayer player, boolean her) {
        if (her && gf.getMainHandItem().isEmpty()) gf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, controller());
        if (player.getMainHandItem().isEmpty()) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, controller());
        else if (player.getOffhandItem().isEmpty()) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, controller());
    }

    /** Her gym sets (the Activewear clothes), and the one she'd pick: always the same favourite, in its own colour. */
    public static final String[] GYM_SETS = {"scrunch_dolphin_set", "scrunch_biker_set", "seamless_leggings_set", "zip_jacket_gym_set", "retro_booty_shorts"};

    public static String gymSetFor(GirlFriendEntity gf) {
        return GYM_SETS[Math.floorMod(gf.getUUID().hashCode(), GYM_SETS.length)];
    }

    /** Into her gym set (with white sneakers) for the workout, or back out of it. */
    public static void gymOutfit(GirlFriendEntity gf, boolean on) {
        if (on) {
            String set = gymSetFor(gf);
            var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothing(set);
            String c = def == null ? "FFFFFF" : String.format("%06X", def.defaultColor & 0xFFFFFF);
            gf.wearTemporarily(set + ":" + c + ":" + c + ":solid;chunky_sneakers:FFFFFF:FFFFFF:solid", 4800); // (four minutes, or until the date ends)
        } else if (inGymSet(gf)) gf.wearTemporarily("", 0);
    }

    /** For tests: mirror selfies taken. */
    public static volatile int selfies;

    /**
     * A selfie in the mirror: your game takes the picture from in front of the two of you (where the mirror would show
     * you), and it's saved with your postcards.
     */
    public static void mirrorSelfie(GirlFriendEntity gf, ServerPlayer player) {
        selfie(gf, player, "📸 Gym selfie with ");
    }

    /** For tests: photoshoot pictures taken. */
    public static volatile int portraits;

    /**
     * A picture of her alone, from where you stand (a little in front of you, so you're not in it): the photoshoot's
     * shots, saved with your postcards.
     */
    public static void portrait(GirlFriendEntity gf, ServerPlayer player) {
        if (player == null) return;
        var flat = player.position().subtract(gf.position()).multiply(1, 0, 1);
        var fwd = flat.lengthSqr() < 0.01 ? net.minecraft.world.phys.Vec3.directionFromRotation(0, gf.getYRot()) : flat.normalize();
        var lens = gf.position().add(fwd.scale(Math.min(2.4, Math.max(1.6, flat.length() - 0.7)))).add(0, 1.3, 0);
        var aim = gf.position().add(0, 0.95, 0);
        String cam = String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f", lens.x, lens.y, lens.z, aim.x, aim.y, aim.z);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__scenic__",
            "📷 " + gf.getName().getString() + "'s photoshoot", cam, "with:" + gf.getId()));
        player.level().playSound(null, gf.blockPosition(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.4f);
        portraits++;
    }

    /** The same picture, with its own caption (the beach yoga's sunrise selfie). */
    public static void selfie(GirlFriendEntity gf, ServerPlayer player, String caption) {
        if (player == null) return;
        var mid = gf.position().add(player.position()).scale(0.5);
        var fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, player.getYRot());
        var lens = mid.add(fwd.scale(3.2)).add(0, 1.5, 0);
        var aim = mid.add(0, 1.15, 0);
        String cam = String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f", lens.x, lens.y, lens.z, aim.x, aim.y, aim.z);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__scenic__",
            caption + gf.getName().getString(), cam, "with:" + gf.getId()));
        player.level().playSound(null, gf.blockPosition(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
        selfies++;
    }

    /** The fashion show's line-up: {outfit, shoes}. She goes through them in order, starting where she left off last time. */
    public static final String[][] RUNWAY = {
        {"off_shoulder_knit_dress", "ballet_flats"}, {"denim_jacket_skirt", "platform_boots"}, {"oversized_hoodie_set", "chunky_sneakers"},
        {"floral_sundress", "beach_sandals"}, {"midnight_slip_dress", "strappy_stilettos"}, {"puffer_leggings_set", "snow_boots"},
        {"halter_wrap_dress", "mary_jane_heels"}, {"scrunch_biker_set", "chunky_sneakers"}, {"puff_sleeve_dress", "ballet_flats"},
        {"zip_jacket_gym_set", "chunky_sneakers"}, {"cocktail_dress", "classic_stilettos"}, {"seamless_leggings_set", "hightop_sneakers"},
        {"evening_gown", "strappy_stilettos"}, {"kimono_yukata", "beach_sandals"}, {"goth_corset_skirt", "platform_boots"},
        {"satin_slip_dress", "classic_stilettos"}, {"adventurer", "boots"}, {"royal_ballgown", "mary_jane_heels"},
    };

    private static final java.util.Map<java.util.UUID, Integer> runwayAt = new java.util.HashMap<>();
    /** For tests: outfits tried on, and outfits kept. */
    public static volatile int triedOn, kept;

    /** The next outfit in her line-up, in its own colour, as a temporary outfit (for the show, or ten minutes). */
    public static String tryOnNext(GirlFriendEntity gf) {
        int i = runwayAt.merge(gf.getUUID(), 1, Integer::sum) - 1;
        String[] look = RUNWAY[Math.floorMod(i, RUNWAY.length)];
        StringBuilder sig = new StringBuilder();
        for (String id : look) {
            var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothing(id);
            if (def == null) continue;
            String c = String.format("%06X", def.defaultColor & 0xFFFFFF);
            if (sig.length() > 0) sig.append(';');
            sig.append(id).append(':').append(c).append(':').append(c).append(":solid");
        }
        gf.wearTemporarily(sig.toString(), 12000);
        triedOn++;
        return sig.toString();
    }

    public static boolean inRunwayLook(GirlFriendEntity gf) {
        String t = gf.getTempOutfit();
        if (t == null || t.isEmpty()) return false;
        for (String[] look : RUNWAY) if (t.startsWith(look[0] + ":")) return true;
        return false;
    }

    /** "Keep that one on": the outfit (and its shoes) she's showing you go into her wardrobe as what she wears. */
    public static boolean keepOutfit(GirlFriendEntity gf) {
        if (!inRunwayLook(gf)) return false;
        String t = gf.getTempOutfit();
        var pieces = new java.util.ArrayList<com.beckytidus.girlfriendmod.item.Clothing.Piece>();
        for (String part : t.split(";")) {
            var p = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(part);
            if (p != null && p.def() != null) pieces.add(p);
        }
        for (var p : pieces) gf.dress(p.def().slotIndex(), p); // (dress() also ends the temporary outfit)
        kept++;
        return !pieces.isEmpty();
    }

    public static boolean inGymSet(GirlFriendEntity gf) {
        String t = gf.getTempOutfit();
        if (t == null || t.isEmpty()) return false;
        for (String s : GYM_SETS) if (t.startsWith(s + ":")) return true;
        return false;
    }

    public static void cleanup(GirlFriendEntity gf, ServerPlayer player) {
        // the workout's over (or stopped early): out of her gym set
        if (inGymSet(gf) || inRunwayLook(gf)) gf.wearTemporarily("", 0); // (the fashion show's last look too, unless you kept it)
        if (isSceneController(gf.getMainHandItem())) gf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
        if (player != null) {
            if (isSceneController(player.getMainHandItem())) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
            if (isSceneController(player.getOffhandItem())) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
            // and any that ended up in the inventory
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (isSceneController(inv.getItem(i))) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
        java.util.List<BlockPos> laid = BLANKETS.remove(gf.getUUID());
        if (laid != null && gf.level() instanceof ServerLevel sl) {
            for (BlockPos p : laid) {
                var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(sl.getBlockState(p).getBlock());
                if (id.getPath().equals("picnic_blanket")) sl.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
        if (isPillow(gf.getMainHandItem())) gf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
        if (player != null && isPillow(player.getOffhandItem())) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
    }

    /** For tests: nails painted in a scene. */
    public static int nailsPainted;

    public static void run(String action, GirlFriendEntity gf, ServerPlayer player, ServerLevel level) {
        // "nails:<colour>" (FigureShapes.NAILS) or "nails:surprise": you paint her nails (shaped hands so they show)
        if (action.startsWith("nails:")) {
            String want = action.substring(6);
            int c = -1;
            String[] names = com.beckytidus.girlfriendmod.content.FigureShapes.NAILS;
            for (int i = 1; i < names.length; i++) if (names[i].equalsIgnoreCase(want.replace('_', ' '))) c = i;
            if (c < 0) {
                do c = 1 + gf.getRandom().nextInt(names.length - 1);
                while (c == gf.getNailColor() && names.length > 2);
            }
            gf.setHandsFeet(1);
            gf.setNailColor(c);
            nailsPainted++;
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, gf.getX(), gf.getY() + 0.8, gf.getZ(), 8, 0.3, 0.2, 0.3, 0.0);
            level.playSound(null, gf.getX(), gf.getY(), gf.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.NEUTRAL, 0.5f, 1.6f);
            return;
        }
        switch (action) {
            case "controllers" -> handControllers(gf, player, true); // a controller each
            case "controller" -> handControllers(gf, player, false); // just you (she's busy giving you a massage)
            case "splash" -> { // a splash fight: water flying between you
                double mx = (gf.getX() + player.getX()) / 2, mz = (gf.getZ() + player.getZ()) / 2;
                level.sendParticles(ParticleTypes.SPLASH, mx, gf.getY() + 1.0, mz, 40, 0.6, 0.4, 0.6, 0.2);
                level.sendParticles(ParticleTypes.BUBBLE_POP, mx, gf.getY() + 0.8, mz, 8, 0.5, 0.2, 0.5, 0.05);
                level.playSound(null, gf.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1.2f);
            }
            case "blanket" -> layBlanket(gf, player, level); // a picnic blanket under us, folded away afterwards
            case "pillows" -> { // a pillow each (only into empty hands), taken back when the scene ends
                if (gf.getMainHandItem().isEmpty()) gf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, pillow());
                if (player.getOffhandItem().isEmpty()) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, pillow());
            }
            case "thunder" -> { // a storm outside: a lightning flash in the distance and the boom (nothing gets hit)
                double ang = level.getRandom().nextDouble() * Math.PI * 2;
                double x = player.getX() + Math.cos(ang) * 28, z = player.getZ() + Math.sin(ang) * 28;
                net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
                if (bolt != null) {
                    bolt.setVisualOnly(true);
                    bolt.snapTo(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z), z);
                    level.addFreshEntity(bolt);
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.WEATHER, 1.2f, 0.9f);
            }
            case "tv_on" -> {
                BlockPos tv = find(level, player.blockPosition(), 10, st -> st.getBlock() instanceof TvBlock);
                if (tv != null && !level.getBlockState(tv).getValue(TvBlock.LIT)) level.setBlock(tv, level.getBlockState(tv).setValue(TvBlock.LIT, true), 3);
            }
            case "fireplace_on" -> {
                BlockPos fp = find(level, player.blockPosition(), 6, st -> st.is(ItemRegistry.FIREPLACE));
                if (fp != null) LitFurnitureBlock.setLit(level, fp, true);
            }
            case "dinner", "feed" -> {
                player.getFoodData().eat(action.equals("feed") ? 3 : 6, 0.8f);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.7f, 1.0f);
                if (action.equals("dinner")) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            }
            case "warm" -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
            case "popcorn" -> {
                player.getFoodData().eat(1, 0.2f);
                level.sendParticles(ParticleTypes.CLOUD, (gf.getX() + player.getX()) / 2, player.getY() + 1.1, (gf.getZ() + player.getZ()) / 2, 4, 0.2, 0.05, 0.2, 0.0);
            }
            case "champagne" -> { // pop! two flutes, one for each of you
                level.playSound(null, gf.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 0.5f, 1.8f);
                level.playSound(null, gf.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.NEUTRAL, 0.6f, 1.4f);
                level.sendParticles(ParticleTypes.END_ROD, gf.getX(), gf.getY() + 1.4, gf.getZ(), 6, 0.1, 0.2, 0.1, 0.02);
                if (!isSceneItem(gf.getMainHandItem())) gf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, sceneItem(ItemRegistry.CHAMPAGNE_FLUTE));
                if (player.getMainHandItem().isEmpty()) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, sceneItem(ItemRegistry.CHAMPAGNE_FLUTE));
                else if (player.getOffhandItem().isEmpty()) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, sceneItem(ItemRegistry.CHAMPAGNE_FLUTE));
            }
            case "sit_beside" -> com.beckytidus.girlfriendmod.ride.Rides.seat(gf, true);
            case "sit_across" -> com.beckytidus.girlfriendmod.ride.Rides.seat(gf, false);
            case "sunroof_open" -> {
                com.beckytidus.girlfriendmod.ride.Rides.sunroof(gf, true);
                level.playSound(null, gf.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 0.4f, 1.4f);
            }
            case "sunroof_close" -> com.beckytidus.girlfriendmod.ride.Rides.sunroof(gf, false);
            case "cheers" -> { // clink! two pink cocktails
                level.playSound(null, gf.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1.6f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (gf.getX() + player.getX()) / 2, player.getY() + 1.6, (gf.getZ() + player.getZ()) / 2, 4, 0.15, 0.1, 0.15, 0.0);
            }
            case "tipsy" -> { // giggly, rosy cheeks, the room spins a little (for her)
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
                level.sendParticles(ParticleTypes.NOTE, gf.getX(), gf.getY() + 2.1, gf.getZ(), 2, 0.3, 0.1, 0.3, 0.5);
            }
            case "hic" -> level.playSound(null, gf.blockPosition(), net.minecraft.sounds.SoundEvents.CHICKEN_EGG, net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.9f);
            case "carry_to_bed" -> { // she can barely keep her eyes open: up into your arms when the scene ends
                gf.setExpression(GirlFriendEntity.FACE_SLEEPY, 400);
                com.beckytidus.girlfriendmod.util.Later.run(30, () -> {
                    if (!gf.isAlive() || gf.isInInteraction()) return;
                    Closeness.start(gf, player, Closeness.PRINCESS);
                    gf.say(gf.pick("*nuzzles into your neck* mmh... bed... you're so warm~ 💤", "*mumbles* don't drop me... *yawns* love you...", "*already half asleep in your arms* zzz... *hic*"));
                    gf.life().sweet().check(player, "bar_night");
                });
            }
            case "rage" -> level.sendParticles(ParticleTypes.ANGRY_VILLAGER, gf.getX(), gf.getY() + 2.0, gf.getZ(), 2, 0.2, 0.1, 0.2, 0.0);
            case "win" -> level.sendParticles(ParticleTypes.HAPPY_VILLAGER, gf.getX(), gf.getY() + 2.0, gf.getZ(), 8, 0.4, 0.3, 0.4, 0.0);
            case "gift" -> gf.giveHandmadeGift(player);
            case "feathers" -> level.sendParticles(ParticleTypes.CLOUD, (gf.getX() + player.getX()) / 2, player.getY() + 1.4, (gf.getZ() + player.getZ()) / 2, 14, 0.5, 0.4, 0.5, 0.05);
            case "cook" -> {
                int roll = gf.getRandom().nextInt(10);
                net.minecraft.world.item.ItemStack food;
                if (roll < 7) {
                    food = new net.minecraft.world.item.ItemStack(roll < 4 ? net.minecraft.world.item.Items.RABBIT_STEW : net.minecraft.world.item.Items.MUSHROOM_STEW);
                    food.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Our Homemade Stew ♥"));
                    gf.say(gf.pick("It's PERFECT. We're a team~ *high fives you*", "Mmm! Okay, we're opening a restaurant."));
                    level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 4, 0.3, 0.3, 0.3, 0);
                } else {
                    food = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHARCOAL);
                    food.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Burnt Pancakes (we tried)"));
                    gf.say(gf.pick("IT'S ON FIRE! *waves a towel at it* ...pizza?", "Okay, so... it's crispy. VERY crispy. *giggles*"));
                    level.sendParticles(ParticleTypes.FLAME, gf.getX(), gf.getY() + 1.2, gf.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, gf.getX(), gf.getY() + 1.5, gf.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
                }
                if (!player.getInventory().add(food)) player.drop(food, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            case "face_mask" -> {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getEyeY(), player.getZ(), 10, 0.2, 0.15, 0.2, 0.0);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, gf.getX(), gf.getEyeY(), gf.getZ(), 10, 0.2, 0.15, 0.2, 0.0);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 0.6f, 1.4f);
            }
            case "spa_glow" -> {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 0));
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
                player.removeEffect(MobEffects.MINING_FATIGUE);
                player.removeEffect(MobEffects.SLOWNESS);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
            }
            case "massage" -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 2400, 0));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 2400, 0));
                level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 0.8, player.getZ(), 3, 0.3, 0.1, 0.3, 0.0);
            }
            case "smores" -> {
                net.minecraft.world.item.ItemStack sm = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKIE, 3);
                sm.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Toasty S'mores \uD83D\uDD25"));
                if (!player.getInventory().add(sm)) player.drop(sm, false, net.minecraft.util.Prediction.SERVER_ONLY);
                player.getFoodData().eat(4, 0.6f);
                level.sendParticles(ParticleTypes.SMOKE, (gf.getX() + player.getX()) / 2, player.getY() + 1.0, (gf.getZ() + player.getZ()) / 2, 4, 0.1, 0.1, 0.1, 0.01);
            }
            case "sunscreen" -> {
                level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.6, player.getZ(), 5, 0.3, 0.1, 0.3, 0.0);
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            }
            case "sandcastle" -> {
                var look = player.getLookAngle();
                BlockPos base = BlockPos.containing(player.getX() + look.x * 2.2, player.getY(), player.getZ() + look.z * 2.2);
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos b = base.above(dy);
                    if (level.getBlockState(b).isAir() && level.getBlockState(b.below()).isFaceSturdy(level, b.below(), net.minecraft.core.Direction.UP)) {
                        base = b;
                        break;
                    }
                }
                if (level.getBlockState(base).isAir()) {
                    net.minecraft.world.level.block.Block wall = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("sandstone_wall"));
                    level.setBlock(base, net.minecraft.world.level.block.Blocks.SANDSTONE.defaultBlockState(), 3);
                    if (level.getBlockState(base.above()).isAir()) level.setBlock(base.above(), wall.defaultBlockState(), 3);
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        BlockPos side = base.relative(d);
                        if (level.getBlockState(side).isAir() && level.getBlockState(side.below()).isFaceSturdy(level, side.below(), net.minecraft.core.Direction.UP))
                            level.setBlock(side, net.minecraft.world.level.block.Blocks.SANDSTONE_SLAB.defaultBlockState(), 3);
                    }
                    level.playSound(null, base, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 1f, 1f);
                    gf.say(gf.pick("*sticks a shell on top* TA-DA! Our castle! ♥", "It's perfect. We're royalty now."));
                }
            }
            case "mirror_selfie" -> mirrorSelfie(gf, player); // a picture of you two in the mirror, into your phone's pictures
            case "gym_outfit" -> gymOutfit(gf, true); // into one of her gym sets for the workout
            case "gym_outfit_off" -> gymOutfit(gf, false);
            case "try_on_next" -> tryOnNext(gf); // the fashion show: the next look in her line-up
            case "keep_outfit" -> keepOutfit(gf);
            case "sunrise_selfie" -> selfie(gf, player, "🌅 Beach yoga with "); // the beach yoga's last picture
            case "photo_of_her" -> portrait(gf, player); // the photoshoot: a picture of her pose
            case "wedding_dress" -> {
                if (gf.life().isEngaged()) gf.wearTemporarily("wedding_dress:FFFFFF:F5F0FF:solid;veil:FFFFFF:FFFFFF:solid", 6000); // ~5 minutes, or until you dress her
            }
            case "wed" -> {
                if (!gf.life().isEngaged()) {
                    gf.say("Wait— we're not even engaged yet! *giggles* Ring first, silly~ 💍");
                } else gf.life().home().wed(player);
            }
            default -> {
            }
        }
    }

    public static BlockPos find(ServerLevel level, BlockPos center, int r, java.util.function.Predicate<BlockState> test) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -3, -r), center.offset(r, 3, r))) {
            if (test.test(level.getBlockState(p))) {
                double d = p.distSqr(center);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }
}
