package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.entity.EmberEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A full block of heaped brush. Breaks falls like a hay bale and, while burning, spits embers out of
 * its top that start new fires where they land.
 */
public class BrushPileBlock extends Block {
    public static final MapCodec<BrushPileBlock> CODEC = simpleCodec(BrushPileBlock::new);

    public BrushPileBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.causeFallDamage(fallDistance, 0.2F, level.damageSources().fall());
    }

    /** Called from each tick of a fire touching this pile. */
    public void throwEmbers(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!DryTwigsConfig.EMBERS_ENABLED.get() || random.nextDouble() >= DryTwigsConfig.EMBER_CHANCE.get()) return;
        BlockPos above = pos.above();
        BlockState aboveState = level.getBlockState(above);
        if (!aboveState.getCollisionShape(level, above).isEmpty()) return; // covered: nowhere to pop out
        if (level.isRainingAt(above)) return;

        int count = 1 + random.nextInt(DryTwigsConfig.EMBER_MAX.get());
        double speed = DryTwigsConfig.EMBER_SPEED.get();
        for (int i = 0; i < count; i++) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.8;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.8;
            double y = pos.getY() + 1.02;
            double vx = random.nextGaussian() * 0.075 * speed;
            double vz = random.nextGaussian() * 0.075 * speed;
            double vy = (0.25 + random.nextDouble() * 0.2) * speed;
            EmberEntity ember = new EmberEntity(level, x, y, z, vx, vy, vz);
            level.addFreshEntity(ember);
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 20;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}
