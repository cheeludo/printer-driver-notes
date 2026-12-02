package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Her wardrobe, Sims "Create a Sim" style: outfit categories (Everyday, Sleep, Cold, Swim) across the top,
 * clothing tabs and shelves (Tops → Sweaters &amp; Hoodies...), every piece unlocked, colours and patterns
 * applied live. Nothing goes through anyone's inventory.
 */
@Environment(EnvType.CLIENT)
public class DressUpScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2;
    private static final int TEXT = 0xFFF3E8F5;
    private static final int MUTED = 0xFFB8A9BE;
    private static final int SW = 10;
    private static final Identifier MANNEQUIN = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/girlfriend_base.png");
    private static final String[] OUTFITS = {"Everyday", "Sleep", "Cold", "Swim"};
    /** Wardrobe slot each tab edits in the Everyday outfit. */
    private static final int[] GROUP_SLOT = {0, 1, 5, 2, 3, 4, -1};
    /** On the Special tab: the slot of the special piece picked last (a skirt is a bottom, a dress is full body). */
    private static int specialSlot = 1;

    // remembered between openings
    private static int outfitTab = 0, groupTab = 0, page = 0;
    private static String shelf = "";
    /** Typed in the search box: looks through every tab. */
    private static String search = "";
    private net.minecraft.client.gui.components.EditBox searchBox;
    private static boolean back;

    private final GirlFriendEntity gf;
    private final Screen parent;
    private Clothing.Piece[] pieces;
    private int left, top, w, h, s;
    private int midX, midW, colorY, patternY;
    private final List<ClothingDef> shown = new ArrayList<>();

    private static final String FAV = "♥ Favorites";
    private static Set<String> favorites;

    private static java.nio.file.Path favFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod").resolve("favorites.txt");
    }

    private static Set<String> favorites() {
        if (favorites == null) {
            favorites = new LinkedHashSet<>();
            try {
                if (java.nio.file.Files.exists(favFile())) for (String l : java.nio.file.Files.readAllLines(favFile())) if (!l.isBlank()) favorites.add(l.trim());
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("Couldn't read wardrobe favorites", e);
            }
        }
        return favorites;
    }

    private void toggleFavorite(String id) {
        if (!favorites().remove(id)) favorites().add(id);
        try {
            java.nio.file.Files.createDirectories(favFile().getParent());
            java.nio.file.Files.write(favFile(), favorites());
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("Couldn't save wardrobe favorites", e);
        }
        rebuildWidgets();
    }

    public DressUpScreen(GirlFriendEntity gf, Screen parent) {
        super(Component.literal("Wardrobe"));
        this.gf = gf;
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (pieces == null) pieces = gf.getWardrobePieces();
        w = Math.min(width - 8, 460);
        h = Math.min(height - 8, 270);
        left = (width - w) / 2;
        top = (height - h) / 2;
        s = Math.max(2, Math.min(5, (h - 90) / 32));
        int previewW = Math.max(16 * s + 8, 70);
        midX = left + previewW + 12;
        midW = left + w - 6 - midX;

        // outfit categories + done
        int bx = left + w - 6 - 40;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(bx, top + 4, 40, 14).build());
        bx -= 52;
        addRenderableWidget(Button.builder(Component.literal("Outfits"), b -> minecraft.gui.setScreen(new OutfitsScreen(gf, this))).bounds(bx, top + 4, 50, 14).build());
        // what she wears in bed, in the cold and swimming is chosen in Outfits (save a look as Sleep, Cold or Swimwear)
        outfitTab = 0;
        bx -= 72;
        addRenderableWidget(Button.builder(Component.literal("Surprise me"), b -> surpriseMe())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("A random outfit: top, bottom, socks and shoes"))).bounds(bx, top + 4, 70, 14).build());
        int searchX = left + font.width("♥ " + gf.getDisplayNameForChat() + "'s Wardrobe") + 14;
        int searchW = Math.max(50, bx - 4 - searchX);
        searchBox = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, searchX, top + 4, searchW, 14, Component.literal("Search")));
        searchBox.setHint(Component.literal("Search all clothes..."));
        searchBox.setValue(search);
        searchBox.setResponder(v -> {
            if (v.equals(search)) return;
            search = v;
            page = 0;
            rebuildWidgets();
            if (searchBox != null) {
                setFocused(searchBox);
                searchBox.setFocused(true);
                searchBox.moveCursorToEnd(false);
            }
        });

        // preview controls
        addRenderableWidget(Button.builder(Component.literal("Flip"), b -> HerPreview.flip())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Turn her around (or drag her)"))).bounds(left + 6, top + 22 + 32 * s + 10, 24, 14).build());
        int slot = editSlot();
        Button off = Button.builder(Component.literal("Take off"), b -> set(slot, null)).bounds(left + 32, top + 22 + 32 * s + 10, Math.max(40, previewW - 26), 14).build();
        off.active = pieces[slot] != null;
        addRenderableWidget(off);

        // clothing tabs
        int y = top + 22;
        int tabs = ClothingDef.GROUPS.size();
        tabsShown.clear();
        // each tab as wide as its name needs, the spare room shared out (so "Dresses" never gets cut short)
        String[] labels = new String[tabs];
        int need = 0;
        for (int i = 0; i < tabs; i++) {
            String l = ClothingDef.GROUPS.get(i);
            labels[i] = switch (l) {
                case "Accessories" -> "Extras";
                case "Full Body" -> "Dresses";
                default -> l;
            };
            need += font.width(labels[i]) + 8;
        }
        int spare = Math.max(0, midW - (tabs - 1) * 2 - need);
        int tx = midX;
        for (int i = 0; i < tabs; i++) {
            int idx = i;
            int tw = font.width(labels[i]) + 8 + spare / tabs;
            String tabLabel = labels[i];
            if (spare == 0) {
                // a narrow window: equal tabs, names cut to fit
                tw = (midW - (tabs - 1) * 2) / tabs;
                if (font.width(tabLabel) > tw - 6) tabLabel = font.plainSubstrByWidth(tabLabel, tw - 6);
            }
            Button b = Button.builder(Component.literal(tabLabel), x -> {
                groupTab = idx;
                shelf = "";
                page = 0;
                rebuildWidgets();
            }).bounds(tx, y, tw, 14).build();
            tabsShown.add(tabLabel + (font.width(tabLabel) > tw - 4 || !tabLabel.equals(labels[i]) ? "(cut)" : ""));
            tx += tw + 2;
            b.active = groupTab != i;
            addRenderableWidget(b);
        }

        // shelves of this tab
        String group = ClothingDef.GROUPS.get(groupTab);
        Set<String> shelves = new LinkedHashSet<>();
        shelves.add(FAV);
        for (ClothingDef d : catalog()) if (d.group().equals(group)) shelves.add(d.shelf());
        if (!shelf.isEmpty() && !shelves.contains(shelf)) shelf = "";
        y += 17;
        int sx = midX;
        List<String> chips = new ArrayList<>();
        chips.add("");
        chips.addAll(shelves);
        for (String sh : chips) {
            String label = sh.isEmpty() ? "All" : sh;
            int bw = font.width(label) + 8;
            if (sx + bw > midX + midW) {
                sx = midX;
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

        // colours and patterns along the bottom
        patternY = top + h - 6 - 14;
        colorY = patternY - 4 - 2 * (SW + 1);
        int half = midW / 2;
        for (int k = 0; k < 2; k++) {
            boolean second = k == 1;
            int x0 = midX + k * half;
            for (int i = 0; i < Clothing.COLORS.length; i++) {
                int c = Clothing.COLORS[i];
                addRenderableWidget(Button.builder(Component.empty(), b -> recolor(second, c))
                    .bounds(x0 + (i % 13) * (SW + 1), colorY + (i / 13) * (SW + 1), SW, SW).build());
            }
        }
        for (int i = 0; i < Clothing.PATTERNS.size(); i++) {
            String p = Clothing.PATTERNS.get(i);
            int step = Math.max(12, Math.min(22, (midW - 52) / Clothing.PATTERNS.size()));
            Button b = Button.builder(Component.literal(patternLabel(p)), x -> repattern(p)).bounds(midX + 52 + i * step, patternY, step - 2, 14).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(p.equals("latex") ? "Latex: glossy and skin-tight" : p.equals("metallic") ? "Metallic: polished like gold or chrome (pick gold, grey or pink)" : p.equals("sequins") ? "Sequins: sparkly" : p.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + p.substring(1)))).build();
            b.active = pieces[slot] != null && !pieces[slot].pattern().equals(p);
            addRenderableWidget(b);
        }

        // the pieces
        shown.clear();
        String q = search.trim().toLowerCase(java.util.Locale.ROOT);
        for (ClothingDef d : catalog()) {
            if (!q.isEmpty()) {
                if ((d.name + " " + d.shelf() + " " + String.join(" ", d.tags)).toLowerCase(java.util.Locale.ROOT).contains(q)) shown.add(d);
                continue;
            }
            if (!d.group().equals(group)) continue;
            if (shelf.equals(FAV) ? favorites().contains(d.id) : shelf.isEmpty() || d.shelf().equals(shelf)) shown.add(d);
        }
        int listBottom = colorY - 12 - 16;
        int cols = midW >= 300 ? 3 : 2;
        if (listBottom - y < 3 * 14) y = Math.max(top + 22 + 17, listBottom - 3 * 14); // lots of shelf chips: keep 3 rows of clothes
        int rows = Math.max(1, (listBottom - y) / 14);
        int perPage = rows * cols;
        int pages = Math.max(1, (shown.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int cw = (midW - (cols - 1) * 2) / cols;
        for (int i = 0; i < perPage; i++) {
            int n = page * perPage + i;
            if (n >= shown.size()) break;
            ClothingDef d = shown.get(n);
            int ds = d.slotIndex();
            boolean worn = ds >= 0 && pieces[ds] != null && pieces[ds].template().equals(d.id);
            int bx0 = midX + (i % cols) * (cw + 2), by0 = y + (i / cols) * 14;
            String label = worn ? "✔ " + d.name : d.name;
            if (font.width(label) > cw - 22) label = font.plainSubstrByWidth(label, cw - 22 - font.width("…")) + "…"; // fit the name instead of clipping both ends
            Button piece = Button.builder(Component.literal(label), b -> pick(d)).bounds(bx0, by0, cw - 14, 13)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(d.name + "\n" + (worn ? "Wearing it: click to take it off" : d.group() + " · " + d.shelf())))).build();
            addRenderableWidget(piece);
            boolean fav = favorites().contains(d.id);
            addRenderableWidget(Button.builder(Component.literal(fav ? "♥" : "♡").withColor(fav ? 0xFF7AB8 : 0xAAAAAA), b -> toggleFavorite(d.id))
                .bounds(bx0 + cw - 13, by0, 13, 13).build());
        }
        int py = listBottom + 2;
        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            rebuildWidgets();
        }).bounds(midX, py, 20, 14).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(midX + midW - 20, py, 20, 14).build();
        next.active = page < pages - 1;
        addRenderableWidget(next);
        pageLabel = "Page " + (page + 1) + " / " + pages + "  ·  " + shown.size() + " pieces";
        pageY = py + 3;
    }

    private String pageLabel = "";
    private int pageY;

    private static List<ClothingDef> catalog() {
        List<ClothingDef> out = new ArrayList<>();
        for (ClothingDef d : GirlfriendContent.clothes().values()) if (d.inWardrobe()) out.add(d);
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** The slot being edited: in Everyday it follows the tab; Sleep, Cold and Swim are one piece each. */
    private int editSlot() {
        if (outfitTab != 0) return 5 + outfitTab;
        return GROUP_SLOT[groupTab] >= 0 ? GROUP_SLOT[groupTab] : specialSlot;
    }

    private void pick(ClothingDef d) {
        int slot = outfitTab == 0 ? d.slotIndex() : 5 + outfitTab;
        if (slot < 0) return;
        int g = ClothingDef.GROUPS.indexOf(d.group());
        if (g >= 0 && g != groupTab) groupTab = g; // colours and "Take off" follow what you just picked
        if (GROUP_SLOT[Math.max(0, g)] < 0) specialSlot = slot;
        Clothing.Piece old = pieces[slot];
        if (old != null && old.template().equals(d.id)) {
            set(slot, null); // clicking what she's wearing takes it off
            return;
        }
        set(slot, new Clothing.Piece(d.id, d.defaultColor, old != null ? old.color2() : 0xFFFFFF, "solid"));
        if (outfitTab == 0 && (slot == 0 || slot == 1) && pieces[5] != null) set(5, null); // a top or bottom replaces a full-body outfit
    }

    /** A random everyday outfit: a top and bottom (or a full-body piece), socks and shoes, in random colours. */
    private void surpriseMe() {
        java.util.Random r = new java.util.Random();
        java.util.Map<Integer, List<ClothingDef>> bySlot = new java.util.HashMap<>();
        for (ClothingDef d : catalog()) bySlot.computeIfAbsent(d.slotIndex(), k -> new ArrayList<>()).add(d);
        boolean dress = r.nextInt(3) == 0 && bySlot.containsKey(5);
        int[] slots = dress ? new int[]{5, 2, 3} : new int[]{0, 1, 2, 3};
        if (!dress && pieces[5] != null) set(5, null);
        if (dress) {
            if (pieces[0] != null) set(0, null);
            if (pieces[1] != null) set(1, null);
        }
        for (int sl : slots) {
            List<ClothingDef> list = bySlot.get(sl);
            if (list == null || list.isEmpty()) continue;
            ClothingDef d = list.get(r.nextInt(list.size()));
            int c = r.nextInt(3) == 0 ? d.defaultColor : Clothing.COLORS[r.nextInt(Clothing.COLORS.length)];
            set(sl, new Clothing.Piece(d.id, c, 0xFFFFFF, "solid"));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= midX && mx <= midX + midW && sy != 0) {
            page = Math.max(0, page + (sy < 0 ? 1 : -1));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    /** Test hooks: what's listed, and picking the n-th listed piece. */
    public List<String> testListed() {
        List<String> out = new ArrayList<>();
        for (ClothingDef d : shown) out.add(d.id);
        return out;
    }

    /** For tests: the tab names as shown ("(cut)" after one that doesn't fit). */
    public final List<String> tabsShown = new ArrayList<>();

    /** Test hook: open a wardrobe tab by name ("Special"). */
    public void testTab(String group) {
        int i = ClothingDef.GROUPS.indexOf(group);
        if (i < 0) return;
        groupTab = i;
        shelf = "";
        search = "";
        page = 0;
        rebuildWidgets();
    }

    public void testPick(String id) {
        for (ClothingDef d : catalog()) if (d.id.equals(id)) pick(d);
    }

    public void testSearch(String q) {
        search = q;
        page = 0;
        rebuildWidgets();
    }

    public void testRecolor(int c) {
        recolor(false, c);
    }

    public void testSurprise() {
        surpriseMe();
    }

    public Clothing.Piece[] testPieces() {
        return pieces;
    }

    private void recolor(boolean second, int c) {
        int slot = editSlot();
        Clothing.Piece p = pieces[slot];
        if (p == null) return;
        set(slot, second ? new Clothing.Piece(p.template(), p.color(), c, p.pattern().equals("solid") ? "stripes" : p.pattern())
            : new Clothing.Piece(p.template(), c, p.color2(), p.pattern()));
    }

    private void repattern(String pattern) {
        int slot = editSlot();
        Clothing.Piece p = pieces[slot];
        if (p == null) return;
        set(slot, Clothing.withPattern(p, pattern)); // (leopard starts in tan and brown)
    }

    private void set(int slot, Clothing.Piece p) {
        pieces[slot] = p;
        ClientPlayNetworking.send(new GirlfriendActionPayload(gf.getId(), "dress", slot + "|" + (p == null ? "" : p.encode())));
        rebuildWidgets();
    }

    private static String patternLabel(String pattern) {
        return switch (pattern) {
            case "stripes" -> "≡";
            case "dots" -> "∴";
            case "plaid" -> "#";
            case "hearts" -> "♥";
            case "checker" -> "▦";
            case "gingham" -> "▤";
            case "leopard" -> "◎";
            case "zebra" -> "≈";
            case "stars" -> "✦";
            case "lace" -> "✕";
            case "floral" -> "❀";
            case "latex" -> "◆";
            case "metallic" -> "◈";
            case "sequins" -> "✧";
            default -> "▢";
        };
    }

    /** What she'd look like in the selected outfit category (same rules as the server). */
    private String previewSignature() {
        Clothing.Piece[] vis = new Clothing.Piece[6];
        System.arraycopy(pieces, 0, vis, 0, 6);
        if (vis[5] != null) {
            vis[0] = null;
            vis[1] = null;
        }
        Clothing.Piece over = outfitTab == 0 ? null : pieces[5 + outfitTab];
        if (over != null && over.def() != null) {
            if (outfitTab == 1) { vis[0] = null; vis[1] = null; vis[3] = null; vis[5] = null; }
            if (outfitTab == 3) { vis[0] = null; vis[1] = null; vis[2] = null; vis[3] = null; vis[5] = null; }
            int si = over.def().slotIndex();
            vis[si] = over;
            if (si == 5) { vis[0] = null; vis[1] = null; } else if (si == 0 || si == 1) vis[5] = null;
        }
        StringBuilder sig = new StringBuilder();
        for (int i : new int[]{2, 1, 0, 5, 3, 4}) {
            if (vis[i] == null || vis[i].def() == null) continue;
            if (!sig.isEmpty()) sig.append(';');
            sig.append(vis[i].encode());
        }
        return sig.toString();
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
        graphics.text(font, "♥ " + gf.getDisplayNameForChat() + "'s Wardrobe", left + 6, top + 7, PINK, true);

        // her, in 3D: drag to turn her around
        int px = left + 6, py = top + 22;
        graphics.fill(px, py, px + 16 * s + 8, py + 32 * s + 8, 0x40FFFFFF);
        HerPreview.draw(graphics, px, py, px + 16 * s + 8, py + 32 * s + 8, Math.round(32 * s / 2.3f), gf, previewSignature());

        int slot = editSlot();
        Clothing.Piece p = pieces[slot];
        int ty = top + 22 + 32 * s + 28;
        String editing = outfitTab == 0 ? ClothingDef.GROUPS.get(groupTab) : OUTFITS[outfitTab] + " (one piece)";
        graphics.text(font, font.plainSubstrByWidth(editing + ":", midX - left - 10), left + 6, ty, MUTED, false);
        graphics.text(font, font.plainSubstrByWidth(p == null ? "nothing" : Clothing.displayName(p), midX - left - 10), left + 6, ty + 10, TEXT, false);
        if (outfitTab != 0) {
            graphics.text(font, font.plainSubstrByWidth("Worn " + switch (outfitTab) {
                case 1 -> "in bed";
                case 2 -> "when it's cold";
                default -> "when swimming";
            }, midX - left - 10), left + 6, ty + 22, 0xFF8E7F94, false);
        }

        graphics.text(font, pageLabel, midX + (midW - font.width(pageLabel)) / 2, pageY, 0xFF8E7F94, false);
        int half = midW / 2;
        graphics.text(font, "Color", midX, colorY - 10, MUTED, false);
        boolean two = p != null && !p.pattern().equals("solid");
        graphics.text(font, "Pattern color", midX + half, colorY - 10, two ? MUTED : 0xFF6E6274, false);
        swatches(graphics, midX, p == null ? -1 : p.color());
        swatches(graphics, midX + half, p == null || !two ? -1 : p.color2());
        graphics.text(font, "Pattern", midX, patternY + 3, MUTED, false);
    }

    private void swatches(GuiGraphicsExtractor graphics, int x0, int picked) {
        for (int i = 0; i < Clothing.COLORS.length; i++) {
            int x = x0 + (i % 13) * (SW + 1), y = colorY + (i / 13) * (SW + 1);
            int c = Clothing.COLORS[i];
            if (c == picked) graphics.fill(x - 1, y - 1, x + SW + 1, y + SW + 1, 0xFFFFFFFF);
            graphics.fill(x + 1, y + 1, x + SW - 1, y + SW - 1, 0xFF000000 | c);
        }
    }

    /** Flat front (or back) view of her wearing the outfit. */
    private void mannequin(GuiGraphicsExtractor graphics, Identifier tex, int x, int y) {
        int[][] front = {
            {8, 8, 8, 8, 4, 0}, {40, 8, 8, 8, 4, 0},
            {20, 20, 8, 12, 4, 8}, {20, 36, 8, 12, 4, 8},
            {44, 20, 3, 12, 1, 8}, {44, 36, 3, 12, 1, 8},
            {36, 52, 3, 12, 12, 8}, {52, 52, 3, 12, 12, 8},
            {4, 20, 4, 12, 4, 20}, {4, 36, 4, 12, 4, 20},
            {20, 52, 4, 12, 8, 20}, {4, 52, 4, 12, 8, 20},
        };
        int[][] backView = {
            {24, 8, 8, 8, 4, 0}, {56, 8, 8, 8, 4, 0},
            {32, 20, 8, 12, 4, 8}, {32, 36, 8, 12, 4, 8},
            {51, 20, 3, 12, 12, 8}, {51, 36, 3, 12, 12, 8},
            {43, 52, 3, 12, 1, 8}, {59, 52, 3, 12, 1, 8},
            {12, 20, 4, 12, 8, 20}, {12, 36, 4, 12, 8, 20},
            {28, 52, 4, 12, 4, 20}, {12, 52, 4, 12, 4, 20},
        };
        graphics.fill(x - 4, y - 4, x + 16 * s + 4, y + 32 * s + 4, 0x40FFFFFF);
        for (int[] f : back ? backView : front) {
            int x0 = x + f[4] * s, y0 = y + f[5] * s;
            graphics.blit(tex, x0, y0, x0 + f[2] * s, y0 + f[3] * s, f[0] / 64f, (f[0] + f[2]) / 64f, f[1] / 64f, (f[1] + f[3]) / 64f);
        }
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
