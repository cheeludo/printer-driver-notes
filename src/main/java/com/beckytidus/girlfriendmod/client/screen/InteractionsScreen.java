package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Things to do together, in tabs (Love / Fun / Furniture / Mine). Mine holds scenes made in the Cuddle Animation Studio. The Furniture tab only shows scenes whose furniture is nearby.
 * Fits any screen size: the list pages instead of running off the bottom.
 */
@Environment(EnvType.CLIENT)
public class InteractionsScreen extends Screen {
    private static final String[] TABS = {"love", "fun", "furniture", "mine"};
    private static final String[] TAB_LABELS = {"♥ Love", "★ Fun", "⌂ Furniture", "✎ Mine"};
    private static final int MINE = 3;
    private static final int PINK = 0xFFFF7EB6;
    private static final int TEXT = 0xFFEDE3F0;
    private static final int MUTED = 0xFFA99BB0;
    private static int tab;
    /** What you typed in the search box (kept while the menu is open), and the last scene you started. */
    private static String query = "";
    private static String lastId;
    /** Your favourite scenes (right-click one to star it): they come first, with a ★. Remembered on this computer. */
    public static final java.util.Set<String> FAVORITES = new java.util.LinkedHashSet<>();
    private net.minecraft.client.gui.components.EditBox search;

    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private final List<InteractionDef> defs = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private int page, perPage, panelW, panelH, left, top;
    private int seenVersion;
    private boolean removing;
    private String status;

