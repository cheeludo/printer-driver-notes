package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

import static com.beckytidus.girlfriendmod.city.WorldTour.spot;

/** The mini cities' landmarks. Sizes are big but not real (a "mini" Eiffel Tower is 150 blocks tall). */
final class WorldTourCities {
    private WorldTourCities() {
    }

    static BlockState mc(String n) {
        return WorldTour.mc(n);
    }

    private static WorldTour.Mark m(String what, int x, int y, int z, int r, String block) {
        return new WorldTour.Mark(what, x, y, z, r, block);
    }

    /** What must be standing in each city (y is above the ground). */
    static List<WorldTour.Mark> marks(String id) {
        return switch (id) {
            case "paris" -> List.of(m("Eiffel Tower top light", 210, 155, 130, 1, "sea_lantern"), m("Eiffel Tower legs", 241, 2, 161, 3, "brown_terracotta"),
                m("Arc de Triomphe flag", 71, 42, 70, 1, "blue_wool"), m("Arc de Triomphe west side", 56, 10, 62, 2, "smooth_sandstone"),
                m("Basilica gold top", 370, 53, 220, 1, "gold_block"), m("Cathedral rose window", 75, 21, 335, 2, "blue_stained_glass"),
                m("Red windmill tower", 60, 15, 196, 4, "red_concrete"), m("Glass pyramid", 355, 6, 90, 6, "light_blue_stained_glass"));
            case "hollywood" -> List.of(m("STARS sign", 180, 51, 62, 8, "white_concrete"), m("Movie palace roof", 180, 22, 252, 3, "gold_block"),
                m("Studio water tower", 150, 25, 294, 3, "light_blue_concrete"), m("Big wheel hub", 280, 20, 340, 1, "gold_block"));
            case "london" -> List.of(m("Clock tower spire", 80, 92, 128, 1, "gold_block"), m("Big wheel hub", 180, 29, 214, 1, "gold_block"),
                m("Cathedral dome top", 300, 52, 292, 1, "gold_block"), m("Bridge walkway", 262, 34, 175, 2, "light_blue_concrete"));
            case "rome" -> List.of(m("Colosseum east wall", 230, 20, 180, 2, "smooth_sandstone"), m("Leaning tower", 300, 30, 70, 10, "smooth_quartz"),
                m("Great dome top", 70, 66, 50, 1, "gold_block"), m("Pantheon dome", 300, 30, 300, 6, "light_gray_concrete"));
            case "egypt" -> List.of(m("Great Pyramid top", 90, 60, 90, 3, "smooth_sandstone"), m("Sphinx head-dress", 128, 12, 234, 3, "blue_terracotta"),
                m("Obelisk tip", 240, 29, 270, 1, "gold_block"));
            case "tokyo" -> List.of(m("Snowy peak", 180, 100, 80, 6, "snow_block"), m("Pagoda spire", 90, 45, 230, 2, "iron_chain"),
                m("Lattice tower antenna", 300, 95, 300, 1, "lightning_rod"));
            case "sydney" -> List.of(m("Opera house sails", 180, 10, 196, 12, "white_glazed_terracotta"), m("Harbour bridge arch", 55, 46, 205, 2, "gray_concrete"));
            case "agra" -> List.of(m("Taj Mahal finial", 180, 78, 100, 1, "gold_block"), m("Minaret", 142, 30, 62, 3, "white_concrete"));
            case "greece" -> List.of(m("Parthenon columns", 88, 40, 100, 2, "quartz_pillar"), m("Blue dome", 250, 42, 180, 3, "blue_concrete"));
            case "venice" -> List.of(m("Bell tower roof", 250, 70, 300, 3, "green_terracotta"), m("Bridge of sighs", 271, 8, 80, 3, "smooth_quartz"));
            case "amsterdam" -> List.of(m("Windmill sails", 30, 18, 266, 12, "white_wool"), m("Tulips", 101, 1, 230, 2, "red_tulip"));
            case "china" -> List.of(m("Temple of Heaven top", 180, 37, 280, 1, "gold_block"), m("Great Wall", 120, 30, 114, 20, "stone_bricks"));
            case "rio" -> List.of(m("Statue's arms", 100, 111, 100, 3, "white_concrete"), m("Cable car", 255, 42, 140, 2, "red_concrete"));
            case "liberty" -> List.of(m("The torch", 127, 82, 120, 2, "gold_block"), m("The statue", 120, 40, 120, 6, "oxidized_copper"));
            case "niagara" -> List.of(m("Rainbow", 150, 51, 170, 2, "red_stained_glass"), m("Boardwalk", 150, 1, 214, 1, "spruce_planks"));
            case "stones" -> List.of(m("Great trilithon", 120, 21, 105, 3, "stone"), m("Heel stone", 120, 5, 203, 2, "mossy_cobblestone"));
            case "moai" -> List.of(m("A giant head", 62, 15, 104, 3, "tuff"), m("Crater lake", 190, 0, 180, 3, "water"));
            default -> List.of();
        };
    }

    static void register(List<WorldTour.City> out) {
        out.add(new WorldTour.City("paris", "🗼 Mini Paris", 420, 420,
            "Mini Paris: the Eiffel Tower, the Arc de Triomphe, the glass pyramid, the cathedral, cafés, a river with a love-lock bridge, and a white basilica on its hill.", "Mini Paris",
            List.of(spot("Eiffel Tower lawn", 210, 272, 210, 130), spot("Love-lock bridge", 210, 309, 1, 210, 130), spot("Arc de Triomphe", 70, 102, 70, 70),
                spot("The glass pyramid", 355, 116, 355, 90), spot("Café street", 210, 34, 210, 12), spot("Basilica steps", 370, 268, 370, 220),
                spot("The carousel", 290, 224, 290, 200), spot("Red windmill", 60, 230, 60, 200), spot("Cathedral square", 150, 330, 75, 370),
                spot("Riverside at dusk", 300, 324, 210, 130)),
            WorldTourCities::paris));
        out.add(new WorldTour.City("hollywood", "🎬 Mini Hollywood", 360, 360,
            "Mini Hollywood: the big STARS sign on the hill, the observatory, the walk of stars, a movie palace with a red carpet, a studio lot, palm boulevards and a pier with a big wheel.", "Mini Hollywood",
            List.of(spot("Under the STARS sign", 180, 138, 180, 60), spot("Walk of stars", 130, 199, 180, 262), spot("Red carpet premiere", 180, 222, 180, 250),
                spot("Studio lot", 100, 240, 100, 290), spot("Pier and the big wheel", 280, 296, 1, 280, 340), spot("Palm boulevard", 300, 176, 300, 140),
                spot("Sunset beach", 200, 320, 200, 350), spot("Observatory lookout", 250, 150, 250, 90)),
            WorldTourCities::hollywood));
        out.add(new WorldTour.City("london", "💂 Mini London", 360, 360,
            "Mini London: the clock tower, the twin-tower bridge, the big wheel, the domed cathedral, the palace gates, red phone boxes and buses, and the old white tower.", "Mini London",
            List.of(spot("The clock tower", 110, 200, 80, 128), spot("Twin-tower bridge", 262, 210, 262, 175), spot("The big wheel", 180, 258, 180, 214),
                spot("Domed cathedral", 300, 336, 300, 292), spot("Red phone box", 150, 76, 150, 60), spot("Palace gates", 110, 246, 110, 290),
                spot("Riverside walk", 40, 200, 80, 128), spot("The old white tower", 310, 136, 310, 96)),
            WorldTourCities::london));
        out.add(new WorldTour.City("rome", "🏛 Mini Rome", 360, 360,
            "Mini Rome: the Colosseum, the coin fountain, the Pantheon, the leaning tower, the great dome and its colonnade, and the grand steps.", "Mini Rome",
            List.of(spot("The Colosseum", 180, 238, 180, 180), spot("Coin fountain", 60, 330, 60, 300), spot("The Pantheon", 300, 340, 300, 300),
                spot("Leaning tower", 300, 108, 300, 70), spot("The great dome", 70, 118, 70, 50), spot("Grand steps", 180, 340, 180, 300),
                spot("Colosseum arches", 120, 180, 180, 180)),
            WorldTourCities::rome));
        out.add(new WorldTour.City("egypt", "🐪 Mini Egypt", 360, 360,
            "Mini Egypt: three great pyramids, the Sphinx, obelisks, an oasis of palms and the river with a sailboat.", "Mini Egypt",
            List.of(spot("The Great Pyramid", 90, 170, 90, 90), spot("The Sphinx", 175, 228, 120, 228), spot("Three pyramids", 210, 230, 160, 90),
                spot("Obelisks", 250, 300, 250, 270), spot("The oasis", 70, 326, 70, 300), spot("By the river", 310, 250, 345, 250)),
            WorldTourCities::egypt));
        out.add(new WorldTour.City("tokyo", "🗾 Mini Tokyo", 360, 360,
            "Mini Tokyo: the snowy mountain, a five-storey pagoda, a path of red gates, cherry blossoms, the red lattice tower, a neon street and a zen garden.", "Mini Tokyo",
            List.of(spot("Snowy mountain view", 180, 200, 180, 80), spot("The pagoda", 90, 270, 90, 230), spot("Path of red gates", 240, 200, 300, 200),
                spot("Cherry blossoms", 180, 262, 180, 236), spot("Red lattice tower", 300, 336, 300, 300), spot("Neon street", 90, 348, 90, 334),
                spot("Zen garden", 60, 205, 60, 180), spot("Blossom bridge", 230, 270, 180, 80)),
            WorldTourCities::tokyo));
        out.add(new WorldTour.City("sydney", "🦘 Mini Sydney", 360, 360,
            "Mini Sydney: the opera house's white sails on the harbour, the big arch bridge, and a long beach.", "Mini Sydney",
            List.of(spot("Opera house", 180, 150, 180, 196), spot("Harbour bridge", 60, 120, 60, 200), spot("The harbour", 260, 150, 180, 196),
                spot("Long beach", 320, 300, 350, 300), spot("Bridge and sails", 120, 140, 60, 200), spot("Sunset steps", 210, 165, 180, 196)),
            WorldTourCities::sydney));
        out.add(new WorldTour.City("agra", "🕌 Mini Agra", 360, 390,
            "Mini Agra: the Taj Mahal, white domes and four minarets, its long reflecting pool, cypress gardens and the red gate.", "Mini Agra",
            List.of(spot("The Taj Mahal", 200, 196, 180, 100), spot("Reflecting pool", 180, 303, 180, 100), spot("Garden path", 130, 240, 180, 100),
                spot("The red gate", 180, 368, 180, 345), spot("Minaret corner", 238, 160, 180, 100), spot("Riverside", 180, 30, 180, 100)),
            WorldTourCities::agra));
        out.add(new WorldTour.City("greece", "🇬🇷 Mini Greece", 360, 360,
            "Mini Greece: the Parthenon on its hill, white cliffside houses with blue domes over the sea, windmills and an old theatre.", "Mini Greece",
            List.of(spot("The Parthenon", 110, 136, 32, 110, 110), spot("Blue domes", 222, 180, 30, 250, 180), spot("Cliffside sunset", 222, 120, 30, 340, 120),
                spot("Windmills", 222, 60, 30, 245, 60), spot("Ancient theatre", 110, 228, 110, 270), spot("Below the hill", 110, 196, 110, 110),
                spot("From the harbour", 310, 300, 1, 250, 300), spot("White steps", 245, 240, 30, 300, 240)),
            WorldTourCities::greece));
        out.add(new WorldTour.City("venice", "🛶 Mini Venice", 360, 360,
            "Mini Venice: the grand canal and its gondolas, the arched bridge with shops, the square with its bell tower and domes, and the bridge of sighs.", "Mini Venice",
            List.of(spot("Grand canal", 120, 168, 180, 190), spot("Arched bridge", 180, 210, 1, 180, 190), spot("The square", 180, 262, 180, 300),
                spot("Bell tower", 240, 262, 250, 300), spot("Bridge of sighs", 284, 110, 271, 80), spot("Gondola quay", 60, 168, 60, 190),
                spot("Canal houses", 120, 110, 135, 140), spot("Back canal", 285, 240, 271, 240)),
            WorldTourCities::venice));
        out.add(new WorldTour.City("amsterdam", "🌷 Mini Amsterdam", 360, 360,
            "Mini Amsterdam: tall canal houses, windmills, fields of striped tulips, and bikes by every bridge.", "Mini Amsterdam",
            List.of(spot("Canal houses", 120, 170, 120, 120), spot("Tulip fields", 260, 210, 260, 260), spot("Windmill row", 60, 230, 60, 270),
                spot("Little bridge", 180, 150, 3, 180, 100), spot("Tulips and windmill", 200, 330, 150, 300), spot("Bikes by the canal", 300, 170, 300, 120)),
            WorldTourCities::amsterdam));
        out.add(new WorldTour.City("china", "🏯 Mini China", 360, 360,
            "Mini China: the Great Wall winding over the hills with its watchtowers, the round blue Temple of Heaven, and a street of red lanterns.", "Mini China",
            List.of(spot("The Great Wall", 120, 170, 120, 110), spot("Watchtower", 240, 140, 240, 85), spot("Temple of Heaven", 180, 330, 180, 280),
                spot("Lantern street", 10, 270, 60, 270), spot("Wall at the hill", 60, 170, 60, 115), spot("Temple steps", 230, 280, 180, 280)),
            WorldTourCities::china));
        out.add(new WorldTour.City("rio", "🌴 Mini Rio", 360, 360,
            "Mini Rio: the statue with open arms on the mountain, the sugarloaf by the sea with its cable car, and the wave-patterned beach walk.", "Mini Rio",
            List.of(spot("Statue on the mountain", 100, 186, 100, 100), spot("Sugarloaf", 280, 200, 280, 130), spot("Wave walk", 190, 305, 190, 340),
                spot("Beach and mountain", 140, 320, 100, 100), spot("Cable car", 220, 210, 260, 130), spot("Palm promenade", 320, 300, 320, 330)),
            WorldTourCities::rio));
        out.add(new WorldTour.City("liberty", "🗽 Mini Liberty Island", 240, 240,
            "Mini Liberty Island: the green statue with her torch on a star-shaped base, in the harbour.", "Mini Liberty Island",
            List.of(spot("The statue", 120, 160, 120, 120), spot("The harbour", 80, 160, 120, 120), spot("Ferry dock", 120, 205, 1, 120, 120)),
            WorldTourCities::liberty));
        out.add(new WorldTour.City("niagara", "🌈 Mini Niagara", 300, 300,
            "Mini Niagara: a horseshoe waterfall pouring into a misty basin, a boardwalk, and a rainbow.", "Mini Niagara",
            List.of(spot("The falls", 150, 213, 1, 150, 110), spot("Rainbow", 90, 213, 1, 150, 150), spot("Boardwalk", 220, 214, 1, 150, 120),
                spot("Top of the falls", 220, 40, 30, 150, 110)),
            WorldTourCities::niagara));
        out.add(new WorldTour.City("stones", "🪨 Mini Stone Circle", 240, 240,
            "Mini Stone Circle: a ring of giant standing stones with lintels across the tops, on a green plain under a big sky.", "Mini Stone Circle",
            List.of(spot("The stone circle", 120, 170, 120, 120), spot("Through the stones", 120, 136, 120, 100), spot("Heel stone", 120, 220, 120, 120),
                spot("On the plain", 60, 180, 120, 120)),
            WorldTourCities::stones));
        out.add(new WorldTour.City("moai", "🗿 Mini Easter Island", 240, 240,
            "Mini Easter Island: a row of giant stone heads on a platform by the sea, and a volcano crater lake.", "Mini Easter Island",
            List.of(spot("The giant heads", 120, 150, 120, 110), spot("Heads at sunset", 40, 130, 120, 100), spot("Crater lake", 190, 200, 190, 180),
                spot("Shore", 200, 120, 120, 100)),
            WorldTourCities::moai));
    }

