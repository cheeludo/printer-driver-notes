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
        if (Blackjack.chips(player) < bet) {
            player.sendSystemMessage(Component.literal(SLOT + "Not enough chips: tap \"+10 chips\" (1 emerald)."));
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

    /** The wheel, in order around it (single zero). */
    public static final int[] WHEEL_ORDER = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    public static final Set<Integer> RED = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    /** Bet kinds: 0 red, 1 black, 2 odd, 3 even, 4 low (1-18), 5 high (19-36), 6 a single number (pick). */
    public static final String[] BETS = {"Red", "Black", "Odd", "Even", "1-18", "19-36", "Number"};

    /** What a bet of 1 returns (stake included) when the ball lands on n; 0 = lost. */
    public static int wheelPays(int kind, int pick, int n) {
        if (kind == 6) return n == pick ? 36 : 0;
        if (n == 0) return 0;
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
        return n == 0 ? "green" : RED.contains(n) ? "red" : "black";
    }

    public static void spinWheel(ServerPlayer player, BlockPos pos, int kind, int pick, int bet) {
        if (!(player.level() instanceof ServerLevel level) || !(level.getBlockEntity(pos) instanceof CasinoBlockEntity be)) return;
        if (be.busyUntil > level.getGameTime()) return;
        kind = Math.clamp(kind, 0, 6);
        pick = Math.clamp(pick, 0, 36);
        bet = Math.max(1, Math.min(50, bet));
        if (Blackjack.chips(player) < bet) {
            player.sendSystemMessage(Component.literal(WHEEL + "Not enough chips: tap \"+10 chips\" (1 emerald)."));
            return;
        }
        Blackjack.take(player, bet);
        int n = level.getRandom().nextInt(37);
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
            case "buy", "cashout" -> Blackjack.bank(player, action, amount);
            default -> {
            }
        }
    }
}
