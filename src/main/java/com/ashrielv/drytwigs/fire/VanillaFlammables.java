package com.ashrielv.drytwigs.fire;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.mixin.BlockStateBaseAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Vanilla blocks that only burn with Dry Twigs installed, and the melon's parting shot. */
public final class VanillaFlammables {
    /** A burst doesn't blow out the fire that caused it. */
    private static final ExplosionDamageCalculator SPARES_FIRE = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return !state.is(BlockTags.FIRE);
        }
    };

    private VanillaFlammables() {}

    /** Base values on vanilla's own scale; the configured fire rules multiply them like any other block's. */
    public static void register() {
        // what later Minecraft versions give pale moss and its carpet
        add(Blocks.MOSS_BLOCK, 5, 100);
        add(Blocks.MOSS_CARPET, 5, 100);
        // like dry grass
        add(Blocks.COBWEB, 60, 100);
        // like planks
        add(Blocks.MELON, 5, 20);
    }

    private static void add(Block block, int spread, int burn) {
        ((FireBlock) Blocks.FIRE).setFlammable(block, spread, burn);
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            ((BlockStateBaseAccessor) state).drytwigs$setIgnitedByLava(true);
        }
    }

    /** Called once fire has consumed a block, with the fire or air that replaced it already in place. */
    public static void onBurntUp(Level level, BlockPos pos, BlockState burnt) {
        BlockFireTags.onBurntUp(level, pos, burnt);
        if (!burnt.is(Blocks.MELON)) return;
        float power = DryTwigsConfig.MELON_EXPLOSION_POWER.get().floatValue();
        if (power > 0) {
            level.explode(null, null, SPARES_FIRE, Vec3.atCenterOf(pos), power, false, Level.ExplosionInteraction.BLOCK);
        }
    }
}
