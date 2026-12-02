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
    public static final List<String> PATTERNS = List.of("solid", "stripes", "dots", "plaid", "hearts", "checker", "gingham", "leopard", "zebra", "stars", "lace", "floral", "latex");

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
     * Latex: the piece's colour, deep in the shadows and glossy, with a bright streak of shine down each side of her
     * (a strong one a third of the way across, a fainter one near the far edge) and darker edges where it turns away.
     * grey is the piece's own shading (0-255) at that spot; (fx, fy) where it is, in skin units.
     */
    public static int latexShade(int rgb, int grey, double fx, double fy) {
        double g = grey / 255.0;
        double lu = local(fx, fy);
        // deeper shadows, a little more colour in the lit parts
        double body = 0.28 + 0.82 * g * g;
        double edge = 1 - 0.32 * Math.pow(Math.abs(lu - 0.5) * 2, 3);
        // the shine: two streaks, wavering a little down her
        double wob = 0.06 * Math.sin(fy * 1.7 + Math.floor(fx / 4) * 2.1);
        double s1 = Math.exp(-Math.pow((lu - 0.3 - wob) / 0.085, 2)), s2 = 0.45 * Math.exp(-Math.pow((lu - 0.78 + wob) / 0.06, 2));
        double spec = Math.min(1, (s1 + s2) * (0.65 + 0.35 * g));
        int out = 0;
        for (int sh : new int[]{16, 8, 0}) {
            double c = ((rgb >> sh) & 0xFF) * body * edge;
            c = c + (245 - c) * 0.78 * spec;
            out |= (int) Math.max(0, Math.min(255, Math.round(c))) << sh;
        }
        return out;
    }

    /** Across one side of a part, 0 at its left edge to 1 at its right (skin units; arms are 3 wide, the rest 4 or 8). */
    static double local(double fx, double fy) {
        int x = (int) Math.floor(fx), y = (int) Math.floor(fy);
        double w = 4;
        if ((y >= 20 && y < 32 && x >= 20 && x < 28) || (y >= 20 && y < 32 && x >= 32 && x < 40) || (y >= 36 && y < 48 && x >= 20 && x < 28) || (y >= 36 && y < 48 && x >= 32 && x < 40)) {
            double start = x < 28 ? 20 : 32;
            return (fx - start) / 8;
        }
        if ((y >= 20 && y < 32 && x >= 44 && x < 54) || (y >= 52 && x >= 36 && x < 46) || (y >= 36 && y < 48 && x >= 44 && x < 54) || (y >= 52 && x >= 52 && x < 62)) {
            // the arms' front and back are 3 wide: 44-47 and 51-54 (and the same 8 or 16 further on)
            double base = (y >= 52) ? (x >= 52 ? 52 : 36) : 44;
            double off = fx - base;
            if (off < 3) return off / 3;
            if (off >= 7 && off < 10) return (off - 7) / 3;
        }
        return ((fx % w) + w) % w / w;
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
        if (p.pattern().equals("latex")) return p.color(); // (its shine is laid on with latexShade)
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
