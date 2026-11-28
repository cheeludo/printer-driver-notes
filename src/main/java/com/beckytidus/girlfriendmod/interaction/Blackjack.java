package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.block.BlackjackTableBlock;
import com.beckytidus.girlfriendmod.block.BlackjackTableBlockEntity;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Blackjack at the blackjack table. Sitting down calls the dealer (Vivian, a mannequin that's only there while you play)
 * and, if she's nearby, she joins in one of three ways at random: beside you cheering, on your lap, or playing
 * her own hand. Bets are casino chips (10 for an emerald, cashed back the same way). Dealer stands on all 17s,
 * blackjack pays 3 to 2, double down on your first two cards.
 */
public final class Blackjack {
    public static final int[] BETS = {5, 10, 25, 50, 100};
    private static final String[] RANKS = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"};
    private static final String[] SUITS = {"S", "H", "D", "C"};
    private static final String DEALER = "§2[Dealer Vivian]§r ";

    private static final Map<UUID, Game> GAMES = new HashMap<>();

    private static final class Game {
        final ServerLevel level;
        final BlockPos origin;
        final Direction facing;
        final UUID playerId;
        final List<String> deck = new ArrayList<>();
        final List<String> dealer = new ArrayList<>();
        final List<String> you = new ArrayList<>();
        final List<String> her = new ArrayList<>();
        String phase = "BET";
        String role = "solo";
        String msg = "";
        int bet, herBet, timer;
        /** What she's won (or lost) at this table so far. */
        int herWon;
        boolean holeShown;
        UUID dealerId;
        String dealerTag = "";
        GirlFriendEntity gf;
        int handsPlayed;

        Game(ServerLevel level, BlockPos origin, Direction facing, UUID playerId) {
            this.level = level;
            this.origin = origin;
            this.facing = facing;
            this.playerId = playerId;
        }
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Blackjack::tick);
        // a dealer left over from a game that's not running any more (quit mid-hand, crash) goes home
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity.entityTags().contains("gf_dealer") && GAMES.values().stream().noneMatch(g -> entity.entityTags().contains(g.dealerTag)))
                level.getServer().execute(entity::discard);
        });
    }

    // ---------------------------------------------------------------- sitting down / leaving

    /** Right-clicking the table: sit down (or come back to your game there). */
    public static void sit(ServerPlayer player, BlockPos origin, Direction facing) {
        Game g = GAMES.get(player.getUUID());
        if (g != null && g.origin.equals(origin)) {
            sync(g);
            return;
        }
        if (g != null) end(g, false);
        for (Game other : GAMES.values()) {
            if (other.origin.equals(origin)) {
                player.sendSystemMessage(Component.literal(DEALER + "Sorry, sweetie, this table's taken."));
                return;
            }
        }
        g = new Game((ServerLevel) player.level(), origin, facing, player.getUUID());
        GAMES.put(player.getUUID(), g);
        shuffle(g);
        spawnDealer(g);
        GirlFriendEntity gf = com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(g.level, player, 20);
        if (gf != null && gf.isOwnedBy(player) && !gf.isInInteraction() && !gf.isSleeping()) {
            String[] roles = {"beside", "lap", "hand"};
            String role = roles[player.getRandom().nextInt(roles.length)];
            InteractionDef def = GirlfriendContent.interactions().get("blackjack_" + role);
            if (def != null && gf.startInteraction(player, def, true) == null) {
                g.gf = gf;
                g.role = role;
                gf.say(pick(gf, switch (role) {
                    case "lap" -> new String[]{"*plops right onto your lap* Best seat in the house~ Deal us in!", "Mine~ *settles on your lap and wraps an arm around your neck* I'm your lucky charm tonight."};
                    case "hand" -> new String[]{"*slides into the seat next to you and cracks her knuckles* Loser gives the winner a kiss. Deal, Vivian!",
                        "Ooh, I'm playing too! Don't cry when I beat you~"};
                    default -> new String[]{"*sits right next to you and hugs your arm* I'm cheering for you, good boy~ Win me something sparkly!",
                        "*hugs your arm and side-eyes the dealer* She's pretty... eyes on the cards, mister. And on me.",
                        "Casino date!! *bounces in her seat* Okay okay, I'll be your good luck charm~"};
                }));
            }
        }
        player.sendSystemMessage(Component.literal(DEALER + (g.gf != null ? "Evening, you two. Place your bets." : "Evening. Place your bet when you're ready.")));
        g.level.playSound(null, origin, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.2f);
        sync(g);
    }

    public static void tableGone(BlockPos origin) {
        for (Game g : new ArrayList<>(GAMES.values()))
            if (g.origin.equals(origin)) end(g, true);
    }

    /** You leave (or wander off): unfinished bets come back, the dealer goes, she gets up. */
    private static void end(Game g, boolean refund) {
        GAMES.remove(g.playerId);
        ServerPlayer player = g.level.getServer().getPlayerList().getPlayer(g.playerId);
        if (refund && player != null && g.bet > 0 && (g.phase.equals("PLAY") || g.phase.equals("HER") || g.phase.equals("DEALER")))
            give(player, g.bet);
        if (g.dealerId != null) {
            Entity d = g.level.getEntity(g.dealerId);
            if (d != null) d.discard();
        }
        if (g.gf != null && g.gf.isAlive() && g.gf.getSession() != null && player != null) {
            g.gf.getSession().stop(player);
            if (g.handsPlayed > 0)
                g.gf.say(pick(g.gf, new String[]{"That was fun~ Next time we're betting kisses.", "*stretches* Casino night with you is the best~",
                    "Tell Vivian I'll be back to take her money~ *giggles*"}));
        }
        if (g.level.getBlockEntity(g.origin) instanceof BlackjackTableBlockEntity be) be.setHand("");
        if (player != null) player.sendSystemMessage(Component.literal(DEALER + "Thanks for playing. Come back soon."));
    }

    private static void spawnDealer(Game g) {
        BlockPos at = g.origin.relative(g.facing, 2);
        float yaw = g.facing.getOpposite().toYRot();
        String tag = "gf_dealer_" + Long.toHexString(g.level.getGameTime()) + Integer.toHexString(g.origin.hashCode() & 0xFFFF);
        g.dealerTag = tag;
        String cmd = String.format(java.util.Locale.ROOT,
            "summon minecraft:mannequin %.2f %d %.2f {Tags:[\"gf_dealer\",\"%s\"],profile:{texture:\"girlfriend-mod:entity/dealer\",model:\"slim\"},"
                + "immovable:1b,Invulnerable:1b,Rotation:[%.1ff,0f],CustomName:\"Dealer Vivian\",description:\"Blackjack Dealer\"}",
            at.getX() + 0.5, at.getY(), at.getZ() + 0.5, tag, yaw);
        MinecraftServer server = g.level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(g.level).withSuppressedOutput(), cmd);
        for (Entity e : g.level.getEntities((Entity) null, new AABB(at).inflate(2), e -> e.entityTags().contains(tag))) {
            g.dealerId = e.getUUID();
            e.setYRot(yaw);
            e.setYHeadRot(yaw);
        }
        g.level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.02);
    }

    // ---------------------------------------------------------------- actions from the screen

    public static void action(ServerPlayer player, BlockPos origin, String action, int amount) {
        Game g = GAMES.get(player.getUUID());
        if (g == null || !g.origin.equals(origin)) {
            if (action.equals("buy") || action.equals("cashout")) bank(player, action, amount);
            return;
        }
        switch (action) {
            case "bet" -> bet(g, player, amount);
            case "hit" -> {
                if (!g.phase.equals("PLAY")) return;
                g.you.add(draw(g));
                click(g);
                int v = value(g.you);
                if (v > 21) {
                    g.msg = "Bust!";
                    react(g, "bust");
                    afterYou(g);
                } else if (v == 21) afterYou(g);
                sync(g);
            }
            case "stand" -> {
                if (!g.phase.equals("PLAY")) return;
                afterYou(g);
                sync(g);
            }
            case "double" -> {
                if (!g.phase.equals("PLAY") || g.you.size() != 2 || chips(player) < g.bet) return;
                take(player, g.bet);
                g.bet *= 2;
                g.you.add(draw(g));
                click(g);
                if (value(g.you) > 21) {
                    g.msg = "Bust!";
                    react(g, "bust");
                } else react(g, "double");
                afterYou(g);
                sync(g);
            }
            case "again" -> {
                if (!g.phase.equals("DONE")) return;
                g.phase = "BET";
                g.dealer.clear();
                g.you.clear();
                g.her.clear();
                g.msg = "";
                g.bet = 0;
                g.herBet = 0;
                sync(g);
            }
            case "buy", "cashout" -> {
                bank(player, action, amount);
                sync(g);
            }
            case "leave" -> end(g, true);
            default -> {
            }
        }
    }

    /** 10 chips per emerald, both ways. */
    /** Makes sure you have {@code n} chips, changing your emeralds for you if you're short (no extra clicks). */
    public static boolean ensureChips(ServerPlayer player, int n) {
        int have = chips(player);
        if (have >= n) return true;
        int need = (n - have + 9) / 10;
        if (count(player, Items.EMERALD.getDefaultInstance()) < need) return false;
        bank(player, "buy", need);
        return chips(player) >= n;
    }

    public static void bank(ServerPlayer player, String action, int amount) {
        int n = Math.max(1, Math.min(64, amount));
        if (action.equals("buy")) {
            int have = count(player, Items.EMERALD.getDefaultInstance());
            n = Math.min(n, have);
            if (n <= 0) {
                player.sendSystemMessage(Component.literal(DEALER + "Chips are ten for an emerald, friend."));
                return;
            }
            remove(player, Items.EMERALD.getDefaultInstance(), n);
            give(player, n * 10);
            player.sendSystemMessage(Component.literal(DEALER + "Here's " + n * 10 + " chips. Good luck."));
        } else {
            n = Math.min(n, chips(player) / 10);
            if (n <= 0) {
                player.sendSystemMessage(Component.literal(DEALER + "Ten chips makes an emerald."));
                return;
            }
            take(player, n * 10);
            ItemStack em = new ItemStack(Items.EMERALD, n);
            if (!player.getInventory().add(em)) player.drop(em, false, net.minecraft.util.Prediction.SERVER_ONLY);
            player.sendSystemMessage(Component.literal(DEALER + "Cashed out " + n + " emerald" + (n == 1 ? "" : "s") + "."));
        }
    }

    private static void bet(Game g, ServerPlayer player, int amount) {
        if (!g.phase.equals("BET")) return;
        boolean ok = false;
        for (int b : BETS) ok |= b == amount;
        if (!ok) return;
        if (!ensureChips(player, amount)) {
            player.sendSystemMessage(Component.literal(DEALER + "You'll need more chips for that. Ten for an emerald."));
            return;
        }
        take(player, amount);
        g.bet = amount;
        g.herBet = g.role.equals("hand") ? BETS[g.level.getRandom().nextInt(3)] : 0;
        g.msg = "";
        g.holeShown = false;
        g.dealer.clear();
        g.you.clear();
        g.her.clear();
        if (g.deck.size() < 20) {
            shuffle(g);
            player.sendSystemMessage(Component.literal(DEALER + "*shuffles a fresh shoe*"));
        }
        g.you.add(draw(g));
        if (g.herBet > 0) g.her.add(draw(g));
        g.dealer.add(draw(g));
        g.you.add(draw(g));
        if (g.herBet > 0) g.her.add(draw(g));
        g.dealer.add(draw(g));
        g.handsPlayed++;
        click(g);
        g.phase = "PLAY";
        react(g, "deal");
        boolean youBj = value(g.you) == 21, dealerBj = value(g.dealer) == 21;
        if (dealerBj || youBj) {
            // dealer checks for blackjack right away
            if (g.herBet > 0) g.phase = "HER";
            finishRound(g);
        }
        sync(g);
    }

    /** Your turn is over: her hand (if she's playing), then the dealer's. */
    private static void afterYou(Game g) {
        if (g.herBet > 0) {
            g.phase = "HER";
            g.timer = 30;
        } else {
            g.phase = "DEALER";
            g.timer = 20;
            g.holeShown = true;
        }
    }

    private static void tick(MinecraftServer server) {
        if (GAMES.isEmpty()) return;
        for (Iterator<Game> it = new ArrayList<>(GAMES.values()).iterator(); it.hasNext(); ) {
            Game g = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(g.playerId);
            boolean tableThere = g.level.getBlockState(g.origin).getBlock() instanceof BlackjackTableBlock;
            if (player == null || player.level() != g.level || !tableThere || player.distanceToSqr(g.origin.getX() + 0.5, g.origin.getY(), g.origin.getZ() + 0.5) > 10 * 10) {
                end(g, true);
                continue;
            }
            if (g.timer > 0 && --g.timer > 0) continue;
            switch (g.phase) {
                case "HER" -> {
                    // she plays her own hand: hits under 16, a little daring on 16
                    int v = value(g.her);
                    boolean hit = v < 16 || (v == 16 && g.level.getRandom().nextBoolean());
                    if (hit && v < 21) {
                        g.her.add(draw(g));
                        click(g);
                        if (g.gf != null) g.gf.triggerEmote(Emotes.NOD, 10);
                        if (value(g.her) > 21 && g.gf != null) g.gf.say(pick(g.gf, new String[]{"NOOO I busted!! *slumps against you* Comfort me...",
                            "*throws her cards down* Rigged. Vivian, you're rigged.", "Okay that card was mean. Rude card."}));
                        g.timer = 25;
                    } else {
                        if (g.gf != null && g.level.getRandom().nextInt(3) == 0)
                            g.gf.say(pick(g.gf, new String[]{"I'll stand~ *smug little smile*", "Staying! Beat THAT, Vivian.", "Hmm... *taps the table* I'm good~"}));
                        g.phase = "DEALER";
                        g.holeShown = true;
                        g.timer = 25;
                    }
                    sync(g);
                }
                case "DEALER" -> {
                    g.holeShown = true;
                    boolean anyAlive = value(g.you) <= 21 || (g.herBet > 0 && value(g.her) <= 21);
                    if (anyAlive && value(g.dealer) < 17) {
                        g.dealer.add(draw(g));
                        click(g);
                        g.timer = 22;
                        sync(g);
                    } else finishRound(g);
                }
                default -> {
                }
            }
        }
    }

    private static void finishRound(Game g) {
        g.holeShown = true;
        g.phase = "DONE";
        ServerPlayer player = g.level.getServer().getPlayerList().getPlayer(g.playerId);
        int you = value(g.you), dealer = value(g.dealer);
        boolean youBj = you == 21 && g.you.size() == 2, dealerBj = dealer == 21 && g.dealer.size() == 2;
        int pay;
        String result;
        if (you > 21) {
            pay = 0;
            result = "lose";
            g.msg = "Bust. Dealer wins.";
        } else if (youBj && !dealerBj) {
            pay = g.bet + g.bet * 3 / 2;
            result = "blackjack";
            g.msg = "Blackjack! You win " + (pay - g.bet) + ".";
        } else if (dealerBj && !youBj) {
            pay = 0;
            result = "lose";
            g.msg = "Dealer has blackjack.";
        } else if (dealer > 21 || you > dealer) {
            pay = g.bet * 2;
            result = "win";
            g.msg = dealer > 21 ? "Dealer busts! You win " + g.bet + "." : "You win " + g.bet + "!";
        } else if (you == dealer) {
            pay = g.bet;
            result = "push";
            g.msg = "Push. Your bet comes back.";
        } else {
            pay = 0;
            result = "lose";
            g.msg = "Dealer wins.";
        }
        if (player != null && pay > 0) give(player, pay);
        if (player != null) {
            player.sendSystemMessage(Component.literal(DEALER + g.msg));
            if (result.equals("win") || result.equals("blackjack"))
                g.level.playSound(null, g.origin, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        }
        if (g.herBet > 0) {
            int h = value(g.her);
            boolean herBj = h == 21 && g.her.size() == 2;
            boolean herWin = h <= 21 && !(dealerBj && !herBj) && (dealer > 21 || h > dealer || (herBj && !dealerBj));
            boolean herPush = h <= 21 && h == dealer && herBj == dealerBj;
            g.herWon += herWin ? g.herBet : herPush ? 0 : -g.herBet;
            if (player != null) player.sendSystemMessage(Component.literal(DEALER + "Her hand: " + herResult(g.her, g.dealer, g.herBet)));
            if (herWin && player != null) g.level.playSound(null, g.origin, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.5f);
            if (g.gf != null) {
                if (herWin && result.equals("lose")) g.gf.say(pick(g.gf, new String[]{"I won and you lost~ *pinches your cheek* Kiss for the champion please.",
                    "Hehe~ I'm better at this than you. Don't pout! Okay pout, it's cute."}));
                else if (herWin) g.gf.say(pick(g.gf, new String[]{"WE BOTH WON!! *high-fives you way too hard*", "Team us! Vivian is crying~"}));
                else if (!herPush && !result.equals("lose")) g.gf.say(pick(g.gf, new String[]{"You won and I lost... share your chips? *puppy eyes*", "Good boy~ at least one of us can play!"}));
                else react(g, result);
            }
        } else react(g, result);
        if (g.gf != null && player != null) g.gf.life().sweet().check(player, "blackjack");
        sync(g); // so "Play again" shows up right away (it used to wait for the next button press)
    }

    /** Her hand against the dealer's: "Wins 25!", "Blackjack! Wins 37", "Push", "Bust", "Loses". */
    public static String herResult(List<String> her, List<String> dealer, int bet) {
        int h = value(her), d = value(dealer);
        boolean hb = h == 21 && her.size() == 2, db = d == 21 && dealer.size() == 2;
        if (h > 21) return "Bust";
        if (hb && !db) return "Blackjack! Wins " + (bet * 3 / 2);
        if (db && !hb) return "Loses";
        if (d > 21 || h > d) return "Wins " + bet + "!";
        if (h == d) return "Push";
        return "Loses";
    }

    // ---------------------------------------------------------------- her reactions

    private static void react(Game g, String what) {
        GirlFriendEntity gf = g.gf;
        if (gf == null || !gf.isAlive()) return;
        boolean lap = g.role.equals("lap");
        switch (what) {
            case "deal" -> {
                if (g.level.getRandom().nextInt(3) != 0) return;
                gf.say(pick(gf, lap ? new String[]{"*blows on your cards for luck and nuzzles your neck*", "*whispers in your ear* Hit me, baby~ ...I mean the cards. Or me.",
                    "*wiggles on your lap* Come on, come on, good cards~"} : new String[]{"*blows on your cards* For luck~", "Ooh, show me show me!", "*squeezes your arm* I have a good feeling about this one~",
                    "Don't look at me, look at your cards! ...okay, look at me a little."}));
            }
            case "double" -> gf.say(pick(gf, new String[]{"DOUBLE?! *grips your arm* You're so brave...", "Ooh, risky~ I like risky."}));
            case "bust" -> {
                gf.triggerEmote(Emotes.POUT, 30);
                gf.say(pick(gf, lap ? new String[]{"Aww... *hugs your head to her chest* It's okay, baby, Vivian is just mean.", "*pouts and kisses your cheek* Better luck next hand~"}
                    : new String[]{"Nooo! *pouts* That card was rude.", "Aww, baby... *pats your back* We'll get the next one.", "*glares at Vivian* You did that on purpose."}));
            }
            case "blackjack" -> {
                gf.triggerEmote(Emotes.CHEER, 30);
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 60);
                if (g.level instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 1.6, gf.getZ(), 6, 0.4, 0.3, 0.4, 0.02);
                gf.say(pick(gf, new String[]{"BLACKJACK!!! *screams and kisses you all over your face*", "Twenty-one!! My good boy is a genius~ ♥", "*jumps up and down* That's my man! Pay up, Vivian!"}));
            }
            case "win" -> {
                gf.triggerEmote(Emotes.HAPPY, 24);
                gf.say(pick(gf, lap ? new String[]{"*bounces on your lap* We won we won~! *kiss*", "Hehe~ my lucky charm powers work! Kiss for luck again?"}
                    : new String[]{"Yay!! *hugs your arm* Winner winner~", "Good boy~ that's how it's done!", "Ooh, we're rich! Buy me something cute~"}));
            }
            case "push" -> {
                if (g.level.getRandom().nextBoolean()) gf.say(pick(gf, new String[]{"A tie? Boring~ Again!", "Nobody wins... except me, because I'm with you~"}));
            }
            case "lose" -> {
                if (g.level.getRandom().nextInt(3) == 0) return;
                gf.say(pick(gf, lap ? new String[]{"*cups your face* Don't be sad~ you still won me.", "*snuggles closer* It's just chips. I'm the real prize, right?"}
                    : new String[]{"Hmph. Vivian got lucky.", "*leans on your shoulder* Next hand's ours, I can feel it~", "Aww~ it's okay, I still love you even when you're broke."}));
            }
            default -> {
            }
        }
    }

    private static String pick(GirlFriendEntity gf, String[] lines) {
        return lines[gf.getRandom().nextInt(lines.length)];
    }

    // ---------------------------------------------------------------- cards and chips

    private static void shuffle(Game g) {
        g.deck.clear();
        for (int d = 0; d < 2; d++)
            for (String s : SUITS)
                for (String r : RANKS) g.deck.add(r + s);
        Collections.shuffle(g.deck, new java.util.Random(g.level.getRandom().nextLong()));
    }

    private static String draw(Game g) {
        if (g.deck.isEmpty()) shuffle(g);
        return g.deck.remove(g.deck.size() - 1);
    }

    /** Best total of a hand (aces count 11 when that doesn't bust). */
    public static int value(List<String> hand) {
        int total = 0, aces = 0;
        for (String c : hand) {
            if (c.startsWith("?")) continue;
            String r = c.substring(0, c.length() - 1);
            switch (r) {
                case "A" -> {
                    total += 11;
                    aces++;
                }
                case "J", "Q", "K" -> total += 10;
                default -> total += Integer.parseInt(r);
            }
        }
        while (total > 21 && aces-- > 0) total -= 10;
        return total;
    }

    private static void click(Game g) {
        g.level.playSound(null, g.origin, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6f, 1.6f + g.level.getRandom().nextFloat() * 0.3f);
    }

    public static int chips(ServerPlayer p) {
        return count(p, ItemRegistry.CASINO_CHIP.getDefaultInstance());
    }

    private static int count(ServerPlayer p, ItemStack like) {
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(like.getItem())) n += s.getCount();
        }
        return n;
    }

    private static void remove(ServerPlayer p, ItemStack like, int n) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(like.getItem())) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
        inv.setChanged();
    }

    public static void take(ServerPlayer p, int chips) {
        remove(p, ItemRegistry.CASINO_CHIP.getDefaultInstance(), chips);
    }

    public static void give(ServerPlayer p, int chips) {
        while (chips > 0) {
            int k = Math.min(99, chips);
            ItemStack s = new ItemStack(ItemRegistry.CASINO_CHIP, k);
            if (!p.getInventory().add(s)) p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
            chips -= k;
        }
    }

    /** Puts the hand on the table for everyone to see. */
    private static void sync(Game g) {
        List<String> dealerShown = new ArrayList<>(g.dealer);
        if (!g.holeShown && dealerShown.size() > 1) dealerShown.set(1, "??");
        String s = String.join("|", g.phase, String.valueOf(g.bet), String.valueOf(g.herBet), g.role,
            String.join(",", dealerShown), String.join(",", g.you), String.join(",", g.her), g.msg.replace("|", "/"));
        if (g.level.getBlockEntity(g.origin) instanceof BlackjackTableBlockEntity be) be.setHand(s);
    }

    /** For tests: end the current round now; returns what the table shows afterwards. */
    public static String testFinish(ServerPlayer player) {
        Game g = GAMES.get(player.getUUID());
        if (g == null) return "";
        if (g.you.isEmpty()) {
            g.bet = 5;
            g.you.add(draw(g));
            g.you.add(draw(g));
            g.dealer.add(draw(g));
            g.dealer.add(draw(g));
        }
        finishRound(g);
        return g.level.getBlockEntity(g.origin) instanceof BlackjackTableBlockEntity be ? be.hand : "";
    }

    /** For the scene pictures: sit down with her in a given role and deal one hand. */
    public static void testDeal(ServerPlayer player, BlockPos origin, Direction facing, String role) {
        sit(player, origin, facing);
        Game g = GAMES.get(player.getUUID());
        if (g == null) return;
        if (g.gf != null && !g.role.equals(role)) {
            InteractionDef def = GirlfriendContent.interactions().get("blackjack_" + role);
            if (def != null && g.gf.getSession() != null) {
                g.gf.getSession().stop(player);
                if (g.gf.startInteraction(player, def, true) == null) g.role = role;
            }
        }
        give(player, 25);
        bet(g, player, 25);
    }

    public static boolean playing(ServerPlayer player) {
        return GAMES.containsKey(player.getUUID());
    }

    public static void leaveIfPlaying(ServerPlayer player) {
        Game g = GAMES.get(player.getUUID());
        if (g != null) end(g, true);
    }
}
