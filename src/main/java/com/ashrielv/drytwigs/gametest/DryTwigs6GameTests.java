package com.ashrielv.drytwigs.gametest;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.fire.BlockFireTags;
import com.ashrielv.drytwigs.fire.FireRules;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The tags drytwigs:flammable and drytwigs:shatters. Each test fills them the way a data pack does, and empties them again
 * within the same game tick, so no other test ever sees them filled.
 */
@GameTestHolder(DryTwigs.MODID)
@PrefixGameTestTemplate(false)
public final class DryTwigs6GameTests {
    private static final String PLATFORM = "platform";
    /** Neither burns, nor does lava light it, without the tag. */
    private static final Block BLOCK = Blocks.VERDANT_FROGLIGHT;

    @GameTest(template = PLATFORM)
    public static void flammableTagMakesABlockBurn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 175, 4));
        BlockState state = BLOCK.defaultBlockState();
        int leaves = Blocks.OAK_LEAVES.defaultBlockState().getFlammability(level, pos, Direction.UP);
        helper.assertTrue(burnt(level, pos, state) == 0 && !state.ignitedByLava(), "it should not burn before");
        withTag(level, BlockFireTags.FLAMMABLE, List.of(BLOCK, Blocks.OAK_LEAVES, Blocks.AIR), () -> {
            helper.assertTrue(state.getFireSpreadSpeed(level, pos, Direction.UP) == 5 && state.getFlammability(level, pos, Direction.UP) == 20,
                    "it should burn like planks");
            helper.assertTrue(BLOCK.getStateDefinition().getPossibleStates().stream().allMatch(BlockState::ignitedByLava), "lava should light it");
            helper.assertTrue(Blocks.OAK_LEAVES.defaultBlockState().getFlammability(level, pos, Direction.UP) == leaves, "leaves should keep their own speed");
            int gone = burnt(level, pos, state);
            helper.assertTrue(gone > 5, "fire should eat it, ate " + gone + " of 400");
        });
        helper.assertTrue(burnt(level, pos, state) == 0 && !state.ignitedByLava(), "it should not burn once the tag is empty again");
        helper.assertTrue(Blocks.OAK_LEAVES.defaultBlockState().getFlammability(level, pos, Direction.UP) == leaves
                && Blocks.OAK_LEAVES.defaultBlockState().ignitedByLava(), "leaves should still burn");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void burntBlockShatters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 195, 4));
        withTag(level, BlockFireTags.FLAMMABLE, List.of(BLOCK), () -> {
            helper.assertTrue(cracks(pos, () -> burnUp(level, pos, BLOCK.defaultBlockState())) == 0, "it should burn away without a sound if it does not shatter");
            withTag(level, BlockFireTags.SHATTERS, List.of(BLOCK), () ->
                    helper.assertTrue(cracks(pos, () -> burnUp(level, pos, BLOCK.defaultBlockState())) == 1, "it should crack once when it has burnt"));
        });
        clear(level, pos);
        helper.succeed();
    }

    /** Fire eats the block beside it: the tagged one goes too, though it does not burn itself, and leaves nothing behind. */
    @GameTest(template = PLATFORM)
    public static void blockBesideABurntOneShatters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos burning = helper.absolutePos(new BlockPos(4, 215, 4));
        BlockPos beside = burning.west(), apart = burning.west(2);
        Runnable fire = () -> {
            level.setBlock(beside, BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(apart, BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            burnUp(level, burning, Blocks.OAK_PLANKS.defaultBlockState());
        };
        helper.assertTrue(cracks(beside, fire) == 0 && level.getBlockState(beside).is(BLOCK), "it should stay without the tag");
        clear(level, burning);
        withTag(level, BlockFireTags.SHATTERS, List.of(BLOCK), () -> {
            helper.assertTrue(cracks(beside, fire) == 1 && level.getBlockState(beside).isAir(), "it should crack once and be gone");
            helper.assertTrue(level.getBlockState(apart).is(BLOCK), "one block further away it should stay");
            helper.assertTrue(dropped(level, beside) == 0, "nothing should be left of it");
        });
        clear(level, burning);
        helper.succeed();
    }

    /** Only fire shatters it: by hand and by a blast it is what it always was. */
    @GameTest(template = PLATFORM)
    public static void taggedBlockDropsAsEverWhenBroken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
        try {
            withTag(level, BlockFireTags.SHATTERS, List.of(BLOCK), () -> {
                helper.assertTrue(cracks(pos, () -> breakBlock(helper, level, player, pos)) == 0, "it should not crack when broken by hand");
                helper.assertTrue(dropped(level, pos) == 1, "it should drop itself");
                helper.assertTrue(Block.getDrops(BLOCK.defaultBlockState(), level, pos, null).size() == 1, "a blast should leave it too");
            });
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void breakBlock(GameTestHelper helper, ServerLevel level, ServerPlayer player, BlockPos pos) {
        level.setBlock(pos, BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player should have broken it");
    }

    /** How many of the block lie there as items; they are taken away. */
    private static int dropped(ServerLevel level, BlockPos pos) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2), i -> i.getItem().is(BLOCK.asItem()));
        items.forEach(ItemEntity::discard);
        return items.stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    /** How many of 400 blocks one tick of a fire beside them eats. */
    private static int burnt(ServerLevel level, BlockPos pos, BlockState state) {
        int gone = 0;
        for (int i = 0; i < 400; i++) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            tickFireBeside(level, pos);
            if (!level.getBlockState(pos).is(state.getBlock())) gone++;
            clear(level, pos);
        }
        return gone;
    }

    /** Fire eats this one block. Then the fire is put out, and what stood round it is left. */
    private static void burnUp(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        for (int i = 0; i < 4000 && level.getBlockState(pos).is(state.getBlock()); i++) tickFireBeside(level, pos);
        if (level.getBlockState(pos).is(state.getBlock())) throw new IllegalStateException(state + " never burnt up");
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 6, 3))) {
            if (level.getBlockState(p).is(Blocks.FIRE)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void tickFireBeside(ServerLevel level, BlockPos pos) {
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, level.getServer());
        BlockPos fire = pos.east();
        level.setBlock(fire.below(), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.getBlockState(fire).tick(level, fire, level.random);
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 6, 3))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** How often glass breaks at this block while the action runs. */
    private static int cracks(BlockPos pos, Runnable action) {
        List<SoundEvent> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = e -> {
            if (BlockPos.containing(e.getPosition()).equals(pos) && e.getSound() != null && e.getSound().value() == SoundEvents.GLASS_BREAK) heard.add(SoundEvents.GLASS_BREAK);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return heard.size();
    }

    /** Runs the action with these blocks alone in the tag, as if the data pack had just been read. */
    private static void withTag(ServerLevel level, TagKey<Block> tag, List<Block> blocks, Runnable action) {
        Map<TagKey<Block>, List<Holder<Block>>> before = new HashMap<>();
        BuiltInRegistries.BLOCK.getTags().forEach((Pair<TagKey<Block>, HolderSet.Named<Block>> p) -> before.put(p.getFirst(), List.copyOf(p.getSecond().stream().toList())));
        Map<TagKey<Block>, List<Holder<Block>>> filled = new HashMap<>(before);
        filled.put(tag, blocks.stream().<Holder<Block>>map(Block::builtInRegistryHolder).toList());
        try {
            bind(level, filled);
            action.run();
        } finally {
            bind(level, before);
        }
    }

    private static void bind(ServerLevel level, Map<TagKey<Block>, List<Holder<Block>>> tags) {
        BuiltInRegistries.BLOCK.resetTags();
        BuiltInRegistries.BLOCK.bindTags(tags);
        // not posted to everyone: NeoForge's own listener reads its data maps then, and there are none to read
        BlockFireTags.onTagsUpdated(new TagsUpdatedEvent(level.registryAccess(), false, false));
        FireRules.invalidate();
    }
}
