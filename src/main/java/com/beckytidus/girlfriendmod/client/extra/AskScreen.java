package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * She asked you something face to face: your view turns to her and stays on her, the mouse is free,
 * and two buttons let you answer. (Esc counts as "no".)
 */
@Environment(EnvType.CLIENT)
public class AskScreen extends Screen {
    private final GirlFriendEntity girlfriend;
    private final int seq;
    private final String question;
    private boolean answered;

    public AskScreen(GirlFriendEntity girlfriend, int seq, String question) {
        super(Component.literal("She's asking you something"));
        this.girlfriend = girlfriend;
        this.seq = seq;
        this.question = question;
    }

    public int seq() {
        return seq;
    }

    @Override
    protected void init() {
        int bw = Math.min(120, width / 3), y = height - 70; // above the hotbar
        addRenderableWidget(Button.builder(Component.literal("Yes ♥"), b -> reply(true)).bounds(width / 2 - bw - 6, y, bw, 24).build());
        addRenderableWidget(Button.builder(Component.literal("No"), b -> reply(false)).bounds(width / 2 + 6, y, bw, 24).build());
    }

    private void reply(boolean yes) {
        if (answered) return;
        answered = true;
        ClientPlayNetworking.send(new PhonePayloads.Answer(girlfriend.getId(), seq, yes));
        minecraft.gui.setScreen(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (!girlfriend.isAlive() || minecraft.player == null || girlfriend.distanceToSqr(minecraft.player) > 24 * 24) {
            minecraft.gui.setScreen(null);
        }
    }

    /** Keep the camera on her face. */
    private void lookAtHer(float partial) {
        if (minecraft.player == null) return;
        Vec3 eye = minecraft.player.getEyePosition(partial);
        Vec3 her = girlfriend.getEyePosition(partial).add(0, -0.1, 0);
        Vec3 d = her.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * (180 / Math.PI)) - 90f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * (180 / Math.PI));
        float cy = minecraft.player.getYRot(), cp = minecraft.player.getXRot();
        minecraft.player.setYRot(cy + Mth.wrapDegrees(yaw - cy) * 0.25f);
        minecraft.player.setXRot(cp + (pitch - cp) * 0.25f);
        minecraft.player.setYHeadRot(minecraft.player.getYRot());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // no blur: you see her
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        lookAtHer(a);
        int w = Math.min(340, width - 20), x = (width - w) / 2;
        java.util.List<String> lines = com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, question, w - 16);
        int h = 20 + lines.size() * 10, y = height - 80 - h;
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFFFF7EB6);
        graphics.fill(x, y, x + w, y + h, 0xE0201820);
        graphics.text(font, "♥ " + girlfriend.getDisplayNameForChat(), x + 8, y + 5, 0xFFFF7EB6, true);
        int ly = y + 16;
        for (String l : lines) {
            graphics.text(font, l, x + 8, ly, 0xFFF3E8F5, false);
            ly += 10;
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
    }

    @Override
    public void onClose() {
        reply(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        // F5 still switches the view with her question open
        if (minecraft != null && minecraft.options.keyTogglePerspective.matches(event)) {
            minecraft.options.setCameraType(minecraft.options.getCameraType().cycle());
            return true;
        }
        return super.keyPressed(event);
    }
}
