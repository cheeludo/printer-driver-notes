package com.beckytidus.girlfriendmod.client.blackjack;

import com.beckytidus.girlfriendmod.block.BlackjackTableBlockEntity;
import com.beckytidus.girlfriendmod.network.BlackjackPayload;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The blackjack controls: a panel along the bottom so you can still see the table, the dealer and her.
 * Bet, Hit, Stand, Double, Deal again, buy chips (10 per emerald), cash out, leave. Esc leaves the table too.
 */
@Environment(EnvType.CLIENT)
public class BlackjackScreen extends Screen {
    private static final int GREEN = 0xF0143A26, GOLD = 0xFFEEC85C, TEXT = 0xFFF3F0E8, MUTED = 0xFFB9C9BC, PINK = 0xFFF5A9C8;
    private final BlockPos origin;
    private String shownPhase = "";
    private int left, top, w, h;

    public BlackjackScreen(BlockPos origin) {
        super(Component.literal("Blackjack"));
        this.origin = origin;
    }

    private String[] hand() {
        if (minecraft == null || minecraft.level == null) return new String[0];
        if (minecraft.level.getBlockEntity(origin) instanceof BlackjackTableBlockEntity be && !be.hand.isEmpty()) return be.hand.split("\\|", -1);
        return new String[0];
    }

    private String phase() {
        String[] f = hand();
        return f.length > 0 ? f[0] : "";
    }

