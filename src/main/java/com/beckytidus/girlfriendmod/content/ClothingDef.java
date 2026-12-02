package com.beckytidus.girlfriendmod.content;

import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Locale;

/**
 * A clothing template from clothes/*.json. The look is a 64x64 skin-layout PNG
 * (assets/girlfriend-mod/textures/clothes/&lt;texture&gt;.png, a resource pack, or config/girlfriend-mod/clothes/&lt;texture&gt;.png):
 * grey pixels are fabric (tinted with the chosen colour and pattern), coloured pixels are drawn as they are.
 */
public final class ClothingDef {
    /** Wardrobe slots in drawing order is SOCKS, BOTTOM, TOP, OUTFIT, SHOES, ACCESSORY; these indexes are the wardrobe's. */
    public static final List<String> SLOTS = List.of("top", "bottom", "socks", "shoes", "accessory", "outfit");

    public final String id;
    public final String name;
    public final String slot;
    public final String texture;
    public final int cost;
    public final List<String> tags;
    public final int defaultColor;
    /** Normally clothes never cover her hair (the skin's outer layer); true lets this piece draw over it (bows, headbands). */
    public final boolean overHair;
    /** Wardrobe shelf, Sims-style: "Tops/Sweaters &amp; Hoodies". Set with "category" or worked out from the slot, tags and name. */
    public final String category;
    /** A real skirt that flows (it flares when she twirls and blows in the wind): how full it is, 0 = painted on only. */
    public final float flow;
    /** A tie-front top's knot, drawn as real 3D cloth under her bust (client.parts.KnotModel). */
    public final boolean knot;

    private ClothingDef(String id, JsonObject j) {
        this.id = id;
        this.name = j.has("name") ? j.get("name").getAsString() : id;
        this.slot = j.has("slot") ? j.get("slot").getAsString().toLowerCase(Locale.ROOT) : "top";
        if (!SLOTS.contains(slot) && !slot.equals("jewelry")) throw new IllegalArgumentException("slot must be one of " + SLOTS);
        this.texture = j.has("texture") ? j.get("texture").getAsString() : id;
        if (!texture.matches("[a-z0-9_.\\-]{1,64}")) throw new IllegalArgumentException("texture name may only use a-z 0-9 _ . -");
        this.cost = j.has("cost") ? Math.max(0, j.get("cost").getAsInt()) : 2;
        this.tags = InteractionDef.strings(j, "tags");
        this.defaultColor = j.has("default_color") ? parseColor(j.get("default_color").getAsString()) : 0xFFFFFF;
        this.overHair = j.has("over_hair") && j.get("over_hair").getAsBoolean();
        this.flow = j.has("flow") ? Math.clamp(j.get("flow").getAsFloat(), 0f, 2f) : 0f;
        if (flow > 0 && !slot.equals("bottom") && !slot.equals("outfit")) throw new IllegalArgumentException("only bottoms and outfits can flow");
        this.knot = j.has("knot") && j.get("knot").getAsBoolean();
        if (knot && !slot.equals("top") && !slot.equals("outfit")) throw new IllegalArgumentException("only tops and outfits can have a knot");
        String cat = j.has("category") ? j.get("category").getAsString().trim() : "";
        this.category = cat.contains("/") ? cat : group(slot) + "/" + (cat.isEmpty() ? autoShelf(slot, tags, (id + " " + name).toLowerCase(Locale.ROOT)) : cat);
    }

    /** The wardrobe's main tabs, in order: the last, Special, is for pieces with something extra (a skirt that really flows). */
    public static final List<String> GROUPS = List.of("Tops", "Bottoms", "Full Body", "Socks", "Shoes", "Accessories", "Special");

    public static String group(String slot) {
        return switch (slot) {
            case "top" -> "Tops";
            case "bottom" -> "Bottoms";
            case "outfit" -> "Full Body";
            case "socks" -> "Socks";
            case "shoes" -> "Shoes";
            default -> "Accessories";
        };
    }

    public String group() {
        return category.substring(0, category.indexOf('/'));
    }

    public String shelf() {
        return category.substring(category.indexOf('/') + 1);
    }

    /** Hidden from the wardrobe: things the mod puts on her itself. */
    public boolean inWardrobe() {
        return !slot.equals("jewelry") && !id.equals("backpack");
    }

    private static boolean any(String s, String... words) {
        for (String w : words) if (s.contains(w)) return true;
        return false;
    }

    private static String autoShelf(String slot, List<String> tags, String s) {
        switch (slot) {
            case "top" -> {
                if (any(s, "jacket", "coat", "blazer", "parka", "overshirt", "flannel", "cardigan")) return "Jackets & Coats";
                if (any(s, "sweater", "hoodie", "knit", "fleece", "turtleneck")) return "Sweaters & Hoodies";
                if (any(s, "tee", "tshirt", "t-shirt", "tank")) return "T-Shirts & Tanks";
                if (any(s, "crop", "bustier", "corset", "halter", "tube", "bandeau", "camisole", "bralette")) return "Crop Tops";
                if (any(s, "shirt", "blouse", "button")) return "Shirts & Blouses";
                return tags.contains("warm") ? "Sweaters & Hoodies" : "T-Shirts & Tanks";
            }
            case "bottom" -> {
                if (s.contains("short")) return "Shorts";
                if (s.contains("skirt")) return "Skirts";
                return "Pants & Jeans";
            }
            case "outfit" -> {
                if (tags.contains("swim") || any(s, "bikini", "swim", "towel")) return "Swimwear";
                if (tags.contains("sleep") || any(s, "pajama", "onesie", "nightgown", "babydoll", "lingerie")) return "Sleepwear";
                if (any(s, "parka", "snow", "tracksuit")) return "Winter";
                if (any(s, "costume", "uniform", "maid", "witch", "bunny", "sailor", "chef", "academy", "kimono", "lolita", "adventurer", "cafe")) return "Costumes & Uniforms";
                if (tags.contains("formal") || any(s, "gown", "evening", "wedding", "suit", "cocktail")) return "Formal";
                return "Dresses & Sets";
            }
            case "socks" -> {
                return any(s, "tights", "fishnet", "stocking", "thigh") ? "Tights & Stockings" : "Socks";
            }
            case "shoes" -> {
                if (s.contains("slipper")) return "Slippers";
                if (any(s, "sneaker", "trainer", "hightop")) return "Sneakers";
                if (s.contains("boot")) return "Boots";
                if (any(s, "loafer", "flat", "sandal")) return "Flats & Sandals";
                if (any(s, "stiletto", "heel", "pump", "platform")) return "Heels";
                return "Flats & Sandals";
            }
            default -> {
                if (s.contains("glasses")) return "Glasses";
                if (any(s, "ring", "necklace", "earring", "bracelet", "choker", "pendant", "locket")) return "Jewelry";
                if (any(s, "hat", "cap", "beanie", "bow", "headband", "ears", "tiara", "veil", "headphones", "hair", "crown", "beret")) return "Hats & Hair";
                return "Scarves & More";
            }
        }
    }

    public static ClothingDef parse(String id, JsonObject j) {
        return new ClothingDef(id, j);
    }

    public int slotIndex() {
        return SLOTS.indexOf(slot);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    public static int parseColor(String s) {
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        return Integer.parseInt(s, 16) & 0xFFFFFF;
    }
}
