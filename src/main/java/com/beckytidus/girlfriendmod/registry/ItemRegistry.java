package com.beckytidus.girlfriendmod.registry;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.beckytidus.girlfriendmod.block.SewingTableBlock;

public class ItemRegistry {
    public static Item GIRLFRIEND_SUMMONER;
    public static Item CLOTHING;
    public static Item HEART_LOCKET;
    public static Item HEART_COMPASS;
    public static Item PHONE;
    public static Item TRAVEL_MAP;
    public static Item HANDHELD;
    public static Item MOMMY_POTION;
    public static Item LIMO_CARD, JET_CARD, TRAIN_PASS, CHAMPAGNE_FLUTE;
    public static Block GLASS_DOOR;
    public static Item AREA_BRUSH;
    public static Item AREA_RULER;
    public static Item AREA_POST;
    public static Block SEWING_TABLE;
    public static Item SEWING_TABLE_ITEM;
    public static final java.util.List<Item> FURNITURE_ITEMS = new java.util.ArrayList<>();
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.StorageBlockEntity> STORAGE_BLOCK_ENTITY;
    public static Item CAMERA, UMBRELLA, SCRAPBOOK, GUIDE, BACKPACK, BUILDING_CHALK, ROAD_PLANNER;
    public static final java.util.List<Item> COSTUMES = new java.util.ArrayList<>();
    public static final java.util.List<Item> JEWELRY = new java.util.ArrayList<>();
    /** Nail polish, one bottle per colour (FigureShapes.NAILS 1..). */
    public static final java.util.List<Item> NAIL_POLISH = new java.util.ArrayList<>();
    public static Block LIGHT_SWITCH;
    public static Block LIGHT_PANEL;
    public static Block PLATE, DINNER_TABLE, PHOTO_FRAME;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity> PHOTO_FRAME_BLOCK_ENTITY;
    public static Block BIG_SCREEN;
    public static Block ELEVATOR, BILLBOARD, VIDEO_WALL, WALL_SAFE;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.BigScreenBlockEntity> BIG_SCREEN_BLOCK_ENTITY;
    public static Block BLACKJACK_TABLE, HAMMOCK, POOL_TABLE, LOVE_LOCK, CARVED_INITIALS;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity> CARVED_INITIALS_BLOCK_ENTITY;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.PoolTableBlockEntity> POOL_TABLE_BLOCK_ENTITY;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.HammockBlockEntity> HAMMOCK_BLOCK_ENTITY;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.BlackjackTableBlockEntity> BLACKJACK_TABLE_BLOCK_ENTITY;
    public static Item CASINO_CHIP, GAME_CONTROLLER, POOL_CUE, BEACH_HOUSE_BLUEPRINT;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.HifiBlockEntity> HIFI_BLOCK_ENTITY;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.HifiOutputBlockEntity> HIFI_OUTPUT_BLOCK_ENTITY;
    /** Bar drinks (no alcohol): pink lemonade, cherry cola, strawberry milkshake, sparkling grape juice. */
    public static final java.util.List<Item> DRINKS = new java.util.ArrayList<>();
    public static Item PINK_LEMONADE, CHERRY_COLA, STRAWBERRY_SHAKE, GRAPE_FIZZ;
    public static Item DIRTY_PLATES, SPEAKER_CABLE, CAR_KEYS, SPORTS_CAR_KEYS, GT_CAR_KEYS, CAR_HAULER_KEYS, WIDEBODY_KEYS, FORMULA_KEYS, VAN_KEYS, VAN_UPGRADE, REASONS_JAR, MUSCLE_CAR_KEYS, SEMI_KEYS, TRACTOR_KEYS, FIGHTER_JET, HELICOPTER;
    public static net.minecraft.world.level.block.entity.BlockEntityType<com.beckytidus.girlfriendmod.block.CasinoBlockEntity> CASINO_BLOCK_ENTITY;
    public static Block SLOT_MACHINE, ROULETTE_TABLE, POOL_LOUNGER, PHOTO_BOOTH;
    public static Block AMPLIFIER, SPEAKER, SUBWOOFER, WALL_TV;
    public static Block FRIDGE, LOVE_LETTER_DRAWER, STOVE, FIREPLACE, PRESENT, CHRISTMAS_TREE, MIRROR, VANITY, PLUSHIE;

