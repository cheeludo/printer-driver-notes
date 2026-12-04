package com.beckytidus.girlfriendmod.command;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.SkinService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;

public class GirlFriendCommand {
    private static final double FIND_RANGE = 128.0;
    private static final SimpleCommandExceptionType NONE_NEARBY = new SimpleCommandExceptionType(Component.literal("You don't have a girlfriend nearby. Use /girlfriend summon or a Girlfriend Summoner!"));

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            registerGirlFriendCommand(dispatcher);
            // the districts round the city: /girlfriend vegas, museum, hills, newyork, bridge
            for (var k : com.beckytidus.girlfriendmod.city.Districts.everything())
                dispatcher.register(Commands.literal("girlfriend").then(Commands.literal(k.id()).executes(context -> district(context, k))));
        });
    }

    private static List<GirlFriendEntity> owned(ServerPlayer player) {
        return player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(FIND_RANGE), g -> g.isOwnedBy(player));
    }

    private static GirlFriendEntity closest(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return owned(player).stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(player))).orElseThrow(NONE_NEARBY::create);
    }

    /** Wipes her memories: the old her leaves quietly (no death, no drops) and a brand-new her appears. Keeps her look unless "random". */
    private static int fresh(CommandContext<CommandSourceStack> context, boolean random) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        List<GirlFriendEntity> mine = player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(4096), g -> g.isOwnedBy(player));
        GirlFriendEntity old = mine.stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(player))).orElse(null);
        String name = old != null ? old.getPlayerCustomName() : null;
        String look = old != null ? old.getTextureVariant() : null;
        String skinName = old != null ? old.getSkinOwnerName() : "";
        var skin = old != null ? old.getSkinProfile() : null;
        for (GirlFriendEntity g : mine) g.discard();
        com.beckytidus.girlfriendmod.phone.PhoneServer.forget(player);
        com.beckytidus.girlfriendmod.util.HerProfile.forget(player.getUUID());
        GirlFriendEntity gf = GirlFriendSummonerItem.summonNew(context.getSource().getLevel(), player);
        if (!random && old != null) {
            if (name != null && !name.isBlank()) gf.setPlayerCustomName(name);
            gf.setTextureVariant(look);
            if (skinName != null && !skinName.isBlank() && skin != null) gf.setSkinProfile(skinName, skin);
        }
        com.beckytidus.girlfriendmod.util.HerProfile.save(gf);
        reply(context, "A fresh start~ She doesn't remember anything yet. Be sweet to her.");
        return 1;
    }

    /** Things you can try right away, for testing: /girlfriend try <thing>. */
    public static final List<String> TRY = List.of("jealous", "her_birthday", "christmas", "valentine", "your_birthday", "fireworks", "love_tree",
        "wedding_party", "photoshoot", "matching", "scrapbook", "our_map", "selfie", "spicy_pic", "dream", "totem", "max_love", "night", "rain", "cue");

    private static int tryIt(CommandContext<CommandSourceStack> context, String thing) throws CommandSyntaxException {
        ServerPlayer p = context.getSource().getPlayerOrException();
        GirlFriendEntity gf = closest(context);
        var level = context.getSource().getLevel();
        var life = gf.life();
        try {
            if (!runTry(context, p, gf, level, life, thing)) return 0;
        } catch (RuntimeException e) {
            tryFailures++;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.error("GF TRY {} failed", thing, e);
            reply(context, "That one broke: " + e);
            return 0;
        }
        reply(context, "Trying: " + thing);
        return 1;
    }

    public static int tryFailures;

    private static boolean runTry(CommandContext<CommandSourceStack> context, ServerPlayer p, GirlFriendEntity gf, net.minecraft.server.level.ServerLevel level,
                                  com.beckytidus.girlfriendmod.interaction.LifeEvents life, String thing) {
        switch (thing) {
            case "jealous" -> life.jealousy().testConfront(p);
            case "her_birthday" -> {
                life.bigDays().setHerBirthdayToday();
                reply(context, "It's her birthday today~ say \"happy birthday\" in chat.");
            }
            case "christmas", "valentine" -> life.holidays().decorateNow(level, thing, p, gf.blockPosition());
            case "your_birthday" -> life.holidays().decorateNow(level, "birthday", p, gf.blockPosition());
            case "fireworks" -> life.bigDays().startFireworks(level, p, false);
            case "love_tree" -> gf.sayUrgent(life.bigDays().plantTree(p));
            case "wedding_party" -> life.bigDays().afterWedding(p);
            case "photoshoot" -> gf.sayUrgent(life.photoshoot().start(p));
            case "matching" -> gf.sayUrgent(life.cozy().sewMatching(p));
            case "scrapbook" -> gf.giveToOwner(life.bigDays().scrapbook(p));
            case "our_map" -> gf.giveToOwner(life.bigDays().ourMap(p));
            case "selfie" -> com.beckytidus.girlfriendmod.phone.PhoneServer.selfie(level.getServer(), p.getUUID(), gf, "For you~ 💕", "");
            case "spicy_pic" -> com.beckytidus.girlfriendmod.phone.PhoneServer.selfie(level.getServer(), p.getUUID(), gf, "Just for you... 😳💕",
                com.beckytidus.girlfriendmod.phone.PhoneServer.needyLook(gf.getRandom()));
            case "dream" -> life.dreamt();
            case "totem" -> p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            case "max_love" -> {
                gf.setRelationshipLevel(100);
                gf.setAffection(100);
                gf.setMoodLevel(100);
            }
            case "night" -> level.getServer().getCommands().performPrefixedCommand(context.getSource().withSuppressedOutput(), "time set 13000");
            case "rain" -> level.getServer().getCommands().performPrefixedCommand(context.getSource().withSuppressedOutput(), "weather rain");
            case "cue" -> p.getInventory().add(new ItemStack(ItemRegistry.POOL_CUE));
            default -> {
                reply(context, "Try one of: " + String.join(", ", TRY));
                return false;
            }
        }
        return true;
    }

    /** Where each player's /girlfriend home is: "dimension|x|y|z|yaw", saved in the world folder. */
    public static final java.util.Map<java.util.UUID, String> HOMES = new java.util.HashMap<>();

    private static java.nio.file.Path homesFile(net.minecraft.server.MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_homes.txt");
    }

    public static void saveHomes(net.minecraft.server.MinecraftServer server) {
        StringBuilder b = new StringBuilder();
        for (var e : HOMES.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        try {
            java.nio.file.Files.writeString(homesFile(server), b.toString());
        } catch (Exception ignored) {
        }
    }

    public static void loadHomes(net.minecraft.server.MinecraftServer server) {
        HOMES.clear(); // this world's homes only
        try {
            for (String line : java.nio.file.Files.readAllLines(homesFile(server))) {
                int eq = line.indexOf('=');
                if (eq > 0) HOMES.putIfAbsent(java.util.UUID.fromString(line.substring(0, eq)), line.substring(eq + 1));
            }
        } catch (Exception ignored) {
        }
    }

    /** /girlfriend city [size]: a whole town around you (best on a flat world), built a slice at a time. */
    private static int city(CommandContext<CommandSourceStack> context, int size) throws CommandSyntaxException {
        ServerPlayer p = context.getSource().getPlayerOrException();
        if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
            reply(context, "Still building the last one. Give it a little longer.");
            return 0;
        }
        int span = size * com.beckytidus.girlfriendmod.city.CityBuilder.P + com.beckytidus.girlfriendmod.city.CityBuilder.ROAD;
        reply(context, "Building a city " + span + " blocks across around you (" + size + " x " + size + " blocks). Downtown goes up in the middle. "
            + "It builds a block at a time, so you can watch (the progress shows above your hotbar).");
        var job = com.beckytidus.girlfriendmod.city.CityBuilder.build(context.getSource().getLevel(), p.blockPosition(), size,
            pct -> p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Building the city... " + pct + "%").withColor(0xFF9FD0), true),
            msg -> {
                int furnished = com.beckytidus.girlfriendmod.city.CityBuilder.furnishPenthouse(context.getSource().getLevel(), p);
                com.beckytidus.girlfriendmod.city.CityBuilder.savePenthouse(context.getSource().getLevel());
                com.beckytidus.girlfriendmod.city.CityBuilder.furnishCasino(context.getSource().getLevel(), p);
                int parked = com.beckytidus.girlfriendmod.city.CityBuilder.parkCars(context.getSource().getLevel());
                com.beckytidus.girlfriendmod.city.Garage.save(context.getSource().getLevel());
                com.beckytidus.girlfriendmod.city.Club.save(context.getSource().getLevel());
                com.beckytidus.girlfriendmod.city.Club.reload();
                com.beckytidus.girlfriendmod.city.CityBuilder.saveLots(context.getSource().getLevel());
                var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                com.beckytidus.girlfriendmod.city.CityLife.save(context.getSource().getLevel(), o.getX(), o.getZ(), com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan,
                    com.beckytidus.girlfriendmod.city.CityBuilder.lastGround, com.beckytidus.girlfriendmod.city.CityBuilder.casinoFloor(),
                    com.beckytidus.girlfriendmod.city.CityBuilder.casinoBar());
                p.sendSystemMessage(GirlfriendText.info(msg + " The café is just south of the park. A Road Planner is in your inventory for more roads."));
                if (com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino != null) p.sendSystemMessage(GirlfriendText.info("The casino (with a bar) is just east of the park. Click ")
                    .append(net.minecraft.network.chat.Component.literal("[Go to the casino]").withStyle(st -> st.withColor(0xFF7EB6).withUnderlined(true)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/girlfriend casino")))));
                p.sendSystemMessage(GirlfriendText.info("Traffic drives the streets near you (the junction posts are traffic lights)" + (parked > 0 ? ", and " + parked
                    + " cars are parked in the lots: get in any of them and they're yours" : "") + ". Press K for the travel menu."));
                if (furnished > 0) p.sendSystemMessage(GirlfriendText.info("The penthouse is the glass suite on top of the tallest tower: pool, hot tub, helipad, and a wall safe in the bedroom. "
                    + "Ride the elevator pad in that tower's lobby, or click ")
                    .append(net.minecraft.network.chat.Component.literal("[Go to the penthouse]").withStyle(st -> st.withColor(0xFF7EB6).withUnderlined(true)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/girlfriend penthouse")))));
                if (!p.getInventory().contains(new ItemStack(ItemRegistry.ROAD_PLANNER))) p.getInventory().add(new ItemStack(ItemRegistry.ROAD_PLANNER));
                GirlFriendEntity g = findMine(p);
                if (g != null && g.level() == p.level() && g.distanceToSqr(p) < 96 * 96)
                    g.say(g.pick("Look at the skyscrapers! Can we go up to the top of the tallest one?", "It's so quiet. Like the whole city is just ours.",
                        "The park has a lake and a gazebo! Take me there tonight?", "Wait until it gets dark. All the windows light up.",
                        "There's a café by the park. Coffee date?"));
            });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[city] {} x {} queued", size, size);
        return 1;
    }

    /** Takes you (and her) to a district, building it first if it isn't there yet. */
    private static int district(CommandContext<CommandSourceStack> context, com.beckytidus.girlfriendmod.city.Districts.Kind k) throws CommandSyntaxException {
        ServerPlayer p = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        BlockPos spot = com.beckytidus.girlfriendmod.city.Districts.load(server, k.id());
        if (spot != null) {
            GirlFriendEntity g = findMine(p);
            p.stopRiding();
            p.teleportTo(server.overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, java.util.Set.of(), com.beckytidus.girlfriendmod.city.Districts.yaw(server, k.id()), 0f, true);
            if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
            reply(context, k.arrive());
            return 1;
        }
        if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
            reply(context, "Still building something. Give it a moment.");
            return 0;
        }
        net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
        if (lvl != server.overworld()) {
            reply(context, "Build " + k.building() + " in the overworld (go back through a portal first).");
            return 0;
        }
        BlockPos origin = com.beckytidus.girlfriendmod.city.Districts.originFor(p, k);
        boolean byCity = com.beckytidus.girlfriendmod.city.CityLife.place(server) != null && com.beckytidus.girlfriendmod.city.CityLife.place(server).span() > 0;
        reply(context, "Building " + k.building() + (byCity ? " beside the city" : " right here (it clears " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(k.w()) + " by " + k.d() + " area in front of you)")
            + ". It goes up a piece at a time (the progress shows above your hotbar).");
        com.beckytidus.girlfriendmod.city.Districts.build(lvl, p, k, origin,
            pct -> p.sendSystemMessage(GirlfriendText.info("Building " + k.building() + "... " + pct + "%"), true),
            () -> {
                if (p.isRemoved() || p.hasDisconnected()) return; // (built while you were away: it'll be there next time)
                BlockPos s2 = com.beckytidus.girlfriendmod.city.Districts.load(server, k.id());
                if (s2 != null) {
                    GirlFriendEntity g = findMine(p);
                    p.stopRiding();
                    p.teleportTo(lvl, s2.getX() + 0.5, s2.getY(), s2.getZ() + 0.5, java.util.Set.of(), com.beckytidus.girlfriendmod.city.Districts.yaw(server, k.id()), 0f, true);
                    if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                }
                p.sendSystemMessage(GirlfriendText.info(k.arrive()));
            });
        return 1;
    }

    private static void reply(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendSuccess(() -> GirlfriendText.info(message), false);
    }

    private static void registerGirlFriendCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("girlfriend")
            .executes(context -> {
                reply(context, "/girlfriend summon | stats | list | name <name> | skin <username|reset> | interact <name> | where | call | home | sethome | city [2-28] | penthouse | casino | airport | travel | car | jet | garage | club | beach | vegas | museum | hills | newyork | bridge | map | job | date | properties | gps <place> | letherdrive | race | horn | fireworks | undo | undoroad | dreamhouse | testworld");
                reply(context, "Keys: G her menu (from anywhere nearby) · H call her · J follow / wait · 1-9 answer a scene · F6 screenshot");
                reply(context, "Sneak + right-click her for the menu, sneak + right-click furniture to turn it. Talk to her in chat!");
                return 1;
            })
            .then(Commands.literal("summon").executes(context -> {
                GirlFriendSummonerItem.summon(context.getSource().getLevel(), context.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("give").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                ServerPlayer target = context.getSource().getPlayerOrException();
                ItemStack stack = new ItemStack(ItemRegistry.GIRLFRIEND_SUMMONER);
                if (!target.getInventory().add(stack)) target.drop(stack, false, Prediction.SERVER_ONLY);
                reply(context, "Gave a Girlfriend Summoner to " + target.getName().getString());
                return 1;
            }))
            .then(Commands.literal("fresh")
                .executes(context -> fresh(context, false))
                .then(Commands.literal("random").executes(context -> fresh(context, true))))
            .then(Commands.literal("testworld").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos o = p.blockPosition().offset(4, 0, 4);
                BlockPos stand = com.beckytidus.girlfriendmod.util.TestWorld.build(context.getSource().getLevel(), p, o);
                p.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
                reply(context, "Test playground built~ Every piece of furniture inside, the hot spring, pool and farm out the south door, and chests by the door.");
                return 1;
            }))
            .then(Commands.literal("where").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                GirlFriendEntity g = findMine(p);
                if (g == null) {
                    reply(context, "I can't find her right now (she may be in a part of the world that isn't loaded). Her Heart Compass always points to her.");
                    return 0;
                }
                String dim = g.level() == p.level() ? "" : " in " + g.level().dimension().toString().replaceAll(".*:|]", "").replace('_', ' ');
                double dx = g.getX() - p.getX(), dz = g.getZ() - p.getZ();
                String dir = g.level() != p.level() ? "" : " " + compass(dx, dz);
                reply(context, g.getDisplayNameForChat() + " is " + (g.level() == p.level() ? (int) Math.sqrt(dx * dx + dz * dz) + " blocks" + dir : "away" + dim)
                    + " (" + g.blockPosition().getX() + ", " + g.blockPosition().getY() + ", " + g.blockPosition().getZ() + ")"
                    + (g.getRoutineStatus().isEmpty() ? "" : ", " + g.getRoutineStatus()) + ". Press H or /girlfriend call to bring her.");
                return 1;
            }))
            .then(Commands.literal("call").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                GirlFriendEntity g = findMine(p);
                if (g == null) {
                    reply(context, "I can't find her right now (she may be in a part of the world that isn't loaded).");
                    return 0;
                }
                if (g.level() != p.level()) {
                    String key = p.level().dimension().toString();
                    String dim = key.substring(key.lastIndexOf(" / ") + 3).replace("]", "").trim();
                    context.getSource().getServer().getCommands().performPrefixedCommand(context.getSource().getServer().createCommandSourceStack().withSuppressedOutput(),
                        String.format(java.util.Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f", dim, g.getUUID(), p.getX(), p.getY(), p.getZ()));
                    return 1;
                }
                com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                return 1;
            }))
            .then(Commands.literal("undo").executes(context -> {
                int n = com.beckytidus.girlfriendmod.item.RoomKitItem.undo(context.getSource().getPlayerOrException());
                return Math.max(0, n);
            }))
            .then(Commands.literal("city").executes(context -> city(context, 8))
                .then(Commands.argument("size", IntegerArgumentType.integer(2, com.beckytidus.girlfriendmod.city.CityBuilder.MAX_SIZE)).executes(context -> city(context, IntegerArgumentType.getInteger(context, "size")))))
            .then(Commands.literal("fireworks").executes(context -> {
                com.beckytidus.girlfriendmod.util.Fireworks.show(context.getSource().getLevel(), context.getSource().getPlayerOrException());
                reply(context, "Look up.");
                return 1;
            }))
            .then(Commands.literal("sethome").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                loadHomes(context.getSource().getServer());
                HOMES.put(p.getUUID(), p.level().dimension().toString() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ() + "|" + p.getYRot());
                saveHomes(context.getSource().getServer());
                reply(context, "Home set here. /girlfriend home brings you both back.");
                return 1;
            }))
            .then(Commands.literal("home").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                loadHomes(context.getSource().getServer());
                String h = HOMES.get(p.getUUID());
                if (h == null) {
                    reply(context, "No home set yet. Stand where you want it and use /girlfriend sethome.");
                    return 0;
                }
                String[] f = h.split("\\|");
                net.minecraft.server.level.ServerLevel target = null;
                for (var lvl : context.getSource().getServer().getAllLevels()) if (lvl.dimension().toString().equals(f[0])) target = lvl;
                if (target == null) target = context.getSource().getServer().overworld();
                GirlFriendEntity g = findMine(p);
                p.teleportTo(target, Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3]), java.util.Set.of(), Float.parseFloat(f[4]), 0f, true);
                if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                reply(context, "Home.");
                return 1;
            }))
            .then(Commands.literal("casino").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                var place = com.beckytidus.girlfriendmod.city.CityLife.place(context.getSource().getServer());
                if (place != null && place.casino() != null) {
                    BlockPos door = place.casino().offset(0, 0, 13);
                    GirlFriendEntity g = findMine(p);
                    p.teleportTo(context.getSource().getServer().overworld(), door.getX() + 0.5, door.getY(), door.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                    if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                    reply(context, "The casino. Slots, blackjack, roulette, pool, arcade games and the bar. Have fun (and stay close to her)~");
                    return 1;
                }
                if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
                    reply(context, "Still building something. Give it a moment.");
                    return 0;
                }
                reply(context, "No casino yet, so I'm building one right here.");
                net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
                BlockPos at = p.blockPosition();
                com.beckytidus.girlfriendmod.city.CityBuilder.buildCasino(lvl, at, () -> {
                    com.beckytidus.girlfriendmod.city.CityBuilder.furnishCasino(lvl, p);
                    com.beckytidus.girlfriendmod.city.CityLife.save(lvl, 0, 0, 0, com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino.getY(),
                        com.beckytidus.girlfriendmod.city.CityBuilder.casinoFloor(), com.beckytidus.girlfriendmod.city.CityBuilder.casinoBar());
                    BlockPos door = com.beckytidus.girlfriendmod.city.CityBuilder.casinoDoor(com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino);
                    p.teleportTo(lvl, door.getX() + 0.5, door.getY(), door.getZ() + 2.5, java.util.Set.of(), 180f, 0f, true);
                    p.sendSystemMessage(GirlfriendText.info("Your casino is open: slots, blackjack, roulette, pool, arcade games and a bar. /girlfriend casino brings you back."));
                });
                return 1;
            }))
            .then(Commands.literal("airport").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos spot = com.beckytidus.girlfriendmod.city.AirportBuilder.load(context.getSource().getServer());
                if (spot != null) {
                    GirlFriendEntity g = findMine(p);
                    p.teleportTo(context.getSource().getServer().overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                    if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                    reply(context, "The airport. Fighters are in the hangars to the west, the tower has an elevator to the top.");
                    return 1;
                }
                if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
                    reply(context, "Still building something. Give it a moment.");
                    return 0;
                }
                net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
                BlockPos origin = com.beckytidus.girlfriendmod.city.AirportBuilder.originFor(p.blockPosition());
                var place = com.beckytidus.girlfriendmod.city.CityLife.place(context.getSource().getServer());
                if (place != null && place.span() > 0 && lvl.dimension().toString().replace(' ', '_').equals(place.dim())) {
                    // next to the city: just past its south edge, so the skyline is behind the runway
                    origin = new BlockPos(place.x0() + place.span() / 2 - com.beckytidus.girlfriendmod.city.AirportBuilder.W / 2, place.ground(), place.z0() + place.span() + 50);
                }
                reply(context, "Building the airport: runway, terminal, tower, hangars and planes. Takes a little while.");
                final BlockPos at = origin;
                com.beckytidus.girlfriendmod.city.AirportBuilder.build(lvl, at,
                    pct -> p.sendSystemMessage(GirlfriendText.info("Building the airport... " + pct + "%"), true),
                    () -> {
                        int jets = com.beckytidus.girlfriendmod.city.AirportBuilder.parkFighters(lvl);
                        BlockPos s2 = com.beckytidus.girlfriendmod.city.AirportBuilder.lastSpawn;
                        p.teleportTo(lvl, s2.getX() + 0.5, s2.getY(), s2.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                        GirlFriendEntity g = findMine(p);
                        if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                        p.sendSystemMessage(GirlfriendText.info("Your airport is done: " + jets + " fighter jets ready in and by the hangars (right-click one to fly, she sits in the back). "
                            + "/girlfriend airport brings you back."));
                    });
                return 1;
            }))
            .then(Commands.literal("everything").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.city.WorldMap.start(context.getSource().getPlayerOrException()));
                return 1;
            }))
            .then(Commands.literal("figure").then(Commands.literal("shape")
                .then(Commands.argument("bust", IntegerArgumentType.integer(0, com.beckytidus.girlfriendmod.content.FigureShapes.BUST.length - 1))
                .then(Commands.argument("rear", IntegerArgumentType.integer(0, com.beckytidus.girlfriendmod.content.FigureShapes.REAR.length - 1)).executes(context -> shapes(context, -1))
                .then(Commands.argument("belly", IntegerArgumentType.integer(0, com.beckytidus.girlfriendmod.content.FigureShapes.BELLY.length - 1))
                    .executes(context -> shapes(context, IntegerArgumentType.getInteger(context, "belly"))))))).then(Commands.literal("set")
                .then(Commands.argument("bust", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 3))
                .then(Commands.argument("rear", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 3))
                .then(Commands.argument("hips", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 3))
                .then(Commands.argument("waist", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 3))
                .then(Commands.argument("thighs", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 3)).executes(context -> {
                    // (from the Valerie editor: its "Copy to game" puts this command on your clipboard)
                    GirlFriendEntity g = findMine(context.getSource().getPlayerOrException());
                    if (g == null) {
                        reply(context, "She needs to be nearby.");
                        return 0;
                    }
                    g.setBustSize(com.mojang.brigadier.arguments.FloatArgumentType.getFloat(context, "bust"));
                    g.setRearSize(com.mojang.brigadier.arguments.FloatArgumentType.getFloat(context, "rear"));
                    g.setHipsSize(com.mojang.brigadier.arguments.FloatArgumentType.getFloat(context, "hips"));
                    g.setWaistSize(com.mojang.brigadier.arguments.FloatArgumentType.getFloat(context, "waist"));
                    g.setThighSize(com.mojang.brigadier.arguments.FloatArgumentType.getFloat(context, "thighs"));
                    com.beckytidus.girlfriendmod.util.LookExport.write(g);
                    reply(context, "Her figure's set.");
                    return 1;
                }))))))))
            .then(Commands.literal("limo").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.ride.Limo.call(context.getSource().getPlayerOrException()));
                return 1;
            }).then(Commands.literal("date").executes(context -> {
                String why = com.beckytidus.girlfriendmod.ride.Limo.date(context.getSource().getPlayerOrException());
                if (why != null) reply(context, why);
                return why == null ? 1 : 0;
            })))
            .then(Commands.literal("privatejet").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.ride.PrivateJet.call(context.getSource().getPlayerOrException()));
                return 1;
            }).then(Commands.literal("go").then(Commands.argument("place", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.ride.PrivateJet.go(context.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "place")));
                return 1;
            }))).then(Commands.literal("date").executes(context -> {
                String why = com.beckytidus.girlfriendmod.ride.PrivateJet.date(context.getSource().getPlayerOrException());
                if (why != null) reply(context, why);
                return why == null ? 1 : 0;
            })))
            .then(Commands.literal("train").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.ride.Trains.pass(context.getSource().getPlayerOrException()));
                return 1;
            }).then(Commands.literal("date").executes(context -> {
                String why = com.beckytidus.girlfriendmod.ride.Trains.date(context.getSource().getPlayerOrException());
                if (why != null) reply(context, why);
                return why == null ? 1 : 0;
            })))
            .then(Commands.literal("rails").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.city.WorldMap.rails(context.getSource().getPlayerOrException()));
                return 1;
            }))
            .then(Commands.literal("mommy").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                GirlFriendEntity g = findMine(p);
                if (g == null) {
                    reply(context, "She needs to be nearby.");
                    return 0;
                }
                reply(context, com.beckytidus.girlfriendmod.interaction.MommyMode.drink(g, p));
                return 1;
            }))
            .then(Commands.literal("fasttravel").executes(context -> {
                com.beckytidus.girlfriendmod.city.FastTravel.open(context.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("phone").then(Commands.argument("n", IntegerArgumentType.integer(0)).executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.city.FastTravel.go(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "n")));
                return 1;
            })))
            .then(Commands.literal("passport").executes(context -> {
                com.beckytidus.girlfriendmod.city.Sightseeing.passport(context.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("tour").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__tour__", "", "", com.beckytidus.girlfriendmod.city.WorldTour.menu(p)));
                return 1;
            }))
            .then(Commands.literal("scores").executes(context -> {
                com.beckytidus.girlfriendmod.city.Sports.summary(context.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("shop").executes(context -> {
                com.beckytidus.girlfriendmod.shop.ShopServer.directory(context.getSource().getPlayerOrException());
                return 1;
            }).then(Commands.literal("open").then(Commands.argument("store", StringArgumentType.word()).suggests((c, sb) -> {
                for (var st : com.beckytidus.girlfriendmod.shop.Shop.STORES) sb.suggest(st.id());
                return sb.buildFuture();
            }).executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                String st = StringArgumentType.getString(context, "store");
                com.beckytidus.girlfriendmod.shop.ShopServer.open(p, st, !com.beckytidus.girlfriendmod.shop.ShopServer.atCounterPublic(p, st));
                return 1;
            }))).then(Commands.literal("buy").then(Commands.argument("store", StringArgumentType.word()).then(Commands.argument("who", StringArgumentType.word())
                .then(Commands.argument("how", StringArgumentType.word()).then(Commands.argument("item", StringArgumentType.greedyString()).executes(context -> {
                    ServerPlayer p = context.getSource().getPlayerOrException();
                    String st = StringArgumentType.getString(context, "store");
                    boolean online = !StringArgumentType.getString(context, "how").equals("here");
                    String r = com.beckytidus.girlfriendmod.shop.ShopServer.buy(p, st, StringArgumentType.getString(context, "item"),
                        StringArgumentType.getString(context, "who").equals("her"), online);
                    p.sendSystemMessage(GirlfriendText.info(r));
                    com.beckytidus.girlfriendmod.shop.ShopServer.open(p, st, online); // (the emerald count on the screen)
                    return 1;
                })))))))
            .then(Commands.literal("travel").executes(context -> {
                Travel.chat(context.getSource().getPlayerOrException());
                return 1;
            }).then(Commands.literal("screen").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__travel__", "", "", Travel.data(p)));
                return 1;
            })))
            .then(Commands.literal("map").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__citymap__", "", "", Travel.mapData(p)));
                return 1;
            }))
            .then(Commands.literal("gpsat").then(Commands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                .then(Commands.argument("z", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                    .then(Commands.argument("label", StringArgumentType.greedyString()).executes(context -> {
                        ServerPlayer p = context.getSource().getPlayerOrException();
                        p.sendSystemMessage(GirlfriendText.info(Travel.gpsAt(p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "x"),
                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "z"), StringArgumentType.getString(context, "label"))), true);
                        return 1;
                    })))))
            .then(Commands.literal("gocity").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                var place = com.beckytidus.girlfriendmod.city.CityLife.place(context.getSource().getServer());
                if (place == null || place.span() <= 0) {
                    reply(context, "No city yet. /girlfriend city builds one around you (best on a flat world).");
                    return 0;
                }
                BlockPos at = Travel.cityStreet(place);
                GirlFriendEntity g = findMine(p);
                p.teleportTo(context.getSource().getServer().overworld(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                reply(context, "Downtown.");
                return 1;
            }))
            .then(Commands.literal("beach").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos spot = com.beckytidus.girlfriendmod.city.Marina.load(context.getSource().getServer());
                if (spot != null) {
                    GirlFriendEntity g = findMine(p);
                    p.stopRiding();
                    p.teleportTo(context.getSource().getServer().overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, java.util.Set.of(), 0f, 0f, true);
                    if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                    reply(context, "The beach. The yacht's at the middle pier, and there are boats by the others.");
                    return 1;
                }
                if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
                    reply(context, "Still building something. Give it a moment.");
                    return 0;
                }
                net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
                BlockPos origin = com.beckytidus.girlfriendmod.city.Marina.originFor(p.blockPosition());
                var place = com.beckytidus.girlfriendmod.city.CityLife.place(context.getSource().getServer());
                if (place != null && place.span() > 0 && lvl.dimension().toString().replace(' ', '_').equals(place.dim()))
                    origin = new BlockPos(place.x0() + place.span() + 40, place.ground(), place.z0() + place.span() / 2 - 20); // just east of the city
                reply(context, "Building the beach and marina: sand, palm trees, piers, boats and a yacht. Takes a moment.");
                com.beckytidus.girlfriendmod.city.Marina.build(lvl, origin,
                    pct -> p.sendSystemMessage(GirlfriendText.info("Building the beach... " + pct + "%"), true),
                    () -> {
                        BlockPos s2 = com.beckytidus.girlfriendmod.city.Marina.lastSpawn;
                        p.teleportTo(lvl, s2.getX() + 0.5, s2.getY(), s2.getZ() + 0.5, java.util.Set.of(), 0f, 0f, true);
                        GirlFriendEntity g = findMine(p);
                        if (g != null) {
                            com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                            g.say(g.pick("The beach!! Race you to the water!", "Is that a YACHT? Is it ours?", "Palm trees and you. Perfect day."));
                        }
                        p.sendSystemMessage(GirlfriendText.info("Your beach is ready: boardwalk, beach bar, piers, boats and a yacht with a hot tub. /girlfriend beach brings you back."));
                    });
                return 1;
            }))
            .then(Commands.literal("club").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos door = com.beckytidus.girlfriendmod.city.Club.load(context.getSource().getServer());
                if (door == null) {
                    if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
                        reply(context, "Still building something. Give it a moment.");
                        return 0;
                    }
                    reply(context, "No nightclub yet, so I'm building one right here (the door opens to the south).");
                    net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
                    com.beckytidus.girlfriendmod.city.Club.buildHere(lvl, p.blockPosition(), () -> {
                        com.beckytidus.girlfriendmod.city.Club.reload();
                        p.sendSystemMessage(GirlfriendText.info("The Night Heart Club is open. Step onto the dance floor and she'll come dance with you."));
                    });
                    return 1;
                }
                GirlFriendEntity g = findMine(p);
                p.stopRiding();
                p.teleportTo(context.getSource().getServer().overworld(), door.getX() + 0.5, door.getY(), door.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                reply(context, "The Night Heart Club. Get on the dance floor~");
                return 1;
            }))
            .then(Commands.literal("garage").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos spot = com.beckytidus.girlfriendmod.city.Garage.load(context.getSource().getServer());
                if (spot == null) {
                    if (com.beckytidus.girlfriendmod.city.BuildQueue.busy()) {
                        reply(context, "Still building something. Give it a moment.");
                        return 0;
                    }
                    reply(context, "No Pink Customs yet, so I'm building one right here (the bay opens to the south).");
                    net.minecraft.server.level.ServerLevel lvl = context.getSource().getLevel();
                    com.beckytidus.girlfriendmod.city.Garage.buildHere(lvl, p.blockPosition(), () ->
                        p.sendSystemMessage(GirlfriendText.info("Pink Customs is open. Drive onto the pink pad and stop to paint your car, add neon underglow or change the horn.")));
                    return 1;
                }
                GirlFriendEntity g = findMine(p);
                p.stopRiding();
                p.teleportTo(context.getSource().getServer().overworld(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                boolean car = com.beckytidus.girlfriendmod.entity.Valet.recall(p, "car", line -> { });
                reply(context, "Pink Customs." + (car ? " Your car's right here: drive it onto the pink pad and stop." : " Bring a car onto the pink pad and stop."));
                return 1;
            }))
            .then(Commands.literal("gps").then(Commands.argument("place", StringArgumentType.word()).executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(Travel.gps(p, StringArgumentType.getString(context, "place"))), true);
                return 1;
            })))
            .then(Commands.literal("letherdrive").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.Chauffeur.start(p)), true);
                return 1;
            }))
            .then(Commands.literal("drift").then(Commands.argument("points", IntegerArgumentType.integer(0)).executes(context -> {
                // a big drift: she cheers (if she's in the car)
                ServerPlayer p = context.getSource().getPlayerOrException();
                int pts = IntegerArgumentType.getInteger(context, "points");
                if (p.getVehicle() != null) for (var e : p.getVehicle().getPassengers())
                    if (e instanceof GirlFriendEntity g && !(e instanceof com.beckytidus.girlfriendmod.entity.FriendEntity))
                        g.say(pts >= 5000 ? g.pick("FIVE THOUSAND?! Marry me. Wait.", "That was the best drift I've ever seen. EVER.") : g.pick("Ooh, " + pts + " points!", "Again! Again!", "Smooth~ I'm impressed."));
                return 1;
            })))
            .then(Commands.literal("properties").executes(context -> {
                com.beckytidus.girlfriendmod.city.Properties.list(context.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("buy").then(Commands.argument("business", StringArgumentType.word())
                .suggests((c, sb) -> {
                    for (var bz : com.beckytidus.girlfriendmod.city.Properties.ALL) sb.suggest(bz.id());
                    return sb.buildFuture();
                })
                .executes(context -> {
                    ServerPlayer p = context.getSource().getPlayerOrException();
                    p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.Properties.buy(p, StringArgumentType.getString(context, "business"))));
                    return 1;
                })))
            .then(Commands.literal("job").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.Courier.start(p)));
                return 1;
            }))
            .then(Commands.literal("date").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.DateNight.start(p)));
                return 1;
            }))
            .then(Commands.literal("wanted").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                int st = com.beckytidus.girlfriendmod.city.Wanted.stars(p);
                p.sendSystemMessage(GirlfriendText.info(st == 0 ? "Not wanted. Squeaky clean." : com.beckytidus.girlfriendmod.city.Wanted.starText(st) + " Wanted. Lose the cops, or get a respray at Pink Customs."));
                return 1;
            }))
            .then(Commands.literal("race").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.Race.start(p)));
                return 1;
            }))
            .then(Commands.literal("horn").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                if (p.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car) car.honk();
                return 1;
            }))
            .then(Commands.literal("customs").then(Commands.argument("what", StringArgumentType.word()).then(Commands.argument("value", StringArgumentType.word()).executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                p.sendSystemMessage(GirlfriendText.info(com.beckytidus.girlfriendmod.city.Customs.apply(p, StringArgumentType.getString(context, "what"), StringArgumentType.getString(context, "value"))), true);
                return 1;
            }))))
            .then(Commands.literal("car").executes(context -> vehicle(context, "car")))
            .then(Commands.literal("jet").executes(context -> vehicle(context, "jet")))
            .then(Commands.literal("penthouse").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                BlockPos ph = com.beckytidus.girlfriendmod.city.CityBuilder.loadPenthouse(context.getSource().getServer());
                if (ph == null) {
                    reply(context, "No penthouse yet. Build a city with /girlfriend city first.");
                    return 0;
                }
                GirlFriendEntity g = findMine(p);
                p.teleportTo(p.level().getServer().overworld(), ph.getX() + 0.5, ph.getY(), ph.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
                if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, p);
                reply(context, "Welcome home. The view's best at sunset.");
                return 1;
            }))
            .then(Commands.literal("undoroad").executes(context -> {
                reply(context, com.beckytidus.girlfriendmod.city.RoadBuilder.undo(context.getSource().getPlayerOrException()));
                return 1;
            }))
            .then(Commands.literal("dreamhouse").executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                com.beckytidus.girlfriendmod.util.DreamHouse.buildAndMoveIn(context.getSource().getLevel(), p);
                reply(context, "Dream house built~ Nine rooms with all " + com.beckytidus.girlfriendmod.util.DreamHouse.lastTotal
                    + " furniture pieces, a glass roof, the pool and hot spring out the back door, and chests by the front door.");
                return 1;
            }))
            .then(Commands.literal("try").then(Commands.argument("thing", StringArgumentType.word())
                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(TRY, b))
                .executes(context -> tryIt(context, StringArgumentType.getString(context, "thing")))))
            .then(Commands.literal("stats").executes(context -> {
                context.getSource().sendSystemMessage(closest(context).getStatsDisplayText());
                return 1;
            }))
            .then(Commands.literal("list").executes(context -> {
                List<GirlFriendEntity> list = owned(context.getSource().getPlayerOrException());
                reply(context, "Girlfriends nearby: " + list.size());
                list.forEach(gf -> context.getSource().sendSystemMessage(gf.getStatsDisplayText()));
                return list.size();
            }))
            .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString()).executes(context -> {
                GirlFriendEntity gf = closest(context);
                gf.setPlayerCustomName(StringArgumentType.getString(context, "name"));
                gf.say("\"" + gf.getDisplayNameForChat() + "\"... I love it!");
                return 1;
            })))
            .then(Commands.literal("texture").then(Commands.argument("variant", IntegerArgumentType.integer(1, 20)).executes(context -> {
                GirlFriendEntity gf = closest(context);
                gf.clearSkinProfile();
                gf.setTextureVariant(String.valueOf(IntegerArgumentType.getInteger(context, "variant")));
                return 1;
            })))
            .then(Commands.literal("skin")
                .then(Commands.literal("reset").executes(context -> {
                    closest(context).clearSkinProfile();
                    reply(context, "Back to her own look.");
                    return 1;
                }))
                .then(Commands.argument("username", StringArgumentType.word()).executes(context -> {
                    SkinService.applyPlayerSkin(context.getSource().getPlayerOrException(), closest(context), StringArgumentType.getString(context, "username"));
                    return 1;
                })))
            .then(Commands.literal("friendlyfire").then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                GirlFriendEntity gf = closest(context);
                gf.setFriendlyFire(BoolArgumentType.getBool(context, "enabled"));
                reply(context, gf.isFriendlyFire() ? "Your hits can now hurt " + gf.getDisplayNameForChat() + " (she'll sulk, never fight back)." : gf.getDisplayNameForChat() + " is now immune to your hits.");
                return 1;
            })))
            .then(Commands.literal("gifts").then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                GirlFriendEntity gf = closest(context);
                gf.setGiftsEnabled(BoolArgumentType.getBool(context, "enabled"));
                reply(context, gf.isGiftsEnabled() ? gf.getDisplayNameForChat() + " may give you gifts." : gf.getDisplayNameForChat() + " won't give you gifts or pick flowers.");
                return 1;
            })))
            .then(Commands.literal("interact").then(Commands.argument("interaction", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    com.beckytidus.girlfriendmod.content.GirlfriendContent.interactions().keySet().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(context -> {
                    GirlFriendEntity gf = closest(context);
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(StringArgumentType.getString(context, "interaction"));
                    if (def == null) {
                        reply(context, "No interaction with that name. Try /girlfriend reload after adding files.");
                        return 0;
                    }
                    String problem = gf.startInteraction(context.getSource().getPlayerOrException(), def, false);
                    if (problem != null) reply(context, problem);
                    return problem == null ? 1 : 0;
                })))
            .then(Commands.literal("house").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                ServerPlayer p = context.getSource().getPlayerOrException();
                net.minecraft.core.BlockPos at = com.beckytidus.girlfriendmod.util.StarterHouse.build(context.getSource().getLevel(), p.blockPosition());
                if (at == null) reply(context, "The house template is missing from the mod.");
                else com.beckytidus.girlfriendmod.util.StarterHouse.moveIn(context.getSource().getServer(), context.getSource().getLevel(), p, at);
                return at == null ? 0 : 1;
            }))
            .then(Commands.literal("reload").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
                com.beckytidus.girlfriendmod.config.GirlfriendConfig.load();
                com.beckytidus.girlfriendmod.content.GirlfriendContent.load();
                com.beckytidus.girlfriendmod.network.GirlfriendActions.syncToAll(context.getSource().getServer());
                reply(context, "Reloaded config/girlfriend-mod.json and " + com.beckytidus.girlfriendmod.content.GirlfriendContent.summary());
                for (String err : com.beckytidus.girlfriendmod.content.GirlfriendContent.lastErrors().stream().limit(5).toList()) {
                    reply(context, "⚠ " + err);
                }
                return 1;
            }))
            .then(Commands.literal("relationship").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("level", IntegerArgumentType.integer(0, 100)).executes(context -> {
                    closest(context).setRelationshipLevel(IntegerArgumentType.getInteger(context, "level"));
                    reply(context, "Relationship set to " + IntegerArgumentType.getInteger(context, "level"));
                    return 1;
                })))
            .then(Commands.literal("mood").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("level", IntegerArgumentType.integer(0, 100)).executes(context -> {
                    closest(context).setMoodLevel(IntegerArgumentType.getInteger(context, "level"));
                    reply(context, "Mood set to " + IntegerArgumentType.getInteger(context, "level"));
                    return 1;
                })))
        );
    }

    /** /girlfriend car and /girlfriend jet: your last one comes to you. */
    private static int vehicle(CommandContext<CommandSourceStack> context, String slot) throws CommandSyntaxException {
        ServerPlayer p = context.getSource().getPlayerOrException();
        boolean ok = com.beckytidus.girlfriendmod.entity.Valet.recall(p, slot, line -> p.sendSystemMessage(GirlfriendText.info(line)));
        if (!ok) reply(context, slot.equals("jet") ? "Fly a jet once (the airport has some, or use a Fighter Jet item) and I'll remember it."
            : "Drive a car once (park one with its keys) and I'll remember it.");
        return ok ? 1 : 0;
    }

    /** Your girlfriend anywhere the game has loaded (closest first, this world before others). */
    public static GirlFriendEntity findMine(ServerPlayer p) {
        GirlFriendEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (net.minecraft.server.level.ServerLevel l : p.level().getServer().getAllLevels()) {
            for (GirlFriendEntity g : l.getEntities(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, e -> e.isAlive() && e.isOwnedBy(p))) {
                double d = l == p.level() ? g.distanceToSqr(p) : 1e12;
                if (d < bestD) {
                    bestD = d;
                    best = g;
                }
            }
        }
        return best;
    }

    /** /girlfriend figure shape bust rear [belly] (from the Valerie editor's "Copy shapes to game"). belly -1: leave it. */
    private static int shapes(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context, int belly) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        GirlFriendEntity g = findMine(context.getSource().getPlayerOrException());
        if (g == null) {
            reply(context, "She needs to be nearby.");
            return 0;
        }
        g.setBustShape(IntegerArgumentType.getInteger(context, "bust"));
        g.setRearShape(IntegerArgumentType.getInteger(context, "rear"));
        if (belly >= 0) g.setBellyShape(belly);
        com.beckytidus.girlfriendmod.util.LookExport.write(g);
        reply(context, "Bust: " + com.beckytidus.girlfriendmod.content.FigureShapes.BUST[g.getBustShape()] + ", rear: " + com.beckytidus.girlfriendmod.content.FigureShapes.REAR[g.getRearShape()]
            + ", belly: " + com.beckytidus.girlfriendmod.content.FigureShapes.BELLY[g.getBellyShape()] + ".");
        return 1;
    }

    private static String compass(double dx, double dz) {
        String[] names = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        double a = Math.toDegrees(Math.atan2(-dx, dz));
        int i = (int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8;
        return names[i];
    }
}
