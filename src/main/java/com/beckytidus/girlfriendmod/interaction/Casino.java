package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.block.CasinoBlockEntity;
import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.Later;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.Set;

/**
 * The casino floor next to blackjack: the slot machine and the roulette table. Bets are casino chips (10 for an
 * emerald, same as blackjack); the result is decided here, shown on the machine for everyone, and paid out when the
 * reels stop / the ball lands. She watches and cheers (or pouts).
 */
public final class Casino {
    private Casino() {
    }

    public static final String SLOT = "§d[Slots] §r", WHEEL = "§6[Roulette] §r";
    public static final int SLOT_TICKS = 46, WHEEL_TICKS = 90;

    // ================================================================ slots

    /** Reel symbols, from common to rare. */
    public static final String[] SYMBOLS = {"cherry", "lemon", "bell", "star", "heart", "diamond", "seven"};
    private static final int[] WEIGHT = {30, 24, 16, 12, 9, 6, 3};
    private static final int[] TRIPLE = {6, 8, 10, 15, 25, 40, 77};

    private static int reel(RandomSource r) {
        int total = 0;
        for (int w : WEIGHT) total += w;
        int x = r.nextInt(total);
        for (int i = 0; i < WEIGHT.length; i++) {
            if ((x -= WEIGHT[i]) < 0) return i;
        }
        return 0;
    }

    /** How many chips a line pays for a bet of 1 (0 = nothing). */
    public static int slotPays(int a, int b, int c) {
        if (a == b && b == c) return TRIPLE[a];
        if (a == b || b == c || a == c) {
            int pair = a == b ? a : c;
            return pair >= 4 ? 3 : 2; // a pair of hearts / diamonds / sevens pays a bit more
        }
        int cherries = (a == 0 ? 1 : 0) + (b == 0 ? 1 : 0) + (c == 0 ? 1 : 0);
        return cherries > 0 ? 1 : 0; // a cherry gets your bet back
    }

