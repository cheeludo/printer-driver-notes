package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.game.FlutterGame;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The Nova Ally: a white handheld with pink trim, two sticks, a d-pad and ABXY, and Flutter Val on its screen (a
 * pixel-art mini Valerie with fairy wings, neon heart pillars, a night city scrolling by). Space, click, or A to
 * flutter; Esc to put it away. Your best score is kept.
 */
@Environment(EnvType.CLIENT)
public class HandheldScreen extends Screen {
    // the mini Valerie, 12 by 14, two frames (wings up, wings down)
    private static final String[] VAL_UP = {
        "...HHHHH....", "..HHHHHHH...", ".HHSSSSSHH..", ".HSSSESSEH..", ".HSSSBSSBH..", ".HHSSSSSHH..", "WWHHPPPPHH..",
        "WwwHPPPPPH..", ".wwHPPPPPPS.", "...HpPPPPp..", "...pPPPPPPp.", "..pPPPPPPPPp", "....S...S...", "....D...D..."};
    private static final String[] VAL_DOWN = {
        "...HHHHH....", "..HHHHHHH...", ".HHSSSSSHH..", ".HSSSESSEH..", ".HSSSBSSBH..", ".HHSSSSSHH..", "..HHPPPPHH..",
        "..wHPPPPPH..", "WwwHPPPPPPS.", "WW.HpPPPPp..", "...pPPPPPPp.", "..pPPPPPPPPp", "....S...S...", "....D...D..."};
    private static final String[] HEART = {".PP.PP.", "PPPPPPP", "PPPPPPP", ".PPPPP.", "..PPP..", "...P..."};

    private static int col(char c) {
        return switch (c) {
            case 'H' -> 0xFF6B4A3A;
            case 'S' -> 0xFFF2D0BE;
            case 'E' -> 0xFF3A2230;
            case 'B' -> 0xFFF59AAE;
            case 'P' -> 0xFFF0569B;
            case 'p' -> 0xFFC23E7C;
            case 'W' -> 0xFFFFFFFF;
            case 'w' -> 0xFFCFE6FF;
            case 'D' -> 0xFF7A2A55;
            default -> 0;
        };
    }

    public final FlutterGame game = new FlutterGame(System.nanoTime());
    private long lastNanos;
    private int px, sx, sy; // pixel size, and the screen's corner
    private int lastScore;
    /** For tests: the last one open, and flutter by itself. */
    public static volatile HandheldScreen last;
    public boolean demo;

    public HandheldScreen() {
        super(Component.literal("Nova Ally"));
    }

