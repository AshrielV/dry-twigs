package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.block.BrushPileBlock;
import com.ashrielv.drytwigs.block.BurstingLogBlock;
import com.ashrielv.drytwigs.block.BurstingThornsBlock;
import com.ashrielv.drytwigs.block.CrackleFlowerBlock;
import com.ashrielv.drytwigs.block.PottedCrackleFlowerBlock;
import com.ashrielv.drytwigs.block.ThornsBlock;
import com.ashrielv.drytwigs.block.TwigBundleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DryTwigs.MODID);

    public static final DeferredBlock<ThornsBlock> THORNS = BLOCKS.register("thorns", () -> new ThornsBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .replaceable()
                    .noCollission()
                    .noOcclusion()
                    .strength(0.2F)
                    .sound(ModSounds.THORNS_SOUND)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)));

    /** Looks exactly like thorns; sprays thorn shards when disturbed or broken. Silk touch only. */
    public static final DeferredBlock<BurstingThornsBlock> BURSTING_THORNS = BLOCKS.register("bursting_thorns", () -> new BurstingThornsBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .replaceable()
                    .noCollission()
                    .noOcclusion()
                    .strength(0.2F)
                    .sound(ModSounds.THORNS_SOUND)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<BurstingLogBlock> BURSTING_LOG = BLOCKS.register("bursting_log", () -> new BurstingLogBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava()));

    public static final DeferredBlock<TwigBundleBlock> TWIG_BUNDLE = BLOCKS.register("twig_bundle", () -> new TwigBundleBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(0.4F)
                    .sound(ModSounds.TWIGS_SOUND)
                    .ignitedByLava()));

    public static final DeferredBlock<BrushPileBlock> BRUSH_PILE = BLOCKS.register("brush_pile", () -> new BrushPileBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(0.5F)
                    .sound(ModSounds.TWIGS_SOUND)
                    .ignitedByLava()));

    /** Deliberately not flammable, and not ignited by lava. */
    public static final DeferredBlock<CrackleFlowerBlock> CRACKLE_FLOWER = BLOCKS.register("crackle_flower", () -> new CrackleFlowerBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .noCollission()
                    .instabreak()
                    .lightLevel(state -> 7)
                    .sound(ModSounds.TWIGS_SOUND)
                    .offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<PottedCrackleFlowerBlock> POTTED_CRACKLE_FLOWER = BLOCKS.register("potted_crackle_flower",
            () -> new PottedCrackleFlowerBlock(
                    BlockBehaviour.Properties.of()
                            .instabreak()
                            .noOcclusion()
                            .lightLevel(state -> 7)
                            .pushReaction(PushReaction.DESTROY)));

    private ModBlocks() {}
}
