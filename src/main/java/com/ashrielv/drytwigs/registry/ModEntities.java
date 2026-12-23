package com.ashrielv.drytwigs.registry;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.entity.EmberEntity;
import com.ashrielv.drytwigs.entity.ThornShardEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, DryTwigs.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<EmberEntity>> EMBER = ENTITIES.register("ember",
            () -> EntityType.Builder.<EmberEntity>of(EmberEntity::new, MobCategory.MISC)
                    .sized(0.125F, 0.125F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build(DryTwigs.MODID + ":ember"));

    public static final DeferredHolder<EntityType<?>, EntityType<ThornShardEntity>> THORN_SHARD = ENTITIES.register("thorn_shard",
            () -> EntityType.Builder.<ThornShardEntity>of(ThornShardEntity::new, MobCategory.MISC)
                    .sized(0.15F, 0.15F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .noSave()
                    .build(DryTwigs.MODID + ":thorn_shard"));

    public static final ResourceKey<DamageType> THORNS_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, DryTwigs.id("thorns"));

    private ModEntities() {}
}
