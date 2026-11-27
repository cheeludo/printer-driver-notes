package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Turns GUIDE.md (bundled in the jar) into book pages for the Girlfriend Guide item. */
@Environment(EnvType.CLIENT)
public final class GuideBook {
    private static List<Component> cache;

    private GuideBook() {
    }

    public static List<Component> pages() {
        if (cache != null) return cache;
        List<String> lines = new ArrayList<>();
        try (InputStream in = GuideBook.class.getResourceAsStream("/girlfriend-mod-content/BOOK.md")) {
            if (in != null) for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) lines.add(l);
        } catch (Exception ignored) {
        }
        List<Component> pages = new ArrayList<>();
        pages.add(Component.literal("\n\n   ♥ Girlfriend Guide ♥\n\n  A quick look at what you can do together.\n\n  (flip the pages~)"));
        StringBuilder page = new StringBuilder();
        for (String raw : lines) {
            String l = raw.strip();
            if (l.startsWith("|---") || l.startsWith("| ---") || l.startsWith("```")) continue;
            boolean heading = l.startsWith("#");
            l = l.replaceAll("^#+\\s*", "").replace("**", "").replace("`", "").replaceAll("\\[(.*?)\\]\\(.*?\\)", "$1");
            if (l.startsWith("|")) {
                String[] cells = l.substring(1).split("\\|");
                StringBuilder row = new StringBuilder("• ");
                for (int i = 0; i < cells.length; i++) {
                    String c = cells[i].strip();
                    if (c.isEmpty()) continue;
                    if (row.length() > 2) row.append(" — ");
                    row.append(c);
                }
                l = row.toString();
            } else if (l.startsWith("* ") || l.startsWith("- ")) l = "• " + l.substring(2);
            if (heading && page.length() > 0) {
                pages.add(Component.literal(page.toString().strip()));
                page.setLength(0);
            }
            if (l.isEmpty()) {
                if (page.length() > 0 && !page.toString().endsWith("\n\n")) page.append('\n');
                continue;
            }
            // long lines get split across pages
            while (!l.isEmpty()) {
                int room = 230 - page.length();
                if (room < 40) {
                    pages.add(Component.literal(page.toString().strip()));
                    page.setLength(0);
                    room = 230;
                }
                if (l.length() <= room) {
                    page.append(heading ? "§d" + l + "§r\n\n" : l + "\n");
                    l = "";
                } else {
                    int cut = l.lastIndexOf(' ', room);
                    if (cut < 20) cut = room;
                    page.append(l, 0, cut).append('\n');
                    l = l.substring(cut).strip();
                }
            }
        }
        if (page.length() > 0) pages.add(Component.literal(page.toString().strip()));
        cache = pages;
        return pages;
    }
}
