package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Vegas strip: a palm-lined boulevard with six casino resorts along the north side (each a real casino on the
 * ground floor, a glowing tower above with its name at the top), and along the south side the black pyramid with a
 * light beam from its tip (slot machines inside), the dancing fountains in front of the Bella Luna, the big observation
 * wheel, and the Little Love Chapel (with a wedding arch). A "Welcome to Las Vegas" sign at the west end.
 *
 * <p>Layout from the corner (x east, z south): resorts z 2..27, sidewalk 28..31, the boulevard 32..46, sidewalk 47..50,
 * the attractions 51..111.
 */
public final class Vegas {
    public static final int W = 210, D = 112;
    public static final String[] NAMES = {"LUCKY", "ROSE", "NEON", "AZURE", "JADE", "STARS"};
    /** For tests: the last strip's corner and ground. */
    public static BlockPos lastOrigin;
    public static int lastGround, jetsShown;

    private Vegas() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        CityBuilder.materials();
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 40, mc("smooth_sandstone"));
        steps.add(b -> boulevard(b, x0, z0, g));
        for (int i = 0; i < 6; i++) {
            int fi = i;
            steps.add(b -> resort(b, x0 + 4 + fi * 34, z0 + 2, g, fi));
        }
        steps.add(b -> pyramid(b, x0 + 4, z0 + 56, g));
        steps.add(b -> fountains(b, x0 + 54, z0 + 53, g));
        steps.add(b -> bellaLuna(b, x0 + 56, z0 + 86, g));
        steps.add(b -> wheel(b, x0 + 142, z0 + 82, g));
        steps.add(b -> chapel(b, x0 + 174, z0 + 58, g));
        steps.add(b -> welcome(b, x0 + 2, z0 + 52, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            // the casinos' games and bars, the pyramid's slots, the chapel's arch
            if (p != null && !p.isRemoved()) for (int i = 0; i < 6; i++) {
                try {
                    CityBuilder.furnishCasinoAt(level, p, new BlockPos(x0 + 4 + i * 34, g, z0 + 2));
                } catch (RuntimeException e) {
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[vegas] casino furnishing failed", e);
                }
            }
            Districts.Kit kit = new Districts.Kit();
            for (int k = 0; k < 4; k++) {
                kit.add(x0 + 16 + k * 3, g + 1, z0 + 68, Direction.SOUTH, "slot_machine");
                kit.add(x0 + 16 + k * 3, g + 1, z0 + 86, Direction.NORTH, "slot_machine");
            }
            kit.add(x0 + 25, g + 1, z0 + 77, Direction.NORTH, "roulette_table");
            kit.add(x0 + 181, g + 1, z0 + 77, Direction.NORTH, "wedding_arch");
            kit.add(x0 + 177, g + 1, z0 + 77, Direction.NORTH, "potted_plant");
            kit.add(x0 + 185, g + 1, z0 + 77, Direction.NORTH, "potted_plant");
            kit.add(x0 + 186, g + 1, z0 + 60, Direction.SOUTH, "piano");
            Districts.furnish(level, p, kit.spots, kit.ids);
            BlockPos spawn = new BlockPos(x0 + W / 2, g + 1, z0 + 30);
            Districts.save(level, "vegas", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    private static void boulevard(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + W; x++) {
            for (int z = z0 + 28; z <= z0 + 50; z++) {
                int lz = z - z0;
                BlockState st;
                if (lz <= 31 || lz >= 47) st = mc("smooth_stone");
                else if (lz == 39) st = mc("yellow_concrete");
                else if ((lz == 35 || lz == 43) && Math.floorMod(x - x0, 6) < 3) st = mc("white_concrete");
                else st = mc("black_concrete");
                b.set(x, g, z, st);
            }
            // curbs
            b.set(x, g, z0 + 31, mc("polished_andesite"));
            b.set(x, g, z0 + 47, mc("polished_andesite"));
        }
        // palms and tall lamps along both sidewalks
        for (int x = x0 + 6; x < x0 + W - 2; x += 11) {
            if (Math.floorMod(x - x0 - 4, 34) >= 9 && Math.floorMod(x - x0 - 4, 34) <= 17) continue; // not in front of the doors
            Districts.palm(b, x, g, z0 + 29, 7 + Math.floorMod(x, 3));
            Districts.palm(b, x + 5, g, z0 + 49, 7 + Math.floorMod(x + 1, 3));
        }
        for (int x = x0 + 12; x < x0 + W; x += 22) {
            for (int z : new int[]{z0 + 30, z0 + 48}) {
                for (int y = 1; y <= 6; y++) b.set(x, g + y, z, mc("polished_blackstone_wall"));
                b.set(x, g + 7, z, mc("pearlescent_froglight"));
            }
        }
    }

    /** A casino resort: the casino on the ground, a tower above in its colours, its name in lights near the top. */
    private static void resort(BuildQueue.Builder b, int lx, int lz, int g, int i) {
        BlockPos keep = CityBuilder.lastCasino;
        CityBuilder.casino(b, lx, lz, g);
        CityBuilder.lastCasino = keep;
        String[][] pal = {{"gold_block", "yellow_stained_glass", "ochre_froglight"}, {"pink_concrete", "pink_stained_glass", "pearlescent_froglight"},
            {"purple_concrete", "magenta_stained_glass", "pearlescent_froglight"}, {"blue_concrete", "light_blue_stained_glass", "sea_lantern"},
            {"green_concrete", "lime_stained_glass", "verdant_froglight"}, {"white_concrete", "light_gray_stained_glass", "sea_lantern"}};
        BlockState band = mc(pal[i][0]), glass = mc(pal[i][1]), lit = mc(pal[i][2]);
        int h = 40 + (i * 17) % 41;
        int ax = lx + 3, bx = lx + 22, az = lz + 3, bz = lz + 16;
        for (int y = g + 11; y <= g + 11 + h; y++) {
            boolean bandRow = (y - g) % 4 == 0;
            for (int x = ax; x <= bx; x++) {
                b.set(x, y, az, bandRow ? band : glass);
                b.set(x, y, bz, bandRow ? band : glass);
            }
            for (int z = az; z <= bz; z++) {
                b.set(ax, y, z, bandRow ? band : glass);
                b.set(bx, y, z, bandRow ? band : glass);
            }
            // corner piers
            for (int[] c : new int[][]{{ax, az}, {bx, az}, {ax, bz}, {bx, bz}}) b.set(c[0], y, c[1], band);
            if ((y - g) % 8 == 3) Districts.box(b, ax + 1, y, az + 1, bx - 1, y, bz - 1, mc("smooth_stone")); // floors
        }
        // a glowing crown and a roof
        int top = g + 12 + h;
        Districts.box(b, ax, top, az, bx, top, bz, band);
        for (int x = ax; x <= bx; x++) {
            b.set(x, top + 1, az, lit);
            b.set(x, top + 1, bz, lit);
        }
        for (int z = az; z <= bz; z++) {
            b.set(ax, top + 1, z, lit);
            b.set(bx, top + 1, z, lit);
        }
        for (int y = top + 1; y <= top + 8; y++) b.set((ax + bx) / 2, y, (az + bz) / 2, y == top + 8 ? lit : mc("iron_bars"));
        // the name, standing out from the south face near the top
        String name = NAMES[i];
        int tw = Districts.textWidth(name, 1);
        Districts.text(b, name, (ax + bx) / 2 - tw / 2, top - 3, bz + 1, Direction.EAST, 1, lit);
    }

    /** The black pyramid: stepped glass-black sides, a light beam from the tip, slot machines inside. */
    private static void pyramid(BuildQueue.Builder b, int px, int pz, int g) {
        int n = 43;
        for (int L = 0; L <= n / 2; L++) {
            int y = g + 1 + L;
            int a = px + L, c = px + n - 1 - L, za = pz + L, zc = pz + n - 1 - L;
            boolean beaconBase = n / 2 - L == 1;
            for (int x = a; x <= c; x++)
                for (int z = za; z <= zc; z++) {
                    boolean edge = x == a || x == c || z == za || z == zc;
                    if (beaconBase) b.set(x, y, z, mc("iron_block"));
                    else if (L == n / 2) b.set(x, y, z, mc("beacon"));
                    else if (edge) b.set(x, y, z, (x + z + L) % 7 == 0 ? mc("black_stained_glass") : mc("polished_blackstone"));
                }
        }
        // the floor inside: dark with lights
        for (int x = px + 1; x < px + n - 1; x++)
            for (int z = pz + 1; z < pz + n - 1; z++) b.set(x, g, z, (x - px) % 6 == 3 && (z - pz) % 6 == 3 ? mc("sea_lantern") : mc("polished_blackstone_bricks"));
        // a tall doorway facing the strip, gold trimmed
        int mx = px + n / 2;
        for (int x = mx - 2; x <= mx + 2; x++) for (int y = g + 1; y <= g + 5; y++) for (int z = pz; z <= pz + 6; z++) b.set(x, y, z, CityBuilder.AIR);
        for (int y = g + 1; y <= g + 6; y++) {
            b.set(mx - 3, y, pz + 3, mc("gold_block"));
            b.set(mx + 3, y, pz + 3, mc("gold_block"));
        }
        for (int x = mx - 3; x <= mx + 3; x++) b.set(x, g + 6, pz + 3, mc("gold_block"));
        // lights on the inner walls
        for (int L = 2; L < n / 2 - 2; L += 4) b.set(px + L + 1, g + 1 + L, pz + n / 2, mc("ochre_froglight"));
    }

    /** The dancing fountains: a long pool with a stone rim (the jets are particles, see {@link #tick}). */
    private static void fountains(BuildQueue.Builder b, int fx, int fz, int g) {
        int w = 54, d = 30;
        for (int x = fx; x < fx + w; x++)
            for (int z = fz; z < fz + d; z++) {
                boolean rim = x == fx || x == fx + w - 1 || z == fz || z == fz + d - 1;
                if (rim) {
                    b.set(x, g, z, mc("smooth_quartz"));
                    b.set(x, g + 1, z, mc("smooth_quartz_slab"));
                } else {
                    b.set(x, g, z, mc("water"));
                    b.set(x, g - 1, z, mc("water"));
                    b.set(x, g - 2, z, mc("light_blue_concrete"));
                }
            }
        // underwater lights where the jets are
        for (int[] j : jets(fx - 54 + 54, fz)) b.set(j[0], g - 2, j[1], mc("sea_lantern"));
    }

    /** Where the jets are, in the pool at (fx, fz). */
    static List<int[]> jets(int fx, int fz) {
        List<int[]> out = new ArrayList<>();
        for (int row = 0; row < 3; row++) for (int x = fx + 4; x <= fx + 49; x += 5) out.add(new int[]{x, fz + 7 + row * 8});
        return out;
    }

    /** The grand resort behind the fountains. */
    private static void bellaLuna(BuildQueue.Builder b, int bx, int bz, int g) {
        int w = 50, d = 22, h = 46;
        for (int y = g + 1; y <= g + h; y++) {
            BlockState wall = (y - g) % 5 == 0 ? mc("smooth_sandstone") : mc("light_blue_stained_glass");
            Districts.walls(b, bx, y, bz, bx + w - 1, y, bz + d - 1, wall);
            for (int[] c : new int[][]{{bx, bz}, {bx + w - 1, bz}, {bx, bz + d - 1}, {bx + w - 1, bz + d - 1}}) b.set(c[0], y, c[1], mc("smooth_sandstone"));
        }
        Districts.box(b, bx, g + h + 1, bz, bx + w - 1, g + h + 1, bz + d - 1, mc("smooth_sandstone"));
        for (int x = bx; x < bx + w; x += 3) b.set(x, g + h + 2, bz, mc("sea_lantern"));
        // a lobby door on the fountain side
        for (int x = bx + w / 2 - 2; x <= bx + w / 2 + 1; x++) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, bz, CityBuilder.AIR);
        Districts.sign(b, "BELLA LUNA", bx + w / 2, g + h - 2, bz - 1, Direction.NORTH, 1, mc("ochre_froglight"));
    }

    /** The big observation wheel (facing the strip), on an A-frame, with cabins round the rim. */
    private static void wheel(BuildQueue.Builder b, int cx, int cz, int g) {
        int r = 22, cy = g + 27;
        BlockState rim = mc("white_concrete"), spoke = mc("iron_bars"), leg = mc("white_concrete");
        for (int a = 0; a < 360; a += 2) {
            double t = Math.toRadians(a);
            b.set(cx + (int) Math.round(Math.cos(t) * r), cy + (int) Math.round(Math.sin(t) * r), cz, rim);
            b.set(cx + (int) Math.round(Math.cos(t) * (r - 1)), cy + (int) Math.round(Math.sin(t) * (r - 1)), cz, (a / 2) % 4 == 0 ? mc("pearlescent_froglight") : rim);
        }
        for (int a = 0; a < 360; a += 30) {
            double t = Math.toRadians(a);
            for (int k = 1; k < r - 1; k++) b.set(cx + (int) Math.round(Math.cos(t) * k), cy + (int) Math.round(Math.sin(t) * k), cz, spoke);
            // a cabin hanging under each spoke's end
            int ex = cx + (int) Math.round(Math.cos(t) * r), ey = cy + (int) Math.round(Math.sin(t) * r);
            Districts.box(b, ex - 1, ey - 3, cz - 1, ex + 1, ey - 2, cz + 1, a % 60 == 0 ? mc("pink_concrete") : mc("light_blue_concrete"));
            b.set(ex, ey - 1, cz, mc("iron_chain"));
        }
        Districts.box(b, cx - 1, cy - 1, cz - 1, cx + 1, cy + 1, cz + 1, mc("iron_block"));
        // the A-frame legs, front and back
        for (int side : new int[]{-3, 3}) {
            for (int k = 0; k <= cy - g; k++) {
                int off = (int) Math.round((cy - g - k) * 0.45);
                b.set(cx - off, g + k, cz + side, leg);
                b.set(cx + off, g + k, cz + side, leg);
            }
        }
        // a boarding platform
        Districts.box(b, cx - 4, g + 1, cz - 2, cx + 4, g + 1, cz + 2, mc("polished_andesite"));
    }

    /** The Little Love Chapel: white, a pink roof and steeple, pews, a pink aisle to the arch. */
    private static void chapel(BuildQueue.Builder b, int cx, int cz, int g) {
        int w = 15, d = 22;
        for (int y = g + 1; y <= g + 6; y++) Districts.walls(b, cx, y, cz, cx + w - 1, y, cz + d - 1, mc("white_concrete"));
        // windows
        for (int z = cz + 3; z < cz + d - 2; z += 4) for (int y = g + 3; y <= g + 5; y++) {
            b.set(cx, y, z, mc("pink_stained_glass"));
            b.set(cx + w - 1, y, z, mc("pink_stained_glass"));
        }
        // a pointed roof
        for (int k = 0; k <= w / 2; k++) {
            for (int z = cz - 1; z <= cz + d; z++) {
                b.set(cx + k, g + 7 + k, z, mc("pink_terracotta"));
                b.set(cx + w - 1 - k, g + 7 + k, z, mc("pink_terracotta"));
            }
            // fill the gable ends
            for (int x = cx + k + 1; x < cx + w - 1 - k; x++) {
                b.set(x, g + 7 + k, cz, mc("white_concrete"));
                b.set(x, g + 7 + k, cz + d - 1, mc("white_concrete"));
            }
        }
        // the steeple over the door, with a bell and a heart on top
        int sx = cx + w / 2;
        for (int y = g + 7; y <= g + 18; y++) Districts.box(b, sx - 1, y, cz - 1, sx + 1, y, cz + 1, y >= g + 15 ? mc("pink_terracotta") : mc("white_concrete"));
        for (int y = g + 12; y <= g + 13; y++) {
            b.set(sx, y, cz - 1, CityBuilder.AIR);
            b.set(sx, y, cz + 1, CityBuilder.AIR);
        }
        b.set(sx, g + 13, cz, mc("bell"));
        b.set(sx, g + 19, cz, mc("pink_concrete"));
        b.set(sx, g + 20, cz, mc("pink_concrete"));
        // the floor, pews, aisle and the door
        for (int x = cx + 1; x < cx + w - 1; x++) for (int z = cz + 1; z < cz + d - 1; z++) b.set(x, g, z, mc("birch_planks"));
        for (int z = cz; z < cz + d - 2; z++) b.set(sx, g, z, mc("pink_wool"));
        for (int z = cz + 4; z <= cz + 15; z += 2) {
            for (int x = cx + 2; x < sx - 1; x++) b.set(x, g + 1, z, CityBuilder.facing(mc("birch_stairs"), Direction.NORTH));
            for (int x = sx + 2; x < cx + w - 2; x++) b.set(x, g + 1, z, CityBuilder.facing(mc("birch_stairs"), Direction.NORTH));
        }
        for (int y = g + 1; y <= g + 3; y++) b.set(sx, y, cz, CityBuilder.AIR);
        for (int y = g + 1; y <= g + 3; y++) {
            b.set(sx - 1, y, cz, mc("white_concrete"));
            b.set(sx + 1, y, cz, mc("white_concrete"));
        }
        // lights inside
        for (int z = cz + 3; z < cz + d - 1; z += 5) b.set(sx, g + 6, z, mc("pearlescent_froglight"));
        // the sign out front
        String t = "LOVE CHAPEL";
        int tw = Districts.textWidth(t, 1);
        for (int x = sx - tw / 2 - 2; x <= sx + tw / 2 + 2; x++) for (int y = g + 1; y <= g + 7; y++) b.set(x, y, cz - 6, y <= g + 1 ? mc("white_concrete") : mc("pink_concrete"));
        Districts.sign(b, t, sx, g + 7, cz - 7, Direction.NORTH, 1, mc("pearlescent_froglight"));
    }

    /** The famous welcome sign at the west end: a white board with a red border and bulbs, on a post. */
    private static void welcome(BuildQueue.Builder b, int wx, int wz, int g) {
        int w = 43, bottom = g + 6, top = g + 20;
        for (int x = wx; x < wx + w; x++)
            for (int y = bottom; y <= top; y++) {
                boolean border = x == wx || x == wx + w - 1 || y == bottom || y == top;
                b.set(x, y, wz, border ? ((x + y) % 2 == 0 ? mc("ochre_froglight") : mc("red_concrete")) : mc("white_concrete"));
            }
        for (int y = g + 1; y < bottom; y++) {
            b.set(wx + 10, y, wz, mc("white_concrete"));
            b.set(wx + w - 11, y, wz, mc("white_concrete"));
        }
        Districts.sign(b, "WELCOME TO", wx + w / 2, top - 2, wz - 1, Direction.NORTH, 1, mc("red_concrete"));
        Districts.sign(b, "LAS VEGAS", wx + w / 2, top - 8, wz - 1, Direction.NORTH, 1, mc("blue_concrete"));
        b.set(wx + w / 2, top + 1, wz, mc("red_concrete"));
        b.set(wx + w / 2, top + 2, wz, mc("ochre_froglight"));
    }

    // ---------------------------------------------------------------- the fountain show

    private static List<int[]> jetsCache;
    private static BlockPos cacheFor;

    /** While someone's near: the jets dance (columns of spray rising and falling in waves), with a splash now and then. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 4 != 0) return;
        BlockPos o = Districts.origin(server, "vegas");
        if (o == null) return;
        ServerLevel level = server.overworld();
        double cx = o.getX() + 81, cz = o.getZ() + 68;
        boolean near = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level && p.distanceToSqr(cx, o.getY(), cz) < 110 * 110) near = true;
        if (!near) return;
        if (!o.equals(cacheFor)) {
            cacheFor = o;
            jetsCache = jets(o.getX() + 54, o.getZ() + 53);
        }
        long t = server.getTickCount();
        int show = (int) (t / 400 % 3); // three routines
        for (int i = 0; i < jetsCache.size(); i++) {
            int[] j = jetsCache.get(i);
            int col = i % 10, row = i / 10;
            double wave = switch (show) {
                case 0 -> Math.sin(t * 0.08 + col * 0.6);                 // a ripple down the line
                case 1 -> Math.sin(t * 0.1 + row * 2.1) * Math.cos(col * 0.4); // rows taking turns
                default -> (t / 10 + col) % 4 == 0 ? 1 : -0.2;              // a chase
            };
            if (wave <= 0) continue;
            int h = (int) (wave * 14) + 2;
            for (int k = 0; k < h; k += 3) // (a few bursts up the column: plenty to see, light on the network)
                level.sendParticles(ParticleTypes.SPLASH, j[0] + 0.5, o.getY() + 1 + k * 0.5, j[1] + 0.5, 5, 0.08, 0.35, 0.08, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, j[0] + 0.5, o.getY() + 1 + h * 0.5, j[1] + 0.5, 1, 0.2, 0.1, 0.2, 0.01);
            jetsShown++;
        }
        if (t % 80 == 0) level.playSound(null, cx, o.getY() + 1, cz, SoundEvents.WATER_AMBIENT, SoundSource.AMBIENT, 1.2f, 1.2f);
    }
}
