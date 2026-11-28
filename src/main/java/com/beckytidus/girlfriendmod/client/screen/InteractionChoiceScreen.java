package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.beckytidus.girlfriendmod.client.interaction.LoveMeterHud;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The little panel at the top during a scene: her choices, Hold close (love scenes) and Stop. Esc stops too; T opens chat. */
@Environment(EnvType.CLIENT)
public class InteractionChoiceScreen extends Screen {
    private static final int PINK = 0xFFFF7EB6;
    private static final int TEXT = 0xFFEDE3F0;
    private final GirlFriendEntity girlfriend;
    private final InteractionDef def;
    private final InteractionDef.Stage stage;
    private final int seq;
    private boolean answered;
    private int panelTop;
    private int panelLeft;
    private int panelW;
    private List<String> prompt = List.of();

    public InteractionChoiceScreen(GirlFriendEntity girlfriend, InteractionDef def, InteractionDef.Stage stage) {
        super(Component.literal(def.name));
        this.girlfriend = girlfriend;
        this.def = def;
        this.stage = stage;
        this.seq = girlfriend.getInteractionSeq();
    }

    private int panelH;
    /** Tab tucks the panel away into a small tab at the top (to just watch, or take a picture); Tab again brings it back. */
    public static boolean tucked;

    @Override
    protected void init() {
        if (tucked) {
            String t = "▾ Tab: show the choices";
            panelW = font.width(t) + 16;
            panelLeft = (width - panelW) / 2;
            panelTop = 2;
            panelH = 14;
            prompt = java.util.List.of(t);
            return;
        }
        int count = stage.choices.size();
        int bw = 96;
        int controls = stage.loveMeter ? 2 : 1;
        panelW = Math.min(width - 20, Math.max(Math.max(count, 1) * (bw + 4) + 12, 190));
        if (count > 0) bw = Math.min(bw, (panelW - 12) / count - 4);
        panelLeft = (width - panelW) / 2;
        String text = !stage.choicePrompt.isBlank() ? stage.choicePrompt : def.name;
        prompt = ScreenText.wrap(font, text, panelW - 16);
        panelTop = 6;
        int y = panelTop + 8 + prompt.size() * 10;
        if (count > 0) {
            int x = panelLeft + 8;
            for (int i = 0; i < count; i++) {
                int index = i;
                addRenderableWidget(Button.builder(Component.literal((index + 1) + "  " + stage.choices.get(i).label), b -> choose(index)).bounds(x, y, bw, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Press " + (index + 1)))).build());
                x += bw + 4;
            }
            y += 24;
        }
        // the controls: hold her close (love scenes) and stop (instead of Shift / Space)
        int cw = 84, cx = panelLeft + (panelW - (controls * cw + (controls - 1) * 4)) / 2;
        if (stage.loveMeter) {
            addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.interaction.InteractionClient.holdClose ? "\u2665 Let go" : "\u2665 Hold close"), b -> {
                com.beckytidus.girlfriendmod.client.interaction.InteractionClient.holdClose = !com.beckytidus.girlfriendmod.client.interaction.InteractionClient.holdClose;
                if (com.beckytidus.girlfriendmod.client.interaction.InteractionClient.holdClose) LoveMeterHud.bump();
                rebuildWidgets();
            }).bounds(cx, y, cw, 18).build());
            cx += cw + 4;
        }
        addRenderableWidget(Button.builder(Component.literal("\u23f9 Stop"), b -> stopNow()).bounds(cx, y, cw, 18).build());
        panelH = y + 22 - panelTop;
    }

    private void stopNow() {
        answered = true;
        com.beckytidus.girlfriendmod.client.interaction.InteractionClient.stoppedSeq = seq;
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "interaction_stop", ""));
        minecraft.gui.setScreen(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (tucked && event.button() == 0 && event.x() >= panelLeft && event.x() <= panelLeft + panelW && event.y() <= panelTop + panelH) {
            tucked = false;
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Hold right-click and drag to look around while the popup is open. */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == 1 && minecraft.player != null) {
            minecraft.player.turn(dx * 1.5, dy * 1.5);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    private void choose(int index) {
        answered = true;
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "interaction_choice", String.valueOf(index)));
        minecraft.gui.setScreen(null);
    }

    @Override
    public void tick() {
        super.tick();
        // the stage moved on without us (timeout) or the interaction ended
        if (!girlfriend.isAlive() || !girlfriend.isInInteraction() || girlfriend.getInteractionSeq() != seq) {
            answered = true;
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        if (!answered) {
            stopNow();
            return;
        }
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // no dimming: you should still see the two of you
        graphics.fill(panelLeft - 1, panelTop - 1, panelLeft + panelW + 1, panelTop + panelH + 1, PINK);
        graphics.fill(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, 0xE0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int y = panelTop + (tucked ? 3 : 5);
        for (String line : prompt) {
            graphics.text(font, line, panelLeft + 8, y, TEXT, true);
            y += 10;
        }
        if (tucked) return;
        String hint = "Right-drag to look \u00b7 T to chat \u00b7 F5 view \u00b7 Tab hide";
        graphics.text(font, hint, (width - font.width(hint)) / 2, panelTop + panelH + 3, 0xFFA99BB0, true);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Shift and Space do nothing here (stopping is the Stop button)
        if (minecraft != null && (minecraft.options.keyShift.matches(event) || minecraft.options.keyJump.matches(event))) return true;
        // T (or /) opens chat; this panel comes back when you close it
        if (minecraft != null && (minecraft.options.keyChat.matches(event) || minecraft.options.keyCommand.matches(event))) {
            answered = true;
            boolean cmd = minecraft.options.keyCommand.matches(event);
            minecraft.gui.setScreen(com.beckytidus.girlfriendmod.client.screen.ScreenText.chat(cmd ? "/" : ""));
            return true;
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            tucked = !tucked;
            rebuildWidgets();
            return true;
        }
        // 1, 2, 3, 4: pick that answer without the mouse
        int k = event.key();
        if (stage != null && k >= com.mojang.blaze3d.platform.InputConstants.KEY_1 && k <= com.mojang.blaze3d.platform.InputConstants.KEY_9) {
            int i = k - com.mojang.blaze3d.platform.InputConstants.KEY_1;
            if (i < stage.choices.size()) {
                choose(i);
                return true;
            }
        }
        // F5 still switches the view (first person / behind / in front) with the popup open
        if (minecraft != null && minecraft.options.keyTogglePerspective.matches(event)) {
            minecraft.options.setCameraType(minecraft.options.getCameraType().cycle());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Tests: how many answers there are to pick from. */
    public int testChoices() {
        return stage == null ? 0 : stage.choices.size();
    }
}
