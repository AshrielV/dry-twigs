package com.ashrielv.drytwigs.entity;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.config.MobRules;
import com.ashrielv.drytwigs.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A tiny thorn sprayed by bursting thorns: flies in an arc, pricks what it hits, lodges briefly in the ground. */
public class ThornShardEntity extends Entity {
    private static final EntityDataAccessor<Boolean> LODGED = SynchedEntityData.defineId(ThornShardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double GRAVITY = 0.05;
    private static final double DRAG = 0.99;
    private static final int MAX_FLIGHT = 100;
    private static final int POISON_TICKS = 5 * 20;

    private int lodgedTicks;
    private int lodgeTime;

    public ThornShardEntity(EntityType<? extends ThornShardEntity> type, Level level) {
        super(type, level);
    }

    public ThornShardEntity(Level level, Vec3 pos, Vec3 velocity) {
        this(ModEntities.THORN_SHARD.get(), level);
        setPos(pos);
        setDeltaMovement(velocity);
        faceAlong(velocity);
        xRotO = getXRot();
        yRotO = getYRot();
        lodgeTime = 25 + level.random.nextInt(20);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LODGED, false);
    }

    public boolean isLodged() {
        return entityData.get(LODGED);
    }

    private void faceAlong(Vec3 v) {
        double h = v.horizontalDistance();
        if (h < 1.0E-7 && Math.abs(v.y) < 1.0E-7) return;
        setYRot((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(v.y, h) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        xRotO = getXRot();
        yRotO = getYRot();
        if (isLodged()) {
            setDeltaMovement(Vec3.ZERO);
            if (!level().isClientSide && ++lodgedTicks > lodgeTime) discard();
            return;
        }

        Vec3 v = getDeltaMovement();
        Vec3 start = position();
        Vec3 end = start.add(v);
        BlockHitResult blockHit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();

        if (!level().isClientSide) {
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level(), this, start, end,
                    getBoundingBox().expandTowards(v).inflate(0.3),
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator());
            if (entityHit != null) {
                prick(entityHit.getEntity());
                discard();
                return;
            }
        }

        if (blockHit.getType() != HitResult.Type.MISS) {
            // Sink the tip just into the surface and stop.
            Vec3 dir = v.normalize();
            setPos(end.add(dir.scale(0.05)));
            setDeltaMovement(Vec3.ZERO);
            if (!level().isClientSide) entityData.set(LODGED, true);
            return;
        }

        setPos(end);
        Vec3 next = v.add(0, -GRAVITY, 0).scale(DRAG);
        setDeltaMovement(next);
        faceAlong(next);
        if (isInWater() || isInLava() || tickCount > MAX_FLIGHT) {
            if (!level().isClientSide) discard();
        }
    }

    /** Hurts whatever the shard hit; each shard that hits a player also has a small chance to poison them. */
    public void prick(Entity target) {
        if (MobRules.isThornImmune(target)) return;
        float damage = DryTwigsConfig.BURST_DAMAGE.get().floatValue();
        if (damage > 0) {
            target.hurt(level().damageSources().source(ModEntities.THORNS_DAMAGE), damage);
        }
        // Rolled per shard, even if the hit itself landed inside the brief invulnerability after another shard.
        if (target instanceof Player player && player.isAlive() && !player.isCreative()
                && random.nextDouble() < DryTwigsConfig.BURST_POISON_CHANCE.get()) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 0));
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 48 * 48;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
