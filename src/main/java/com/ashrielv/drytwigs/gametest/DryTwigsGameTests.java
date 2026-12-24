package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.block.TwigBundleBlock;
import com.ashrielv.drytwigs.entity.EmberEntity;
import com.ashrielv.drytwigs.fire.FireRules;
import com.ashrielv.drytwigs.registry.ModBlocks;
import com.ashrielv.drytwigs.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run with {@code ./gradlew runGameTestServer}. Only registered when the drytwigs test namespace is enabled. */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigsGameTests {
    private static final String PLATFORM = "platform";

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void twigBundleCrunchesWhenWalkedOn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        helper.setBlock(pos, ModBlocks.TWIG_BUNDLE.get());
        helper.spawn(EntityType.PIG, new Vec3(4.5, 2.5, 4.5));
        helper.succeedWhen(() -> helper.assertBlockProperty(pos, TwigBundleBlock.CRUNCHED, true));
    }

    @GameTest(template = PLATFORM)
    public static void crunchAlertsHostilesToPlayer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        helper.setBlock(pos, ModBlocks.TWIG_BUNDLE.get());
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 1.5));
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(7.5, 1, 7.5)); // not hostile, must stay calm
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.5, 4.5));
        player.setPos(at.x, at.y, at.z);
        BlockPos abs = helper.absolutePos(pos);
        TwigBundleBlock.crunch(helper.getLevel(), abs, helper.getLevel().getBlockState(abs), player);
        helper.assertBlockProperty(pos, TwigBundleBlock.CRUNCHED, true);
        helper.assertTrue(zombie.getTarget() == player, "zombie should be targeting the player after the crunch");
        helper.assertTrue(pig.getTarget() == null, "pig should not be alerted");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void thornsPrickOnlyNearTheirFace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        BlockState thorns = ModBlocks.THORNS.get().defaultBlockState().setValue(MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.NORTH), true);
        helper.setBlock(pos, thorns);
        BlockPos abs = helper.absolutePos(pos);
        ServerLevel level = helper.getLevel();

        Pig near = helper.spawn(EntityType.PIG, new Vec3(4.5, 1, 4.3));
        near.xOld = near.getX() - 0.2;
        level.getBlockState(abs).entityInside(level, abs, near);
        helper.assertTrue(near.getHealth() < near.getMaxHealth(), "pig brushing the thorns should be hurt");
        helper.assertTrue(near.getLastDamageSource() != null
                && near.getLastDamageSource().is(ModEntities.THORNS_DAMAGE), "damage should be drytwigs:thorns");

        Pig far = helper.spawn(EntityType.PIG, new Vec3(4.5, 1, 4.95));
        far.xOld = far.getX() - 0.2;
        level.getBlockState(abs).entityInside(level, abs, far);
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "pig on the far side of the block should be unharmed");
        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void emberStartsFireWhereItLands(GameTestHelper helper) {
        // GameTestServer turns doFireTick off; embers deliberately respect it, so switch it on here.
        helper.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, helper.getLevel().getServer());
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        Vec3 start = helper.absoluteVec(new Vec3(4.5, 4.5, 4.5));
        EmberEntity ember = new EmberEntity(helper.getLevel(), start.x, start.y, start.z, 0, 0.1, 0);
        helper.getLevel().addFreshEntity(ember);
        helper.succeedWhenBlockPresent(Blocks.FIRE, new BlockPos(4, 2, 4));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void burningBrushPileThrowsEmbers(GameTestHelper helper) {
        BlockPos pile = new BlockPos(4, 1, 4);
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16);
        helper.succeedWhen(() -> {
            // About 1 pile in 20 burns away before it throws anything, so keep the blaze going.
            if (!helper.getBlockState(pile).is(ModBlocks.BRUSH_PILE.get())) helper.setBlock(pile, ModBlocks.BRUSH_PILE.get());
            if (!helper.getBlockState(pile.above()).is(Blocks.FIRE)) helper.setBlock(pile.above(), Blocks.FIRE);
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(EmberEntity.class, area).isEmpty(), "no ember thrown yet");
        });
    }

    @GameTest(template = PLATFORM)
    public static void fireRulesMatchConfig(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        FireRules.Boost twig = FireRules.boost(overworld, ModBlocks.TWIG_BUNDLE.get().defaultBlockState());
        helper.assertTrue(twig.burn() == 3.0 && twig.spread() == 5.0 && twig.tick() == 2.0, "twig bundle boost " + twig);
        FireRules.Boost thorns = FireRules.boost(overworld, ModBlocks.THORNS.get().defaultBlockState());
        helper.assertTrue(thorns.burn() == 3.0, "thorns boost " + thorns);
        FireRules.Boost pile = FireRules.boost(overworld, ModBlocks.BRUSH_PILE.get().defaultBlockState());
        helper.assertTrue(pile == FireRules.Boost.NONE, "brush pile is not tinder by default " + pile);
        FireRules.Boost leavesHere = FireRules.boost(overworld, Blocks.OAK_LEAVES.defaultBlockState());
        helper.assertTrue(leavesHere == FireRules.Boost.NONE, "leaves only boosted in the nether, got " + leavesHere);

        BlockPos fire = new BlockPos(2, 2, 2);
        helper.setBlock(fire.below(), ModBlocks.TWIG_BUNDLE.get());
        int delay = FireRules.boostTickDelay(overworld, helper.absolutePos(fire), 36);
        helper.assertTrue(delay == 18, "fire beside a twig bundle should tick twice as often, delay " + delay);

        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        if (nether != null) {
            FireRules.Boost leavesNether = FireRules.boost(nether, Blocks.OAK_LEAVES.defaultBlockState());
            helper.assertTrue(leavesNether.burn() == 5.0 && leavesNether.spread() == 10.0 && leavesNether.tick() == 3.0,
                    "nether leaves boost " + leavesNether);
            helper.assertTrue(FireRules.boostFlammability(nether, Blocks.OAK_LEAVES.defaultBlockState(), 60) == 300, "60 x 5");
        }

        ResourceLocation end = ResourceLocation.withDefaultNamespace("the_end");
        FireRules.Rule ns = FireRules.parse("@minecraft | !minecraft:the_end | 2 | 2");
        helper.assertTrue(ns != null && ns.include() == null && ns.exclude().contains(end), "namespace/exclusion rule " + ns);
        FireRules.Rule star = FireRules.parse("minecraft:* | * | 1.5 | 1.5 | 4");
        helper.assertTrue(star != null && star.target() instanceof FireRules.NamespaceTarget && star.tick() == 4, "ns:* rule " + star);
        helper.assertTrue(FireRules.parse("#minecraft:leaves | | 2 | 2") == null, "empty dimension list must be rejected");
        helper.assertTrue(FireRules.parse("not a rule") == null, "garbage must be rejected");
        helper.succeed();
    }
}
