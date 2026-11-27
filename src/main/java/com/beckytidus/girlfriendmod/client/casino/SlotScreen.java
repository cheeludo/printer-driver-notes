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
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The slot machine: pick a bet, pull, watch the reels stop one by one. A small panel top-right (chat stays visible). */
@Environment(EnvType.CLIENT)
public class SlotScreen extends Screen {
    static final Identifier SYMBOLS = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/gui/slot_symbols.png");
    private static final int W = 204, H = 150, BG = 0xF0201028, EDGE = 0xFFE7B64E, GOLD = 0xFFF2CF6A, TEXT = 0xFFF3E8F5, MUTED = 0xFFB9A9C0, PINK = 0xFFF5A9D8;
    private static final int[] BETS = {1, 5, 10, 25};
    private static int bet = 5;
    private final BlockPos pos;
    private int left, top;

    public SlotScreen(BlockPos pos) {
        super(Component.literal("Slots"));
        this.pos = pos;
    }

    private CasinoBlockEntity be() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof CasinoBlockEntity b ? b : null;
    }

    private int count(Item item) {
        if (minecraft == null || minecraft.player == null) return 0;
        var inv = minecraft.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private boolean spinning() {
        CasinoBlockEntity b = be();
        return b != null && CasinoClient.elapsed(b, 0) < Casino.SLOT_TICKS;
    }

    @Override
    protected void init() {
        left = width - W - 6;
        top = 6;
        int y = top + 74;
        for (int i = 0; i < BETS.length; i++) {
            int b = BETS[i];
            addRenderableWidget(Button.builder(Component.literal((bet == b ? "▸ " : "") + b), btn -> {
                bet = b;
                rebuildWidgets();
            }).bounds(left + 8 + i * 34, y, 32, 16).build());
        }
        Button spin = Button.builder(Component.literal("Spin!"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "slots", bet, 0))).bounds(left + 146, y, 50, 16).build();
        spin.active = !spinning();
        addRenderableWidget(spin);
        y = top + H - 22;
        addRenderableWidget(Button.builder(Component.literal("+10 chips"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "buy", 1, 0)))
            .tooltip(Tooltip.create(Component.literal("1 emerald = 10 chips"))).bounds(left + 8, y, 62, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Cash out"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "cashout", 64, 0)))
            .tooltip(Tooltip.create(Component.literal("Every 10 chips back into an emerald"))).bounds(left + 72, y, 62, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Leave"), b -> onClose()).bounds(left + 136, y, 60, 16).build());
    }

    private boolean wasSpinning;

    @Override
    public void tick() {
        super.tick();
        boolean s = spinning();
        if (s != wasSpinning) rebuildWidgets();
        wasSpinning = s;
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
        g.text(font, "★ Lucky Slots", left + 8, top + 6, GOLD, true);
        String bank = count(ItemRegistry.CASINO_CHIP) + " chips · " + count(Items.EMERALD) + " em";
        g.text(font, bank, left + W - 8 - font.width(bank), top + 6, TEXT, false);
        // the reels
        CasinoBlockEntity b = be();
        String[] f = b == null ? new String[0] : b.parts();
        int[] res = {6, 6, 6};
        int staked = 0, pays = 0;
        if (f.length >= 4 && f[0].equals("slots")) {
            String[] r = f[1].split(",");
            for (int i = 0; i < 3 && i < r.length; i++) res[i] = parse(r[i]);
            staked = parse(f[2]);
            pays = parse(f[3]);
        }
        float t = b == null ? 1e6f : CasinoClient.elapsed(b, pt);
        int rx = left + (W - 3 * 44) / 2, ry = top + 20;
        for (int i = 0; i < 3; i++) {
            int x = rx + i * 44;
            g.fill(x - 1, ry - 1, x + 41, ry + 47, GOLD);
            g.fill(x, ry, x + 40, ry + 46, 0xFFFFF8F0);
            float stop = 18 + i * 12; // they stop one after another
            float scroll = t < stop ? (t * 0.9f + i * 2.3f) : 0;
            drawReel(g, x + 4, ry + 7, res[i], scroll);
        }
        // the pay line
        g.fill(rx - 4, ry + 22, rx + 3 * 44, ry + 23, 0x80F25A8C);
        String msg;
        if (t < Casino.SLOT_TICKS) msg = "Spinning...";
        else if (f.length < 4) msg = "Pick a bet and spin~  3 sevens pays 77x!";
        else if (pays > staked) msg = (res[0] == res[1] && res[1] == res[2] && res[0] >= 5 ? "JACKPOT! " : "Winner! ") + "+" + pays + " chips";
        else if (pays == staked && pays > 0) msg = "A cherry: bet back";
        else msg = "No luck... again?";
        g.text(font, msg, left + (W - font.width(msg)) / 2, top + 96, pays > staked && t >= Casino.SLOT_TICKS ? PINK : MUTED, false);
        g.text(font, "Pair x2 · ♥♦7 pair x3 · Triples x6-x77", left + 8, top + 110, 0xFF8E8098, false);
    }

    /** One reel: the symbol in the middle, with neighbours above and below, scrolled by {@code scroll} symbols. */
    private void drawReel(GuiGraphicsExtractor g, int x, int y, int symbol, float scroll) {
        int n = Casino.SYMBOLS.length;
        float s = symbol - scroll;
        int base = (int) Math.floor(s);
        float frac = s - base;
        for (int k = -1; k <= 1; k++) {
            int sym = Math.floorMod(base + k, n);
            int sy = Math.round(y + (k - frac) * 32 + 0);
            int top = Math.max(sy, y - 6), bottom = Math.min(sy + 32, y + 38);
            if (bottom <= top) continue;
            float v0 = (sym * 16 + (top - sy) / 2f) / (32f * n), v1 = (sym * 16 + (bottom - sy) / 2f) / (32f * n);
            g.blit(SYMBOLS, x, top, x + 32, bottom, 0, 1, v0, v1);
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
