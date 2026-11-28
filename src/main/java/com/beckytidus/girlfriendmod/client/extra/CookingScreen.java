package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.interaction.Cooking;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import java.util.Random;

/**
 * Cooking together: pick a recipe, then three quick steps.
 * Chop: click (or Space) when the knife is over the green. Stir: press the arrow keys she shows you.
 * Heat: hold Space (or the mouse) to keep the flame in the green band. Each step done well = a star.
 */
@Environment(EnvType.CLIENT)
public class CookingScreen extends Screen {
    private final BlockPos stove;
    private final int gf;
    private Cooking.Recipe recipe;
    /** 0 picking, 1 chop, 2 stir, 3 heat, 4 done. */
    private int stage;
    private int ticks, stars;
    private final Random rng = new Random();
    // chop
    private int chops, chopHits;
    private float knife, knifeDir = 1, zoneA, zoneB;
    private int flashTicks;
    private boolean flashGood;
    // stir
    private final int[] arrows = new int[6];
    private int arrowAt, arrowHits, arrowTimer;
    // heat
    private float heat = 0.2f, target = 0.6f, inBand;
    private boolean heating;
    private String result = "";

    private static final String[] ARROW = {"←", "↑", "→", "↓"};
    /** How close the flame has to stay, and how long each stir arrow waits (both made easier). */
    private static final float BAND = 0.13f;
    private static final int ARROW_TIME = 34;
    private static final int[] ARROW_KEYS = {com.mojang.blaze3d.platform.InputConstants.KEY_LEFT, com.mojang.blaze3d.platform.InputConstants.KEY_UP, com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT, com.mojang.blaze3d.platform.InputConstants.KEY_DOWN};

    public CookingScreen(BlockPos stove, int gf) {
        super(Component.literal("Cooking together"));
        this.stove = stove;
        this.gf = gf;
    }

