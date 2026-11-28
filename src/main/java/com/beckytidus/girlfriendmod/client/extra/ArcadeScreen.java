package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * The arcade cabinet: Heart Catcher. Move the basket (mouse, A/D or the arrow keys) to catch falling hearts: pink is
 * +1, gold is +3, and a broken heart costs one of your three lives. 30 seconds. When you're done she takes her turn
 * and tries to beat you. A small screen in the top-right corner, so the chat stays visible.
 */
@Environment(EnvType.CLIENT)
public class ArcadeScreen extends Screen {
    private static final int W = 220, H = 196, FIELD_W = 204, FIELD_H = 130, BG = 0xF0140C1E, EDGE = 0xFF7FD8F0, TEXT = 0xFFF3E8F5, PINK = 0xFFFF6FB5, GOLD = 0xFFFFD34D;
    private static final int ROUND = 30 * 20;
    private static int best;
    private final BlockPos pos;
    private final RandomSource rnd = RandomSource.create();
    private int left, top, fx, fy;
    private float basket = FIELD_W / 2f, basketO = basket;
    private int score, lives, time, spawn;
    private boolean playing, over, keyL, keyR;
    private int lastMouseX = -1;

    private static final class Drop {
        float x, y, vy, yo;
        int kind; // 0 pink, 1 gold, 2 broken
    }

    private final List<Drop> drops = new ArrayList<>();

