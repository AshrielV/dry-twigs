package com.ashrielv.drytwigs.entity;

import com.ashrielv.drytwigs.compat.LivingWindCompat;
import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A glowing ember popped out of a burning brush pile. It flies like a vanilla {@code minecraft:lava}
 * particle (and is drawn with that particle's sprite), but lives on the server, so the place it lands,
 * which is where a new fire starts, is the same for every player and follows Living Wind's wind if present.
 */
public class EmberEntity extends Entity {
    private static final double GRAVITY = 0.03;   // LavaParticle: gravity 0.75 * 0.04
    private static final double DRAG = 0.98;
    private static final double MAX_WIND_SPEED = 0.6;
    private static final int MAX_LIFE = 120;

    private int life;

    public EmberEntity(EntityType<? extends EmberEntity> type, Level level) {
        super(type, level);
    }

    public EmberEntity(Level level, double x, double y, double z, double vx, double vy, double vz) {
        this(ModEntities.EMBER.get(), level);
        setPos(x, y, z);
        setDeltaMovement(vx, vy, vz);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement().add(0, -GRAVITY, 0);

        if (level() instanceof ServerLevel server) {
            double windScale = DryTwigsConfig.LIVING_WIND_STRENGTH.get();
            if (windScale > 0) {
                Vec3 wind = LivingWindCompat.windAt(server, blockPosition());
                if (wind != Vec3.ZERO) {
                    v = v.add(wind.x * windScale, 0, wind.z * windScale);
                    double h = Math.sqrt(v.x * v.x + v.z * v.z);
                    if (h > MAX_WIND_SPEED) {
                        v = new Vec3(v.x / h * MAX_WIND_SPEED, v.y, v.z / h * MAX_WIND_SPEED);
                    }
                }
            }
        }

        if (!level().isClientSide && hitEntity(v)) {
            discard();
            return;
        }

        setDeltaMovement(v);
        move(MoverType.SELF, v);
        setDeltaMovement(getDeltaMovement().scale(DRAG));

        if (level().isClientSide) {
            if (random.nextFloat() < Math.min(0.6F, (float) tickCount / 40F)) {
                level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            }
            return;
        }

        if (isInWaterOrRain() || isInLava()) {
            discard();
            return;
        }
        if (onGround() || horizontalCollision || verticalCollision) {
            land((ServerLevel) level());
            discard();
            return;
        }
        if (++life > MAX_LIFE) {
            discard();
        }
    }

    /** Sets the first mob or player in the ember's path alight. Fire-immune ones are flown straight through. */
    private boolean hitEntity(Vec3 v) {
        int seconds = DryTwigsConfig.EMBER_ENTITY_BURN_SECONDS.get();
        if (seconds <= 0) return false;
        Vec3 start = position();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, start, start.add(v),
                getBoundingBox().expandTowards(v).inflate(0.1),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !e.fireImmune());
        if (hit == null) return false;
        hit.getEntity().igniteForSeconds(seconds);
        return true;
    }

    private void land(ServerLevel level) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        if (random.nextDouble() >= DryTwigsConfig.EMBER_IGNITE_CHANCE.get()) return;
        BlockPos pos = blockPosition();
        for (BlockPos candidate : new BlockPos[]{pos, pos.above()}) {
            if (BaseFireBlock.canBePlacedAt(level, candidate, Direction.UP)) {
                level.setBlock(candidate, BaseFireBlock.getState(level, candidate), Block.UPDATE_ALL_IMMEDIATE);
                return;
            }
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
