package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * The travel map: your world as a little 3D model you can turn and zoom (every place as a tiny diorama of its real
 * heights and colours, the streets and highways between them, pink payphones standing up out of it). Click a payphone,
 * then Go. Drawn once into a picture whenever the view changes (not every frame), so it's light on your game.
 */
@Environment(EnvType.CLIENT)
public class FastTravelScreen extends Screen {
    private static final Identifier TEX = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "travel_map_view");

    /** A place's miniature: corner, column size, columns each way, and per column {height, r, g, b}. */
    public record Mini(String id, int x0, int z0, int cell, int nw, int nd, byte[] data) {
    }

    public record Phone(int index, int x, int y, int z, String name) {
    }

    public record Label(String id, String name, int x0, int z0, int x1, int z1) {
    }

    // what the server sent (filled in as the messages arrive)
    public static int ground;
    public static int youX, youZ, herX = Integer.MIN_VALUE, herZ;
    public static final List<Mini> MINIS = new ArrayList<>();
    public static final List<Phone> PHONES = new ArrayList<>();
    public static final List<Label> LABELS = new ArrayList<>();
    /** Streets (x0, z0, x1, z1) and highways (x0, z0, x1, z1, raised). */
    public static final List<int[]> STREETS = new ArrayList<>(), ROADS = new ArrayList<>();
    /** For tests: the last map drawn, and how long drawing it took. */
    public static volatile FastTravelScreen last;
    public static volatile long lastDrawNanos;
    public static volatile int lastColumns;

    /** The messages that build the map, then open it. */
    public static void begin(String head) {
        MINIS.clear();
        PHONES.clear();
        LABELS.clear();
        STREETS.clear();
        ROADS.clear();
        herX = Integer.MIN_VALUE;
        for (String line : head.split("\n")) {
            String[] f = line.split("\\|");
            try {
                switch (f[0]) {
                    case "G" -> ground = Integer.parseInt(f[1]);
                    case "Y" -> {
                        youX = Integer.parseInt(f[1]);
                        youZ = Integer.parseInt(f[2]);
                    }
                    case "H" -> {
                        herX = Integer.parseInt(f[1]);
                        herZ = Integer.parseInt(f[2]);
                    }
                    case "P" -> PHONES.add(new Phone(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), f.length > 5 ? f[5] : "Payphone"));
                    case "S" -> STREETS.add(new int[]{Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4])});
                    case "R" -> ROADS.add(new int[]{Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5])});
                    case "L" -> LABELS.add(new Label(f[1], f[2], Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]), Integer.parseInt(f[6])));
                    default -> {
                    }
                }
            } catch (RuntimeException ignored) {
            }
        }
    }

    public static void place(String body) {
        String[] f = body.split("\\|");
        if (f.length < 7) return;
        try {
            MINIS.add(new Mini(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]), Base64.getDecoder().decode(f[6])));
        } catch (RuntimeException ignored) {
        }
    }

    // ---------------------------------------------------------------- the view

    private DynamicTexture texture;
    private int mapX, mapY, mapW, mapH, imgW, imgH;
    /** Where the view looks (world x, z), how many pixels a block is, the turn (radians) and how tilted (0 = flat map, 1 = side on). */
    double cx, cz, scale, yaw = Math.toRadians(30);
    private static final double TILT = 0.62, LIFT = 0.9;
    private boolean dirty = true, dragging;
    private double dragX, dragY;
    private Phone picked;
    private Button go;
    private long lastDraw;

    public FastTravelScreen() {
        super(Component.literal("Travel map"));
    }

    @Override
    protected void init() {
        mapX = 8;
        mapY = 22;
        mapW = width - 16 - 118;
        mapH = height - 30;
        if (cx == 0 && cz == 0) {
            cx = youX;
            cz = youZ;
            fitAll();
        }
        int bx = mapX + mapW + 6, by = mapY;
        addRenderableWidget(Button.builder(Component.literal("⟲ Turn"), b -> turn(-Math.PI / 8)).bounds(bx, by, 54, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Turn ⟳"), b -> turn(Math.PI / 8)).bounds(bx + 56, by, 54, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Zoom +"), b -> zoom(1.6)).bounds(bx, by + 20, 54, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Zoom −"), b -> zoom(1 / 1.6)).bounds(bx + 56, by + 20, 54, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Whole world"), b -> {
            fitAll();
            dirty = true;
        }).bounds(bx, by + 40, 110, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Where I am"), b -> {
            cx = youX;
            cz = youZ;
            scale = Math.max(scale, 0.6);
            dirty = true;
        }).bounds(bx, by + 60, 110, 18).build());
        go = addRenderableWidget(Button.builder(Component.literal("☎ Go there"), b -> {
            if (picked == null || minecraft.player == null) return;
            minecraft.player.connection.sendCommand("girlfriend phone " + picked.index());
            onClose();
        }).bounds(bx, mapY + mapH - 40, 110, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(bx, mapY + mapH - 20, 110, 18).build());
        imgW = Math.max(64, Math.min(1024, mapW * 2));
        imgH = Math.max(64, Math.min(768, mapH * 2));
        dirty = true;
        last = this;
    }

    /** The whole world fits the view. */
    void fitAll() {
        double minX = youX, maxX = youX, minZ = youZ, maxZ = youZ;
        for (Label l : LABELS) {
            minX = Math.min(minX, l.x0);
            maxX = Math.max(maxX, l.x1);
            minZ = Math.min(minZ, l.z0);
            maxZ = Math.max(maxZ, l.z1);
        }
        cx = (minX + maxX) / 2;
        cz = (minZ + maxZ) / 2;
        double span = Math.max(200, Math.hypot(maxX - minX, maxZ - minZ));
        scale = Math.min(mapW, mapH / TILT) / span * 0.95;
    }

    void turn(double a) {
        yaw += a;
        dirty = true;
    }

    void zoom(double k) {
        scale = Math.clamp(scale * k, 0.01, 8);
        dirty = true;
    }

    /** World (x, height above ground, z) to a spot on the map (GUI pixels, relative to the map's corner). */
    double[] project(double x, double h, double z) {
        double dx = x - cx, dz = z - cz, c = Math.cos(yaw), s = Math.sin(yaw);
        double u = dx * c - dz * s, v = dx * s + dz * c;
        return new double[]{mapW / 2.0 + u * scale, mapH / 2.0 + v * scale * TILT - h * scale * LIFT, v};
    }

    // ---------------------------------------------------------------- drawing it (into a picture, on your side)

    private int[] px;

    private void draw() {
        long t0 = System.nanoTime();
        px = new int[imgW * imgH];
        double k = (double) imgW / mapW;
        // the sky behind, the ground below (a soft gradient)
        for (int y = 0; y < imgH; y++) {
            int c = lerp(0xFF2A2140, 0xFF4E6B3C, Math.min(1, y / (double) imgH * 1.6));
            for (int x = 0; x < imgW; x++) px[x + y * imgW] = c;
        }
        // the ground plane: everything within reach drawn as grass
        double reach = 30000;
        quad(groundCorner(-reach, -reach, k), groundCorner(reach, -reach, k), groundCorner(reach, reach, k), groundCorner(-reach, reach, k), 0xFF5B8A3F);
        // streets and highways, flat on the ground
        for (int[] r : STREETS) line(r[0], r[1], r[2], r[3], 9, 0xFF3A3A40, k);
        for (int[] r : ROADS) line(r[0], r[1], r[2], r[3], 19, r[4] == 1 ? 0xFF8A8FA0 : 0xFF2E2E34, k);
        // the places: every column, far ones first
        List<double[]> cols = new ArrayList<>();
        for (Mini m : MINIS)
            for (int i = 0; i < m.nw; i++)
                for (int j = 0; j < m.nd; j++) {
                    int o = (i + j * m.nw) * 4;
                    int h = m.data[o] & 0xFF;
                    if (h == 255) continue;
                    double x = m.x0 + i * m.cell, z = m.z0 + j * m.cell;
                    double[] c = project(x + m.cell / 2.0, 0, z + m.cell / 2.0);
                    if (c[0] < -60 || c[0] > mapW + 60 || c[1] < -400 || c[1] > mapH + 60) continue;
                    int rgb = (m.data[o + 1] & 0xFF) << 16 | (m.data[o + 2] & 0xFF) << 8 | (m.data[o + 3] & 0xFF);
                    cols.add(new double[]{c[2], x, z, m.cell, h, rgb});
                }
        cols.sort((a, b) -> Double.compare(a[0], b[0]));
        for (double[] c : cols) column(c[1], c[2], c[3], c[4], (int) c[5], k);
        lastColumns = cols.size();
        NativeImage img = new NativeImage(imgW, imgH, false);
        for (int y = 0; y < imgH; y++) for (int x = 0; x < imgW; x++) img.setPixel(x, y, px[x + y * imgW]);
        if (texture != null) minecraft.getTextureManager().release(TEX);
        texture = new DynamicTexture(() -> "girlfriend travel map", img);
        minecraft.getTextureManager().register(TEX, texture);
        lastDrawNanos = System.nanoTime() - t0;
        dirty = false;
    }

    private double[] groundCorner(double x, double z, double k) {
        double[] p = project(cx + x, 0, cz + z);
        return new double[]{p[0] * k, p[1] * k};
    }

    /** One column: its two sides that face you, then its top. */
    private void column(double x, double z, double cell, double h, int rgb, double k) {
        double hh = Math.max(0.6, h);
        double[][] base = new double[4][], top = new double[4][];
        double[][] corners = {{x, z}, {x + cell, z}, {x + cell, z + cell}, {x, z + cell}};
        for (int i = 0; i < 4; i++) {
            double[] b = project(corners[i][0], 0, corners[i][1]), t = project(corners[i][0], hh, corners[i][1]);
            base[i] = new double[]{b[0] * k, b[1] * k, b[2]};
            top[i] = new double[]{t[0] * k, t[1] * k};
        }
        int argb = 0xFF000000 | rgb;
        if (h >= 2) for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            // a side faces you when its middle is nearer than the column's middle
            double mid = (base[i][2] + base[j][2]) / 2, centre = (base[0][2] + base[2][2]) / 2;
            if (mid <= centre) continue;
            double shade = i % 2 == 0 ? 0.72 : 0.56;
            quad(base[i], base[j], top[j], top[i], darker(argb, shade));
        }
        quad(top[0], top[1], top[2], top[3], h >= 2 ? argb : darker(argb, 0.95));
    }

    /** A road flat on the ground, w blocks wide. */
    private void line(double x0, double z0, double x1, double z1, double w, int argb, double k) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        if (len < 1) return;
        double nx = -(z1 - z0) / len * w / 2, nz = (x1 - x0) / len * w / 2;
        double[] a = project(x0 + nx, 0, z0 + nz), b = project(x1 + nx, 0, z1 + nz), c = project(x1 - nx, 0, z1 - nz), d = project(x0 - nx, 0, z0 - nz);
        // never thinner than a pixel
        double[] pa = {a[0] * k, a[1] * k}, pb = {b[0] * k, b[1] * k}, pc = {c[0] * k, c[1] * k}, pd = {d[0] * k, d[1] * k};
        if (Math.hypot(pa[0] - pd[0], pa[1] - pd[1]) < 1.2) {
            pc = new double[]{pb[0] + 0.7, pb[1] + 0.7};
            pd = new double[]{pa[0] + 0.7, pa[1] + 0.7};
        }
        quad(pa, pb, pc, pd, argb);
    }

    /** Fills a four-sided shape (convex) with one colour. */
    private void quad(double[] a, double[] b, double[] c, double[] d, int argb) {
        double[][] p = {a, b, c, d};
        double minY = Math.min(Math.min(a[1], b[1]), Math.min(c[1], d[1])), maxY = Math.max(Math.max(a[1], b[1]), Math.max(c[1], d[1]));
        int y0 = Math.max(0, (int) Math.floor(minY)), y1 = Math.min(imgH - 1, (int) Math.ceil(maxY));
        if (y1 < y0) return;
        double minX = Math.min(Math.min(a[0], b[0]), Math.min(c[0], d[0])), maxX = Math.max(Math.max(a[0], b[0]), Math.max(c[0], d[0]));
        if (maxX < 0 || minX >= imgW) return;
        if (maxY - minY < 1 && maxX - minX < 1) {
            int x = (int) Math.floor((minX + maxX) / 2), y = (int) Math.floor((minY + maxY) / 2);
            if (x >= 0 && x < imgW && y >= 0 && y < imgH) px[x + y * imgW] = argb;
            return;
        }
        for (int y = y0; y <= y1; y++) {
            double sy = y + 0.5, lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                double[] e0 = p[i], e1 = p[(i + 1) % 4];
                if ((e0[1] <= sy && e1[1] > sy) || (e1[1] <= sy && e0[1] > sy)) {
                    double xx = e0[0] + (sy - e0[1]) / (e1[1] - e0[1]) * (e1[0] - e0[0]);
                    lo = Math.min(lo, xx);
                    hi = Math.max(hi, xx);
                }
            }
            if (lo > hi) continue;
            int xa = Math.max(0, (int) Math.floor(lo)), xb = Math.min(imgW - 1, (int) Math.ceil(hi) - 1);
            if (xb < xa && xa < imgW) xb = xa;
            for (int x = xa; x <= xb; x++) px[x + y * imgW] = argb;
        }
    }

    private static int darker(int argb, double k) {
        int r = (int) (((argb >> 16) & 255) * k), g = (int) (((argb >> 8) & 255) * k), b = (int) ((argb & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int lerp(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    // ---------------------------------------------------------------- on screen

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        long now = System.currentTimeMillis();
        if (dirty && (texture == null || now - lastDraw > 60)) {
            lastDraw = now;
            draw();
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.fill(mapX - 2, mapY - 2, mapX + mapW + 2, mapY + mapH + 2, 0xFF6B3A5C);
        graphics.blit(TEX, mapX, mapY, mapX + mapW, mapY + mapH, 0f, 1f, 0f, 1f);
        graphics.text(font, "☎ Travel map — click a payphone, then Go there.  Drag to move, scroll to zoom.", mapX, 8, 0xFFF5A9F2, true);
        // place names, where they fit (never one on top of another: the bigger place's name wins)
        List<int[]> taken = new ArrayList<>();
        List<Label> byArea = new ArrayList<>(LABELS);
        byArea.sort((x, y) -> Long.compare((long) (y.x1 - y.x0) * (y.z1 - y.z0), (long) (x.x1 - x.x0) * (x.z1 - x.z0)));
        for (Label l : byArea) {
            double[] p = project((l.x0 + l.x1) / 2.0, 0, (l.z0 + l.z1) / 2.0);
            if (p[0] < 10 || p[0] > mapW - 10 || p[1] < 10 || p[1] > mapH - 4) continue;
            int w = font.width(l.name), x = mapX + (int) p[0] - w / 2, y = mapY + (int) p[1] + 4;
            boolean clash = false;
            for (int[] t : taken) if (x < t[2] + 3 && t[0] < x + w + 3 && y < t[3] + 1 && t[1] < y + 10) clash = true;
            if (clash) continue;
            taken.add(new int[]{x, y, x + w, y + 9});
            graphics.fill(x - 2, y - 1, x + w + 2, y + 9, 0x88000000);
            graphics.text(font, l.name, x, y, 0xFFFFFFFF, true);
        }
        // you and her
        double[] me = project(youX, 0, youZ);
        if (inMap(me)) graphics.text(font, "▼ you", mapX + (int) me[0] - 3, mapY + (int) me[1] - 9, 0xFFFFFFFF, true);
        if (herX != Integer.MIN_VALUE) {
            double[] her = project(herX, 0, herZ);
            if (inMap(her)) graphics.text(font, "♥", mapX + (int) her[0] - 2, mapY + (int) her[1] - 8, 0xFFF0569B, true);
        }
        // the payphones: little pink phones on posts, standing up out of the map
        Phone hover = null;
        for (Phone ph : PHONES) {
            double[] b = project(ph.x + 0.5, 0, ph.z + 0.5);
            if (!inMap(b)) continue;
            int x = mapX + (int) b[0], y = mapY + (int) b[1];
            boolean on = ph == picked;
            graphics.fill(x, y - 10, x + 1, y, 0xFF2A2030);
            graphics.fill(x - 4, y - 18, x + 5, y - 9, on ? 0xFFFFE070 : 0xFFF0569B);
            graphics.fill(x - 3, y - 17, x + 4, y - 10, on ? 0xFFFFF2B0 : 0xFFFF8CC4);
            graphics.text(font, "☎", x - 3, y - 17, 0xFF3A1030, false);
            if (Math.abs(mouseX - x) <= 6 && mouseY >= y - 19 && mouseY <= y + 1) hover = ph;
        }
        Phone show = hover != null ? hover : picked;
        if (show != null) {
            int d = (int) Math.hypot(show.x - youX, show.z - youZ);
            String t = "☎ " + show.name + "  (" + (d < 1000 ? d + " blocks" : String.format(java.util.Locale.ROOT, "%.1f km", d / 1000.0)) + ")";
            int bx = mapX + mapW + 6;
            graphics.fill(bx - 2, mapY + 84, bx + 112, mapY + 112, 0xCC1E1424);
            for (int i = 0; i < 2; i++) {
                String part = i == 0 ? font.plainSubstrByWidth(t, 108) : t.substring(Math.min(t.length(), font.plainSubstrByWidth(t, 108).length()));
                graphics.text(font, part, bx, mapY + 88 + i * 11, 0xFFFFE6A0, false);
            }
        }
        if (go != null) go.active = picked != null;
    }

    private boolean inMap(double[] p) {
        return p[0] >= 0 && p[0] < mapW && p[1] >= 0 && p[1] < mapH;
    }

    /** The payphone at a spot on the screen, or null. */
    Phone phoneAt(double mx, double my) {
        Phone best = null;
        double bd = 12;
        for (Phone ph : PHONES) {
            double[] b = project(ph.x + 0.5, 0, ph.z + 0.5);
            double d = Math.hypot(mapX + b[0] - mx, mapY + b[1] - 13 - my);
            if (d < bd) {
                bd = d;
                best = ph;
            }
        }
        return best;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (mx >= mapX && mx < mapX + mapW && my >= mapY && my < mapY + mapH) {
            Phone ph = phoneAt(mx, my);
            if (ph != null) {
                picked = ph;
                if (minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f);
                if (doubleClick && minecraft.player != null) {
                    minecraft.player.connection.sendCommand("girlfriend phone " + ph.index());
                    onClose();
                }
                return true;
            }
            dragging = true;
            dragX = mx;
            dragY = my;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        // move the view with the drag (the other way round in the turned map)
        double c = Math.cos(yaw), s = Math.sin(yaw);
        double u = -(event.x() - dragX) / scale, v = -(event.y() - dragY) / (scale * TILT);
        cx += u * c + v * s;
        cz += -u * s + v * c;
        dragX = event.x();
        dragY = event.y();
        dirty = true;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy != 0) zoom(sy > 0 ? 1.25 : 0.8);
        return true;
    }

    @Override
    public void removed() {
        if (texture != null) {
            minecraft.getTextureManager().release(TEX);
            texture = null;
        }
        if (last == this) last = null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** For tests: pick payphone number i (as the server numbered them). */
    public void testPick(int i) {
        for (Phone ph : PHONES) if (ph.index() == i) picked = ph;
    }

    public void testTurn(double a) {
        turn(a);
    }
}
