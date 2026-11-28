package com.beckytidus.girlfriendmod.client.photo;

import com.beckytidus.girlfriendmod.client.extra.PhotoFolders;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The photo album: every camera photo, selfie and photo-booth strip in one place, newest first.
 * Click one to see it big; arrows (or ◀ ▶) flip through, "Show her" shows it to her, Esc goes back to the grid.
 */
@Environment(EnvType.CLIENT)
public class PhotoAlbumScreen extends Screen {
    private static final int COLS = 5, ROWS = 3, GAP = 6;
    private static final int PINK = 0xFFFF7EB6, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A8B8, BG = 0xE0201820;
    private final Screen parent;
    private final int girlfriendId;
    private List<String> photos = List.of();
    private final Map<String, String> dates = new HashMap<>();
    private int page;
    /** The photo shown big, or -1 for the grid. */
    private int open = -1;
    private int left, top, tw, th;

    public PhotoAlbumScreen(Screen parent, int girlfriendId) {
        super(Component.literal("Photo album"));
        this.parent = parent;
        this.girlfriendId = girlfriendId;
    }

    @Override
    protected void init() {
        photos = PhotoTextures.all();
        if (open >= photos.size()) open = photos.size() - 1;
        tw = Math.max(60, Math.min(120, (width - 40 - (COLS - 1) * GAP) / COLS));
        th = tw * 9 / 16;
        int w = COLS * tw + (COLS - 1) * GAP, h = ROWS * (th + 12) + (ROWS - 1) * GAP;
        left = (width - w) / 2;
        top = Math.max(30, (height - h) / 2 - 6);
        int by = height - 26;
        if (open >= 0) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> flip(-1)).bounds(width / 2 - 150, by, 30, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Back to all"), b -> {
                open = -1;
                rebuildWidgets();
            }).bounds(width / 2 - 114, by, 74, 18).build());
            if (girlfriendId >= 0) addRenderableWidget(Button.builder(Component.literal("♥ Show her"), b -> {
                ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriendId, "show_photo", photos.get(open)));
            }).bounds(width / 2 - 34, by, 68, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> openFolder()).bounds(width / 2 + 40, by, 74, 18).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> flip(1)).bounds(width / 2 + 120, by, 30, 18).build());
            return;
        }
        int per = COLS * ROWS, start = page * per;
        for (int i = 0; i < per && start + i < photos.size(); i++) {
            int idx = start + i;
            int x = left + (i % COLS) * (tw + GAP), y = top + (i / COLS) * (th + 12 + GAP);
            addRenderableWidget(Button.builder(Component.empty(), b -> {
                open = idx;
                rebuildWidgets();
            }).bounds(x, y, tw, th).build());
        }
        if (page > 0) addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
            page--;
            rebuildWidgets();
        }).bounds(left, by, 30, 18).build());
        if (start + per < photos.size()) addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(left + 34, by, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> openFolder()).bounds(left + COLS * tw + (COLS - 1) * GAP - 158, by, 78, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + COLS * tw + (COLS - 1) * GAP - 74, by, 74, 18).build());
    }

    private void flip(int d) {
        if (photos.isEmpty()) return;
        open = Math.floorMod(open + d, photos.size());
        page = open / (COLS * ROWS);
        rebuildWidgets();
    }

    private void openFolder() {
        try {
            java.nio.file.Path dir = PhotoFolders.root();
            Files.createDirectories(dir);
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            String cmd = os.contains("win") ? "explorer" : os.contains("mac") ? "open" : "xdg-open";
            new ProcessBuilder(cmd, dir.toAbsolutePath().toString()).start();
        } catch (Exception ignored) {
        }
    }

    private String date(String name) {
        return dates.computeIfAbsent(name, n -> {
            try {
                var t = Files.getLastModifiedTime(PhotoTextures.file(n)).toInstant().atZone(java.time.ZoneId.systemDefault());
                return t.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a", java.util.Locale.ROOT));
            } catch (Exception e) {
                return "";
            }
        });
    }

    private static String kind(String name) {
        String f = name.substring(name.indexOf('/') + 1);
        if (f.startsWith("photostrip_")) return "Booth";
        if (f.startsWith("selfie_")) return "Selfie";
        return "Photo";
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (open >= 0) {
            if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) {
                flip(-1);
                return true;
            }
            if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D) {
                flip(1);
                return true;
            }
            if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_BACKSPACE) {
                open = -1;
                rebuildWidgets();
                return true;
            }
        } else {
            int pages = Math.max(1, (photos.size() + COLS * ROWS - 1) / (COLS * ROWS));
            if (k == InputConstants.KEY_LEFT && page > 0) {
                page--;
                rebuildWidgets();
                return true;
            }
            if (k == InputConstants.KEY_RIGHT && page < pages - 1) {
                page++;
                rebuildWidgets();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (open >= 0) flip(dy > 0 ? -1 : 1);
        else {
            int pages = Math.max(1, (photos.size() + COLS * ROWS - 1) / (COLS * ROWS));
            int np = Math.max(0, Math.min(pages - 1, page + (dy > 0 ? -1 : 1)));
            if (np != page) {
                page = np;
                rebuildWidgets();
            }
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, width, height, BG);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        if (photos.isEmpty()) {
            graphics.centeredText(font, "♥ Photo album", width / 2, 14, PINK);
            graphics.centeredText(font, "No photos yet. Take some with the Camera, the phone selfie or the Photo Booth.", width / 2, height / 2 - 10, TEXT);
            graphics.centeredText(font, "They're kept in Pictures/MinecraftMod on your computer.", width / 2, height / 2 + 4, MUTED);
            return;
        }
        if (open >= 0) {
            String name = photos.get(open);
            graphics.centeredText(font, kind(name) + "  ·  " + date(name) + "  ·  " + (open + 1) + " of " + photos.size(), width / 2, 10, PINK);
            PhotoTextures.Loaded t = PhotoTextures.get(name);
            int maxW = width - 40, maxH = height - 78;
            if (t != null) {
                double s = Math.min(maxW / (double) t.width(), maxH / (double) t.height());
                int w = (int) (t.width() * s), h = (int) (t.height() * s);
                int x = (width - w) / 2, y = 24 + (maxH - h) / 2;
                graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFFF3E8F5);
                graphics.blit(t.id(), x, y, x + w, y + h, 0f, 1f, 0f, 1f);
            } else graphics.centeredText(font, "Loading...", width / 2, height / 2, MUTED);
            graphics.centeredText(font, "← → to flip  ·  Esc for all photos", width / 2, height - 42, MUTED);
            return;
        }
        int pages = Math.max(1, (photos.size() + COLS * ROWS - 1) / (COLS * ROWS));
        graphics.text(font, "♥ Photo album", left, top - 18, PINK, true);
        String count = photos.size() + (photos.size() == 1 ? " photo" : " photos") + "  ·  page " + (page + 1) + " of " + pages;
        graphics.text(font, count, left + COLS * tw + (COLS - 1) * GAP - font.width(count), top - 18, MUTED, false);
        int per = COLS * ROWS, start = page * per;
        for (int i = 0; i < per && start + i < photos.size(); i++) {
            String name = photos.get(start + i);
            int x = left + (i % COLS) * (tw + GAP), y = top + (i / COLS) * (th + 12 + GAP);
            PhotoTextures.Loaded t = PhotoTextures.get(name);
            if (t != null) {
                // crop to the tile's shape so nothing is squashed
                float ar = t.width() / (float) t.height(), tar = tw / (float) th;
                float u0 = 0, u1 = 1, v0 = 0, v1 = 1;
                if (ar > tar) {
                    float keep = tar / ar;
                    u0 = (1 - keep) / 2;
                    u1 = 1 - u0;
                } else {
                    float keep = ar / tar;
                    v0 = (1 - keep) / 2;
                    v1 = 1 - v0;
                }
                graphics.blit(t.id(), x + 1, y + 1, x + tw - 1, y + th - 1, u0, u1, v0, v1);
            }
            graphics.text(font, font.plainSubstrByWidth(kind(name) + " · " + date(name), tw), x, y + th + 2, MUTED, false);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** Esc on a big photo goes back to the grid; Esc on the grid closes the album. */
    @Override
    public boolean shouldCloseOnEsc() {
        return open < 0;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Test hook: open one photo big, as clicking its tile does. */
    public void testOpen(int index) {
        open = index;
        rebuildWidgets();
    }

    /** Test hook: how many photos the album shows and which one is open. */
    public String testState() {
        return photos.size() + "/" + open + "/" + page;
    }
}
