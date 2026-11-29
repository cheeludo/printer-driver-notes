package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.client.car.Gps;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The city map (M, or 🗺 in the travel menu): the whole city from above, every block coloured by what's on it, the
 * places you can go, you, her, the police and your GPS mark. Click anywhere on it to drop a GPS pin there (then drive,
 * or press N in the car and she drives you); the list on the right pins the named places.
 */
public class CityMapScreen extends Screen {
    public static String data = "";
    private final Screen parent;
    private String shown = "\u0000";
    /** For tests: the last pin dropped by a click (x, z, label). */
    public static String lastClick = "";

    // the city, as the server described it
    private boolean city;
    private int x0, z0, size, P, ROAD, CELL;
    private final List<String> lots = new ArrayList<>();
    private record Place(String cmd, String label, int x, int z) {
    }
    private final List<Place> places = new ArrayList<>();
    // where the map sits on the screen
    private int mx, my, side, panelX, top, left, panelW, panelH;

    public CityMapScreen(Screen parent) {
        super(Component.literal("City map"));
        this.parent = parent;
        data = "";
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand("girlfriend map");
    }

    private void parse() {
        city = false;
        lots.clear();
        places.clear();
        for (String line : data.split("\n")) {
            String[] f = line.split("\\|", -1);
            try {
                switch (f[0]) {
                    case "city" -> {
                        x0 = Integer.parseInt(f[1]);
                        z0 = Integer.parseInt(f[2]);
                        size = Integer.parseInt(f[3]);
                        P = Integer.parseInt(f[4]);
                        ROAD = Integer.parseInt(f[5]);
                        CELL = Integer.parseInt(f[6]);
                        city = size > 0;
                    }
                    case "lots" -> lots.addAll(List.of(f[1].split(",")));
                    case "spot" -> places.add(new Place(f[1], f[2], Integer.parseInt(f[3]), Integer.parseInt(f[4])));
                    default -> {
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    private int span() {
        return size * P + ROAD;
    }

    @Override
    protected void init() {
        shown = data;
        parse();
        panelW = Math.min(width - 8, 420);
        panelH = Math.min(height - 8, 250);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        side = Math.min(panelH - 34, panelW - 150);
        mx = left + 8;
        my = top + 26;
        panelX = mx + side + 10;
        // the named places down the right: click to pin
        int y = top + 26;
        int bw = left + panelW - 8 - panelX;
        // one column of places, or two or three narrower ones when there are many
        int rows = Math.max(1, (top + panelH - 46 - y) / 18);
        int ncol = Math.min(3, Math.max(1, (places.size() + rows - 1) / rows));
        int cw = (bw - 4 * (ncol - 1)) / ncol;
        for (int i = 0; i < places.size() && i < rows * ncol; i++) {
            Place pl = places.get(i);
            String name = pl.label();
            int bx = panelX + (i / rows) * (cw + 4), by = y + (i % rows) * 18;
            String shown = name;
            while (shown.length() > 3 && font.width(shown) > cw - 8) shown = shown.substring(0, shown.length() - 2) + "…";
            Button b = Button.builder(Component.literal(shown), btn -> pin(pl.x(), pl.z(), name.replaceAll("^[^A-Za-z]+", ""))).bounds(bx, by, cw, 16).build();
            b.setTooltip(Tooltip.create(Component.literal(name.replaceAll("^[^A-Za-z]+", "") + ": mark it on your GPS")));
            addRenderableWidget(b);
        }
        addRenderableWidget(Button.builder(Component.literal("Clear pin"), b -> {
            if (minecraft.player != null) minecraft.player.connection.sendCommand("girlfriend gps clear");
        }).bounds(panelX, top + panelH - 24, (bw - 4) / 2, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(panelX + (bw - 4) / 2 + 4, top + panelH - 24, (bw - 4) / 2, 18).build());
    }

    private void pin(int x, int z, String label) {
        if (minecraft.player == null) return;
        lastClick = x + "|" + z + "|" + label;
        minecraft.player.connection.sendCommand("girlfriend gpsat " + x + " " + z + " " + label);
        minecraft.gui.setScreen(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (!shown.equals(data)) rebuildWidgets();
    }

    // ---------------------------------------------------------------- world <-> screen

    /** The area the map covers: the city plus a margin, or around you when there's no city. */
    private double[] view() {
        if (city) {
            // the city, and everything built round it (the beach, the districts...), as a square
            double ax = x0, az = z0, bx = x0 + span(), bz = z0 + span();
            for (Place pl : places) {
                if (Math.abs(pl.x() - (x0 + span() / 2.0)) > 900 || Math.abs(pl.z() - (z0 + span() / 2.0)) > 900) continue; // far-off places stay on the list only
                ax = Math.min(ax, pl.x() - 30);
                az = Math.min(az, pl.z() - 30);
                bx = Math.max(bx, pl.x() + 30);
                bz = Math.max(bz, pl.z() + 30);
            }
            double size = Math.max(bx - ax, bz - az) + 48;
            return new double[]{(ax + bx) / 2 - size / 2, (az + bz) / 2 - size / 2, size};
        }
        double cx = minecraft.player == null ? 0 : minecraft.player.getX(), cz = minecraft.player == null ? 0 : minecraft.player.getZ();
        return new double[]{cx - 200, cz - 200, 400};
    }

    private int sx(double wx) {
        double[] v = view();
        return mx + (int) Math.round((wx - v[0]) / v[2] * side);
    }

    private int sy(double wz) {
        double[] v = view();
        return my + (int) Math.round((wz - v[1]) / v[2] * side);
    }

    private double wx(double px) {
        double[] v = view();
        return v[0] + (px - mx) / side * v[2];
    }

    private double wz(double py) {
        double[] v = view();
        return v[1] + (py - my) / side * v[2];
    }

    static int colour(String kind) {
        return switch (kind) {
            case "park", "garden" -> 0xFF4E8B4A;
            case "sky" -> 0xFF35405E;
            case "office" -> 0xFF4C6A8C;
            case "apartments" -> 0xFF8C7660;
            case "houses" -> 0xFFA88E6E;
            case "shops" -> 0xFFC28A4A;
            case "plaza" -> 0xFFA9A6A0;
            case "parking" -> 0xFF6A6A70;
            case "cafe" -> 0xFF9A6A48;
            case "casino" -> 0xFFC9A53A;
            case "club" -> 0xFF8E4BC4;
            case "gas" -> 0xFFC24848;
            case "customs" -> 0xFFE86FB0;
            default -> 0xFF5A5560;
        };
    }

    static String name(String kind) {
        return switch (kind) {
            case "park" -> "Park";
            case "garden" -> "Garden";
            case "sky" -> "Skyscraper";
            case "office" -> "Offices";
            case "apartments" -> "Apartments";
            case "houses" -> "Houses";
            case "shops" -> "Shops";
            case "plaza" -> "Plaza";
            case "parking" -> "Parking";
            case "cafe" -> "Café";
            case "casino" -> "Casino";
            case "club" -> "Night Heart Club";
            case "gas" -> "Gas station";
            case "customs" -> "Pink Customs";
            default -> kind;
        };
    }

    /** The block under a world spot, or null (a street, or outside the city). */
    private String lotAt(double x, double z) {
        if (!city || lots.size() != size * size) return null;
        int tx = (int) Math.floor((x - x0 - ROAD) / P), tz = (int) Math.floor((z - z0 - ROAD) / P);
        if (tx < 0 || tz < 0 || tx >= size || tz >= size) return null;
        double lx = x - (x0 + ROAD + tx * P), lz = z - (z0 + ROAD + tz * P);
        if (lx < 0 || lz < 0 || lx >= CELL || lz >= CELL) return null;
        return lots.get(tx * size + tz);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (clickAt(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    /** For tests: whether the server's map arrived, the city's in it, and how many blocks it knows. */
    public String state() {
        return "city=" + city + " lots=" + lots.size() + " places=" + places.size();
    }

    /** For tests: where a world spot is on the screen. */
    public int[] screenPos(double x, double z) {
        return new int[]{sx(x), sy(z)};
    }

    /** For tests: the middle of the first block of a kind, in the world (or null). */
    public double[] lotCentre(String kind) {
        if (!city) return null;
        for (int tx = 0; tx < size; tx++) for (int tz = 0; tz < size; tz++)
            if (lots.size() == size * size && lots.get(tx * size + tz).equals(kind)) return new double[]{x0 + ROAD + tx * P + CELL / 2.0, z0 + ROAD + tz * P + CELL / 2.0};
        return null;
    }

    /** A click on the map drops a pin there. */
    public boolean clickAt(double px, double py) {
        if (px >= mx && px < mx + side && py >= my && py < my + side) {
            double x = wx(px), z = wz(py);
            String lot = lotAt(x, z);
            String label;
            if (lot != null && !List.of("sky", "office", "apartments", "houses", "garden", "parking").contains(lot)) {
                // a named block: pin its middle (the street in front, really) with its name
                int tx = (int) Math.floor((x - x0 - ROAD) / P), tz = (int) Math.floor((z - z0 - ROAD) / P);
                x = x0 + ROAD + tx * P + CELL / 2.0;
                z = z0 + ROAD + tz * P + CELL + ROAD / 2.0;
                label = name(lot);
            } else label = lot != null ? name(lot) : "Map pin";
            pin((int) Math.floor(x), (int) Math.floor(z), label);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- drawing

    /** A filled box, cut to the map's edges. */
    private void clip(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
        int a = Math.max(mx, Math.min(x1, x2)), b = Math.max(my, Math.min(y1, y2)), cc = Math.min(mx + side, Math.max(x1, x2)), d = Math.min(my + side, Math.max(y1, y2));
        if (cc > a && d > b) g.fill(a, b, cc, d, c);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, 0xFFFF7EB6);
        g.fill(left, top, left + panelW, top + panelH, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, "🗺 City map", left + 8, top + 8, 0xFFFF7EB6, true);
        String hint = "Click the map to drop a GPS pin";
        g.text(font, hint, left + panelW - 8 - font.width(hint), top + 9, 0xFFA99BB0, false);
        // the map
        clip(g, mx, my, mx + side, my + side, 0xFF2A3A2A);
        if (city) {
            // streets first (the whole city is road, then the blocks go on top)
            clip(g, sx(x0), sy(z0), sx(x0 + span()), sy(z0 + span()), 0xFF3A3A40);
            for (int tx = 0; tx < size; tx++) for (int tz = 0; tz < size; tz++) {
                int lx = x0 + ROAD + tx * P, lz = z0 + ROAD + tz * P;
                String kind = lots.size() == size * size ? lots.get(tx * size + tz) : "";
                clip(g, sx(lx), sy(lz), sx(lx + CELL), sy(lz + CELL), colour(kind));
            }
            // the big park joins its blocks up (the streets between them are lawn)
            if (lots.size() == size * size) {
                int pa0 = Integer.MAX_VALUE, pa1 = -1, pc0 = Integer.MAX_VALUE, pc1 = -1;
                for (int tx = 0; tx < size; tx++) for (int tz = 0; tz < size; tz++) if (lots.get(tx * size + tz).equals("park")) {
                    pa0 = Math.min(pa0, tx);
                    pa1 = Math.max(pa1, tx);
                    pc0 = Math.min(pc0, tz);
                    pc1 = Math.max(pc1, tz);
                }
                if (pa1 >= 0) {
                    clip(g, sx(x0 + ROAD + pa0 * P), sy(z0 + ROAD + pc0 * P), sx(x0 + ROAD + pa1 * P + CELL), sy(z0 + ROAD + pc1 * P + CELL), colour("park"));
                    int cxp = (sx(x0 + ROAD + pa0 * P) + sx(x0 + ROAD + pa1 * P + CELL)) / 2, cyp = (sy(z0 + ROAD + pc0 * P) + sy(z0 + ROAD + pc1 * P + CELL)) / 2;
                    clip(g, cxp - 6, cyp - 4, cxp + 6, cyp + 4, 0xFF4A7FBF); // the lake
                }
                // names on the special blocks
                for (int tx = 0; tx < size; tx++) for (int tz = 0; tz < size; tz++) {
                    String kind = lots.get(tx * size + tz);
                    String label = switch (kind) {
                        case "club" -> "Club";
                        case "casino" -> "Casino";
                        case "gas" -> "Gas";
                        case "customs" -> "Customs";
                        case "cafe" -> "Café";
                        case "plaza" -> "Plaza";
                        default -> null;
                    };
                    if (label == null) continue;
                    int cx = (sx(x0 + ROAD + tx * P) + sx(x0 + ROAD + tx * P + CELL)) / 2, cy = (sy(z0 + ROAD + tz * P) + sy(z0 + ROAD + tz * P + CELL)) / 2;
                    int w = sx(x0 + CELL) - sx(x0);
                    if (font.width(label) <= w + 6) g.centeredText(font, label, cx, cy - 4, 0xFFFFFFFF);
                }
            }
        } else {
            g.centeredText(font, "No city yet", mx + side / 2, my + side / 2 - 10, 0xFFEDE3F0);
            g.centeredText(font, "/girlfriend city builds one", mx + side / 2, my + side / 2 + 2, 0xFFA99BB0);
        }
        // places: small pink squares, with their names when they're out on their own
        for (Place pl : places) {
            int px = sx(pl.x()), py = sy(pl.z());
            if (px < mx || py < my || px >= mx + side || py >= my + side) continue;
            clip(g, px - 2, py - 2, px + 3, py + 3, 0xFF000000);
            clip(g, px - 1, py - 1, px + 2, py + 2, 0xFFFF9FCF);
            boolean inCity = city && pl.x() >= x0 && pl.x() <= x0 + span() && pl.z() >= z0 && pl.z() <= z0 + span();
            if (!inCity) {
                String n = pl.label().replaceAll("^[^A-Za-z]+", "");
                int tw = font.width(n);
                int tx = Math.min(px + 4, mx + side - tw - 1);
                if (py - 4 >= my && py + 5 <= my + side && tx >= mx) g.text(font, n, tx, py - 4, 0xFFFFE6F2, true);
            }
        }
        // the police, her, your GPS mark, you
        if (minecraft.level != null && minecraft.player != null) {
            int t = (int) (minecraft.level.getGameTime() / 6 % 2);
            for (var e : minecraft.level.entitiesForRendering()) {
                if (e instanceof CarEntity c && c.isPolice()) {
                    int px = sx(e.getX()), py = sy(e.getZ());
                    clip(g, px - 2, py - 2, px + 2, py + 2, t == 0 ? 0xFFFF3030 : 0xFF3A6BFF);
                }
            }
            GirlFriendEntity her = QuickKeys.mine(minecraft);
            if (her != null && her.getVehicle() != minecraft.player.getVehicle()) {
                int px = sx(her.getX()), py = sy(her.getZ());
                clip(g, px - 3, py - 3, px + 3, py + 3, 0xFF000000);
                clip(g, px - 2, py - 2, px + 2, py + 2, 0xFFFF5FA8);
            }
            if (Gps.active) {
                int px = sx(Gps.x), py = sy(Gps.z);
                for (int k = 0; k <= 3; k++) {
                    clip(g, px - (3 - k) - 1, py - k - 1, px + (3 - k) + 2, py - k, 0xFF000000);
                    clip(g, px - (3 - k) - 1, py + k, px + (3 - k) + 2, py + k + 1, 0xFF000000);
                }
                for (int k = 0; k <= 2; k++) {
                    clip(g, px - (2 - k), py - k, px + (2 - k) + 1, py - k + 1, 0xFFFF4FA0);
                    clip(g, px - (2 - k), py + k, px + (2 - k) + 1, py + k + 1, 0xFFFF4FA0);
                }
            }
            // you: a white arrow the way you're facing
            double yaw = Math.toRadians(minecraft.player.getYRot());
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            int px = sx(minecraft.player.getX()), py = sy(minecraft.player.getZ());
            for (int i = -1; i <= 4; i++) {
                int ax = px + (int) Math.round(fx * i), ay = py + (int) Math.round(fz * i);
                int w = i < 2 ? 2 : 1;
                clip(g, ax - w, ay - w, ax + w, ay + w, 0xFFFFFFFF);
            }
            clip(g, px - 1, py - 1, px + 1, py + 1, 0xFF000000);
        }
        // what's under the mouse
        if (mouseX >= mx && mouseX < mx + side && mouseY >= my && mouseY < my + side) {
            String lot = lotAt(wx(mouseX), wz(mouseY));
            String tip = lot != null ? name(lot) : city ? "Street" : "";
            if (!tip.isEmpty()) {
                int w = font.width(tip);
                g.fill(mouseX + 8, mouseY - 12, mouseX + 14 + w, mouseY, 0xE0000000);
                g.text(font, tip, mouseX + 11, mouseY - 10, 0xFFFFFFFF, false);
            }
        }
        if (places.isEmpty()) g.text(font, "Nothing built yet", panelX, top + 30, 0xFFA99BB0, false);
        // a tiny key
        int ky = top + panelH - 40;
        int kx = panelX;
        g.fill(kx, ky + 2, kx + 5, ky + 7, 0xFFFFFFFF);
        g.text(font, "you", kx + 7, ky, 0xFFEDE3F0, false);
        g.fill(kx + 32, ky + 2, kx + 37, ky + 7, 0xFFFF5FA8);
        g.text(font, "her", kx + 39, ky, 0xFFEDE3F0, false);
        g.fill(kx + 62, ky + 2, kx + 67, ky + 7, 0xFFFF4FA0);
        g.text(font, "pin", kx + 69, ky, 0xFFEDE3F0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