    public static void spinSlots(ServerPlayer player, BlockPos pos, int bet) {
        if (!(player.level() instanceof ServerLevel level) || !(level.getBlockEntity(pos) instanceof CasinoBlockEntity be)) return;
        if (be.busyUntil > level.getGameTime()) return;
        bet = Math.max(1, Math.min(25, bet));
        if (!Blackjack.ensureChips(player, bet)) {
            player.sendSystemMessage(Component.literal(SLOT + "Not enough chips or emeralds."));
            return;
        }
        Blackjack.take(player, bet);
        RandomSource r = level.getRandom();
        int a = reel(r), b = reel(r), c = reel(r);
        int pays = slotPays(a, b, c) * bet;
        be.busyUntil = level.getGameTime() + SLOT_TICKS;
        be.show("slots|" + a + "," + b + "," + c + "|" + bet + "|" + pays);
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
        GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 12);
        final int win = pays, staked = bet;
        Later.run(SLOT_TICKS, () -> {
            if (win > 0) Blackjack.give(player, win);
            boolean jackpot = a == b && b == c && a >= 5;
            if (win > staked) {
                level.playSound(null, pos, jackpot ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.2f);
                level.sendParticles(jackpot ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, jackpot ? 40 : 12, 0.4, 0.4, 0.4, 0.2);
            }
            player.sendSystemMessage(Component.literal(SLOT + (win > staked ? (jackpot ? "§6JACKPOT! §r" : "") + "You win " + win + " chips!" : win == staked ? "Bet back~" : "No luck this time.")));
            if (gf != null && gf.isAlive()) {
                if (jackpot) {
                    gf.say(gf.pick("JACKPOT!!! *screams and jumps on you* WE'RE RICH!! 💎💕", "*shakes your arm* SEVENS?! You're my lucky charm, I swear!!"));
                    gf.life().sweet().check(player, "jackpot");
                } else if (win > staked && gf.getRandom().nextInt(2) == 0) gf.say(gf.pick("Ooh, winner winner~ 🎰", "*claps* Do it again!", "See? I blew on it for luck~"));
                else if (win == 0 && gf.getRandom().nextInt(4) == 0) gf.say(gf.pick("Boo, rigged machine. *pats it* Be nice to my boyfriend.", "Next one, next one~"));
            }
        });
    }

    // ================================================================ roulette

    /** The wheel, in order around it: American, with 0 and 00 (00 is stored as 37). */
    public static final int[] WHEEL_ORDER = {0, 28, 9, 26, 30, 11, 7, 20, 32, 17, 5, 22, 34, 15, 3, 24, 36, 13, 1, 37, 27, 10, 25, 29, 12, 8, 19, 31, 18, 6, 21, 33, 16, 4, 23, 35, 14, 2};
    public static final int DOUBLE_ZERO = 37;
    public static final Set<Integer> RED = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    /** Bet kinds: 0 red, 1 black, 2 odd, 3 even, 4 low (1-18), 5 high (19-36), 6 a single number (pick). */
    public static final String[] BETS = {"Red", "Black", "Odd", "Even", "1-18", "19-36", "Number"};

    /** What a bet of 1 returns (stake included) when the ball lands on n; 0 = lost. */
    public static int wheelPays(int kind, int pick, int n) {
        if (kind == 6) return n == pick ? 36 : 0;
        if (n == 0 || n == DOUBLE_ZERO) return 0;
        boolean hit = switch (kind) {
            case 0 -> RED.contains(n);
            case 1 -> !RED.contains(n);
            case 2 -> n % 2 == 1;
            case 3 -> n % 2 == 0;
            case 4 -> n <= 18;
            default -> n >= 19;
        };
        return hit ? 2 : 0;
    }

    public static String color(int n) {
        return n == 0 || n == DOUBLE_ZERO ? "green" : RED.contains(n) ? "red" : "black";
    }

    /** "00" for the double zero, the number otherwise. */
    public static String label(int n) {
        return n == DOUBLE_ZERO ? "00" : String.valueOf(n);
    }

    // ---------------------------------------------------------------- the full board

    /**
     * Spots on the board: 0-36 single numbers, 37 = 00, 38 red, 39 black, 40 odd, 41 even, 42 1-18, 43 19-36,
     * 44-46 the dozens (1st / 2nd / 3rd 12), 47-49 the columns (47 = 1, 4, 7 ... ; 49 = 3, 6, 9 ...).
     */
    public static final int SPOTS = 50;

    public static String spotName(int spot) {
        if (spot <= 37) return label(spot);
        return switch (spot) {
            case 38 -> "Red";
            case 39 -> "Black";
            case 40 -> "Odd";
            case 41 -> "Even";
            case 42 -> "1-18";
            case 43 -> "19-36";
            case 44 -> "1st 12";
            case 45 -> "2nd 12";
            case 46 -> "3rd 12";
            default -> "Column " + (spot - 46);
        };
    }

    /** What 1 chip on {@code spot} returns (stake included) when the ball lands on n (0-37); 0 = lost. */
    public static int boardPays(int spot, int n) {
        if (spot <= 37) return spot == n ? 36 : 0;
        if (n == 0 || n == DOUBLE_ZERO) return 0;
        boolean hit = switch (spot) {
            case 38 -> RED.contains(n);
            case 39 -> !RED.contains(n);
            case 40 -> n % 2 == 1;
            case 41 -> n % 2 == 0;
            case 42 -> n <= 18;
            case 43 -> n >= 19;
            case 44, 45, 46 -> (n - 1) / 12 == spot - 44;
            default -> (n - 1) % 3 == spot - 47;
        };
        return hit ? (spot >= 44 ? 3 : 2) : 0;
    }

    /** "spot:amount,spot:amount" -> amounts per spot (bad parts are skipped). */
    public static int[] parseBets(String spec) {
        int[] bets = new int[SPOTS];
        if (spec == null) return bets;
        for (String part : spec.split(",")) {
            String[] kv = part.split(":");
            if (kv.length != 2) continue;
            try {
                int spot = Integer.parseInt(kv[0].trim()), amt = Integer.parseInt(kv[1].trim());
                if (spot >= 0 && spot < SPOTS && amt > 0) bets[spot] = Math.min(500, bets[spot] + amt);
            } catch (NumberFormatException ignored) {
            }
        }
        return bets;
    }

    public static String betsToString(int[] bets) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < bets.length; i++) if (bets[i] > 0) b.append(b.length() == 0 ? "" : ",").append(i).append(':').append(bets[i]);
        return b.toString();
    }

    /** What a whole board of bets returns when the ball lands on n. */
    public static int boardTotal(int[] bets, int n) {
        int t = 0;
        for (int i = 0; i < bets.length; i++) if (bets[i] > 0) t += bets[i] * boardPays(i, n);
        return t;
    }

    /** Her own little bets (from her own purse, not your chips): a favourite colour, a number that means something, a dozen. */
    private static int[] herBets(RandomSource r) {
        int[] b = new int[SPOTS];
        int[] chips = {1, 5, 5, 10};
        int n = 1 + r.nextInt(3);
        for (int i = 0; i < n; i++) {
            int kind = r.nextInt(4);
            int spot = kind == 0 ? 38 + r.nextInt(6) : kind == 1 ? 44 + r.nextInt(6) : kind == 2 ? 1 + r.nextInt(36) : (r.nextInt(5) == 0 ? 37 : 38);
            b[spot] += chips[r.nextInt(chips.length)];
        }
        return b;
    }

    /** The full board: every spot you put chips on, she puts hers down too, Vivian spins, everyone gets paid. */
    public static void spinBoard(ServerPlayer player, BlockPos pos, String spec) {
        if (!(player.level() instanceof ServerLevel level) || !(level.getBlockEntity(pos) instanceof CasinoBlockEntity be)) return;
        if (be.busyUntil > level.getGameTime()) return;
        int[] bets = parseBets(spec);
        int total = 0;
        for (int b : bets) total += b;
        if (total <= 0) return;
        if (total > 1000) {
            player.sendSystemMessage(Component.literal(WHEEL + "Table limit is 1000 chips a spin."));
            return;
        }
        if (!Blackjack.ensureChips(player, total)) { // short on chips: your emeralds are changed for you
            player.sendSystemMessage(Component.literal(WHEEL + "Not enough chips or emeralds for that."));
            return;
        }
        Blackjack.take(player, total);
        RandomSource r = level.getRandom();
        int n = r.nextInt(38);
        int pays = boardTotal(bets, n);
        GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 12);
        int[] her = gf != null ? herBets(r) : new int[SPOTS];
        int herStake = 0;
        for (int b : her) herStake += b;
        int herPays = boardTotal(her, n);
        be.busyUntil = level.getGameTime() + WHEEL_TICKS;
        be.show("wheel|" + n + "|board|" + total + "|" + pays + "|" + betsToString(bets) + "|" + betsToString(her) + "|" + herStake + "|" + herPays);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.7f, 0.8f);
        player.sendSystemMessage(Component.literal(VIVIAN + "No more bets~"));
        if (gf != null && herStake > 0) {
            StringBuilder hers = new StringBuilder();
            for (int i = 0; i < her.length; i++) if (her[i] > 0) hers.append(hers.length() == 0 ? "" : ", ").append(her[i]).append(" on ").append(spotName(i));
            gf.say(gf.pick("*slides her chips out* " + hers + "~ Don't copy me!", "My turn! " + hers + ". *blows on the wheel*", hers + "... *crosses her fingers*"));
        }
        final int win = pays, staked = total, hWin = herPays, hStake = herStake;
        Later.run(WHEEL_TICKS, () -> {
            if (win > 0) Blackjack.give(player, win);
            String c = color(n);
            String col = c.equals("red") ? "§c" : c.equals("black") ? "§8" : "§a";
            player.sendSystemMessage(Component.literal(VIVIAN + col + label(n) + " " + c + "§r · " + (win > 0 ? "You win " + win + " chips!" : "House wins.")
                + (hStake > 0 ? (hWin > 0 ? " · She wins " + hWin + "!" : " · She loses " + hStake + ".") : "")));
            if (win > staked) level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.3f);
            if (gf != null && gf.isAlive()) {
                if (bets[n <= 37 ? n : 0] > 0 && n <= 37 && win > 0) {
                    gf.say(gf.pick("STRAIGHT UP?! " + label(n) + "!!! *kisses your whole face* 💕", "You called it!! " + label(n) + "!! Are you psychic?!"));
                    gf.life().sweet().check(player, "jackpot");
                } else if (hWin > hStake && win > staked) gf.say(gf.pick("WE BOTH WON!! *high-fives you*", "Team us! Vivian is crying~"));
                else if (hWin > hStake) gf.say(gf.pick("Hehe~ I won and you didn't. *wiggles her chips at you*", "Look at my chips~ Lucky girl!"));
                else if (win > staked) gf.say(gf.pick("Yay~ you won! 🎡", "*does a little twirl* Lucky lucky~"));
                else if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("Aww... one more? Pleeease?", "*pouts at the wheel* Mean wheel."));
                gf.life().sweet().check(player, "casino_night");
            }
        });
    }

    // ---------------------------------------------------------------- Vivian at the wheel

    private static final String VIVIAN = "§2[Croupier Vivian]§r ";
    private static final java.util.Map<BlockPos, java.util.UUID> CROUPIERS = new java.util.HashMap<>();

    /** You sat down at the wheel: Vivian comes to run it, standing across the table from you. */
    public static void openWheel(ServerPlayer player, BlockPos pos) {
        if (!(player.level() instanceof ServerLevel level) || CROUPIERS.containsKey(pos)) return;
        double dx = pos.getX() + 0.5 - player.getX(), dz = pos.getZ() + 0.5 - player.getZ();
        double len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        double ax = pos.getX() + 0.5 + dx / len * 1.4, az = pos.getZ() + 0.5 + dz / len * 1.4;
        float yaw = (float) Math.toDegrees(Math.atan2(dx / len, -dz / len)); // facing you
        String tag = "gf_croupier_" + Long.toHexString(level.getGameTime());
        String cmd = String.format(java.util.Locale.ROOT,
            "summon minecraft:mannequin %.2f %d %.2f {Tags:[\"gf_croupier\",\"%s\"],profile:{texture:\"girlfriend-mod:entity/dealer\",model:\"slim\"},"
                + "immovable:1b,Invulnerable:1b,Rotation:[%.1ff,0f],CustomName:\"Croupier Vivian\",description:\"Roulette\"}",
            ax, pos.getY(), az, tag, yaw);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(), cmd);
        for (net.minecraft.world.entity.Entity e : level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(BlockPos.containing(ax, pos.getY(), az)).inflate(2), e -> e.entityTags().contains(tag))) {
            CROUPIERS.put(pos.immutable(), e.getUUID());
            e.setYRot(yaw);
            e.setYHeadRot(yaw);
        }
        level.sendParticles(ParticleTypes.POOF, ax, pos.getY() + 1, az, 12, 0.3, 0.6, 0.3, 0.02);
        player.sendSystemMessage(Component.literal(VIVIAN + "Welcome back~ Place your bets."));
        watch(level, pos, player.getUUID());
    }

    /** Vivian goes when you leave the table (or wander off). */
    public static void closeWheel(ServerLevel level, BlockPos pos) {
        java.util.UUID id = CROUPIERS.remove(pos);
        if (id == null) return;
        net.minecraft.world.entity.Entity e = level.getEntity(id);
        if (e != null) {
            level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            e.discard();
        }
    }

    private static void watch(ServerLevel level, BlockPos pos, java.util.UUID playerId) {
        Later.run(40, () -> {
            if (!CROUPIERS.containsKey(pos)) return;
            ServerPlayer pl = level.getServer().getPlayerList().getPlayer(playerId);
            if (pl == null || pl.level() != level || pl.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > 8 * 8) closeWheel(level, pos);
            else watch(level, pos, playerId);
        });
    }

    /** Tests: whether Vivian is at this wheel. */
    public static boolean croupierAt(BlockPos pos) {
        return CROUPIERS.containsKey(pos);
    }

    public static void spinWheel(ServerPlayer player, BlockPos pos, int kind, int pick, int bet) {
        if (!(player.level() instanceof ServerLevel level) || !(level.getBlockEntity(pos) instanceof CasinoBlockEntity be)) return;
        if (be.busyUntil > level.getGameTime()) return;
        kind = Math.clamp(kind, 0, 6);
        pick = Math.clamp(pick, 0, 37);
        bet = Math.max(1, Math.min(50, bet));
        if (!Blackjack.ensureChips(player, bet)) {
            player.sendSystemMessage(Component.literal(WHEEL + "Not enough chips or emeralds."));
            return;
        }
        Blackjack.take(player, bet);
        int n = level.getRandom().nextInt(38);
        int pays = wheelPays(kind, pick, n) * bet;
        be.busyUntil = level.getGameTime() + WHEEL_TICKS;
        be.show("wheel|" + n + "|" + kind + "," + pick + "|" + bet + "|" + pays);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.7f, 0.8f);
        GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 12);
        if (gf != null && gf.getRandom().nextInt(2) == 0)
            gf.say(kind == 6 ? gf.pick("Come on " + pick + ", come on " + pick + "~", "*crosses her fingers* " + pick + "!!") : gf.pick("*holds her breath* Spin spin spin~", "Rien ne va plus~ *giggles* I always wanted to say that"));
        final int win = pays, k = kind, p = pick;
        Later.run(WHEEL_TICKS, () -> {
            if (win > 0) Blackjack.give(player, win);
            String c = color(n);
            String col = c.equals("red") ? "§c" : c.equals("black") ? "§8" : "§a";
            player.sendSystemMessage(Component.literal(WHEEL + col + n + " " + c + "§r · " + (win > 0 ? "You win " + win + " chips!" : "House wins.")));
            if (win > 0) level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.3f);
            if (gf != null && gf.isAlive()) {
                if (k == 6 && win > 0) {
                    gf.say(gf.pick("STRAIGHT UP?! " + p + "!!! *kisses your whole face* 💕", "You called it!! " + p + "!! Are you psychic?!"));
                    gf.life().sweet().check(player, "jackpot");
                } else if (win > 0 && gf.getRandom().nextInt(2) == 0) gf.say(gf.pick("Yay~ we won! 🎡", "*does a little twirl* Lucky lucky~"));
                else if (win == 0 && gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("Aww... one more? Pleeease?", "*pouts at the wheel* Mean wheel."));
                gf.life().sweet().check(player, "casino_night");
            }
        });
    }

    public static void action(ServerPlayer player, BlockPos pos, String action, int amount, int pick) {
        switch (action) {
            case "slots" -> spinSlots(player, pos, amount);
            case "wheel" -> spinWheel(player, pos, pick >> 8, pick & 0xFF, amount);
            case "wheel_open" -> openWheel(player, pos);
            case "wheel_close" -> {
                if (player.level() instanceof ServerLevel sl) closeWheel(sl, pos);
            }
            case "buy", "cashout" -> Blackjack.bank(player, action, amount);
            default -> {
                if (action.startsWith("board|")) spinBoard(player, pos, action.substring(6));
            }
        }
    }
}
