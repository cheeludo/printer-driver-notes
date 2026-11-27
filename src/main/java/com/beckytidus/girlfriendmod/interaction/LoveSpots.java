package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Places that are yours: the love locks you hung and the initials you carved. She remembers them, and now and then,
 * when she's home and free, she wanders over to look at one and smiles.
 */
public final class LoveSpots {
    private final GirlFriendEntity gf;
    /** "kind|x|y|z|dimension" */
    private final List<String> spots = new ArrayList<>();
    private long lastVisitDay = -2;
    private BlockPos visiting;
    private String visitingKind = "";
    private int visitTicks;

    LoveSpots(GirlFriendEntity gf) {
        this.gf = gf;
    }

    public void remember(String kind, BlockPos pos, Level level) {
        String entry = kind + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ() + "|" + level.dimension();
        if (!spots.contains(entry)) spots.add(entry);
        while (spots.size() > 30) spots.remove(0);
    }

    public List<String> all() {
        return spots;
    }

    String save() {
        StringBuilder b = new StringBuilder("loveVisit=").append(lastVisitDay).append('\n');
        for (String s : spots) b.append("loveSpot=").append(s).append('\n');
        return b.toString();
    }

    boolean load(String k, String v) {
        if (k.equals("loveSpot")) spots.add(v);
        else if (k.equals("loveVisit")) {
            try {
                lastVisitDay = Long.parseLong(v);
            } catch (NumberFormatException ignored) {
            }
        } else return false;
        return true;
    }

    /** About once a second. */
    void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (visiting != null) {
            visitTicks += 20;
            double d = gf.distanceToSqr(visiting.getX() + 0.5, visiting.getY(), visiting.getZ() + 0.5);
            if (gf.isFollowingOwner() || gf.isInInteraction() || visitTicks > 900) {
                visiting = null;
                return;
            }
            if (d > 2.2 * 2.2) {
                gf.getNavigation().moveTo(visiting.getX() + 0.5, visiting.getY(), visiting.getZ() + 0.5, 0.7);
                return;
            }
            gf.getNavigation().stop();
            gf.getLookControl().setLookAt(visiting.getX() + 0.5, visiting.getY() + 0.5, visiting.getZ() + 0.5);
            if (visitTicks < 10000) {
                visitTicks = 10000;
                if (dist < 20 * 20) gf.say(visitingKind.equals("lock")
                    ? gf.pick("*touches our love lock and smiles* Still here~ Still forever.", "*traces the little heart on our lock* ...I come here when I miss you.")
                    : gf.pick("*runs her fingers over our initials* ...us. ♥", "*smiles at the carving* I check on it sometimes. It's still there~"));
                gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SWOON, 40);
            }
            if (visitTicks > 10200) visiting = null;
            return;
        }
        long day = GameCalendar.day(level);
        if (spots.isEmpty() || day - lastVisitDay < 2 || gf.isFollowingOwner() || gf.isInInteraction() || gf.isSitting() || gf.getRandom().nextInt(120) != 0) return;
        String dim = level.dimension().toString();
        for (String s : spots) {
            String[] f = s.split("\\|");
            if (f.length < 5 || !f[4].equals(dim)) continue;
            BlockPos p = new BlockPos(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
            if (p.distSqr(gf.blockPosition()) > 40 * 40 || !level.isLoaded(p)) continue;
            String block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getPath();
            if (!block.equals("love_lock") && !block.equals("carved_initials")) continue; // it's gone
            lastVisitDay = day;
            visiting = p;
            visitingKind = f[0];
            visitTicks = 0;
            return;
        }
    }

    /** Sneak + right-click a log with an axe while she's near: carve your initials in a heart (instead of stripping it). */
    public static boolean carve(ServerPlayer you, ServerLevel level, BlockPos log, net.minecraft.core.Direction face) {
        GirlFriendEntity gf = com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(level, you, 8);
        if (gf == null || !face.getAxis().isHorizontal()) return false;
        BlockPos at = log.relative(face);
        if (!level.getBlockState(at).canBeReplaced()) return false;
        var block = com.beckytidus.girlfriendmod.registry.ItemRegistry.CARVED_INITIALS;
        level.setBlock(at, block.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.CarvedInitialsBlock.FACING, face), 3);
        String a = you.getName().getString(), b = gf.getDisplayNameForChat();
        String text = (a.isEmpty() ? "?" : a.substring(0, 1).toUpperCase(java.util.Locale.ROOT)) + " + " + (b.isEmpty() ? "?" : b.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
        if (level.getBlockEntity(at) instanceof com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity be) be.setText(text);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.AXE_STRIP.value(), net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1.2f);
        gf.life().loveSpots().remember("carving", at, level);
        gf.say(gf.pick("*draws the heart around it* " + text + "... it's official now~ 💕", "*watches you carve, hands on her cheeks* Our initials... this tree is ours now.",
            "Eee~ " + text + "! *hugs your arm* We have to come back here when we're old."));
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
        gf.life().diary("We carved our initials into a tree. " + text + ", in a heart.");
        return true;
    }
}
