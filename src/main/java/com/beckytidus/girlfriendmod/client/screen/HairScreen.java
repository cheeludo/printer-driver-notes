package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Her hair: a style (her own, twin tails, ponytail, bob, long straight) and a colour (her natural colour, a few
 * presets or any hex). If there's a vanity nearby she goes and does her hair there first.
 */
@Environment(EnvType.CLIENT)
public class HairScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    public static final String[] STYLES = {"original", "twintails", "ponytail", "bob", "straight", "layered", "waves", "long_layers"};
    public static final String[] STYLE_NAMES = {"Her own hair", "Twin tails", "Ponytail", "Short bob", "Straight + bangs", "Two-tone layers", "Long waves", "Layers + wispy"};
    private static final String[] COLOR_NAMES = {"Natural", "Black", "Brown", "Blonde", "Platinum", "Auburn", "Pink", "Lavender", "Red", "Magenta", "Jet black", "Espresso"};
    private static final int[] COLORS = {-1, 0x342C30, 0x6E4A3A, 0xE2C48C, 0xE6E0D6, 0x964834, 0xEC96B6, 0xB096D6, 0xB01830, 0xD02A86, 0x1A1618, 0x3E2A22};

    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private int left, top, w, h;
    private EditBox hex;
    private String style = "original";
    private int color = -1, ends = -1;
    /** The two-tone looks: {name, roots, ends}. */
    private static final String[] TWO_TONE_NAMES = {"Black & orange", "Black & copper", "Black & red", "Brown & blonde"};
    private static final int[][] TWO_TONES = {{0x1A1618, 0xE0601C}, {0x1A1618, 0xB8562A}, {0x1A1618, 0xB01830}, {0x3E2A22, 0xE2C48C}};

    public HairScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Hair"));
        this.girlfriend = girlfriend;
        this.parent = parent;
        readCurrent();
    }

    /** What she has now, from her synced look ("hair=style=RRGGBB"). */
    private void readCurrent() {
        for (String enc : girlfriend.getClothesSignature().split(";")) {
            if (!enc.startsWith("hair=")) continue;
            String[] f = enc.split("=", -1);
            style = f.length > 1 ? f[1] : "original";
            int[] cs = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.hairColors(f.length > 2 ? f[2] : "");
            color = cs[0];
            ends = cs[1];
        }
    }

    private void apply() {
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "hair", style + "|" + (color < 0 ? "" : String.format(Locale.ROOT, "%06X", color)
            + (ends < 0 ? "" : String.format(Locale.ROOT, "-%06X", ends)))));
    }

    @Override
    protected void init() {
        w = Math.min(width - 8, 330);
        h = Math.min(height - 8, 254);
        left = (width - w) / 2;
        top = (height - h) / 2;
        int x = left + 104, y = top + 22;
        for (int i = 0; i < STYLES.length; i++) {
            String id = STYLES[i];
            Button b = Button.builder(Component.literal((id.equals(style) ? "♥ " : "") + STYLE_NAMES[i]), btn -> {
                style = id;
                apply();
                rebuildWidgets();
            }).bounds(x + (i % 2) * ((w - 110) / 2 + 1), y, (w - 110) / 2 - 1, 18).build();
            addRenderableWidget(b);
            if (i % 2 == 1 || i == STYLES.length - 1) y += 20;
        }
        y += 14;
        int sw = (w - 110 - 6) / 4;
        for (int i = 0; i < COLORS.length; i++) {
            int c = COLORS[i];
            int bx = x + (i % 4) * (sw + 2), by = y + (i / 4) * 20;
            addRenderableWidget(Button.builder(Component.literal((c == color && ends < 0 ? "♥" : "") + COLOR_NAMES[i]), btn -> {
                color = c;
                ends = -1;
                apply();
                rebuildWidgets();
            }).bounds(bx, by, sw, 18).build());
        }
        y += ((COLORS.length + 3) / 4) * 20;
        // two-tone: dark roots into bright ends
        int tw = (w - 110 - 2) / 2;
        for (int i = 0; i < TWO_TONES.length; i++) {
            int[] tt = TWO_TONES[i];
            addRenderableWidget(Button.builder(Component.literal((tt[0] == color && tt[1] == ends ? "♥" : "") + TWO_TONE_NAMES[i]), btn -> {
                color = tt[0];
                ends = tt[1];
                apply();
                rebuildWidgets();
            }).bounds(x + (i % 2) * (tw + 2), y + (i / 2) * 20, tw, 18).build());
        }
        y += ((TWO_TONES.length + 1) / 2) * 20 + 2;
        hex = addRenderableWidget(new EditBox(font, x, y, 70, 16, Component.literal("Colour")));
        hex.setMaxLength(7);
        hex.setHint(Component.literal("#RRGGBB"));
        if (color >= 0) hex.setValue(String.format(Locale.ROOT, "#%06X", color));
        addRenderableWidget(Button.builder(Component.literal("Use colour"), btn -> {
            String v = hex.getValue().replace("#", "").trim();
            try {
                if (v.length() == 6) {
                    color = Integer.parseInt(v, 16);
                    ends = -1;
                    apply();
                    rebuildWidgets();
                }
            } catch (NumberFormatException ignored) {
            }
        }).bounds(x + 74, y, 70, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + w - 46, top + 4, 40, 14).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (!girlfriend.isAlive()) onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + w + 1, top + h + 1, PINK);
        graphics.fill(left, top, left + w, top + h, 0xF0201820);
        graphics.fill(left + 6, top + 20, left + 98, top + h - 6, 0xFF2C2230);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ " + girlfriend.getDisplayNameForChat() + "'s Hair", left + 6, top + 7, PINK, true);
        HerPreview.draw(graphics, left + 8, top + 22, left + 96, top + h - 8, 40, girlfriend);
        int x = left + 104;
        int colours = top + 22 + ((STYLES.length + 1) / 2) * 20;
        graphics.text(font, "Colour", x, colours + 3, MUTED, false);
        graphics.text(font, "With a vanity nearby she does it there~", x, top + h - 14, MUTED, false);
        int sy = colours + 14 + ((COLORS.length + 3) / 4) * 20 + ((TWO_TONES.length + 1) / 2) * 20 + 2;
        if (color >= 0) graphics.fill(x + 148, sy, x + 164, sy + 16, 0xFF000000 | color);
        if (color >= 0 && ends >= 0) graphics.fill(x + 156, sy, x + 164, sy + 16, 0xFF000000 | ends); // (the ends, beside the roots)
        graphics.text(font, "", x, top, TEXT, false);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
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
