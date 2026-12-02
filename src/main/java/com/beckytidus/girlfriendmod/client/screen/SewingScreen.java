package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.network.SewPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Sewing Table: pick a piece, colours and a pattern; see it on her; sew it from wool. */
@Environment(EnvType.CLIENT)
public class SewingScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2;
    private static final int TEXT = 0xFFF3E8F5;
    private static final int MUTED = 0xFFB8A9BE;
    private static final int W = 360, H = 236;
    private static final int SW = 11; // swatch size
    private static final Identifier MANNEQUIN = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/girlfriend_base.png");

    private static String lastTemplate;
    private static int lastColor = -1, lastColor2 = 0xFFFFFF;
    private static String lastPattern = "solid";

    private final List<ClothingDef> templates = new ArrayList<>();
    private final List<Button> templateButtons = new ArrayList<>();
    private final List<Button> patternButtons = new ArrayList<>();
    private ClothingDef template;
    private int color, color2;
    private String pattern;
    private boolean back;
    private int left, top;
    private int swatchX, swatch1Y, swatch2Y;
    private Button sewButton;

    public SewingScreen() {
        super(Component.literal("Sewing Table"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        templates.clear();
        templateButtons.clear();
        patternButtons.clear();
        for (String slot : List.of("top", "outfit", "bottom", "socks", "shoes", "accessory")) {
            for (ClothingDef d : GirlfriendContent.clothes().values()) if (d.slot.equals(slot)) templates.add(d);
        }
        if (templates.isEmpty()) return;
        template = templates.stream().filter(d -> d.id.equals(lastTemplate)).findFirst().orElse(templates.get(0));
        color = lastColor >= 0 ? lastColor : template.defaultColor;
        color2 = lastColor2;
        pattern = lastPattern;

        // template list: two columns
        int tx = left + 8, ty = top + 22;
        int rows = (templates.size() + 1) / 2;
        int bh = Math.max(12, Math.min(16, (H - 60) / Math.max(1, rows)));
        for (int i = 0; i < templates.size(); i++) {
            ClothingDef d = templates.get(i);
            Button b = Button.builder(Component.literal(d.name), btn -> {
                template = d;
                if (lastTemplate == null || lastColor < 0) color = d.defaultColor;
                refresh();
            }).bounds(tx + (i % 2) * 84, ty + (i / 2) * bh, 82, bh - 1).build();
            templateButtons.add(addRenderableWidget(b));
        }

        // colours
        swatchX = left + 180;
        swatch1Y = top + 32;
        for (int i = 0; i < Clothing.COLORS.length; i++) {
            int c = Clothing.COLORS[i];
            addRenderableWidget(Button.builder(Component.empty(), b -> {
                color = c;
                refresh();
            }).bounds(swatchX + (i % 9) * (SW + 1), swatch1Y + (i / 9) * (SW + 1), SW, SW).build());
        }
        int py = swatch1Y + 3 * (SW + 1) + 14;
        final int PATTERN_STEP = Math.min(13, 180 / Clothing.PATTERNS.size());
        for (int i = 0; i < Clothing.PATTERNS.size(); i++) {
            String p = Clothing.PATTERNS.get(i);
            Button b = Button.builder(Component.literal(label(p)), btn -> {
                pattern = p;
                refresh();
            }).bounds(swatchX + i * PATTERN_STEP, py, PATTERN_STEP - 1, 14).build(); // (all the patterns fit inside the panel's 180)
            patternButtons.add(addRenderableWidget(b));
        }
        swatch2Y = py + 30;
        for (int i = 0; i < Clothing.COLORS.length; i++) {
            int c = Clothing.COLORS[i];
            addRenderableWidget(Button.builder(Component.empty(), b -> {
                color2 = c;
                refresh();
            }).bounds(swatchX + (i % 9) * (SW + 1), swatch2Y + (i / 9) * (SW + 1), SW, SW).build());
        }

        addRenderableWidget(Button.builder(Component.literal("↻"), b -> back = !back).bounds(left + W - 26, top + 20, 18, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Design your own ✎"), b -> minecraft.gui.setScreen(new ClothesDesignerScreen(this))).bounds(left + W - 118, top + 3, 110, 14).build());
        sewButton = addRenderableWidget(Button.builder(Component.literal("Sew ♥"), b -> sew()).bounds(left + W - 90, top + H - 26, 82, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W - 176, top + H - 26, 82, 20).build());
        refresh();
    }

    private static String label(String pattern) {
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

    private void refresh() {
        lastTemplate = template.id;
        lastColor = color;
        lastColor2 = color2;
        lastPattern = pattern;
        for (int i = 0; i < templateButtons.size(); i++) {
            ClothingDef d = templates.get(i);
            templateButtons.get(i).setMessage(Component.literal(d == template ? "♥ " + d.name : d.name));
        }
        for (int i = 0; i < patternButtons.size(); i++) patternButtons.get(i).active = !Clothing.PATTERNS.get(i).equals(pattern);
        if (sewButton != null) sewButton.active = canAfford();
    }

    private Clothing.Piece piece() {
        return new Clothing.Piece(template.id, color, color2, pattern);
    }

    private int wool() {
        if (minecraft == null || minecraft.player == null) return 0;
        int n = 0;
        var inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ItemTags.WOOL)) n += s.getCount();
        }
        return n;
    }

    private boolean canAfford() {
        return minecraft != null && minecraft.player != null && (minecraft.player.getAbilities().instabuild || wool() >= template.cost);
    }

    private void sew() {
        Clothing.Piece p = piece();
        ClientPlayNetworking.send(new SewPayload(p.template(), p.color(), p.color2(), p.pattern()));
    }

    @Override
    public void tick() {
        super.tick();
        if (sewButton != null && template != null) sewButton.active = canAfford();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, PINK);
        graphics.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ Sewing Table", left + 8, top + 7, PINK, true);
        if (template == null) {
            graphics.text(font, "No clothing templates loaded.", left + 8, top + 30, TEXT, false);
            return;
        }
        // swatch colours drawn over their buttons, with a ring on the picked one
        graphics.text(font, "Color", swatchX, swatch1Y - 10, MUTED, false);
        swatches(graphics, swatch1Y, color);
        graphics.text(font, "Pattern", swatchX, swatch1Y + 3 * (SW + 1) + 4, MUTED, false);
        boolean two = !pattern.equals("solid");
        graphics.text(font, two ? "Pattern color" : "Pattern color (pick a pattern)", swatchX, swatch2Y - 10, two ? MUTED : 0xFF6E6274, false);
        swatches(graphics, swatch2Y, color2);

        // preview: her, wearing it
        int px = left + 326, py = top + 40, s = 3;
        mannequin(graphics, px, py, s);

        Clothing.Piece p = piece();
        int by = top + H - 50;
        graphics.text(font, Clothing.displayName(p), left + 28, by + 4, TEXT, true);
        int have = wool();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
        String cost = creative ? "Free in creative" : "Uses " + template.cost + " wool (you have " + have + ")";
        graphics.text(font, cost, left + 28, by + 16, creative || have >= template.cost ? MUTED : 0xFFF08080, false);
        graphics.item(Clothing.create(p), left + 8, by + 4);
    }

    private void swatches(GuiGraphicsExtractor graphics, int y0, int picked) {
        for (int i = 0; i < Clothing.COLORS.length; i++) {
            int x = swatchX + (i % 9) * (SW + 1), y = y0 + (i / 9) * (SW + 1);
            int c = Clothing.COLORS[i];
            if (c == picked) graphics.fill(x - 1, y - 1, x + SW + 1, y + SW + 1, 0xFFFFFFFF);
            graphics.fill(x + 1, y + 1, x + SW - 1, y + SW - 1, 0xFF000000 | c);
        }
    }

    /** Flat front (or back) view of her base look wearing the piece. */
    private void mannequin(GuiGraphicsExtractor graphics, int cx, int y, int s) {
        Identifier tex = ClothesTextures.clothed(MANNEQUIN, piece().encode());
        int x = cx - 8 * s;
        // {u, v, w, h, dx, dy}: inner then outer layer for each part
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
    public boolean isPauseScreen() {
        return false;
    }
}
