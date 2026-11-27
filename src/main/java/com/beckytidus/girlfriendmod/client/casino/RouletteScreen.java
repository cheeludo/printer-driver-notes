package com.beckytidus.girlfriendmod.client.casino;

import com.beckytidus.girlfriendmod.block.CasinoBlockEntity;
import com.beckytidus.girlfriendmod.interaction.Casino;
import com.beckytidus.girlfriendmod.network.CasinoPayload;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The roulette table: choose red / black / odd / even / low / high or one number, choose your chips, spin. The wheel
 * spins on the table itself; this is a small panel in the top-right corner (the wheel and the chat stay in view).
 */
@Environment(EnvType.CLIENT)
public class RouletteScreen extends Screen {
    private static final int W = 236, H = 166, BG = 0xF0102418, EDGE = 0xFFE7B64E, GOLD = 0xFFF2CF6A, TEXT = 0xFFF3EEE4, MUTED = 0xFFA9BFAF, PINK = 0xFFF5A9D8;
    private static final int[] CHIPS = {1, 5, 10, 25};
    private static int kind = 0, pick = 17, amount = 5;
    private static final Deque<Integer> HISTORY = new ArrayDeque<>();
    private static int historySeq = -1;
    private final BlockPos pos;
    private int left, top;
    private boolean wasSpinning;

    public RouletteScreen(BlockPos pos) {
        super(Component.literal("Roulette"));
        this.pos = pos;
    }

    private CasinoBlockEntity be() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof CasinoBlockEntity b ? b : null;
    }

    private boolean spinning() {
        CasinoBlockEntity b = be();
        return b != null && CasinoClient.elapsed(b, 0) < Casino.WHEEL_TICKS;
    }

    private int count(Item item) {
        if (minecraft == null || minecraft.player == null) return 0;
        var inv = minecraft.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    @Override
    protected void init() {
        left = width - W - 6;
        top = 6;
        int y = top + 34;
        // what to bet on
        for (int i = 0; i < Casino.BETS.length; i++) {
            int k = i;
            int bw = 52, col = i % 4, row = i / 4;
            addRenderableWidget(Button.builder(Component.literal((kind == k ? "▸" : "") + Casino.BETS[i]), b -> {
                kind = k;
                rebuildWidgets();
            }).bounds(left + 8 + col * (bw + 4), y + row * 18, bw, 16).build());
        }
        // the number, when betting on one
        if (kind == 6) {
            int nx = left + 8 + 3 * 56, ny = y + 18;
            addRenderableWidget(Button.builder(Component.literal("−"), b -> { pick = Math.floorMod(pick - 1, 37); }).bounds(nx, ny, 16, 16).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> { pick = (pick + 1) % 37; }).bounds(nx + 36, ny, 16, 16).build());
        }
        y += 40;
        for (int i = 0; i < CHIPS.length; i++) {
            int c = CHIPS[i];
            addRenderableWidget(Button.builder(Component.literal((amount == c ? "▸ " : "") + c), b -> {
                amount = c;
                rebuildWidgets();
            }).bounds(left + 8 + i * 36, y, 34, 16).build());
        }
        Button spin = Button.builder(Component.literal("Spin!"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "wheel", amount, kind << 8 | pick)))
            .bounds(left + 158, y, 70, 16).build();
        spin.active = !spinning();
        addRenderableWidget(spin);
        y = top + H - 22;
        addRenderableWidget(Button.builder(Component.literal("+10 chips"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "buy", 1, 0)))
            .tooltip(Tooltip.create(Component.literal("1 emerald = 10 chips"))).bounds(left + 8, y, 70, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Cash out"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "cashout", 64, 0)))
            .tooltip(Tooltip.create(Component.literal("Every 10 chips back into an emerald"))).bounds(left + 82, y, 70, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Leave"), b -> onClose()).bounds(left + 156, y, 72, 16).build());
    }

    @Override
    public void tick() {
        super.tick();
        boolean s = spinning();
        if (s != wasSpinning) rebuildWidgets();
        wasSpinning = s;
        CasinoBlockEntity b = be();
        if (b != null && !s && b.seq != historySeq) {
            String[] f = b.parts();
            if (historySeq != -1 && f.length >= 2 && f[0].equals("wheel")) {
                HISTORY.addFirst(parse(f[1]));
                while (HISTORY.size() > 10) HISTORY.removeLast();
            }
            historySeq = b.seq;
        }
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > 10 * 10) onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        super.extractRenderState(g, mouseX, mouseY, pt);
        g.text(font, "◉ Roulette", left + 8, top + 6, GOLD, true);
        String bank = count(ItemRegistry.CASINO_CHIP) + " chips · " + count(Items.EMERALD) + " em";
        g.text(font, bank, left + W - 8 - font.width(bank), top + 6, TEXT, false);
        String bet = "Bet " + amount + " on " + (kind == 6 ? "number " + pick : Casino.BETS[kind]) + (kind == 6 ? "  (pays 36x)" : "  (pays 2x)");
        g.text(font, bet, left + 8, top + 20, MUTED, false);
        if (kind == 6) {
            int nx = left + 8 + 3 * 56 + 16, ny = top + 34 + 18;
            int col = pick == 0 ? 0xFF1E8A3C : Casino.RED.contains(pick) ? 0xFFC8303C : 0xFF202020;
            g.fill(nx + 1, ny, nx + 19, ny + 16, col);
            String n = String.valueOf(pick);
            g.text(font, n, nx + 10 - font.width(n) / 2, ny + 4, 0xFFFFFFFF, true);
        }
        // the result
        CasinoBlockEntity b = be();
        String[] f = b == null ? new String[0] : b.parts();
        float t = b == null ? 1e6f : CasinoClient.elapsed(b, pt);
        String msg;
        int color = MUTED;
        if (t < Casino.WHEEL_TICKS) msg = "No more bets~ the ball is rolling...";
        else if (f.length >= 5 && f[0].equals("wheel")) {
            int n = parse(f[1]), staked = parse(f[3]), pays = parse(f[4]);
            msg = n + " " + Casino.color(n) + " · " + (pays > 0 ? "You win " + pays + "!" : "House wins.");
            color = pays > staked ? PINK : MUTED;
        } else msg = "Place your bet and spin~";
        g.text(font, msg, left + 8, top + 100, color, false);
        // the last numbers
        int x = left + 8, y = top + 116;
        g.text(font, "Last:", x, y + 3, 0xFF8EA394, false);
        x += font.width("Last: ");
        for (int n : HISTORY) {
            int col = n == 0 ? 0xFF1E8A3C : Casino.RED.contains(n) ? 0xFFC8303C : 0xFF202020;
            g.fill(x, y, x + 16, y + 13, col);
            String s = String.valueOf(n);
            g.text(font, s, x + 8 - font.width(s) / 2, y + 3, 0xFFFFFFFF, false);
            x += 18;
        }
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
