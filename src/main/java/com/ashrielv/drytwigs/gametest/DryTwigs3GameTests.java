package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.fire.SporeBlossomWard;
import com.ashrielv.drytwigs.registry.ModBlocks;
import com.ashrielv.drytwigs.registry.ModItems;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Crackle flower and spore blossom tests. The blossom ones run high above the platforms, clear of other tests' fires. */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigs3GameTests {
    private static final String PLATFORM = "platform";

    @GameTest(template = PLATFORM)
    public static void crackleFlowerBasics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos pos = ground.above();
        BlockState flower = ModBlocks.CRACKLE_FLOWER.get().defaultBlockState();
        for (Block good : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE, Blocks.NETHERRACK, Blocks.BLACKSTONE,
                Blocks.END_STONE, Blocks.STONE_BRICKS, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.CRIMSON_NYLIUM,
                Blocks.OAK_LOG, Blocks.CRIMSON_STEM, ModBlocks.BURSTING_LOG.get(), ModBlocks.BRUSH_PILE.get())) {
            level.setBlock(ground, good.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertTrue(flower.canSurvive(level, pos), "should stand on " + good);
        }
        for (Block bad : List.of(Blocks.OAK_PLANKS, Blocks.SAND, Blocks.GLASS, Blocks.STONE_SLAB, Blocks.AIR)) {
            level.setBlock(ground, bad.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertFalse(flower.canSurvive(level, pos), "should not stand on " + bad);
        }
        level.setBlock(ground, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos, flower, Block.UPDATE_ALL);
        helper.assertTrue(flower.getLightEmission(level, pos) == 7, "light level");
        for (Direction side : Direction.values()) {
            helper.assertTrue(flower.getFlammability(level, pos, side) == 0 && flower.getFireSpreadSpeed(level, pos, side) == 0
                    && !flower.isFlammable(level, pos, side), "flower must not burn");
        }
        ItemStack stack = new ItemStack(ModItems.CRACKLE_FLOWER.get());
        helper.assertTrue(stack.has(DataComponents.FIRE_RESISTANT), "dropped flower must survive fire");
        List<ItemStack> drops = Block.getDrops(flower, level, pos, null);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.CRACKLE_FLOWER.get()), "drops " + drops);

        helper.assertTrue(stack.getBurnTime(RecipeType.SMELTING) == new ItemStack(Items.COAL).getBurnTime(RecipeType.SMELTING),
                "burns like coal, got " + stack.getBurnTime(RecipeType.SMELTING));
        CraftingInput grid = CraftingInput.of(1, 2, List.of(stack, new ItemStack(Items.STICK)));
        ItemStack crafted = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(crafted.is(Items.TORCH) && crafted.getCount() == 4, "flower + stick should make 4 torches, got " + crafted);

        helper.assertTrue(flower.is(BlockTags.SMALL_FLOWERS) && flower.is(BlockTags.FLOWERS), "block flower tags");
        helper.assertTrue(stack.is(ItemTags.SMALL_FLOWERS) && stack.is(ItemTags.FLOWERS) && stack.is(ItemTags.BEE_FOOD), "item flower tags");
        CraftingInput stewGrid = CraftingInput.of(2, 2, List.of(new ItemStack(Items.BOWL), new ItemStack(Items.RED_MUSHROOM),
                new ItemStack(Items.BROWN_MUSHROOM), stack));
        ItemStack stew = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, stewGrid, level)
                .map(r -> r.value().assemble(stewGrid, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(stew.is(Items.SUSPICIOUS_STEW), "should work in suspicious stew, got " + stew);
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void crackleFlowerFitsInPotsAndComposters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 2, 4);
        BlockPos pos = helper.absolutePos(rel);
        helper.setBlock(rel, Blocks.FLOWER_POT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack flowers = new ItemStack(ModItems.CRACKLE_FLOWER.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, flowers);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(flowers, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertBlockPresent(ModBlocks.POTTED_CRACKLE_FLOWER.get(), rel);
        helper.assertTrue(flowers.getCount() == 1, "potting should use up one flower");
        BlockState potted = level.getBlockState(pos);
        helper.assertTrue(potted.getLightEmission(level, pos) == 7 && potted.is(BlockTags.FLOWER_POTS), "potted light and tag");
        List<ItemStack> drops = Block.getDrops(potted, level, pos, null);
        helper.assertTrue(drops.size() == 2 && drops.stream().anyMatch(s -> s.is(Items.FLOWER_POT))
                && drops.stream().anyMatch(s -> s.is(ModItems.CRACKLE_FLOWER.get())), "potted drops " + drops);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        potted.useWithoutItem(level, player, hit);
        helper.assertBlockPresent(Blocks.FLOWER_POT, rel);
        helper.assertTrue(player.getInventory().countItem(ModItems.CRACKLE_FLOWER.get()) == 1, "flower should come back out of the pot");

        helper.assertTrue(ComposterBlock.getValue(flowers) == ComposterBlock.getValue(new ItemStack(Items.POPPY)), "composts like a poppy");
        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void droppedCrackleFlowerSurvivesFireButNotLava(GameTestHelper helper) {
        // Magma keeps a fire burning, and isn't ground the flower would plant itself on.
        BlockPos magma = new BlockPos(1, 2, 1);
        helper.setBlock(magma, Blocks.MAGMA_BLOCK);
        helper.setBlock(magma.above(), Blocks.FIRE);
        BlockPos lava = new BlockPos(5, 2, 5);
        for (Direction side : Direction.Plane.HORIZONTAL) helper.setBlock(lava.relative(side), Blocks.GLASS);
        helper.setBlock(lava.below(), Blocks.GLASS);
        helper.setBlock(lava, Blocks.LAVA);
        BlockPos cauldron = new BlockPos(1, 2, 7);
        helper.setBlock(cauldron, Blocks.LAVA_CAULDRON);

        ItemEntity inFire = drop(helper, magma, 1);
        ItemEntity inLava = drop(helper, lava, 1);
        ItemEntity inCauldron = drop(helper, cauldron, 1);
        helper.runAtTickTime(60, () -> {
            helper.assertBlockPresent(Blocks.FIRE, magma.above());
            helper.assertTrue(inFire.isAlive() && inFire.blockPosition().equals(helper.absolutePos(magma.above())), "flower should be lying in the fire unharmed");
            helper.assertFalse(inFire.isOnFire(), "flower should not catch fire");
            helper.assertFalse(inLava.isAlive(), "lava should destroy the flower");
            helper.assertFalse(inCauldron.isAlive(), "a lava cauldron should destroy the flower");
            helper.setBlock(lava, Blocks.AIR);
            helper.setBlock(magma.above(), Blocks.AIR);
            helper.succeed();
        });
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void droppedCrackleFlowerReplantsItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = new BlockPos(2, 2, 2);
        BlockPos planks = new BlockPos(6, 2, 6);
        helper.setBlock(stone, Blocks.STONE);
        helper.setBlock(planks, Blocks.OAK_PLANKS);
        ItemEntity pair = drop(helper, stone, 2);
        ItemEntity onPlanks = drop(helper, planks, 1);
        helper.runAtTickTime(25, () -> helper.assertBlockNotPresent(ModBlocks.CRACKLE_FLOWER.get(), stone.above()));
        helper.runAtTickTime(100, () -> {
            helper.assertBlockPresent(ModBlocks.CRACKLE_FLOWER.get(), stone.above());
            helper.assertTrue(pair.isAlive() && pair.getItem().getCount() == 1, "planting should use up one flower of the stack");
            helper.assertBlockNotPresent(ModBlocks.CRACKLE_FLOWER.get(), planks.above());
            helper.assertTrue(onPlanks.isAlive() && onPlanks.getItem().getCount() == 1, "flower on planks should stay an item");
            // the leftover plants itself as soon as there is room
            level.removeBlock(helper.absolutePos(stone.above()), false);
        });
        helper.runAtTickTime(150, () -> {
            helper.assertBlockPresent(ModBlocks.CRACKLE_FLOWER.get(), stone.above());
            helper.assertFalse(pair.isAlive(), "last flower planted, so the item should be gone");
            helper.succeed();
        });
    }

    private static ItemEntity drop(GameTestHelper helper, BlockPos ground, int count) {
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(ground).add(0, 1.5, 0));
        ItemEntity item = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(ModItems.CRACKLE_FLOWER.get(), count), 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private static void light(ServerLevel level, BlockPos fire) {
        level.setBlock(fire.below(), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Exact area and order, one call at a time (no blossom block, so nothing else interferes). */
    @GameTest(template = PLATFORM)
    public static void blossomSmothersNearestFireInItsArea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos blossom = helper.absolutePos(new BlockPos(4, 40, 4));
        // nearest to furthest; the last two are opposite corners of the box
        List<BlockPos> inside = List.of(blossom.offset(1, -3, 0), blossom.offset(-6, 0, 2), blossom.offset(-10, -8, -10), blossom.offset(10, -9, 10));
        List<BlockPos> outside = List.of(blossom.offset(11, -4, 0), blossom.offset(0, -4, -11), blossom.offset(0, -10, 4), blossom.offset(3, 1, 0));
        inside.forEach(p -> light(level, p));
        outside.forEach(p -> light(level, p));
        for (int i = 0; i < inside.size(); i++) {
            helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 1) == 1, "check " + i + " should put out one fire");
            for (int j = 0; j < inside.size(); j++) {
                helper.assertTrue(level.getBlockState(inside.get(j)).is(Blocks.FIRE) == (j > i), "after check " + i + ", fire " + j);
            }
        }
        helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 1) == 0, "nothing left in the area");
        outside.forEach(p -> {
            helper.assertTrue(level.getBlockState(p).is(Blocks.FIRE), "fire outside the area must keep burning");
            level.removeBlock(p, false);
        });
        helper.succeed();
    }

    /** A real, ticking blossom puts out one fire a second, and stops when it is gone. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void blossomPutsOutOneFireASecond(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        BlockPos blossom = helper.absolutePos(new BlockPos(4, 80, 4));
        AABB area = new AABB(blossom).inflate(10);
        for (int i = 0; i < 5; i++) light(level, blossom.offset(i - 2, -5, 3));
        level.setBlock(blossom.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), Block.UPDATE_ALL);
        // started mid-cycle, so n seconds always hold exactly n checks
        helper.runAfterDelay(20, () -> assertFires(helper, level, area, 4));
        helper.runAfterDelay(60, () -> {
            assertFires(helper, level, area, 2);
            level.removeBlock(blossom, false);
        });
        helper.runAfterDelay(120, () -> {
            assertFires(helper, level, area, 2);
            helper.succeed();
        });
    }

    /** The fire index has to follow fires lit and removed after a section was first read. */
    @GameTest(template = PLATFORM)
    public static void blossomFireIndexFollowsBlockChanges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos blossom = helper.absolutePos(new BlockPos(4, 120, 4));
        BlockPos fire = blossom.offset(2, -6, -3);
        helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 1) == 0, "no fire yet");
        light(level, fire);
        helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 1) == 1, "fire lit after the section was read");
        light(level, fire);
        level.removeBlock(fire, false);
        helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 1) == 0, "fire that went out by itself");
        light(level, fire);
        light(level, fire.east(4));
        level.getChunkAt(fire).setBlockState(fire, Blocks.AIR.defaultBlockState(), false); // no block update, as some mods do
        helper.assertTrue(SporeBlossomWard.extinguishNearest(level, blossom, 5) == 1, "only the fire that is really there counts");
        helper.assertTrue(level.getBlockState(fire.east(4)).isAir(), "the real fire should be out");
        helper.succeed();
    }

    /** Naturally generated and saved blossoms are never "placed"; they are picked up when their chunk loads. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void blossomInLoadedChunkIsFound(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        BlockPos blossom = helper.absolutePos(new BlockPos(4, 160, 4));
        BlockPos fire = blossom.offset(-3, -4, 1);
        LevelChunk chunk = level.getChunkAt(blossom);
        chunk.setBlockState(blossom.above(), Blocks.STONE.defaultBlockState(), false);
        chunk.setBlockState(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), false);
        light(level, fire);
        // before the fire's first tick, which would have found it
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(level.getBlockState(fire).is(Blocks.FIRE), "nothing should know about the blossom yet");
            SporeBlossomWard.onChunkLoad(new ChunkEvent.Load(chunk, false));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the loaded blossom should have put the fire out");
            level.removeBlock(blossom, false);
            helper.succeed();
        });
    }

    /** World generation reports the blossoms it places too, from its own threads. Those must stay out of the server's index. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void blossomFromWorldGenerationWaitsForItsChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        BlockPos blossom = helper.absolutePos(new BlockPos(4, 340, 4));
        BlockPos fire = blossom.offset(-3, -4, 1);
        LevelChunk chunk = level.getChunkAt(blossom);
        level.setBlock(fire.below(), Blocks.SOUL_SOIL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(fire, Blocks.SOUL_FIRE.defaultBlockState(), Block.UPDATE_ALL);
        chunk.setBlockState(blossom.above(), Blocks.STONE.defaultBlockState(), false);
        chunk.setBlockState(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), false);
        CompletableFuture.runAsync(() -> level.onBlockStateChange(blossom, Blocks.AIR.defaultBlockState(), Blocks.SPORE_BLOSSOM.defaultBlockState())).join();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(level.getBlockState(fire).is(Blocks.SOUL_FIRE), "nothing should know about the blossom yet");
            SporeBlossomWard.onChunkLoad(new ChunkEvent.Load(chunk, true));
        });
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the generated blossom should have put the fire out");
            level.removeBlock(blossom, false);
            helper.succeed();
        });
    }

    private static void assertFires(GameTestHelper helper, ServerLevel level, AABB area, int expected) {
        long fires = level.getBlockStates(area).filter(s -> s.is(Blocks.FIRE)).count();
        helper.assertTrue(fires == expected, "expected " + expected + " fires left, found " + fires);
    }
}
