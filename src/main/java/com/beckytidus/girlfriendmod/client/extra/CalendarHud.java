package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The date in the top-left corner (like Bedrock's coordinates): "❄ Dec 6, Year 1 · Christmas". */
@Environment(EnvType.CLIENT)
public final class CalendarHud {
    public static boolean enabled = true;

    private CalendarHud() {
    }

    /** Where the date box ends on screen (0 when it isn't showing), so the card over her head can move out of its way. */
    public static int rightEdge;

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        rightEdge = 0;
        if (!enabled || !com.beckytidus.girlfriendmod.util.ModSettings.showDateHud || mc.level == null || mc.player == null) return;
        long day = GameCalendar.day(mc.level);
        String line = GameCalendar.seasonIcon(day) + " " + GameCalendar.WEEKDAYS[GameCalendar.dayOfWeek(day)] + ", " + GameCalendar.format(day);
        String ev = CalendarView.events(day);
        if (ev != null) line += " · " + ev;
        int w = mc.font.width(line);
        graphics.fill(2, 2, 8 + w, 14, 0x90000000);
        rightEdge = 8 + w;
        graphics.text(mc.font, line, 5, 4, ev != null ? 0xFFFFC2DC : 0xFFFFFFFF, false);
    }
}
