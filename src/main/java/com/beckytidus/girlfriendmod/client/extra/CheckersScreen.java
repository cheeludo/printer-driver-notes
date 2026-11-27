package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Checkers against her. You're blue (bottom), she's pink (top). Click a piece, then where it goes; jumps capture,
 * and a piece that reaches the far side becomes a king. She trash-talks (cutely).
 */
@Environment(EnvType.CLIENT)
public class CheckersScreen extends Screen {
    private final GirlFriendEntity her;
    /** 0 empty, 1 you, 2 your king, 3 her, 4 her king. */
    private final int[][] b = new int[8][8];
    private int selR = -1, selC = -1, herWait = -1;
    private boolean yourTurn = true, over, mustContinue;
    private String bubble = "Let's play~ You go first, handsome. I'll go easy on you. Maybe.";
    private int bubbleTicks;
    private final Random rng = new Random();

    public CheckersScreen(GirlFriendEntity her) {
        super(Component.literal("Checkers"));
        this.her = her;
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) if ((r + c) % 2 == 1) b[r][c] = r < 3 ? 3 : r > 4 ? 1 : 0;
    }

    public static void open(GirlFriendEntity her) {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new CheckersScreen(her));
    }

    private int cell() {
        return Math.min(22, (height - 70) / 8);
    }

    private int left() {
        return width / 2 - cell() * 4;
    }

    private int top() {
        return 40;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Done"), btn -> onClose()).bounds(width / 2 - 40, height - 24, 80, 20).build());
    }

    private static boolean mine(int p) {
        return p == 1 || p == 2;
    }

    private static boolean hers(int p) {
        return p == 3 || p == 4;
    }

    private record Move(int r0, int c0, int r1, int c1, boolean jump) {
    }

    private List<Move> moves(int r, int c) {
        List<Move> out = new ArrayList<>();
        int p = b[r][c];
        if (p == 0) return out;
        int[] dirs = p == 1 ? new int[]{-1} : p == 3 ? new int[]{1} : new int[]{-1, 1};
        for (int dr : dirs) {
            for (int dc : new int[]{-1, 1}) {
                int r1 = r + dr, c1 = c + dc;
                if (r1 < 0 || r1 > 7 || c1 < 0 || c1 > 7) continue;
                if (b[r1][c1] == 0) out.add(new Move(r, c, r1, c1, false));
                else if (mine(p) != mine(b[r1][c1])) {
                    int r2 = r1 + dr, c2 = c1 + dc;
                    if (r2 >= 0 && r2 <= 7 && c2 >= 0 && c2 <= 7 && b[r2][c2] == 0) out.add(new Move(r, c, r2, c2, true));
                }
            }
        }
        return out;
    }

    private List<Move> allMoves(boolean you) {
        List<Move> out = new ArrayList<>();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) if (you ? mine(b[r][c]) : hers(b[r][c])) out.addAll(moves(r, c));
        return out;
    }

    /** Plays a move; returns whether the same piece can jump again. */
    private boolean apply(Move m) {
        int p = b[m.r0][m.c0];
        b[m.r0][m.c0] = 0;
        if (m.jump) b[(m.r0 + m.r1) / 2][(m.c0 + m.c1) / 2] = 0;
        if (p == 1 && m.r1 == 0) p = 2;
        if (p == 3 && m.r1 == 7) p = 4;
        b[m.r1][m.c1] = p;
        click(m.jump ? 0.7f : 1.3f);
        if (!m.jump) return false;
        for (Move n : moves(m.r1, m.c1)) if (n.jump) return true;
        return false;
    }

    private void click(float pitch) {
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.WOOD_HIT, 0.5f, pitch);
    }

    private void say(String s) {
        bubble = s;
        bubbleTicks = 0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (!yourTurn || over) return false;
        int c = (int) Math.floor((event.x() - left()) / cell()), r = (int) Math.floor((event.y() - top()) / cell());
        if (r < 0 || r > 7 || c < 0 || c > 7) return false;
        if (mine(b[r][c]) && !mustContinue) {
            selR = r;
            selC = c;
            click(1.8f);
            return true;
        }
        if (selR < 0) return false;
        for (Move m : moves(selR, selC)) {
            if (m.r1 != r || m.c1 != c || (mustContinue && !m.jump)) continue;
            boolean again = apply(m);
            if (m.jump) say(pick("Hey!! That was my favorite piece 😤", "Rude!! *pouts*", "Okay okay, you're good... for now~", "Awww, I liked that one!"));
            if (again) {
                selR = r;
                selC = c;
                mustContinue = true;
            } else {
                selR = -1;
                mustContinue = false;
                yourTurn = false;
                herWait = 25;
                check();
            }
            return true;
        }
        return false;
    }

    private String pick(String... s) {
        return s[rng.nextInt(s.length)];
    }

    @Override
    public void tick() {
        super.tick();
        bubbleTicks++;
        if (over || yourTurn || --herWait > 0) return;
        List<Move> all = allMoves(false);
        if (all.isEmpty()) {
            check();
            return;
        }
        // she takes the biggest bite she can, otherwise a move that doesn't hand you a jump
        Move best = null;
        for (Move m : all) if (m.jump) best = m;
        if (best == null) {
            List<Move> safe = new ArrayList<>();
            for (Move m : all) if (!exposed(m)) safe.add(m);
            List<Move> from = safe.isEmpty() ? all : safe;
            best = from.get(rng.nextInt(from.size()));
        }
        boolean again = apply(best);
        if (best.jump) say(pick("Hehe~ got you, baby 😘", "Mine now~ *giggles*", "Oops! Did that hurt? Kiss it better later~", "Sorry not sorry, handsome 💋"));
        else if (rng.nextInt(4) == 0) say(pick("Your move, cutie~", "*taps the board* Hurry up, I'm winning~", "Stop staring at me and play~ 😳", "Hmm hm hmm~ 🎵"));
        if (again) {
            herWait = 15;
            Move next = null;
            for (Move m : moves(best.r1, best.c1)) if (m.jump) next = m;
            if (next != null) {
                apply(next);
                herWait = 0;
            }
        }
        yourTurn = true;
        check();
    }

    /** Would this move leave her piece where you can jump it? */
    private boolean exposed(Move m) {
        int keep = b[m.r1][m.c1], from = b[m.r0][m.c0];
        b[m.r1][m.c1] = from;
        b[m.r0][m.c0] = 0;
        boolean hit = false;
        for (Move y : allMoves(true)) if (y.jump && (y.r0 + y.r1) / 2 == m.r1 && (y.c0 + y.c1) / 2 == m.c1) hit = true;
        b[m.r0][m.c0] = from;
        b[m.r1][m.c1] = keep;
        return hit;
    }

    private void check() {
        boolean youHave = false, sheHas = false;
        for (int[] row : b) for (int p : row) {
            if (mine(p)) youHave = true;
            if (hers(p)) sheHas = true;
        }
        boolean youWin = !sheHas || (!yourTurn && allMoves(false).isEmpty());
        boolean sheWins = !youHave || (yourTurn && allMoves(true).isEmpty());
        if (!youWin && !sheWins) return;
        over = true;
        say(youWin ? "*flips the board* ...I mean. Congrats. You win. Kiss me anyway 😤💕" : "I WON!! *victory dance* Loser gives the winner a kiss~ 💋");
        ClientPlayNetworking.send(new GirlfriendActionPayload(her.getId(), "checkers", youWin ? "you" : "her"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int s = cell(), x0 = left(), y0 = top();
        g.fill(x0 - 4, y0 - 4, x0 + 8 * s + 4, y0 + 8 * s + 4, 0xFF6B4A35);
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            int x = x0 + c * s, y = y0 + r * s;
            g.fill(x, y, x + s, y + s, (r + c) % 2 == 0 ? 0xFFF6E3D3 : 0xFF8A5A44);
            if (r == selR && c == selC) g.fill(x, y, x + s, y + s, 0xFFFFD54A);
            int p = b[r][c];
            if (p == 0) continue;
            int col = mine(p) ? 0xFF2F6FD6 : 0xFFFF7EB6, rim = mine(p) ? 0xFF1A3F80 : 0xFFC2477E;
            int m = s / 6;
            g.fill(x + m, y + m, x + s - m, y + s - m, rim);
            g.fill(x + m + 1, y + m + 1, x + s - m - 1, y + s - m - 1, col);
            if (p == 2 || p == 4) g.centeredText(font, "♛", x + s / 2, y + s / 2 - 4, 0xFFFFE680);
        }
        if (selR >= 0) for (Move m : moves(selR, selC)) if (!mustContinue || m.jump)
            g.fill(x0 + m.c1 * s + s / 3, y0 + m.r1 * s + s / 3, x0 + m.c1 * s + s * 2 / 3, y0 + m.r1 * s + s * 2 / 3, 0x80FFD54A);
        // her bubble
        int bw = Math.min(width - 20, font.width(bubble) + 16);
        g.fill(width / 2 - bw / 2, 8, width / 2 + bw / 2, 28, 0xE0201820);
        g.fill(width / 2 - bw / 2, 27, width / 2 + bw / 2, 28, 0xFFFF7EB6);
        g.centeredText(font, "♥ " + her.getDisplayNameForChat() + ": " + bubble, width / 2, 14, 0xFFFFE6F2);
        g.text(font, over ? "Game over" : yourTurn ? "Your turn (blue)" : "Her turn...", x0, y0 + 8 * s + 8, 0xFFB8A8B8, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
