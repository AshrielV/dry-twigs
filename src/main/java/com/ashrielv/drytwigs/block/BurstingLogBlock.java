package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.entity.EmberEntity;
import com.ashrielv.drytwigs.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A smouldering log. Break it or let it burn and it bursts, flinging embers in every direction. */
public class BurstingLogBlock extends RotatedPillarBlock {
    public static final MapCodec<BurstingLogBlock> CODEC = simpleCodec(BurstingLogBlock::new);

    public BurstingLogBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            burst(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static void burst(ServerLevel level, BlockPos pos) {
        RandomSource random = level.random;
        level.playSound(null, pos, ModSounds.FIRE_BURST.get(), SoundSource.BLOCKS, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        int min = DryTwigsConfig.LOG_EMBERS_MIN.get();
        int max = Math.max(min, DryTwigsConfig.LOG_EMBERS_MAX.get());
        int count = min + random.nextInt(max - min + 1);
        double speed = DryTwigsConfig.EMBER_SPEED.get();
        for (int i = 0; i < count; i++) {
            double yaw = random.nextDouble() * Math.PI * 2;
            double h = (0.2 + random.nextDouble() * 0.18) * speed;
            double vx = Math.cos(yaw) * h;
            double vz = Math.sin(yaw) * h;
            double vy = (0.18 + random.nextDouble() * 0.22) * speed;
            double x = pos.getX() + 0.5 + Math.cos(yaw) * 0.55;
            double z = pos.getZ() + 0.5 + Math.sin(yaw) * 0.55;
            double y = pos.getY() + 0.3 + random.nextDouble() * 0.5;
            level.addFreshEntity(new EmberEntity(level, x, y, z, vx, vy, vz));
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 5;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 5;
    }
}
