package com.beckytidus.girlfriendmod.client.casino;

import com.beckytidus.girlfriendmod.block.CasinoBlockEntity;
import com.beckytidus.girlfriendmod.client.extra.ShotCamera;
import com.beckytidus.girlfriendmod.interaction.Casino;
import com.beckytidus.girlfriendmod.network.CasinoPayload;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The roulette table, the real way: the camera looks down on the table from above (the wheel spins up there), and the
 * full felt is laid out below: 0 and 00, every number in its colour, the columns, the dozens, red / black, odd / even
 * and the halves. Drag chips (1, 5, 25, 100) from the tray onto any spots (or pick a chip and click), right-click a spot
 * to take its chips back, then Spin. She puts her own chips down when Vivian spins, and Vivian runs the table.
 */
@Environment(EnvType.CLIENT)
public class RouletteBoardScreen extends Screen {
    private static final int FELT = 0xF0124A2A, EDGE = 0xFFE7B64E, GOLD = 0xFFF2CF6A, TEXT = 0xFFF3EEE4, MUTED = 0xFFA9BFAF, PINK = 0xFFF5A9D8;
    private static final int RED = 0xFFC0303A, BLACK = 0xFF1C1C1E, GREEN = 0xFF1E8A3C;
    private static final int[] DENOMS = {1, 5, 25, 100};
    private static final int[] DENOM_COLORS = {0xFFF2F2F2, 0xFFD23A3A, 0xFF2E9A4E, 0xFF242424};
    private static final Deque<Integer> HISTORY = new ArrayDeque<>();
    private static int historySeq = -1;
    private static int[] lastBets = new int[Casino.SPOTS];

    private final BlockPos pos;
    private final int[] bets = new int[Casino.SPOTS];
    private int selected = 1; // which chip a plain click puts down
    private int dragging = -1; // the denomination being dragged (-1 none)
    private boolean wasSpinning, sentOpen, clearAfterSpin;
    private int boardX, boardY, cell, rowH, outH, trayY, panelBottom;
    private final List<Spot> spots = new ArrayList<>();
    private CameraType camWas;

