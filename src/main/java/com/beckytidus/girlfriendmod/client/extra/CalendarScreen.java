package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Opened from the Calendar block: the in-game month with anniversaries, birthdays, holidays and what's coming up. */
@Environment(EnvType.CLIENT)
public class CalendarScreen extends Screen {
    private static final int W = 260, H = 196;
    private long shownDay;
    private int left, top;

    public CalendarScreen() {
        super(Component.literal("Calendar"));
        shownDay = CalendarView.today();
        ClientPlayNetworking.send(new PhonePayloads.Text("__calendar__"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> shownDay -= GameCalendar.DAYS_PER_MONTH).bounds(left + 8, top + 6, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> shownDay += GameCalendar.DAYS_PER_MONTH).bounds(left + W - 28, top + 6, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Today"), b -> shownDay = CalendarView.today()).bounds(left + W / 2 - 25, top + H - 24, 50, 16).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFFF7EB6);
        graphics.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int y = CalendarView.draw(graphics, font, left + 34, top + 9, W - 68, shownDay, 0xFFFF7EB6, 0xFFEDE3F0, 0xFFA99BB0) + 8;
        graphics.text(font, "Coming up:", left + 10, y, 0xFFFF7EB6, false);
        y += 11;
        for (String line : CalendarView.upcoming(6)) {
            graphics.text(font, line, left + 12, y, 0xFFFFE6A0, false);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
