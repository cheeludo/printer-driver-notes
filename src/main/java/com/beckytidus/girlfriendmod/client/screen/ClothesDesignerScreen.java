package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.network.ReloadClothesPayload;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Design your own clothes: paint on her skin layout. Grey "fabric" takes the colour you pick when sewing;
 * coloured paint stays as it is (buttons, lace, prints). Saved to config/girlfriend-mod/clothes/.
 */
@Environment(EnvType.CLIENT)
public class ClothesDesignerScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    private static final int W = 430, H = 236, SCALE = 3, SW = 12;
    private static final Identifier BARE = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/entity/girlfriend_base_bare.png");
    private static final String[] KINDS = {"Everyday", "Pajamas", "Swimwear", "Warm"};
    private static final String[] KIND_TAGS = {"", "sleep", "swim", "warm"};

    /** A face of a body part on the 64x64 layout. */
    private record Face(String name, int x, int y, int w, int h) {
        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private static final List<Face> FACES = new ArrayList<>();

    static {
        // name, base x/y, width, depth, height, outer x/y (slim arms)
        Object[][] limbs = {
            {"Head", 0, 0, 8, 8, 8, 32, 0}, {"Body", 16, 16, 8, 4, 12, 16, 32},
            {"Right arm", 40, 16, 3, 4, 12, 40, 32}, {"Left arm", 32, 48, 3, 4, 12, 48, 48},
            {"Right leg", 0, 16, 4, 4, 12, 0, 32}, {"Left leg", 16, 48, 4, 4, 12, 0, 48},
        };
        for (Object[] l : limbs) {
            for (int layer = 0; layer < 2; layer++) {
                String n = (String) l[0] + (layer == 1 ? " (outer)" : "");
                int bx = (int) l[layer == 0 ? 1 : 6], by = (int) l[layer == 0 ? 2 : 7];
                int w = (int) l[3], d = (int) l[4], h = (int) l[5];
                FACES.add(new Face(n + " right side", bx, by + d, d, h));
                FACES.add(new Face(n + " front", bx + d, by + d, w, h));
                FACES.add(new Face(n + " left side", bx + d + w, by + d, d, h));
                FACES.add(new Face(n + " back", bx + d + w + d, by + d, w, h));
                FACES.add(new Face(n + " top", bx + d, by, w, d));
                FACES.add(new Face(n + " bottom", bx + d + w, by, w, d));
            }
        }
    }

    private final Screen parent;
    private final int[] pixels = new int[64 * 64];
    private final int[] brushes;
    private int brush;
    private boolean fillTool;
    private int slot, kind, startFrom;
    private boolean overHair;
    private EditBox name;
    private Button slotButton, kindButton, hairButton, toolButton, startButton;
    private int left, top, cx, cy;
    private List<ClothingDef> starts = new ArrayList<>();
    private String status = "";

    public ClothesDesignerScreen(Screen parent) {
        super(Component.literal("Clothes designer"));
        this.parent = parent;
        brushes = new int[3 + Clothing.COLORS.length];
        brushes[0] = 0xFFE8E8E8;
        brushes[1] = 0xFFC4C4C4;
        brushes[2] = 0xFF9A9A9A;
        for (int i = 0; i < Clothing.COLORS.length; i++) {
            int c = Clothing.COLORS[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            // greys would count as fabric; nudge them so they stay exactly this colour
            if (Math.abs(r - g) < 4 && Math.abs(g - b) < 4) r = Math.min(255, r + 6) == r ? r - 6 : Math.min(255, r + 6);
            brushes[3 + i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        cx = left + 8;
        cy = top + 24;
        starts = new ArrayList<>(GirlfriendContent.clothes().values());
        int x = left + 210, y = top + 24;
        if (name == null) {
            name = new EditBox(font, x, y, 210, 16, Component.literal("Name"));
            name.setMaxLength(32);
            name.setHint(Component.literal("Name your design"));
        } else {
            name.setX(x);
            name.setY(y);
        }
        addRenderableWidget(name);
        slotButton = addRenderableWidget(Button.builder(Component.empty(), b -> { slot = (slot + 1) % ClothingDef.SLOTS.size(); refresh(); }).bounds(x, y + 20, 104, 18).build());
        kindButton = addRenderableWidget(Button.builder(Component.empty(), b -> { kind = (kind + 1) % KINDS.length; refresh(); }).bounds(x + 106, y + 20, 104, 18).build());
        hairButton = addRenderableWidget(Button.builder(Component.empty(), b -> { overHair = !overHair; refresh(); }).bounds(x, y + 40, 104, 18).build());
        toolButton = addRenderableWidget(Button.builder(Component.empty(), b -> { fillTool = !fillTool; refresh(); }).bounds(x + 106, y + 40, 104, 18).build());
        // pick a piece to start from, sorted like the wardrobe (tabs and shelves); it loads right away
        startButton = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gui.setScreen(new StartFromScreen(this, d -> {
            startFrom = Math.max(0, starts.indexOf(d));
            loadStart();
        }))).bounds(x, y + 60, 210, 18).build());
        for (int i = 0; i < brushes.length; i++) {
            int index = i;
            addRenderableWidget(Button.builder(Component.empty(), b -> brush = index).bounds(x + (i % 15) * (SW + 2), y + 92 + (i / 15) * (SW + 2), SW, SW).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Clear"), b -> java.util.Arrays.fill(pixels, 0)).bounds(x, top + H - 26, 50, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(x + 54, top + H - 26, 70, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save ♥"), b -> save()).bounds(x + 128, top + H - 26, 82, 20).build());
        refresh();
    }

    private void refresh() {
        slotButton.setMessage(Component.literal("Slot: " + ClothingDef.SLOTS.get(slot)));
        kindButton.setMessage(Component.literal("Kind: " + KINDS[kind]));
        hairButton.setMessage(Component.literal(overHair ? "Over her hair: yes" : "Over her hair: no"));
        toolButton.setMessage(Component.literal(fillTool ? "Tool: fill face" : "Tool: pen"));
        startButton.setMessage(Component.literal(starts.isEmpty() ? "Start from: -" : "Start from: " + starts.get(startFrom % starts.size()).name + "  ▸"));
    }

    private void loadStart() {
        if (starts.isEmpty()) return;
        ClothingDef def = starts.get(startFrom % starts.size());
        NativeImage img = ClothesTextures.template(def.texture);
        if (img == null) return;
        int tw = img.getWidth(), th = img.getHeight();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int p = img.getPixel(x * tw / 64, y * th / 64);
            pixels[y * 64 + x] = ((p >>> 24) & 0xFF) > 0 ? p | 0xFF000000 : 0;
        }
        slot = Math.max(0, ClothingDef.SLOTS.indexOf(def.slot));
        overHair = def.overHair;
        kind = def.hasTag("sleep") ? 1 : def.hasTag("swim") ? 2 : def.hasTag("warm") ? 3 : 0;
        if (name.getValue().isBlank()) name.setValue("My " + def.name);
        refresh();
    }

    // ---------------------------------------------------------------- painting

    private int[] pixelAt(double mx, double my) {
        int px = (int) Math.floor((mx - cx) / SCALE), py = (int) Math.floor((my - cy) / SCALE);
        if (px < 0 || py < 0 || px >= 64 || py >= 64) return null;
        return new int[]{px, py};
    }

    private Face faceAt(int px, int py) {
        for (Face f : FACES) if (f.contains(px, py)) return f;
        return null;
    }

    private boolean paint(double mx, double my, boolean erase) {
        int[] p = pixelAt(mx, my);
        if (p == null) return false;
        Face f = faceAt(p[0], p[1]);
        if (f == null) return true;
        int value = erase ? 0 : brushes[brush];
        if (fillTool) {
            for (int y = f.y; y < f.y + f.h; y++) for (int x = f.x; x < f.x + f.w; x++) pixels[y * 64 + x] = value;
        } else {
            pixels[p[1] * 64 + p[0]] = value;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (paint(event.x(), event.y(), event.button() == 1)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!fillTool && paint(event.x(), event.y(), event.button() == 1)) return true;
        return super.mouseDragged(event, dx, dy);
    }

    // ---------------------------------------------------------------- saving

    private void save() {
        String display = name.getValue().isBlank() ? "My Design" : name.getValue().trim();
        String id = "custom_" + display.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (id.equals("custom_")) id = "custom_design";
        boolean any = false;
        for (int p : pixels) any |= p != 0;
        if (!any) {
            status = "Paint something first~";
            return;
        }
        Path dir = FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("clothes");
        try (NativeImage img = new NativeImage(64, 64, true)) {
            Files.createDirectories(dir);
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setPixel(x, y, pixels[y * 64 + x]);
            img.writeToFile(dir.resolve(id + ".png"));
            JsonObject j = new JsonObject();
            j.addProperty("name", display);
            j.addProperty("slot", ClothingDef.SLOTS.get(slot));
            j.addProperty("texture", id);
            j.addProperty("cost", 2);
            JsonArray tags = new JsonArray();
            if (!KIND_TAGS[kind].isEmpty()) tags.add(KIND_TAGS[kind]);
            j.add("tags", tags);
            j.addProperty("default_color", "#F4A6C8");
            if (overHair) j.addProperty("over_hair", true);
            j.addProperty("category", ClothingDef.group(ClothingDef.SLOTS.get(slot)) + "/My Designs");
            Files.writeString(dir.resolve(id + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(j), StandardCharsets.UTF_8);
        } catch (Exception e) {
            status = "Couldn't save: " + e.getMessage();
            return;
        }
        ClothesTextures.clear();
        ClientPlayNetworking.send(new ReloadClothesPayload(id));
        status = "Saved \"" + display + "\"! It's in her wardrobe under My Designs.";
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, PINK);
        graphics.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ Clothes designer", left + 8, top + 8, PINK, true);
        int size = 64 * SCALE;
        graphics.fill(cx - 1, cy - 1, cx + size + 1, cy + size + 1, 0xFF5A4A60);
        graphics.blit(BARE, cx, cy, cx + size, cy + size, 0f, 1f, 0f, 1f);
        graphics.fill(cx, cy, cx + size, cy + size, 0x99201820);
        for (Face f : FACES) graphics.outline(cx + f.x * SCALE, cy + f.y * SCALE, f.w * SCALE, f.h * SCALE, 0x33FFFFFF);
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            if (p == 0) continue;
            int x = cx + (i % 64) * SCALE, y = cy + (i / 64) * SCALE;
            graphics.fill(x, y, x + SCALE, y + SCALE, p);
        }
        int[] hover = pixelAt(mouseX, mouseY);
        if (hover != null) {
            Face f = faceAt(hover[0], hover[1]);
            graphics.outline(cx + hover[0] * SCALE - 1, cy + hover[1] * SCALE - 1, SCALE + 2, SCALE + 2, 0xFFFFFFFF);
            if (f != null) graphics.text(font, f.name, left + 120, top + 8, MUTED, false);
        }
        int x = left + 210, y = top + 24;
        graphics.text(font, "Brush (right-click erases)", x, y + 82, MUTED, false);
        for (int i = 0; i < brushes.length; i++) {
            int bx = x + (i % 15) * (SW + 2), by = y + 92 + (i / 15) * (SW + 2);
            if (i == brush) graphics.fill(bx - 1, by - 1, bx + SW + 1, by + SW + 1, 0xFFFFFFFF);
            graphics.fill(bx + 1, by + 1, bx + SW - 1, by + SW - 1, brushes[i]);
        }
        graphics.text(font, "First 3 greys = fabric: they take the", x, y + 136, TEXT, false);
        graphics.text(font, "color you pick at the Sewing Table.", x, y + 146, TEXT, false);
        graphics.text(font, "Other colors stay exactly as painted.", x, y + 158, MUTED, false);
        if (!status.isEmpty()) graphics.text(font, font.plainSubstrByWidth(status, 210), x, y + 172, PINK, false);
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
