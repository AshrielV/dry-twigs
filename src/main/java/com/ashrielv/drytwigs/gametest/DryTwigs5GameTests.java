package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Spore blossoms in levels that load and unload the sections of a chunk separately. The tests do what such levels do:
 * they put another section in the chunk, without an event or a block change. Each test has a height of its own, clear
 * of the other tests' fires and blossoms.
 */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigs5GameTests {
    private static final String PLATFORM = "platform";
    /** Longest it takes a blossom to notice a fire: a fire ticks at least every 40 ticks, a blossom every 20. */
    private static final int NOTICED = 65;

    /** The fire in the section still ticks, and that is what gets the blossom above it noticed. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void blossomInSectionLoadedLaterIsFound(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos corner = sectionCorner(helper, 200);
        BlockPos fire = corner.offset(5, 4, 6);
        LevelChunkSection section = emptySection(level);
        put(section, corner.offset(8, 13, 8), Blocks.STONE);
        put(section, corner.offset(8, 12, 8), Blocks.SPORE_BLOSSOM);
        put(section, fire.below(), Blocks.NETHERRACK);
        put(section, fire, Blocks.FIRE);
        LevelChunkSection before = swapSection(level, corner, section);
        level.scheduleTick(fire, Blocks.FIRE, 30); // saved with the section
        helper.runAfterDelay(NOTICED, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the blossom should have put the fire out");
            swapSection(level, corner, before);
            helper.succeed();
        });
    }

    /**
     * Soul fire never ticks, and fire that came with its section only does if a tick was saved for it. Their blossom is
     * found once a player comes near.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void blossomInSectionLoadedLaterIsFoundByPlayers(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos corner = sectionCorner(helper, 235);
        BlockPos soulFire = corner.offset(5, 4, 6);
        BlockPos fire = corner.offset(11, 4, 10);
        LevelChunkSection section = emptySection(level);
        put(section, corner.offset(8, 13, 8), Blocks.STONE);
        put(section, corner.offset(8, 12, 8), Blocks.SPORE_BLOSSOM);
        put(section, soulFire.below(), Blocks.SOUL_SOIL);
        put(section, soulFire, Blocks.SOUL_FIRE);
        put(section, fire.below(), Blocks.NETHERRACK);
        put(section, fire, Blocks.FIRE);
        LevelChunkSection before = swapSection(level, corner, section);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(corner.getX() + 12.5, corner.getY() + 5, corner.getZ() + 12.5);
        helper.runAfterDelay(NOTICED, () -> {
            boolean soulFireOut = level.getBlockState(soulFire).isAir();
            boolean fireOut = level.getBlockState(fire).isAir();
            level.getServer().getPlayerList().remove(player);
            swapSection(level, corner, before);
            helper.assertTrue(soulFireOut, "the blossom should have put the soul fire out");
            helper.assertTrue(fireOut, "the blossom should have put the fire out");
            helper.succeed();
        });
    }

    /** A blossom goes away with its section, and is back when the section is. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void blossomComesAndGoesWithItsSection(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos corner = sectionCorner(helper, 270);
        BlockPos blossom = corner.offset(8, 2, 8);
        BlockPos fire = corner.offset(5, -4, 6); // in the section below
        level.setBlock(blossom.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), Block.UPDATE_ALL);
        LevelChunkSection section = swapSection(level, corner, emptySection(level));
        level.setBlock(fire.below(), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(level.getBlockState(fire).is(Blocks.FIRE), "the blossom is gone, so the fire should burn");
            swapSection(level, corner, section);
        });
        helper.runAfterDelay(45 + NOTICED, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the blossom is back, so the fire should be out");
            level.removeBlock(blossom, false);
            helper.succeed();
        });
    }

    /** What a blossom knows about the fires in a section doesn't outlive the section. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void fireInSectionLoadedLaterIsSeen(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos corner = sectionCorner(helper, 305);
        BlockPos blossom = corner.offset(8, 2, 8);
        BlockPos below = corner.below(16);
        BlockPos fire = below.offset(5, 12, 6);
        level.setBlock(blossom.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), Block.UPDATE_ALL);
        // by now the blossom has read the section below it, and found it empty
        helper.runAfterDelay(25, () -> {
            LevelChunkSection section = emptySection(level);
            put(section, fire.below(), Blocks.SOUL_SOIL);
            put(section, fire, Blocks.SOUL_FIRE);
            swapSection(level, below, section);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the soul fire should be out");
            level.removeBlock(blossom, false);
            helper.succeed();
        });
    }

    /** Such levels also write into sections that are there already, as the ones around them are generated. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void fireWrittenIntoKnownSectionIsSeen(GameTestHelper helper) {
        ServerLevel level = fireTicking(helper);
        BlockPos corner = sectionCorner(helper, 375);
        BlockPos blossom = corner.offset(8, 9, 8);
        BlockPos fire = corner.offset(5, 4, 6);
        level.setBlock(blossom.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(blossom, Blocks.SPORE_BLOSSOM.defaultBlockState(), Block.UPDATE_ALL);
        // by now the blossom has read the section, and found no fire in it
        helper.runAfterDelay(25, () -> {
            LevelChunkSection section = level.getChunkAt(corner).getSection(level.getSectionIndex(corner.getY()));
            put(section, fire.below(), Blocks.SOUL_SOIL);
            put(section, fire, Blocks.SOUL_FIRE);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(level.getBlockState(fire).isAir(), "the soul fire should be out");
            level.removeBlock(blossom, false);
            helper.succeed();
        });
    }

    private static ServerLevel fireTicking(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        return level;
    }

    /** The lowest corner of the section at this height above the test's platform. */
    private static BlockPos sectionCorner(GameTestHelper helper, int height) {
        return SectionPos.of(helper.absolutePos(new BlockPos(4, height, 4))).origin();
    }

    private static LevelChunkSection emptySection(ServerLevel level) {
        return new LevelChunkSection(level.registryAccess().registryOrThrow(Registries.BIOME));
    }

    private static void put(LevelChunkSection section, BlockPos pos, Block block) {
        section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, block.defaultBlockState());
    }

    /** Puts a section into the level at this position, and returns the one that was there. */
    private static LevelChunkSection swapSection(ServerLevel level, BlockPos pos, LevelChunkSection section) {
        LevelChunk chunk = level.getChunkAt(pos);
        int index = chunk.getSectionIndex(pos.getY());
        LevelChunkSection before = chunk.getSection(index);
        chunk.getSections()[index] = section;
        return before;
    }
}
