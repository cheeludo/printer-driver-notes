package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.List;
import java.util.Locale;

/** Clothing items made at the Sewing Table: which template, its colours and pattern. */
public final class Clothing {
    public static final String TAG = "gf_clothing";
    public static final List<String> PATTERNS = List.of("solid", "stripes", "dots", "plaid", "hearts", "checker", "gingham", "leopard", "zebra", "stars", "lace", "floral", "latex", "metallic", "sequins");

    /** Sewing palette: name, RGB. */
    public static final String[] COLOR_NAMES = {
        "White", "Cream", "Light Gray", "Gray", "Charcoal", "Black",
        "Baby Pink", "Pink", "Hot Pink", "Red", "Cherry", "Peach",
        "Orange", "Yellow", "Butter", "Mint", "Lime", "Green",
        "Sky", "Light Blue", "Blue", "Navy", "Lavender", "Purple",
        "Brown", "Tan"
    };
    public static final int[] COLORS = {
        0xFFFFFF, 0xFFF4DC, 0xC8C8CC, 0x8A8F9A, 0x3C3C44, 0x1E1E22,
        0xFFD1E3, 0xF4A6C8, 0xF0569B, 0xD93A3A, 0xA81E3C, 0xFFC4A8,
        0xF5913C, 0xF5D33C, 0xFFE89A, 0xA8EBC8, 0x8FD44A, 0x3E8E52,
        0xB8E2FF, 0x9AD0F5, 0x4A7FE0, 0x2A3566, 0xD8C2F5, 0x8A5AC8,
        0x7A5236, 0xD2B48C
    };

    /** One worn piece. Colours are 0xRRGGBB. */
    public record Piece(String template, int color, int color2, String pattern) {
        /** "template:RRGGBB:RRGGBB:pattern" (also used as the synced/cached key). */
        public String encode() {
            return template + ":" + hex(color) + ":" + hex(color2) + ":" + pattern;
        }

        public static Piece decode(String s) {
            String[] p = s.split(":");
            if (p.length < 4) return null;
            try {
                return new Piece(p[0], Integer.parseInt(p[1], 16), Integer.parseInt(p[2], 16), p[3]);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        public ClothingDef def() {
            return GirlfriendContent.clothing(template);
        }
    }

    private Clothing() {
    }

    public static boolean isClothing(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ItemRegistry.CLOTHING) && read(stack) != null;
    }

