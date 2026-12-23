package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.registry.ModParticles;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        shedAsh(level, pos, state.getOffset(level, pos), random);
    }

    /** Now and then, lets a fleck of ash go from the flower's head, drifting up and outwards. Also used by the potted flower. */
    static void shedAsh(Level level, BlockPos pos, Vec3 offset, RandomSource random) {
        if (random.nextInt(4) != 0) return;
        double angle = random.nextDouble() * Math.PI * 2;
        double outX = Math.cos(angle);
        double outZ = Math.sin(angle);
        double fromCentre = 0.1 + random.nextDouble() * 0.15;
        double outward = 0.005 + random.nextDouble() * 0.007;
        double upward = 0.012 + random.nextDouble() * 0.01;
        level.addParticle(ModParticles.CRACKLE_ASH.get(),
                pos.getX() + 0.5 + offset.x + outX * fromCentre,
                pos.getY() + 0.65 + random.nextDouble() * 0.3,
                pos.getZ() + 0.5 + offset.z + outZ * fromCentre,
                outX * outward, upward, outZ * outward);
    }
}
