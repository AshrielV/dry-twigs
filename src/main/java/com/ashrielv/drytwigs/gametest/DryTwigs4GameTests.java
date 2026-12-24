package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.fire.FireRules;
import com.ashrielv.drytwigs.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Vanilla blocks made flammable, and fire speeds coming from the config. Every test here lights, ticks and clears its
 * fires within a single game tick, high above the platforms, so no other test ever sees them.
 */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigs4GameTests {
    private static final String PLATFORM = "platform";
    private static final List<Block> NEWLY_FLAMMABLE = List.of(Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.MELON, Blocks.COBWEB);
    /** Fire is random, so each block goes through it this many times. */
    private static final int ROUNDS = 25;

    /** Real fire ticks consume each block, and only the melon goes bang. */
    @GameTest(template = PLATFORM)
    public static void mossMelonsAndCobwebsBurn(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 55, 4));
        for (Block block : NEWLY_FLAMMABLE) {
            BlockState state = block.defaultBlockState();
            for (Direction side : Direction.values()) {
                helper.assertTrue(state.isFlammable(level, pos, side) && state.getFireSpreadSpeed(level, pos, side) > 0, block + " should be flammable");
            }
            for (int round = 0; round < ROUNDS; round++) {
                level.setBlock(pos.below(), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                List<Explosion> blasts = recordBlasts(() -> burnUp(helper, level, pos, block));
                helper.assertTrue(blasts.size() == (block == Blocks.MELON ? 1 : 0), block + " burnt up with " + blasts.size() + " explosions");
                clear(level, pos);
            }
        }
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void lavaLightsMossMelonsAndCobwebs(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos lava = helper.absolutePos(new BlockPos(4, 55, 4));
        for (Block block : NEWLY_FLAMMABLE) {
            for (int round = 0; round < ROUNDS; round++) {
                BlockPos target = lava.offset(0, 2, -1);
                level.setBlock(lava, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(target.below(), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(target, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean lit = false;
                for (int i = 0; i < 2000 && !lit; i++) {
                    level.getFluidState(lava).randomTick(level, lava, level.random);
                    lit = Direction.stream().anyMatch(side -> level.getBlockState(target.relative(side)).is(Blocks.FIRE));
                }
                boolean intact = level.getBlockState(target).is(block);
                clear(level, lava);
                helper.assertTrue(lit && intact, "lava should set fire to " + block + ", lit " + lit + ", block still there " + intact);
            }
        }
        helper.succeed();
    }

    /** Enough to hurt and to break soft blocks, but not stone, and it leaves the fire burning. */
    @GameTest(template = PLATFORM)
    public static void burningMelonExplodesWeakly(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 95, 4));
        level.setBlock(pos.west(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        Cow cow = EntityType.COW.create(level);
        cow.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.0, 0, 0);
        level.addFreshEntity(cow);

        List<Explosion> blasts = recordBlasts(() -> burnUp(helper, level, pos, Blocks.MELON));
        helper.assertTrue(blasts.size() == 1 && blasts.getFirst().radius() == 1.0F, "one explosion of power 1, got " + blasts.size());
        helper.assertTrue(cow.isAlive() && cow.getHealth() < cow.getMaxHealth(), "a cow beside it should be hurt, not killed: " + cow.getHealth());
        helper.assertTrue(level.getBlockState(pos.west()).is(Blocks.STONE), "stone should hold");
        helper.assertTrue(level.getBlockState(pos.below()).isAir(), "dirt should break");
        helper.assertTrue(level.getBlockState(pos.east()).is(Blocks.FIRE), "the burst should not blow out the fire");
        clear(level, pos);

        double power = DryTwigsConfig.MELON_EXPLOSION_POWER.get();
        try {
            DryTwigsConfig.MELON_EXPLOSION_POWER.set(0.0);
            helper.assertTrue(recordBlasts(() -> burnUp(helper, level, pos, Blocks.MELON)).isEmpty(), "power 0 should mean no explosion");
        } finally {
            DryTwigsConfig.MELON_EXPLOSION_POWER.set(power);
        }
        clear(level, pos);
        cow.discard();
        helper.succeed();
    }

    /** The rapid burn of thorns and twig bundles is only the default fire rule; the config can remove it or slow them down. */
    @GameTest(template = PLATFORM)
    public static void tinderSpeedComesFromConfig(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 135, 4));
        List<Block> tinder = List.of(ModBlocks.TWIG_BUNDLE.get(), ModBlocks.THORNS.get(), ModBlocks.BURSTING_THORNS.get());
        List<? extends String> rules = DryTwigsConfig.FIRE_RULES.get();
        helper.assertTrue(rules.equals(DryTwigsConfig.FIRE_RULES.getDefault()), "this test needs the default rules, got " + rules);
        try {
            helper.assertTrue(consumedByOneFireTick(level, pos) == 200, "default rule: gone after a single fire tick");

            setRules(List.of());
            for (Block block : tinder) {
                helper.assertTrue(FireRules.boost(level, block.defaultBlockState()) == FireRules.Boost.NONE, "no rules, no boost for " + block);
            }
            helper.assertTrue(delayBesideBundle(level, pos) == 36, "no rules: fire ticks at the normal rate");
            int plain = consumedByOneFireTick(level, pos);
            helper.assertTrue(plain > 30 && plain < 110, "no rules: about a third, like vines and grass, got " + plain + " of 200");

            setRules(List.of("#drytwigs:tinder | * | 0.1 | 0.5 | 0.5"));
            for (Block block : tinder) {
                helper.assertTrue(FireRules.boost(level, block.defaultBlockState()).equals(new FireRules.Boost(0.1, 0.5, 0.5)), "slowed down " + block);
            }
            helper.assertTrue(delayBesideBundle(level, pos) == 72, "tick_speed 0.5: fire ticks half as often");
            int slow = consumedByOneFireTick(level, pos);
            helper.assertTrue(slow < 25, "burn 0.1: about 1 in 30, got " + slow + " of 200");
        } finally {
            setRules(rules);
        }
        helper.assertTrue(FireRules.boost(level, tinder.getFirst().defaultBlockState()).burn() == 3.0, "default rules restored");
        helper.succeed();
    }

    private static void setRules(List<? extends String> rules) {
        DryTwigsConfig.FIRE_RULES.set(rules);
        FireRules.reload();
    }

    private static int delayBesideBundle(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.TWIG_BUNDLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        int delay = FireRules.boostTickDelay(level, pos.east(), 36);
        clear(level, pos);
        return delay;
    }

    /** How many of 200 twig bundles a single tick of a fire beside them consumes. */
    private static int consumedByOneFireTick(ServerLevel level, BlockPos pos) {
        int consumed = 0;
        for (int i = 0; i < 200; i++) {
            level.setBlock(pos, ModBlocks.TWIG_BUNDLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            tickFireBeside(level, pos);
            if (!level.getBlockState(pos).is(ModBlocks.TWIG_BUNDLE.get())) consumed++;
            clear(level, pos);
        }
        return consumed;
    }

    private static void burnUp(GameTestHelper helper, ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        lightBeside(level, pos);
        helper.assertTrue(level.getBlockState(pos).is(block), block + " must still be there when the burning starts");
        for (int i = 0; i < 2000 && level.getBlockState(pos).is(block); i++) tickFireBeside(level, pos);
        helper.assertFalse(level.getBlockState(pos).is(block), block + " never burnt up");
    }

    private static void tickFireBeside(ServerLevel level, BlockPos pos) {
        lightBeside(level, pos);
        level.getBlockState(pos.east()).tick(level, pos.east(), level.random);
    }

    private static void lightBeside(ServerLevel level, BlockPos pos) {
        BlockPos fire = pos.east();
        if (!level.getBlockState(fire).is(Blocks.FIRE)) {
            level.setBlock(fire.below(), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static List<Explosion> recordBlasts(Runnable action) {
        List<Explosion> blasts = new ArrayList<>();
        Consumer<ExplosionEvent.Detonate> listener = e -> blasts.add(e.getExplosion());
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, listener);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return blasts;
    }

    private static ServerLevel fireTicking(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        return level;
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 6, 3))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