    public static Piece read(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ItemRegistry.CLOTHING)) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag root = data.copyTag();
        CompoundTag t = root.getCompoundOrEmpty(TAG);
        String template = t.getStringOr("template", "");
        if (template.isEmpty()) return null;
        return new Piece(template, t.getIntOr("color", 0xFFFFFF), t.getIntOr("color2", 0xFFFFFF), t.getStringOr("pattern", "solid"));
    }

    public static ItemStack create(Piece piece) {
        ClothingDef def = piece.def();
        ItemStack stack = new ItemStack(ItemRegistry.CLOTHING);
        CompoundTag t = new CompoundTag();
        t.putString("template", piece.template());
        t.putInt("color", piece.color());
        t.putInt("color2", piece.color2());
        t.putString("pattern", piece.pattern());
        CompoundTag root = new CompoundTag();
        root.put(TAG, t);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(piece.color()));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(piece.template(), def == null ? "top" : def.slot), List.of()));
        stack.set(DataComponents.ITEM_NAME, Component.literal(displayName(piece)));
        return stack;
    }

    public static String displayName(Piece piece) {
        ClothingDef def = piece.def();
        String name = def == null ? piece.template() : def.name;
        String pattern = switch (piece.pattern()) {
            case "stripes" -> "Striped ";
            case "dots" -> "Polka-Dot ";
            case "plaid" -> "Plaid ";
            case "hearts" -> "Heart ";
            default -> "";
        };
        return colorName(piece.color()) + " " + pattern + name;
    }

    public static String colorName(int rgb) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == (rgb & 0xFFFFFF)) return COLOR_NAMES[i];
        return "Custom";
    }

    private static String hex(int c) {
        return String.format(Locale.ROOT, "%06X", c & 0xFFFFFF);
    }

    /** Is pattern colour 2 used at this skin pixel (0..63)? */
    public static boolean patternAt(String pattern, int x, int y) {
        return switch (pattern) {
            case "stripes" -> (y / 2) % 2 == 1;
            case "dots" -> (x % 4 == 1) && (y % 4 == 1) || (x % 4 == 3) && (y % 4 == 3);
            case "plaid" -> x % 4 == 0 || y % 4 == 0;
            case "hearts" -> heart(x % 6, y % 6);
            default -> false;
        };
    }

    /**
     * The pattern at a point given in skin units (64 across) but finer than a unit: the newer patterns are drawn at
     * the skin's full detail (a 512 skin gets 8 pattern pixels to a unit), the first five as they always were.
     */
    public static boolean patternAtFine(String pattern, double fx, double fy) {
        return switch (pattern) {
            case "checker" -> (((int) Math.floor(fx / 2) + (int) Math.floor(fy / 2)) & 1) == 1;
            case "gingham" -> mod(fx, 2.5) < 0.55 || mod(fy, 2.5) < 0.55;
            case "leopard" -> leopardTone(fx, fy) == 1;
            case "zebra" -> Math.sin(fy * 1.5 + Math.sin(fx * 0.55) * 1.8 + Math.sin(fx * 0.17 + fy * 0.3)) > 0.35;
            case "stars" -> {
                double cx = mod(fx + (Math.floor(fy / 4) % 2) * 2, 4) - 2, cy = mod(fy, 4) - 2;
                double ax = Math.abs(cx), ay = Math.abs(cy);
                yield ax + ay < 0.45 || (ax < 0.13 && ay < 1.1) || (ay < 0.13 && ax < 1.1);
            }
            case "lace" -> {
                double a = mod(fx + fy, 1.6) - 0.8, b = mod(fx - fy + 1000, 1.6) - 0.8;
                double sx = mod(fx, 1.6) - 0.8, sy = mod(fy, 1.6) - 0.8;
                yield Math.abs(a) < 0.11 || Math.abs(b) < 0.11 || Math.hypot(sx, sy) < 0.22;
            }
            case "floral" -> {
                double cx = mod(fx + (Math.floor(fy / 4) % 2) * 2, 4) - 2, cy = mod(fy, 4) - 2;
                boolean petal = false;
                for (int k = 0; k < 5 && !petal; k++) {
                    double ang = k * Math.PI * 2 / 5 - Math.PI / 2;
                    if (Math.hypot(cx - Math.cos(ang) * 0.62, cy - Math.sin(ang) * 0.62) < 0.42) petal = true;
                }
                yield petal && Math.hypot(cx, cy) > 0.22;
            }
            default -> patternAt(pattern, (int) Math.floor(fx), (int) Math.floor(fy));
        };
    }

    /** Classic leopard print: a warm tan with dark brown rosettes (what choosing Leopard starts from). */
    public static final int LEOPARD_BASE = 0xD9A55B, LEOPARD_SPOT = 0x2B1A10;

    /**
     * Leopard print at (fx, fy) in skin units: 0 the ground, 1 the dark of a rosette (its broken ring, or a small solid
     * spot between them), 2 a rosette's warmer middle.
     */
    public static int leopardTone(double fx, double fy) {
        double c = 2.6;
        int cx = (int) Math.floor(fx / c), cy = (int) Math.floor(fy / c);
        int tone = 0;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++) {
                long h = hash(cx + dx, cy + dy);
                double px = (cx + dx + 0.25 + 0.5 * ((h & 0xFF) / 255.0)) * c, py = (cy + dy + 0.25 + 0.5 * (((h >> 8) & 0xFF) / 255.0)) * c;
                double r = 0.75 + 0.35 * (((h >> 16) & 0xFF) / 255.0), d = Math.hypot(fx - px, fy - py) / r;
                if ((h >> 24 & 7) == 0) {
                    // a small solid spot, not a rosette
                    if (d < 0.42) return 1;
                    continue;
                }
                double ang = Math.atan2(fy - py, fx - px);
                if (d > 0.55 && d < 0.95 && Math.sin(ang * 3 + (h & 7)) > -0.55) return 1;
                if (d <= 0.55) tone = 2;
            }
        return tone;
    }

    /**
     * The piece in a pattern. Leopard starts from the classic tan and brown (then any colour can be picked); the others
     * keep the piece's colours.
     */
    public static Piece withPattern(Piece p, String pattern) {
        if (pattern.equals("leopard") && !p.pattern().equals("leopard")) return new Piece(p.template(), LEOPARD_BASE, LEOPARD_SPOT, pattern);
        return new Piece(p.template(), p.color(), p.color2(), pattern);
    }

    /**
     * Latex: the piece's colour, deep in the shadows and glossy. One broad, soft highlight runs down the front of each
     * part (where the light falls), a narrow second one near its far edge, a fainter one on the back, hardly any on her
     * sides, and the edges darken where the surface turns away. grey is the piece's own shading (0-255) at that spot;
     * (fx, fy) where it is, in skin units.
     */
    public static int latexShade(int rgb, int grey, double fx, double fy) {
        double g = grey / 255.0;
        double[] f = face(fx, fy); // {kind, across 0..1, down 0..1}
        double lu = f[1], lv = f[2];
        double body = 0.28 + 0.82 * g * g;
        double edge = 1 - 0.35 * Math.pow(Math.abs(lu - 0.5) * 2, 3);
        double spec = switch ((int) f[0]) {
            case 0 -> 0.95 * gauss(lu - 0.33, 0.17) + 0.4 * gauss(lu - 0.82, 0.06);  // front
            case 1 -> 0.55 * gauss(lu - 0.4, 0.16);                                  // back
            case 2 -> 0.22 * gauss(lu - 0.5, 0.22);                                  // her sides
            default -> 0.3;                                                           // tops and soles
        };
        // brightest up high on each part, easing off lower down
        spec *= (0.72 + 0.28 * Math.cos(lv * Math.PI * 0.9)) * (0.75 + 0.25 * g);
        spec = Math.min(1, spec);
        int out = 0;
        for (int sh : new int[]{16, 8, 0}) {
            double c = ((rgb >> sh) & 0xFF) * body * edge;
            c = c + (245 - c) * 0.85 * spec;
            out |= (int) Math.max(0, Math.min(255, Math.round(c))) << sh;
        }
        return out;
    }

    /**
     * Metallic: the piece's colour as polished metal (gold in gold, silver in grey or white, rose gold in pink...). Like
     * chrome it shows the world around it: a bright sky reflected high on each part, a dark horizon line across the
     * middle, the warmer ground below, a hard narrow highlight down the front and a softer one on the back, and its
     * own colour in every reflection (metal tints what it reflects). grey is the piece's own shading (0-255).
     */
    public static int metallicShade(int rgb, int grey, double fx, double fy) {
        double g = grey / 255.0;
        double[] f = face(fx, fy);
        double lu = f[1], lv = f[2];
        // the reflected world, top to bottom of each part
        double env;
        if (lv < 0.4) env = 1.25 - 0.55 * lv;                        // the sky
        else if (lv < 0.5) env = 1.03 - 5.3 * (lv - 0.4);           // into the horizon
        else if (lv < 0.56) env = 0.5;                               // the horizon line
        else env = 0.62 + 0.45 * (lv - 0.56);                          // the ground, lighter toward her feet
        if (f[0] == 2) env *= 0.78;                                   // her sides see less sky
        if (f[0] == 3) env = 1.1;
        double edge = 1 - 0.4 * Math.pow(Math.abs(lu - 0.5) * 2, 3);
        double spec = switch ((int) f[0]) {
            case 0 -> 1.0 * gauss(lu - 0.3, 0.07) + 0.45 * gauss(lu - 0.78, 0.05);
            case 1 -> 0.6 * gauss(lu - 0.4, 0.08);
            case 2 -> 0.3 * gauss(lu - 0.5, 0.12);
            default -> 0.4;
        } * (lv < 0.45 ? 1 : 0.45);
        spec = Math.min(1, spec);
        int out = 0;
        for (int sh : new int[]{16, 8, 0}) {
            double c = (rgb >> sh) & 0xFF;
            double tint = c * 0.55 + 115;                            // a highlight on metal is pale, but still its colour
            double v = c * env * edge * (0.62 + 0.38 * g);
            v = v + (Math.min(255, tint * 1.25) - v) * spec;
            out |= (int) Math.max(0, Math.min(255, Math.round(v))) << sh;
        }
        return out;
    }

    /**
     * Sequins: little discs of the piece's colour, each catching the light a bit differently (some bright, some dim, a
     * few flashing nearly white), a fine dark line where they overlap, over the piece's own shading.
     */
    public static int sequinShade(int rgb, int grey, double fx, double fy) {
        double g = grey / 255.0;
        int cx = (int) Math.floor(fx * 2), cy = (int) Math.floor(fy * 2);   // a sequin every half skin unit
        long h = (cx * 73856093L) ^ (cy * 19349663L);
        h ^= (h >>> 13);
        h *= 0x5DEECE66DL;
        double r = ((h >>> 16) & 0xFFFF) / 65535.0;
        double lit = 0.78 + 0.4 * r;
        boolean glint = ((h >>> 33) & 7) == 0;
        double ux = fx * 2 - cx, uy = fy * 2 - cy;
        boolean rim = ux < 0.12 || uy < 0.12;                                    // where the next row overlaps
        int out = 0;
        for (int sh : new int[]{16, 8, 0}) {
            double c = (rgb >> sh) & 0xFF;
            double v = c * lit * (0.55 + 0.45 * g);
            if (glint) v = v + (Math.min(255, c * 0.4 + 170) - v) * 0.85;
            if (rim) v *= 0.55;
            out |= (int) Math.max(0, Math.min(255, Math.round(v))) << sh;
        }
        return out;
    }

    private static double gauss(double d, double w) {
        return Math.exp(-(d * d) / (w * w));
    }

    /** The parts of her (and the layer out from each): u, v of the box's corner in the skin, and its width, height, depth. */
    private static final int[][] BOXES = {
        {16, 16, 8, 12, 4}, {0, 16, 4, 12, 4}, {40, 16, 3, 12, 4}, {16, 48, 4, 12, 4}, {32, 48, 3, 12, 4},
        {16, 32, 8, 12, 4}, {0, 32, 4, 12, 4}, {40, 32, 3, 12, 4}, {0, 48, 4, 12, 4}, {48, 48, 3, 12, 4}};

    /**
     * Which side of her a spot of skin is on (0 front, 1 back, 2 her sides, 3 the top or bottom of a part), and where on
     * that side: across it 0 to 1 (left to right as you look at it) and down it 0 to 1.
     */
    static double[] face(double fx, double fy) {
        for (int[] b : BOXES) {
            int u = b[0], v = b[1], w = b[2], h = b[3], d = b[4];
            if (fx < u || fx >= u + 2 * d + 2 * w || fy < v || fy >= v + d + h) continue;
            if (fy < v + d) return new double[]{3, 0.5, 0.5};
            double x = fx - u, down = (fy - v - d) / h;
            if (x < d) return new double[]{2, x / d, down};
            if (x < d + w) return new double[]{0, (x - d) / w, down};
            if (x < 2 * d + w) return new double[]{2, (x - d - w) / d, down};
            return new double[]{1, (x - 2 * d - w) / w, down};
        }
        return new double[]{0, ((fx % 4) + 4) % 4 / 4, 0.5};
    }

    /**
     * Skin-tight: where a pixel on her body takes its piece's outer-layer drawing from (the layer that sits a little out
     * from her), or null for her head or anywhere without one. (sx, sy) in skin units.
     */
    public static int[] outerOf(int sx, int sy) {
        if (sy >= 16 && sy < 32 && sx >= 0 && sx < 56) return new int[]{sx, sy + 16};   // right leg, body, right arm
        if (sy >= 48 && sx >= 16 && sx < 32) return new int[]{sx - 16, sy};              // left leg
        if (sy >= 48 && sx >= 32 && sx < 48) return new int[]{sx + 16, sy};              // left arm
        return null;
    }

    /** The outer layer of her body and limbs (not her head's hat layer). */
    public static boolean onOuterLayer(int sx, int sy) {
        return (sy >= 32 && sy < 48 && sx < 56) || (sy >= 48 && (sx < 16 || sx >= 48));
    }

    /** The colour a pattern puts at (fx, fy): a leopard rosette's middle is between its two colours, a little warmer. */
    public static int patternColor(Piece p, double fx, double fy) {
        if (p.pattern().equals("latex") || p.pattern().equals("metallic") || p.pattern().equals("sequins")) return p.color(); // (their shine is laid on: latexShade, metallicShade, sequinShade)
        if (p.pattern().equals("leopard")) {
            int t = leopardTone(fx, fy);
            if (t == 1) return p.color2();
            if (t == 2) {
                int a = p.color(), b = p.color2();
                int r = (int) (((a >> 16) & 0xFF) * 0.72 + ((b >> 16) & 0xFF) * 0.28), g = (int) (((a >> 8) & 0xFF) * 0.62 + ((b >> 8) & 0xFF) * 0.38), bl = (int) ((a & 0xFF) * 0.55 + (b & 0xFF) * 0.45);
                return r << 16 | g << 8 | bl;
            }
            return p.color();
        }
        return patternAtFine(p.pattern(), fx, fy) ? p.color2() : p.color();
    }

    private static double mod(double a, double m) {
        double r = a % m;
        return r < 0 ? r + m : r;
    }

    private static long hash(int x, int y) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 32);
    }

    private static boolean heart(int x, int y) {
        // 5x4 heart in a 6x6 tile
        return switch (y) {
            case 1 -> x == 1 || x == 3;
            case 2 -> x >= 0 && x <= 4;
            case 3 -> x >= 1 && x <= 3;
            case 4 -> x == 2;
            default -> false;
        };
    }
}
