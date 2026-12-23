package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, DryTwigs.MODID);

    /** The slow green drip that gives bursting thorns away. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GREEN_DRIP =
            PARTICLES.register("green_drip", () -> new SimpleParticleType(false));

    /** The flecks of white ash that drift off crackle flowers. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CRACKLE_ASH =
            PARTICLES.register("crackle_ash", () -> new SimpleParticleType(false));

    private ModParticles() {}
}