    private record Spot(int id, int x0, int y0, int x1, int y1, int color, String label) {
        boolean contains(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    public RouletteBoardScreen(BlockPos pos) {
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

    private int onTable() {
        int t = 0;
        for (int b : bets) t += b;
        return t;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        if (!sentOpen) {
            sentOpen = true;
            ClientPlayNetworking.send(new CasinoPayload(pos, "wheel_open", 0, 0));
            camWas = minecraft.options.getCameraType();
        }
        topDown();
        // the felt: as wide as fits (14.5 cells), along the bottom of the screen
        int bw = Math.min(Math.min(width - 24, 400), (int) (width * 0.72f));
        cell = Math.max(13, (int) (bw / 14.5f));
        rowH = Math.min(18, Math.max(14, cell * 4 / 5));
        outH = Math.max(12, rowH * 4 / 5);
        int boardW = (int) (cell * 14.5f);
        int boardH = 3 * rowH + 2 * outH;
        boardX = (width - boardW) / 2;
        // the felt along the top of the screen: the chat and your hotbar stay in view at the bottom, the table in between
        boardY = 28;
        trayY = boardY + boardH + 6;
        spots.clear();
        // 0 and 00 on the left
        spots.add(new Spot(0, boardX, boardY, boardX + cell, boardY + rowH * 3 / 2, GREEN, "0"));
        spots.add(new Spot(Casino.DOUBLE_ZERO, boardX, boardY + rowH * 3 / 2, boardX + cell, boardY + 3 * rowH, GREEN, "00"));
        // the numbers: 3 rows, 12 columns (top row 3, 6, 9 ... 36)
        for (int c = 1; c <= 12; c++)
            for (int r = 0; r < 3; r++) {
                int n = 3 * c - r;
                int x = boardX + c * cell, y = boardY + r * rowH;
                spots.add(new Spot(n, x, y, x + cell, y + rowH, Casino.RED.contains(n) ? RED : BLACK, String.valueOf(n)));
            }
        // the columns (2 to 1) on the right
        for (int r = 0; r < 3; r++) {
            int x = boardX + 13 * cell, y = boardY + r * rowH;
            spots.add(new Spot(49 - r, x, y, x + cell * 3 / 2, y + rowH, FELT | 0xFF000000, "2:1"));
        }
        // the dozens
        String[] dz = {"1st 12", "2nd 12", "3rd 12"};
        for (int i = 0; i < 3; i++) {
            int x = boardX + cell + i * 4 * cell, y = boardY + 3 * rowH;
            spots.add(new Spot(44 + i, x, y, x + 4 * cell, y + outH, FELT | 0xFF000000, dz[i]));
        }
        // the outside bets
        int[] ids = {42, 41, 38, 39, 40, 43};
        String[] names = {"1-18", "EVEN", "RED", "BLACK", "ODD", "19-36"};
        int[] cols = {FELT | 0xFF000000, FELT | 0xFF000000, RED, BLACK, FELT | 0xFF000000, FELT | 0xFF000000};
        for (int i = 0; i < 6; i++) {
            int x = boardX + cell + i * 2 * cell, y = boardY + 3 * rowH + outH;
            spots.add(new Spot(ids[i], x, y, x + 2 * cell, y + outH, cols[i], names[i]));
        }
        // buttons along the very bottom
        int by = trayY + 24, bx = boardX, gap = 4, n = 6, w = (boardW - gap * (n - 1)) / n;
        panelBottom = by + 22;
        boolean busy = spinning();
        Button clear = Button.builder(Component.literal("Clear"), b -> java.util.Arrays.fill(bets, 0)).bounds(bx, by, w, 18).build();
        Button rebet = Button.builder(Component.literal("Rebet"), b -> {
            int need = 0;
            for (int v : lastBets) need += v;
            if (need <= count(ItemRegistry.CASINO_CHIP) + 10 * count(Items.EMERALD)) System.arraycopy(lastBets, 0, bets, 0, bets.length);
        }).bounds(bx + (w + gap), by, w, 18).build();
        Button spin = Button.builder(Component.literal("Spin!"), b -> spin()).bounds(bx + 2 * (w + gap), by, w, 18).build();
        clear.active = rebet.active = !busy;
        spin.active = !busy && onTable() > 0;
        addRenderableWidget(clear);
        addRenderableWidget(rebet);
        addRenderableWidget(spin);
        addRenderableWidget(Button.builder(Component.literal("+10 chips"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "buy", 1, 0)))
            .tooltip(Tooltip.create(Component.literal("1 emerald = 10 chips"))).bounds(bx + 3 * (w + gap), by, w, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Cash out"), b -> ClientPlayNetworking.send(new CasinoPayload(pos, "cashout", 64, 0)))
            .tooltip(Tooltip.create(Component.literal("Every 10 chips back into an emerald"))).bounds(bx + 4 * (w + gap), by, w, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Leave"), b -> onClose()).bounds(bx + 5 * (w + gap), by, w, 18).build());
    }

    /** Like GTA's table view: straight down over the table, a little toward your side. */
    private void topDown() {
        if (minecraft == null || minecraft.player == null) return;
        Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 0.9, 0);
        Vec3 me = minecraft.player.position();
        Vec3 toMe = new Vec3(me.x - c.x, 0, me.z - c.z);
        if (toMe.lengthSqr() < 1e-4) toMe = new Vec3(0, 0, 1);
        toMe = toMe.normalize();
        // high over your side of the table, aimed a little past it, so the table sits in the lower half of the
        // screen, under the felt panel (and the chat stays readable over the floor)
        Vec3 cam = c.add(toMe.scale(1.6)).add(0, 2.6, 0);
        Vec3 aim = c.add(toMe.scale(-0.9));
        Vec3 d = aim.subtract(cam);
        ShotCamera.pos = cam;
        ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        ShotCamera.pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        ShotCamera.active = true;
        minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); // chat and hotbar stay on
    }

    private void spin() {
        int total = onTable();
        if (total <= 0 || spinning()) return;
        System.arraycopy(bets, 0, lastBets, 0, bets.length);
        ClientPlayNetworking.send(new CasinoPayload(pos, "board|" + Casino.betsToString(bets), 0, 0));
        clearAfterSpin = true;
        click(0.9f);
    }

    @Override
    public void onClose() {
        ShotCamera.active = false;
        if (minecraft != null) {
            if (camWas != null) minecraft.options.setCameraType(camWas);
            if (minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle();
        }
        ClientPlayNetworking.send(new CasinoPayload(pos, "wheel_close", 0, 0));
        super.onClose();
    }

    @Override
    public void tick() {
        super.tick();
        boolean s = spinning();
        if (s != wasSpinning) {
            if (s && clearAfterSpin) {
                java.util.Arrays.fill(bets, 0); // the chips went on the table: what's drawn now comes from the spin
                clearAfterSpin = false;
            }
            rebuildWidgets();
        }
        wasSpinning = s;
        CasinoBlockEntity b = be();
        if (b != null && !s && b.seq != historySeq) {
            String[] f = b.parts();
            if (historySeq != -1 && f.length >= 2 && f[0].equals("wheel")) {
                HISTORY.addFirst(parse(f[1]));
                while (HISTORY.size() > 12) HISTORY.removeLast();
            }
            historySeq = b.seq;
        }
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > 10 * 10) onClose();
    }

    // ---------------------------------------------------------------- chips

    private int trayChipAt(double x, double y) {
        for (int i = 0; i < DENOMS.length; i++) {
            int cx = boardX + 10 + i * 26, cy = trayY + 10;
            if (Math.abs(x - cx) <= 10 && Math.abs(y - cy) <= 10) return DENOMS[i];
        }
        return -1;
    }

    private Spot spotAt(double x, double y) {
        for (Spot s : spots) if (s.contains(x, y)) return s;
        return null;
    }

    private boolean place(Spot s, int amount) {
        if (s == null || spinning()) return false;
        if (onTable() + amount > count(ItemRegistry.CASINO_CHIP) + 10 * count(Items.EMERALD)) {
            if (minecraft.player != null) minecraft.player.sendSystemMessage(Component.literal("Not enough chips or emeralds for that"));
            return false;
        }
        bets[s.id()] += amount;
        click(1.5f);
        rebuildWidgets();
        return true;
    }

    private void click(float pitch) {
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.4f, pitch);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int chip = trayChipAt(event.x(), event.y());
        if (chip > 0 && event.button() == 0) {
            selected = chip;
            dragging = chip;
            click(1.8f);
            return true;
        }
        Spot s = spotAt(event.x(), event.y());
        if (s != null) {
            if (event.button() == 1) {
                bets[s.id()] = 0; // right-click: take your chips back
                click(0.7f);
                rebuildWidgets();
            } else place(s, selected);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging > 0) {
            Spot s = spotAt(event.x(), event.y());
            if (s != null) place(s, dragging);
            dragging = -1;
            return true;
        }
        return super.mouseReleased(event);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int x0 = boardX - 6, y0 = boardY - 24, x1 = boardX + (int) (cell * 14.5f) + 6, y1 = panelBottom + 4;
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, EDGE);
        g.fill(x0, y0, x1, y1, FELT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        super.extractRenderState(g, mouseX, mouseY, pt);
        CasinoBlockEntity b = be();
        String[] f = b == null ? new String[0] : b.parts();
        boolean board = f.length >= 9 && f[0].equals("wheel") && f[2].equals("board");
        float t = b == null ? 1e6f : CasinoClient.elapsed(b, pt);
        boolean rolling = t < Casino.WHEEL_TICKS;
        int result = !rolling && f.length >= 2 && f[0].equals("wheel") ? parse(f[1]) : -1;
        // header: title, your chips, what's on the table, the result
        g.text(font, "◉ Roulette", boardX, boardY - 20, GOLD, true);
        String bank = count(ItemRegistry.CASINO_CHIP) + " chips" + (onTable() > 0 ? " · " + onTable() + " on the table" : "") + " · " + count(Items.EMERALD) + " em";
        g.text(font, bank, boardX + (int) (cell * 14.5f) - font.width(bank), boardY - 20, TEXT, false);
        String msg;
        int col = MUTED;
        if (rolling) msg = "No more bets~ the ball is rolling...";
        else if (board) {
            int staked = parse(f[3]), pays = parse(f[4]), herStake = parse(f[7]), herPays = parse(f[8]);
            msg = Casino.label(result) + " " + Casino.color(result) + " · " + (pays > 0 ? "You win " + pays + "!" : "House wins.")
                + (herStake > 0 ? (herPays > 0 ? " · She wins " + herPays + "!" : " · She loses " + herStake) : "");
            col = pays > staked ? PINK : MUTED;
        } else if (result >= 0) msg = Casino.label(result) + " " + Casino.color(result);
        else msg = "Drag chips onto the felt, then Spin~";
        g.text(font, msg, boardX, boardY - 9, col, false);
        // the felt
        for (Spot s : spots) {
            boolean hot = result >= 0 && Casino.boardPays(s.id(), result) > 0;
            boolean hover = s.contains(mouseX, mouseY) && (dragging > 0 || !rolling);
            g.fill(s.x0(), s.y0(), s.x1(), s.y1(), 0xFFE9DFC4); // the white lines
            g.fill(s.x0() + 1, s.y0() + 1, s.x1() - 1, s.y1() - 1, hover ? brighten(s.color()) : s.color());
            if (hot) {
                g.fill(s.x0(), s.y0(), s.x1(), s.y0() + 2, GOLD);
                g.fill(s.x0(), s.y1() - 2, s.x1(), s.y1(), GOLD);
                g.fill(s.x0(), s.y0(), s.x0() + 2, s.y1(), GOLD);
                g.fill(s.x1() - 2, s.y0(), s.x1(), s.y1(), GOLD);
            }
            int lx = (s.x0() + s.x1()) / 2 - font.width(s.label()) / 2, ly = (s.y0() + s.y1()) / 2 - 4;
            g.text(font, s.label(), lx, ly, 0xFFFFFFFF, true);
        }
        // chips on the felt: yours (or the ones that just spun), and hers in pink
        int[] mine = bets;
        int[] hers = new int[Casino.SPOTS];
        if (board && onTable() == 0) {
            mine = Casino.parseBets(f[5]);
            hers = Casino.parseBets(f[6]);
        }
        for (Spot s : spots) {
            int cx = (s.x0() + s.x1()) / 2, cy = (s.y0() + s.y1()) / 2;
            if (mine[s.id()] > 0) chip(g, cx - (hers[s.id()] > 0 ? 4 : 0), cy - 2, mine[s.id()], false);
            if (hers[s.id()] > 0) chip(g, cx + 4, cy + 2, hers[s.id()], true);
        }
        // the chip tray
        g.text(font, "Chips:", boardX - 1, trayY - 8, MUTED, false);
        for (int i = 0; i < DENOMS.length; i++) {
            int cx = boardX + 10 + i * 26, cy = trayY + 10;
            if (DENOMS[i] == selected) g.fill(cx - 12, cy - 12, cx + 12, cy + 12, GOLD);
            disc(g, cx, cy, 10, DENOM_COLORS[i]);
            String v = String.valueOf(DENOMS[i]);
            g.text(font, v, cx - font.width(v) / 2, cy - 4, i == 0 ? 0xFF202020 : 0xFFFFFFFF, false);
        }
        g.text(font, "drag chips onto the felt · right-click removes", boardX + 112, trayY + 6, MUTED, false);
        // the last numbers
        int hx = boardX + (int) (cell * 14.5f), hy = trayY + 3;
        for (int n : HISTORY) {
            String s = Casino.label(n);
            int w = Math.max(14, font.width(s) + 4);
            hx -= w + 2;
            if (hx < boardX + 112 + font.width("drag chips onto the felt · right-click removes") + 6) break;
            g.fill(hx, hy + 10, hx + w, hy + 22, n == 0 || n == Casino.DOUBLE_ZERO ? GREEN : Casino.RED.contains(n) ? RED : BLACK);
            g.text(font, s, hx + w / 2 - font.width(s) / 2, hy + 12, 0xFFFFFFFF, false);
        }
        // the chip you're dragging
        if (dragging > 0) {
            int i = java.util.Arrays.stream(DENOMS).boxed().toList().indexOf(dragging);
            disc(g, mouseX, mouseY, 9, DENOM_COLORS[Math.max(0, i)]);
            String v = String.valueOf(dragging);
            g.text(font, v, mouseX - font.width(v) / 2, mouseY - 4, i == 0 ? 0xFF202020 : 0xFFFFFFFF, false);
        }
    }

    /** A stack of chips with its total on it. */
    private void chip(GuiGraphicsExtractor g, int cx, int cy, int amount, boolean hers) {
        int c = hers ? 0xFFF27EB8 : amount >= 100 ? DENOM_COLORS[3] : amount >= 25 ? DENOM_COLORS[2] : amount >= 5 ? DENOM_COLORS[1] : DENOM_COLORS[0];
        disc(g, cx, cy, 6, c);
        String v = hers ? "♥" + amount : String.valueOf(amount);
        int tc = !hers && c == DENOM_COLORS[0] ? 0xFF202020 : 0xFFFFFFFF;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy - 2);
        g.pose().scale(0.6f, 0.6f);
        g.text(font, v, -font.width(v) / 2, 0, tc, false);
        g.pose().popMatrix();
    }

