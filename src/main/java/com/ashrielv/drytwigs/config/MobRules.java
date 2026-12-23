package com.ashrielv.drytwigs.config;

import com.ashrielv.drytwigs.DryTwigs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Entity-side config: thorn immunity and "burning mobs set the ground alight" rules, cached per type. */
public final class MobRules {
    /** target | dimensions | chance-per-tick */
    public record FireRule(EntityMatcher target, @Nullable Set<ResourceLocation> include, Set<ResourceLocation> exclude, double chance) {
        boolean appliesIn(ResourceLocation dim) {
            return !exclude.contains(dim) && (include == null || include.contains(dim));
        }
    }

    private static volatile List<EntityMatcher> thornImmune;
    private static volatile List<FireRule> fireRules;
    private static final Map<EntityType<?>, Boolean> IMMUNE_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Map<EntityType<?>, Double>> FIRE_CACHE = new ConcurrentHashMap<>();

    private MobRules() {}

    @Nullable
    public static FireRule parseFireRule(String line) {
        try {
            String[] parts = line.split("\\|");
            if (parts.length != 3) return null;
            EntityMatcher target = EntityMatcher.parse(parts[0]);
            if (target == null) return null;
            Set<ResourceLocation> include = new HashSet<>();
            Set<ResourceLocation> exclude = new HashSet<>();
            boolean all = false;
            for (String d : parts[1].split(",")) {
                d = d.trim();
                if (d.isEmpty()) continue;
                if (d.equals("*")) all = true;
                else if (d.startsWith("!")) exclude.add(ResourceLocation.parse(d.substring(1).trim()));
                else include.add(ResourceLocation.parse(d));
            }
            if (!all && include.isEmpty() && exclude.isEmpty()) return null;
            double chance = Double.parseDouble(parts[2].trim());
            if (chance < 0 || chance > 1) return null;
            return new FireRule(target, (all || include.isEmpty()) ? null : include, exclude, chance);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void reload() {
        List<EntityMatcher> immune = new ArrayList<>();
        for (String s : DryTwigsConfig.THORNS_IMMUNE.get()) {
            EntityMatcher m = EntityMatcher.parse(s);
            if (m == null) DryTwigs.LOGGER.warn("Ignoring malformed Dry Twigs thorn-immune entry: '{}'", s);
            else immune.add(m);
        }
        List<FireRule> rules = new ArrayList<>();
        for (String s : DryTwigsConfig.MOB_FIRE_RULES.get()) {
            FireRule r = parseFireRule(s);
            if (r == null) DryTwigs.LOGGER.warn("Ignoring malformed Dry Twigs burning-mob rule: '{}'", s);
            else rules.add(r);
        }
        thornImmune = List.copyOf(immune);
        fireRules = List.copyOf(rules);
        invalidate();
    }

    public static void invalidate() {
        IMMUNE_CACHE.clear();
        FIRE_CACHE.clear();
    }

    private static boolean ready() {
        if (!DryTwigsConfig.SPEC.isLoaded()) return false;
        if (thornImmune == null || fireRules == null) reload();
        return true;
    }

    /** True if thorns (and thorn shards) should not hurt or slow this entity. */
    public static boolean isThornImmune(Entity entity) {
        if (!ready()) return false;
        return IMMUNE_CACHE.computeIfAbsent(entity.getType(), t -> {
            for (EntityMatcher m : thornImmune) if (m.matches(entity)) return true;
            return false;
        });
    }

    /** Per-tick chance that this burning mob sets the ground under it alight, in its current dimension. */
    public static double groundFireChance(Entity entity) {
        if (!ready() || !DryTwigsConfig.MOB_FIRE_ENABLED.get()) return 0;
        Level level = entity.level();
        return FIRE_CACHE.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(entity.getType(), t -> {
                    ResourceLocation dim = level.dimension().location();
                    double best = 0;
                    for (FireRule r : fireRules) {
                        if (r.appliesIn(dim) && r.target.matches(entity)) best = Math.max(best, r.chance);
                    }
                    return best;
                });
    }
}
