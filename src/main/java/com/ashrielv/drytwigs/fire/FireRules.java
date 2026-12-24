package com.ashrielv.drytwigs.fire;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.config.DryTwigsConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Parses the configured fire rules and answers "how much faster does this block burn here?".
 * Results are cached per dimension and block; the cache is dropped on config reload and tag reload.
 */
public final class FireRules {
    public record Boost(double burn, double spread, double tick) {
        public static final Boost NONE = new Boost(1, 1, 1);

        Boost max(Rule r) {
            return new Boost(Math.max(burn, r.burn), Math.max(spread, r.spread), Math.max(tick, r.tick));
        }
    }

    public sealed interface Target permits TagTarget, NamespaceTarget, BlockTarget {
        boolean matches(Block block);
    }

    public record TagTarget(TagKey<Block> tag) implements Target {
        public boolean matches(Block block) {
            return block.builtInRegistryHolder().is(tag);
        }
    }

    public record NamespaceTarget(String namespace) implements Target {
        public boolean matches(Block block) {
            return BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(namespace);
        }
    }

    public record BlockTarget(ResourceLocation id) implements Target {
        public boolean matches(Block block) {
            return BuiltInRegistries.BLOCK.getKey(block).equals(id);
        }
    }

    /** {@code include == null} means "every dimension" (minus {@code exclude}). */
    public record Rule(Target target, @Nullable Set<ResourceLocation> include, Set<ResourceLocation> exclude,
                       double burn, double spread, double tick) {
        boolean appliesIn(ResourceLocation dim) {
            return !exclude.contains(dim) && (include == null || include.contains(dim));
        }
    }

    private static volatile List<Rule> rules;
    private static final Map<ResourceKey<Level>, Map<Block, Boost>> CACHE = new ConcurrentHashMap<>();

    private FireRules() {}

    /** Parses one rule line, or returns null if it is malformed. */
    @Nullable
    public static Rule parse(String line) {
        try {
            String[] parts = line.split("\\|");
            if (parts.length < 4 || parts.length > 5) return null;
            Target target = parseTarget(parts[0].trim());
            if (target == null) return null;

            Set<ResourceLocation> include = new HashSet<>();
            Set<ResourceLocation> exclude = new HashSet<>();
            boolean all = false;
            for (String d : parts[1].split(",")) {
                d = d.trim();
                if (d.isEmpty()) continue;
                if (d.equals("*")) {
                    all = true;
                } else if (d.startsWith("!")) {
                    exclude.add(ResourceLocation.parse(d.substring(1).trim()));
                } else {
                    include.add(ResourceLocation.parse(d));
                }
            }
            if (!all && include.isEmpty() && exclude.isEmpty()) return null;
            double burn = Double.parseDouble(parts[2].trim());
            double spread = Double.parseDouble(parts[3].trim());
            double tick = parts.length == 5 ? Double.parseDouble(parts[4].trim()) : 1.0;
            if (burn < 0 || spread < 0 || tick <= 0) return null;
            return new Rule(target, (all || include.isEmpty()) ? null : include, exclude, burn, spread, tick);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private static Target parseTarget(String s) {
        if (s.startsWith("#")) {
            return new TagTarget(TagKey.create(Registries.BLOCK, ResourceLocation.parse(s.substring(1))));
        }
        if (s.startsWith("@")) {
            String ns = s.substring(1);
            return ResourceLocation.isValidNamespace(ns) && !ns.isEmpty() ? new NamespaceTarget(ns) : null;
        }
        if (s.endsWith(":*")) {
            String ns = s.substring(0, s.length() - 2);
            return ResourceLocation.isValidNamespace(ns) && !ns.isEmpty() ? new NamespaceTarget(ns) : null;
        }
        return new BlockTarget(ResourceLocation.parse(s));
    }

    public static void reload() {
        List<Rule> parsed = new ArrayList<>();
        for (String line : DryTwigsConfig.FIRE_RULES.get()) {
            Rule r = parse(line);
            if (r == null) {
                DryTwigs.LOGGER.warn("Ignoring malformed Dry Twigs fire rule: '{}'", line);
            } else {
                parsed.add(r);
            }
        }
        rules = List.copyOf(parsed);
        invalidate();
    }

    public static void invalidate() {
        CACHE.clear();
    }

    public static Boost boost(BlockGetter getter, BlockState state) {
        if (!(getter instanceof Level level) || !DryTwigsConfig.SPEC.isLoaded() || !DryTwigsConfig.FIRE_ENABLED.get()) {
            return Boost.NONE;
        }
        List<Rule> current = rules;
        if (current == null) {
            reload();
            current = rules;
        }
        if (current.isEmpty()) return Boost.NONE;
        Map<Block, Boost> perDim = CACHE.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        Block block = state.getBlock();
        Boost cached = perDim.get(block);
        if (cached != null) return cached;
        ResourceLocation dim = level.dimension().location();
        Boost b = Boost.NONE;
        for (Rule r : current) {
            if (r.appliesIn(dim) && r.target.matches(block)) {
                // the first match replaces the neutral 1s, so that multipliers below 1 count too
                b = b == Boost.NONE ? new Boost(r.burn, r.spread, r.tick) : b.max(r);
            }
        }
        perDim.put(block, b);
        return b;
    }

    public static int boostFlammability(BlockGetter level, BlockState state, int base) {
        if (base <= 0) return base;
        double m = boost(level, state).burn();
        return m == 1.0 ? base : (int) Math.min(Integer.MAX_VALUE / 4, Math.round(base * m));
    }

    public static int boostSpreadSpeed(BlockGetter level, BlockState state, int base) {
        if (base <= 0) return base;
        double m = boost(level, state).spread();
        return m == 1.0 ? base : (int) Math.min(Integer.MAX_VALUE / 4, Math.round(base * m));
    }

    /** Divides the fire's next-tick delay by the strongest tick_speed among the neighbours that have a rule. */
    public static int boostTickDelay(Level level, BlockPos firePos, int delay) {
        double fastest = 0;
        for (Direction d : Direction.values()) {
            BlockPos p = firePos.relative(d);
            if (!level.isLoaded(p)) continue;
            Boost b = boost(level, level.getBlockState(p));
            if (b != Boost.NONE) fastest = Math.max(fastest, b.tick());
        }
        return fastest == 0 || fastest == 1.0 ? delay : Math.max(1, (int) Math.round(delay / fastest));
    }
}
