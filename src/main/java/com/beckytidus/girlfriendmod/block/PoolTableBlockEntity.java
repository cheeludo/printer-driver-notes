package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The whole pool table's game lives on its origin: 16 balls (0 = cue, 8 = the eight ball, 1-7 solids, 9-15 stripes),
 * simple physics on the server, and 8-ball turns between you and her. Positions are in table space: x across
 * (-HALF_W..HALF_W), z along the length (-HALF_L..HALF_L), centre of the felt at (0, 0).
 */
public class PoolTableBlockEntity extends BlockEntity {
    /** Client only: positions before the last update and when it came, for smooth drawing. */
    public final float[] prevX = new float[16], prevZ = new float[16];
    public long updatedAt;

    public static final float R = 0.055f, HALF_W = 1.23f, HALF_L = 2.73f, TOP = 0.86f;
    public static final float[][] POCKETS = {{-1.25f, -2.75f}, {1.25f, -2.75f}, {-1.28f, 0}, {1.28f, 0}, {-1.25f, 2.75f}, {1.25f, 2.75f}};
    private static final float POCKET_R = 0.16f, FRICTION = 0.986f, STOP = 0.0015f;

    public final float[] x = new float[16], z = new float[16], vx = new float[16], vz = new float[16];
    public final boolean[] in = new boolean[16];
    /** 0 no game, 1 waiting for a shot, 2 balls rolling, 3 game over. */
    public int state;
    /** 0 = your turn, 1 = hers. */
    public int turn;
    /** Your group: 0 not decided, 1 solids, 2 stripes. Hers is the other one. */
    public int yourGroup;
    public UUID you, her;
    private final List<Integer> pottedThisShot = new ArrayList<>();
    private int firstHit = -1, herWait, idleTicks;
    private boolean dirty;

