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
    public static final List<String> PATTERNS = List.of("solid", "stripes", "dots", "plaid", "hearts");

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
