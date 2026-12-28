package com.ashrielv.drytwigs.mixin;

import com.ashrielv.drytwigs.block.BrushPileBlock;
import com.ashrielv.drytwigs.fire.FireRules;
import com.ashrielv.drytwigs.fire.SporeBlossomWard;
import com.ashrielv.drytwigs.fire.VanillaFlammables;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {

    /** How readily a neighbouring block is consumed (burns away / turns into fire). */
    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFlammability(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"))
    private int drytwigs$boostFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face, Operation<Integer> original) {
        return FireRules.boostFlammability(level, state, original.call(state, level, pos, face));
    }

    /** Fire has just consumed a neighbouring block, leaving either more fire or air. */
    @Inject(method = "checkBurnOut", require = 2, at = {
            @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")})
    private void drytwigs$burntUp(CallbackInfo ci, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos, @Local BlockState burnt) {
        VanillaFlammables.onBurntUp(level, pos, burnt);
    }

    /** How strongly a block pulls fire onto the air beside it. */
    @WrapOperation(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFireSpreadSpeed(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"))
    private int drytwigs$boostSpread(BlockState state, BlockGetter level, BlockPos pos, Direction face, Operation<Integer> original) {
        return FireRules.boostSpreadSpeed(level, state, original.call(state, level, pos, face));
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/FireBlock;getFireTickDelay(Lnet/minecraft/util/RandomSource;)I"))
    private int drytwigs$fasterTick(int delay, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
        return FireRules.boostTickDelay(level, pos, delay);
    }

    @ModifyExpressionValue(method = "onPlace", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/FireBlock;getFireTickDelay(Lnet/minecraft/util/RandomSource;)I"))
    private int drytwigs$fasterFirstTick(int delay, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return FireRules.boostTickDelay(level, pos, delay);
    }

    /** Fire that burns looks for the spore blossoms above it, in case they aren't known yet. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void drytwigs$findSporeBlossoms(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        SporeBlossomWard.onFireTick(level, pos);
    }

    /** A fire touching a brush pile throws embers out of the pile's top. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void drytwigs$brushPileEmbers(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState neighbour = level.getBlockState(p);
            if (neighbour.getBlock() instanceof BrushPileBlock pile) {
                pile.throwEmbers(level, p, random);
            }
        }
    }
}
