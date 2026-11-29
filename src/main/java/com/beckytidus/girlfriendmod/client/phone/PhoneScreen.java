package com.beckytidus.girlfriendmod.client.phone;

import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Your phone: texts with her, and the photos she sends you. */
@Environment(EnvType.CLIENT)
public class PhoneScreen extends Screen {
    private static final int W = 176, H = 250;
    private static final int TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    /** (the accent follows the theme you bought) */
    private static int PINK = 0xFFF5A9F2;
    private boolean photosTab;
    private boolean calendarTab;
    private boolean feedTab;
    private int feedIndex = -1;
    private int monthOffset;
    private int scroll; // lines scrolled up from the bottom
    private int photo; // index in camera roll
    private EditBox input;
    private int left, top;

    public PhoneScreen() {
        super(Component.literal("Phone"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        PhoneData.unread = 0;
        PINK = PhoneData.accent();
        int tw = (W - 16) / 5;
        addRenderableWidget(Button.builder(Component.literal("Texts"), b -> { photosTab = false; calendarTab = false; feedTab = false; rebuild(); }).bounds(left + 8, top + 18, tw - 1, 14).build());
        addRenderableWidget(Button.builder(Component.literal("Pics"), b -> { photosTab = true; calendarTab = false; feedTab = false; photo = Math.max(0, PhoneData.photos().size() - 1); rebuild(); }).bounds(left + 8 + tw, top + 18, tw - 1, 14).build());
        addRenderableWidget(Button.builder(Component.literal("Feed"), b -> { feedTab = true; photosTab = false; calendarTab = false; feedIndex = PhoneData.posts().size() - 1; rebuild(); }).bounds(left + 8 + tw * 2, top + 18, tw - 1, 14).build());
        addRenderableWidget(Button.builder(Component.literal("Cal"), b -> {
            calendarTab = true;
            photosTab = false;
            feedTab = false;
            ClientPlayNetworking.send(new PhonePayloads.Text("__calendar__"));
            rebuild();
        }).bounds(left + 8 + tw * 3, top + 18, tw - 1, 14).build());
        addRenderableWidget(Button.builder(Component.literal("Apps"), b -> minecraft.gui.setScreen(new PhoneAppsScreen(this))).bounds(left + 8 + tw * 4, top + 18, tw - 1, 14).build());
        addRenderableWidget(Button.builder(Component.literal(com.beckytidus.girlfriendmod.client.extra.VideoCallHud.active ? "End📹" : "📹"), b -> {
            if (com.beckytidus.girlfriendmod.client.extra.VideoCallHud.active) com.beckytidus.girlfriendmod.client.extra.VideoCallHud.hangUp();
            else {
                String name = "Her";
                for (PhoneData.Entry e : PhoneData.entries()) if (!e.mine) name = e.from;
                com.beckytidus.girlfriendmod.client.extra.VideoCallHud.start(name);
            }
            onClose();
        }).bounds(left + W - 78, top + 3, 30, 13).build());
        if (feedTab) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> feedIndex = Math.max(0, feedIndex - 1)).bounds(left + 8, top + H - 24, 30, 16).build());
            addRenderableWidget(Button.builder(Component.literal("♥ Like"), b -> {
                var posts = PhoneData.posts();
                if (feedIndex < 0 || feedIndex >= posts.size()) return;
                var p = posts.get(feedIndex);
                if (p.liked) return;
                p.liked = true;
                p.likes++;
                PhoneData.saveFeed();
                ClientPlayNetworking.send(new PhonePayloads.Text("__like__:" + p.poster));
            }).bounds(left + W / 2 - 30, top + H - 24, 60, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> feedIndex = Math.min(PhoneData.posts().size() - 1, feedIndex + 1)).bounds(left + W - 38, top + H - 24, 30, 16).build());
            return;
        }
        if (calendarTab) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> monthOffset--).bounds(left + 8, top + H - 24, 30, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> monthOffset++).bounds(left + W - 38, top + H - 24, 30, 16).build());
            return;
        }
        addRenderableWidget(Button.builder(Component.literal("Call"), b -> {
            ClientPlayNetworking.send(new PhonePayloads.Text("__call__"));
            onClose();
        }).bounds(left + W - 46, top + 3, 40, 13).build());
        if (!photosTab) {
            input = new EditBox(font, left + 8, top + H - 40, W - 52, 14, Component.literal("Message"));
            input.setMaxLength(200);
            input.setHint(Component.literal("Text her~"));
            addRenderableWidget(input);
            setInitialFocus(input);
            addRenderableWidget(Button.builder(Component.literal("Send"), b -> send(input.getValue())).bounds(left + W - 42, top + H - 41, 34, 16).build());
            String[] quick = {"♥", "Send a pic?", "Miss you", "Show outfits"};
            int x = left + 8;
            for (String q : quick) {
                int w = font.width(q) + 8;
                addRenderableWidget(Button.builder(Component.literal(q), b -> send(q.equals("♥") ? "♥" : q)).bounds(x, top + H - 22, w, 14).build());
                x += w + 2;
            }
        } else {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> photo = Math.max(0, photo - 1)).bounds(left + 8, top + H - 24, 30, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> photo = Math.min(PhoneData.photos().size() - 1, photo + 1)).bounds(left + W - 38, top + H - 24, 30, 16).build());
            addRenderableWidget(Button.builder(Component.literal("Print"), b -> printPhoto()).bounds(left + W / 2 - 46, top + H - 42, 44, 14).build());
            addRenderableWidget(Button.builder(Component.literal("Album"), b -> {
                int id = -1;
                if (minecraft != null && minecraft.level != null && minecraft.player != null)
                    for (var e : minecraft.level.entitiesForRendering())
                        if (e instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity g && minecraft.player.getUUID().equals(g.getOwnerUUID())) id = g.getId();
                minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen(this, id));
            }).bounds(left + W / 2 + 2, top + H - 42, 44, 14).build());
        }
    }

    /** Prints the photo you're looking at as a map photo for the wall (real selfies only). */
    private void printPhoto() {
        List<PhoneData.Entry> photos = PhoneData.photos();
        if (photos.isEmpty()) return;
        PhoneData.Entry p = photos.get(Math.max(0, Math.min(photos.size() - 1, photo)));
        if (p.photo == null || p.photo.isEmpty()) {
            if (minecraft != null && minecraft.player != null) minecraft.player.sendSystemMessage(Component.literal("Only real selfies can be printed~").withColor(0xB8A9BE));
            return;
        }
        java.nio.file.Path file = com.beckytidus.girlfriendmod.client.extra.SelfieClient.dir().resolve(p.photo);
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(file)) {
            com.mojang.blaze3d.platform.NativeImage img = com.mojang.blaze3d.platform.NativeImage.read(in);
            byte[] px = com.beckytidus.girlfriendmod.client.extra.CameraClient.convertPhoto(img);
            img.close();
            String cap = p.from + " · " + (p.text.length() > 40 ? p.text.substring(0, 40) : p.text);
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.beckytidus.girlfriendmod.phone.PhonePayloads.Print(px, cap));
        } catch (Exception e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[girlfriend phone] could not print {}", p.photo, e);
        }
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void send(String text) {
        if (text == null || text.isBlank()) return;
        PhoneData.add("me", text.trim(), true, "", "");
        PhoneData.waiting = true;
        PhoneData.waitingSince = System.currentTimeMillis();
        ClientPlayNetworking.send(new PhonePayloads.Text(text.trim()));
        if (input != null) input.setValue("");
        scroll = 0;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!photosTab && input != null && input.isFocused() && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
            send(input.getValue());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!photosTab) scroll = Math.max(0, scroll + (dy > 0 ? 2 : -2));
        else photo = Math.max(0, Math.min(PhoneData.photos().size() - 1, photo + (dy > 0 ? -1 : 1)));
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 4, top - 4, left + W + 4, top + H + 4, 0xFF1A1418);
        graphics.fill(left - 2, top - 2, left + W + 2, top + H + 2, PhoneData.frame());
        graphics.fill(left, top, left + W, top + H, 0xFF201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        String who = "♥";
        for (PhoneData.Entry e : PhoneData.entries()) if (!e.mine) who = "♥ " + e.from;
        graphics.text(font, who, left + 8, top + 6, PINK, true);
        if (feedTab) drawFeed(graphics);
        else if (calendarTab) drawCalendar(graphics);
        else if (photosTab) drawPhotos(graphics);
        else drawMessages(graphics);
    }

    private void drawMessages(GuiGraphicsExtractor graphics) {
        int top0 = top + 36, bottom = top + H - 46, maxW = W - 46;
        List<int[]> dummy = new ArrayList<>();
        // build lines bottom-up
        List<Object[]> lines = new ArrayList<>(); // {text, mine, color}
        for (PhoneData.Entry e : PhoneData.entries()) {
            String t = e.isPhoto() ? "[photo] " + e.text : e.text;
            List<String> wrapped = com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, t, maxW);
            for (int i = 0; i < wrapped.size(); i++) lines.add(new Object[]{wrapped.get(i), e.mine, i == wrapped.size() - 1});
        }
        if (PhoneData.waiting && System.currentTimeMillis() - PhoneData.waitingSince < 15000) {
            String dots = ".".repeat((int) (System.currentTimeMillis() / 400 % 3) + 1);
            lines.add(new Object[]{"typing" + dots, false, true});
        }
        int lineH = 11;
        int visible = (bottom - top0) / lineH;
        scroll = Math.min(scroll, Math.max(0, lines.size() - visible));
        int start = Math.max(0, lines.size() - visible - scroll);
        int y = top0;
        for (int i = start; i < Math.min(lines.size(), start + visible); i++) {
            String t = (String) lines.get(i)[0];
            boolean mine = (Boolean) lines.get(i)[1];
            int w = font.width(t);
            int x = mine ? left + W - 10 - w : left + 10;
            graphics.fill(x - 3, y - 1, x + w + 3, y + 10, mine ? 0xFF3C6FB4 : 0xFFB0507E);
            graphics.text(font, t, x, y + 1, TEXT, false);
            y += lineH;
        }
        if (lines.isEmpty()) graphics.text(font, "Say hi to her~", left + 10, top0, MUTED, false);
    }

    private void drawPhotos(GuiGraphicsExtractor graphics) {
        List<PhoneData.Entry> photos = PhoneData.photos();
        if (photos.isEmpty()) {
            graphics.text(font, "No photos yet~", left + 10, top + 44, MUTED, false);
            graphics.text(font, "Text her \"send a pic\"!", left + 10, top + 56, MUTED, false);
            return;
        }
        photo = Math.max(0, Math.min(photos.size() - 1, photo));
        PhoneData.Entry p = photos.get(photo);
        int px = left + 18, py = top + 40, pw = W - 36, ph = 168;
        graphics.fill(px, py, px + pw, py + ph, 0xFFFFFDF6); // polaroid
        int[] bgs = {0xFFFFD1E3, 0xFFD8C2F5, 0xFFB8E2FF, 0xFFFFE89A, 0xFFA8EBC8};
        int bg = bgs[Math.floorMod(p.text.hashCode(), bgs.length)];
        graphics.fill(px + 6, py + 6, px + pw - 6, py + ph - 30, bg);
        Identifier skin = p.photo != null && !p.photo.isEmpty() ? null : Identifier.tryParse(p.skin);
        if (p.photo != null && !p.photo.isEmpty()) {
            graphics.fill(px + 6, py + 6, px + pw - 6, py + ph - 30, 0xFF000000);
            com.beckytidus.girlfriendmod.client.extra.SelfieHud.draw(graphics, p.photo, px + 6, py + 6, pw - 12, ph - 36);
        }
        if (skin != null) {
            String clothes = p.clothes;
            int face = 0;
            if (clothes.endsWith("#blush")) {
                clothes = clothes.substring(0, clothes.length() - 6);
                face = ClothesTextures.BLUSH;
            }
            Identifier tex = ClothesTextures.clothed(skin, clothes, face);
            int s = 4, x = px + pw / 2 - 8 * s, y = py + 6 + 2;
            int[][] front = {
                {8, 8, 8, 8, 4, 0}, {40, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {20, 36, 8, 12, 4, 8},
                {44, 20, 3, 12, 1, 8}, {44, 36, 3, 12, 1, 8}, {36, 52, 3, 12, 12, 8}, {52, 52, 3, 12, 12, 8},
                {4, 20, 4, 12, 4, 20}, {4, 36, 4, 12, 4, 20}, {20, 52, 4, 12, 8, 20}, {4, 52, 4, 12, 8, 20},
            };
            for (int[] f : front) {
                int x0 = x + f[4] * s, y0 = y + f[5] * s;
                int h = Math.min(f[3] * s, py + ph - 30 - y0);
                if (h <= 0) continue;
                float v1 = (f[1] + (float) h / s) / 64f;
                graphics.blit(tex, x0, y0, x0 + f[2] * s, y0 + h, f[0] / 64f, (f[0] + f[2]) / 64f, f[1] / 64f, v1);
            }
            graphics.text(font, "♥", px + 10, py + 10, 0xFFF0569B, false);
            graphics.text(font, "♥", px + pw - 16, py + 18, 0xFFF0569B, false);
        }
        List<String> cap = com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, p.text, pw - 12);
        int cy = py + ph - 26;
        for (String c : cap.subList(0, Math.min(2, cap.size()))) {
            graphics.text(font, c, px + 6, cy, 0xFF4A3A4E, false);
            cy += 10;
        }
        String count = (photo + 1) + " / " + photos.size();
        graphics.text(font, count, left + (W - font.width(count)) / 2, top + H - 20, MUTED, false);
    }

    private static String field(String key) {
        for (String part : PhoneData.calendar.split(";")) if (part.startsWith(key + "=")) return part.substring(key.length() + 1);
        return "";
    }

    /** Social feed: one post at a time, with a photo of the poster. */
    private void drawFeed(GuiGraphicsExtractor graphics) {
        var posts = PhoneData.posts();
        if (posts.isEmpty()) {
            graphics.text(font, "No posts yet~", left + 10, top + 44, MUTED, false);
            return;
        }
        if (feedIndex < 0 || feedIndex >= posts.size()) feedIndex = posts.size() - 1;
        var p = posts.get(feedIndex);
        graphics.text(font, "@" + p.poster.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'), left + 10, top + 38, PINK, true);
        int px = left + 20, py = top + 50, pw = W - 40, ph = 96;
        graphics.fill(px - 2, py - 2, px + pw + 2, py + ph + 2, 0xFFFFFFFF);
        // a backdrop that fits the caption: beach, night, cozy, coffee... else soft pink
        String cap = p.caption.toLowerCase(java.util.Locale.ROOT);
        int top0 = 0xFFE7B6C9, bot0 = 0xFFF5D3E0;
        if (cap.contains("beach") || cap.contains("🌊")) { top0 = 0xFF8FD3F4; bot0 = 0xFFF3E2B0; }
        else if (cap.contains("night") || cap.contains("🕯")) { top0 = 0xFF2B2F5C; bot0 = 0xFF5B4E7E; }
        else if (cap.contains("cozy") || cap.contains("sweater") || cap.contains("rain")) { top0 = 0xFFB9896B; bot0 = 0xFFE3C3A3; }
        else if (cap.contains("golden") || cap.contains("sunday") || cap.contains("☀")) { top0 = 0xFFF8B26A; bot0 = 0xFFF9DDA4; }
        else if (cap.contains("coffee") || cap.contains("café") || cap.contains("brunch")) { top0 = 0xFFC8A27F; bot0 = 0xFFF1E1CC; }
        graphics.fillGradient(px, py, px + pw, py + ph, top0, bot0);
        net.minecraft.resources.Identifier skinId = net.minecraft.resources.Identifier.tryParse(p.skin);
        if (skinId != null && !p.skin.isEmpty()) {
            net.minecraft.resources.Identifier tex = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clothed(skinId, p.clothes, 0);
            int s = 3, mx = px + pw / 2 - 8 * s, my = py + 4;
            int[][] front = {{8, 8, 8, 8, 4, 0}, {40, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {20, 36, 8, 12, 4, 8}, {44, 20, 3, 12, 1, 8}, {44, 36, 3, 12, 1, 8},
                {36, 52, 3, 12, 12, 8}, {52, 52, 3, 12, 12, 8}, {4, 20, 4, 12, 4, 20}, {4, 36, 4, 12, 4, 20}, {20, 52, 4, 12, 8, 20}, {4, 52, 4, 12, 8, 20}};
            for (int[] f : front) {
                int x0 = mx + f[4] * s, y0 = my + f[5] * s;
                int hh = Math.min(f[3] * s, py + ph - y0);
                if (hh <= 0) continue;
                graphics.blit(tex, x0, y0, x0 + f[2] * s, y0 + hh, f[0] / 64f, (f[0] + f[2]) / 64f, f[1] / 64f, (f[1] + (float) hh / s) / 64f);
            }
        }
        int y = py + ph + 6;
        graphics.text(font, (p.liked ? "♥ " : "♡ ") + p.likes + " likes", left + 10, y, p.liked ? 0xFFFF6B8A : MUTED, false);
        y += 11;
        String[] parts = p.caption.split("\\|\\|");
        for (int k = 0; k < parts.length; k++) {
            String line = k == 0 ? parts[k] : "💬 " + parts[k];
            for (String l : com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, line, W - 20)) {
                if (y > top + H - 30) break;
                graphics.text(font, l, left + 10, y, k == 0 ? TEXT : MUTED, false);
                y += 10;
            }
        }
        graphics.text(font, (feedIndex + 1) + "/" + posts.size(), left + W - 30, top + 38, MUTED, false);
    }

    /** The in-game month with our special days, and what's coming up. */
    private void drawCalendar(GuiGraphicsExtractor graphics) {
        long shown = com.beckytidus.girlfriendmod.client.extra.CalendarView.today() + monthOffset * (long) com.beckytidus.girlfriendmod.util.GameCalendar.DAYS_PER_MONTH;
        int y = com.beckytidus.girlfriendmod.client.extra.CalendarView.draw(graphics, font, left + 8, top + 38, W - 16, shown, PINK, TEXT, MUTED) + 6;
        for (String line : com.beckytidus.girlfriendmod.client.extra.CalendarView.upcoming(4)) {
            for (String l : com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(font, line, W - 20)) {
                if (y > top + H - 30) break;
                graphics.text(font, l, left + 10, y, 0xFFFFE6A0, false);
                y += 10;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