    public static void open(BlockPos stove, int gf) {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new CookingScreen(stove, gf));
        ClientPlayNetworking.send(new GirlfriendActionPayload(gf, "cook_start", String.valueOf(stove.asLong())));
    }

    @Override
    protected void init() {
        clearWidgets();
        if (stage != 0 || minecraft.player == null) return;
        int bw = 200, x = width / 2 - bw / 2, y = 54;
        for (Cooking.Recipe r : Cooking.RECIPES) {
            boolean ok = r.canMake(minecraft.player.getInventory());
            Button b = Button.builder(Component.literal(r.name()), btn -> pick(r)).bounds(x, y, bw, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Needs: " + r.needs()))).build();
            b.active = ok;
            addRenderableWidget(b);
            y += 23;
        }
    }

    private void pick(Cooking.Recipe r) {
        recipe = r;
        stage = 1;
        ticks = 0;
        newChopZone();
        clearWidgets();
        click(1.2f);
    }

    private void newChopZone() {
        float w = 0.24f; // a wide green zone (was 0.16: too hard)
        zoneA = 0.1f + rng.nextFloat() * (0.8f - w);
        zoneB = zoneA + w;
    }

    private void click(float pitch) {
        if (minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, pitch);
    }

    @Override
    public void tick() {
        super.tick();
        ticks++;
        if (flashTicks > 0) flashTicks--;
        switch (stage) {
            case 1 -> {
                knife += knifeDir * (0.026f + chops * 0.004f);
                if (knife > 1) {
                    knife = 1;
                    knifeDir = -1;
                } else if (knife < 0) {
                    knife = 0;
                    knifeDir = 1;
                }
            }
            case 2 -> {
                if (--arrowTimer <= 0) { // too slow: that one's a miss
                    flash(false);
                    nextArrow();
                }
            }
            case 3 -> {
                heat += heating ? 0.02f : -0.014f;
                heat = Math.max(0, Math.min(1, heat));
                target += (float) Math.sin(ticks / 13.0) * 0.006f;
                target = Math.max(0.3f, Math.min(0.8f, target));
                if (Math.abs(heat - target) < BAND) inBand++;
                if (ticks >= 160) {
                    if (inBand >= 75) stars = Math.min(3, stars + 1);
                    finishAll();
                }
            }
            default -> {
            }
        }
    }

    private void flash(boolean good) {
        flashTicks = 8;
        flashGood = good;
        click(good ? 1.8f : 0.6f);
    }

    private void chop() {
        if (stage != 1 || chops >= 4) return;
        boolean hit = knife >= zoneA && knife <= zoneB;
        if (hit) chopHits++;
        flash(hit);
        if (minecraft.player != null) minecraft.player.playSound(SoundEvents.WOOD_HIT, 0.6f, hit ? 1.4f : 0.8f);
        chops++;
        newChopZone();
        if (chops >= 4) {
            if (chopHits >= 3) stars = Math.min(3, stars + 1);
            stage = 2;
            ticks = 0;
            for (int i = 0; i < arrows.length; i++) arrows[i] = rng.nextInt(4);
            arrowAt = -1;
            nextArrow();
        }
    }

    private void nextArrow() {
        arrowAt++;
        arrowTimer = ARROW_TIME;
        if (stage == 2 && arrowAt >= arrows.length) {
            if (arrowHits >= 4) stars = Math.min(3, stars + 1);
            stage = 3;
            ticks = 0;
        }
    }

    private void finishAll() {
        stage = 4;
        stars = Math.max(0, Math.min(3, stars)); // the same 0-3 the food gets, so the stars, the words and the dish always agree
        result = stars == 3 ? "★★★ Perfect!" : stars == 2 ? "★★☆ Delicious!" : stars == 1 ? "★☆☆ Not bad~" : "☆☆☆ A little burnt...";
        ClientPlayNetworking.send(new GirlfriendActionPayload(gf, "cook_done", stove.asLong() + "|" + recipe.id() + "|" + stars));
        if (minecraft.player != null) minecraft.player.playSound(stars >= 2 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.2f);
        addRenderableWidget(Button.builder(Component.literal("Yum ♥"), b -> onClose()).bounds(width / 2 - 50, height / 2 + 40, 100, 20).build());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (stage == 1 && (k == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE || k == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || k == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
            chop();
            return true;
        }
        if (stage == 2) {
            for (int i = 0; i < 4; i++) {
                if (k != ARROW_KEYS[i]) continue;
                boolean good = arrows[arrowAt] == i;
                if (good) arrowHits++;
                flash(good);
                nextArrow();
                return true;
            }
        }
        if (stage == 3 && k == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE) {
            heating = true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE) heating = false;
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (stage == 1) {
            chop();
            return true;
        }
        if (stage == 3) {
            heating = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        heating = false;
        return super.mouseReleased(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int cx = width / 2;
        int pw = 260, px = cx - pw / 2, py = 24;
        if (stage == 0) {
            g.centeredText(font, "🍳 Cook together — pick a recipe", cx, 30, 0xFFFFB6D9);
            g.centeredText(font, "(grey ones need more ingredients: hover to see)", cx, 40, 0xFFB8A8B8);
            return;
        }
        int ph = 150;
        int top = height / 2 - ph / 2;
        g.fill(px - 2, top - 2, px + pw + 2, top + ph + 2, 0xFFFF7EB6);
        g.fill(px, top, px + pw, top + ph, 0xF0281C26);
        g.centeredText(font, recipe.name(), cx, top + 8, 0xFFFFE6F2);
        String st = "★".repeat(stars) + "☆".repeat(Math.max(0, 3 - stars));
        g.centeredText(font, st, cx, top + 20, 0xFFFFC83C);
        int bx = px + 20, bw = pw - 40, by = top + 70;
        switch (stage) {
            case 1 -> {
                g.centeredText(font, "Chop! Click or Space when the knife is on the green (" + chops + "/4)", cx, top + 42, 0xFFF3E8F5);
                g.fill(bx, by, bx + bw, by + 14, 0xFF6B4A35);
                g.fill(bx + (int) (zoneA * bw), by, bx + (int) (zoneB * bw), by + 14, 0xFF5FCF6A);
                int kx = bx + (int) (knife * bw);
                g.fill(kx - 2, by - 8, kx + 2, by + 22, 0xFFE8E8F0);
                g.text(font, "🔪", kx - 4, by - 18, 0xFFFFFFFF, false);
            }
            case 2 -> {
                g.centeredText(font, "Stir! Press the arrow key she shows you", cx, top + 42, 0xFFF3E8F5);
                if (arrowAt < arrows.length) {
                    g.pose().pushMatrix();
                    g.pose().translate(cx, by + 4);
                    g.pose().scale(3, 3);
                    g.centeredText(font, ARROW[arrows[arrowAt]], 0, -4, 0xFFFFB6D9);
                    g.pose().popMatrix();
                    int left = (int) (bw * arrowTimer / (float) ARROW_TIME);
                    g.fill(bx, by + 34, bx + left, by + 38, 0xFFFF7EB6);
                }
                g.centeredText(font, (arrowAt + 1) + "/" + arrows.length, cx, by + 44, 0xFFB8A8B8);
            }
            case 3 -> {
                g.centeredText(font, "Heat! Hold Space or the mouse to keep the flame in the green", cx, top + 42, 0xFFF3E8F5);
                g.fill(bx, by, bx + bw, by + 14, 0xFF3A2A30);
                int ta = bx + (int) ((target - BAND) * bw), tb = bx + (int) ((target + BAND) * bw);
                g.fill(ta, by, tb, by + 14, 0xFF5FCF6A);
                int hx = bx + (int) (heat * bw);
                g.fill(bx, by + 4, hx, by + 10, heat > target + BAND ? 0xFFE8442E : 0xFFFFA43A);
                g.text(font, "🔥", hx - 4, by - 12, 0xFFFFFFFF, false);
                int done = (int) (bw * Math.min(1f, ticks / 160f));
                g.fill(bx, by + 24, bx + done, by + 27, 0xFFB8A8B8);
            }
            default -> {
                g.pose().pushMatrix();
                g.pose().translate(cx, top + 62);
                g.pose().scale(2, 2);
                g.centeredText(font, result, 0, 0, 0xFFFFC83C);
                g.pose().popMatrix();
            }
        }
        if (flashTicks > 0) g.centeredText(font, flashGood ? "Nice!" : "Oops~", cx, top + ph - 18, flashGood ? 0xFF7CF08A : 0xFFFF8080);
    }

    /** Tests: start a recipe, and read the state (stage, chops, stars, the arrow to press, knife in the zone, heat vs band). */
    public void testPick(int i) {
        pick(Cooking.RECIPES.get(i));
    }

    public float[] testState() {
        int arrowKey = stage == 2 && arrowAt >= 0 && arrowAt < arrows.length ? ARROW_KEYS[arrows[arrowAt]] : -1;
        return new float[]{stage, chops, stars, arrowKey, knife >= zoneA && knife <= zoneB ? 1 : 0, heat - target, ticks, arrowHits, chopHits, inBand};
    }

    public String testResult() {
        return result;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
