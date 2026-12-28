package com.ashrielv.drytwigs.fire;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.mixin.BlockStateBaseAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/** What data packs can do to any block with a tag: make it burn, make it shatter in a fire. Both tags are empty by default. */
public final class BlockFireTags {
    /** These catch fire and burn like planks. A block that burns already keeps its own speed. */
    public static final TagKey<Block> FLAMMABLE = TagKey.create(Registries.BLOCK, DryTwigs.id("flammable"));
    /** These shatter once fire has eaten them or a block beside them, and drop nothing. Broken in any other way they are as ever. */
    public static final TagKey<Block> SHATTERS = TagKey.create(Registries.BLOCK, DryTwigs.id("shatters"));

    /** Vanilla's values for planks. */
    private static final int SPREAD = 5, BURN = 20;

    /** The blocks that burn only because of the tag, and their states that lava did not light before. */
    private static final List<Block> MADE_FLAMMABLE = new ArrayList<>();
    private static final List<BlockState> LIT_BY_LAVA = new ArrayList<>();

    private BlockFireTags() {}

    /** Vanilla keeps what burns in a table of its own, so it is brought in line with the tag each time tags are read. */
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (!event.shouldUpdateStaticData()) return; // the server of this game has done it already
        FireBlock fire = (FireBlock) Blocks.FIRE;
        MADE_FLAMMABLE.forEach(block -> fire.setFlammable(block, 0, 0));
        MADE_FLAMMABLE.clear();
        LIT_BY_LAVA.forEach(state -> ((BlockStateBaseAccessor) state).drytwigs$setIgnitedByLava(false));
        LIT_BY_LAVA.clear();
        for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(FLAMMABLE)) {
            Block block = holder.value();
            BlockState usual = block.defaultBlockState();
            if (usual.isAir() || fire.getBurnOdds(usual) > 0 || fire.getIgniteOdds(usual) > 0) continue;
            fire.setFlammable(block, SPREAD, BURN);
            MADE_FLAMMABLE.add(block);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (state.ignitedByLava()) continue;
                ((BlockStateBaseAccessor) state).drytwigs$setIgnitedByLava(true);
                LIT_BY_LAVA.add(state);
            }
        }
    }

    /** Called once fire has consumed a block. If it is one that shatters it does, and so does every such block beside it. */
    static void onBurntUp(Level level, BlockPos pos, BlockState burnt) {
        if (burnt.is(SHATTERS)) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(burnt));
            crack(level, pos);
        }
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && level.getBlockState(beside).is(SHATTERS) && level.destroyBlock(beside, false)) crack(level, beside);
        }
    }

    private static void crack(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
    }
}
