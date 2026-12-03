package com.beckytidus.girlfriendmod.shop;

import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.item.Clothing;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The shops: what each one sells and for how many emeralds. The same list on both sides (the screen shows it, the
 * server checks it). A line's key says what you get: an item ("item:id:count"), a piece of clothing she can wear
 * ("cloth:template:colour"), a phone theme ("theme:name"), or a vehicle's keys in a colour ("keys:item:colour").
 */
public final class Shop {
    public record Line(String key, String name, int price, String note) {
    }

    /** id, the name on the door, a line under it. */
    public record Store(String id, String name, String blurb, int colour) {
    }

    public static final List<Store> STORES = List.of(
        new Store("jewelry", "Lumière Jewelers", "Gold, diamonds, and a lot of very nice velvet boxes.", 0xFFE8C86A),
        new Store("fashion", "Velvet & Lace", "Dresses, tops and everything in between.", 0xFFD98AB8),
        new Store("shoes", "Sole Mate", "Heels, boots, sneakers, slippers.", 0xFF8AB4D9),
        new Store("accessories", "Gloss", "Bags, hats, glasses and pretty things.", 0xFFB59AE0),
        new Store("flowers", "Petal & Stem", "Fresh flowers every morning.", 0xFF8ED98A),
        new Store("sweets", "Sugar Cloud", "Cakes, cookies, chocolates.", 0xFFF0A0A0),
        new Store("phones", "Pixel Point", "Phones, and themes for the one you have.", 0xFF6AD0E8),
        new Store("cars", "Prestige Motors", "Every model, every colour. Keys today.", 0xFFE0E0E0));

    public static Store store(String id) {
        for (Store s : STORES) if (s.id.equals(id)) return s;
        return null;
    }

    /** Phone themes: name, the colour of the frame and the accent. */
    public static final String[][] THEMES = {{"Rose", "F5A9F2"}, {"Midnight", "8A9BFF"}, {"Ocean", "58C8F0"}, {"Mint", "7EE8B4"}, {"Lavender", "C3A6FF"},
        {"Gold", "F0CF6A"}, {"Sunset", "FF9E6B"}, {"Classic", "D0D0D0"}};

