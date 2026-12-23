package com.ashrielv.drytwigs.client;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.registry.ModBlockEntities;
import com.ashrielv.drytwigs.registry.ModEntities;
import com.ashrielv.drytwigs.registry.ModParticles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = DryTwigs.MODID, dist = Dist.CLIENT)
public final class DryTwigsClient {
    public DryTwigsClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(ModEntities.EMBER.get(), EmberRenderer::new);
            e.registerEntityRenderer(ModEntities.THORN_SHARD.get(), ThornShardRenderer::new);
            e.registerBlockEntityRenderer(ModBlockEntities.LEAFY_TWIG_BUNDLE.get(), LeafyTwigBundleRenderer::new);
        });
        modBus.addListener(RegisterParticleProvidersEvent.class, e -> {
            e.registerSpriteSet(ModParticles.GREEN_DRIP.get(), GreenDripParticle.Provider::new);
            e.registerSpriteSet(ModParticles.CRACKLE_ASH.get(), CrackleAshParticle.Provider::new);
        });
    }
}