    /** A round chip: a disc with a darker rim and little white edge marks. */
    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        int rim = darken(color);
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, rim);
            int wi = Math.max(0, (int) Math.sqrt(Math.max(0, (r - 2) * (r - 2) - dy * dy)));
            if (Math.abs(dy) <= r - 2) g.fill(cx - wi, cy + dy, cx + wi + 1, cy + dy + 1, color);
        }
        g.fill(cx - 1, cy - r, cx + 1, cy - r + 2, 0xFFFFFFFF);
        g.fill(cx - 1, cy + r - 1, cx + 1, cy + r + 1, 0xFFFFFFFF);
        g.fill(cx - r, cy - 1, cx - r + 2, cy + 1, 0xFFFFFFFF);
        g.fill(cx + r - 1, cy - 1, cx + r + 1, cy + 1, 0xFFFFFFFF);
    }

    private static int darken(int c) {
        return 0xFF000000 | ((c >> 16 & 0xFF) * 6 / 10) << 16 | ((c >> 8 & 0xFF) * 6 / 10) << 8 | (c & 0xFF) * 6 / 10;
    }

    private static int brighten(int c) {
        return 0xFF000000 | Math.min(255, (c >> 16 & 0xFF) + 40) << 16 | Math.min(255, (c >> 8 & 0xFF) + 40) << 8 | Math.min(255, (c & 0xFF) + 40);
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Tests: drag-and-drop a chip by code, and see what's on the felt. */
    public void testPlace(int spot, int amount) {
        for (Spot s : spots) if (s.id() == spot) place(s, amount);
    }

    public int testOnTable() {
        return onTable();
    }

    public void testSpin() {
        spin();
    }

    /** Tests: the middle of a spot / a tray chip on screen (gui coords). */
    public int[] testSpotCentre(int spot) {
        for (Spot s : spots) if (s.id() == spot) return new int[]{(s.x0() + s.x1()) / 2, (s.y0() + s.y1()) / 2};
        return null;
    }

    public int[] testTrayChip(int denom) {
        for (int i = 0; i < DENOMS.length; i++) if (DENOMS[i] == denom) return new int[]{boardX + 10 + i * 26, trayY + 10};
        return null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
