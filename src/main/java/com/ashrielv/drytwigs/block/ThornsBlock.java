package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.config.MobRules;
import com.ashrielv.drytwigs.registry.ModEntities;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A thin, glow-lichen-style layer of dry, hooked thorns. Placed face-by-face like glow lichen,
 * slows and pricks anything that moves through it (like a sweet berry bush, minus the knockback),
 * is avoided by pathfinding mobs, and burns readily.
 */
public class ThornsBlock extends MultifaceBlock {
    public static final MapCodec<ThornsBlock> CODEC = simpleCodec(ThornsBlock::new);
    /** The thorns stick out ~3px from the surface: anything that close is touching them. */
    private static final double REACH = 3.0 / 16.0;
    private static final Vec3 SLOW = new Vec3(0.8, 0.75, 0.8); // same as a sweet berry bush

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
        if (!(entity instanceof LivingEntity) || MobRules.isThornImmune(entity)) return;
        if (!touchesThorns(state, level, pos, entity.getBoundingBox())) return;
        entity.makeStuckInBlock(state, SLOW);
        if (level.isClientSide) return;
        double dx = Math.abs(entity.getX() - entity.xOld);
        double dy = Math.abs(entity.getY() - entity.yOld);
        double dz = Math.abs(entity.getZ() - entity.zOld);
        if (dx < 0.003 && dy < 0.003 && dz < 0.003) return;
        float damage = DryTwigsConfig.THORNS_DAMAGE.get().floatValue();
        if (damage > 0) {
            // drytwigs:thorns is in #minecraft:no_knockback, so this pricks without shoving.
            entity.hurt(level.damageSources().source(ModEntities.THORNS_DAMAGE), damage);
        }
    }

    /** Only the faces that actually carry thorns count, not the whole block space. */
    protected static boolean touchesThorns(BlockState state, BlockGetter level, BlockPos pos, AABB box) {
        for (AABB part : state.getShape(level, pos).toAabbs()) {
            if (part.move(pos).inflate(REACH).intersects(box)) return true;
        }
        return false;
    }

    /** Pathfinding mobs treat thorns as a hazard to route around (but can still pass if there's no other way). */
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        if (mob != null && MobRules.isThornImmune(mob)) return null;
        return PathType.DANGER_OTHER;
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
