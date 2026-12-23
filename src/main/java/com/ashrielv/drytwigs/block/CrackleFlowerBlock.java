package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.DryTwigs;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A glowing, papery flower that grows on stone and dry wood as happily as on dirt. It has no flammability, so fire never consumes it. */
public class CrackleFlowerBlock extends FlowerBlock {
    public static final MapCodec<CrackleFlowerBlock> CODEC = simpleCodec(CrackleFlowerBlock::new);

    /** Stone and dirt type blocks, logs and brush piles: what the flower can stand on (and re-plant itself on). */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, DryTwigs.id("crackle_flower_ground"));

    private static final VoxelShape FLOWER_SHAPE = Block.box(4, 0, 4, 12, 15, 12);

    public CrackleFlowerBlock(Properties properties) {
        super(MobEffects.FIRE_RESISTANCE, 4.0F, properties);
    }

    @Override
    public MapCodec<CrackleFlowerBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.is(GROUND) && ground.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return FLOWER_SHAPE.move(offset.x, offset.y, offset.z);
    }
}
