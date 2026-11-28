package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Slow dance with her: arrows drift down four lanes; press the matching arrow key (or W A S D) as each one reaches
 * the line. Don't step on her toes~ (she keeps count). She dances along the whole time.
 */
@Environment(EnvType.CLIENT)
public class DanceScreen extends Screen {
    private final GirlFriendEntity her;
    private static final int NOTES = 36, SPEED = 2;
    private static final String[] ARROWS = {"←", "↓", "↑", "→"};
    private final List<int[]> notes = new ArrayList<>(); // {lane, y}
    private int spawned, hits, perfect, toes, ticks, flash;
    private String judge = "";
    private boolean done;
    private final Random rng = new Random();

    public DanceScreen(GirlFriendEntity her) {
        super(Component.literal("Slow dance"));
        this.her = her;
    }

    public static void open(GirlFriendEntity her) {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new DanceScreen(her));
        ClientPlayNetworking.send(new GirlfriendActionPayload(her.getId(), "dance", ""));
    }

    private int lineY() {
        return height - 60;
    }

    @Override
    public void tick() {
        super.tick();
        if (done) return;
        ticks++;
        if (flash > 0) flash--;
        if (spawned < NOTES && ticks % 14 == 0) {
            notes.add(new int[]{rng.nextInt(4), 20});
            spawned++;
        }
        for (int i = notes.size() - 1; i >= 0; i--) {
            int[] n = notes.get(i);
            n[1] += SPEED * 2;
            if (n[1] > lineY() + 16) { // missed: a step on her toes
                notes.remove(i);
                toes++;
                judge = "Ow! My toes~ 🥺";
                flash = 10;
            }
        }
        if (spawned >= NOTES && notes.isEmpty()) {
            done = true;
            int score = (int) Math.round(100.0 * (hits + perfect * 0.5) / (NOTES * 1.5));
            judge = score >= 80 ? "*melts into your arms* That was perfect... 💕" : score >= 50 ? "*giggles* Not bad, dancer~" : "*laughs* We'll practice. A LOT. ♥";
            ClientPlayNetworking.send(new GirlfriendActionPayload(her.getId(), "dance_done", String.valueOf(score)));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        // the game's own key numbers (26.3 changed them, so never hard-code them)
        int lane = k == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT || k == com.mojang.blaze3d.platform.InputConstants.KEY_A ? 0
            : k == com.mojang.blaze3d.platform.InputConstants.KEY_DOWN || k == com.mojang.blaze3d.platform.InputConstants.KEY_S ? 1
            : k == com.mojang.blaze3d.platform.InputConstants.KEY_UP || k == com.mojang.blaze3d.platform.InputConstants.KEY_W ? 2
            : k == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT || k == com.mojang.blaze3d.platform.InputConstants.KEY_D ? 3 : -1;
        if (lane < 0 || done) return super.keyPressed(event);
        int[] best = null;
        for (int[] n : notes) if (n[0] == lane && (best == null || Math.abs(n[1] - lineY()) < Math.abs(best[1] - lineY()))) best = n;
        int off = best == null ? 999 : Math.abs(best[1] - lineY());
        if (off <= 11) {
            perfect++;
            hits++;
            judge = "Perfect!";
            notes.remove(best);
            sound(1.6f);
        } else if (off <= 30) {
            hits++;
            judge = "Good~";
            notes.remove(best);
            sound(1.2f);
        } else {
            toes++;
            judge = "Ow! My toes~ 🥺";
            flash = 10;
            sound(0.6f);
        }
        return true;
    }

    private void sound(float pitch) {
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.5f, pitch);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int lw = 34, x0 = width / 2 - lw * 2;
        g.fill(x0 - 4, 10, x0 + lw * 4 + 4, height - 30, 0xA0201820);
        for (int l = 0; l < 4; l++) {
            g.fill(x0 + l * lw + lw / 2, 14, x0 + l * lw + lw / 2 + 1, height - 34, 0x40FFB6D9);
            g.centeredText(font, ARROWS[l], x0 + l * lw + lw / 2, lineY() - 4, 0xFF806070);
        }
        g.fill(x0, lineY() + 8, x0 + lw * 4, lineY() + 9, 0xFFFF7EB6);
        for (int[] n : notes) {
            int x = x0 + n[0] * lw + lw / 2;
            g.fill(x - 10, n[1] - 8, x + 10, n[1] + 8, 0xFFFF7EB6);
            g.centeredText(font, ARROWS[n[0]], x, n[1] - 4, 0xFFFFFFFF);
        }
        if (flash > 0) g.fill(0, 0, width, height, 0x30FF4060);
        g.centeredText(font, "💃 Slow dance with " + her.getDisplayNameForChat() + "  ·  arrow keys or W A S D", width / 2, height - 24, 0xFFFFE6F2);
        g.centeredText(font, judge, width / 2, height - 44, 0xFFFFD54A);
        g.text(font, "Steps: " + hits + "/" + NOTES + "   Toes stepped on: " + toes, x0, 14, 0xFFB8A8B8, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
