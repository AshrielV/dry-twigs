package com.ashrielv.drytwigs.entity;

import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds what a flying ember or thorn shard hits. */
final class FlightHits {
    /** Anything this close to a mob is touching it. */
    static final double TOUCH = 0.1;

    private FlightHits() {}

    /**
     * The first mob or player that {@code flyer} hits on its way to {@code end}, coming within {@code reach} of it.
     * Vanilla's ProjectileUtil never reports a mob whose reach the flyer is already inside, so an ember or shard that
     * starts there would pass right through. Here it hits if it is touching the mob, or is about to.
     */
    @Nullable
    static LivingEntity first(Entity flyer, Vec3 end, double reach, Predicate<LivingEntity> filter) {
        Vec3 start = flyer.position();
        LivingEntity first = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity mob : flyer.level().getEntitiesOfClass(LivingEntity.class,
                flyer.getBoundingBox().expandTowards(end.subtract(start)).inflate(reach),
                e -> e.isAlive() && !e.isSpectator() && filter.test(e))) {
            AABB touching = mob.getBoundingBox().inflate(TOUCH);
            AABB within = mob.getBoundingBox().inflate(reach);
            double distance = touching.contains(start) ? 0
                    : (within.contains(start) ? touching : within).clip(start, end).map(start::distanceToSqr).orElse(Double.MAX_VALUE);
            if (distance < nearest) {
                nearest = distance;
                first = mob;
            }
        }
        return first;
    }
}
