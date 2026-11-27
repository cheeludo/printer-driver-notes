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

/** Small popup at the bottom of the screen when an interaction stage asks what to do next. Esc stops. */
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

    @Override
    protected void init() {
        int count = Math.max(1, stage.choices.size());
        int bw = 96;
        panelW = Math.min(width - 20, count * (bw + 4) + 12);
        bw = Math.min(bw, (panelW - 12) / count - 4);
        panelLeft = (width - panelW) / 2;
        String text = stage.choicePrompt.isBlank() ? def.name : stage.choicePrompt;
        prompt = ScreenText.wrap(font, text, panelW - 16);
        int panelH = 34 + prompt.size() * 10;
        panelTop = 6;
        int x = panelLeft + 8;
        int y = panelTop + 10 + prompt.size() * 10;
        for (int i = 0; i < stage.choices.size(); i++) {
            int index = i;
            addRenderableWidget(Button.builder(Component.literal(stage.choices.get(i).label), b -> choose(index)).bounds(x, y, bw, 20).build());
            x += bw + 4;
        }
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
            answered = true;
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "interaction_stop", ""));
        }
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // no dimming: you should still see the two of you
        int panelH = 34 + prompt.size() * 10;
        graphics.fill(panelLeft - 1, panelTop - 1, panelLeft + panelW + 1, panelTop + panelH + 1, PINK);
        graphics.fill(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, 0xE0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int y = panelTop + 5;
        for (String line : prompt) {
            graphics.text(font, line, panelLeft + 8, y, TEXT, true);
            y += 10;
        }
        String hint = stage.loveMeter ? "Hold Shift: hold her close · Drag to look · Esc to stop" : "Drag to look around · Esc to stop";
        graphics.text(font, hint, (width - font.width(hint)) / 2, panelTop + 34 + prompt.size() * 10 + 4, 0xFFA99BB0, true);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // holding Shift is picked up every tick by InteractionClient (works with this popup open too)
        if (stage.loveMeter && minecraft != null && minecraft.options.keyShift.matches(event)) return true;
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
}
