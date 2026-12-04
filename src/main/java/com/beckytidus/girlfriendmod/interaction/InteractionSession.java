package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import java.util.Set;

import java.util.List;
import java.util.Locale;

/** Server side: runs one interaction between a girlfriend and her owner, stage by stage. */
public final class InteractionSession {
    /** Walking further than this from where it started ends the interaction. */
    private static final double MAX_DRIFT = 1.75;

    private final GirlFriendEntity gf;
    private final ServerPlayer player;
    private final InteractionDef def;
    private double anchorX, anchorY, anchorZ;
    private double gfX, gfY, gfZ;
    private float gfYaw;
    private float playerYaw;
    /** Furniture placement: where the player gets moved to (null = they stay where they are). */
    private Vec3 playerSpot;
    private InteractionDef.Stage stage;
    private int stageTick;
    private boolean finished;
    /** Love meter: ticks since the last Shift press, and the tick of the last accepted press. */
    private boolean loveHeld;
    private long lastHoldPing;
    private int loveIdle;
    private boolean saidHalfway;

    public InteractionSession(GirlFriendEntity gf, ServerPlayer player, InteractionDef def) {
        this.gf = gf;
        this.player = player;
        this.def = def;
        this.anchorX = player.getX();
        this.anchorY = player.getY();
        this.anchorZ = player.getZ();
        float yaw = player.getYRot();
        double rad = Math.toRadians(yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);  // forward
        double rx = -Math.cos(rad), rz = -Math.sin(rad); // right
        this.gfX = anchorX + fx * def.distance + rx * def.side;
        this.gfY = anchorY + def.height;
        this.gfZ = anchorZ + fz * def.distance + rz * def.side;
        this.gfYaw = Mth.wrapDegrees((def.faceEachOther ? yaw + 180f : yaw) + def.girlfriendYawOffset);
        this.playerYaw = Mth.wrapDegrees(yaw + def.playerYawOffset);
        this.stage = def.stages.get(0);
        if (def.needsWater) {
            // pool scenes: both chest deep at the surface, however deep the water is
            BlockPos p = player.blockPosition();
            var level = player.level();
            while (p.getY() > level.getMinY() && !level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) p = p.below();
            int n = 0;
            while (n < 8 && level.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER)) {
                p = p.above();
                n++;
            }
            double surface = p.getY() + 0.9;
            this.anchorY = surface - 1.0;
            this.gfY = this.anchorY + def.height;
            this.playerSpot = new Vec3(anchorX, anchorY, anchorZ);
        }
    }

    /** Furniture version: positions come from the bed/chair found by {@link #findFurniture}. */
    public InteractionSession(GirlFriendEntity gf, ServerPlayer player, InteractionDef def, Furniture f) {
        this(gf, player, def);
        InteractionDef.Anchor a = def.anchor;
        Vec3 g = f.at(a.girlfriendOffset);
        this.gfX = g.x;
        this.gfY = g.y;
        this.gfZ = g.z;
        this.gfYaw = Mth.wrapDegrees(f.yaw + a.girlfriendYaw);
        this.playerSpot = f.at(a.playerOffset);
        this.playerYaw = Mth.wrapDegrees(f.yaw + a.playerYaw);
        this.anchorX = playerSpot.x;
        this.anchorY = playerSpot.y;
        this.anchorZ = playerSpot.z;
    }

    /** A piece of furniture: block-center origin plus the direction you face when using it. */
    public record Furniture(Vec3 origin, Direction forward, float yaw, double depth) {
        public Furniture(Vec3 origin, Direction forward, float yaw) {
            this(origin, forward, yaw, 0);
        }

        Vec3 at(float[] o) {
            Direction right = forward.getClockWise();
            double z = o[2] + Math.signum(o[2]) * depth; // wider table: sit further apart
            return origin.add(right.getStepX() * o[0] + forward.getStepX() * z, o[1], right.getStepZ() * o[0] + forward.getStepZ() * z);
        }
    }

    /** Nearest matching block around the player, or null. */
    public static Furniture findFurniture(ServerPlayer player, InteractionDef.Anchor anchor) {
        return findFurniture(player.level(), player.blockPosition(), player.getDirection().getOpposite(), anchor);
    }

    /** Same, searching around any spot (used by her meals); {@code fallback} faces blocks that have no facing. */
    public static Furniture findFurniture(net.minecraft.world.level.Level level, BlockPos center, Direction fallback, InteractionDef.Anchor anchor) {
        if (anchor.edge) return waterEdge(level, center, anchor.range);
        String spec = anchor.block;
        boolean tag = spec.startsWith("#");
        Identifier id = Identifier.tryParse(tag ? spec.substring(1) : spec);
        if (id == null) return null;
        TagKey<Block> tagKey = tag ? TagKey.create(Registries.BLOCK, id) : null;
        Block block = tag ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        if (!tag && block == null) return null;
        int r = anchor.range;
        java.util.List<BlockPos> found = new java.util.ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 2, r))) {
            BlockState s = level.getBlockState(p);
            if (tag ? s.is(tagKey) : s.is(block)) found.add(p.immutable());
        }
        found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(center)));
        for (BlockPos best : found) {
            BlockState state = level.getBlockState(best);
            if (state.getBlock() instanceof com.beckytidus.girlfriendmod.block.BlackjackTableBlock) {
                // the blackjack table: always your side, middle; forward points at the dealer
                BlockPos o = com.beckytidus.girlfriendmod.block.BlackjackTableBlock.origin(best, state);
                Direction f = state.getValue(com.beckytidus.girlfriendmod.block.BlackjackTableBlock.FACING);
                return new Furniture(new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 0.5), f, f.toYRot(), 0);
            }
            if (state.getBlock() instanceof com.beckytidus.girlfriendmod.block.HotSpringStoneBlock) {
                // a hot spring: sit in the water on either side of the stone (not both on top of it), chest deep
                Direction f = fallback;
                Direction side = f.getClockWise();
                BlockPos beside = best.relative(side);
                boolean embedded = !level.getBlockState(beside).getCollisionShape(level, beside).isEmpty();
                double floorTop = embedded ? best.getY() + 1 : best.getY();
                BlockPos col = BlockPos.containing(beside.getX(), floorTop, beside.getZ());
                int depth = 0;
                while (depth < 6 && level.getFluidState(col.above(depth)).is(net.minecraft.tags.FluidTags.WATER)) depth++;
                double seat = depth >= 1 ? Math.max(floorTop, floorTop + depth - 0.35) : floorTop; // shoulders just out of the water
                return new Furniture(new Vec3(best.getX() + 0.5, seat, best.getZ() + 0.5), f, f.toYRot(), 0);
            }
            if (state.getBlock() instanceof com.beckytidus.girlfriendmod.block.HammockBlock) {
                // the big hammock: its middle; forward runs along its length
                BlockPos o = com.beckytidus.girlfriendmod.block.HammockBlock.origin(best, state);
                Direction f = state.getValue(com.beckytidus.girlfriendmod.block.HammockBlock.FACING);
                return new Furniture(com.beckytidus.girlfriendmod.block.HammockBlock.center(o, f), f, f.toYRot(), 0);
            }
            Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : fallback;
            BlockPos origin = best;
            boolean bed = state.hasProperty(BlockStateProperties.BED_PART);
            if (bed && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT) origin = best.relative(facing);
            // beds face their head, stairs face their high back: you face the other way when using them
            Direction forward = facing.getOpposite();
            Vec3 o = new Vec3(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            double depth = 0;
            if (anchor.minLength > 1) {
                // a long table: count the row, center on it, and use a second row beside it if there is one
                Direction along = facing.getClockWise();
                int right = 0, left = 0;
                while (right < 8 && sameRow(level, origin.relative(along, right + 1), state)) right++;
                while (left < 8 && sameRow(level, origin.relative(along, -(left + 1)), state)) left++;
                if (1 + left + right < anchor.minLength) continue;
                double shift = (right - left) / 2.0;
                BlockPos mid = origin.relative(along, (int) Math.round(shift));
                o = o.add(along.getStepX() * shift, 0, along.getStepZ() * shift);
                for (Direction side : new Direction[]{forward, forward.getOpposite()}) {
                    if (sameRow(level, mid.relative(side), state)) {
                        o = o.add(side.getStepX() * 0.5, 0, side.getStepZ() * 0.5);
                        depth = 0.5;
                        break;
                    }
                }
                return new Furniture(o, forward, forward.toYRot(), depth);
            }
            if (anchor.doubleBed) {
                // two side by side: two beds, two couch pieces, two blankets...
                BlockPos partner = null;
                for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                    BlockState n = level.getBlockState(origin.relative(side));
                    boolean sameFacing = !n.hasProperty(BlockStateProperties.HORIZONTAL_FACING) || n.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing;
                    boolean match = bed
                        ? n.hasProperty(BlockStateProperties.BED_PART) && n.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD && sameFacing
                        : n.is(state.getBlock()) && sameFacing;
                    if (match) {
                        partner = origin.relative(side);
                        break;
                    }
                }
                if (partner == null) continue;
                o = new Vec3((origin.getX() + partner.getX()) / 2.0 + 0.5, origin.getY(), (origin.getZ() + partner.getZ()) / 2.0 + 0.5);
                if (anchor.minDepth > 1) {
                    // 2 long as well: you lie across both rows, so use the row in front if there is one, else the one behind
                    if (level.getBlockState(origin.relative(forward)).is(state.getBlock()) && level.getBlockState(partner.relative(forward)).is(state.getBlock())) {
                        // this row is the head end
                    } else if (level.getBlockState(origin.relative(forward.getOpposite())).is(state.getBlock())
                        && level.getBlockState(partner.relative(forward.getOpposite())).is(state.getBlock())) {
                        o = o.add(-forward.getStepX(), 0, -forward.getStepZ());
                    } else continue;
                }
            }
            return new Furniture(o, forward, forward.toYRot(), 0);
        }
        return null;
    }

    /**
     * The edge of a pool: two solid rim blocks side by side with open air above and water right in front of them.
     * The frame sits on the rim's top edge, facing the water.
     */
    private static Furniture waterEdge(net.minecraft.world.level.Level level, BlockPos center, int r) {
        Furniture best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 1, r))) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!rim(level, p, d) || !rim(level, p.relative(d.getClockWise()), d)) continue;
                double dist = p.distSqr(center);
                if (dist >= bestD) continue;
                bestD = dist;
                Direction right = d.getClockWise();
                Vec3 o = new Vec3(p.getX() + 0.5 + right.getStepX() * 0.5 + d.getStepX() * 0.38, p.getY() + 1, p.getZ() + 0.5 + right.getStepZ() * 0.5 + d.getStepZ() * 0.38);
                best = new Furniture(o, d, d.toYRot(), 0);
            }
        }
        return best;
    }

    private static boolean rim(net.minecraft.world.level.Level level, BlockPos p, Direction toWater) {
        BlockState s = level.getBlockState(p);
        if (!s.isFaceSturdy(level, p, Direction.UP) || !s.getFluidState().isEmpty()) return false;
        if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() || !level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty()) return false;
        BlockPos front = p.relative(toWater);
        return level.getFluidState(front).is(net.minecraft.tags.FluidTags.WATER) || level.getFluidState(front.below()).is(net.minecraft.tags.FluidTags.WATER)
            && level.getBlockState(front).isAir();
    }

    private static boolean sameRow(net.minecraft.world.level.Level level, BlockPos p, BlockState like) {
        BlockState s = level.getBlockState(p);
        return s.is(like.getBlock()) && (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
            || s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == like.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis());
    }

    private int beginDelay;
    private Vec3 returnPos;
    private float returnYaw;

    /** Moves the whole scene to a spot, facing {@code yaw} (the player is teleported there at the start). */
    public void relocate(Vec3 spot, float yaw) {
        double rad = Math.toRadians(yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        double rx = -Math.cos(rad), rz = -Math.sin(rad);
        anchorX = spot.x;
        anchorY = spot.y;
        anchorZ = spot.z;
        gfX = anchorX + fx * def.distance + rx * def.side;
        gfY = anchorY + def.height;
        gfZ = anchorZ + fz * def.distance + rz * def.side;
        gfYaw = Mth.wrapDegrees((def.faceEachOther ? yaw + 180f : yaw) + def.girlfriendYawOffset);
        playerYaw = Mth.wrapDegrees(yaw + def.playerYawOffset);
        playerSpot = spot;
    }

    /** Fade to black, then teleport and start; when it ends, fade again and bring the player back. */
    public void beginWithFade(Vec3 comeBackTo, float comeBackYaw) {
        returnPos = comeBackTo;
        returnYaw = comeBackYaw;
        beginDelay = 12;
        com.beckytidus.girlfriendmod.network.FadePayload.send(player, 10, 10, 16);
    }

    public InteractionDef def() {
        return def;
    }

    public ServerPlayer player() {
        return player;
    }

    public InteractionDef.Stage stage() {
        return stage;
    }

    /** Held in place at the seat: no falling through chairs, swings or blankets while the scene plays. */
    private boolean holding, wasMayfly, wasFlying;

    private void hold(boolean on) {
        var ab = player.getAbilities();
        if (on && !holding) {
            holding = true;
            wasMayfly = ab.mayfly;
            wasFlying = ab.flying;
            ab.mayfly = true;
            ab.flying = true;
            player.setDeltaMovement(Vec3.ZERO);
            player.onUpdateAbilities();
        } else if (!on && holding) {
            holding = false;
            ab.mayfly = wasMayfly || player.isCreative() || player.isSpectator();
            ab.flying = wasFlying && ab.mayfly;
            player.onUpdateAbilities();
        }
    }

    /** The hot spring's water top near this spot (any depth), searching a few blocks up and down; null if there's no water. */
    private static Double springSurface(ServerLevel level, BlockPos at) {
        for (int dy = -3; dy <= 3; dy++) {
            BlockPos p = at.offset(0, dy, 0);
            if (!level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) continue;
            while (level.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER) && p.getY() < at.getY() + 8) p = p.above();
            return p.getY() + 0.9;
        }
        return null;
    }

    /** Top of the water you're in (if it's at least 2 deep), else null. */
    private static Double waterSurface(ServerLevel level, BlockPos feet) {
        BlockPos p = feet;
        if (!level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) p = p.below();
        if (!level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return null;
        int depth = 0;
        BlockPos down = p;
        while (depth < 4 && level.getFluidState(down).is(net.minecraft.tags.FluidTags.WATER)) {
            depth++;
            down = down.below();
        }
        while (level.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER) && p.getY() < feet.getY() + 8) {
            p = p.above();
            depth++;
        }
        return depth >= 2 ? (double) p.getY() + 0.9 : null;
    }

    public void begin() {
        // in deep water: float together with your heads above the surface instead of sinking
        float pitch = player.getXRot();
        if (def.movePlayer && player.level() instanceof ServerLevel wl) {
            BlockPos feetAt = playerSpot != null ? BlockPos.containing(playerSpot) : player.blockPosition();
            Double spring = def.id.equals("hot_spring") ? springSurface(wl, feetAt) : null;
            Double surface = spring != null ? null : waterSurface(wl, feetAt);
            if (spring != null) {
                // sitting in the hot spring: water up to your chests, heads out
                double y = spring - 0.75;
                gfY = y;
                playerSpot = playerSpot != null ? new Vec3(playerSpot.x, y, playerSpot.z) : new Vec3(player.getX(), y, player.getZ());
            } else if (surface != null) {
                double y = surface - 1.3;
                gfY = y;
                playerSpot = playerSpot != null ? new Vec3(playerSpot.x, y, playerSpot.z) : new Vec3(player.getX(), y, player.getZ());
                // keep the camera above the water: a camera behind you rises when you look down a little, one in front
                // of you rises when you look up (it sat in the water and showed the pool wall)
                pitch = def.camera.contains("front") ? -15 : def.camera.contains("first") ? 0 : 20;
            }
        }
        if (playerSpot != null && def.movePlayer && player.level() instanceof ServerLevel sl) {
            player.teleportTo(sl, playerSpot.x, playerSpot.y, playerSpot.z, Set.of(), playerYaw, pitch, false);
            hold(true);
        }
        placeGirlfriend(true);
        enterStage(stage);
        boolean love = def.stages.stream().anyMatch(st -> st.loveMeter);
        if (love) {
            player.sendSystemMessage(GirlfriendText.info("♥ " + def.name + " — tap \"Hold close\" to fill her love meter"), true);
        } else if (def.cancelOnSneak && def.movePlayer) {
            player.sendSystemMessage(GirlfriendText.info("♥ " + def.name + " — press Stop when you're done"), true);
        }
    }

    /** Players in a scene right now (no breaking or placing blocks, no drowning). */
    private static final java.util.Set<java.util.UUID> IN_SCENE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean inScene(net.minecraft.world.entity.player.Player p) {
        return IN_SCENE.contains(p.getUUID());
    }

    private int ticksRun;

    public void tick() {
        if (finished) return;
        ticksRun++;
        IN_SCENE.add(player.getUUID());
        // water scenes: nobody drowns while it plays
        if (player.isInWater()) player.setAirSupply(player.getMaxAirSupply());
        if (gf.isInWater()) gf.setAirSupply(gf.getMaxAirSupply());
        if (beginDelay > 0) {
            if (--beginDelay == 0) begin();
            else if (!gf.isAlive() || player.isRemoved() || player.hasDisconnected()) end(false);
            return;
        }
        if (def.untilOwnerWakes && !player.isSleeping() && stageTick > 20) {
            end(true);
            return;
        }
        if (!valid()) {
            end(false);
            return;
        }
        placeGirlfriend(false);
        if (holding && playerSpot != null && player.position().distanceToSqr(playerSpot) > 0.2 * 0.2 && player.level() instanceof ServerLevel hl) {
            player.teleportTo(hl, playerSpot.x, playerSpot.y, playerSpot.z, Set.of(), player.getYRot(), player.getXRot(), false);
        }
        if (stage.loveMeter) loveTick();
        else if (loveHeld) setHeld(false);
        for (InteractionDef.Event e : stage.events) {
            if (e.tick == stageTick) runEvent(e);
        }
        stageTick++;
        int duration = stage.durationTicks();
        if (stageTick < duration) return;
        if (!stage.choices.isEmpty()) {
            // waiting for the player to pick; the animation keeps looping/holding
            if (stage.choiceTimeout > 0 && stageTick >= duration + stage.choiceTimeout) go(def.resolveNext(stage, stage.timeoutNext));
            return;
        }
        go(def.resolveNext(stage, stage.next));
    }

    /** The player picked option {@code index} of the current stage's choices. */
    public void choose(ServerPlayer who, int index) {
        if (finished || who != player || index < 0 || index >= stage.choices.size()) return;
        InteractionDef.Choice c = stage.choices.get(index);
        if (c.say != null && !c.say.isBlank()) gf.sayUrgent(c.say);
        go(def.resolveNext(stage, c.next));
    }

    private static final List<String> LOVE_LINES = List.of(
        "*squeezes you tight*", "Closer~", "Mmm... don't let go.", "*nuzzles into you*", "Hehe, I can hear your heart.",
        "*holds on tighter*", "You're so warm...", "Stay like this, okay?", "*happy little hum*", "I love this. I love you.");
    private static final List<String> LOVE_HALF_LINES = List.of(
        "My heart's going so fast~", "*blushing* ...Keep going.", "I feel all fuzzy inside.", "Don't stop holding me...");
    private static final List<String> LOVE_FULL_LINES = List.of(
        "I love you SO much!! *squeezes you as hard as she can*", "My heart's full... completely full of you~",
        "*melts completely* ...I'm the luckiest girl in every world.", "Eeee~! Never, ever let me go, {player}.");

    /** Shift held ("1") or let go ("0") during a love-meter stage. The client re-sends "1" while it's held. */
    public void love(ServerPlayer who, String arg) {
        if (finished || who != player || !stage.loveMeter) return;
        boolean held = !"0".equals(arg);
        if (held) lastHoldPing = gf.level().getGameTime();
        setHeld(held);
    }

    private void setHeld(boolean held) {
        loveHeld = held;
        gf.setLoveHeld(held);
        if (held) gf.setExpression(GirlFriendEntity.FACE_BLUSH, 60); // she blushes while you hold her close
    }

    private long lastLoveLine = -1000;

    private void loveTick() {
        long now = gf.level().getGameTime();
        if (loveHeld && now - lastHoldPing > 30) setHeld(false);
        if (!loveHeld) {
            if (++loveIdle > 40 && loveIdle % 10 == 0 && gf.getLoveMeter() > 0) gf.setLoveMeter(gf.getLoveMeter() - 2);
            return;
        }
        loveIdle = 0;
        if (now % 5 != 0) return;
        int meter = gf.getLoveMeter() + 3;
        ServerLevel sl = gf.level() instanceof ServerLevel l ? l : null;
        double mx = (gf.getX() + player.getX()) / 2, mz = (gf.getZ() + player.getZ()) / 2;
        if (sl != null && gf.getRandom().nextInt(5) == 0) sl.sendParticles(ParticleTypes.HEART, mx, gf.getY() + 1.8, mz, 1, 0.2, 0.15, 0.2, 0.0);
        if (meter >= 100) {
            gf.setLoveMeter(0);
            saidHalfway = false;
            gf.sayUrgent(pickLine(stage.loveFullLines.isEmpty() ? LOVE_FULL_LINES : stage.loveFullLines));
            gf.addAffection(2);
            gf.addRelationship(1);
            gf.setMoodLevel(gf.getMoodLevel() + 6);
            if (sl != null) {
                sl.sendParticles(ParticleTypes.HEART, mx, gf.getY() + 1.6, mz, 14, 0.5, 0.4, 0.5, 0.0);
                sl.playSound(null, gf.getX(), gf.getY(), gf.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1.4f);
            }
            if (stage.loveFullNext != null) go(def.resolveNext(stage, stage.loveFullNext));
            return;
        }
        gf.setLoveMeter(meter);
        if (!saidHalfway && meter >= 50) {
            saidHalfway = true;
            gf.sayUrgent(pickLine(LOVE_HALF_LINES));
            lastLoveLine = now;
        } else if (now - lastLoveLine > 400 && gf.getRandom().nextInt(20) == 0) {
            // only now and then while you hold her (about once every 20+ seconds)
            lastLoveLine = now;
            gf.say(pickLine(stage.loveLines.isEmpty() ? LOVE_LINES : stage.loveLines));
        }
    }

    public void stop(ServerPlayer who) {
        if (who == player && gf.isInWall()) gf.unstick();
        if (who == player) end(false);
    }

    // ------------------------------------------------------------------

    private boolean valid() {
        if (!gf.isAlive() || player.isRemoved() || !player.isAlive() || player.hasDisconnected()) return false;
        if (player.level() != gf.level() || player.isSpectator()) return false;
        if (def.movePlayer && player.distanceToSqr(anchorX, anchorY, anchorZ) > MAX_DRIFT * MAX_DRIFT) return false;
        return true; // stopping is a button now (no more sneaking or jumping out by accident)
    }

    private void placeGirlfriend(boolean force) {
        if (def.inPlace) {
            // (she stays in her seat: just keep her still)
            gf.getNavigation().stop();
            gf.setTarget(null);
            return;
        }
        if (force || gf.distanceToSqr(gfX, gfY, gfZ) > 0.0025) gf.teleportTo(gfX, gfY, gfZ);
        gf.getNavigation().stop();
        gf.setDeltaMovement(gf.getDeltaMovement().multiply(0, 1, 0));
        gf.setYRot(gfYaw);
        gf.yBodyRot = gfYaw;
        gf.yBodyRotO = gfYaw;
        gf.yHeadRot = gfYaw;
        gf.yHeadRotO = gfYaw;
        gf.setTarget(null);
    }

    private void go(int index) {
        if (index == -1) {
            end(true);
        } else if (index < 0) {
            end(false);
        } else {
            enterStage(def.stages.get(index));
        }
    }

    private void enterStage(InteractionDef.Stage s) {
        stage = s;
        stageTick = 0;
        gf.setInteractionState(def.id, s.id, player.getId(), playerYaw);
        gf.refreshClothes();
    }

    private void end(boolean complete) {
        IN_SCENE.remove(player.getUUID());
        hold(false);
        if (finished) return;
        finished = true;
        gf.clearInteractionState();
        if (gf.isInWall()) gf.unstick();
        if (complete) {
            gf.addAffection(def.rewardAffection);
            gf.addRelationship(def.rewardRelationship, def.bonusHearts);
            gf.setMoodLevel(gf.getMoodLevel() + def.rewardMood);
            if (!def.finishLines.isEmpty()) gf.say(pickLine(def.finishLines));
            if (def.rewardAffection > 0 || def.rewardRelationship > 0) gf.spawnHeartParticles();
        }
        SceneActions.cleanup(gf, player);
        if (def.id.equals("dinner")) Meals.onDinnerEnd(gf, player, ticksRun > 60);
        gf.takeBackSetUp();
        gf.onInteractionFinished(def, complete);
        gf.refreshClothes();
        if (complete) gf.rememberOutfitMoment();
        if (returnPos != null && !player.hasDisconnected() && player.level() instanceof ServerLevel sl) {
            Vec3 back = returnPos;
            float yaw = returnYaw;
            com.beckytidus.girlfriendmod.network.FadePayload.send(player, 10, 10, 16);
            com.beckytidus.girlfriendmod.util.Later.run(12, () -> {
                if (player.hasDisconnected() || player.level() != sl) return;
                player.teleportTo(sl, back.x, back.y, back.z, Set.of(), yaw, player.getXRot(), false);
                if (gf.isAlive() && gf.level() == sl) {
                    double rad = Math.toRadians(yaw);
                    gf.teleportTo(back.x - Math.cos(rad) * 0.8, back.y, back.z - Math.sin(rad) * 0.8);
                    if (gf.isInWall()) gf.unstick();
                }
            });
        }
    }

    private void runEvent(InteractionDef.Event e) {
        // in love-meter scenes she only talks while the meter is going up
        if (!e.say.isEmpty() && (!stage.loveMeter || loveHeld)) gf.say(pickLine(e.say));
        if (e.narrate != null) gf.narrate(e.narrate);
        if (e.affection != 0) gf.addAffection(e.affection);
        if (e.mood != 0) gf.setMoodLevel(gf.getMoodLevel() + e.mood);
        if (e.face != null) gf.setExpression(switch (e.face) {
            case "blush" -> GirlFriendEntity.FACE_BLUSH;
            case "wink" -> GirlFriendEntity.FACE_WINK;
            case "sleepy" -> GirlFriendEntity.FACE_SLEEPY;
            default -> GirlFriendEntity.FACE_NONE;
        }, 400);
        if (!(gf.level() instanceof ServerLevel sl)) return;
        if (e.action != null) SceneActions.run(e.action, gf, player, sl);
        if (e.sound != null) {
            Identifier id = Identifier.tryParse(e.sound.contains(":") ? e.sound : "minecraft:" + e.sound);
            SoundEvent sound = id == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
            if (sound != null) sl.playSound(null, gf.getX(), gf.getY(), gf.getZ(), sound, SoundSource.NEUTRAL, e.volume, e.pitch);
        }
        if (e.particle != null) {
            ParticleOptions p = particle(e.particle);
            if (p != null) {
                double mx = (gf.getX() + player.getX()) / 2, mz = (gf.getZ() + player.getZ()) / 2;
                sl.sendParticles(p, mx, gf.getY() + 1.9, mz, e.particleCount, 0.35, 0.25, 0.35, 0.0);
            }
        }
    }

    private String pickLine(List<String> lines) {
        String line = lines.get(gf.getRandom().nextInt(lines.size()));
        return line.replace("{player}", gf.callName(player)).replace("{name}", gf.getDisplayNameForChat());
    }

    static ParticleOptions particle(String name) {
        return switch (name.toLowerCase(Locale.ROOT).replace("minecraft:", "")) {
            case "heart", "hearts" -> ParticleTypes.HEART;
            case "happy", "happy_villager", "sparkle" -> ParticleTypes.HAPPY_VILLAGER;
            case "note", "music" -> ParticleTypes.NOTE;
            case "angry", "angry_villager" -> ParticleTypes.ANGRY_VILLAGER;
            case "crit", "stars" -> ParticleTypes.CRIT;
            case "totem", "totem_of_undying" -> ParticleTypes.TOTEM_OF_UNDYING;
            case "cloud", "breath" -> ParticleTypes.CLOUD;
            case "snowflake", "snow" -> ParticleTypes.SNOWFLAKE;
            case "petals", "cherry", "cherry_leaves" -> ParticleTypes.CHERRY_LEAVES;
            case "bubbles", "bubble" -> ParticleTypes.BUBBLE_POP;
            default -> null;
        };
    }
}
