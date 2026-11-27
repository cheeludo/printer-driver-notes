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
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Her saved outfits (up to 80), sorted Morning, Afternoon, Swimwear, Cold, Date, Anytime, then by name.
 * She changes into Morning and Afternoon ones by herself, wears a Swimwear one in the water, a Cold one in the cold,
 * and a Date one on dates. Swimwear and Cold outfits never replace her everyday clothes.
 */
@Environment(EnvType.CLIENT)
public class OutfitsScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE, DIM = 0xFF8E7F94;
    private static final List<String> TIMES = GirlFriendEntity.Outfit.TIMES;
    private static final String[] TIME_NAMES = {"Morning", "Afternoon", "Swimwear", "Cold", "Sleep", "Date", "Anytime"};

    private static int filter = -1; // -1 = all
    private static int page;
    private static int newTime = 5;

    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private int left, top, w, h;
    private EditBox name;
    private String typed = "";
    private List<GirlFriendEntity.Outfit> seen = List.of();
    private int confirmDelete = -1;
    private final List<Row> rows = new ArrayList<>();

    private record Row(int index, GirlFriendEntity.Outfit outfit, int y, boolean header, String label) {
    }

    public OutfitsScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Outfits"));
        this.girlfriend = girlfriend;
        this.parent = parent;
    }

    private static String timeName(String time) {
        int i = TIMES.indexOf(time);
        return TIME_NAMES[i < 0 ? TIME_NAMES.length - 1 : i];
    }

    private void send(String action, String arg) {
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), action, arg));
    }

    @Override
    protected void init() {
        w = Math.min(width - 8, 420);
        h = Math.min(height - 8, 270);
        left = (width - w) / 2;
        top = (height - h) / 2;
        seen = girlfriend.outfitList();
        rows.clear();

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + w - 46, top + 4, 40, 14).build());

        // filter tabs
        int x = left + 6;
        for (int i = -1; i < TIMES.size(); i++) {
            int idx = i;
            String label = i < 0 ? "All" : TIME_NAMES[i];
            int bw = font.width(label) + 10;
            Button b = Button.builder(Component.literal(label), btn -> {
                filter = idx;
                page = 0;
                if (idx >= 0) newTime = idx;
                rebuildWidgets();
            }).bounds(x, top + 22, bw, 14).build();
            b.active = filter != i;
            addRenderableWidget(b);
            x += bw + 2;
        }

        // save what she's wearing
        int sy = top + 40;
        name = addRenderableWidget(new EditBox(font, left + 6, sy, w - 6 - 160, 16, Component.literal("Name")));
        name.setMaxLength(24);
        name.setHint(Component.literal("Name it: Cozy Sunday, Farm Day..."));
        name.setValue(typed);
        name.setResponder(v -> typed = v);
        addRenderableWidget(Button.builder(Component.literal(TIME_NAMES[newTime]), b -> {
            newTime = (newTime + 1) % TIMES.size();
            rebuildWidgets();
        }).bounds(left + w - 152, sy, 70, 16).build());
        Button save = Button.builder(Component.literal("Save outfit"), b -> {
            send("outfit_save", TIMES.get(newTime) + "|" + typed.trim());
            typed = "";
            name.setValue("");
        }).bounds(left + w - 80, sy, 74, 16).build();
        save.active = seen.size() < GirlFriendEntity.MAX_OUTFITS;
        addRenderableWidget(save);

        // the list, sorted by time then name
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < seen.size(); i++) if (filter < 0 || seen.get(i).time().equals(TIMES.get(filter))) order.add(i);
        order.sort((a, b) -> {
            int c = Integer.compare(TIMES.indexOf(seen.get(a).time()), TIMES.indexOf(seen.get(b).time()));
            return c != 0 ? c : seen.get(a).name().compareToIgnoreCase(seen.get(b).name());
        });
        int listTop = sy + 22, listBottom = top + h - 22;
        int perPage = Math.max(1, (listBottom - listTop) / 18);
        // headers take a row too: lay out into pages
        List<List<Row>> pages = new ArrayList<>();
        List<Row> cur = new ArrayList<>();
        String lastTime = null;
        int y = listTop;
        for (int idx : order) {
            GirlFriendEntity.Outfit o = seen.get(idx);
            boolean needHeader = filter < 0 && !o.time().equals(lastTime);
            int need = needHeader ? 2 : 1;
            if (cur.size() + need > perPage) {
                pages.add(cur);
                cur = new ArrayList<>();
                y = listTop;
                needHeader = filter < 0;
            }
            if (needHeader) {
                cur.add(new Row(-1, null, y, true, timeName(o.time())));
                y += 18;
            }
            cur.add(new Row(idx, o, y, false, o.name()));
            y += 18;
            lastTime = o.time();
        }
        if (!cur.isEmpty()) pages.add(cur);
        page = Math.max(0, Math.min(page, pages.size() - 1));
        if (!pages.isEmpty()) {
            for (Row r : pages.get(page)) {
                rows.add(r);
                if (r.header()) continue;
                int idx = r.index();
                int ry = r.y();
                int bx = left + w - 6;
                bx -= 38;
                Button del = Button.builder(Component.literal(confirmDelete == idx ? "Sure?" : "✕"), b -> {
                    if (confirmDelete == idx) {
                        send("outfit_edit", idx + "|delete");
                        confirmDelete = -1;
                    } else {
                        confirmDelete = idx;
                        rebuildWidgets();
                    }
                }).bounds(bx, ry, 38, 16).build();
                addRenderableWidget(del);
                bx -= 50;
                addRenderableWidget(Button.builder(Component.literal("Update"), b -> send("outfit_edit", idx + "|update")).bounds(bx, ry, 48, 16).build());
                bx -= 50;
                Button ren = Button.builder(Component.literal("Rename"), b -> {
                    send("outfit_edit", idx + "|rename|" + typed.trim());
                    typed = "";
                    name.setValue("");
                }).bounds(bx, ry, 48, 16).build();
                ren.active = !typed.isBlank();
                addRenderableWidget(ren);
                bx -= 64;
                addRenderableWidget(Button.builder(Component.literal(timeName(r.outfit().time())), b -> {
                    int t = (TIMES.indexOf(r.outfit().time()) + 1) % TIMES.size();
                    send("outfit_edit", idx + "|time|" + TIMES.get(t));
                }).bounds(bx, ry, 62, 16).build());
                bx -= 40;
                addRenderableWidget(Button.builder(Component.literal("Wear"), b -> send("outfit_wear", String.valueOf(idx))).bounds(bx, ry, 38, 16).build());
            }
        }
        int pages0 = Math.max(1, pages.size());
        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            rebuildWidgets();
        }).bounds(left + 6, top + h - 20, 20, 14).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(left + w - 26, top + h - 20, 20, 14).build();
        next.active = page < pages0 - 1;
        addRenderableWidget(next);
        pageText = seen.isEmpty() ? "Dress her up, then name it and press Save outfit." : "Page " + (page + 1) + " / " + pages0;
    }

    private String pageText = "";

    @Override
    public void tick() {
        super.tick();
        if (!girlfriend.outfitList().equals(seen)) rebuildWidgets(); // the server applied a change
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + w + 1, top + h + 1, PINK);
        graphics.fill(left, top, left + w, top + h, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ " + girlfriend.getDisplayNameForChat() + "'s Outfits  (" + seen.size() + "/" + GirlFriendEntity.MAX_OUTFITS + ")", left + 6, top + 7, PINK, true);
        int nameRight = left + w - 6 - 38 - 50 - 50 - 64 - 40 - 6;
        for (Row r : rows) {
            if (r.header()) {
                String hint = switch (r.label()) {
                    case "Morning" -> "  she changes into one of these each morning";
                    case "Afternoon" -> "  ...and one of these each afternoon";
                    case "Swimwear" -> "  worn in the water (her everyday clothes stay put)";
                    case "Cold" -> "  worn in snow and cold weather";
                    case "Sleep" -> "  worn in bed";
                    case "Date" -> "  worn on dates";
                    default -> "  used when nothing else fits";
                };
                graphics.text(font, r.label(), left + 8, r.y() + 4, PINK, false);
                graphics.text(font, font.plainSubstrByWidth(hint, w - 20 - font.width(r.label())), left + 8 + font.width(r.label()), r.y() + 4, DIM, false);
            } else {
                graphics.text(font, font.plainSubstrByWidth(r.label(), nameRight - left - 12), left + 12, r.y() + 4, TEXT, false);
            }
        }
        graphics.text(font, pageText, left + (w - font.width(pageText)) / 2, top + h - 17, MUTED, false);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