    private static Path bestFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("flutter_val_best.txt");
    }

    @Override
    protected void init() {
        px = Math.max(1, Math.min((int) (width * 0.62) / FlutterGame.W, (int) (height * 0.66) / FlutterGame.H));
        sx = (width - FlutterGame.W * px) / 2;
        sy = (height - FlutterGame.H * px) / 2 - px * 4;
        try {
            if (Files.exists(bestFile())) game.best = Integer.parseInt(Files.readString(bestFile()).trim());
        } catch (Exception ignored) {
        }
        last = this;
        lastNanos = System.nanoTime();
    }

    private void saveBest() {
        try {
            Files.createDirectories(bestFile().getParent());
            Files.writeString(bestFile(), String.valueOf(game.best));
        } catch (Exception ignored) {
        }
    }

    private void flap() {
        FlutterGame.State before = game.state;
        game.flap();
        if (minecraft != null && minecraft.player != null && (before != FlutterGame.State.OVER || game.state == FlutterGame.State.PLAYING))
            minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.9f);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == 32 || k == 265 || k == 87 || k == 74) { // space, up, W, J (the A button)
            flap();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        flap();
        return true;
    }

    // ---------------------------------------------------------------- drawing

    private void pix(GuiGraphicsExtractor g, double x, double y, int w, int h, int argb) {
        int x0 = (int) Math.round(x), y0 = (int) Math.round(y);
        int cx0 = Math.max(0, x0), cy0 = Math.max(0, y0), cx1 = Math.min(FlutterGame.W, x0 + w), cy1 = Math.min(FlutterGame.H, y0 + h);
        if (cx1 <= cx0 || cy1 <= cy0) return;
        g.fill(sx + cx0 * px, sy + cy0 * px, sx + cx1 * px, sy + cy1 * px, argb);
    }

    private void sprite(GuiGraphicsExtractor g, String[] rows, double x, double y) {
        for (int r = 0; r < rows.length; r++)
            for (int c = 0; c < rows[r].length(); c++) {
                int argb = col(rows[r].charAt(c));
                if (argb != 0) pix(g, x + c, y + r, 1, 1, argb);
            }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        if (demo) game.autopilot();
        game.step(dt);
        if (game.score > lastScore && minecraft.player != null) minecraft.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.3f, 1.6f + Math.min(0.4f, game.score * 0.02f));
        if (game.state == FlutterGame.State.OVER && lastScore >= 0 && game.time < 0.05) saveBest();
        lastScore = game.score;
        super.extractRenderState(g, mouseX, mouseY, a);
        device(g);
        screen(g);
    }

    /** The handheld itself: white body, grips, the black bezel, sticks, d-pad, ABXY, its name. */
    private void device(GuiGraphicsExtractor g) {
        int w = FlutterGame.W * px, h = FlutterGame.H * px, b = px * 6;
        int x0 = sx - b * 4, x1 = sx + w + b * 4, y0 = sy - b, y1 = sy + h + b * 2;
        // the grips, then the body (rounded off with stepped corners)
        g.fill(x0 - b, y0 + b * 3, x0 + b * 3, y1 + b * 2, 0xFFD9DCE4);
        g.fill(x1 - b * 3, y0 + b * 3, x1 + b, y1 + b * 2, 0xFFD9DCE4);
        g.fill(x0 + b, y0, x1 - b, y1, 0xFFF2F3F7);
        g.fill(x0, y0 + b, x1, y1 - b, 0xFFF2F3F7);
        // a pink line round it
        g.fill(x0 + b, y1 - 2, x1 - b, y1, 0xFFF0569B);
        g.fill(x0 + b, y0, x1 - b, y0 + 2, 0xFFF0569B);
        // the bezel
        g.fill(sx - px * 3, sy - px * 3, sx + w + px * 3, sy + h + px * 3, 0xFF15121A);
        // left stick, d-pad; right ABXY, right stick
        int lx = x0 + b * 2, ly = sy + b;
        circle(g, lx, ly, b, 0xFF2A2730);
        circle(g, lx, ly, b * 2 / 3, 0xFF3D3945);
        int dx = x0 + b * 2, dy = sy + h - b * 2;
        g.fill(dx - b, dy - b / 3, dx + b, dy + b / 3, 0xFF2A2730);
        g.fill(dx - b / 3, dy - b, dx + b / 3, dy + b, 0xFF2A2730);
        int rx = x1 - b * 2, ry = sy + b * 2;
        int[][] abxy = {{0, -1, 0xFFFFD54A}, {1, 0, 0xFFF0569B}, {0, 1, 0xFF7AD8FF}, {-1, 0, 0xFF8FE08A}};
        for (int[] q : abxy) circle(g, rx + q[0] * b, ry + q[1] * b, b / 2, q[2]);
        g.text(font, "A", rx + b - 3, ry - 4, 0xFF3A1030, false);
        circle(g, x1 - b * 2, sy + h - b, b, 0xFF2A2730);
        circle(g, x1 - b * 2, sy + h - b, b * 2 / 3, 0xFF3D3945);
        // its name under the screen
        String name = "NOVA ALLY";
        g.text(font, name, (sx + sx + w) / 2 - font.width(name) / 2, sy + h + px * 5, 0xFFB0B4C0, false);
        g.text(font, "Space / click: flutter   Esc: put it away", (width - font.width("Space / click: flutter   Esc: put it away")) / 2, y1 + b * 2 + 6, 0xFFE0D0E8, true);
    }

    private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int argb) {
        for (int y = -r; y <= r; y++) {
            int half = (int) Math.sqrt(Math.max(0, r * r - y * y));
            g.fill(cx - half, cy + y, cx + half + 1, cy + y + 1, argb);
        }
    }

    /** The game on its screen. */
    private void screen(GuiGraphicsExtractor g) {
        // the night sky, in bands
        int[] sky = {0xFF1A1030, 0xFF221438, 0xFF2C1842, 0xFF3A1D4E, 0xFF4A2358};
        for (int i = 0; i < sky.length; i++) pix(g, 0, i * 21, FlutterGame.W, 22, sky[i]);
        // stars, twinkling
        for (int i = 0; i < 26; i++) {
            int x = (i * 53 + 7) % FlutterGame.W, y = (i * 31 + 5) % 60;
            if (((int) (game.time * 2) + i) % 5 != 0) pix(g, x, y, 1, 1, i % 3 == 0 ? 0xFFFFE6A0 : 0xFFFFFFFF);
        }
        // a big moon
        for (int y = -7; y <= 7; y++) {
            int half = (int) Math.sqrt(49 - y * y);
            pix(g, 128 - half, 18 + y, half * 2 + 1, 1, 0xFFFFF2D0);
        }
        // the city far away (slow), then nearer (faster), neon windows
        skyline(g, game.scroll * 0.2, 70, 0xFF2A1A3E, 0xFF7AD8FF, 23);
        skyline(g, game.scroll * 0.45, 82, 0xFF1E1230, 0xFFF0569B, 37);
        // the pillars
        for (FlutterGame.Pillar p : game.pillars) pillar(g, p);
        // the ground: a pink neon road, scrolling
        pix(g, 0, FlutterGame.GROUND, FlutterGame.W, FlutterGame.H - FlutterGame.GROUND, 0xFF1C1424);
        pix(g, 0, FlutterGame.GROUND, FlutterGame.W, 1, 0xFFF0569B);
        int off = (int) game.scroll % 12;
        for (int x = -off; x < FlutterGame.W; x += 12) pix(g, x, FlutterGame.GROUND + 7, 6, 1, 0xFF7AD8FF);
        // her
        boolean up = game.state == FlutterGame.State.PLAYING ? game.vy < 0 || ((int) (game.time * 8)) % 2 == 0 : ((int) (game.time * 5)) % 2 == 0;
        sprite(g, up ? VAL_UP : VAL_DOWN, FlutterGame.VAL_X, game.y);
        // the words
        switch (game.state) {
            case TITLE -> {
                big(g, "FLUTTER VAL", 22, 0xFFF0569B);
                small(g, "Click or Space to fly", 60, 0xFFFFFFFF);
                if (game.best > 0) small(g, "Best: " + game.best, 72, 0xFFFFE6A0);
            }
            case PLAYING -> big(g, String.valueOf(game.score), 8, 0xFFFFFFFF);
            case OVER -> {
                big(g, "OUCH!", 26, 0xFFF0569B);
                small(g, "Score " + game.score + "   Best " + game.best, 52, 0xFFFFFFFF);
                if (game.time > 0.6) small(g, "Click to try again", 66, 0xFFFFE6A0);
            }
        }
    }

    private void skyline(GuiGraphicsExtractor g, double scroll, int base, int body, int lit, int seed) {
        int off = (int) scroll % 160;
        for (int k = -1; k < 3; k++)
            for (int i = 0; i < 10; i++) {
                int bx = k * 160 + i * 16 - off, bh = 10 + ((i * seed + 11) % 7) * 4, bw = 12 + (i * seed) % 4;
                pix(g, bx, base - bh, bw, bh + 30, body);
                for (int wy = base - bh + 3; wy < base; wy += 4)
                    for (int wx = bx + 2; wx < bx + bw - 2; wx += 3)
                        if (((wx * 7 + wy * 3 + seed) & 7) == 0) pix(g, wx, wy, 1, 1, lit);
            }
    }

    private void pillar(GuiGraphicsExtractor g, FlutterGame.Pillar p) {
        int x = (int) Math.round(p.x), top = (int) p.gapY, bot = (int) (p.gapY + FlutterGame.GAP), w = FlutterGame.PILLAR_W;
        for (int[] span : new int[][]{{0, top}, {bot, FlutterGame.GROUND}}) {
            pix(g, x, span[0], w, span[1] - span[0], 0xFF8A3A9E);
            pix(g, x + 2, span[0], 3, span[1] - span[0], 0xFFC266D6);
            pix(g, x + w - 3, span[0], 2, span[1] - span[0], 0xFF5E2470);
        }
        // the caps by the gap, with a heart
        pix(g, x - 2, top - 5, w + 4, 5, 0xFFF0569B);
        pix(g, x - 2, bot, w + 4, 5, 0xFFF0569B);
        pix(g, x - 2, top - 5, w + 4, 1, 0xFFFF9CC8);
        pix(g, x - 2, bot, w + 4, 1, 0xFFFF9CC8);
        for (int r = 0; r < HEART.length; r++)
            for (int c = 0; c < HEART[r].length(); c++)
                if (HEART[r].charAt(c) == 'P') pix(g, x + 6 + c, top - 14 + r, 1, 1, 0xFFFFE6F2);
    }

    private void big(GuiGraphicsExtractor g, String t, int y, int argb) {
        int scale = Math.max(1, px * 2);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(sx + FlutterGame.W * px / 2f, sy + y * px);
        pose.scale(scale / 1f, scale / 1f);
        g.text(font, t, -font.width(t) / 2, 0, argb, true);
        pose.popMatrix();
    }

    private void small(GuiGraphicsExtractor g, String t, int y, int argb) {
        int scale = Math.max(1, px);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(sx + FlutterGame.W * px / 2f, sy + y * px);
        pose.scale(scale / 1f, scale / 1f);
        g.text(font, t, -font.width(t) / 2, 0, argb, true);
        pose.popMatrix();
    }

    @Override
    public void removed() {
        saveBest();
        if (last == this) last = null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
