package com.ashrielv.drytwigs.event;

import com.ashrielv.drytwigs.config.MobRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Burning mobs (never players) occasionally set the ground they are standing on alight. */
public final class BurningMobGroundFire {
    private BurningMobGroundFire() {}

    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        if (!mob.isOnFire() || !mob.onGround() || !mob.isAlive()) return;
        double chance = MobRules.groundFireChance(mob);
        if (chance <= 0 || mob.getRandom().nextDouble() >= chance) return;
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        BlockPos feet = mob.blockPosition();
        if (BaseFireBlock.canBePlacedAt(level, feet, mob.getDirection())) {
            level.setBlock(feet, BaseFireBlock.getState(level, feet), Block.UPDATE_ALL_IMMEDIATE);
        }
    }
}
