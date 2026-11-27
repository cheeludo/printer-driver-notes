package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A decorated tree (two blocks tall) that twinkles. She leaves presents under it in December. */
public class ChristmasTreeBlock extends FurnitureBlock {
    public ChristmasTreeBlock(Properties properties, double[]... boxes) {
        super(properties, false, false, null, boxes);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            double y = random.nextDouble() * 1.7, r = (1.8 - y) * 0.35;
            double a = random.nextDouble() * Math.PI * 2;
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + Math.cos(a) * r, pos.getY() + 0.2 + y, pos.getZ() + 0.5 + Math.sin(a) * r, 0, 0, 0);
        }
    }
}
