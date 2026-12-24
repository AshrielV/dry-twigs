package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.block.LeafyTwigBundleBlockEntity;
import com.ashrielv.drytwigs.block.BurstingThornsBlock;
import com.ashrielv.drytwigs.block.TwigBundleBlock;
import com.ashrielv.drytwigs.config.MobRules;
import com.ashrielv.drytwigs.entity.EmberEntity;
import com.ashrielv.drytwigs.entity.ThornShardEntity;
import com.ashrielv.drytwigs.registry.ModBlocks;
import com.ashrielv.drytwigs.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests for the second feature batch. */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigs2GameTests {
    private static final String PLATFORM = "platform";

    private static BlockState thornsOn(Block block, Direction face) {
        return block.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(face), true);
    }

    @GameTest(template = PLATFORM)
    public static void sneakersAndArthropodsTreadQuietly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4);
        helper.setBlock(rel, ModBlocks.TWIG_BUNDLE.get());
        BlockPos pos = helper.absolutePos(rel);

        Player sneaker = helper.makeMockPlayer(GameType.SURVIVAL);
        sneaker.setShiftKeyDown(true);
        level.getBlockState(pos).getBlock().stepOn(level, pos, level.getBlockState(pos), sneaker);
        helper.assertBlockProperty(rel, TwigBundleBlock.CRUNCHED, false);

        Spider spider = helper.spawn(EntityType.SPIDER, new Vec3(1.5, 1, 1.5));
        level.getBlockState(pos).getBlock().stepOn(level, pos, level.getBlockState(pos), spider);
        helper.assertBlockProperty(rel, TwigBundleBlock.CRUNCHED, false);

        Player walker = helper.makeMockPlayer(GameType.SURVIVAL);
        level.getBlockState(pos).getBlock().stepOn(level, pos, level.getBlockState(pos), walker);
        helper.assertBlockProperty(rel, TwigBundleBlock.CRUNCHED, true);
        helper.assertTrue(level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(), "crunched bundle should be walk-through");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void leavesDisguiseBundleUntilItCollapses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4);
        helper.setBlock(rel, ModBlocks.TWIG_BUNDLE.get());
        BlockPos pos = helper.absolutePos(rel);
        BlockState plain = level.getBlockState(pos);
        helper.assertTrue(plain.getBlockPathType(level, pos, null) == PathType.DAMAGE_FIRE, "mobs should avoid a bare bundle like magma");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack leaves = new ItemStack(Items.BIRCH_LEAVES, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, leaves);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        plain.useItemOn(leaves, level, player, InteractionHand.MAIN_HAND, hit);

        helper.assertBlockProperty(rel, TwigBundleBlock.LEAFY, true);
        helper.assertTrue(level.getBlockEntity(pos) instanceof LeafyTwigBundleBlockEntity be
                && be.getLeavesState().is(Blocks.BIRCH_LEAVES), "block entity should remember birch leaves");
        helper.assertTrue(leaves.getCount() == 1, "one leaves block should be used up");
        helper.assertTrue(level.getBlockState(pos).getBlockPathType(level, pos, null) == null, "disguised bundle should not be avoided");

        TwigBundleBlock.crunch(level, pos, level.getBlockState(pos), player);
        helper.assertBlockProperty(rel, TwigBundleBlock.CRUNCHED, true);
        helper.assertBlockProperty(rel, TwigBundleBlock.LEAFY, false);
        helper.assertTrue(level.getBlockEntity(pos) == null, "leaves should be gone after the collapse");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void thornsSpareSpidersAndDontKnockBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4);
        helper.setBlock(rel, thornsOn(ModBlocks.THORNS.get(), Direction.NORTH));
        BlockPos pos = helper.absolutePos(rel);
        helper.assertTrue(level.getBlockState(pos).getBlockPathType(level, pos, null) == PathType.DANGER_OTHER, "mobs should avoid thorns");

        Spider spider = helper.spawn(EntityType.SPIDER, new Vec3(4.5, 1, 4.3));
        spider.xOld = spider.getX() - 0.2;
        level.getBlockState(pos).entityInside(level, pos, spider);
        helper.assertTrue(spider.getHealth() == spider.getMaxHealth(), "spiders are immune to thorns");

        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, 1, 4.3));
        pig.setDeltaMovement(Vec3.ZERO);
        pig.xOld = pig.getX() - 0.2;
        level.getBlockState(pos).entityInside(level, pos, pig);
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "pig should be pricked");
        helper.assertTrue(pig.getDeltaMovement().y <= 0.0 && pig.getDeltaMovement().horizontalDistance() < 1.0E-6,
                "thorns must not knock back, got " + pig.getDeltaMovement());
        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void burstingThornsSprayShardsSixToSevenBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A wide stone floor so every shard has ground to land on.
        for (int x = -8; x <= 16; x++) for (int z = -8; z <= 16; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos wall = new BlockPos(4, 2, 0);
        BlockPos rel = new BlockPos(4, 2, 1);
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(rel, thornsOn(ModBlocks.BURSTING_THORNS.get(), Direction.NORTH));
        // A neighbour update: placing a block beside it.
        helper.setBlock(new BlockPos(5, 2, 1), Blocks.STONE);

        helper.assertBlockPresent(ModBlocks.THORNS.get(), rel); // spent, back to ordinary thorns
        Vec3 origin = helper.absoluteVec(new Vec3(4.5, 2.5, 1.2));
        AABB area = new AABB(origin, origin).inflate(20);
        List<ThornShardEntity> launched = level.getEntitiesOfClass(ThornShardEntity.class, area);
        helper.assertTrue(!launched.isEmpty(), "burst should spray shards");
        double up = launched.stream().mapToDouble(s -> s.getDeltaMovement().y).max().orElse(0);
        helper.assertTrue(up > 0 && up < 0.2, "shards should leave fast and flat, vertical speed " + up);
        helper.succeedWhen(() -> {
            List<ThornShardEntity> shards = level.getEntitiesOfClass(ThornShardEntity.class, area);
            helper.assertTrue(!shards.isEmpty() && shards.stream().allMatch(ThornShardEntity::isLodged), "waiting for shards to land");
            double far = shards.stream().mapToDouble(s -> Math.hypot(s.getX() - origin.x, s.getZ() - origin.z)).max().orElse(0);
            boolean allSouth = shards.stream().allMatch(s -> s.getZ() > origin.z);
            helper.assertTrue(allSouth, "shards should fly away from the wall");
            helper.assertTrue(far > 5.5 && far < 8.5, "furthest shard landed " + far + " blocks out");
        });
    }

    /** Whatever stands in the thorns when they burst gets the full spray, whichever surface they grow on. */
    @GameTest(template = PLATFORM)
    public static void burstPricksWhoeverStandsInIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(4.5, 2, 4.5));
        zombie.setNoAi(true);
        for (Direction face : List.of(Direction.NORTH, Direction.DOWN, Direction.UP)) {
            // backed against the wall, standing on the floor, and with its head up in the ceiling
            Vec3 at = helper.absoluteVec(new Vec3(4.5, face == Direction.UP ? 1.1 : 2, face == Direction.NORTH ? 4.3 : 4.5));
            zombie.moveTo(at.x, at.y, at.z, 0, 0);
            zombie.setHealth(zombie.getMaxHealth());
            zombie.invulnerableTime = 0;
            BurstingThornsBlock.burst(level, pos, thornsOn(ModBlocks.BURSTING_THORNS.get(), face));
            List<ThornShardEntity> shards = level.getEntitiesOfClass(ThornShardEntity.class, new AABB(pos).inflate(1));
            helper.assertTrue(shards.size() == 12, "12 shards, got " + shards.size());
            for (ThornShardEntity shard : shards) {
                while (!shard.isRemoved() && !shard.isLodged()) shard.tick();
                helper.assertTrue(shard.isRemoved(), "a shard from the " + face + " face flew through the zombie");
            }
            float lost = zombie.getMaxHealth() - zombie.getHealth();
            helper.assertTrue(lost > 0 && lost <= 2, "12 shards at once should hurt like one, lost " + lost);
        }
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void shardsSometimesPoisonPlayersOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ThornShardEntity shard = new ThornShardEntity(level, helper.absoluteVec(new Vec3(4.5, 3, 4.5)), Vec3.ZERO);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(1.5, 1, 1.5));
        int poisoned = 0;
        for (int i = 0; i < 2000; i++) {
            player.setHealth(player.getMaxHealth());
            shard.prick(player);
            MobEffectInstance poison = player.getEffect(MobEffects.POISON);
            if (poison != null) {
                poisoned++;
                helper.assertTrue(poison.getAmplifier() == 0 && poison.getDuration() == 100, "expected Poison I for 5s, got " + poison);
                player.removeEffect(MobEffects.POISON);
            }
            pig.setHealth(pig.getMaxHealth());
            shard.prick(pig);
        }
        // 10% of 2000 = 200, standard deviation ~13
        helper.assertTrue(poisoned > 120 && poisoned < 280, "about 10% of shards should poison, got " + poisoned + "/2000");
        helper.assertTrue(!pig.hasEffect(MobEffects.POISON), "only players are poisoned");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void burstingThornsSilkTouchedOrSheared(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockState thorns = thornsOn(ModBlocks.THORNS.get(), Direction.DOWN);
        BlockState bursting = thornsOn(ModBlocks.BURSTING_THORNS.get(), Direction.DOWN);
        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        ItemStack shears = new ItemStack(Items.SHEARS);
        ItemStack hand = ItemStack.EMPTY;

        assertDrops(helper, ModBlocks.TWIG_BUNDLE.get().defaultBlockState(), level, pos, hand, Items.STICK);
        assertDrops(helper, ModBlocks.TWIG_BUNDLE.get().defaultBlockState(), level, pos, shears, ModItems.TWIG_BUNDLE.get().asItem());
        assertDrops(helper, ModBlocks.BRUSH_PILE.get().defaultBlockState(), level, pos, hand, Items.STICK);
        assertDrops(helper, ModBlocks.BRUSH_PILE.get().defaultBlockState(), level, pos, silk, ModItems.BRUSH_PILE.get().asItem());
        assertDrops(helper, thorns, level, pos, shears, ModItems.THORNS.get().asItem());
        assertDrops(helper, bursting, level, pos, shears, Items.STICK);
        assertDrops(helper, bursting, level, pos, silk, ModItems.BURSTING_THORNS.get().asItem());
        helper.succeed();
    }

    private static void assertDrops(GameTestHelper helper, BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, net.minecraft.world.item.Item onlyAllowed) {
        for (int i = 0; i < 8; i++) {
            for (ItemStack drop : Block.getDrops(state, level, pos, null, null, tool)) {
                if (drop.isEmpty()) continue;
                helper.assertTrue(drop.is(onlyAllowed), state + " with " + tool + " dropped " + drop + ", expected only " + onlyAllowed);
            }
        }
    }

    @GameTest(template = PLATFORM, timeoutTicks = 40)
    public static void burstingLogThrowsEmbers(GameTestHelper helper) {
        BlockPos rel = new BlockPos(4, 1, 4);
        helper.setBlock(rel, ModBlocks.BURSTING_LOG.get());
        helper.destroyBlock(rel);
        AABB area = new AABB(helper.absolutePos(rel)).inflate(4);
        int n = helper.getLevel().getEntitiesOfClass(EmberEntity.class, area).size();
        helper.assertTrue(n >= 4 && n <= 8, "expected 4-8 embers, got " + n);
        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 40)
    public static void emberSetsMobsAlight(GameTestHelper helper) {
        // A pig, because the test world is always sunny and zombies would catch fire without any ember.
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, 2, 4.5));
        pig.setNoAi(true);
        // Dropped from above, thrown from the side and starting against the pig, at every point of the ember's stride.
        for (int i = 0; i < 40; i++) {
            assertEmberLights(helper, pig, new Vec3(4.5, 3.05 + i * 0.05, 4.5), new Vec3(0, -0.2, 0));
            assertEmberLights(helper, pig, new Vec3(2.0 + i * 0.03, 2.5, 4.5), new Vec3(0.3, 0.1, 0));
            assertEmberLights(helper, pig, new Vec3(4.0 + i * 0.025, 2.5, 4.5), new Vec3(0, 0.3, 0));
        }
        EmberEntity miss = ember(helper, new Vec3(2.5, 4, 4.5), new Vec3(0, -0.2, 0));
        while (!miss.isRemoved()) miss.tick();
        helper.assertFalse(pig.isOnFire(), "an ember two blocks away should miss");

        helper.getLevel().addFreshEntity(ember(helper, new Vec3(4.5, 4.4, 4.5), new Vec3(0, -0.2, 0)));
        helper.succeedWhen(() -> helper.assertTrue(pig.isOnFire(), "pig should be burning"));
    }

    private static void assertEmberLights(GameTestHelper helper, Pig pig, Vec3 from, Vec3 speed) {
        EmberEntity ember = ember(helper, from, speed);
        while (!ember.isRemoved()) ember.tick();
        helper.assertTrue(pig.isOnFire(), "ember from " + from + " at " + speed + " flew through the pig");
        pig.setRemainingFireTicks(0);
    }

    private static EmberEntity ember(GameTestHelper helper, Vec3 from, Vec3 speed) {
        Vec3 at = helper.absoluteVec(from);
        return new EmberEntity(helper.getLevel(), at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }

    @GameTest(template = PLATFORM)
    public static void burningMobRulesDefaultToNetherHostiles(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "nether should exist");
        Zombie overworldZombie = new Zombie(helper.getLevel());
        Zombie netherZombie = new Zombie(nether);
        Pig netherPig = new Pig(EntityType.PIG, nether);
        helper.assertTrue(MobRules.groundFireChance(overworldZombie) == 0, "overworld zombie should not light the ground");
        helper.assertTrue(MobRules.groundFireChance(netherZombie) == 0.01, "nether zombie chance " + MobRules.groundFireChance(netherZombie));
        helper.assertTrue(MobRules.groundFireChance(netherPig) == 0, "pigs are not hostile");
        helper.assertTrue(MobRules.parseFireRule("#minecraft:skeletons | !minecraft:the_end | 0.5") != null, "tag rule");
        helper.assertTrue(MobRules.parseFireRule("hostile | * | 2") == null, "chance above 1 rejected");
        helper.succeed();
    }
}
