package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/** Put it at the bottom of a pool: the water above steams, and you can soak there together. */
public class HotSpringStoneBlock extends Block {
    public HotSpringStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockPos p = pos.above();
        int depth = 0;
        while (depth < 4 && level.getFluidState(p).is(Fluids.WATER)) {
            p = p.above();
            depth++;
        }
        if (depth == 0) return;
        if (random.nextInt(2) == 0) {
            double x = pos.getX() - 0.5 + random.nextDouble() * 2, z = pos.getZ() - 0.5 + random.nextDouble() * 2;
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, p.getY() + 0.05, z, 0, 0.02 + random.nextDouble() * 0.02, 0);
        }
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, pos.getX() + random.nextDouble(), pos.getY() + 1.1, pos.getZ() + random.nextDouble(), 0, 0.1, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(24), g -> g.isAlive() && g.isOwnedBy(player))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        InteractionDef def = GirlfriendContent.interaction("hot_spring");
        if (best == null || def == null) {
            sp.sendSystemMessage(GirlfriendText.info("Your girlfriend needs to be nearby to soak together~"), true);
            return InteractionResult.SUCCESS;
        }
        String problem = best.startInteraction(sp, def, true);
        if (problem != null) sp.sendSystemMessage(GirlfriendText.info(problem), true);
        return InteractionResult.SUCCESS;
    }
}
