package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The museum: white steps up to a row of columns and a green dome. Inside, the great hall with a dinosaur skeleton,
 * the gem hall (glowing cases of diamonds, emeralds, amethyst and gold), the space hall (a rocket, the moon and the
 * planets hanging from the ceiling, a telescope), the art gallery (paintings all round), and the ancient treasures
 * (a golden sarcophagus and suits of armour). Walk her round: she has something to say at every one.
 *
 * <p>Layout from the corner (x east, z south): the steps on the south side, the halls inside x 4..59, z 4..39.
 */
public final class Museum {
    public static final int W = 64, D = 48;
    public static BlockPos lastOrigin;
    public static int lastGround, paintings;
    /** For tests: what she's said about. */
    public static final Set<String> TALKED = new HashSet<>();

    private Museum() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("grass_block"));
        steps.add(b -> shell(b, x0, z0, g));
        steps.add(b -> dome(b, x0 + 32, z0 + 22, g + 14));
        steps.add(b -> dinosaur(b, x0 + 22, z0 + 14, g + 1));
        steps.add(b -> gems(b, x0, z0, g));
        steps.add(b -> space(b, x0, z0, g));
        steps.add(b -> ancient(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            paintings = hangPaintings(level, x0, z0, g);
            armour(level, x0, z0, g);
            Districts.Kit kit = new Districts.Kit();
            kit.add(x0 + 50, g + 1, z0 + 30, Direction.NORTH, "telescope");
            for (int k = 0; k < 3; k++) kit.add(x0 + 9 + k * 4, g + 1, z0 + 7, Direction.SOUTH, "crystal_display");
            kit.add(x0 + 32, g + 1, z0 + 36, Direction.NORTH, "potted_plant");
            Districts.furnish(level, p, kit.spots, kit.ids);
            BlockPos spawn = new BlockPos(x0 + W / 2, g + 1, z0 + D - 2);
            Districts.save(level, "museum", spawn, 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** The building: a quartz hall with a colonnade and steps on the south side, skylights, the name on the frieze. */
    private static void shell(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + 3, bx = x0 + 60, az = z0 + 3, bz = z0 + 40, h = 13;
        BlockState wall = mc("smooth_quartz"), floor = mc("polished_diorite"), trim = mc("chiseled_quartz_block");
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) b.set(x, g, z, (x + z) % 2 == 0 ? floor : mc("smooth_quartz"));
        for (int y = g + 1; y <= g + h; y++) Districts.walls(b, ax, y, az, bx, y, bz, y == g + h || y == g + 1 ? trim : wall);
        // the roof with skylights
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) b.set(x, g + h + 1, z, (x - ax) % 8 == 4 && (z - az) % 8 == 4 ? mc("glass") : mc("smooth_quartz"));
        // inner walls splitting the halls (with wide openings)
        for (int y = g + 1; y <= g + h; y++) {
            for (int z = az; z <= bz; z++) {
                boolean door = z >= az + 16 && z <= az + 21 && y <= g + 6;
                if (!door) {
                    b.set(ax + 16, y, z, wall);
                    b.set(bx - 16, y, z, wall);
                }
            }
        }
        // ceiling lights
        for (int x = ax + 3; x < bx; x += 6) for (int z = az + 3; z < bz; z += 6) b.set(x, g + h, z, mc("sea_lantern"));
        // the colonnade and steps out front
        int mid = (ax + bx) / 2;
        Districts.box(b, ax, g + 1, bz + 1, bx, g + 1, bz + 2, mc("smooth_quartz")); // the porch
        for (int x = ax; x <= bx; x++) b.set(x, g + 1, bz + 3, mc("quartz_slab"));  // a half step up to it
        for (int x = ax + 2; x <= bx - 2; x += 5) if (Math.abs(x - mid) > 3) for (int y = g + 2; y <= g + h - 5; y++) b.set(x, y, bz + 1, mc("quartz_pillar"));
        Districts.box(b, ax, g + h - 4, bz + 1, bx, g + h + 1, bz + 2, trim);
        // a pediment over the columns
        for (int k = 0; k <= 10; k++) for (int x = ax + 18 + k; x <= bx - 18 - k; x++) b.set(x, g + h + 2 + k / 2, bz + 1, mc("smooth_quartz"));
        String name = "MUSEUM";
        int tw = Districts.textWidth(name, 1);
        Districts.text(b, name, mid - tw / 2, g + h, bz + 3, Direction.EAST, 1, mc("gold_block"));
        // the doors
        for (int x = mid - 2; x <= mid + 2; x++) for (int y = g + 1; y <= g + 5; y++) b.set(x, y, bz, CityBuilder.AIR);
        // a lawn with hedges and lamps either side of the steps
        for (int x : new int[]{x0 + 1, x0 + W - 2}) for (int z = z0 + 2; z < z0 + D - 1; z += 6) {
            b.set(x, g + 1, z, CityBuilder.leaves("oak_leaves"));
            b.set(x, g + 2, z, CityBuilder.leaves("oak_leaves"));
        }
    }

    private static void dome(BuildQueue.Builder b, int cx, int cz, int y0) {
        int r = 10;
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++)
                for (int y = 0; y <= r; y++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d <= r && d > r - 1.2) b.set(cx + x, y0 + y, cz + z, y > r - 3 ? mc("glass") : mc("oxidized_copper"));
                }
        b.set(cx, y0 + r + 1, cz, mc("gold_block"));
        b.set(cx, y0 + r + 2, cz, mc("lightning_rod"));
    }

    /** A big two-legged dinosaur skeleton in bone blocks, mid-stride, on a low stone plinth (side view, along x). */
    private static void dinosaur(BuildQueue.Builder b, int x, int z, int y) {
        Districts.box(b, x - 1, y, z - 2, x + 21, y, z + 3, mc("polished_andesite"));
        BlockState bone = mc("bone_block");
        String[] art = {
            "......................",
            "..................###.",
            ".................#####",
            "................##.#.#",
            "...............####...",
            "..............##......",
            "#.....######.##.......",
            ".###############......",
            "..#############.......",
            "....##########........",
            ".......#.##.#.........",
            ".......#...#..........",
            "......##...##.........",
            "......#.....#.........",
            ".....##.....##........"};
        int h = art.length;
        for (int row = 0; row < h; row++)
            for (int c = 0; c < art[row].length(); c++)
                if (art[row].charAt(c) == '#') {
                    b.set(x + c, y + h - row, z, bone);
                    if (row >= 6 && row <= 9) b.set(x + c, y + h - row, z + 1, bone); // a bit of depth on the ribs
                }
    }

    /** The gem hall (west): cases on pedestals, each a glowing block in glass. */
    private static void gems(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] gems = {"diamond_block", "emerald_block", "amethyst_block", "gold_block", "lapis_block", "redstone_block", "copper_block", "raw_gold_block"};
        for (int i = 0; i < gems.length; i++) {
            int x = x0 + 7 + (i % 2) * 6, z = z0 + 12 + (i / 2) * 6;
            b.set(x, g + 1, z, mc("polished_blackstone"));
            b.set(x, g + 2, z, mc(gems[i]));
            b.set(x, g + 3, z, mc("glass"));
            b.set(x, g + 4, z, mc("sea_lantern"));
        }
        // the crown jewel in the middle
        b.set(x0 + 10, g + 1, z0 + 36, mc("gold_block"));
        b.set(x0 + 10, g + 2, z0 + 36, mc("amethyst_cluster"));
    }

    /** The space hall (east): a rocket on its pad, the moon and planets up in the air. */
    private static void space(BuildQueue.Builder b, int x0, int z0, int g) {
        int rx = x0 + 52, rz = z0 + 12;
        for (int y = g + 1; y <= g + 11; y++) Districts.box(b, rx - 1, y, rz - 1, rx + 1, y, rz + 1, y % 4 == 0 ? mc("red_concrete") : mc("white_concrete"));
        b.set(rx, g + 12, rz, mc("white_concrete"));
        b.set(rx, g + 13, rz, mc("red_concrete"));
        b.set(rx, g + 8, rz + 2, mc("light_blue_stained_glass"));
        for (int[] f : new int[][]{{-2, 0}, {2, 0}, {0, -2}, {0, 2}}) for (int y = g + 1; y <= g + 3; y++) b.set(rx + f[0], y, rz + f[1], mc("red_concrete"));
        // the planets: a grey moon, a red planet, a ringed one
        sphere(b, x0 + 47, g + 9, z0 + 24, 2, mc("end_stone"));
        sphere(b, x0 + 55, g + 8, z0 + 28, 1, mc("red_terracotta"));
        sphere(b, x0 + 50, g + 10, z0 + 34, 2, mc("orange_terracotta"));
        for (int a = 0; a < 360; a += 15) {
            double t = Math.toRadians(a);
            b.set(x0 + 50 + (int) Math.round(Math.cos(t) * 4), g + 10, z0 + 34 + (int) Math.round(Math.sin(t) * 4), mc("yellow_stained_glass"));
        }
        // stars on the ceiling
        for (int x = x0 + 45; x <= x0 + 59; x += 3) for (int z = z0 + 5; z <= z0 + 39; z += 4) b.set(x, g + 13, z, mc("end_rod"));
    }

    private static void sphere(BuildQueue.Builder b, int cx, int cy, int cz, int r, BlockState st) {
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) if (x * x + y * y + z * z <= r * r + 1) b.set(cx + x, cy + y, cz + z, st);
    }

    /** The ancient treasures (centre back): a golden sarcophagus on a dais, urns. */
    private static void ancient(BuildQueue.Builder b, int x0, int z0, int g) {
        int cx = x0 + 32, cz = z0 + 32;
        Districts.box(b, cx - 3, g + 1, cz - 2, cx + 3, g + 1, cz + 2, mc("smooth_sandstone"));
        Districts.box(b, cx - 1, g + 2, cz - 2, cx + 1, g + 2, cz + 2, mc("gold_block"));
        b.set(cx, g + 3, cz - 2, mc("lapis_block"));
        for (int[] u : new int[][]{{-5, -2}, {5, -2}, {-5, 2}, {5, 2}}) {
            b.set(cx + u[0], g + 1, cz + u[1], mc("decorated_pot"));
        }
    }

    /** Paintings round the gallery (the middle hall's side walls). Returns how many went up. */
    private static int hangPaintings(ServerLevel level, int x0, int z0, int g) {
        int n = 0;
        for (int z = z0 + 6; z <= z0 + 36; z += 5) {
            for (int[] w : new int[][]{{x0 + 20, 0}, {x0 + 43, 1}}) {
                Direction face = w[1] == 0 ? Direction.EAST : Direction.WEST;
                BlockPos at = new BlockPos(w[0], g + 4, z);
                try {
                    var pt = net.minecraft.world.entity.decoration.painting.Painting.create(level, at, face);
                    if (pt.isPresent() && level.addFreshEntity(pt.get())) n++;
                } catch (Throwable ignored) {
                }
            }
        }
        return n;
    }

    /** Suits of armour on stands, either side of the sarcophagus. */
    private static void armour(ServerLevel level, int x0, int z0, int g) {
        int i = 0;
        for (int x : new int[]{x0 + 25, x0 + 39}) {
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, x + 0.5, g + 1, z0 + 30.5);
            stand.setYRot(180f);
            boolean gold = i++ == 0;
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(gold ? Items.GOLDEN_HELMET : Items.IRON_HELMET));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(gold ? Items.GOLDEN_CHESTPLATE : Items.IRON_CHESTPLATE));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(gold ? Items.GOLDEN_LEGGINGS : Items.IRON_LEGGINGS));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(gold ? Items.GOLDEN_BOOTS : Items.IRON_BOOTS));
            level.addFreshEntity(stand);
        }
    }

    // ---------------------------------------------------------------- walking her round

    record Exhibit(String id, int dx, int dz, String[] lines) {
    }

    static final Exhibit[] EXHIBITS = {
        new Exhibit("dino", 33, 15, new String[]{"It's SO big. Imagine it running at you!", "Rawr~ ...Sorry. I had to.", "Do you think it had feathers? I think it had feathers."}),
        new Exhibit("gems", 10, 20, new String[]{"Ooh, sparkly. Which one would you get me? ...The big one. Obviously.", "Diamonds are a girl's best friend~ After you.",
            "Look how the amethyst glows!"}),
        new Exhibit("space", 51, 20, new String[]{"Would you go to the moon with me?", "A real rocket! Okay, a model. Still!", "Find me our star through the telescope?"}),
        new Exhibit("art", 32, 10, new String[]{"This one looks like us. Kind of. If you squint.", "I could paint that. ...Probably.", "*tilts her head* I think it's about love."}),
        new Exhibit("ancient", 32, 30, new String[]{"A golden coffin. Very dramatic. I respect it.", "Do you think there's a curse? *holds your arm*", "Shiny armour~ My knight."})};

    private static final Map<UUID, Set<String>> SEEN = new HashMap<>();

    /** Her comments as you walk her round (once each per visit; a visit ends when you leave). */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7) return;
        BlockPos o = Districts.origin(server, "museum");
        if (o == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean inside = p.getX() >= o.getX() && p.getX() < o.getX() + W && p.getZ() >= o.getZ() && p.getZ() < o.getZ() + D && Math.abs(p.getY() - o.getY()) < 16;
            if (!inside) {
                SEEN.remove(p.getUUID());
                continue;
            }
            GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (g == null || g.distanceTo(p) > 10) continue;
            Set<String> seen = SEEN.computeIfAbsent(p.getUUID(), u -> new HashSet<>());
            for (Exhibit e : EXHIBITS) {
                if (seen.contains(e.id())) continue;
                double dx = g.getX() - (o.getX() + e.dx() + 0.5), dz = g.getZ() - (o.getZ() + e.dz() + 0.5);
                if (dx * dx + dz * dz > 7 * 7) continue;
                seen.add(e.id());
                TALKED.add(e.id());
                g.say(e.lines()[g.getRandom().nextInt(e.lines().length)]);
                break;
            }
        }
    }
}
