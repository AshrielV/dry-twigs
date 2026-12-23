package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, DryTwigs.MODID);

    /** The twig crunch: two recorded variants, picked at random by sounds.json. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TWIG_CRUNCH = SOUNDS.register("block.twigs.crunch",
            () -> SoundEvent.createVariableRangeEvent(DryTwigs.id("block.twigs.crunch")));

    /** Bursting log: three spliced fire bursts. */
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_BURST = SOUNDS.register("block.bursting_log.burst",
            () -> SoundEvent.createVariableRangeEvent(DryTwigs.id("block.bursting_log.burst")));

    public static final SoundType TWIGS_SOUND = new DeferredSoundType(1.0F, 1.0F,
            TWIG_CRUNCH,
            () -> SoundEvents.MANGROVE_ROOTS_STEP,
            () -> SoundEvents.MANGROVE_ROOTS_PLACE,
            () -> SoundEvents.MANGROVE_ROOTS_HIT,
            () -> SoundEvents.MANGROVE_ROOTS_FALL);

    public static final SoundType THORNS_SOUND = new DeferredSoundType(1.0F, 1.2F,
            TWIG_CRUNCH,
            () -> SoundEvents.VINE_STEP,
            () -> SoundEvents.VINE_PLACE,
            () -> SoundEvents.VINE_HIT,
            () -> SoundEvents.VINE_FALL);

    private ModSounds() {}
}