    public InteractionsScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Interactions"));
        this.girlfriend = girlfriend;
        this.parent = parent;
    }

    private boolean nearby(InteractionDef def) {
        if (def.anchor == null || minecraft == null || minecraft.level == null || minecraft.player == null) return true;
        BlockPos c = minecraft.player.blockPosition();
        int r = Math.min(8, def.anchor.range + 2);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 2, r))) {
            if (BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(p).getBlock()).toString().equals(def.anchor.block)) return true;
        }
        return false;
    }

    private void collect() {
        defs.clear();
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        GirlfriendContent.interactions().values().stream()
            .filter(d -> d.showInMenu && (q.isEmpty()
                ? d.category.equals(TABS[tab]) && (!TABS[tab].equals("furniture") || nearby(d))
                // searching looks through every tab (furniture scenes only if that furniture is near you)
                : (d.name.toLowerCase(java.util.Locale.ROOT).contains(q) || (d.description != null && d.description.toLowerCase(java.util.Locale.ROOT).contains(q)))
                    && (!d.category.equals("furniture") || nearby(d))))
            .sorted(Comparator.<InteractionDef>comparingInt(d -> FAVORITES.contains(d.id) ? 0 : 1).thenComparingInt(d -> d.menuOrder).thenComparing(d -> d.name))
            .forEach(defs::add);
    }

    @Override
    protected void init() {
        panelW = Math.min(320, width - 12);
        panelH = Math.min(230, height - 12);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        seenVersion = GirlfriendContent.version();
        if (tab != MINE) removing = false;
        collect();
        int rows = Math.max(1, (panelH - 46 - 58) / 22);
        perPage = rows * 2;
        int pages = Math.max(1, (defs.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        // search (top right) and "Again" (the last scene you started, one click)
        search = new net.minecraft.client.gui.components.EditBox(font, left + panelW - 120, top + 3, 110, 14, Component.literal("Search"));
        search.setHint(Component.literal("🔍 Search..."));
        search.setValue(query);
        search.setResponder(v -> {
            if (v.equals(query)) return;
            query = v;
            page = 0;
            String keep = v;
            rebuildWidgets();
            search.setValue(keep);
            setFocused(search);
            search.setFocused(true);
        });
        addRenderableWidget(search);
        if (!query.isEmpty()) setInitialFocus(search);
        int tw = (panelW - 20) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            Button t = addRenderableWidget(Button.builder(Component.literal(TAB_LABELS[i]), b -> { tab = idx; page = 0; rebuildWidgets(); })
                .bounds(left + 10 + i * tw, top + 20, tw - 2, 16).build());
            t.active = i != tab;
        }
        buttons.clear();
        int start = page * perPage, bw = (panelW - 24) / 2;
        for (int i = 0; i < perPage && start + i < defs.size(); i++) {
            InteractionDef def = defs.get(start + i);
            Button b = Button.builder(Component.literal(removing ? "✕ " + def.name : (FAVORITES.contains(def.id) ? "★ " : "") + def.name), btn -> start(def))
                .bounds(left + 10 + (i % 2) * (bw + 4), top + 42 + (i / 2) * 22, bw, 20).build();
            b.active = removing || lockReason(def) == null;
            buttons.add(addRenderableWidget(b));
        }
        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> flip(-1)).bounds(left + 10, top + panelH - 24, 20, 18).build());
        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> flip(1)).bounds(left + 34, top + panelH - 24, 20, 18).build());
        prev.active = page > 0;
        next.active = page < pages - 1;
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> minecraft.gui.setScreen(parent)).bounds(left + panelW - 60, top + panelH - 24, 50, 18).build());
        InteractionDef again = lastId == null ? null : GirlfriendContent.interactions().get(lastId);
        if (again != null && tab != MINE) {
            Button ag = addRenderableWidget(Button.builder(Component.literal("↻"), b -> start(again))
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Again: " + again.name))).bounds(left + panelW - 82, top + panelH - 24, 20, 18).build());
            ag.active = lockReason(again) == null;
        }
        if (tab == MINE) {
            int cw = (panelW - 58 - 66) / 3;
            addRenderableWidget(Button.builder(Component.literal("Import ⇩"), b -> {
                status = StudioClient.importClipboard(girlfriend);
                if (status == null) minecraft.gui.setScreen(null);
            }).bounds(left + 58, top + panelH - 24, cw, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Open Studio"), b -> {
                String problem = StudioClient.openStudio();
                status = problem != null ? problem : "The studio opened in your browser. Make a scene, press \"Export to game\", then come back and press Import.";
            }).bounds(left + 58 + cw + 2, top + panelH - 24, cw, 18).build());
            Button rm = addRenderableWidget(Button.builder(Component.literal(removing ? "Done" : "Remove"), b -> {
                removing = !removing;
                status = removing ? "Click a scene to delete it." : null;
                rebuildWidgets();
            }).bounds(left + 58 + 2 * (cw + 2), top + panelH - 24, cw, 18).build());
            rm.active = removing || !defs.isEmpty();
            return;
        }
        // walking hand in hand, carrying her, piggyback (press again to let go)
        int cw = (panelW - 58 - 66) / 3;
        String[] labels = {"Hands ♥", "Carry ♥", "Piggyback"};
        for (int i = 0; i < 3; i++) {
            int mode = i + 1;
            boolean on = girlfriend.getCloseness() == mode;
            addRenderableWidget(Button.builder(Component.literal(on ? "Let go" : labels[i]), b -> {
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "closeness", String.valueOf(mode)));
                minecraft.gui.setScreen(null);
            }).bounds(left + 58 + i * (cw + 2), top + panelH - 24, cw, 18).build());
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 1 && !removing) {
            // right-click a scene: star / unstar it
            int start = page * perPage;
            for (int i = 0; i < buttons.size(); i++) {
                Button b = buttons.get(i);
                if (!b.isMouseOver(event.x(), event.y())) continue;
                String id = defs.get(start + i).id;
                if (!FAVORITES.remove(id)) FAVORITES.add(id);
                SettingsScreen.saveLocalPublic();
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void flip(int d) {
        page += d;
        rebuildWidgets();
    }

    private String lockReason(InteractionDef def) {
        if (girlfriend.isSulking() && !def.allowWhileSulking) return "She's upset. Say sorry first~";
        if (!girlfriend.getRelationshipTier().atLeast(def.minTier)) return "Unlocks at " + def.minTier.title;
        if (girlfriend.getMoodLevel() < def.minMood) return "Needs mood " + def.minMood + "+";
        if (girlfriend.getAffection() < def.minAffection) return "Needs affection " + def.minAffection + "+";
        return null;
    }

    private void start(InteractionDef def) {
        if (removing) {
            StudioClient.remove(girlfriend, def.id);
            status = "Removing \"" + def.name + "\"...";
            return;
        }
        lastId = def.id;
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "interact", def.id));
        minecraft.gui.setScreen(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (!girlfriend.isAlive() || minecraft.player == null || girlfriend.distanceToSqr(minecraft.player) > 12 * 12) onClose();
        else if (GirlfriendContent.version() != seenVersion) {
            if (removing && status != null && status.startsWith("Removing")) status = "Removed. Click another scene, or press Done.";
            rebuildWidgets();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, PINK);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, font.plainSubstrByWidth("♥ Things to do with " + girlfriend.getDisplayNameForChat(), panelW - 136), left + 10, top + 7, PINK, true);
        if (defs.isEmpty()) {
            graphics.text(font, !query.isBlank() ? "Nothing matches \"" + query.trim() + "\"" : TABS[tab].equals("furniture") ? "No furniture nearby~ stand close to a couch, bed, tub..." : tab == MINE ? "No scenes of your own yet." : "Nothing here yet!", left + 10, top + 48, MUTED, false);
        }
        int start = page * perPage;
        String info = TABS[tab].equals("furniture") ? "Only furniture near you is shown."
            : tab == MINE ? (status != null ? status : "Make your own scenes in the studio (Open Studio). Press \"Export to game\" there, then Import here.")
            : "Hover over something to see what it is. Right-click to ★ a favourite.";
        boolean locked = false;
        for (int i = 0; i < buttons.size(); i++) {
            if (!buttons.get(i).isHovered()) continue;
            InteractionDef def = defs.get(start + i);
            String lock = lockReason(def);
            if (removing) {
                info = "Delete \"" + def.name + "\"?";
                locked = true;
                continue;
            }
            info = lock != null ? lock : def.description;
            locked = lock != null;
        }
        int y = top + panelH - 56;
        for (String line : ScreenText.wrap(font, info, panelW - 20)) {
            if (y > top + panelH - 28) break;
            graphics.text(font, line, left + 10, y, locked ? 0xFFFFB0B0 : TEXT, false);
            y += 10;
        }
    }

    /** Test hook: the Mine tab's scene names as shown. */
    public List<String> testMine() {
        tab = MINE;
        rebuildWidgets();
        List<String> out = new ArrayList<>();
        for (InteractionDef d : defs) out.add(d.name);
        return out;
    }

    /** Test hook: search and list what shows. */
    public List<String> testSearch(String q) {
        query = q;
        rebuildWidgets();
        List<String> out = new ArrayList<>();
        for (InteractionDef d : defs) out.add(d.name);
        return out;
    }

    /** Test hook: star the last scene of this tab; is it first now? (unstarred again afterwards) */
    public boolean testStarMovesFirst() {
        query = "";
        rebuildWidgets();
        if (defs.size() < 2) return false;
        String id = defs.get(defs.size() - 1).id;
        FAVORITES.add(id);
        rebuildWidgets();
        boolean first = defs.get(0).id.equals(id);
        FAVORITES.remove(id);
        rebuildWidgets();
        return first;
    }

    public String testStatus() {
        return status;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
