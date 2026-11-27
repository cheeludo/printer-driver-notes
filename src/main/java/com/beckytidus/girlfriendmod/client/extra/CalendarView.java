package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.client.phone.PhoneData;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Draws the in-game calendar (one 8-day month) with our special days, plus the list of what's coming up. */
@Environment(EnvType.CLIENT)
public final class CalendarView {
    private CalendarView() {
    }

    public static String field(String key) {
        for (String part : PhoneData.calendar.split(";")) if (part.startsWith(key + "=")) return part.substring(key.length() + 1);
        return "";
    }

    private static long num(String key) {
        try {
            return Long.parseLong(field(key));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static long today() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : GameCalendar.day(mc.level);
    }

    /** What's special about this day (may be several, joined with " · "), or null. */
    public static String events(long day) {
        List<String> out = new ArrayList<>();
        long met = num("met"), wed = num("wed");
        if (met >= 0 && day >= met) {
            long since = day - met;
            if (since == 0) out.add("The day we met ♥");
            else if (since % GameCalendar.DAYS_PER_MONTH == 0) {
                long months = since / GameCalendar.DAYS_PER_MONTH;
                out.add(months % 12 == 0 ? (months / 12) + "-year anniversary ♥" : months + "-month anniversary ♥");
            }
        }
        if (wed >= 0 && day >= wed && (day - wed) % GameCalendar.DAYS_PER_YEAR == 0) out.add(day == wed ? "Our wedding day 💍" : "Wedding anniversary 💍");
        if (GameCalendar.isBirthday(day, field("bday"))) out.add("Your birthday 🎂");
        String h = GameCalendar.holiday(day);
        if (h != null) out.add(h);
        String date = field("date");
        if (!date.isEmpty() && day == today()) out.add("Date: " + date + " ♥");
        return out.isEmpty() ? null : String.join(" · ", out);
    }

    /** Month grid for the month containing {@code anyDay}: 2 rows of 4 days. Returns the bottom y. */
    public static int draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, long anyDay, int pink, int text, int muted) {
        long first = anyDay - (GameCalendar.dayOfMonth(anyDay) - 1);
        String title = GameCalendar.MONTH_FULL[GameCalendar.month(first)] + ", Year " + GameCalendar.year(first) + "  " + GameCalendar.seasonIcon(first) + " " + GameCalendar.season(first);
        g.text(font, title, x + (w - font.width(title)) / 2, y, pink, true);
        int cw = w / 4, ch = 26, today = -1;
        long now = today();
        for (int i = 0; i < GameCalendar.DAYS_PER_MONTH; i++) {
            long d = first + i;
            int cx = x + (i % 4) * cw, cy = y + 14 + (i / 4) * (ch + 2);
            String ev = events(d);
            int col = ev == null ? 0xFF3A2E3E : ev.contains("anniversary") || ev.contains("met") || ev.contains("wedding") ? 0xFFB0507E
                : ev.contains("birthday") ? 0xFFC9A227 : ev.contains("Christmas") ? 0xFF2E7D4F : 0xFF5C6BC0;
            if (d == now) col = 0xFF3C6FB4;
            g.fill(cx + 1, cy, cx + cw - 1, cy + ch, col);
            if (d == now) g.fill(cx + 1, cy, cx + cw - 1, cy + 2, 0xFFFFFFFF);
            g.text(font, String.valueOf(i + 1), cx + 4, cy + 3, text, false);
            if (ev != null) g.text(font, ev.contains("birthday") ? "🎂" : ev.contains("Christmas") ? "✦" : "♥", cx + cw - 10, cy + 15, 0xFFFFFFFF, false);
        }
        return y + 14 + 2 * (ch + 2);
    }

    /** The next few special days from today. */
    public static List<String> upcoming(int max) {
        List<String> out = new ArrayList<>();
        long now = today();
        String plan = field("date");
        if (!plan.isEmpty()) out.add("Date planned: " + plan + " ♥");
        if (field("engaged").equals("true") && field("wed").isEmpty()) out.add("💍 Engaged!");
        for (long d = now; d < now + GameCalendar.DAYS_PER_YEAR && out.size() < max; d++) {
            String ev = events(d);
            if (ev == null) continue;
            long in = d - now;
            out.add((in == 0 ? "Today" : in == 1 ? "Tomorrow" : "In " + in + " days") + ": " + ev);
        }
        if (PhoneData.calendar.isEmpty()) out.add("(she fills this in when she's around~)");
        return out;
    }
}