    public PoolTableBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.POOL_TABLE_BLOCK_ENTITY, pos, state);
        rack();
        this.state = 0;
    }

    // ================================================================ table space <-> world

    public Direction facing() {
        BlockState bs = getBlockState();
        return bs.hasProperty(PoolTableBlock.FACING) ? bs.getValue(PoolTableBlock.FACING) : Direction.NORTH;
    }

    /** Centre of the felt in world space. */
    public Vec3 centre() {
        Direction f = facing();
        return new Vec3(worldPosition.getX() + 0.5 + f.getStepX() * 2.5, worldPosition.getY() + TOP, worldPosition.getZ() + 0.5 + f.getStepZ() * 2.5);
    }

    private double angle() {
        return Math.toRadians(-facing().toYRot() + 180);
    }

    /** Same rotation the renderer uses (JOML rotationY). */
    public Vec3 toWorld(double lx, double lz) {
        double a = angle(), c = Math.cos(a), s = Math.sin(a);
        Vec3 o = centre();
        return new Vec3(o.x + lx * c + lz * s, o.y, o.z - lx * s + lz * c);
    }

    public double[] toLocalDir(double wx, double wz) {
        double a = angle(), c = Math.cos(a), s = Math.sin(a);
        return new double[]{wx * c - wz * s, wx * s + wz * c};
    }

    public double[] toWorldDir(double lx, double lz) {
        double a = angle(), c = Math.cos(a), s = Math.sin(a);
        return new double[]{lx * c + lz * s, -lx * s + lz * c};
    }

    // ================================================================ game

    public void rack() {
        java.util.Arrays.fill(in, false);
        java.util.Arrays.fill(vx, 0);
        java.util.Arrays.fill(vz, 0);
        x[0] = 0;
        z[0] = -1.5f;
        // the triangle: 8 in the middle, a solid and a stripe in the back corners
        int[] order = {1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 13, 6, 14, 7, 15};
        float gap = 2 * R + 0.003f;
        int n = 0;
        for (int row = 0; row < 5; row++) {
            for (int i = 0; i <= row; i++) {
                int b = order[n++];
                x[b] = (i - row / 2f) * gap;
                z[b] = 1.5f + row * gap * 0.866f;
            }
        }
        yourGroup = 0;
        pottedThisShot.clear();
    }

    /** Right-click on the table: start a new game with her (you break), or tell you whose turn it is. */
    public void use(ServerPlayer player) {
        if (state == 0 || state == 3 || you == null || !player.getUUID().equals(you)) {
            GirlFriendEntity gf = nearestGf(player);
            rack();
            you = player.getUUID();
            her = gf == null ? null : gf.getUUID();
            turn = 0;
            state = 1;
            sync();
            boolean hasCue = false;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(ItemRegistry.POOL_CUE)) hasCue = true;
            if (!hasCue) player.getInventory().add(new net.minecraft.world.item.ItemStack(ItemRegistry.POOL_CUE));
            level.playSound(null, worldPosition, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.8f, 1.6f);
            tell(player, "🎱 Racked! You break. Hold right-click with the cue to aim, let go to shoot.");
            if (gf != null) gf.say(gf.pick("Ooh, pool! *grabs a cue* Loser gives the winner a back rub~", "*leans on the table* Break, handsome. Let's see what you've got~",
                "You break~ and if I win, you owe me a kiss. Deal?"));
            return;
        }
        tell(player, state == 2 ? "🎱 Wait for the balls to stop~" : turn == 0 ? "🎱 Your turn " + groupName(yourGroup) + " — hold right-click with the cue" : "🎱 Her turn~");
    }

    private static String groupName(int g) {
        return g == 1 ? "(solids)" : g == 2 ? "(stripes)" : "";
    }

    /** You shot with the cue: power 0..1, aimed along your look direction. */
    public boolean shootFromPlayer(ServerPlayer player, float power) {
        if (state != 1 || turn != 0 || you == null || !player.getUUID().equals(you)) return false;
        Vec3 look = player.getLookAngle();
        double[] d = toLocalDir(look.x, look.z);
        shoot((float) d[0], (float) d[1], power);
        return true;
    }

    /**
     * Test hook: the cue ball hits ball 1 at a cut angle (degrees off straight) and the angle in degrees between where
     * ball 1 really goes and where the guide line says it goes. Puts the table back to a fresh rack afterwards.
     */
    public float testAimError(ServerLevel level, float cutDeg, float power) {
        java.util.Arrays.fill(in, true);
        java.util.Arrays.fill(vx, 0);
        java.util.Arrays.fill(vz, 0);
        in[0] = false;
        in[1] = false;
        x[0] = 0;
        z[0] = -1.4f;
        x[1] = 0;
        z[1] = 0.2f;
        double c = Math.toRadians(cutDeg);
        float nx = (float) Math.sin(c), nz = (float) Math.cos(c);
        float gx = x[1] - nx * 2 * R, gz = z[1] - nz * 2 * R; // the "ghost ball": where the cue ball touches it
        shoot(gx - x[0], gz - z[0], power);
        float err = 180;
        for (int t = 0; t < 200 && state == 2; t++) {
            tick(level);
            if (vx[1] != 0 || vz[1] != 0) {
                double a = Math.atan2(vx[1], vz[1]) - Math.atan2(nx, nz);
                err = (float) Math.abs(Math.toDegrees(Math.atan2(Math.sin(a), Math.cos(a))));
                break;
            }
        }
        rack();
        state = 1;
        turn = 0;
        sync();
        return err;
    }

    /** Test hook: the break, straight down the table at full power. */
    public void testBreak() {
        shoot(0.004f, 1, 1);
    }

    public int pocketed() {
        int n = 0;
        for (boolean b : in) if (b) n++;
        return n;
    }

    private void shoot(float dx, float dz, float power) {
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-4) return;
        float speed = 0.05f + 0.42f * Math.max(0, Math.min(1, power));
        vx[0] = dx / len * speed;
        vz[0] = dz / len * speed;
        state = 2;
        firstHit = -1;
        pottedThisShot.clear();
        idleTicks = 0;
        level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6f + power * 0.4f, 1.5f);
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState st, PoolTableBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl);
    }

    private void tick(ServerLevel level) {
        if (state == 2) {
            boolean moving = false;
            // small enough steps that a fast ball can't slip past a thin cut (each hit is also wound back to the
            // moment the balls touched, see step)
            float fastest = 0;
            for (int i = 0; i < 16; i++) if (!in[i]) fastest = Math.max(fastest, (float) Math.sqrt(vx[i] * vx[i] + vz[i] * vz[i]));
            int steps = Math.max(6, Math.min(80, (int) Math.ceil(fastest / (R * 0.5f))));
            for (int step = 0; step < steps; step++) moving |= step(level, 1f / steps);
            for (int i = 0; i < 16; i++) {
                vx[i] *= FRICTION;
                vz[i] *= FRICTION;
                if (vx[i] * vx[i] + vz[i] * vz[i] < STOP * STOP) {
                    vx[i] = 0;
                    vz[i] = 0;
                }
            }
            sync();
            if (!moving && ++idleTicks > 2) shotOver(level);
            return;
        }
        if (state == 1 && turn == 1 && ++herWait > 50) {
            herWait = 0;
            herShot(level);
        }
        if (dirty) {
            dirty = false;
            sync();
        }
    }

    /** One physics substep. Returns whether anything is still moving. */
    private boolean step(ServerLevel level, float dt) {
        boolean moving = false;
        for (int i = 0; i < 16; i++) {
            if (in[i] || (vx[i] == 0 && vz[i] == 0)) continue;
            moving = true;
            x[i] += vx[i] * dt;
            z[i] += vz[i] * dt;
            for (float[] p : POCKETS) {
                float ddx = x[i] - p[0], ddz = z[i] - p[1];
                if (ddx * ddx + ddz * ddz < POCKET_R * POCKET_R * 1.25f) {
                    in[i] = true;
                    vx[i] = 0;
                    vz[i] = 0;
                    pottedThisShot.add(i);
                    level.playSound(null, worldPosition, SoundEvents.STONE_FALL, SoundSource.BLOCKS, 0.8f, 1.2f);
                    break;
                }
            }
            if (in[i]) continue;
            float lim = HALF_W - R, limz = HALF_L - R;
            if (x[i] < -lim || x[i] > lim) {
                x[i] = Math.max(-lim, Math.min(lim, x[i]));
                vx[i] = -vx[i] * 0.8f;
                cushion(level, i);
            }
            if (z[i] < -limz || z[i] > limz) {
                z[i] = Math.max(-limz, Math.min(limz, z[i]));
                vz[i] = -vz[i] * 0.8f;
                cushion(level, i);
            }
        }
        // ball-ball collisions (equal mass, nearly elastic)
        for (int i = 0; i < 16; i++) {
            if (in[i]) continue;
            for (int j = i + 1; j < 16; j++) {
                if (in[j]) continue;
                float dx = x[j] - x[i], dz = z[j] - z[i], d2 = dx * dx + dz * dz;
                if (d2 >= 4 * R * R || d2 < 1e-9f) continue;
                // wind both balls back to the moment they touched, so the hit uses the real contact point
                // (the guide line assumes that; resolving it from the sunk-in positions bent shots by up to 13 degrees)
                float rvx = vx[j] - vx[i], rvz = vz[j] - vz[i];
                float qa = rvx * rvx + rvz * rvz, qb = 2 * (dx * rvx + dz * rvz), qc = d2 - 4 * R * R;
                float back = 0;
                if (qa > 1e-12f) {
                    float disc = qb * qb - 4 * qa * qc;
                    if (disc >= 0) back = Math.max(-dt, Math.min(0, (-qb - (float) Math.sqrt(disc)) / (2 * qa)));
                }
                x[i] += vx[i] * back;
                z[i] += vz[i] * back;
                x[j] += vx[j] * back;
                z[j] += vz[j] * back;
                dx = x[j] - x[i];
                dz = z[j] - z[i];
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < 1e-6f) continue;
                float nx = dx / d, nz = dz / d;
                float rel = (vx[i] - vx[j]) * nx + (vz[i] - vz[j]) * nz;
                if (rel > 0) {
                    float imp = rel * 0.97f;
                    vx[i] -= imp * nx;
                    vz[i] -= imp * nz;
                    vx[j] += imp * nx;
                    vz[j] += imp * nz;
                }
                // and forward again with the new speeds for the rest of the step
                x[i] -= vx[i] * back;
                z[i] -= vz[i] * back;
                x[j] -= vx[j] * back;
                z[j] -= vz[j] * back;
                dx = x[j] - x[i];
                dz = z[j] - z[i];
                d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < 2 * R && d > 1e-6f) {
                    float overlap = 2 * R - d;
                    x[i] -= dx / d * overlap / 2;
                    z[i] -= dz / d * overlap / 2;
                    x[j] += dx / d * overlap / 2;
                    z[j] += dz / d * overlap / 2;
                }
                if (rel <= 0) continue;
                if (firstHit < 0 && (i == 0 || j == 0)) firstHit = i == 0 ? j : i;
                if (rel > 0.01f) level.playSound(null, worldPosition, SoundEvents.STONE_HIT, SoundSource.BLOCKS, Math.min(1f, rel * 6), 1.9f);
                moving = true;
            }
        }
        return moving;
    }

    private void cushion(ServerLevel level, int i) {
        float sp = (float) Math.sqrt(vx[i] * vx[i] + vz[i] * vz[i]);
        if (sp > 0.02f) level.playSound(null, worldPosition, SoundEvents.WOOL_HIT, SoundSource.BLOCKS, Math.min(0.8f, sp * 4), 1.2f);
    }

    private static int group(int ball) {
        return ball == 0 || ball == 8 ? 0 : ball < 8 ? 1 : 2;
    }

    private int groupOf(int who) {
        if (yourGroup == 0) return 0;
        return who == 0 ? yourGroup : 3 - yourGroup;
    }

    private boolean cleared(int g) {
        if (g == 0) return false;
        for (int b = 1; b < 16; b++) if (b != 8 && group(b) == g && !in[b]) return false;
        return true;
    }

    private void shotOver(ServerLevel level) {
        int shooter = turn;
        boolean scratch = in[0];
        boolean eight = pottedThisShot.contains(8);
        int mine = groupOf(shooter);
        // first legal pot decides the groups
        if (yourGroup == 0 && !scratch) {
            for (int b : pottedThisShot) {
                if (group(b) == 0) continue;
                yourGroup = shooter == 0 ? group(b) : 3 - group(b);
                mine = groupOf(shooter);
                break;
            }
        }
        if (eight) {
            boolean won = !scratch && mine != 0 && clearedBefore(mine);
            end(level, won ? shooter : 1 - shooter, won ? "sank the 8 ball" : "sank the 8 ball too early");
            return;
        }
        boolean potOwn = false;
        for (int b : pottedThisShot) if (group(b) != 0 && (mine == 0 || group(b) == mine)) potOwn = true;
        if (scratch) {
            in[0] = false;
            x[0] = 0;
            z[0] = -1.5f;
            for (int t = 0; t < 20 && touchingAny(0); t++) x[0] += 2.2f * R;
        }
        state = 1;
        herWait = 0;
        if (scratch || !potOwn) turn = 1 - shooter;
        ServerPlayer p = player(level);
        GirlFriendEntity gf = gf(level);
        if (p != null) {
            String g = groupName(groupOf(0));
            tell(p, scratch ? "🎱 Scratch! " + (turn == 0 ? "Your turn " + g : "Her turn~") : turn == 0 ? "🎱 Your turn " + g : "🎱 Her turn~");
        }
        if (gf != null) react(gf, shooter, scratch, potOwn);
        sync();
    }

    /** The 8 went in this shot: did the shooter already have all of theirs down (allowing for ones that went in on the same shot)? */
    private boolean clearedBefore(int g) {
        return cleared(g);
    }

    private boolean touchingAny(int i) {
        for (int j = 0; j < 16; j++) {
            if (j == i || in[j]) continue;
            float dx = x[j] - x[i], dz = z[j] - z[i];
            if (dx * dx + dz * dz < 4 * R * R) return true;
        }
        return false;
    }

    private void end(ServerLevel level, int winner, String how) {
        state = 3;
        sync();
        ServerPlayer p = player(level);
        GirlFriendEntity gf = gf(level);
        if (p != null) tell(p, winner == 0 ? "🎱 You win! (" + (turn == 0 ? "you " : "she ") + how + ")" : "🎱 She wins! (" + (turn == 0 ? "you " : "she ") + how + ")");
        if (gf == null) return;
        if (winner == 0) {
            gf.say(gf.pick("*pouts* No fair~ ...okay okay, you won. Your back rub is waiting, champ ♥", "You beat me?! Ugh. You're hot when you win, it's annoying~"));
            gf.addRelationship(2);
        } else {
            gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.CHEER, 40);
            gf.say(gf.pick("I WON!! *does a little victory dance* Pay up~ kiss, now ♥", "Hehe~ beaten by your girlfriend. Rematch? Right-click the table~"));
        }
        if (p != null) gf.life().sweet().check(p, "pool");
        gf.life().diary(winner == 0 ? "We played pool. He won... I'll get him next time." : "We played pool and I WON. He owes me a kiss~");
    }

    private void react(GirlFriendEntity gf, int shooter, boolean scratch, boolean potOwn) {
        if (gf.getRandom().nextInt(3) != 0 && !scratch) return;
        if (shooter == 0) gf.say(scratch ? gf.pick("Oopsie~ scratch! *giggles*", "Aww, the cue ball fell in. My turn~")
            : potOwn ? gf.pick("Nice shot, babe~", "*whistles* Show off~") : gf.pick("Ooh, so close!", "*smirks* My turn~"));
        else gf.say(scratch ? gf.pick("Nooo, scratch! Don't laugh!", "*covers her face* That didn't happen.")
            : potOwn ? gf.pick("YES! *bounces* Did you see that?!", "Hehe~ I'm good at this, huh?") : gf.pick("Hmph. The table's crooked.", "Your turn, handsome~"));
    }

    // ================================================================ her shot

    private void herShot(ServerLevel level) {
        GirlFriendEntity gf = gf(level);
        int mine = groupOf(1);
        boolean onEight = mine != 0 && cleared(mine);
        // try every target ball x pocket, take the one that needs the least cut
        float bestScore = Float.MAX_VALUE, aimX = 0, aimZ = 1, dist = 2;
        for (int b = 1; b < 16; b++) {
            if (in[b]) continue;
            boolean legal = onEight ? b == 8 : b != 8 && (mine == 0 || group(b) == mine);
            if (!legal) continue;
            for (float[] p : POCKETS) {
                float px = p[0] - x[b], pz = p[1] - z[b];
                float pl = (float) Math.sqrt(px * px + pz * pz);
                if (pl < 1e-3) continue;
                float gx = x[b] - px / pl * 2 * R, gz = z[b] - pz / pl * 2 * R; // ghost ball
                float cx = gx - x[0], cz = gz - z[0];
                float cl = (float) Math.sqrt(cx * cx + cz * cz);
                if (cl < 1e-3) continue;
                float cos = (cx * px + cz * pz) / (cl * pl);
                if (cos < 0.25f) continue; // too thin a cut
                float score = (1 - cos) * 4 + cl * 0.25f + pl * 0.25f;
                if (score < bestScore) {
                    bestScore = score;
                    aimX = cx;
                    aimZ = cz;
                    dist = cl + pl;
                }
            }
        }
        if (bestScore == Float.MAX_VALUE) { // nothing makeable: just hit toward a legal ball
            for (int b = 1; b < 16; b++) if (!in[b] && (onEight ? b == 8 : b != 8)) {
                aimX = x[b] - x[0];
                aimZ = z[b] - z[0];
                break;
            }
        }
        // she's good, not perfect
        double err = Math.toRadians((gf != null ? gf.getRandom().nextGaussian() : 0) * 2.2);
        double c = Math.cos(err), s = Math.sin(err);
        float ax = (float) (aimX * c - aimZ * s), az = (float) (aimX * s + aimZ * c);
        float power = Math.min(1f, 0.25f + dist * 0.14f);
        if (gf != null) {
            float l = (float) Math.sqrt(ax * ax + az * az);
            // step back from the cue ball along the cue until she's standing just off the table
            float sx = x[0], sz = z[0];
            for (int t = 0; t < 80 && Math.abs(sx) < 1.45f + 0.35f && Math.abs(sz) < 2.95f + 0.35f; t++) {
                sx -= ax / l * 0.05f;
                sz -= az / l * 0.05f;
            }
            Vec3 stand = toWorld(sx, sz);
            Vec3 ball = toWorld(x[0], z[0]);
            gf.getNavigation().stop();
            gf.teleportTo(stand.x, worldPosition.getY(), stand.z);
            gf.getLookControl().setLookAt(ball.x, ball.y, ball.z);
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            if (gf.getRandom().nextInt(4) == 0) gf.say(gf.pick("*bends over the table* Don't distract me~", "*lines it up, tongue out* ...", "Watch and learn, baby~"));
        }
        shoot(ax, az, power);
    }

    // ================================================================ helpers

    private GirlFriendEntity nearestGf(Player player) {
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(16))) {
            if (!g.isOwnedBy(player)) continue;
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        return best;
    }

    private GirlFriendEntity gf(ServerLevel level) {
        if (her == null) return null;
        Entity e = level.getEntity(her);
        return e instanceof GirlFriendEntity g && g.isAlive() && g.distanceToSqr(centre()) < 20 * 20 ? g : null;
    }

    private ServerPlayer player(ServerLevel level) {
        return you == null ? null : level.getServer().getPlayerList().getPlayer(you);
    }

    private static void tell(ServerPlayer p, String msg) {
        p.sendSystemMessage(Component.literal(msg), true);
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            var pkt = getUpdatePacket();
            for (var pl : sl.players()) if (pl.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5) < 96 * 96) pl.connection.send(pkt);
        }
    }

    // ================================================================ save / sync

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (level != null && level.isClientSide()) {
            System.arraycopy(x, 0, prevX, 0, 16);
            System.arraycopy(z, 0, prevZ, 0, 16);
            updatedAt = System.nanoTime();
        }
        String balls = input.getStringOr("Balls", "");
        String[] f = balls.split(",");
        if (f.length == 48) {
            for (int i = 0; i < 16; i++) {
                try {
                    x[i] = Float.parseFloat(f[i * 3]);
                    z[i] = Float.parseFloat(f[i * 3 + 1]);
                    in[i] = f[i * 3 + 2].equals("1");
                } catch (NumberFormatException ignored) {
                }
            }
        }
        state = input.getIntOr("State", 0);
        turn = input.getIntOr("Turn", 0);
        yourGroup = input.getIntOr("Group", 0);
        String y = input.getStringOr("You", ""), h = input.getStringOr("Her", "");
        try {
            you = y.isEmpty() ? null : UUID.fromString(y);
            her = h.isEmpty() ? null : UUID.fromString(h);
        } catch (IllegalArgumentException e) {
            you = null;
            her = null;
        }
        if (state == 2) state = 1; // never stuck rolling after a reload
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(java.util.Locale.ROOT, "%.4f,%.4f,%d", x[i], z[i], in[i] ? 1 : 0));
        }
        output.putString("Balls", sb.toString());
        output.putInt("State", state);
        output.putInt("Turn", turn);
        output.putInt("Group", yourGroup);
        output.putString("You", you == null ? "" : you.toString());
        output.putString("Her", her == null ? "" : her.toString());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