    // =================================================================== Mini Paris

    static void paris(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the river and its stone banks, the lawns and paths
            for (int x = x0; x < x0 + 420; x++) {
                for (int z = z0 + 300; z <= z0 + 318; z++) {
                    b.set(x, g, z, mc("water"));
                    b.set(x, g - 1, z, mc("water"));
                    b.set(x, g - 2, z, mc("water"));
                    b.set(x, g - 3, z, mc("gravel"));
                }
                b.set(x, g, z0 + 299, mc("stone_bricks"));
                b.set(x, g, z0 + 319, mc("stone_bricks"));
                b.set(x, g + 1, z0 + 299, mc("stone_brick_wall"));
                b.set(x, g + 1, z0 + 319, mc("stone_brick_wall"));
            }
            for (int x = x0 + 150; x <= x0 + 270; x++) for (int z = z0 + 60; z <= z0 + 290; z++)
                b.set(x, g, z, (x - x0 - 150) % 30 < 2 || (z - z0) % 40 < 2 ? mc("gravel") : mc("grass_block"));
            for (int z = z0 + 165; z <= z0 + 290; z += 12) {
                Shapes.tree(b, x0 + 152, g + 1, z, 6, "oak_leaves", "oak_log");
                Shapes.tree(b, x0 + 268, g + 1, z, 6, "oak_leaves", "oak_log");
            }
        });
        steps.add(b -> eiffel(b, x0 + 210, g + 1, z0 + 130));
        steps.add(b -> {
            arcDeTriomphe(b, x0 + 70, g + 1, z0 + 70);
            louvre(b, x0 + 300, g, z0 + 40);
        });
        steps.add(b -> {
            cafeStreet(b, x0 + 130, g, z0 + 6);
            carousel(b, x0 + 290, g + 1, z0 + 200);
            redWindmill(b, x0 + 60, g + 1, z0 + 200);
        });
        steps.add(b -> {
            basilica(b, x0 + 370, g, z0 + 220);
            cathedral(b, x0 + 60, g + 1, z0 + 335);
            // the love-lock bridge (to the Eiffel lawn) and a stone bridge
            for (int x = x0 + 200; x <= x0 + 220; x++) for (int z = z0 + 294; z <= z0 + 324; z++) {
                b.set(x, g + 1, z, mc("spruce_planks"));
                if (x == x0 + 200 || x == x0 + 220) {
                    b.set(x, g + 2, z, mc("iron_bars"));
                    if ((z & 1) == 0) b.set(x, g + 3, z, mc(new String[]{"red_candle", "pink_candle", "yellow_candle", "light_blue_candle", "white_candle"}[Math.floorMod(z * 7 + x, 5)]));
                }
            }
            for (int x = x0 + 330; x <= x0 + 346; x++) for (int z = z0 + 294; z <= z0 + 324; z++) {
                b.set(x, g + 1, z, mc("stone_bricks"));
                if (x == x0 + 330 || x == x0 + 346) b.set(x, g + 2, z, mc("stone_brick_wall"));
            }
            Shapes.arch(b, x0 + 338, g - 3, z0 + 309, 6, true, 1, mc("stone_bricks"));
            // lamp posts along the quays
            for (int x = x0 + 10; x < x0 + 420; x += 20) for (int z : new int[]{z0 + 296, z0 + 322}) {
                if (x >= x0 + 196 && x <= x0 + 224 || x >= x0 + 326 && x <= x0 + 350) continue; // (not on the bridges)
                for (int y = g + 1; y <= g + 4; y++) b.set(x, y, z, mc("black_concrete"));
                b.set(x, g + 5, z, mc("lantern"));
            }
        });
    }

    /** Four curved legs meeting in a single shaft, three platforms, an antenna: 150 high. */
    static void eiffel(BuildQueue.Builder b, int cx, int y0, int cz) {
        BlockState iron = mc("brown_terracotta"), lattice = mc("iron_bars"), deck = mc("dark_oak_planks");
        int top = 150;
        for (int y = 0; y < top; y++) {
            double t = (double) y / top;
            double w = 30 * Math.pow(1 - t, 2.2) + 2; // half width at this height
            int wi = (int) Math.round(w);
            if (y < 62) {
                // four legs, each thick near the ground
                int th = Math.max(2, (int) Math.round(8 * (1 - y / 62.0)) + 2);
                for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1})
                    for (int a = 0; a < th; a++) for (int c = 0; c < th; c++) {
                        int x = cx + sx * (wi - a), z = cz + sz * (wi - c);
                        boolean edge = a == 0 || c == 0 || a == th - 1 || c == th - 1;
                        b.set(x, y0 + y, z, edge ? iron : ((x + y + z) % 3 == 0 ? lattice : iron));
                    }
            } else {
                // the shaft: a hollow square of girders with cross bracing
                for (int k = -wi; k <= wi; k++) for (int[] e : new int[][]{{k, -wi}, {k, wi}, {-wi, k}, {wi, k}}) {
                    boolean corner = Math.abs(e[0]) == wi && Math.abs(e[1]) == wi;
                    boolean brace = Math.floorMod(k + y, Math.max(2, wi)) == 0;
                    b.set(cx + e[0], y0 + y, cz + e[1], corner || brace ? iron : lattice);
                }
            }
        }
        // the arches between the legs at the bottom
        for (int s = -1; s <= 1; s += 2) {
            Shapes.arch(b, cx, y0 + 12, cz + s * 24, 20, true, 1, iron);
            Shapes.arch(b, cx + s * 24, y0 + 12, cz, 20, false, 1, iron);
        }
        // platforms at 1st, 2nd and top level, with railings
        for (int[] pl : new int[][]{{26, 0}, {62, 0}, {120, 0}}) {
            int y = y0 + pl[0];
            double w = 30 * Math.pow(1 - pl[0] / 150.0, 2.2) + 2;
            int wi = (int) Math.round(w) + 3;
            for (int x = -wi; x <= wi; x++) for (int z = -wi; z <= wi; z++) {
                b.set(cx + x, y, cz + z, deck);
                if (Math.abs(x) == wi || Math.abs(z) == wi) b.set(cx + x, y + 1, cz + z, lattice);
            }
            for (int x = -wi; x <= wi; x++) for (int z : new int[]{-wi, wi}) b.set(cx + x, y - 1, cz + z, iron);
            for (int z = -wi; z <= wi; z++) for (int x : new int[]{-wi, wi}) b.set(cx + x, y - 1, cz + z, iron);
        }
        // a lift shaft up the middle to the first floor
        for (int y = y0; y < y0 + 26; y++) b.set(cx, y, cz, mc("ladder[facing=north]"));
        for (int y = y0; y < y0 + 26; y++) b.set(cx, y, cz + 1, iron);
        // the top: a little room, the antenna, a light
        Districts.box(b, cx - 3, y0 + top, cz - 3, cx + 3, y0 + top + 3, cz + 3, iron);
        for (int y = y0 + top + 4; y <= y0 + top + 18; y++) b.set(cx, y, cz, mc("lightning_rod"));
        b.set(cx, y0 + top + 4, cz, mc("sea_lantern"));
    }

    static void arcDeTriomphe(BuildQueue.Builder b, int cx, int y0, int cz) {
        BlockState stone = mc("smooth_sandstone"), band = mc("chiseled_sandstone");
        // 30 wide, 16 deep, 34 tall, the big arch through it (along z), small arches across (along x)
        for (int x = -15; x <= 15; x++) for (int z = -8; z <= 8; z++) for (int y = 0; y < 34; y++) {
            boolean big = Math.abs(x) <= 7 && (y < 14 || Math.hypot(x, y - 14) < 7.5);
            boolean small = Math.abs(z) <= 3 && (y < 8 || Math.hypot(z, y - 8) < 3.5);
            if (big || small) continue;
            boolean shell = Math.abs(x) == 15 || Math.abs(z) == 8 || y == 33 || y == 0 || Math.abs(x) == 8 || y == 28;
            if (!shell) continue;
            b.set(cx + x, y0 + y, cz + z, y == 28 || y == 29 || y == 24 ? band : stone);
        }
        // a flag on top
        for (int y = 34; y < 42; y++) b.set(cx, y0 + y, cz, mc("iron_bars"));
        b.set(cx + 1, y0 + 41, cz, mc("blue_wool"));
        b.set(cx + 2, y0 + 41, cz, mc("white_wool"));
        b.set(cx + 3, y0 + 41, cz, mc("red_wool"));
        // the round plaza
        Shapes.disc(b, cx, y0 - 1, cz, 24, mc("polished_andesite"));
        Shapes.ring(b, cx, y0 - 1, cz, 24, mc("stone_bricks"));
    }

    static void louvre(BuildQueue.Builder b, int x0, int g, int z0) {
        BlockState wall = mc("smooth_sandstone"), roof = mc("gray_concrete"), win = mc("light_blue_stained_glass");
        // a U of palace wings round the courtyard (open to the south)
        int[][] wings = {{0, 0, 110, 14}, {0, 0, 14, 80}, {96, 0, 110, 80}};
        for (int[] w : wings) for (int x = w[0]; x <= w[2]; x++) for (int z = w[1]; z <= w[3]; z++) {
            boolean edge = x == w[0] || x == w[2] || z == w[1] || z == w[3];
            for (int y = 1; y <= 16; y++) b.set(x0 + x, g + y, z0 + z, edge ? ((y % 5 >= 2 && y % 5 <= 3 && (x + z) % 4 == 0) ? win : wall) : CityBuilder.AIR);
            for (int k = 0; k < 4; k++) b.set(x0 + x, g + 17 + k, z0 + z, k < 3 ? roof : mc("gray_concrete"));
        }
        // the courtyard: pale stone, fountains, and the glass pyramid
        for (int x = 15; x < 96; x++) for (int z = 15; z <= 80; z++) b.set(x0 + x, g, z0 + z, mc("smooth_stone"));
        Shapes.pyramid(b, x0 + 43, g + 1, z0 + 38, 25, mc("light_blue_stained_glass"), 1);
        for (int y = 0; y < 13; y++) {
            int a = 43 + y, c = 43 + 24 - y;
            for (int k = a; k <= c; k++) {
                b.set(x0 + k, g + 1 + y, z0 + 38 + y, mc("gray_stained_glass"));
                b.set(x0 + k, g + 1 + y, z0 + 62 - y, mc("gray_stained_glass"));
            }
        }
        for (int[] f : new int[][]{{30, 70}, {80, 70}}) {
            Shapes.disc(b, x0 + f[0], g, z0 + f[1], 5, mc("water"));
            Shapes.ring(b, x0 + f[0], g + 1, z0 + f[1], 6, mc("smooth_stone_slab[type=bottom]"));
        }
    }

    static void cafeStreet(BuildQueue.Builder b, int x0, int g, int z0) {
        String[] stripe = {"red", "blue", "green", "black", "brown"};
        Random r = new Random(7);
        for (int k = 0; k < 8; k++) {
            int ax = x0 + k * 20, c = Math.floorMod(k, stripe.length);
            Districts.box(b, ax, g + 1, z0, ax + 18, g + 12, z0 + 12, mc(k % 2 == 0 ? "smooth_sandstone" : "cut_sandstone"));
            Districts.box(b, ax + 1, g + 1, z0 + 1, ax + 17, g + 11, z0 + 11, CityBuilder.AIR);
            for (int x = ax; x <= ax + 18; x++) for (int z = z0; z <= z0 + 12; z++) b.set(x, g + 13, z, mc("gray_concrete"));
            for (int x = ax + 2; x <= ax + 16; x++) {
                for (int y = g + 2; y <= g + 4; y++) b.set(x, y, z0 + 12, (x - ax) % 4 == 0 ? mc("dark_oak_planks") : mc("glass"));
                for (int y = g + 7; y <= g + 9; y++) if ((x - ax) % 4 != 0) b.set(x, y, z0 + 12, mc("glass_pane[east=true,west=true]"));
                // the striped awning
                b.set(x, g + 5, z0 + 13, mc((x & 1) == 0 ? stripe[c] + "_wool" : "white_wool"));
                b.set(x, g + 5, z0 + 14, mc((x & 1) == 0 ? stripe[c] + "_carpet" : "white_carpet"));
            }
            b.set(ax + 9, g + 1, z0 + 12, CityBuilder.AIR);
            b.set(ax + 9, g + 2, z0 + 12, CityBuilder.AIR);
            // little round tables and chairs on the pavement
            for (int t = 0; t < 3; t++) {
                int tx = ax + 3 + t * 6, tz = z0 + 18 + r.nextInt(3);
                b.set(tx, g + 1, tz, mc("dark_oak_fence"));
                b.set(tx, g + 2, tz, mc("white_carpet"));
                b.set(tx - 1, g + 1, tz, mc("dark_oak_stairs[facing=east]"));
                b.set(tx + 1, g + 1, tz, mc("dark_oak_stairs[facing=west]"));
                b.set(tx, g + 1, tz + 1, mc("flower_pot"));
            }
            // flower boxes under the upper windows
            for (int x = ax + 2; x <= ax + 16; x += 4) b.set(x + 1, g + 6, z0 + 13, mc(new String[]{"potted_red_tulip", "potted_poppy", "potted_pink_tulip"}[r.nextInt(3)]));
        }
        for (int x = x0; x < x0 + 160; x++) for (int z = z0 + 15; z <= z0 + 32; z++) b.set(x, g, z, (x + z) % 2 == 0 ? mc("stone_bricks") : mc("cracked_stone_bricks"));
    }

    static void carousel(BuildQueue.Builder b, int cx, int y0, int cz) {
        Shapes.disc(b, cx, y0 - 1, cz, 9, mc("white_concrete"));
        Shapes.ring(b, cx, y0 - 1, cz, 9, mc("gold_block"));
        for (int y = 0; y < 10; y++) b.set(cx, y0 + y, cz, mc("gold_block"));
        for (double a = 0; a < Math.PI * 2; a += Math.PI / 6) {
            int x = cx + (int) Math.round(Math.cos(a) * 7), z = cz + (int) Math.round(Math.sin(a) * 7);
            for (int y = 0; y < 8; y++) b.set(x, y0 + y, z, mc(y == 2 ? "white_wool" : "iron_chain"));
        }
        String[] col = {"red", "white"};
        for (int y = 0; y < 6; y++) {
            double r = 10 - y * 1.6;
            for (double a = 0; a < Math.PI * 2; a += 0.05) {
                int x = cx + (int) Math.round(Math.cos(a) * r), z = cz + (int) Math.round(Math.sin(a) * r);
                b.set(x, y0 + 8 + y, z, mc(col[((int) (a / (Math.PI / 6))) % 2] + "_wool"));
            }
        }
        b.set(cx, y0 + 14, cz, mc("gold_block"));
    }

    static void redWindmill(BuildQueue.Builder b, int cx, int y0, int cz) {
        Districts.box(b, cx - 16, y0, cz - 8, cx + 16, y0 + 10, cz + 8, mc("red_terracotta"));
        Districts.box(b, cx - 15, y0, cz - 7, cx + 15, y0 + 9, cz + 7, CityBuilder.AIR);
        for (int x = cx - 14; x <= cx + 14; x++) b.set(x, y0 + 9, cz + 8, mc(x % 2 == 0 ? "redstone_lamp[lit=true]" : "red_terracotta"));
        Shapes.cylinder(b, cx, y0 + 11, cz, 4, 10, mc("red_concrete"), true);
        Shapes.cone(b, cx, y0 + 21, cz, 5, 5, mc("black_concrete"), 1);
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + 0.4;
            Shapes.line(b, cx, y0 + 17, cz + 5, cx + Math.cos(a) * 12, y0 + 17 + Math.sin(a) * 12, cz + 5, 1, mc("red_concrete"));
        }
        Districts.sign(b, "CABARET", cx, y0 + 8, cz + 9, Direction.SOUTH, 1, mc("yellow_concrete"));
    }

    static void basilica(BuildQueue.Builder b, int cx, int g, int cz) {
        // a hill, then a white church of domes on top
        for (int dx = -36; dx <= 36; dx++) for (int dz = -36; dz <= 36; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > 36) continue;
            int h = (int) Math.round(18 * Math.cos(d / 36 * Math.PI / 2));
            for (int y = 1; y <= h; y++) b.set(cx + dx, g + y, cz + dz, y == h ? mc("grass_block") : mc("dirt"));
        }
        // steps up the south side
        for (int z = 18; z <= 36; z++) for (int dx = -4; dx <= 4; dx++) {
            int h = (int) Math.round(18 * Math.cos(Math.hypot(dx, z) / 36 * Math.PI / 2));
            b.set(cx + dx, g + h, cz + z, mc("smooth_quartz_stairs[facing=north]"));
        }
        int y = g + 18;
        Districts.box(b, cx - 12, y, cz - 10, cx + 12, y + 14, cz + 10, mc("smooth_quartz"));
        Shapes.cylinder(b, cx, y + 15, cz, 7, 6, mc("smooth_quartz"), false);
        Shapes.dome(b, cx, y + 21, cz, 7, 1.3, mc("white_concrete"));
        for (int[] c : new int[][]{{-9, -7}, {9, -7}, {-9, 7}, {9, 7}}) {
            Shapes.cylinder(b, cx + c[0], y + 15, cz + c[1], 3, 3, mc("smooth_quartz"), false);
            Shapes.dome(b, cx + c[0], y + 18, cz + c[1], 3, 1.4, mc("white_concrete"));
        }
        for (int k = 0; k < 6; k++) b.set(cx, y + 30 + k, cz, mc(k == 5 ? "gold_block" : "smooth_quartz"));
    }

    static void cathedral(BuildQueue.Builder b, int x0, int y0, int z0) {
        BlockState st = mc("stone_bricks"), dark = mc("cracked_stone_bricks"), glass = mc("purple_stained_glass");
        // nave: 30 wide, 70 long, 26 tall, along z; the front (north) has two square towers and a rose window
        for (int x = 0; x <= 30; x++) for (int z = 0; z <= 70; z++) for (int y = 0; y <= 26; y++) {
            boolean wall = x == 0 || x == 30 || z == 0 || z == 70;
            if (!wall) continue;
            boolean window = (x == 0 || x == 30) && z % 8 >= 3 && z % 8 <= 5 && y >= 6 && y <= 18;
            b.set(x0 + x, y0 + y, z0 + z, window ? glass : (y % 9 == 0 ? dark : st));
        }
        for (int z = 0; z <= 70; z++) for (int x = 0; x <= 30; x++) {
            int h = 26 + Math.min(x, 30 - x) / 2;
            b.set(x0 + x, y0 + h, z0 + z, mc("gray_concrete"));
        }
        for (int tx : new int[]{0, 22}) {
            Districts.walls(b, x0 + tx, y0, z0 - 4, x0 + tx + 8, y0 + 44, z0 + 4, st);
            for (int x = tx; x <= tx + 8; x++) for (int z = -4; z <= 4; z++) b.set(x0 + x, y0 + 44, z0 + z, dark);
        }
        for (int dx = -6; dx <= 6; dx++) for (int dy = -6; dy <= 6; dy++) {
            double d = Math.hypot(dx, dy);
            if (d > 6.4) continue;
            b.set(x0 + 15 + dx, y0 + 20 + dy, z0, d > 5.4 ? st : (((int) (Math.atan2(dy, dx) * 4)) & 1) == 0 ? mc("blue_stained_glass") : mc("red_stained_glass"));
        }
        // the doors
        for (int x = 12; x <= 18; x++) for (int y = 0; y <= 8; y++) b.set(x0 + x, y0 + y, z0, y < 7 ? CityBuilder.AIR : dark);
        // flying buttresses along the sides
        for (int z = 6; z <= 66; z += 10) {
            Shapes.line(b, x0 - 6, y0, z0 + z, x0, y0 + 20, z0 + z, 1, st);
            Shapes.line(b, x0 + 36, y0, z0 + z, x0 + 30, y0 + 20, z0 + z, 1, st);
        }
    }

    // =================================================================== Mini Hollywood

    static int hollyHill(int x, int z) {
        double h = 52 * (1 - Math.pow((x - 180) / 175.0, 2) - Math.pow((z - 30) / 70.0, 2));
        return Math.max(0, (int) Math.round(h));
    }

    static void hollywood(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            for (int x = 0; x < 360; x++) for (int z = 0; z < 110; z++) {
                int h = hollyHill(x, z);
                for (int y = 1; y <= h; y++) b.set(x0 + x, g + y, z0 + z, y == h ? ((x * 7 + z * 13) % 11 == 0 ? mc("coarse_dirt") : mc("grass_block")) : mc("dirt"));
                if (h > 0 && (x * 31 + z * 17) % 23 == 0) b.set(x0 + x, g + h + 1, z0 + z, mc("dead_bush"));
            }
        });
        steps.add(b -> {
            // the big sign on the hillside: letters on posts, facing the city
            int y = g + hollyHill(180, 60) + 2;
            Districts.sign(b, "STARS", x0 + 180, y + 14, z0 + 62, Direction.SOUTH, 3, mc("white_concrete"));
            for (int x = x0 + 150; x <= x0 + 210; x += 6) for (int yy = g + hollyHill(x - x0, 63); yy < y; yy++) b.set(x, yy, z0 + 63, mc("gray_concrete"));
            // the observatory on the ridge
            int ox = x0 + 250, oz = z0 + 90, oy = g + hollyHill(250, 90);
            Districts.box(b, ox - 14, oy, oz - 6, ox + 14, oy + 8, oz + 6, mc("white_concrete"));
            Shapes.cylinder(b, ox, oy + 9, oz, 6, 4, mc("white_concrete"), false);
            Shapes.dome(b, ox, oy + 13, oz, 6, 1, mc("light_gray_concrete"));
            for (int c : new int[]{-12, 12}) Shapes.dome(b, ox + c, oy + 9, oz, 3, 1, mc("light_gray_concrete"));
        });
        steps.add(b -> {
            // the boulevard: road, palms, the walk of stars on both pavements
            for (int x = x0; x < x0 + 360; x++) {
                for (int z = z0 + 180; z <= z0 + 196; z++) b.set(x, g, z, z == z0 + 188 && x % 6 < 3 ? mc("yellow_concrete") : mc("black_concrete"));
                for (int z : new int[]{z0 + 197, z0 + 198, z0 + 199, z0 + 200, z0 + 176, z0 + 177, z0 + 178, z0 + 179})
                    b.set(x, g, z, (x % 4 == 1 && (z == z0 + 199 || z == z0 + 177)) ? mc("gold_block") : mc("pink_concrete"));
            }
            for (int x = x0 + 6; x < x0 + 360; x += 18) {
                Shapes.palm(b, x, g + 1, z0 + 174, 11);
                Shapes.palm(b, x + 9, g + 1, z0 + 202, 11);
            }
            for (int x = x0 + 280; x <= x0 + 320; x += 12) for (int z = z0 + 120; z <= z0 + 170; z += 12) Shapes.palm(b, x, g + 1, z, 13);
        });
        steps.add(b -> {
            // the movie palace: a tall front of red pillars and a green pagoda roof, the marquee, the red carpet
            int cx = x0 + 180, z = z0 + 250;
            Districts.box(b, cx - 22, g + 1, z, cx + 22, g + 18, z + 34, mc("red_terracotta"));
            Districts.box(b, cx - 21, g + 1, z + 1, cx + 21, g + 17, z + 33, CityBuilder.AIR);
            for (int x = cx - 22; x <= cx + 22; x += 4) for (int y = g + 1; y <= g + 18; y++) b.set(x, y, z - 1, mc("red_concrete"));
            for (int k = 0; k < 4; k++) for (int x = cx - 26 + k * 2; x <= cx + 26 - k * 2; x++) for (int zz = z - 4 + k; zz <= z + 38 - k; zz++)
                b.set(x, g + 19 + k, zz, mc(k == 3 ? "gold_block" : "green_terracotta"));
            for (int x = cx - 18; x <= cx + 18; x++) {
                b.set(x, g + 7, z - 3, mc("glowstone"));
                b.set(x, g + 8, z - 3, mc("glowstone"));
                b.set(x, g + 7, z - 2, mc("black_concrete"));
            }
            Districts.sign(b, "PREMIERE", cx, g + 13, z - 2, Direction.NORTH, 1, mc("yellow_concrete"));
            for (int x = cx - 4; x <= cx + 4; x++) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, z, CityBuilder.AIR);
            for (int zz = z0 + 201; zz < z; zz++) for (int x = cx - 3; x <= cx + 3; x++) {
                b.set(x, g, zz, mc("red_concrete"));
                if (Math.abs(x - cx) == 3 && zz % 3 == 0) {
                    b.set(x + Integer.signum(x - cx), g + 1, zz, mc("gold_block"));
                    b.set(x + Integer.signum(x - cx), g + 2, zz, mc("red_wool"));
                }
            }
            for (int s : new int[]{-1, 1}) {
                b.set(cx + s * 14, g + 1, z - 6, mc("iron_block"));
                Shapes.line(b, cx + s * 14, g + 2, z - 6, cx + s * 20, g + 40, z - 20, 1, mc("end_rod"));
            }
        });
        steps.add(b -> {
            // the studio lot: sound stages and a water tower
            for (int k = 0; k < 3; k++) {
                int ax = x0 + 30 + k * 40, az = z0 + 270;
                Districts.box(b, ax, g + 1, az, ax + 32, g + 18, az + 24, mc("light_gray_concrete"));
                Districts.box(b, ax + 1, g + 1, az + 1, ax + 31, g + 17, az + 23, CityBuilder.AIR);
                for (int x = ax + 12; x <= ax + 20; x++) for (int y = g + 1; y <= g + 10; y++) b.set(x, y, az, mc("iron_block"));
                Districts.sign(b, "STAGE " + (k + 1), ax + 16, g + 16, az - 1, Direction.NORTH, 1, mc("black_concrete"));
            }
            int tx = x0 + 150, tz = z0 + 300;
            for (int[] l : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) for (int y = g + 1; y <= g + 20; y++) b.set(tx + l[0], y, tz + l[1], mc("iron_bars"));
            Shapes.cylinder(b, tx, g + 21, tz, 6, 9, mc("light_blue_concrete"), false);
            Shapes.cone(b, tx, g + 30, tz, 7, 4, mc("gray_concrete"), 0);
            Districts.sign(b, "STUDIO", tx, g + 28, tz - 7, Direction.NORTH, 1, mc("black_concrete"));
            // the beach, the sea and the pier with its big wheel
            for (int x = x0; x < x0 + 360; x++) for (int z = z0 + 310; z < z0 + 360; z++) {
                if (z < z0 + 328) b.set(x, g, z, mc("sand"));
                else for (int y = g - 3; y <= g; y++) b.set(x, y, z, y == g - 3 ? mc("sand") : mc("water"));
            }
            for (int z = z0 + 290; z < z0 + 358; z++) for (int x = x0 + 270; x <= x0 + 290; x++) {
                b.set(x, g + 1, z, mc("spruce_planks"));
                if ((x == x0 + 270 || x == x0 + 290) && z % 6 == 0) for (int y = g - 3; y <= g; y++) b.set(x, y, z, mc("spruce_log"));
            }
            ferrisWheel(b, x0 + 280, g + 2, z0 + 340, 16, true);
        });
    }

    /** A big wheel in the x plane (alongX) or z plane: rim, spokes, cabins in colours. */
    static void ferrisWheel(BuildQueue.Builder b, int cx, int y0, int cz, int r, boolean alongX) {
        int cy = y0 + r + 2;
        String[] cab = {"red", "yellow", "light_blue", "lime", "orange", "magenta", "white", "pink"};
        for (double a = 0; a < Math.PI * 2; a += 0.02) {
            int u = (int) Math.round(Math.cos(a) * r), v = (int) Math.round(Math.sin(a) * r);
            for (int k = -1; k <= 1; k += 2) {
                if (alongX) b.set(cx + u, cy + v, cz + k, mc("white_concrete"));
                else b.set(cx + k, cy + v, cz + u, mc("white_concrete"));
            }
        }
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6;
            int u = (int) Math.round(Math.cos(a) * r), v = (int) Math.round(Math.sin(a) * r);
            if (alongX) Shapes.line(b, cx, cy, cz, cx + u, cy + v, cz, 1, mc("iron_bars"));
            else Shapes.line(b, cx, cy, cz, cx, cy + v, cz + u, 1, mc("iron_bars"));
            String c = cab[Math.floorMod(k, cab.length)] + "_concrete";
            for (int d = -1; d <= 1; d++) for (int e = -2; e <= -1; e++) {
                if (alongX) b.set(cx + u + d, cy + v + e, cz, mc(c));
                else b.set(cx, cy + v + e, cz + u + d, mc(c));
            }
        }
        for (int s = -1; s <= 1; s += 2) Shapes.line(b, cx + (alongX ? s * r / 2 : 0), y0, cz + (alongX ? 0 : s * r / 2), cx, cy, cz, 1, mc("white_concrete"));
        b.set(cx, cy, cz, mc("gold_block"));
    }

    // =================================================================== Mini London

    static void london(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the river
            for (int x = x0; x < x0 + 360; x++) {
                for (int z = z0 + 160; z <= z0 + 190; z++) for (int y = g - 3; y <= g; y++) b.set(x, y, z, y == g - 3 ? mc("mud") : mc("water"));
                b.set(x, g + 1, z0 + 159, mc("stone_brick_wall"));
                b.set(x, g + 1, z0 + 191, mc("stone_brick_wall"));
            }
            // the clock tower and the long parliament along the north bank
            int tx = x0 + 80, tz = z0 + 128;
            BlockState sand = mc("smooth_sandstone"), dark = mc("cut_sandstone");
            for (int y = 0; y < 80; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                if (Math.abs(dx) != 5 && Math.abs(dz) != 5) continue;
                b.set(tx + dx, g + 1 + y, tz + dz, (dx + dz + y) % 3 == 0 ? dark : sand);
            }
            for (int[] f : new int[][]{{0, -6}, {0, 6}, {-6, 0}, {6, 0}}) {
                // the clock faces: white rings, black hands
                for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
                    if (Math.hypot(u, v) > 4.4) continue;
                    int x = tx + (f[0] == 0 ? u : f[0]), z = tz + (f[1] == 0 ? u : f[1]);
                    b.set(x, g + 60 + v, z, Math.hypot(u, v) > 3.5 ? mc("gold_block") : (u == 0 && v >= 0) || (v == 0 && u >= 0 && u <= 2) ? mc("black_concrete") : mc("white_concrete"));
                }
            }
            Shapes.pyramid(b, tx - 6, g + 81, tz - 6, 13, mc("gray_concrete"), 1);
            for (int y = g + 88; y <= g + 96; y++) b.set(tx, y, tz, mc("gold_block"));
            for (int x = x0 + 86; x <= x0 + 210; x++) for (int z = z0 + 120; z <= z0 + 155; z++) {
                boolean wall = x == x0 + 86 || x == x0 + 210 || z == z0 + 120 || z == z0 + 155;
                for (int y = 1; y <= 22; y++) if (wall) b.set(x, g + y, z, (x % 4 == 0 && y % 6 >= 2 && y % 6 <= 4) ? mc("yellow_stained_glass") : sand);
                b.set(x, g + 23, z, mc("gray_concrete"));
                if (wall && x % 8 == 0) for (int y = 23; y <= 28; y++) b.set(x, g + y, z, dark);
            }
            Districts.walls(b, x0 + 196, g + 1, z0 + 124, x0 + 208, g + 50, z0 + 136, sand);
        });
        steps.add(b -> {
            // the twin-tower bridge: two towers in the river, a road between, high walkways
            int bx = x0 + 262;
            for (int tz : new int[]{z0 + 166, z0 + 184}) {
                Districts.walls(b, bx - 6, g - 3, tz - 4, bx + 6, g + 40, tz + 4, mc("smooth_sandstone"));
                for (int[] c : new int[][]{{-6, -4}, {6, -4}, {-6, 4}, {6, 4}}) Shapes.cone(b, bx + c[0], g + 41, tz + c[1], 2, 6, mc("gray_concrete"), 0);
                Shapes.pyramid(b, bx - 6, g + 41, tz - 4, 13, mc("gray_concrete"), 1);
                for (int x = bx - 4; x <= bx + 4; x++) for (int y = g + 3; y <= g + 8; y++) for (int z : new int[]{tz - 4, tz + 4}) b.set(x, y, z, CityBuilder.AIR);
            }
            for (int z = z0 + 150; z <= z0 + 200; z++) for (int x = bx - 4; x <= bx + 4; x++) {
                b.set(x, g + 2, z, mc("polished_andesite"));
                if (Math.abs(x - bx) == 4) b.set(x, g + 3, z, mc("light_blue_concrete"));
            }
            for (int z = z0 + 166; z <= z0 + 184; z++) for (int x = bx - 3; x <= bx + 3; x++) {
                b.set(x, g + 34, z, mc("light_blue_concrete"));
                if (Math.abs(x - bx) == 3) b.set(x, g + 35, z, mc("light_blue_concrete"));
            }
            for (int s = -1; s <= 1; s += 2) {
                Shapes.line(b, bx + s * 4, g + 30, z0 + 166, bx + s * 4, g + 3, z0 + 140, 1, mc("light_blue_concrete"));
                Shapes.line(b, bx + s * 4, g + 30, z0 + 184, bx + s * 4, g + 3, z0 + 210, 1, mc("light_blue_concrete"));
            }
            // the big wheel on the south bank
            ferrisWheel(b, x0 + 180, g + 1, z0 + 214, 26, true);
        });
        steps.add(b -> {
            // the domed cathedral
            int cx = x0 + 300, cz = z0 + 292;
            Districts.box(b, cx - 26, g + 1, cz - 14, cx + 26, g + 20, cz + 14, mc("smooth_stone"));
            Districts.box(b, cx - 25, g + 1, cz - 13, cx + 25, g + 19, cz + 13, CityBuilder.AIR);
            for (int x = cx - 14; x <= cx + 14; x += 4) for (int y = g + 1; y <= g + 16; y++) b.set(x, y, cz + 16, mc("quartz_pillar"));
            for (int x = cx - 15; x <= cx + 15; x++) b.set(x, g + 17, cz + 16, mc("smooth_stone"));
            Shapes.cylinder(b, cx, g + 21, cz, 11, 10, mc("smooth_stone"), true);
            for (double a = 0; a < Math.PI * 2; a += Math.PI / 12) b.set(cx + (int) Math.round(Math.cos(a) * 12), g + 25, cz + (int) Math.round(Math.sin(a) * 12), mc("quartz_pillar"));
            Shapes.dome(b, cx, g + 31, cz, 11, 1.3, mc("light_gray_concrete"));
            for (int y = g + 46; y <= g + 52; y++) b.set(cx, y, cz, mc(y == g + 52 ? "gold_block" : "smooth_stone"));
            // the palace and its gates
            int px = x0 + 60, pz = z0 + 290;
            Districts.box(b, px, g + 1, pz, px + 100, g + 18, pz + 30, mc("smooth_sandstone"));
            for (int x = px; x <= px + 100; x++) for (int y = g + 3; y <= g + 15; y += 4) if (x % 3 == 0) b.set(x, y, pz, mc("glass"));
            for (int x = px - 10; x <= px + 110; x++) {
                b.set(x, g + 1, pz - 30, mc("black_concrete"));
                for (int y = g + 2; y <= g + 4; y++) b.set(x, y, pz - 30, x % 3 == 0 ? mc("gold_block") : mc("iron_bars"));
            }
            for (int x = px + 45; x <= px + 55; x++) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, pz - 30, CityBuilder.AIR);
            for (int gx : new int[]{px + 40, px + 60}) {
                Districts.box(b, gx, g + 1, pz - 34, gx + 2, g + 4, pz - 32, mc("red_concrete"));
                b.set(gx + 1, g + 2, pz - 34, CityBuilder.AIR);
                b.set(gx + 1, g + 3, pz - 34, CityBuilder.AIR);
            }
            Shapes.disc(b, px + 50, g, pz - 15, 7, mc("water"));
            for (int y = g + 1; y <= g + 8; y++) b.set(px + 50, y, pz - 15, mc("gold_block"));
        });
        steps.add(b -> {
            // street life: red phone boxes, double-decker buses, the old white tower
            for (int x = x0 + 20; x < x0 + 360; x += 40) {
                Districts.box(b, x + 10, g + 1, z0 + 58, x + 11, g + 4, z0 + 59, mc("red_concrete"));
                b.set(x + 10, g + 2, z0 + 59, mc("glass"));
                b.set(x + 10, g + 3, z0 + 59, mc("glass"));
                b.set(x + 10, g + 5, z0 + 58, mc("red_concrete"));
            }
            for (int x = x0; x < x0 + 360; x++) for (int z = z0 + 62; z <= z0 + 72; z++) b.set(x, g, z, mc("black_concrete"));
            for (int k = 0; k < 4; k++) {
                int bx = x0 + 30 + k * 80;
                Districts.box(b, bx, g + 1, z0 + 64, bx + 10, g + 6, z0 + 67, mc("red_concrete"));
                for (int x = bx + 1; x <= bx + 9; x++) {
                    b.set(x, g + 3, z0 + 64, mc("glass"));
                    b.set(x, g + 5, z0 + 64, mc("glass"));
                }
                for (int x : new int[]{bx + 2, bx + 8}) b.set(x, g + 1, z0 + 63, mc("black_concrete"));
            }
            int wx = x0 + 310, wz = z0 + 96;
            Districts.walls(b, wx - 12, g + 1, wz - 12, wx + 12, g + 26, wz + 12, mc("white_concrete"));
            for (int[] c : new int[][]{{-12, -12}, {12, -12}, {-12, 12}, {12, 12}}) {
                Shapes.cylinder(b, wx + c[0], g + 1, wz + c[1], 3, 31, mc("white_concrete"), false);
                Shapes.dome(b, wx + c[0], g + 32, wz + c[1], 3, 1.3, mc("gray_concrete"));
            }
            for (int x = wx - 12; x <= wx + 12; x += 2) for (int z : new int[]{wz - 12, wz + 12}) b.set(x, g + 27, z, mc("white_concrete"));
            for (int x = wx - 30; x <= wx + 30; x++) for (int z = wz - 30; z <= wz + 30; z++)
                if (Math.max(Math.abs(x - wx), Math.abs(z - wz)) == 30) for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z, mc("stone_bricks"));
            for (int x = wx - 3; x <= wx + 3; x++) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, wz + 30, CityBuilder.AIR);
        });
    }

    // =================================================================== Mini Rome

    static void rome(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> colosseum(b, x0 + 180, g + 1, z0 + 180));
        steps.add(b -> {
            // the coin fountain: a palace front, a big basin, a statue in the middle
            int fx = x0 + 60, fz = z0 + 300;
            Districts.box(b, fx - 30, g + 1, fz - 16, fx + 30, g + 26, fz - 12, mc("smooth_quartz"));
            for (int x = fx - 28; x <= fx + 28; x += 5) for (int y = g + 1; y <= g + 22; y++) b.set(x, y, fz - 11, mc("quartz_pillar"));
            for (int dx = -24; dx <= 24; dx++) for (int dz = -10; dz <= 14; dz++) {
                double e = (dx / 24.0) * (dx / 24.0) + ((dz - 2) / 12.0) * ((dz - 2) / 12.0);
                if (e > 1.05) continue;
                b.set(fx + dx, g, fz + dz, e > 0.85 ? mc("smooth_quartz") : mc("water"));
                b.set(fx + dx, g - 1, fz + dz, mc("light_blue_concrete"));
                if (e > 0.85) b.set(fx + dx, g + 1, fz + dz, mc("smooth_quartz_slab[type=bottom]"));
            }
            for (int y = g + 1; y <= g + 12; y++) b.set(fx, y, fz - 8, mc("smooth_quartz"));
            b.set(fx, g + 13, fz - 8, mc("gold_block"));
            for (int s : new int[]{-6, 6}) for (int y = g + 6; y >= g + 1; y--) b.set(fx + s, y, fz - 8, mc("water"));
            // the Pantheon: a round temple with a dome and a porch of columns
            int px = x0 + 300, pz = z0 + 300;
            Shapes.cylinder(b, px, g + 1, pz, 18, 20, mc("smooth_stone"), true);
            Shapes.dome(b, px, g + 21, pz, 18, 0.85, mc("light_gray_concrete"));
            Shapes.ring(b, px, g + 36, pz, 3, mc("air"));
            for (int x = px - 10; x <= px + 10; x += 4) for (int z = pz + 18; z <= pz + 26; z += 4) for (int y = g + 1; y <= g + 15; y++) b.set(x, y, z, mc("quartz_pillar"));
            for (int k = 0; k < 6; k++) for (int x = px - 12 + k * 2; x <= px + 12 - k * 2; x++) for (int z = pz + 17; z <= pz + 27; z++) b.set(x, g + 16 + k, z, mc("smooth_stone"));
        });
        steps.add(b -> {
            // the leaning tower: white rings of arches, tipped
            int tx = x0 + 300, tz = z0 + 70;
            for (int y = 0; y < 56; y++) {
                int off = (int) Math.round(y * 0.1);
                boolean gallery = y % 7 >= 5;
                Shapes.cylinder(b, tx + off, g + 1 + y, tz, 8, 1, gallery ? mc("quartz_bricks") : mc("smooth_quartz"), true);
                if (gallery) for (double a = 0; a < Math.PI * 2; a += Math.PI / 8)
                    b.set(tx + off + (int) Math.round(Math.cos(a) * 9), g + 1 + y, tz + (int) Math.round(Math.sin(a) * 9), mc("quartz_pillar"));
            }
            Shapes.cylinder(b, tx + 6, g + 57, tz, 5, 5, mc("smooth_quartz"), true);
            // the great dome, its church, and the arms of columns round the square
            int dx = x0 + 70, dz = z0 + 70;
            Districts.box(b, dx - 25, g + 1, dz - 35, dx + 25, g + 26, dz - 5, mc("smooth_sandstone"));
            Shapes.cylinder(b, dx, g + 27, dz - 20, 13, 12, mc("smooth_sandstone"), true);
            Shapes.dome(b, dx, g + 39, dz - 20, 13, 1.4, mc("light_blue_terracotta"));
            for (int y = g + 57; y <= g + 66; y++) b.set(dx, y, dz - 20, mc(y == g + 66 ? "gold_block" : "smooth_sandstone"));
            // the two curved arms of columns round the oval square in front, open at the south, an obelisk in the middle
            for (double a = 0; a < Math.PI * 2; a += 0.045) {
                double c = Math.cos(a), sn = Math.sin(a);
                if (sn < -0.55 || sn > 0.8) continue; // (the church at the back, the way in at the front)
                for (int k = 0; k < 2; k++) {
                    int x = dx + (int) Math.round(c * (32 + k * 4)), z = dz + 22 + (int) Math.round(sn * (20 + k * 3));
                    for (int y = g + 1; y <= g + 10; y++) b.set(x, y, z, mc("quartz_pillar"));
                    b.set(x, g + 11, z, mc("smooth_quartz_slab[type=bottom]"));
                }
            }
            for (int y = g + 1; y <= g + 20; y++) b.set(dx, y, dz + 22, mc(y == g + 20 ? "gold_block" : "smooth_quartz"));
            // the grand steps up a slope, and a little church at the top
            for (int k = 0; k < 18; k++) for (int x = x0 + 160; x <= x0 + 200; x++) for (int z = z0 + 320 - k * 2 - 1; z <= z0 + 320 - k * 2; z++) {
                for (int y = g + 1; y <= g + k; y++) b.set(x, y, z, mc("smooth_sandstone"));
                b.set(x, g + k + 1, z, mc("sandstone_slab[type=bottom]"));
            }
            Districts.box(b, x0 + 165, g + 19, z0 + 270, x0 + 195, g + 34, z0 + 284, mc("pink_terracotta"));
            for (int s : new int[]{168, 192}) Shapes.cone(b, x0 + s, g + 35, z0 + 277, 3, 8, mc("gray_concrete"), 0);
            for (int z = z0 + 300; z <= z0 + 340; z += 10) for (int x : new int[]{x0 + 152, x0 + 208}) Shapes.tree(b, x, g + 1, z, 5, "azalea_leaves", "oak_log");
        });
    }

    static void colosseum(BuildQueue.Builder b, int cx, int y0, int cz) {
        BlockState stone = mc("smooth_sandstone"), arch = mc("cut_sandstone");
        for (double a = 0; a < Math.PI * 2; a += 0.004) {
            for (int k = 0; k < 6; k++) {
                double rx = 50 - k, rz = 40 - k;
                int x = cx + (int) Math.round(Math.cos(a) * rx), z = cz + (int) Math.round(Math.sin(a) * rz);
                // the ruined side: the outer ring stops lower on the south-west
                int top = a > Math.PI * 0.6 && a < Math.PI * 1.1 ? 24 : 36;
                for (int y = 0; y < top; y++) {
                    boolean opening = k == 0 && (y % 12 >= 2 && y % 12 <= 8) && ((int) Math.round(a * 52 / Math.PI)) % 2 == 0;
                    if (opening) continue;
                    if (k > 0 && k < 5 && y > 2 && y % 12 != 0) continue;
                    b.set(x, y0 + y, z, y % 12 == 0 ? arch : stone);
                }
            }
            // the seating rising inward
            for (int k = 6; k < 22; k++) {
                double rx = 50 - k, rz = 40 - k;
                int x = cx + (int) Math.round(Math.cos(a) * rx), z = cz + (int) Math.round(Math.sin(a) * rz);
                b.set(x, y0 + (22 - k), z, mc("sandstone_slab[type=top]"));
            }
        }
        // the arena floor and the ruins under it
        for (int dx = -30; dx <= 30; dx++) for (int dz = -20; dz <= 20; dz++) {
            if ((dx / 29.0) * (dx / 29.0) + (dz / 19.0) * (dz / 19.0) > 1) continue;
            b.set(cx + dx, y0 - 1, cz + dz, (dx % 5 == 0 || dz % 5 == 0) && Math.abs(dx) < 22 ? mc("sandstone_wall") : mc("sand"));
        }
    }

    // =================================================================== Mini Egypt

    static void egypt(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> Shapes.pyramid(b, x0 + 30, g + 1, z0 + 30, 121, mc("smooth_sandstone"), 2));
        steps.add(b -> {
            Shapes.pyramid(b, x0 + 160, g + 1, z0 + 46, 91, mc("sandstone"), 2);
            Shapes.pyramid(b, x0 + 160, g + 1 + 43, z0 + 46 + 43, 5, mc("smooth_quartz"), 0);
            Shapes.pyramid(b, x0 + 262, g + 1, z0 + 120, 51, mc("cut_sandstone"), 2);
        });
        steps.add(b -> {
            // the Sphinx: a lying lion with a head-dress, looking east... toward you
            int sx = x0 + 120, sz = z0 + 228;
            Districts.box(b, sx - 30, g + 1, sz - 6, sx + 10, g + 9, sz + 6, mc("smooth_sandstone"));
            for (int s : new int[]{-5, 3}) Districts.box(b, sx + 10, g + 1, sz + s, sx + 24, g + 3, sz + s + 2, mc("smooth_sandstone"));
            Districts.box(b, sx + 4, g + 9, sz - 5, sx + 14, g + 22, sz + 5, mc("sandstone"));
            for (int y = g + 9; y <= g + 22; y++) for (int s : new int[]{-6, 6}) b.set(sx + 8, y, sz + s, mc(y % 2 == 0 ? "blue_terracotta" : "yellow_terracotta"));
            Districts.box(b, sx + 15, g + 14, sz - 3, sx + 15, g + 18, sz + 3, mc("cut_sandstone"));
            b.set(sx + 15, g + 17, sz - 2, mc("black_concrete"));
            b.set(sx + 15, g + 17, sz + 2, mc("black_concrete"));
            // obelisks
            for (int ox : new int[]{x0 + 240, x0 + 260}) {
                for (int y = 0; y < 30; y++) {
                    int w = y < 26 ? 1 : 0;
                    for (int a = -w; a <= w; a++) for (int c = -w; c <= w; c++) b.set(ox + a, g + 1 + y, z0 + 270 + c, mc(y >= 28 ? "gold_block" : "smooth_sandstone"));
                }
            }
            // the oasis and the river with a sailboat
            Shapes.disc(b, x0 + 70, g, z0 + 300, 14, mc("water"));
            for (int k = 0; k < 10; k++) {
                double a = k * Math.PI / 5;
                Shapes.palm(b, x0 + 70 + (int) Math.round(Math.cos(a) * 17), g + 1, z0 + 300 + (int) Math.round(Math.sin(a) * 17), 8 + k % 3);
            }
            for (int x = x0 + 330; x < x0 + 360; x++) for (int z = z0; z < z0 + 360; z++) for (int y = g - 3; y <= g; y++) b.set(x, y, z, y == g - 3 ? mc("mud") : mc("water"));
            for (int z = z0; z < z0 + 360; z += 5) b.set(x0 + 328, g + 1, z, mc("sugar_cane"));
            int bz = z0 + 250;
            for (int dz = -4; dz <= 4; dz++) b.set(x0 + 345, g + 1, bz + dz, mc("oak_planks"));
            for (int y = g + 2; y <= g + 12; y++) b.set(x0 + 345, y, bz, mc("oak_fence"));
            for (int y = g + 4; y <= g + 11; y++) for (int dz = 1; dz <= 11 - (y - g); dz++) b.set(x0 + 345, y, bz + dz - 3, mc("white_wool"));
        });
    }

    // =================================================================== Mini Tokyo

    static void tokyo(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the snowy mountain (a cone, a white cap) far behind everything
            Shapes.cone(b, x0 + 180, g + 1, z0 + 80, 80, 110, mc("stone"), 3);
            for (int y = 75; y < 110; y++) {
                double r = 80 * (1 - y / 110.0);
                Shapes.ring(b, x0 + 180, g + 1 + y, z0 + 80, r, mc("snow_block"));
                Shapes.ring(b, x0 + 180, g + 1 + y, z0 + 80, Math.max(0, r - 1), mc("snow_block"));
            }
            for (int y = 0; y < 30; y += 2) Shapes.ring(b, x0 + 180, g + 1 + y, z0 + 80, 80 * (1 - y / 110.0), mc("moss_block"));
        });
        steps.add(b -> {
            // the five-storey pagoda
            int px = x0 + 90, pz = z0 + 230;
            for (int f = 0; f < 5; f++) {
                int w = 8 - f, y = g + 1 + f * 8;
                Districts.box(b, px - w + 2, y, pz - w + 2, px + w - 2, y + 5, pz + w - 2, mc("red_concrete"));
                Districts.box(b, px - w + 3, y, pz - w + 3, px + w - 3, y + 5, pz + w - 3, CityBuilder.AIR);
                for (int k = 0; k < 2; k++) for (int x = -w - 1 + k; x <= w + 1 - k; x++) for (int z = -w - 1 + k; z <= w + 1 - k; z++)
                    if (Math.max(Math.abs(x), Math.abs(z)) >= w - 1 + k - 1) b.set(px + x, y + 6 + k, pz + z, mc("dark_oak_planks"));
                for (int[] c : new int[][]{{-w - 2, -w - 2}, {w + 2, -w - 2}, {-w - 2, w + 2}, {w + 2, w + 2}}) b.set(px + c[0], y + 7, pz + c[1], mc("dark_oak_slab[type=bottom]"));
            }
            for (int y = g + 41; y <= g + 52; y++) b.set(px, y, pz, mc(y % 3 == 0 ? "gold_block" : "iron_chain"));
            // the path of red gates
            for (int k = 0; k < 9; k++) {
                int gx = x0 + 250 + k * 10, gz = z0 + 200;
                for (int y = g + 1; y <= g + 9; y++) {
                    b.set(gx, y, gz - 4, mc("red_concrete"));
                    b.set(gx, y, gz + 4, mc("red_concrete"));
                }
                for (int z = gz - 6; z <= gz + 6; z++) {
                    b.set(gx, g + 10, z, mc("black_concrete"));
                    if (Math.abs(z - gz) <= 5) b.set(gx, g + 8, z, mc("red_concrete"));
                }
                for (int z = gz - 3; z <= gz + 3; z++) for (int x = gx - 5; x <= gx + 5; x++) b.set(x, g, z, mc("gravel"));
            }
        });
        steps.add(b -> {
            // cherry blossoms round a pond with a red bridge
            Random r = new Random(3);
            Shapes.disc(b, x0 + 180, g, z0 + 236, 10, mc("water"));
            for (int x = x0 + 168; x <= x0 + 192; x++) {
                int arc = (int) Math.round(3 * Math.sin((x - x0 - 168) / 24.0 * Math.PI));
                b.set(x, g + 1 + arc, z0 + 236, mc("red_concrete"));
            }
            for (int k = 0; k < 26; k++) {
                int x = x0 + 130 + r.nextInt(110), z = z0 + 215 + r.nextInt(60);
                if (Math.hypot(x - x0 - 180, z - z0 - 236) < 13 || Math.abs(x - x0 - 180) < 7 && z - z0 > 252 || Math.hypot(x - x0 - 230, z - z0 - 274) < 8) continue;
                Shapes.tree(b, x, g + 1, z, 5 + r.nextInt(3), "cherry_leaves", "cherry_log");
            }
            // the red lattice tower
            int tx = x0 + 300, tz = z0 + 300;
            for (int y = 0; y < 90; y++) {
                int w = (int) Math.round(12 * (1 - y / 100.0) + 1);
                for (int k = -w; k <= w; k++) for (int[] e : new int[][]{{k, -w}, {k, w}, {-w, k}, {w, k}}) {
                    boolean frame = Math.abs(e[0]) == w && Math.abs(e[1]) == w || Math.floorMod(k + y, 4) == 0;
                    if (frame) b.set(tx + e[0], g + 1 + y, tz + e[1], mc((y / 10) % 2 == 0 ? "red_concrete" : "white_concrete"));
                }
            }
            for (int y : new int[]{30, 60}) for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) b.set(tx + x, g + y, tz + z, mc("light_gray_concrete"));
            for (int y = g + 91; y <= g + 105; y++) b.set(tx, y, tz, mc("lightning_rod"));
        });
        steps.add(b -> {
            // the neon street: narrow buildings, glowing signs in every colour
            String[] neon = {"magenta", "cyan", "lime", "yellow", "pink", "light_blue", "orange", "purple"};
            for (int k = 0; k < 11; k++) {
                int ax = x0 + 20 + k * 12;
                int h = 14 + (k * 7) % 12;
                Districts.box(b, ax, g + 1, z0 + 320, ax + 10, g + h, z0 + 332, mc(k % 2 == 0 ? "gray_concrete" : "light_gray_concrete"));
                for (int y = g + 3; y <= g + h - 2; y += 3) for (int x = ax + 2; x <= ax + 8; x++) b.set(x, y, z0 + 333, mc(neon[Math.floorMod(k + y, neon.length)] + "_stained_glass"));
                for (int y = g + 4; y < g + h - 1; y++) b.set(ax + 5, y, z0 + 334, mc("sea_lantern"));
            }
            for (int x = x0 + 20; x < x0 + 152; x++) for (int z = z0 + 335; z <= z0 + 355; z++) b.set(x, g, z, mc(z % 4 == 0 ? "white_concrete" : "black_concrete"));
            // the zen garden: raked sand, stones, a stone lantern
            for (int x = x0 + 40; x <= x0 + 80; x++) for (int z = z0 + 165; z <= z0 + 195; z++) b.set(x, g, z, mc((z % 2 == 0) ? "white_concrete_powder" : "sand"));
            for (int[] s : new int[][]{{50, 175}, {68, 182}, {58, 190}}) Districts.box(b, x0 + s[0], g + 1, z0 + s[1], x0 + s[0] + 1, g + 2, z0 + s[1] + 1, mc("mossy_cobblestone"));
            for (int y = g + 1; y <= g + 3; y++) b.set(x0 + 44, y, z0 + 168, mc(y == g + 3 ? "lantern" : "stone_brick_wall"));
        });
    }

    // =================================================================== Mini Sydney

    static void sydney(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the harbour: water across the south, the point the opera house stands on
            for (int x = x0; x < x0 + 360; x++) for (int z = z0 + 180; z < z0 + 360; z++) {
                boolean point = Math.hypot(x - x0 - 180, z - z0 - 196) < 34;
                boolean beach = x > x0 + 300;
                if (point) b.set(x, g, z, mc("smooth_stone"));
                else if (beach) b.set(x, g, z, x > x0 + 340 ? mc("water") : mc("sand"));
                else for (int y = g - 4; y <= g; y++) b.set(x, y, z, y == g - 4 ? mc("sand") : mc("water"));
            }
            // the opera house: white sails, three rows, tilting back
            int ox = x0 + 180, oz = z0 + 196;
            for (int row = 0; row < 3; row++) for (int k = 0; k < 4; k++) {
                int sx = ox - 18 + row * 14, sz = oz - 6 + k * 6;
                double h = 22 - k * 4 - row * 2;
                for (double a = 0; a <= Math.PI / 2; a += 0.03) for (double t = -1; t <= 1; t += 0.08) {
                    int x = sx + (int) Math.round(Math.cos(a) * h * 0.6 * (1 - Math.abs(t) * 0.3));
                    int y = g + 1 + (int) Math.round(Math.sin(a) * h);
                    int z = sz + (int) Math.round(t * h * 0.35);
                    b.set(x, y, z, mc((x + y + z) % 4 == 0 ? "white_concrete" : "white_glazed_terracotta"));
                }
            }
            Districts.box(b, ox - 26, g + 1, oz - 12, ox + 26, g + 2, oz + 16, mc("pink_terracotta"));
        });
        steps.add(b -> {
            // the big arch bridge over the harbour, north-south at x 60
            int bx = x0 + 60;
            for (int z = z0 + 150; z <= z0 + 260; z++) for (int x = bx - 5; x <= bx + 5; x++) b.set(x, g + 8, z, mc("gray_concrete"));
            for (double a = 0; a <= Math.PI; a += 0.005) {
                int z = z0 + 205 + (int) Math.round(Math.cos(a) * 55), y = g + 8 + (int) Math.round(Math.sin(a) * 38);
                for (int s : new int[]{-5, 5}) for (int t = 0; t < 2; t++) b.set(bx + s, y + t, z, mc("gray_concrete"));
                if (((int) (a * 60)) % 3 == 0) for (int s : new int[]{-5, 5}) for (int y2 = g + 9; y2 < y; y2++) b.set(bx + s, y2, z, mc("iron_bars"));
            }
            for (int[] p : new int[][]{{bx, z0 + 148}, {bx, z0 + 262}}) for (int s : new int[]{-1, 1}) Districts.box(b, p[0] + s * 7 - 2, g + 1, p[1] - 3, p[0] + s * 7 + 2, g + 22, p[1] + 3, mc("smooth_stone"));
            for (int z = z0 + 150; z <= z0 + 260; z += 10) for (int y = g - 4; y < g + 8; y++) if (z == z0 + 150 || z == z0 + 260) b.set(bx, y, z, mc("stone"));
            // the city behind: towers
            Random r = new Random(5);
            for (int k = 0; k < 14; k++) {
                int tx = x0 + 100 + k * 16, h = 30 + r.nextInt(50);
                Districts.box(b, tx, g + 1, z0 + 40, tx + 10, g + h, z0 + 50, mc(new String[]{"light_blue_stained_glass", "gray_concrete", "white_concrete", "cyan_terracotta"}[Math.floorMod(k, 4)]));
            }
            for (int x = x0 + 300; x < x0 + 340; x += 8) Shapes.palm(b, x, g + 1, z0 + 280 + (x % 16), 9);
        });
    }

    // =================================================================== Mini Agra

    static void agra(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            int cx = x0 + 180, cz = z0 + 100;
            BlockState marble = mc("white_concrete"), trim = mc("smooth_quartz");
            Districts.box(b, cx - 42, g + 1, cz - 42, cx + 42, g + 4, cz + 42, trim);
            Districts.box(b, cx - 22, g + 5, cz - 22, cx + 22, g + 34, cz + 22, marble);
            Districts.box(b, cx - 21, g + 5, cz - 21, cx + 21, g + 33, cz + 21, CityBuilder.AIR);
            // the great pointed arches in each face
            for (int[] f : new int[][]{{0, -22}, {0, 22}, {-22, 0}, {22, 0}}) for (int u = -6; u <= 6; u++) for (int v = 0; v <= 20; v++) {
                double arch = v < 12 ? 6 : 6 * Math.cos((v - 12) / 8.0 * Math.PI / 2);
                if (Math.abs(u) > arch) continue;
                int x = cx + (f[0] == 0 ? u : f[0]), z = cz + (f[1] == 0 ? u : f[1]);
                b.set(x, g + 5 + v, z, Math.abs(u) > arch - 1.2 ? mc("black_concrete") : (v < 4 ? CityBuilder.AIR : mc("light_gray_concrete")));
            }
            Shapes.cylinder(b, cx, g + 35, cz, 12, 6, marble, false);
            Shapes.onion(b, cx, g + 41, cz, 13, marble);
            for (int y = g + 75; y <= g + 82; y++) b.set(cx, y, cz, mc("gold_block"));
            for (int[] c : new int[][]{{-15, -15}, {15, -15}, {-15, 15}, {15, 15}}) {
                Shapes.cylinder(b, cx + c[0], g + 35, cz + c[1], 4, 3, marble, false);
                Shapes.onion(b, cx + c[0], g + 38, cz + c[1], 4, marble);
            }
            for (int[] c : new int[][]{{-38, -38}, {38, -38}, {-38, 38}, {38, 38}}) {
                Shapes.cylinder(b, cx + c[0], g + 5, cz + c[1], 2.5, 42, marble, false);
                for (int y : new int[]{18, 32}) Shapes.disc(b, cx + c[0], g + y, cz + c[1], 3.5, trim);
                Shapes.onion(b, cx + c[0], g + 47, cz + c[1], 2.5, marble);
            }
        });
        steps.add(b -> {
            // the reflecting pool and its gardens with cypress trees, up to the red gate
            for (int z = z0 + 145; z <= z0 + 330; z++) {
                for (int x = x0 + 174; x <= x0 + 186; x++) {
                    boolean water = x > x0 + 175 && x < x0 + 185;
                    b.set(x, g, z, water ? mc("water") : mc("smooth_quartz"));
                    if (water) b.set(x, g - 1, z, mc("light_blue_concrete"));
                }
                for (int x : new int[]{x0 + 165, x0 + 195}) b.set(x, g, z, mc("red_terracotta"));
                if (z % 12 == 0) for (int x : new int[]{x0 + 168, x0 + 192}) {
                    for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z, Shapes.leaves("spruce_leaves"));
                    b.set(x, g + 8, z, Shapes.leaves("spruce_leaves"));
                }
            }
            for (int x = x0 + 172; x <= x0 + 188; x++) for (int z = z0 + 298; z <= z0 + 308; z++) b.set(x, g, z, mc("smooth_quartz"));
            for (int x = x0 + 120; x <= x0 + 240; x++) for (int z = z0 + 150; z <= z0 + 330; z++)
                if ((x < x0 + 165 || x > x0 + 195) && (x + z) % 9 == 0) b.set(x, g + 1, z, mc((x % 2 == 0) ? "rose_bush" : "peony"));
            int gx = x0 + 180, gz = z0 + 345;
            Districts.box(b, gx - 20, g + 1, gz - 5, gx + 20, g + 26, gz + 5, mc("red_terracotta"));
            for (int u = -5; u <= 5; u++) for (int v = 0; v <= 16; v++) {
                double arch = v < 10 ? 5 : 5 * Math.cos((v - 10) / 6.0 * Math.PI / 2);
                if (Math.abs(u) <= arch) for (int z = gz - 5; z <= gz + 5; z++) b.set(gx + u, g + 1 + v, z, CityBuilder.AIR);
            }
            for (int s : new int[]{-18, -9, 9, 18}) Shapes.onion(b, gx + s, g + 27, gz, 2, mc("white_concrete"));
            // the river behind
            for (int x = x0; x < x0 + 360; x++) for (int z = z0; z < z0 + 22; z++) for (int y = g - 3; y <= g; y++) b.set(x, y, z, mc("water"));
        });
    }

    // =================================================================== Mini Greece

    static int acropolis(int x, int z) {
        double d = Math.hypot(x - 110, z - 110);
        if (d < 30) return 32;
        if (d > 62) return 0;
        return (int) Math.round(32 * (62 - d) / 32);
    }

    static void greece(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            for (int x = 40; x <= 180; x++) for (int z = 40; z <= 200; z++) {
                int h = acropolis(x, z);
                for (int y = 1; y <= h; y++) b.set(x0 + x, g + y, z0 + z, y == h ? (h == 32 ? mc("smooth_sandstone") : mc("coarse_dirt")) : mc("stone"));
            }
            // a path up the south side
            for (int z = 140; z <= 172; z++) for (int x = 106; x <= 114; x++) {
                int h = acropolis(x, z);
                b.set(x0 + x, g + h, z0 + z, mc("smooth_sandstone"));
            }
            // the Parthenon: a platform, columns all round, a low roof
            int px = x0 + 110, pz = z0 + 110, y = g + 33;
            Districts.box(b, px - 24, y, pz - 12, px + 24, y, pz + 12, mc("smooth_quartz"));
            for (int x = px - 22; x <= px + 22; x += 4) for (int z : new int[]{pz - 10, pz + 10}) {
                boolean ruined = x == px + 6 && z == pz + 10;
                for (int yy = y + 1; yy <= y + (ruined ? 5 : 14); yy++) b.set(x, yy, z, mc("quartz_pillar"));
            }
            for (int z = pz - 6; z <= pz + 6; z += 4) for (int x : new int[]{px - 22, px + 22}) for (int yy = y + 1; yy <= y + 14; yy++) b.set(x, yy, z, mc("quartz_pillar"));
            for (int x = px - 23; x <= px + 23; x++) for (int z = pz - 11; z <= pz + 11; z++) {
                if (x > px + 4 && x < px + 12 && z > pz) continue; // the broken corner
                b.set(x, y + 15, z, mc("smooth_quartz"));
                if (Math.abs(z - pz) < 11 - Math.abs(x - px) / 4) b.set(x, y + 16, z, mc("smooth_quartz_slab[type=bottom]"));
            }
            // the theatre: a half bowl of steps
            for (double a = 0; a <= Math.PI; a += 0.01) for (int k = 0; k < 18; k++) {
                int x = x0 + 110 + (int) Math.round(Math.cos(a) * (10 + k)), z = z0 + 270 + (int) Math.round(Math.sin(a) * (10 + k));
                for (int yy = g + 1; yy <= g + 1 + k / 2; yy++) b.set(x, yy, z, mc("smooth_sandstone"));
            }
        });
        steps.add(b -> {
            // the cliff by the sea with white houses and blue domes stepping down it
            for (int x = 210; x < 360; x++) for (int z = 0; z < 360; z++) {
                int top = x < 280 ? 30 - Math.max(0, (x - 250)) : 0;
                if (x >= 280) {
                    for (int y = g - 4; y <= g; y++) b.set(x0 + x, y, z0 + z, y == g - 4 ? mc("sand") : mc("water"));
                    continue;
                }
                for (int y = 1; y <= top; y++) b.set(x0 + x, g + y, z0 + z, y == top ? mc("white_concrete") : mc("terracotta"));
            }
            Random r = new Random(11);
            for (int k = 0; k < 40; k++) {
                int hx = 226 + r.nextInt(48), hz = 10 + r.nextInt(340);
                if (Math.abs(hz - 180) < 7 || Math.abs(hz - 120) < 7 || Math.abs(hz - 60) < 12 || Math.abs(hz - 240) < 8 || Math.abs(hz - 300) < 8) continue;
                int top = hx < 250 ? 30 : 30 - (hx - 250);
                int w = 3 + r.nextInt(3);
                Districts.box(b, x0 + hx, g + top + 1, z0 + hz, x0 + hx + w, g + top + 4, z0 + hz + w, mc("white_concrete"));
                b.set(x0 + hx + w / 2, g + top + 2, z0 + hz, mc("blue_concrete"));
                if (r.nextInt(3) == 0) Shapes.dome(b, x0 + hx + w / 2, g + top + 5, z0 + hz + w / 2, 2, 1, mc("blue_concrete"));
            }
            // the big blue dome church the spot looks at
            Districts.box(b, x0 + 246, g + 31, z0 + 176, x0 + 254, g + 38, z0 + 184, mc("white_concrete"));
            Shapes.dome(b, x0 + 250, g + 39, z0 + 180, 5, 1.2, mc("blue_concrete"));
            b.set(x0 + 250, g + 46, z0 + 180, mc("white_concrete"));
            // windmills on the cliff top
            for (int wz : new int[]{z0 + 50, z0 + 60, z0 + 70}) {
                Shapes.cylinder(b, x0 + 245, g + 31, wz, 3, 9, mc("white_concrete"), false);
                Shapes.cone(b, x0 + 245, g + 40, wz, 3.5, 3, mc("brown_terracotta"), 0);
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3;
                    Shapes.line(b, x0 + 241, g + 38, wz, x0 + 241, g + 38 + Math.sin(a) * 7, wz + Math.cos(a) * 7, 1, mc("white_wool"));
                }
            }
            // white steps down the slope to the water, and a little harbour pier
            for (int x = 250; x < 280; x++) for (int z = z0 + 236; z <= z0 + 244; z++) b.set(x0 + x, g + 30 - (x - 250), z, mc("smooth_quartz_stairs[facing=west]"));
            for (int x = x0 + 276; x <= x0 + 330; x++) for (int z = z0 + 297; z <= z0 + 303; z++) {
                b.set(x, g + 1, z, mc("spruce_planks"));
                if ((z == z0 + 297 || z == z0 + 303) && x % 4 == 0) for (int y = g - 3; y <= g + 2; y++) b.set(x, y, z, mc("spruce_log"));
            }
        });
    }

    // =================================================================== Mini Venice

    static void venice(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // canals: the grand canal (z 176..204) and side canals every 60 along x
            for (int x = x0; x < x0 + 360; x++) for (int z = z0; z < z0 + 360; z++) {
                boolean grand = z >= z0 + 176 && z <= z0 + 204;
                boolean side = Math.floorMod(x - x0, 60) >= 28 && Math.floorMod(x - x0, 60) <= 34 && !(z > z0 + 260 && z < z0 + 340 && x > x0 + 120 && x < x0 + 240);
                if (grand || side) for (int y = g - 3; y <= g; y++) b.set(x, y, z, y == g - 3 ? mc("mud") : mc("water"));
                else b.set(x, g, z, (x + z) % 2 == 0 ? mc("stone_bricks") : mc("polished_andesite"));
            }
        });
        steps.add(b -> {
            // houses along the canals in warm colours
            String[] col = {"orange_terracotta", "pink_terracotta", "yellow_terracotta", "red_terracotta", "white_terracotta", "light_gray_terracotta"};
            Random r = new Random(9);
            for (int bx = 0; bx < 360; bx += 60) for (int bz : new int[]{20, 120, 215}) {
                if (bz == 215 && bx >= 120 && bx < 240) continue;
                for (int k = 0; k < 3; k++) {
                    int ax = x0 + bx + 2 + k * 9, h = 12 + r.nextInt(8);
                    Districts.box(b, ax, g + 1, z0 + bz, ax + 7, g + h, z0 + bz + 40, mc(col[r.nextInt(col.length)]));
                    for (int y = g + 3; y < g + h; y += 4) for (int z = z0 + bz + 2; z < z0 + bz + 40; z += 4) {
                        b.set(ax, y, z, mc("dark_oak_trapdoor[facing=west,open=true]"));
                        b.set(ax + 7, y, z, mc("glass"));
                    }
                    for (int z = z0 + bz; z <= z0 + bz + 40; z++) b.set(ax + 3, g + h + 1, z, mc("red_terracotta"));
                }
            }
            // gondolas on the grand canal
            for (int gx = x0 + 20; gx < x0 + 360; gx += 45) {
                for (int dx = -5; dx <= 5; dx++) b.set(gx + dx, g + 1, z0 + 186 + (gx % 3), mc("black_concrete"));
                b.set(gx - 6, g + 2, z0 + 186 + (gx % 3), mc("black_concrete"));
                b.set(gx + 6, g + 2, z0 + 186 + (gx % 3), mc("iron_bars"));
                b.set(gx, g + 2, z0 + 186 + (gx % 3), mc("red_carpet"));
            }
        });
        steps.add(b -> {
            // the arched bridge with its shops over the grand canal
            int cx = x0 + 180;
            for (int z = z0 + 170; z <= z0 + 210; z++) {
                int lift = (int) Math.round(6 * Math.sin((z - z0 - 170) / 40.0 * Math.PI));
                for (int x = cx - 8; x <= cx + 8; x++) {
                    for (int y = g + 1; y <= g + lift; y++) b.set(x, y, z, mc("smooth_sandstone"));
                    b.set(x, g + lift + 1, z, Math.abs(x - cx) <= 2 ? mc("sandstone_stairs[facing=" + (z < z0 + 190 ? "south" : "north") + "]") : mc("smooth_sandstone"));
                    if (Math.abs(x - cx) == 8) for (int y = g + lift + 2; y <= g + lift + 6; y++) b.set(x, y, z, mc("cut_sandstone"));
                    if (Math.abs(x - cx) >= 5 && Math.abs(x - cx) <= 7 && z % 4 == 0) b.set(x, g + lift + 2, z, mc("barrel[facing=up]"));
                }
                for (int x = cx - 8; x <= cx + 8; x++) b.set(x, g + lift + 7, z, mc("orange_terracotta"));
            }
            Shapes.arch(b, cx - 8, g - 3, z0 + 190, 12, false, 17, mc("smooth_sandstone"));
            for (int x = cx - 7; x <= cx + 7; x++) for (int z = z0 + 182; z <= z0 + 198; z++) for (int y = g - 3; y <= g + 2; y++)
                if (Math.hypot(z - z0 - 190, y - g + 3) < 9) b.set(x, y, z, y <= g ? mc("water") : CityBuilder.AIR);
            // the square: the basilica of domes and the tall brick bell tower
            for (int x = x0 + 120; x <= x0 + 240; x++) for (int z = z0 + 260; z <= z0 + 340; z++) b.set(x, g, z, (x % 6 == 0 || z % 6 == 0) ? mc("white_concrete") : mc("light_gray_concrete"));
            int sx = x0 + 180, sz = z0 + 320;
            Districts.box(b, sx - 30, g + 1, sz - 10, sx + 30, g + 18, sz + 15, mc("white_terracotta"));
            for (int u = -24; u <= 24; u += 8) for (int v = 0; v <= 9; v++) for (int z = sz - 10; z <= sz - 10; z++) {
                b.set(sx + u, g + 1 + v, z, v < 7 ? CityBuilder.AIR : mc("gold_block"));
            }
            for (int[] d : new int[][]{{0, 0, 10}, {-18, 0, 6}, {18, 0, 6}, {0, 10, 6}}) {
                Shapes.cylinder(b, sx + d[0], g + 19, sz + d[1], d[2] - 2, 2, mc("white_terracotta"), false);
                Shapes.dome(b, sx + d[0], g + 21, sz + d[1], d[2], 1.3, mc("light_gray_concrete"));
                b.set(sx + d[0], g + 22 + (int) (d[2] * 1.3), sz + d[1], mc("gold_block"));
            }
            int tx = x0 + 250, tz = z0 + 300;
            Districts.walls(b, tx - 5, g + 1, tz - 5, tx + 5, g + 60, tz + 5, mc("bricks"));
            for (int y = g + 61; y <= g + 66; y++) for (int dx = -5; dx <= 5; dx += 10) for (int dz = -5; dz <= 5; dz += 10) b.set(tx + dx, y, tz + dz, mc("white_terracotta"));
            Shapes.pyramid(b, tx - 5, g + 67, tz - 5, 11, mc("green_terracotta"), 1);
            b.set(tx, g + 64, tz, mc("bell[attachment=ceiling]"));
            b.set(tx, g + 65, tz, mc("white_terracotta"));
            // the bridge of sighs: a covered white bridge between two buildings over the side canal
            int bz = z0 + 80;
            Districts.box(b, x0 + 262, g + 1, bz - 14, x0 + 267, g + 20, bz + 14, mc("white_terracotta"));
            Districts.box(b, x0 + 275, g + 1, bz - 14, x0 + 280, g + 20, bz + 14, mc("white_terracotta"));
            for (int x = x0 + 268; x <= x0 + 274; x++) for (int y = g + 8; y <= g + 13; y++) for (int z = bz - 3; z <= bz + 3; z++) {
                boolean shell = y == g + 8 || y == g + 13 || Math.abs(z - bz) == 3;
                if (shell) b.set(x, y, z, (Math.abs(z - bz) == 3 && y == g + 10 && x % 2 == 0) ? mc("iron_bars") : mc("smooth_quartz"));
            }
        });
    }

    // =================================================================== Mini Amsterdam

    static void amsterdam(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // a canal along z 140..160 with little bridges, tall narrow houses on the north bank
            for (int x = x0; x < x0 + 360; x++) for (int z = z0 + 140; z <= z0 + 160; z++) for (int y = g - 3; y <= g; y++) b.set(x, y, z, mc("water"));
            for (int bx : new int[]{x0 + 60, x0 + 180, x0 + 300}) for (int x = bx - 3; x <= bx + 3; x++) for (int z = z0 + 138; z <= z0 + 162; z++) {
                int lift = (int) Math.round(3 * Math.sin((z - z0 - 138) / 24.0 * Math.PI));
                b.set(x, g + lift, z, mc("bricks"));
                if (Math.abs(x - bx) == 3) b.set(x, g + lift + 1, z, mc("iron_bars"));
            }
            String[] col = {"bricks", "brown_terracotta", "black_terracotta", "red_nether_bricks", "white_terracotta", "green_terracotta"};
            for (int k = 0; k < 39; k++) {
                int ax = x0 + 4 + k * 9, h = 16 + (k * 5) % 9;
                Districts.box(b, ax, g + 1, z0 + 100, ax + 7, g + h, z0 + 132, mc(col[Math.floorMod(k, col.length)]));
                for (int y = g + 3; y < g + h; y += 4) for (int x = ax + 1; x <= ax + 6; x += 2) b.set(x, y, z0 + 132, mc("glass"));
                // the stepped gable
                for (int s = 0; s < 4; s++) for (int x = ax + s; x <= ax + 7 - s; x++) b.set(x, g + h + 1 + s, z0 + 132, mc(col[Math.floorMod(k, col.length)]));
                b.set(ax + 3, g + h + 4, z0 + 133, mc("oak_fence"));
            }
            // bikes by the canal (racks and wheels)
            for (int x = x0 + 280; x <= x0 + 320; x += 3) {
                b.set(x, g + 1, z0 + 136, mc("iron_bars"));
                b.set(x, g + 1, z0 + 135, mc(new String[]{"red", "black", "yellow", "blue"}[Math.floorMod(x, 4)] + "_carpet"));
            }
        });
        steps.add(b -> {
            // tulip fields in stripes, and a row of windmills
            String[] tulips = {"red_tulip", "orange_tulip", "pink_tulip", "white_tulip", "allium", "cornflower"};
            for (int x = x0 + 100; x < x0 + 360; x++) for (int z = z0 + 220; z < z0 + 340; z++) {
                int band = ((x - x0 - 100) / 8) % tulips.length;
                if ((x - x0) % 8 == 7) {
                    b.set(x, g, z, mc("water"));
                    continue;
                }
                b.set(x, g, z, mc("grass_block"));
                b.set(x, g + 1, z, mc(tulips[band]));
            }
            for (int k = 0; k < 4; k++) {
                int wx = x0 + 30 + k * 30, wz = z0 + 270;
                Shapes.cone(b, wx, g + 1, wz, 6, 18, mc("dark_oak_planks"), 1);
                Districts.box(b, wx - 3, g + 15, wz - 3, wx + 3, g + 20, wz + 3, mc("dark_oak_planks"));
                Shapes.cone(b, wx, g + 21, wz, 4, 4, mc("spruce_planks"), 0);
                for (int s = 0; s < 4; s++) {
                    double a = s * Math.PI / 2 + k * 0.3;
                    Shapes.line(b, wx, g + 18, wz - 4, wx + Math.cos(a) * 13, g + 18 + Math.sin(a) * 13, wz - 4, 1, mc(s % 2 == 0 ? "white_wool" : "spruce_fence"));
                }
                b.set(wx, g + 1, wz - 6, mc("dark_oak_door[half=lower,facing=north]"));
                b.set(wx, g + 2, wz - 6, mc("dark_oak_door[half=upper,facing=north]"));
            }
        });
    }

    // =================================================================== Mini China

    static int chinaHill(int x, int z) {
        double h = 18 + 14 * Math.sin(x / 40.0) + 8 * Math.sin(x / 17.0 + 1);
        double d = Math.abs(z - 100 - 20 * Math.sin(x / 50.0));
        return Math.max(0, (int) Math.round(h * Math.max(0, 1 - d / 45)));
    }

    static void china(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            for (int x = 0; x < 360; x++) for (int z = 40; z < 160; z++) {
                int h = chinaHill(x, z);
                for (int y = 1; y <= h; y++) b.set(x0 + x, g + y, z0 + z, y == h ? mc("grass_block") : mc("stone"));
                if (h > 3 && (x * 13 + z * 7) % 31 == 0) Shapes.tree(b, x0 + x, g + h + 1, z0 + z, 4, "spruce_leaves", "spruce_log");
            }
        });
        steps.add(b -> {
            // the wall: along the ridge, 6 wide, crenellated, a watchtower every 60
            for (int x = 0; x < 360; x++) {
                int zc = 100 + (int) Math.round(20 * Math.sin(x / 50.0)), h = chinaHill(x, zc);
                for (int dz = -3; dz <= 3; dz++) {
                    for (int y = Math.max(1, h - 3); y <= h + 6; y++) b.set(x0 + x, g + y, z0 + zc + dz, mc("stone_bricks"));
                    b.set(x0 + x, g + h + 7, z0 + zc + dz, Math.abs(dz) < 3 ? mc("polished_andesite") : mc("stone_bricks"));
                    if (Math.abs(dz) == 3) b.set(x0 + x, g + h + 8, z0 + zc + dz, x % 2 == 0 ? mc("stone_bricks") : CityBuilder.AIR);
                }
                if (x % 60 == 0) {
                    Districts.box(b, x0 + x - 5, g + h + 1, z0 + zc - 5, x0 + x + 5, g + h + 15, z0 + zc + 5, mc("stone_bricks"));
                    Districts.box(b, x0 + x - 4, g + h + 8, z0 + zc - 4, x0 + x + 4, g + h + 14, z0 + zc + 4, CityBuilder.AIR);
                    for (int k = 0; k < 3; k++) for (int dx = -6 + k; dx <= 6 - k; dx++) for (int dz = -6 + k; dz <= 6 - k; dz++)
                        b.set(x0 + x + dx, g + h + 16 + k, z0 + zc + dz, mc(k == 2 ? "red_concrete" : "dark_prismarine"));
                }
            }
        });
        steps.add(b -> {
            // the Temple of Heaven: three white round terraces, a round hall, three blue roofs, a gold top
            int cx = x0 + 180, cz = z0 + 280;
            for (int k = 0; k < 3; k++) {
                Shapes.disc(b, cx, g + 1 + k * 2, cz, 34 - k * 7, mc("smooth_quartz"));
                Shapes.disc(b, cx, g + 2 + k * 2, cz, 34 - k * 7, mc("smooth_quartz"));
                Shapes.ring(b, cx, g + 3 + k * 2, cz, 34 - k * 7, mc("smooth_quartz_slab[type=bottom]"));
            }
            int y = g + 7;
            Shapes.cylinder(b, cx, y, cz, 10, 8, mc("red_concrete"), true);
            for (int k = 0; k < 3; k++) {
                int r = 14 - k * 3, yy = y + 8 + k * 7;
                Shapes.cone(b, cx, yy, cz, r, 4, mc("blue_concrete"), 1);
                if (k < 2) Shapes.cylinder(b, cx, yy + 4, cz, r - 4, 3, mc("red_concrete"), true);
            }
            b.set(cx, y + 30, cz, mc("gold_block"));
            b.set(cx, y + 31, cz, mc("gold_block"));
            // the lantern street
            for (int x = x0 + 20; x <= x0 + 120; x++) for (int z = z0 + 262; z <= z0 + 278; z++) b.set(x, g, z, mc("red_terracotta"));
            for (int k = 0; k < 8; k++) {
                int ax = x0 + 20 + k * 13;
                for (int s : new int[]{z0 + 250, z0 + 280}) {
                    Districts.box(b, ax, g + 1, s, ax + 11, g + 9, s + 10, mc("red_concrete"));
                    for (int x = ax - 1; x <= ax + 12; x++) for (int z = s - 1; z <= s + 11; z++) b.set(x, g + 10, z, mc("dark_prismarine"));
                }
            }
            for (int x = x0 + 22; x <= x0 + 118; x += 4) {
                b.set(x, g + 8, z0 + 270, mc("iron_chain"));
                b.set(x, g + 7, z0 + 270, mc("red_wool"));
                b.set(x, g + 6, z0 + 270, mc("shroomlight"));
            }
        });
    }

    // =================================================================== Mini Rio

    static void rio(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the mountain with the statue
            for (int dx = -75; dx <= 75; dx++) for (int dz = -75; dz <= 75; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 75) continue;
                int h = (int) Math.round(80 * Math.pow(1 - d / 75, 1.4));
                for (int y = 1; y <= h; y++) b.set(x0 + 100 + dx, g + y, z0 + 100 + dz, y == h ? mc("grass_block") : mc("stone"));
                if (h > 3 && (dx * 11 + dz * 7) % 19 == 0) b.set(x0 + 100 + dx, g + h + 1, z0 + 100 + dz, Shapes.leaves("jungle_leaves"));
            }
            int sy = g + 81, sx = x0 + 100, sz = z0 + 100;
            Districts.box(b, sx - 3, sy, sz - 3, sx + 3, sy + 6, sz + 3, mc("stone_bricks"));
            // the figure: a robe narrowing up, arms straight out to each side
            for (int y = 0; y < 28; y++) {
                int w = y < 20 ? 3 - y / 10 : 1;
                Districts.box(b, sx - w, sy + 7 + y, sz - 1, sx + w, sy + 7 + y, sz + 1, mc("white_concrete"));
            }
            Districts.box(b, sx - 15, sy + 30, sz, sx + 15, sy + 31, sz, mc("white_concrete"));
            Districts.box(b, sx - 1, sy + 35, sz - 1, sx + 1, sy + 37, sz + 1, mc("white_concrete"));
        });
        steps.add(b -> {
            // the sugarloaf by the sea, a small peak beside it, a cable car line between
            for (int[] m : new int[][]{{280, 130, 36, 58}, {230, 150, 22, 30}}) for (int dx = -m[2]; dx <= m[2]; dx++) for (int dz = -m[2]; dz <= m[2]; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > m[2]) continue;
                int h = (int) Math.round(m[3] * Math.sqrt(1 - Math.pow(d / m[2], 2)));
                for (int y = 1; y <= h; y++) b.set(x0 + m[0] + dx, g + y, z0 + m[1] + dz, y > h - 2 && h < m[3] - 4 ? mc("grass_block") : mc("stone"));
            }
            Shapes.line(b, x0 + 230, g + 31, z0 + 150, x0 + 280, g + 59, z0 + 130, 1, mc("iron_chain"));
            Districts.box(b, x0 + 254, g + 41, z0 + 139, x0 + 257, g + 43, z0 + 142, mc("red_concrete"));
            // the sea and the long beach with the wave pattern walk
            for (int x = x0; x < x0 + 360; x++) {
                for (int z = z0 + 290; z < z0 + 322; z++) {
                    int wave = (int) Math.round(3 * Math.sin((x - x0) / 6.0));
                    b.set(x, g, z, Math.floorMod(z - z0 - 300 - wave, 6) < 3 ? mc("black_concrete") : mc("white_concrete"));
                }
                for (int z = z0 + 322; z < z0 + 340; z++) b.set(x, g, z, mc("sand"));
                for (int z = z0 + 340; z < z0 + 360; z++) for (int y = g - 3; y <= g; y++) b.set(x, y, z, mc("water"));
                if (x % 20 == 0) Shapes.palm(b, x, g + 1, z0 + 288, 10);
            }
        });
    }

    // =================================================================== Mini Liberty Island

    static void liberty(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            for (int x = x0; x < x0 + 240; x++) for (int z = z0; z < z0 + 240; z++) {
                double d = Math.hypot(x - x0 - 120, z - z0 - 120);
                if (d > 70) for (int y = g - 4; y <= g; y++) b.set(x, y, z, y == g - 4 ? mc("sand") : mc("water"));
            }
            for (int z = z0 + 188; z < z0 + 230; z++) for (int x = x0 + 115; x <= x0 + 125; x++) b.set(x, g + 1, z, mc("spruce_planks"));
            int cx = x0 + 120, cz = z0 + 120;
            // the star-shaped fort, the stone pedestal
            for (int k = 0; k < 11; k++) {
                double a = k * Math.PI * 2 / 11;
                Shapes.line(b, cx, g + 1, cz, cx + Math.cos(a) * 26, g + 1, cz + Math.sin(a) * 26, 3, mc("stone_bricks"));
            }
            Shapes.disc(b, cx, g + 4, cz, 14, mc("stone_bricks"));
            Districts.box(b, cx - 8, g + 5, cz - 8, cx + 8, g + 26, cz + 8, mc("smooth_stone"));
            Districts.box(b, cx - 9, g + 24, cz - 9, cx + 9, g + 26, cz + 9, mc("stone_bricks"));
            // the green lady: a robe, the raised arm with the gold torch, the crown of points
            BlockState green = mc("oxidized_copper"), green2 = mc("oxidized_cut_copper");
            int y0 = g + 27;
            for (int y = 0; y < 40; y++) {
                double r = y < 30 ? 6 - y / 10.0 : 3;
                Shapes.cylinder(b, cx, y0 + y, cz, r, 1, y % 4 == 0 ? green2 : green, false);
            }
            Shapes.dome(b, cx, y0 + 40, cz, 3, 1.3, green);
            for (int k = 0; k < 7; k++) {
                double a = k * Math.PI / 6 - Math.PI / 2;
                Shapes.line(b, cx, y0 + 43, cz, cx + Math.cos(a) * 5, y0 + 45, cz + Math.sin(a) * 5 - 1, 1, green);
            }
            Shapes.line(b, cx + 3, y0 + 34, cz, cx + 7, y0 + 54, cz, 2, green);
            Districts.box(b, cx + 6, y0 + 55, cz - 1, cx + 9, y0 + 56, cz + 1, mc("gold_block"));
            b.set(cx + 7, y0 + 57, cz, mc("shroomlight"));
            b.set(cx + 8, y0 + 57, cz, mc("shroomlight"));
            Districts.box(b, cx - 6, y0 + 28, cz - 2, cx - 4, y0 + 33, cz + 1, mc("oxidized_copper"));
        });
    }

    // =================================================================== Mini Niagara

    static void niagara(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the high ground north (30 up) with the river, the horseshoe edge, the basin below
            int cx = x0 + 150, cz = z0 + 110;
            for (int x = x0; x < x0 + 300; x++) for (int z = z0; z < z0 + 300; z++) {
                double d = Math.hypot(x - cx, (z - cz) * 1.4);
                boolean high = z < cz && d > 45 || z < cz - 45;
                if (high) {
                    for (int y = 1; y <= 30; y++) b.set(x, g + y, z, y == 30 ? mc("grass_block") : mc("stone"));
                    boolean river = Math.abs(x - cx) < 60 && z < cz;
                    if (river) for (int y = 28; y <= 30; y++) b.set(x, g + y, z, mc("water"));
                } else if (z < z0 + 260) {
                    for (int y = g - 5; y <= g; y++) b.set(x, y, z, y == g - 5 ? mc("stone") : mc("water"));
                }
            }
            // the falls: a curtain of water down the horseshoe, mist at the bottom (white stained glass)
            for (double a = Math.PI; a <= Math.PI * 2; a += 0.01) {
                int x = cx + (int) Math.round(Math.cos(a) * 46), z = cz + (int) Math.round(Math.sin(a) * 46 / 1.4);
                if (Math.abs(x - cx) >= 60) continue;
                for (int y = 1; y <= 30; y++) b.set(x, g + y, z + 1, mc("water"));
                if ((x + z) % 3 == 0) b.set(x, g + 2, z + 3, mc("white_stained_glass"));
            }
        });
        steps.add(b -> {
            // the boardwalk round the basin, the rainbow across it
            int cx = x0 + 150;
            for (int x = x0 + 40; x <= x0 + 260; x++) for (int z = z0 + 210; z <= z0 + 224; z++) {
                b.set(x, g + 1, z, mc("spruce_planks"));
                if (z == z0 + 210) b.set(x, g + 2, z, mc("spruce_fence"));
            }
            String[] rainbow = {"red", "orange", "yellow", "lime", "light_blue", "blue", "purple"};
            for (int k = 0; k < rainbow.length; k++) {
                double r = 70 - k;
                for (double a = 0; a <= Math.PI; a += 0.004) {
                    int x = cx + (int) Math.round(Math.cos(a) * r), y = g + 2 + (int) Math.round(Math.sin(a) * r * 0.7);
                    b.set(x, y, z0 + 170, mc(rainbow[k] + "_stained_glass"));
                }
            }
            for (int x = x0 + 20; x < x0 + 280; x += 25) Shapes.tree(b, x, g + 1, z0 + 280, 7, "oak_leaves", "oak_log");
        });
    }

    // =================================================================== Mini Stone Circle

    static void stones(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            int cx = x0 + 120, cz = z0 + 120;
            BlockState st = mc("stone"), mossy = mc("mossy_cobblestone"), grey = mc("andesite");
            // the outer ring: 30 uprights, lintels on top all the way round (a few fallen)
            for (int k = 0; k < 30; k++) {
                double a = k * Math.PI * 2 / 30;
                int x = cx + (int) Math.round(Math.cos(a) * 30), z = cz + (int) Math.round(Math.sin(a) * 30);
                boolean fallen = k == 7 || k == 19;
                if (fallen) {
                    Districts.box(b, x - 1, g + 1, z - 3, x + 1, g + 2, z + 3, mossy);
                    continue;
                }
                Districts.box(b, x - 1, g + 1, z - 1, x + 1, g + 12, z + 1, (k % 3 == 0) ? grey : st);
                if (k != 6 && k != 18) {
                    double a2 = (k + 1) * Math.PI * 2 / 30;
                    Shapes.line(b, x, g + 13, z, cx + Math.cos(a2) * 30, g + 13, cz + Math.sin(a2) * 30, 2, st);
                }
            }
            // the inner horseshoe of giant trilithons, open to the south, toward the heel stone
            for (int k = 0; k < 5; k++) {
                double a = Math.PI * (0.15 + k * 0.175);
                int x = cx + (int) Math.round(Math.cos(a) * 15), z = cz - (int) Math.round(Math.sin(a) * 15);
                int h = k == 2 ? 20 : 16;
                Districts.box(b, x - 3, g + 1, z - 1, x - 1, g + h, z + 1, grey);
                Districts.box(b, x + 1, g + 1, z - 1, x + 3, g + h, z + 1, grey);
                Districts.box(b, x - 3, g + h + 1, z - 1, x + 3, g + h + 2, z + 1, st);
            }
            // the heel stone out on the avenue, and the avenue's two banks
            Districts.box(b, cx - 2, g + 1, cz + 82, cx + 2, g + 10, cz + 85, mossy);
            for (int z = cz + 34; z < z0 + 240; z++) for (int x : new int[]{cx - 8, cx + 8}) b.set(x, g + 1, z, mc("grass_block"));
            // a plain of tall grass around it all
            Random r = new Random(13);
            for (int k = 0; k < 900; k++) {
                int x = x0 + r.nextInt(240), z = z0 + r.nextInt(240);
                if (Math.hypot(x - cx, z - cz) < 36 || Math.abs(x - cx) < 10 && z > cz) continue;
                b.set(x, g + 1, z, mc(k % 9 == 0 ? "poppy" : "short_grass"));
            }
        });
    }

    // =================================================================== Mini Easter Island

    static void moai(List<java.util.function.Consumer<BuildQueue.Builder>> steps, int x0, int z0, int g) {
        steps.add(b -> {
            // the sea along the north edge, a rocky shore
            for (int x = x0; x < x0 + 240; x++) for (int z = z0; z < z0 + 70; z++) for (int y = g - 4; y <= g; y++) b.set(x, y, z, y == g - 4 ? mc("sand") : mc("water"));
            for (int x = x0; x < x0 + 240; x++) for (int z = z0 + 70; z < z0 + 80; z++) b.set(x, g, z, (x + z) % 3 == 0 ? mc("basalt") : mc("stone"));
            // the platform with seven heads looking inland (south, toward you)
            for (int x = x0 + 50; x <= x0 + 190; x++) for (int z = z0 + 96; z <= z0 + 112; z++) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, z, mc("cobblestone"));
            for (int k = 0; k < 7; k++) head(b, x0 + 62 + k * 20, g + 4, z0 + 104, k % 3 == 1);
        });
        steps.add(b -> {
            // the volcano crater and its reed lake
            int cx = x0 + 190, cz = z0 + 180;
            for (int dx = -42; dx <= 42; dx++) for (int dz = -42; dz <= 42; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 42) continue;
                int h = d < 16 ? 0 : (int) Math.round(18 * Math.sin((d - 16) / 26 * Math.PI));
                for (int y = 1; y <= h; y++) b.set(cx + dx, g + y, cz + dz, y == h ? mc("grass_block") : mc("stone"));
                if (d < 14) {
                    b.set(cx + dx, g, cz + dz, mc("water"));
                    if ((dx * 7 + dz * 3) % 11 == 0) b.set(cx + dx, g + 1, cz + dz, mc("sugar_cane"));
                }
            }
            // a way in through the crater wall on the south (from the spot)
            for (int dz = 14; dz <= 44; dz++) for (int dx = -3; dx <= 3; dx++) for (int y = 1; y <= 20; y++) b.set(cx + dx, g + y, cz + dz, CityBuilder.AIR);
            for (int dz = 14; dz <= 44; dz++) for (int dx = -3; dx <= 3; dx++) b.set(cx + dx, g, cz + dz, mc("coarse_dirt"));
        });
    }

    /** One of the giant heads: a long face, a heavy brow, a long nose, a red topknot sometimes; facing south. */
    static void head(BuildQueue.Builder b, int cx, int y0, int cz, boolean hat) {
        BlockState rock = mc("tuff"), dark = mc("polished_tuff"), red = mc("red_terracotta");
        Districts.box(b, cx - 3, y0, cz - 2, cx + 3, y0 + 8, cz + 2, rock);          // the body
        Districts.box(b, cx - 3, y0 + 9, cz - 3, cx + 3, y0 + 22, cz + 2, rock);     // the head
        Districts.box(b, cx - 4, y0 + 17, cz + 3, cx + 4, y0 + 18, cz + 3, dark);    // the brow
        Districts.box(b, cx - 1, y0 + 12, cz + 3, cx + 1, y0 + 16, cz + 4, rock);    // the nose
        b.set(cx - 2, y0 + 16, cz + 3, mc("black_concrete"));
        b.set(cx + 2, y0 + 16, cz + 3, mc("black_concrete"));
        Districts.box(b, cx - 2, y0 + 10, cz + 3, cx + 2, y0 + 10, cz + 3, dark);    // the mouth
        Districts.box(b, cx - 5, y0 + 12, cz - 1, cx - 4, y0 + 19, cz, dark);       // the ears
        Districts.box(b, cx + 4, y0 + 12, cz - 1, cx + 5, y0 + 19, cz, dark);
        if (hat) Shapes.cylinder(b, cx, y0 + 23, cz, 3, 3, red, false);
    }
}