    private void send(String action, int amount) {
        ClientPlayNetworking.send(new BlackjackPayload(origin, action, amount));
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
        // small, in the top-right corner: the table, the two of you, the chat and your hotbar stay in view
        w = Math.min(width - 10, 250);
        h = 118;
        left = width - w - 6;
        top = 6;
        shownPhase = phase();
        String[] f = hand();
        int bx = left + w - 104, by = top + 18;
        switch (shownPhase) {
            case "BET" -> {
                int i = 0;
                for (int bet : com.beckytidus.girlfriendmod.interaction.Blackjack.BETS) {
                    int b = bet;
                    addRenderableWidget(Button.builder(Component.literal("Bet " + b), btn -> send("bet", b)).bounds(bx + (i % 2) * 50, by + (i / 2) * 18, 48, 16).build());
                    i++;
                }
            }
            case "PLAY" -> {
                addRenderableWidget(Button.builder(Component.literal("Hit"), b -> send("hit", 0)).bounds(bx, by, 48, 16).build());
                addRenderableWidget(Button.builder(Component.literal("Stand"), b -> send("stand", 0)).bounds(bx + 50, by, 48, 16).build());
                boolean canDouble = f.length > 5 && f[5].split(",").length == 2 && count(ItemRegistry.CASINO_CHIP) >= parse(f[1]);
                Button d = Button.builder(Component.literal("Double"), b -> send("double", 0)).bounds(bx, by + 18, 98, 16).build();
                d.active = canDouble;
                addRenderableWidget(d);
            }
            case "DONE" -> addRenderableWidget(Button.builder(Component.literal("Play again"), b -> send("again", 0)).bounds(bx, by, 98, 16).build());
            default -> {
            }
        }
        addRenderableWidget(Button.builder(Component.literal("+10 chips"), b -> send("buy", 1)).bounds(bx, top + h - 38, 48, 16)
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("1 emerald = 10 chips"))).build());
        addRenderableWidget(Button.builder(Component.literal("Cash out"), b -> send("cashout", 64)).bounds(bx + 50, top + h - 38, 48, 16)
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Every 10 chips back into an emerald"))).build());
        addRenderableWidget(Button.builder(Component.literal("Leave"), b -> onClose()).bounds(bx, top + h - 20, 98, 16).build());
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        String p = phase();
        if (!p.equals(shownPhase)) rebuildWidgets();
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5) > 12 * 12) super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // no blur: keep the table in view
        graphics.fill(left - 1, top - 1, left + w + 1, top + h + 1, GOLD);
        graphics.fill(left, top, left + w, top + h, GREEN);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        String[] f = hand();
        graphics.text(font, "♠ Blackjack", left + 6, top + 5, GOLD, true);
        String bank = count(ItemRegistry.CASINO_CHIP) + " chips · " + count(Items.EMERALD) + " em";
        graphics.text(font, bank, left + w - 6 - font.width(bank), top + 5, TEXT, false);
        if (f.length < 8) {
            graphics.text(font, "Sitting down...", left + 8, top + 26, MUTED, false);
            return;
        }
        int x = left + 6, y = top + 17;
        y = handRow(graphics, "Dealer", f[4], x, y, f[0].equals("DONE") || f[0].equals("DEALER"));
        y = handRow(graphics, "You" + (parse(f[1]) > 0 ? " " + f[1] : ""), f[5], x, y, true);
        if (!f[6].isEmpty()) {
            int herY = y;
            y = handRow(graphics, "Her" + (parse(f[2]) > 0 ? " " + f[2] : ""), f[6], x, y, true);
            if (f[0].equals("DONE")) {
                // her own result, next to her hand: she plays against the dealer too
                String r = com.beckytidus.girlfriendmod.interaction.Blackjack.herResult(List.of(f[6].split(",")), List.of(f[4].split(",")), parse(f[2]));
                int n = f[6].split(",").length;
                graphics.text(font, r, x + 42 + n * 13 + 24, herY + 5, r.startsWith("Wins") ? 0xFF7CF08A : r.startsWith("Push") ? TEXT : 0xFFFF8080, true);
            }
        }
        String status = switch (f[0]) {
            case "BET" -> "Place your bet~";
            case "PLAY" -> "Your move: hit or stand?";
            case "HER" -> "She's playing her hand...";
            case "DEALER" -> "Dealer's turn...";
            default -> f[7].isEmpty() ? "" : f[7];
        };
        graphics.text(font, font.plainSubstrByWidth(status, w - 116), left + 6, top + h - 12, f[0].equals("DONE") ? PINK : MUTED, false);
    }

    /** Label, little cards from the atlas, and the total. Returns the next y. */
    private int handRow(GuiGraphicsExtractor graphics, String label, String cards, int x, int y, boolean showTotal) {
        graphics.text(font, font.plainSubstrByWidth(label, 40), x, y + 5, TEXT, false);
        int cx = x + 42;
        List<String> list = new ArrayList<>();
        if (!cards.isEmpty()) for (String c : cards.split(",")) list.add(c);
        for (String c : list) {
            int[] cell = cell(c);
            graphics.blit(BlackjackRenderer.CARDS, cx, y, cx + 12, y + 18, cell[0] * 32 / 448f, (cell[0] + 1) * 32 / 448f, cell[1] * 48 / 240f, (cell[1] + 1) * 48 / 240f);
            cx += 13;
        }
        if (!list.isEmpty()) {
            int v = com.beckytidus.girlfriendmod.interaction.Blackjack.value(list);
            boolean hidden = cards.contains("?");
            String t = hidden ? v + " + ?" : String.valueOf(v);
            graphics.text(font, t, cx + 3, y + 5, v > 21 ? 0xFFFF7070 : (v == 21 ? GOLD : TEXT), true);
        }
        return y + 21;
    }

    private static int[] cell(String code) {
        if (code.startsWith("?") || code.length() < 2) return new int[]{13, 0};
        String r = code.substring(0, code.length() - 1);
        int col = java.util.Arrays.asList("A,2,3,4,5,6,7,8,9,10,J,Q,K".split(",")).indexOf(r);
        int row = "SHDC".indexOf(code.charAt(code.length() - 1));
        return col < 0 || row < 0 ? new int[]{13, 0} : new int[]{col, row};
    }

    @Override
    public void onClose() {
        send("leave", 0);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
