package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/** Pink Customs: paint, neon underglow and horn for the car you're sitting in. */
@Environment(EnvType.CLIENT)
public class CustomsScreen extends Screen {
    private static final int W = 300, H = 204;
    private int left, top;

    public CustomsScreen() {
        super(Component.literal("Pink Customs"));
    }

    private void send(String what, String value) {
        if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend customs " + what + " " + value);
    }

    private static Component swatch(DyeColor c) {
        return Component.literal("■").withColor(c.getTextureDiffuseColor() & 0xFFFFFF);
    }

    private static String name(DyeColor c) {
        String n = c.getSerializedName().replace('_', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        DyeColor[] all = DyeColor.values();
        for (int i = 0; i < all.length; i++) {
            DyeColor c = all[i];
            addRenderableWidget(Button.builder(swatch(c), b -> send("paint", c.getSerializedName())).tooltip(Tooltip.create(Component.literal(name(c))))
                .bounds(left + 10 + i * 17, top + 38, 16, 16).build());
            addRenderableWidget(Button.builder(swatch(c), b -> send("underglow", c.getSerializedName())).tooltip(Tooltip.create(Component.literal(name(c) + " neon")))
                .bounds(left + 10 + i * 17, top + 92, 16, 16).build());
        }
        for (int f = 0; f < CarEntity.FINISHES.length; f++) {
            String fn = CarEntity.FINISHES[f];
            int fc = f == CarEntity.GOLD ? 0xFFE8B840 : f == CarEntity.CHROME ? 0xFFD8DEE6 : 0xFFEDE3F0;
            addRenderableWidget(Button.builder(Component.literal(fn).withColor(fc & 0xFFFFFF), b -> send("finish", fn.toLowerCase())).bounds(left + 100 + f * 64, top + 58, 60, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("No underglow"), b -> send("underglow", "off")).bounds(left + 10, top + 112, 90, 16).build());
        for (int h = 0; h < CarEntity.HORNS.length; h++) {
            int hh = h;
            addRenderableWidget(Button.builder(Component.literal(CarEntity.HORNS[h]), b -> send("horn", String.valueOf(hh))).bounds(left + 10 + h * 70, top + 150, 68, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W - 70, top + H - 24, 60, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFFF7EB6);
        g.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, "🔧 Pink Customs", left + 10, top + 9, 0xFFFF7EB6, true);
        g.text(font, "Free for you, handsome", left + W - 10 - font.width("Free for you, handsome"), top + 10, 0xFFA99BB0, false);
        g.text(font, "Paint", left + 10, top + 26, 0xFFEDE3F0, false);
        g.text(font, "Finish", left + 10, top + 62, 0xFFEDE3F0, false);
        g.text(font, "Neon underglow", left + 10, top + 80, 0xFFEDE3F0, false);
        g.text(font, "Horn (press B to honk while driving)", left + 10, top + 138, 0xFFEDE3F0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
