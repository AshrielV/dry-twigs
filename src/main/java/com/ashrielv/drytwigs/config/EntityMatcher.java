package com.ashrielv.drytwigs.config;

import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;

/**
 * One entity selector from the config:
 * {@code *} (any), {@code hostile} (any monster), {@code #namespace:tag}, {@code @namespace} / {@code namespace:*},
 * or {@code namespace:entity}.
 */
public sealed interface EntityMatcher {
    boolean matches(Entity entity);

    record Any() implements EntityMatcher {
        public boolean matches(Entity e) {
            return true;
        }
    }

    record Hostile() implements EntityMatcher {
        public boolean matches(Entity e) {
            return e instanceof Enemy;
        }
    }

    record Tag(TagKey<EntityType<?>> tag) implements EntityMatcher {
        public boolean matches(Entity e) {
            return e.getType().is(tag);
        }
    }

    record Namespace(String namespace) implements EntityMatcher {
        public boolean matches(Entity e) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals(namespace);
        }
    }

    record Id(ResourceLocation id) implements EntityMatcher {
        public boolean matches(Entity e) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(id);
        }
    }

    @Nullable
    static EntityMatcher parse(String raw) {
        String s = raw.trim();
        try {
            if (s.equals("*")) return new Any();
            if (s.equalsIgnoreCase("hostile")) return new Hostile();
            if (s.startsWith("#")) return new Tag(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(s.substring(1))));
            String ns = s.startsWith("@") ? s.substring(1) : s.endsWith(":*") ? s.substring(0, s.length() - 2) : null;
            if (ns != null) return !ns.isEmpty() && ResourceLocation.isValidNamespace(ns) ? new Namespace(ns) : null;
            return new Id(ResourceLocation.parse(s));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
