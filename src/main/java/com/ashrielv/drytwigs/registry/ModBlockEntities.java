package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.block.LeafyTwigBundleBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DryTwigs.MODID);

    /** Only exists on twig bundles that have been dressed with leaves; remembers which leaves. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LeafyTwigBundleBlockEntity>> LEAFY_TWIG_BUNDLE =
            BLOCK_ENTITIES.register("leafy_twig_bundle",
                    () -> BlockEntityType.Builder.of(LeafyTwigBundleBlockEntity::new, ModBlocks.TWIG_BUNDLE.get()).build(null));

    private ModBlockEntities() {}
}