    /** Register a block + item in the furniture tab. */
    private static Block home(String name, java.util.function.Function<BlockBehaviour.Properties, Block> make, float strength, SoundType sound,
                              java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> light) {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, name);
        Block block = Registry.register(BuiltInRegistries.BLOCK, id, make.apply(BlockBehaviour.Properties.of()
            .strength(strength).sound(sound).noOcclusion().lightLevel(light).setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), id))));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, id,
            new BlockItem(block, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), id)))));
        return block;
    }

    private static final java.util.List<Block> HOUSE_STORAGE = new java.util.ArrayList<>();

    private static Block storage(String name, int rows, float strength, double[]... boxes) {
        Block b = home(name, p -> new com.beckytidus.girlfriendmod.block.StorageBlock(p, rows, net.minecraft.sounds.SoundEvents.BARREL_OPEN, boxes), strength, SoundType.WOOD, st -> 0);
        HOUSE_STORAGE.add(b);
        return b;
    }

    private static void deco(String name, boolean connects, boolean dyeable, String sit, float strength, SoundType sound, int light, double[]... boxes) {
        home(name, p -> new com.beckytidus.girlfriendmod.block.FurnitureBlock(p, connects, dyeable, sit, boxes), strength, sound, st -> light);
    }

    /** The whole-house furniture set. */
    private static void registerHouse() {
        var H = SoundType.WOOD;
        var lit = com.beckytidus.girlfriendmod.block.LitFurnitureBlock.LIT;
        double[] FULL = {0, 0, 0, 16, 16, 16};
        // living room
        deco("coffee_table", true, false, null, 1.5f, H, 0, new double[]{0, 6, 0, 16, 7, 16});
        deco("bookcase", false, false, null, 1.5f, H, 0, FULL);
        deco("floor_lamp", false, true, null, 1.0f, SoundType.METAL, 14, new double[]{5, 0, 5, 11, 16, 11});
        deco("ceiling_fan", false, false, null, 1.0f, H, 0, new double[]{1, 9, 1, 15, 16, 15});
        deco("beanbag", false, true, null, 0.5f, SoundType.WOOL, 0, new double[]{1, 0, 1, 15, 8, 15});
        deco("rug", true, true, null, 0.2f, SoundType.WOOL, 0, new double[]{0, 0, 0, 16, 0.6, 16});
        deco("wall_clock", false, false, null, 0.5f, H, 0, new double[]{3, 3, 0, 13, 13, 1});
        deco("potted_plant", false, false, null, 0.3f, SoundType.GRASS, 0, new double[]{4, 0, 4, 12, 14, 12});
        deco("curtains", true, true, null, 0.3f, SoundType.WOOL, 0, new double[]{0, 0, 0, 16, 16, 3});
        deco("cat_tree", false, true, null, 1.0f, H, 0, new double[]{1, 0, 1, 15, 16, 15});
        // kitchen
        deco("kitchen_counter", true, false, null, 2.0f, SoundType.STONE, 0, FULL);
        home("kitchen_sink", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Sink(p, false, FULL), 2.0f, SoundType.STONE, st -> 0);
        storage("cabinet", 2, 1.5f, new double[]{0, 2, 0, 16, 16, 10});
        home("coffee_maker", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.CoffeeMaker(p, new double[]{4, 0, 4, 12, 11, 13}), 1.0f, SoundType.METAL, st -> 0);
        deco("microwave", false, true, null, 1.0f, SoundType.METAL, 0, new double[]{2, 0, 3, 14, 7, 13});
        deco("toaster", false, true, null, 1.0f, SoundType.METAL, 0, new double[]{4, 0, 5, 12, 7, 11});
        deco("bar_stool", false, true, "bar_night", 1.0f, H, 0, new double[]{4, 0, 4, 12, 14, 12});
        // bedroom
        storage("nightstand", 1, 1.5f, new double[]{1, 0, 1, 15, 12, 15});
        storage("dresser", 3, 1.5f, new double[]{0, 0, 2, 16, 15, 16});
        // bathroom
        home("toilet", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Toilet(p, new double[]{3, 0, 1, 13, 16, 15}), 1.5f, SoundType.STONE, st -> 0);
        home("bathroom_sink", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Sink(p, false, new double[]{1, 0, 2, 15, 12, 16}), 1.5f, SoundType.STONE, st -> 0);
        deco("towel_rack", false, true, null, 0.5f, H, 0, new double[]{1, 0, 0, 15, 11, 3});
        deco("shower", false, false, null, 1.5f, SoundType.GLASS, 0, new double[]{0, 0, 0, 16, 1, 16}, new double[]{0, 0, 0, 16, 16, 0.5}, new double[]{0, 0, 0, 0.5, 16, 16},
            new double[]{15.5, 0, 0, 16, 16, 16});
        // outdoor
        home("hot_tub", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.HotTub(p, new double[]{0, 0, 0, 16, 10, 16}), 2.0f, H, st -> 6);
        deco("patio_set", false, true, null, 1.5f, H, 0, new double[]{3, 0, 3, 13, 11, 13});
        deco("garden_arch", false, true, null, 1.5f, H, 0, new double[]{0, 0, 6, 2, 16, 10}, new double[]{14, 0, 6, 16, 16, 10});
        storage("mailbox", 1, 1.0f, new double[]{4, 0, 3, 12, 16, 13});
        home("bbq_grill", p -> new com.beckytidus.girlfriendmod.block.LitFurnitureBlock(p, false, null, new double[]{2, 0, 2, 14, 13, 14}), 2.0f, SoundType.METAL, st -> st.getValue(lit) ? 10 : 0);
        home("fire_pit", p -> new com.beckytidus.girlfriendmod.block.LitFurnitureBlock(p, true, "fire_pit", new double[]{1, 0, 1, 15, 3, 15}), 2.0f, SoundType.STONE, st -> st.getValue(lit) ? 15 : 0);
        // fun
        home("piano", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Perform(p, "piano", new double[]{0, 0, 2, 16, 16, 14}), 2.0f, H, st -> 0);
        home("karaoke_mic", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Perform(p, "karaoke", new double[]{5, 0, 5, 11, 16, 11}), 1.0f, SoundType.METAL, st -> 0);
        home("arcade_cabinet", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Opens(p, "arcade", true, new double[]{2, 0, 2, 14, 16, 14}), 2.0f, SoundType.METAL, st -> 7);
        POOL_TABLE = home("pool_table", com.beckytidus.girlfriendmod.block.PoolTableBlock::new, 2.0f, H, st -> 0);
        POOL_TABLE_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "pool_table"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.PoolTableBlockEntity::new, java.util.Set.of(POOL_TABLE)));
        home("telescope", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Perform(p, "telescope", new double[]{3, 0, 3, 13, 16, 13}), 1.0f, H, st -> 0);
        deco("game_table", false, false, "board_game", 1.5f, H, 0, new double[]{1, 0, 1, 15, 13, 15});
        // special
        home("calendar", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Opens(p, "calendar", true, new double[]{3, 2, 0, 13, 14, 1}), 0.5f, H, st -> 0);
        home("love_sign", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Opens(p, "love_sign", true, new double[]{1, 0, 6, 15, 16, 10}), 1.0f, H, st -> 0);
        deco("wedding_arch", false, true, "wedding", 1.5f, SoundType.WOOL, 0, new double[]{0, 0, 6, 16, 2, 10});
        home("easel", com.beckytidus.girlfriendmod.block.EaselBlock::new, 1.0f, H, st -> 0);
        storage("piggy_bank", 1, 0.8f, new double[]{4, 0, 3, 12, 9, 13});
        // casino floor (with the blackjack table)
        SLOT_MACHINE = home("slot_machine", com.beckytidus.girlfriendmod.block.CasinoBlocks.SlotMachine::new, 2.0f, SoundType.METAL, st -> 7);
        ROULETTE_TABLE = home("roulette_table", com.beckytidus.girlfriendmod.block.CasinoBlocks.RouletteTable::new, 2.0f, H, st -> 0);
        CASINO_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "casino"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.CasinoBlockEntity::new, java.util.Set.of(SLOT_MACHINE, ROULETTE_TABLE)));
        PHOTO_BOOTH = home("photo_booth", p -> new com.beckytidus.girlfriendmod.block.FurnitureBlock(p, false, true, "photo_booth", new double[]{1, 0, 1, 15, 16, 15}), 1.5f, H, st -> 4);
        // by the pool
        POOL_LOUNGER = home("pool_lounger", p -> new com.beckytidus.girlfriendmod.block.FurnitureBlock(p, true, true, "poolside", new double[]{0, 0, 0, 16, 6, 16}, new double[]{0, 6, 0, 16, 12, 5}), 1.0f, H, st -> 0);
        // the hi-fi: amp + speakers + subwoofer + wall TV, wired with the speaker cable
        AMPLIFIER = home("amplifier", com.beckytidus.girlfriendmod.block.HifiBlocks.Amp::new, 1.5f, SoundType.METAL, st -> 3);
        SPEAKER = home("speaker", p -> new com.beckytidus.girlfriendmod.block.HifiBlocks.Speaker(p, new double[]{3, 0, 4, 13, 16, 13}), 1.5f, H, st -> 0);
        SUBWOOFER = home("subwoofer", p -> new com.beckytidus.girlfriendmod.block.HifiBlocks.Subwoofer(p, new double[]{1, 0, 1, 15, 14, 15}), 2.0f, H, st -> 0);
        WALL_TV = home("wall_tv", com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv::new, 1.5f, SoundType.GLASS,
            st -> st.getValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.LIT) ? 9 : 0);
        HIFI_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "amplifier"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.HifiBlockEntity::new, java.util.Set.of(AMPLIFIER)));
        HIFI_OUTPUT_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "hifi_output"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.HifiOutputBlockEntity::new, java.util.Set.of(SPEAKER, SUBWOOFER, WALL_TV)));
        Identifier keysId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "car_keys");
        CAR_KEYS = Registry.register(BuiltInRegistries.ITEM, keysId, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), keysId)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR));
        Identifier sportsKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sports_car_keys");
        SPORTS_CAR_KEYS = Registry.register(BuiltInRegistries.ITEM, sportsKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), sportsKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR));
        Identifier gtKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "gt_race_car_keys");
        GT_CAR_KEYS = Registry.register(BuiltInRegistries.ITEM, gtKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), gtKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR));
        Identifier haulerKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "car_hauler_keys");
        CAR_HAULER_KEYS = Registry.register(BuiltInRegistries.ITEM, haulerKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), haulerKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR_HAULER));
        Identifier wideKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "widebody_keys");
        WIDEBODY_KEYS = Registry.register(BuiltInRegistries.ITEM, wideKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), wideKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY));
        Identifier formulaKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "formula_car_keys");
        FORMULA_KEYS = Registry.register(BuiltInRegistries.ITEM, formulaKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), formulaKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.FORMULA));
        Identifier vanKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "van_keys");
        VAN_KEYS = Registry.register(BuiltInRegistries.ITEM, vanKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), vanKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN));
        Identifier muscleKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "muscle_car_keys");
        MUSCLE_CAR_KEYS = Registry.register(BuiltInRegistries.ITEM, muscleKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), muscleKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR));
        Identifier semiKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "semi_keys");
        SEMI_KEYS = Registry.register(BuiltInRegistries.ITEM, semiKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), semiKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI));
        Identifier tractorKeys = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "tractor_keys");
        TRACTOR_KEYS = Registry.register(BuiltInRegistries.ITEM, tractorKeys, new com.beckytidus.girlfriendmod.item.CarKeysItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), tractorKeys)), () -> com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR));
        Identifier jetId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "fighter_jet");
        FIGHTER_JET = Registry.register(BuiltInRegistries.ITEM, jetId, new com.beckytidus.girlfriendmod.item.JetItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), jetId))));
        PINK_LEMONADE = drink("pink_lemonade");
        CHERRY_COLA = drink("cherry_cola");
        STRAWBERRY_SHAKE = drink("strawberry_shake");
        GRAPE_FIZZ = drink("grape_fizz");
        Identifier heliId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "helicopter");
        HELICOPTER = Registry.register(BuiltInRegistries.ITEM, heliId, new com.beckytidus.girlfriendmod.item.HeliItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), heliId))));
        Identifier jarId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "jar_of_reasons");
        REASONS_JAR = Registry.register(BuiltInRegistries.ITEM, jarId, new com.beckytidus.girlfriendmod.item.ReasonsJarItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), jarId))));
        Identifier upId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "van_storage_upgrade");
        VAN_UPGRADE = Registry.register(BuiltInRegistries.ITEM, upId, new Item(new Item.Properties().stacksTo(16).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), upId))));
        Identifier dirtyId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dirty_plates");
        DIRTY_PLATES = Registry.register(BuiltInRegistries.ITEM, dirtyId, new Item(new Item.Properties().stacksTo(16).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), dirtyId))));
        Identifier cableId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "speaker_cable");
        SPEAKER_CABLE = Registry.register(BuiltInRegistries.ITEM, cableId, new com.beckytidus.girlfriendmod.block.HifiBlocks.Cable(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), cableId))));
        home("sunroof", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Growth(p, FULL), 0.5f, SoundType.GLASS, st -> 0);
        home("grow_light", p -> new com.beckytidus.girlfriendmod.block.HouseBlocks.Growth(p, new double[]{1, 13, 1, 15, 16, 15}), 0.5f, SoundType.GLASS, st -> 15);
        registerRooms();
    }

    public static final java.util.List<Item> ROOM_KITS = new java.util.ArrayList<>();

    private static void lamp(String name, boolean dyeable, float strength, SoundType sound, int light, double[]... boxes) {
        home(name, p -> new com.beckytidus.girlfriendmod.block.LampBlock(p, dyeable, boxes), strength, sound,
            st -> st.getValue(com.beckytidus.girlfriendmod.block.LampBlock.LIT) ? light : 0);
    }

    private static void kit(String name, String room, java.util.List<com.beckytidus.girlfriendmod.item.RoomKitItem.Piece> pieces) {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, name);
        Item item = Registry.register(BuiltInRegistries.ITEM, id, new com.beckytidus.girlfriendmod.item.RoomKitItem(new Item.Properties().stacksTo(16)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), id)), room, pieces));
        ROOM_KITS.add(item);
        FURNITURE_ITEMS.add(item);
    }

    /** Modern kitchen, garage, a fuller living room and bedroom, her toys and collectibles, and kits that set up a whole room. */
    private static void registerRooms() {
        var H = SoundType.WOOD;
        var M = SoundType.METAL;
        var S = SoundType.STONE;
        double[] FULL = {0, 0, 0, 16, 16, 16};
        // modern kitchen
        deco("modern_counter", true, true, null, 2.0f, S, 0, FULL);
        deco("kitchen_island", true, true, null, 2.0f, S, 0, FULL);
        lamp("wall_oven", true, 2.5f, M, 9, FULL);
        deco("range_hood", false, false, null, 1.5f, M, 0, new double[]{1, 2, 1, 15, 16, 15});
        deco("dishwasher", false, true, null, 2.0f, M, 0, FULL);
        deco("stand_mixer", false, true, null, 1.0f, M, 0, new double[]{4, 0, 5, 13, 12, 11});
        deco("fruit_bowl", false, false, null, 0.3f, SoundType.DECORATED_POT, 0, new double[]{3, 0, 3, 13, 5, 13});
        deco("knife_block", false, false, null, 0.5f, H, 0, new double[]{5, 0, 6, 11, 9, 10});
        deco("pot_rack", false, false, null, 1.0f, M, 0, new double[]{1, 7, 5, 15, 16, 11});
        // garage
        storage("tool_chest", 3, 2.5f, new double[]{1, 0, 2, 15, 16, 15});
        storage("toolbox", 1, 1.0f, new double[]{3, 0, 5, 13, 8, 11});
        deco("pegboard", false, false, null, 1.0f, H, 0, new double[]{0, 0, 0, 16, 16, 3});
        deco("workbench", true, false, null, 2.0f, H, 0, new double[]{0, 0, 0, 16, 15, 16});
        deco("tire_stack", false, false, null, 1.0f, SoundType.WOOL, 0, new double[]{2, 0, 2, 14, 12, 14});
        deco("oil_drum", false, true, null, 2.0f, M, 0, new double[]{2, 0, 2, 14, 15, 14});
        storage("garage_shelf", 2, 2.0f, new double[]{0, 0, 0, 16, 16, 10});
        // living room
        deco("armchair", false, true, null, 1.5f, SoundType.WOOL, 0, new double[]{0, 0, 1, 16, 9, 15}, new double[]{1, 9, 1, 15, 18, 4});
        deco("tv_console", true, false, null, 1.5f, H, 0, new double[]{0, 0, 2, 16, 8, 14});
        deco("side_table", false, false, null, 1.0f, H, 0, new double[]{2, 0, 2, 14, 11.5, 14});
        deco("wall_art", false, true, null, 0.5f, H, 0, new double[]{1, 2, 0, 15, 14, 1});
        deco("big_plant", false, true, null, 0.5f, SoundType.GRASS, 0, new double[]{3, 0, 3, 13, 16, 13});
        deco("wall_shelf", false, false, null, 0.8f, H, 0, new double[]{0, 6, 0, 16, 7, 7});
        // bedroom
        deco("desk", true, true, null, 1.5f, H, 0, new double[]{0, 12, 0, 16, 13.5, 13}, new double[]{0, 0, 0, 2, 12, 13}, new double[]{10, 0, 1, 16, 12, 13});
        deco("desk_chair", false, true, null, 1.0f, M, 0, new double[]{3, 0, 3, 13, 9, 13}, new double[]{3, 9, 2, 13, 18, 4});
        lamp("lava_lamp", true, 0.5f, SoundType.GLASS, 10, new double[]{5.5, 0, 5.5, 10.5, 13, 10.5});
        storage("jewelry_box", 1, 0.5f, new double[]{4, 0, 5, 12, 5, 11});
        storage("laundry_hamper", 1, 0.8f, new double[]{3, 0, 3, 13, 13, 13});
        deco("pillow_pile", false, true, null, 0.3f, SoundType.WOOL, 0, new double[]{1, 0, 1, 15, 6, 15});
        // her toys and collectibles
        deco("bunny_plush", false, true, null, 0.3f, SoundType.WOOL, 0, new double[]{5, 0, 6, 11, 15, 11});
        deco("figurine_shelf", false, false, null, 1.5f, H, 0, new double[]{0, 0, 0, 16, 16, 10});
        deco("snow_globe", false, false, null, 0.3f, SoundType.GLASS, 0, new double[]{5, 0, 5, 11, 8, 11});
        deco("dollhouse", false, true, null, 1.0f, H, 0, new double[]{1, 0, 2, 15, 14, 14});
        lamp("crystal_display", false, 0.8f, SoundType.AMETHYST, 5, new double[]{3, 0, 3, 13, 10, 13});
        // kits: a whole room in one click
        kit("living_room_kit", "living room", com.beckytidus.girlfriendmod.item.RoomKitItem.livingRoom());
        kit("bedroom_kit", "bedroom", com.beckytidus.girlfriendmod.item.RoomKitItem.bedroom());
        kit("kitchen_kit", "kitchen", com.beckytidus.girlfriendmod.item.RoomKitItem.kitchen());
        kit("garage_kit", "garage", com.beckytidus.girlfriendmod.item.RoomKitItem.garage());
    }

    private static void registerHome() {
        var lit = com.beckytidus.girlfriendmod.block.LitFurnitureBlock.LIT;
        FRIDGE = home("fridge", p -> new com.beckytidus.girlfriendmod.block.StorageBlock(p, 3, net.minecraft.sounds.SoundEvents.BARREL_OPEN, new double[]{1, 0, 1, 15, 16, 15}), 2.5f, SoundType.METAL, st -> 0);
        STOVE = home("stove", p -> new com.beckytidus.girlfriendmod.block.LitFurnitureBlock(p, false, null, new double[]{0, 0, 0, 16, 15, 16}), 2.5f, SoundType.METAL, st -> st.getValue(lit) ? 10 : 0);
        furniture("dinner_table", true, true, "dinner", 1.5f, SoundType.WOOD, new double[]{0, 13, 0, 16, 15, 16}, new double[]{7, 0, 7, 9, 13, 9});
        DINNER_TABLE = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dinner_table"));
        PLATE = home("plate", com.beckytidus.girlfriendmod.block.PlateBlock::new, 0.3f, SoundType.DECORATED_POT, st -> 0);
        PHOTO_FRAME = home("photo_frame", com.beckytidus.girlfriendmod.block.PhotoFrameBlock::new, 0.5f, SoundType.WOOD, st -> 0);
        PHOTO_FRAME_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "photo_frame"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity::new, java.util.Set.of(PHOTO_FRAME)));
        ELEVATOR = home("elevator", com.beckytidus.girlfriendmod.block.ElevatorBlock::new, 2.0f, SoundType.METAL, st -> 7);
        BILLBOARD = home("billboard", p -> com.beckytidus.girlfriendmod.block.AdPanelBlock.make(p, 6, 3, 6), 1.0f, SoundType.GLASS, st -> 12);
        VIDEO_WALL = home("video_wall", p -> com.beckytidus.girlfriendmod.block.AdPanelBlock.make(p, 8, 16, 3), 1.0f, SoundType.GLASS, st -> 12);
        BIG_SCREEN = home("big_screen", com.beckytidus.girlfriendmod.block.BigScreenBlock::new, 0.8f, SoundType.GLASS, st -> 0);
        BIG_SCREEN_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "big_screen"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.BigScreenBlockEntity::new, java.util.Set.of(BIG_SCREEN)));
        BLACKJACK_TABLE = home("blackjack_table", com.beckytidus.girlfriendmod.block.BlackjackTableBlock::new, 1.5f, SoundType.WOOD, st -> 0);
        BLACKJACK_TABLE_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "blackjack_table"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.BlackjackTableBlockEntity::new, java.util.Set.of(BLACKJACK_TABLE)));
        Identifier chipId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "casino_chip");
        CASINO_CHIP = Registry.register(BuiltInRegistries.ITEM, chipId, new Item(new Item.Properties().stacksTo(99).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), chipId))));
        furniture("dining_chair", false, true, "dinner", 1.5f, SoundType.WOOD, new double[]{2, 0, 2, 14, 8, 14}, new double[]{2, 8, 2, 14, 18, 4});
        FIREPLACE = home("fireplace", p -> new com.beckytidus.girlfriendmod.block.LitFurnitureBlock(p, true, "fireplace_cuddle", new double[]{0, 0, 0, 16, 16, 7}, new double[]{0, 0, 0, 2, 16, 16},
            new double[]{14, 0, 0, 16, 16, 16}, new double[]{0, 12, 0, 16, 16, 16}), 3.0f, SoundType.STONE, st -> st.getValue(lit) ? 14 : 0);
        furniture("porch_swing", true, true, "porch_swing", 1.5f, SoundType.WOOD, new double[]{0, 4, 2, 16, 8, 14}, new double[]{0, 8, 1, 16, 16, 4});
        HAMMOCK = home("hammock", com.beckytidus.girlfriendmod.block.HammockBlock::new, 0.8f, SoundType.WOOL, st -> 0);
        HAMMOCK_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "hammock"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.HammockBlockEntity::new, java.util.Set.of(HAMMOCK)));
        MIRROR = home("mirror", p -> new com.beckytidus.girlfriendmod.block.MirrorBlock(p, new double[]{1, 0, 0, 15, 16, 3}), 1.0f, SoundType.GLASS, st -> 0);
        VANITY = home("vanity", p -> new com.beckytidus.girlfriendmod.block.FurnitureBlock(p, false, true, null, new double[]{0, 0, 0, 16, 12, 10}), 1.5f, SoundType.WOOD, st -> 0);
        LIGHT_SWITCH = home("light_switch", com.beckytidus.girlfriendmod.block.LightSwitchBlock::new, 0.5f, SoundType.STONE, st -> 0);
        LIGHT_PANEL = home("light_panel", com.beckytidus.girlfriendmod.block.LightPanelBlock::new, 0.4f, SoundType.GLASS,
            st -> st.getValue(com.beckytidus.girlfriendmod.block.LightPanelBlock.LIT) ? 15 : 0);
        PLUSHIE = home("plushie", p -> new com.beckytidus.girlfriendmod.block.FurnitureBlock(p, false, true, null, new double[]{4, 0, 5, 12, 10, 11}), 0.3f, SoundType.WOOL, st -> 0);
        furnitureLit("fairy_lights", 11, true, false, null, 0.2f, SoundType.GLASS, new double[]{0, 6, 0, 16, 10, 2});
        CHRISTMAS_TREE = home("christmas_tree", p -> new com.beckytidus.girlfriendmod.block.ChristmasTreeBlock(p, new double[]{2, 0, 2, 14, 16, 14}), 1.0f, SoundType.GRASS, st -> 12);
        PRESENT = home("present", p -> new com.beckytidus.girlfriendmod.block.PresentBlock(p, new double[]{3, 0, 3, 13, 9, 13}), 0.5f, SoundType.WOOL, st -> 0);
        WALL_SAFE = home("wall_safe", p -> new com.beckytidus.girlfriendmod.block.StorageBlock(p, 3, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, new double[]{0, 0, 0, 16, 16, 16}), 50f, SoundType.METAL, st -> 0);
        HOUSE_STORAGE.add(WALL_SAFE);
        home("customs_pad", com.beckytidus.girlfriendmod.block.CustomsPadBlock::new, 1.5f, SoundType.METAL, st -> 12);
        home("vending_machine", p -> new com.beckytidus.girlfriendmod.block.VendingBlock(p, new double[]{1, 0, 1, 15, 16, 15}), 3f, SoundType.METAL, st -> 9);
        LOVE_LETTER_DRAWER = home("love_letter_drawer", p -> new com.beckytidus.girlfriendmod.block.StorageBlock(p, 1, net.minecraft.sounds.SoundEvents.CHISELED_BOOKSHELF_PICKUP, new double[]{1, 0, 1, 15, 14, 15}), 1.5f, SoundType.WOOD, st -> 0);
        registerHouse();
        java.util.Set<Block> storage = new java.util.HashSet<>(java.util.List.of(FRIDGE, LOVE_LETTER_DRAWER, PRESENT));
        storage.addAll(HOUSE_STORAGE);
        STORAGE_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "storage"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.StorageBlockEntity::new, storage));
    }

    private static void furniture(String name, boolean connects, boolean dyeable, String sit, float strength, SoundType sound, double[]... boxes) {
        furnitureLit(name, 0, connects, dyeable, sit, strength, sound, boxes);
    }

    private static void furnitureLit(String name, int light, boolean connects, boolean dyeable, String sit, float strength, SoundType sound, double[]... boxes) {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, name);
        Block block = Registry.register(BuiltInRegistries.BLOCK, id, new com.beckytidus.girlfriendmod.block.FurnitureBlock(BlockBehaviour.Properties.of()
            .strength(strength).sound(sound).noOcclusion().lightLevel(st -> light).setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), id)), connects, dyeable, sit, boxes));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, id,
            new BlockItem(block, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), id)))));
    }

    public static void register() {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "girlfriend_summoner");
        ResourceKey<Item> key = ResourceKey.create(BuiltInRegistries.ITEM.key(), id);

        Item.Properties settings = new Item.Properties()
                .stacksTo(1)
                .setId(key);

        GIRLFRIEND_SUMMONER = Registry.register(
            BuiltInRegistries.ITEM,
            id,
            new GirlFriendSummonerItem(settings)
        );


        Identifier clothingId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "clothing");
        CLOTHING = Registry.register(BuiltInRegistries.ITEM, clothingId,
            new Item(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), clothingId))));

        Identifier locketId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "heart_locket");
        HEART_LOCKET = Registry.register(BuiltInRegistries.ITEM, locketId,
            new com.beckytidus.girlfriendmod.item.HeartLocketItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), locketId))));

        furniture("couch", true, true, "couch_sit_together", 1.5f, SoundType.WOOL, new double[]{0, 0, 0, 16, 8, 16}, new double[]{0, 8, 0, 16, 16, 4});
        furniture("rocking_chair", false, true, "rocking_chair", 1.5f, SoundType.WOOD, new double[]{2, 0, 2, 14, 8, 14}, new double[]{2, 8, 2, 14, 16, 4});
        furniture("picnic_blanket", false, false, "stargazing", 0.3f, SoundType.WOOL, new double[]{0, 0, 0, 16, 1, 16});
        furniture("gaming_chair", false, false, "gaming_chair", 1.5f, SoundType.WOOL, new double[]{1, 0, 1, 15, 8, 15}, new double[]{2, 8, 0, 14, 20, 4});
        furniture("gaming_desk", true, false, null, 2.0f, SoundType.METAL, new double[]{0, 12, 0, 16, 13, 16});
        furniture("gaming_table", true, false, null, 2.0f, SoundType.METAL, new double[]{0, 12, 0, 16, 13, 16});
        home("love_jukebox", com.beckytidus.girlfriendmod.block.MusicBoxBlock::new, 1.5f, SoundType.WOOD, st -> 6);
        LOVE_LOCK = home("love_lock", com.beckytidus.girlfriendmod.block.LoveLockBlock::new, 1.0f, SoundType.METAL, st -> 0);
        Identifier carveId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "carved_initials");
        CARVED_INITIALS = Registry.register(BuiltInRegistries.BLOCK, carveId, new com.beckytidus.girlfriendmod.block.CarvedInitialsBlock(BlockBehaviour.Properties.of()
            .strength(1.0f).sound(SoundType.WOOD).noOcclusion().setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), carveId))));
        CARVED_INITIALS_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, carveId,
            new net.minecraft.world.level.block.entity.BlockEntityType<>(com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity::new, java.util.Set.of(CARVED_INITIALS)));
        Identifier padId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "game_controller");
        GAME_CONTROLLER = Registry.register(BuiltInRegistries.ITEM, padId, new Item(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), padId))));
        Identifier bhId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "beach_house_blueprint");
        BEACH_HOUSE_BLUEPRINT = Registry.register(BuiltInRegistries.ITEM, bhId, new com.beckytidus.girlfriendmod.item.BlueprintItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), bhId)), "beach_house"));
        Identifier cueId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "pool_cue");
        POOL_CUE = Registry.register(BuiltInRegistries.ITEM, cueId, new com.beckytidus.girlfriendmod.item.PoolCueItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), cueId))));
        furnitureLit("gaming_monitor", 6, true, false, null, 1.0f, SoundType.GLASS, new double[]{0, 0, 6, 16, 12, 10});
        furnitureLit("gaming_pc", 9, false, false, null, 2.0f, SoundType.METAL, new double[]{4, 0, 2, 12, 16, 14});
        Identifier tvId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "tv");
        Block tv = Registry.register(BuiltInRegistries.BLOCK, tvId, new com.beckytidus.girlfriendmod.block.TvBlock(BlockBehaviour.Properties.of()
            .strength(1.5f).sound(SoundType.GLASS).noOcclusion().lightLevel(st -> st.getValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT) ? 10 : 0)
            .setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), tvId))));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, tvId, new BlockItem(tv, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), tvId)))));
        registerHome();
        Identifier camId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "camera");
        CAMERA = Registry.register(BuiltInRegistries.ITEM, camId, new com.beckytidus.girlfriendmod.item.CameraItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), camId))));
        Identifier umbId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "umbrella");
        UMBRELLA = Registry.register(BuiltInRegistries.ITEM, umbId, new Item(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), umbId))));
        Identifier gId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "girlfriend_guide");
        GUIDE = Registry.register(BuiltInRegistries.ITEM, gId, new com.beckytidus.girlfriendmod.item.GuideBookItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), gId))));
        Identifier chalkId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "building_chalk");
        BUILDING_CHALK = Registry.register(BuiltInRegistries.ITEM, chalkId, new com.beckytidus.girlfriendmod.item.BuildingChalkItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), chalkId))));
        Identifier roadId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "road_planner");
        ROAD_PLANNER = Registry.register(BuiltInRegistries.ITEM, roadId, new com.beckytidus.girlfriendmod.item.RoadPlannerItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), roadId))));
        Identifier bpId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "adventurer_backpack");
        BACKPACK = Registry.register(BuiltInRegistries.ITEM, bpId, new Item(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), bpId))));
        Identifier sbId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "scrapbook");
        SCRAPBOOK = Registry.register(BuiltInRegistries.ITEM, sbId, new com.beckytidus.girlfriendmod.item.ScrapbookItem(new Item.Properties().stacksTo(1)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), sbId))));
        for (String role : new String[]{"pizza", "idol", "maid", "cheer", "nurse", "magic"}) {
            Identifier cid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "costume_" + role);
            COSTUMES.add(Registry.register(BuiltInRegistries.ITEM, cid, new com.beckytidus.girlfriendmod.item.CostumeItem(new Item.Properties().stacksTo(1)
                .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), cid)), role)));
        }
        for (String kind : new String[]{"necklace", "bracelet", "earrings", "ring", "diamond_ring"}) {
            Identifier jid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "gold_" + kind);
            JEWELRY.add(Registry.register(BuiltInRegistries.ITEM, jid, new com.beckytidus.girlfriendmod.item.JewelryItem(new Item.Properties().stacksTo(1)
                .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), jid)), kind)));
        }
        for (int c = 1; c < com.beckytidus.girlfriendmod.content.FigureShapes.NAILS.length; c++) {
            String name = "nail_polish_" + com.beckytidus.girlfriendmod.content.FigureShapes.NAILS[c].toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
            Identifier nid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, name);
            NAIL_POLISH.add(Registry.register(BuiltInRegistries.ITEM, nid, new com.beckytidus.girlfriendmod.item.NailPolishItem(new Item.Properties().stacksTo(16)
                .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), nid)), c)));
        }
        furniture("bathtub", true, false, "bath", 2.0f, SoundType.STONE, new double[]{0, 0, 0, 16, 2, 16}, new double[]{0, 0, 0, 16, 10, 2}, new double[]{0, 0, 14, 16, 10, 16});

        for (var kind : com.beckytidus.girlfriendmod.zone.ZoneToolItem.Kind.values()) {
            String n = switch (kind) { case BRUSH -> "area_brush"; case RULER -> "area_ruler"; default -> "heart_compass"; };
            Identifier tid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, n);
            Item tool = Registry.register(BuiltInRegistries.ITEM, tid, new com.beckytidus.girlfriendmod.zone.ZoneToolItem(
                new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), tid)), kind));
            switch (kind) { case BRUSH -> AREA_BRUSH = tool; case RULER -> AREA_RULER = tool; default -> HEART_COMPASS = tool; }
        }
        Identifier postId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "heart_post");
        Block post = Registry.register(BuiltInRegistries.BLOCK, postId, new com.beckytidus.girlfriendmod.zone.AreaPostBlock(BlockBehaviour.Properties.of()
            .strength(1.0f).sound(SoundType.WOOD).noOcclusion().setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), postId))));
        AREA_POST = Registry.register(BuiltInRegistries.ITEM, postId, new BlockItem(post, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), postId))));

        Identifier bedId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "double_bed");
        Block bed = Registry.register(BuiltInRegistries.BLOCK, bedId, new com.beckytidus.girlfriendmod.block.DoubleBedBlock(BlockBehaviour.Properties.of()
            .strength(0.4f).sound(SoundType.WOOD).noOcclusion().setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), bedId))));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, bedId, new BlockItem(bed, new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), bedId)))));

        Identifier mapId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "travel_map");
        TRAVEL_MAP = Registry.register(BuiltInRegistries.ITEM, mapId, new com.beckytidus.girlfriendmod.item.TravelMapItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), mapId))));
        home("payphone", com.beckytidus.girlfriendmod.block.PayphoneBlock::new, 1.5f, SoundType.METAL, st -> 4);
        Identifier potionId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "mommy_potion");
        MOMMY_POTION = Registry.register(BuiltInRegistries.ITEM, potionId, new com.beckytidus.girlfriendmod.item.MommyPotionItem(new Item.Properties().stacksTo(16).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), potionId))));
        Identifier limoCardId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "limo_card");
        LIMO_CARD = Registry.register(BuiltInRegistries.ITEM, limoCardId, new com.beckytidus.girlfriendmod.item.RideCardItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), limoCardId)), "limo"));
        Identifier jetCardId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "jet_card");
        JET_CARD = Registry.register(BuiltInRegistries.ITEM, jetCardId, new com.beckytidus.girlfriendmod.item.RideCardItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), jetCardId)), "jet"));
        Identifier passId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "train_pass");
        TRAIN_PASS = Registry.register(BuiltInRegistries.ITEM, passId, new com.beckytidus.girlfriendmod.item.RideCardItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), passId)), "train"));
        Identifier fluteId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "champagne_flute");
        CHAMPAGNE_FLUTE = Registry.register(BuiltInRegistries.ITEM, fluteId, new Item(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), fluteId))));
        Identifier handheldId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "nova_ally");
        HANDHELD = Registry.register(BuiltInRegistries.ITEM, handheldId, new com.beckytidus.girlfriendmod.item.HandheldItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), handheldId))));
        Identifier phoneId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "phone");
        PHONE = Registry.register(BuiltInRegistries.ITEM, phoneId, new com.beckytidus.girlfriendmod.phone.PhoneItem(new Item.Properties().stacksTo(1).setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), phoneId))));
        Identifier closetId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "closet");
        Block closetBlock = Registry.register(BuiltInRegistries.BLOCK, closetId, new com.beckytidus.girlfriendmod.block.ClosetBlock(BlockBehaviour.Properties.of()
            .strength(2.0f).sound(SoundType.WOOD).noOcclusion().setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), closetId))));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, closetId, new BlockItem(closetBlock, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), closetId)))));

        Identifier glassDoorId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sliding_glass_door");
        Block glassDoor = Registry.register(BuiltInRegistries.BLOCK, glassDoorId, new com.beckytidus.girlfriendmod.block.SlidingDoorBlock(BlockBehaviour.Properties.of()
            .strength(1.0f).sound(SoundType.GLASS).noOcclusion().setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), glassDoorId))));
        GLASS_DOOR = glassDoor;
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, glassDoorId, new BlockItem(glassDoor,
            new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), glassDoorId)))));

        Identifier springId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "hot_spring_stone");
        Block spring = Registry.register(BuiltInRegistries.BLOCK, springId, new com.beckytidus.girlfriendmod.block.HotSpringStoneBlock(BlockBehaviour.Properties.of()
            .strength(1.5f).sound(SoundType.STONE).lightLevel(st -> 6).setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), springId))));
        FURNITURE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, springId, new BlockItem(spring, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), springId)))));

        Identifier tableId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sewing_table");
        SEWING_TABLE = Registry.register(BuiltInRegistries.BLOCK, tableId, new SewingTableBlock(BlockBehaviour.Properties.of()
            .strength(2.5f).sound(SoundType.WOOD).setId(ResourceKey.create(BuiltInRegistries.BLOCK.key(), tableId))));
        SEWING_TABLE_ITEM = Registry.register(BuiltInRegistries.ITEM, tableId,
            new BlockItem(SEWING_TABLE, new Item.Properties().setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), tableId))));
    }

    private static Item drink(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, name);
        Item item = Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties().stacksTo(16)
            .setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), id))
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(0.4f).alwaysEdible().build(),
                net.minecraft.world.item.component.Consumables.DEFAULT_DRINK)
            .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE)));
        DRINKS.add(item);
        return item;
    }
}
