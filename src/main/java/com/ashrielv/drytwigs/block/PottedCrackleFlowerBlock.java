package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A crackle flower in a flower pot: still glows and sheds ash. */
public class PottedCrackleFlowerBlock extends FlowerPotBlock {
    public PottedCrackleFlowerBlock(Properties properties) {
        super(() -> (FlowerPotBlock) Blocks.FLOWER_POT, ModBlocks.CRACKLE_FLOWER, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        CrackleFlowerBlock.shedAsh(level, pos, Vec3.ZERO, random);
    }
}
