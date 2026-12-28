package com.ashrielv.drytwigs;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.config.MobRules;
import com.ashrielv.drytwigs.event.BurningMobGroundFire;
import com.ashrielv.drytwigs.registry.ModBlockEntities;
import com.ashrielv.drytwigs.registry.ModParticles;
import com.ashrielv.drytwigs.fire.BlockFireTags;
import com.ashrielv.drytwigs.fire.FireRules;
import com.ashrielv.drytwigs.fire.SporeBlossomWard;
import com.ashrielv.drytwigs.fire.VanillaFlammables;
import com.ashrielv.drytwigs.registry.ModBlocks;
import com.ashrielv.drytwigs.registry.ModEntities;
import com.ashrielv.drytwigs.registry.ModItems;
import com.ashrielv.drytwigs.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.slf4j.Logger;

@Mod(DryTwigs.MODID)
public final class DryTwigs {
    public static final String MODID = "drytwigs";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DryTwigs(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModParticles.PARTICLES.register(modBus);

        container.registerConfig(ModConfig.Type.COMMON, DryTwigsConfig.SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, e -> onConfig(e.getConfig()));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> onConfig(e.getConfig()));
        modBus.addListener(DryTwigs::addCreative);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            ((FlowerPotBlock) Blocks.FLOWER_POT).addPlant(ModBlocks.CRACKLE_FLOWER.getId(), ModBlocks.POTTED_CRACKLE_FLOWER);
            VanillaFlammables.register();
        }));

        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> {
            FireRules.invalidate();
            MobRules.invalidate();
        });
        NeoForge.EVENT_BUS.addListener(BlockFireTags::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(BurningMobGroundFire::onEntityTick);
        NeoForge.EVENT_BUS.addListener(SporeBlossomWard::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(SporeBlossomWard::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(SporeBlossomWard::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SporeBlossomWard::onLevelTick);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static void onConfig(ModConfig config) {
        if (config.getSpec() == DryTwigsConfig.SPEC) {
            FireRules.reload();
            MobRules.reload();
        }
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModItems.THORNS.get());
            event.accept(ModItems.BURSTING_THORNS.get());
            event.accept(ModItems.BURSTING_LOG.get());
            event.accept(ModItems.TWIG_BUNDLE.get());
            event.accept(ModItems.BRUSH_PILE.get());
            event.accept(ModItems.CRACKLE_FLOWER.get());
        }
    }
}
