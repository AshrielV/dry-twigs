package com.ashrielv.drytwigs.mixin;

import com.ashrielv.drytwigs.fire.SporeBlossomWard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

    /** The hook vanilla keeps its point-of-interest index up to date with; here it does the same for spore blossoms. */
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void drytwigs$indexSporeBlossoms(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        SporeBlossomWard.onBlockChanged((ServerLevel) (Object) this, pos, oldState, newState);
    }
}
