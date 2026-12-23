package com.ashrielv.drytwigs.config;

import com.ashrielv.drytwigs.fire.FireRules;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class DryTwigsConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue FIRE_ENABLED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FIRE_RULES;

    public static final ModConfigSpec.DoubleValue THORNS_DAMAGE;

    public static final ModConfigSpec.BooleanValue ALERT_ENABLED;
    public static final ModConfigSpec.IntValue ALERT_RADIUS;
    public static final ModConfigSpec.BooleanValue SNEAKING_AVOIDS_CRUNCH;
    public static final ModConfigSpec.BooleanValue NON_PLAYER_CRUNCH_ALERTS;

    public static final ModConfigSpec.BooleanValue EMBERS_ENABLED;
    public static final ModConfigSpec.DoubleValue EMBER_CHANCE;
    public static final ModConfigSpec.IntValue EMBER_MAX;
    public static final ModConfigSpec.DoubleValue EMBER_IGNITE_CHANCE;
    public static final ModConfigSpec.DoubleValue EMBER_SPEED;
    public static final ModConfigSpec.DoubleValue LIVING_WIND_STRENGTH;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Faster-burning, harder-spreading fire.").push("fire");
        FIRE_ENABLED = b.comment("Master switch for the fire rules below.")
                .define("enabled", true);
        FIRE_RULES = b.comment(
                        "Each rule is: target | dimensions | burn | spread [| tick_speed]",
                        "  target      #namespace:tag   (a block tag, e.g. #minecraft:leaves)",
                        "              @namespace       (every block from a mod, e.g. @biomesoplenty; 'namespace:*' also works)",
                        "              namespace:block  (a single block, e.g. minecraft:hay_block)",
                        "  dimensions  *  for every dimension, or a comma-separated list such as minecraft:the_nether,minecraft:overworld.",
                        "              Prefix an entry with ! to exclude it instead, e.g. !minecraft:the_end (alone it means 'everywhere except').",
                        "  burn        multiplier on how quickly the block itself is consumed by fire (its flammability).",
                        "  spread      multiplier on how strongly the block pulls fire onto the air around it (its fire spread speed).",
                        "  tick_speed  optional, default 1. Fire touching the block ticks this many times faster.",
                        "A block must already be flammable for burn/spread to matter (multiplying 0 is still 0).",
                        "If several rules match, the highest value of each multiplier wins.")
                .defineListAllowEmpty("rules",
                        List.of(
                                "#minecraft:leaves | minecraft:the_nether | 5.0 | 10.0 | 3.0",
                                "#drytwigs:tinder | * | 3.0 | 5.0 | 2.0"),
                        () -> "#minecraft:leaves | * | 2.0 | 2.0",
                        o -> o instanceof String s && FireRules.parse(s) != null);
        b.pop();

        b.push("thorns");
        THORNS_DAMAGE = b.comment("Damage dealt when a mob moves through thorns (sweet berry bushes deal 1.0).")
                .defineInRange("damage", 1.0, 0.0, 100.0);
        b.pop();

        b.push("twig_bundle");
        ALERT_ENABLED = b.comment("When a player crunches a twig bundle, alert hostile mobs to their position.")
                .define("alertHostileMobs", true);
        ALERT_RADIUS = b.comment("Radius (in blocks) of the alert.")
                .defineInRange("alertRadius", 32, 1, 128);
        SNEAKING_AVOIDS_CRUNCH = b.comment("If true, sneaking across a twig bundle does not crunch it.")
                .define("sneakingAvoidsCrunch", false);
        NON_PLAYER_CRUNCH_ALERTS = b.comment("If true, a non-player mob crunching a twig bundle sends nearby hostiles to investigate the spot.")
                .define("nonPlayerCrunchAlerts", false);
        b.pop();

        b.comment("Embers thrown by a burning brush pile. Each ember is a real (server-side) object drawn",
                "with the vanilla lava particle sprite, so where you see it land is where its fire starts.").push("brush_pile_embers");
        EMBERS_ENABLED = b.define("enabled", true);
        EMBER_CHANCE = b.comment("Chance per fire tick (about every 1.5-2s) that a burning brush pile throws embers.")
                .defineInRange("chancePerFireTick", 0.6, 0.0, 1.0);
        EMBER_MAX = b.comment("Maximum embers thrown at once.")
                .defineInRange("maxPerFireTick", 2, 1, 16);
        EMBER_IGNITE_CHANCE = b.comment("Chance an ember starts a fire where it lands (if fire can exist there). Respects doFireTick.")
                .defineInRange("igniteChance", 1.0, 0.0, 1.0);
        EMBER_SPEED = b.comment("Multiplier on how hard embers pop out of the pile.")
                .defineInRange("launchSpeed", 1.0, 0.0, 5.0);
        LIVING_WIND_STRENGTH = b.comment("With Living Wind (server edition, mod id 'livingwind') installed, how strongly its wind",
                        "pushes embers each tick. 0 disables the integration. The client-only edition can't move embers:",
                        "its wind is per-player, so the fire would start somewhere other than where some players saw the ember land.")
                .defineInRange("livingWindStrength", 0.004, 0.0, 1.0);
        b.pop();

        SPEC = b.build();
    }

    private DryTwigsConfig() {}
}
