package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Her figure: bust (painted shading), hips, waist, rear and thighs, with her turning slowly in the preview. */
@Environment(EnvType.CLIENT)
public class FigureScreen extends Screen {
    private static final int PINK = 0xFFFF7EB6, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A8B8;
    private static final String[] KEYS = {"bust", "hips", "waist", "rear", "thighs"};
    private static final String[] LABELS = {"Bust", "Hips", "Waist", "Rear", "Thighs"};
        private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private int left, top;
    private static final int W = 300;
    /** The panel's height: as much as fits (a small window gets closer rows), for tests too. */
    public int H = 248;

    public FigureScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Figure"));
        this.girlfriend = girlfriend;
        this.parent = parent;
    }

    private static final float[] MAX = {GirlFriendEntity.MAX_FIGURE, GirlFriendEntity.MAX_HIPS, GirlFriendEntity.MAX_WAIST, GirlFriendEntity.MAX_FIGURE, GirlFriendEntity.MAX_THIGHS};
    /** Presets: petite, her default, curvy, all the way. */
    private static final String[] PRESET_NAMES = {"Petite", "Default", "Curvy", "Max"};
    private static final float[][] PRESETS = {{0.4f, 0.8f, 1.2f, 0.7f, 0.8f}, {1f, 1f, 1f, 1f, 1f}, {1.8f, 1.7f, 1.3f, 1.9f, 1.8f},
        {GirlFriendEntity.MAX_FIGURE, GirlFriendEntity.MAX_HIPS, GirlFriendEntity.MAX_WAIST, GirlFriendEntity.MAX_FIGURE, GirlFriendEntity.MAX_THIGHS}};

    private float value(int i) {
        return switch (i) {
            case 0 -> girlfriend.getBustSize();
            case 1 -> girlfriend.getHipsSize();
            case 2 -> girlfriend.getWaistSize();
            case 3 -> girlfriend.getRearSize();
            default -> girlfriend.getThighSize();
        };
    }

    /** Shows it on her right away (your screen), the server makes it stick. */
    private void setLocal(int i, float v) {
        switch (i) {
            case 0 -> girlfriend.setBustSize(v);
            case 1 -> girlfriend.setHipsSize(v);
            case 2 -> girlfriend.setWaistSize(v);
            case 3 -> girlfriend.setRearSize(v);
            default -> girlfriend.setThighSize(v);
        }
    }

    private void commit(int i, float v) {
        setLocal(i, v);
        send(KEYS[i] + "=" + v);
    }

    private final class Slider extends net.minecraft.client.gui.components.AbstractSliderButton {
        private final int i;
        private long lastSent;

        Slider(int x, int y, int w, int i) {
            super(x, y, w, 18, Component.empty(), Math.clamp(value(i) / MAX[i], 0.0, 1.0));
            this.i = i;
            updateMessage();
        }

        private float current() {
            return Math.round((float) value * MAX[i] * 10f) / 10f;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(LABELS[i] + ": " + Math.round(current() * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            setLocal(i, current());
            // while dragging, a few updates a second is plenty; the final value goes when you let go
            long now = System.currentTimeMillis();
            if (now - lastSent > 250) {
                lastSent = now;
                send(KEYS[i] + "=" + current());
            }
        }

        @Override
        public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
            super.onRelease(event);
            commit(i, current());
        }
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        H = Math.min(248, height - 4);
        top = Math.max(2, (height - H) / 2);
        // the rows: five sliders, then presets, round, shapes, belly, hands and nails (gaps shrink to fit)
        int gap = H >= 248 ? 21 : 19;
        int x = left + 120, y = top + (H >= 248 ? 10 : 6);
        for (int i = 0; i < KEYS.length; i++) {
            addRenderableWidget(new Slider(x, y, W - 128, i));
            y += gap;
        }
        int bw = (W - 128 - 6) / 4;
        for (int p = 0; p < PRESETS.length; p++) {
            int pi = p;
            addRenderableWidget(Button.builder(Component.literal(PRESET_NAMES[p]), b -> {
                for (int i = 0; i < KEYS.length; i++) commit(i, PRESETS[pi][i]);
                rebuildWidgets();
            }).bounds(x + p * (bw + 2), y + 2, bw, 16).build());
        }
        // the round look: a test you can switch off again (her old sliders come back)
        addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.parts.FigureLook.isRound() ? "Round figure: ON" : "Round figure: OFF"),
            b -> toggleRound()).bounds(x, y + 22, W - 128, 18).build());
        // her shapes: pick one from each list (the sliders above still set the size)
        int half = (W - 128 - 4) / 2;
        addRenderableWidget(Button.builder(Component.literal("Bust: " + com.beckytidus.girlfriendmod.content.FigureShapes.BUST[girlfriend.getBustShape()] + " ▾"), b -> cycleBust())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Her bust's shape: " + String.join(", ", com.beckytidus.girlfriendmod.content.FigureShapes.BUST)
                + ". Click for the next one. Doesn't change the size.")))
            .bounds(x, y + 44, half, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Rear: " + com.beckytidus.girlfriendmod.content.FigureShapes.REAR[girlfriend.getRearShape()] + " ▾"), b -> cycleRear())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Her rear's shape: " + String.join(", ", com.beckytidus.girlfriendmod.content.FigureShapes.REAR)
                + ". Click for the next one. Doesn't change the size.")))
            .bounds(x + half + 4, y + 44, half, 18).build());
        // her belly: two buttons, the one she has ticked
        for (int bi = 0; bi < 2; bi++) {
            int pick = bi;
            boolean on = girlfriend.getBellyShape() == bi;
            String label = (on ? "✔ " : "") + (bi == 0 ? "Belly as is" : "Smooth belly");
            addRenderableWidget(Button.builder(Component.literal(label), b -> setBelly(pick))
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(bi == 0 ? "Her belly the way it is now."
                    : "Rounded corners and a gradual waist: a flatter, toned, more realistic belly. Doesn't change her sliders.")))
                .bounds(x + bi * (half + 4), y + 66, half, 18).build());
        }
        // her hands and feet: shaped or the plain blocky ends; and nail polish (on bare hands and feet)
        addRenderableWidget(Button.builder(Component.literal("Hands: " + com.beckytidus.girlfriendmod.content.FigureShapes.HANDS[girlfriend.getHandsFeet()]), b -> toggleHands())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Her hands and feet. Pretty: slim wrists and ankles, a hand with a thumb and tapered fingers, a shaped foot. "
                + "Blocky: the plain square ends. Click to switch.")))
            .bounds(x, y + 88, half, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Nails: " + com.beckytidus.girlfriendmod.content.FigureShapes.NAILS[girlfriend.getNailColor()]), b -> cycleNails())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Nail polish on her fingers and toes (shows on bare hands and feet): "
                + String.join(", ", com.beckytidus.girlfriendmod.content.FigureShapes.NAILS) + ". Click for the next one.")))
            .bounds(x + half + 4, y + 88, half, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Jewelry: " + com.beckytidus.girlfriendmod.content.FigureShapes.JEWELRY[girlfriend.getBodyJewelry()]), b -> cycleJewelry())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("A bracelet on each wrist, an anklet on each ankle and a ring on each ring finger (with Pretty hands): "
                + String.join(", ", com.beckytidus.girlfriendmod.content.FigureShapes.JEWELRY) + ". Click for the next one.")))
            .bounds(x, y + 110, half, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + 29, top + H - 26, 60, 20).build()); // (under her preview: the right side is full of rows)
    }

    /** Round figure on: remember her sliders and use fuller curves with a round 3D front. Off: put her sliders back. */
    public void toggleRound() {
        if (!com.beckytidus.girlfriendmod.client.parts.FigureLook.isRound()) {
            float[] before = new float[KEYS.length];
            for (int i = 0; i < KEYS.length; i++) before[i] = value(i);
            com.beckytidus.girlfriendmod.client.parts.FigureLook.saved = before;
            com.beckytidus.girlfriendmod.client.parts.FigureLook.round = true;
            for (int i = 0; i < KEYS.length; i++) commit(i, com.beckytidus.girlfriendmod.client.parts.FigureLook.ROUND[i]);
        } else {
            com.beckytidus.girlfriendmod.client.parts.FigureLook.round = false;
            float[] back = com.beckytidus.girlfriendmod.client.parts.FigureLook.saved;
            if (back != null && back.length == KEYS.length) for (int i = 0; i < KEYS.length; i++) commit(i, back[i]);
            com.beckytidus.girlfriendmod.client.parts.FigureLook.saved = null;
        }
        com.beckytidus.girlfriendmod.client.parts.FigureLook.save();
        rebuildWidgets();
    }

    /** The next bust shape (her sliders stay as they are). */
    public void cycleBust() {
        int next = com.beckytidus.girlfriendmod.content.FigureShapes.clampBust(girlfriend.getBustShape() + 1);
        girlfriend.setBustShape(next);
        send("bust_shape=" + next);
        rebuildWidgets();
    }

    /** Her belly: 0 as it is, 1 smooth (her sliders stay as they are). */
    public void setBelly(int which) {
        int v = com.beckytidus.girlfriendmod.content.FigureShapes.clampBelly(which);
        girlfriend.setBellyShape(v);
        send("belly_shape=" + v);
        rebuildWidgets();
    }

    /** Her hands and feet: shaped, or the plain blocky ends. */
    public void toggleHands() {
        int v = com.beckytidus.girlfriendmod.content.FigureShapes.clampHands(girlfriend.getHandsFeet() + 1);
        girlfriend.setHandsFeet(v);
        send("hands_feet=" + v);
        rebuildWidgets();
    }

    /** The next jewelry (none first). */
    public void cycleJewelry() {
        int v = com.beckytidus.girlfriendmod.content.FigureShapes.clampJewelry(girlfriend.getBodyJewelry() + 1);
        girlfriend.setBodyJewelry(v);
        send("jewelry=" + v);
        rebuildWidgets();
    }

    /** The next nail polish colour (none first). */
    public void cycleNails() {
        int v = com.beckytidus.girlfriendmod.content.FigureShapes.clampNails(girlfriend.getNailColor() + 1);
        girlfriend.setNailColor(v);
        send("nail_color=" + v);
        rebuildWidgets();
    }

    /** The next rear shape (her sliders stay as they are). */
    public void cycleRear() {
        int next = com.beckytidus.girlfriendmod.content.FigureShapes.clampRear(girlfriend.getRearShape() + 1);
        girlfriend.setRearShape(next);
        send("rear_shape=" + next);
        rebuildWidgets();
    }

    /** Test hook: her five sliders as she has them now. */
    public float[] testValues() {
        float[] v = new float[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) v[i] = value(i);
        return v;
    }

    private void send(String arg) {
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "figure", arg));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, PINK);
        g.fill(left, top, left + W, top + H, 0xF0201820);
        g.fill(left + 6, top + 6, left + 112, top + H - 6, 0xFF2C2230);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        HerPreview.draw(g, left + 8, top + 24, left + 110, top + H - 42, 50, girlfriend);
        g.text(font, "♥ Her figure", left + 12, top + 11, PINK, false); // (over her preview: the right side is all rows)
        g.text(font, "drag to turn her", left + 59 - font.width("drag to turn her") / 2, top + H - 38, MUTED, false);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        return HerPreview.clicked(event);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (HerPreview.dragged(event, dx)) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        HerPreview.released();
        return super.mouseReleased(event);
    }
}
