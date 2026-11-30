package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * "Start from": pick a piece to copy into the clothes designer, sorted just like the wardrobe
 * (tabs: Tops, Bottoms... then shelves inside each tab).
 */
@Environment(EnvType.CLIENT)
public class StartFromScreen extends Screen {
    private static final int W = 360, H = 220, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    private static int groupTab = 0, page = 0;
    private static String shelf = "";
    private final Screen parent;
    private final Consumer<ClothingDef> picked;
    private int left, top;
    private String pageLabel = "";

    public StartFromScreen(Screen parent, Consumer<ClothingDef> picked) {
        super(Component.literal("Start from..."));
        this.parent = parent;
        this.picked = picked;
    }

    private static List<ClothingDef> catalog() {
        List<ClothingDef> out = new ArrayList<>(GirlfriendContent.clothes().values());
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int y = top + 22;
        int tabs = ClothingDef.GROUPS.size();
        int tw = (W - 16 - (tabs - 1) * 2) / tabs;
        for (int i = 0; i < tabs; i++) {
            int idx = i;
            String label = ClothingDef.GROUPS.get(i);
            if (font.width(label) > tw - 6) label = switch (label) {
                case "Accessories" -> "Extras";
                case "Full Body" -> "Dresses";
                default -> font.plainSubstrByWidth(label, tw - 6);
            };
            Button b = Button.builder(Component.literal(label), x -> {
                groupTab = idx;
                shelf = "";
                page = 0;
                rebuildWidgets();
            }).bounds(left + 8 + i * (tw + 2), y, tw, 14).build();
            b.active = groupTab != i;
            addRenderableWidget(b);
        }
        String group = ClothingDef.GROUPS.get(groupTab);
        Set<String> shelves = new LinkedHashSet<>();
        for (ClothingDef d : catalog()) if (d.group().equals(group)) shelves.add(d.shelf());
        if (!shelf.isEmpty() && !shelves.contains(shelf)) shelf = "";
        y += 17;
        int sx = left + 8;
        List<String> chips = new ArrayList<>();
        chips.add("");
        chips.addAll(shelves);
        for (String sh : chips) {
            String label = sh.isEmpty() ? "All" : sh;
            int bw = font.width(label) + 8;
            if (sx + bw > left + W - 8) {
                sx = left + 8;
                y += 13;
            }
            Button b = Button.builder(Component.literal(label), x -> {
                shelf = sh;
                page = 0;
                rebuildWidgets();
            }).bounds(sx, y, bw, 12).build();
            b.active = !shelf.equals(sh);
            addRenderableWidget(b);
            sx += bw + 2;
        }
        y += 16;
        List<ClothingDef> shown = new ArrayList<>();
        for (ClothingDef d : catalog()) if (d.group().equals(group) && (shelf.isEmpty() || d.shelf().equals(shelf))) shown.add(d);
        int listBottom = top + H - 30;
        int cols = 3, rows = Math.max(1, (listBottom - y) / 14), perPage = rows * cols;
        int pages = Math.max(1, (shown.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int cw = (W - 16 - (cols - 1) * 2) / cols;
        for (int i = 0; i < perPage; i++) {
            int n = page * perPage + i;
            if (n >= shown.size()) break;
            ClothingDef d = shown.get(n);
            addRenderableWidget(Button.builder(Component.literal(d.name), b -> {
                picked.accept(d);
                minecraft.gui.setScreen(parent);
            }).bounds(left + 8 + (i % cols) * (cw + 2), y + (i / cols) * 14, cw, 13).build());
        }
        int py = top + H - 26;
        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            rebuildWidgets();
        }).bounds(left + 8, py, 20, 18).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(left + 32, py, 20, 18).build();
        next.active = page < pages - 1;
        addRenderableWidget(next);
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(left + W - 78, py, 70, 18).build());
        pageLabel = "Page " + (page + 1) + " / " + pages + "  ·  " + shown.size() + " pieces";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, "♥ Start from...", left + 8, top + 8, TEXT, true);
        g.text(font, pageLabel, left + 58, top + H - 21, MUTED, false);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
