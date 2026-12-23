package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.item.CrackleFlowerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DryTwigs.MODID);

    public static final DeferredItem<BlockItem> THORNS = ITEMS.registerSimpleBlockItem(ModBlocks.THORNS);
    public static final DeferredItem<BlockItem> BURSTING_THORNS = ITEMS.registerSimpleBlockItem(ModBlocks.BURSTING_THORNS);
    public static final DeferredItem<BlockItem> BURSTING_LOG = ITEMS.registerSimpleBlockItem(ModBlocks.BURSTING_LOG);
    public static final DeferredItem<BlockItem> TWIG_BUNDLE = ITEMS.registerSimpleBlockItem(ModBlocks.TWIG_BUNDLE);
    public static final DeferredItem<BlockItem> BRUSH_PILE = ITEMS.registerSimpleBlockItem(ModBlocks.BRUSH_PILE);

    /** Fire resistant like the block, so a dropped flower survives fire. The item itself makes an exception for lava. */
    public static final DeferredItem<CrackleFlowerItem> CRACKLE_FLOWER = ITEMS.register("crackle_flower",
            () -> new CrackleFlowerItem(ModBlocks.CRACKLE_FLOWER.get(), new Item.Properties().fireResistant()));

    private ModItems() {}
}