    public static List<Line> catalog(String store) {
        List<Line> out = new ArrayList<>();
        switch (store) {
            case "jewelry" -> {
                out.add(new Line("item:girlfriend-mod:gold_earrings:1", "Gold earrings", 9, "She wears them"));
                out.add(new Line("item:girlfriend-mod:gold_bracelet:1", "Gold bracelet", 8, "She wears it"));
                out.add(new Line("item:girlfriend-mod:gold_necklace:1", "Gold necklace", 11, "She wears it"));
                out.add(new Line("item:girlfriend-mod:gold_ring:1", "Gold ring", 14, "She wears it"));
                out.add(new Line("item:girlfriend-mod:gold_diamond_ring:1", "Diamond ring", 48, "Forever only"));
                out.add(new Line("item:minecraft:diamond:1", "A loose diamond", 12, ""));
                out.add(new Line("item:girlfriend-mod:nail_polish_pink:1", "Pink nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_red:1", "Red nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_nude:1", "Nude nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_white:1", "White nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_black:1", "Black nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_gold:1", "Gold nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_lilac:1", "Lilac nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_coral:1", "Coral nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_teal:1", "Teal nail polish", 3, "She paints her nails"));
                out.add(new Line("item:girlfriend-mod:nail_polish_french:1", "French nail polish", 3, "She paints her nails"));
                out.add(new Line("item:minecraft:amethyst_cluster:1", "Amethyst cluster", 6, ""));
            }
            case "fashion", "shoes", "accessories" -> {
                List<ClothingDef> defs = new ArrayList<>(GirlfriendContent.clothes().values());
                defs.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
                for (ClothingDef d : defs) {
                    boolean shoes = d.slot.equals("shoes") || d.slot.equals("socks");
                    boolean acc = d.slot.equals("accessory") || d.slot.equals("jewelry");
                    if (store.equals("shoes") != shoes || store.equals("accessories") != acc) continue;
                    if (!d.inWardrobe()) continue;
                    out.add(new Line("cloth:" + d.id + ":" + String.format(Locale.ROOT, "%06X", d.defaultColor & 0xFFFFFF), d.name, Math.max(3, d.cost * 3), "She can wear it"));
                }
            }
            case "flowers" -> {
                String[][] f = {{"poppy", "Red poppies"}, {"pink_tulip", "Pink tulips"}, {"cornflower", "Cornflowers"}, {"allium", "Alliums"}, {"blue_orchid", "Blue orchids"},
                    {"lily_of_the_valley", "Lilies of the valley"}, {"oxeye_daisy", "Daisies"}, {"peony", "Peonies"}, {"rose_bush", "Roses"}, {"sunflower", "Sunflowers"},
                    {"lilac", "Lilacs"}, {"torchflower", "Torchflowers"}};
                for (String[] x : f) out.add(new Line("item:minecraft:" + x[0] + ":6", "A bouquet of " + x[1].toLowerCase(Locale.ROOT), x[0].equals("torchflower") ? 4 : x[0].contains("bush") || x[0].equals("peony") ? 3 : 2, "6 stems"));
            }
            case "sweets" -> {
                out.add(new Line("item:minecraft:cake:1", "A whole cake", 3, ""));
                out.add(new Line("item:minecraft:cookie:12", "A box of cookies", 2, "12"));
                out.add(new Line("item:minecraft:pumpkin_pie:3", "Pumpkin pies", 2, "3"));
                out.add(new Line("item:minecraft:honey_bottle:3", "Honey", 2, "3 jars"));
                out.add(new Line("item:minecraft:sweet_berries:16", "Berries", 1, "16"));
                out.add(new Line("item:minecraft:glow_berries:16", "Glow berries", 2, "16"));
                out.add(new Line("item:minecraft:golden_apple:1", "A golden apple", 8, "Fancy"));
                out.add(new Line("item:minecraft:golden_carrot:6", "Golden carrots", 4, "6"));
            }
            case "phones" -> {
                out.add(new Line("item:girlfriend-mod:phone:1", "A new phone", 6, "Texts, pics, calls"));
                for (String[] t : THEMES) out.add(new Line("theme:" + t[0], t[0] + " phone theme", 3, "Changes your phone's colours"));
            }
            case "cars" -> {
                String[][] cars = {{"car_keys", "Convertible", "20"}, {"sports_car_keys", "Sports car", "45"}, {"muscle_car_keys", "Muscle car", "40"}, {"van_keys", "Van", "25"},
                    {"semi_keys", "Semi truck", "60"}, {"tractor_keys", "Tractor", "18"}};
                for (String[] c : cars) for (DyeColor col : new DyeColor[]{DyeColor.RED, DyeColor.BLACK, DyeColor.WHITE, DyeColor.BLUE, DyeColor.PINK, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.PURPLE})
                    out.add(new Line("keys:girlfriend-mod:" + c[0] + ":" + col.getSerializedName(), c[1] + ", " + col.getSerializedName().replace('_', ' '), Integer.parseInt(c[2]), "Keys to drive it away"));
                // the GT race car: papaya orange first, then classic racing colours
                for (DyeColor col : new DyeColor[]{DyeColor.ORANGE, DyeColor.WHITE, DyeColor.BLACK, DyeColor.LIGHT_BLUE, DyeColor.RED, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.BLUE})
                    out.add(new Line("keys:girlfriend-mod:gt_race_car_keys:" + col.getSerializedName(), "GT race car, " + (col == DyeColor.ORANGE ? "papaya orange" : col.getSerializedName().replace('_', ' ')),
                        90, "A 90s endurance racer: the driver sits in the middle"));
                for (String fin : new String[]{"gold", "gloss"})
                    for (DyeColor col : fin.equals("gold") ? new DyeColor[]{DyeColor.YELLOW} : new DyeColor[]{DyeColor.BLACK, DyeColor.WHITE, DyeColor.RED, DyeColor.LIGHT_BLUE, DyeColor.ORANGE})
                        out.add(new Line("keys:girlfriend-mod:widebody_keys:" + col.getSerializedName() + (fin.equals("gold") ? ":gold" : ""),
                            "Widebody classic, " + (fin.equals("gold") ? "gold" : col.getSerializedName().replace('_', ' ')), 80, "An 80s coupe on a riveted widebody kit"));
                for (DyeColor col : new DyeColor[]{DyeColor.RED, DyeColor.ORANGE, DyeColor.LIGHT_BLUE, DyeColor.WHITE, DyeColor.BLACK, DyeColor.GREEN})
                    out.add(new Line("keys:girlfriend-mod:formula_car_keys:" + col.getSerializedName(), "Formula car, " + col.getSerializedName().replace('_', ' '), 110,
                        "A single-seat open-wheel racer: the fastest thing on four wheels"));
                for (DyeColor col : new DyeColor[]{DyeColor.BLACK, DyeColor.WHITE, DyeColor.RED, DyeColor.YELLOW})
                    out.add(new Line("keys:girlfriend-mod:car_hauler_keys:" + col.getSerializedName(), "Car hauler, " + col.getSerializedName(), 120,
                        "Carries six cars: park it, drive one to the ramps and get out"));
            }
            default -> {
            }
        }
        return out;
    }

    /** What the line gives you (the theme lines give nothing you can hold: a dye in its colour stands in). */
    public static ItemStack stackFor(Line l) {
        String[] p = l.key.split(":");
        try {
            switch (p[0]) {
                case "item" -> {
                    Item it = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(p[1], p[2])).orElse(Items.AIR);
                    return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, Integer.parseInt(p[3]));
                }
                case "cloth" -> {
                    int c = Integer.parseInt(p[2], 16);
                    return Clothing.create(new Clothing.Piece(p[1], c, c, "solid"));
                }
                case "keys" -> {
                    Item it = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(p[1], p[2])).orElse(Items.AIR);
                    ItemStack s = new ItemStack(it);
                    s.set(net.minecraft.core.component.DataComponents.BASE_COLOR, DyeColor.byName(p[3], DyeColor.RED));
                    // the finish ("keys:item:colour:gold"), gloss if none is named
                    int fin = p.length > 4 ? Math.max(0, java.util.Arrays.asList(com.beckytidus.girlfriendmod.entity.CarEntity.FINISHES).indexOf(
                        Character.toUpperCase(p[4].charAt(0)) + p[4].substring(1))) : com.beckytidus.girlfriendmod.entity.CarEntity.GLOSS;
                    net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
                    t.putInt("Finish", fin);
                    s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
                    return s;
                }
                case "theme" -> {
                    return new ItemStack(Items.AMETHYST_SHARD);
                }
                default -> {
                    return ItemStack.EMPTY;
                }
            }
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }
}
