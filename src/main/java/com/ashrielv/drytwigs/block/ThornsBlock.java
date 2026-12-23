package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.registry.ModEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A thin, glow-lichen-style layer of dry, hooked thorns. Placed face-by-face like glow lichen,
 * pricks anything that moves through it (like a sweet berry bush), and burns readily.
 */
public class ThornsBlock extends MultifaceBlock {
    public static final MapCodec<ThornsBlock> CODEC = simpleCodec(ThornsBlock::new);
    /** The hooks stick out up to ~3px from the surface: prick anything that close. */
    private static final double REACH = 3.0 / 16.0;

    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public ThornsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity)) return;
        if (entity.xOld == entity.getX() && entity.zOld == entity.getZ() && entity.yOld == entity.getY()) return;
        double dx = Math.abs(entity.getX() - entity.xOld);
        double dy = Math.abs(entity.getY() - entity.yOld);
        double dz = Math.abs(entity.getZ() - entity.zOld);
        if (dx < 0.003 && dy < 0.003 && dz < 0.003) return;
        if (!touchesThorns(state, level, pos, entity.getBoundingBox())) return;
        float damage = DryTwigsConfig.THORNS_DAMAGE.get().floatValue();
        if (damage > 0) {
            entity.hurt(level.damageSources().source(ModEntities.THORNS_DAMAGE), damage);
        }
    }

    /** Only the faces that actually carry thorns hurt, not the whole block space. */
    private static boolean touchesThorns(BlockState state, BlockGetter level, BlockPos pos, AABB box) {
        for (AABB part : state.getShape(level, pos).toAabbs()) {
            if (part.move(pos).inflate(REACH).intersects(box)) return true;
        }
        return false;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 30;
    }
}
