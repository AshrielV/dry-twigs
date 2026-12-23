package com.ashrielv.drytwigs.item;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Dropped on ground the flower can grow on, it plants itself again after lying still for a moment.
 * Fire doesn't harm it, but lava does.
 */
public class CrackleFlowerItem extends BlockItem {
    /** Ticks on the ground before it plants itself: long enough to pick a freshly broken flower up. */
    public static final int REPLANT_DELAY = 30;
    private static final int RETRY_DELAY = 20;
    private static final String SETTLED_TICKS = "drytwigs:settled_ticks";

    public CrackleFlowerItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || stack.isEmpty()) return false;
        // The fire resistant component covers lava as well, so lava has to be handled here.
        if (entity.isInLava() || entity.getInBlockState().is(Blocks.LAVA_CAULDRON)) {
            entity.playSound(SoundEvents.GENERIC_BURN, 0.4F, 2.0F + level.random.nextFloat() * 0.4F);
            entity.discard();
            return true;
        }
        CompoundTag data = entity.getPersistentData();
        if (!entity.onGround()) {
            data.remove(SETTLED_TICKS);
            return false;
        }
        int settled = data.getInt(SETTLED_TICKS) + 1;
        if (settled < REPLANT_DELAY) {
            data.putInt(SETTLED_TICKS, settled);
            return false;
        }
        if (!plant(level, entity)) {
            data.putInt(SETTLED_TICKS, REPLANT_DELAY - RETRY_DELAY);
            return false;
        }
        data.remove(SETTLED_TICKS);
        if (stack.getCount() == 1) {
            entity.discard();
            return true;
        }
        // a new stack, so the smaller count is synced to clients
        entity.setItem(stack.copyWithCount(stack.getCount() - 1));
        return false;
    }

    private boolean plant(ServerLevel level, ItemEntity entity) {
        BlockPos pos = entity.getOnPos().above();
        BlockState current = level.getBlockState(pos);
        if (!current.canBeReplaced() || !current.getFluidState().isEmpty()) return false;
        BlockState flower = getBlock().defaultBlockState();
        if (!flower.canSurvive(level, pos) || !level.setBlock(pos, flower, Block.UPDATE_ALL)) return false;
        SoundType sound = flower.getSoundType(level, pos, entity);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(entity, flower));
        return true;
    }
}