    public ArcadeScreen(BlockPos pos) {
        super(Component.literal("Heart Catcher"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        left = width - W - 6;
        top = 6;
        fx = left + 8;
        fy = top + 22;
        int y = top + H - 22;
        if (!playing) {
            addRenderableWidget(Button.builder(Component.literal(over ? "Play again" : "▶ Start"), b -> start()).bounds(left + 8, y, 100, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Leave"), b -> onClose()).bounds(left + W - 70, y, 62, 16).build());
    }

    private void start() {
        playing = true;
        over = false;
        score = 0;
        lives = 3;
        time = ROUND;
        spawn = 0;
        drops.clear();
        rebuildWidgets();
    }

    private void end() {
        playing = false;
        over = true;
        best = Math.max(best, score);
        rebuildWidgets();
        if (minecraft != null && minecraft.player != null && minecraft.level != null) {
            GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(minecraft.level, minecraft.player, 16);
            if (gf != null) ClientPlayNetworking.send(new GirlfriendActionPayload(gf.getId(), "arcade", String.valueOf(score)));
            minecraft.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 0.8f);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > 8 * 8) onClose();
        if (!playing) return;
        basketO = basket;
        if (keyL) basket -= 7;
        if (keyR) basket += 7;
        basket = Math.clamp(basket, 14, FIELD_W - 14);
        time--;
        int every = Math.max(5, 14 - (ROUND - time) / 60);
        if (++spawn >= every) {
            spawn = 0;
            Drop d = new Drop();
            d.x = 8 + rnd.nextFloat() * (FIELD_W - 16);
            d.y = d.yo = -8;
            d.vy = 2.2f + rnd.nextFloat() * 1.4f + (ROUND - time) / 300f;
            int r = rnd.nextInt(100);
            d.kind = r < 12 ? 1 : r < 30 ? 2 : 0;
            drops.add(d);
        }
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.yo = d.y;
            d.y += d.vy;
            if (d.y >= FIELD_H - 16 && d.y <= FIELD_H - 6 && Math.abs(d.x - basket) < 16) {
                drops.remove(i);
                if (d.kind == 2) {
                    lives--;
                    if (minecraft != null && minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.6f);
                } else {
                    score += d.kind == 1 ? 3 : 1;
                    if (minecraft != null && minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 0.5f, d.kind == 1 ? 2f : 1.4f);
                }
            } else if (d.y > FIELD_H) drops.remove(i);
        }
        if (time <= 0 || lives <= 0) end();
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k == com.mojang.blaze3d.platform.InputConstants.KEY_A || k == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT) keyL = true; // A, left arrow
        else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_D || k == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT) keyR = true; // D, right arrow
        else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE && !playing) start();
        else return super.keyPressed(e);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent e) {
        int k = e.key();
        if (k == com.mojang.blaze3d.platform.InputConstants.KEY_A || k == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT) keyL = false;
        else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_D || k == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT) keyR = false;
        return super.keyReleased(e);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, BG);
        g.fill(fx, fy, fx + FIELD_W, fy + FIELD_H, 0xFF22163A);
        for (int i = 0; i < 18; i++) g.fill(fx + (i * 37) % FIELD_W, fy + (i * 23) % FIELD_H, fx + (i * 37) % FIELD_W + 1, fy + (i * 23) % FIELD_H + 1, 0x80FFFFFF); // stars
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        super.extractRenderState(g, mouseX, mouseY, pt);
        g.text(font, "♥ Heart Catcher", left + 8, top + 7, PINK, true);
        String info = "Best " + best;
        g.text(font, info, left + W - 8 - font.width(info), top + 7, TEXT, false);
        // the mouse moves the basket (when it moves over the field)
        if (playing && mouseX != lastMouseX && mouseX >= fx && mouseX <= fx + FIELD_W) basket = basketO = Math.clamp(mouseX - fx, 14, FIELD_W - 14);
        lastMouseX = mouseX;
        // the field
        for (Drop d : drops) {
            float y = d.yo + (d.y - d.yo) * pt;
            if (y < 0 || y > FIELD_H - 9) continue;
            heart(g, fx + (int) d.x - 5, fy + (int) y, d.kind == 1 ? GOLD : d.kind == 2 ? 0xFF8A8A9A : PINK, d.kind == 2);
        }
        int bx = fx + (int) (basketO + (basket - basketO) * pt);
        int by = fy + FIELD_H - 10;
        g.fill(bx - 14, by, bx + 14, by + 7, 0xFFC08A5A);
        g.fill(bx - 14, by, bx + 14, by + 2, 0xFFE0B080);
        g.fill(bx - 12, by + 7, bx + 12, by + 9, 0xFF8A5A34);
        // score, lives, time
        int y = fy + FIELD_H + 5;
        g.text(font, "Score " + score, fx, y, TEXT, false);
        String hearts = "♥".repeat(Math.max(0, lives)) + "♡".repeat(Math.max(0, 3 - Math.max(0, lives)));
        g.text(font, playing ? hearts : "", fx + 70, y, PINK, false);
        String t = playing ? (time / 20 + 1) + "s" : over ? "Final: " + score : "Catch the hearts!";
        g.text(font, t, fx + FIELD_W - font.width(t), y, over ? GOLD : TEXT, false);
        if (!playing) {
            String hint = over ? "She's taking her turn~" : "Mouse or A/D to move · avoid broken hearts";
            g.text(font, hint, fx + (FIELD_W - font.width(hint)) / 2, fy + FIELD_H / 2 - 4, 0xFFE0D0EA, true);
        }
    }

    /** A little pixel heart, 10 x 9. */
    private static void heart(GuiGraphicsExtractor g, int x, int y, int col, boolean broken) {
        g.fill(x + 1, y, x + 4, y + 2, col);
        g.fill(x + 6, y, x + 9, y + 2, col);
        g.fill(x, y + 1, x + 10, y + 5, col);
        g.fill(x + 1, y + 5, x + 9, y + 6, col);
        g.fill(x + 2, y + 6, x + 8, y + 7, col);
        g.fill(x + 3, y + 7, x + 7, y + 8, col);
        g.fill(x + 4, y + 8, x + 6, y + 9, col);
        if (broken) g.fill(x + 5, y + 1, x + 6, y + 8, 0xFF22163A);
        else g.fill(x + 2, y + 1, x + 3, y + 2, 0x90FFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** For the tests: run a whole game with a perfect basket (catch everything but broken hearts). */
    public int autoplay(int ticks) {
        start();
        for (int i = 0; i < ticks && playing; i++) {
            Drop target = null;
            for (Drop d : drops) if (d.kind != 2 && (target == null || d.y > target.y)) target = d;
            if (target != null) basket = target.x;
            for (Drop d : drops) if (d.kind == 2 && Math.abs(d.x - basket) < 16 && d.y > FIELD_H - 40) basket = d.x > FIELD_W / 2f ? d.x - 40 : d.x + 40;
            tick();
        }
        return score;
    }
}
