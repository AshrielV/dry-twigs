package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.entity.ThornShardEntity;
import com.ashrielv.drytwigs.registry.ModBlocks;
import com.ashrielv.drytwigs.registry.ModParticles;
import com.ashrielv.drytwigs.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Identical to {@link ThornsBlock} at a glance (bar a rare green drip), but a block update next to it, or
 * breaking it, makes it spray thorn shards away from the surface it grows on. Bursting spends it, leaving
 * ordinary thorns behind. Breaking it with silk touch collects it without a burst.
 */
public class BurstingThornsBlock extends ThornsBlock {
    public static final MapCodec<BurstingThornsBlock> CODEC = simpleCodec(BurstingThornsBlock::new);

    /** Shards leave fast and flat (~0.75 b/t, 10-17 degrees up): they rise under a block and land 6-7 blocks out on flat ground. */
    private static final double SHARD_SPEED = 0.75;

    @Nullable private static Level silkLevel;
    @Nullable private static BlockPos silkPos;

    public BurstingThornsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, from, moving);
        if (level instanceof ServerLevel server && level.getBlockState(pos).is(this)) {
            BlockState now = level.getBlockState(pos);
            burst(server, pos, now);
            // Spent: the same faces, now harmless-ish ordinary thorns.
            BlockState spent = ModBlocks.THORNS.get().defaultBlockState();
            for (Direction d : Direction.values()) {
                spent = spent.setValue(getFaceProperty(d), now.getValue(getFaceProperty(d)));
            }
            level.setBlock(pos, spent, Block.UPDATE_ALL);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && hasSilkTouch(level, player)) {
            silkLevel = level;
            silkPos = pos.immutable();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        boolean silk = level == silkLevel && pos.equals(silkPos);
        if (silk) {
            silkLevel = null;
            silkPos = null;
        }
        if (!silk && level instanceof ServerLevel server && !(newState.getBlock() instanceof ThornsBlock)) {
            burst(server, pos, state);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    private static boolean hasSilkTouch(Level level, Player player) {
        var silk = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
        return EnchantmentHelper.getItemEnchantmentLevel(silk, player.getMainHandItem()) > 0;
    }

    /** Sprays shards away from every face the thorns cover. */
    public static void burst(ServerLevel level, BlockPos pos, BlockState state) {
        List<Direction> faces = new ArrayList<>();
        for (Direction d : Direction.values()) {
            if (state.hasProperty(getFaceProperty(d)) && state.getValue(getFaceProperty(d))) faces.add(d);
        }
        if (faces.isEmpty()) return;
        int perFace = Math.max(3, Mth.ceil(DryTwigsConfig.BURST_SHARDS.get() / (double) faces.size()));
        RandomSource random = level.random;
        Vec3 center = Vec3.atCenterOf(pos);
        for (Direction face : faces) {
            Direction out = face.getOpposite(); // thorns on the north wall point south, etc.
            Vec3 origin = center.add(face.getStepX() * 0.3, face.getStepY() * 0.3, face.getStepZ() * 0.3);
            for (int i = 0; i < perFace; i++) {
                double yaw;
                double pitch;
                double speed = SHARD_SPEED * (0.95 + random.nextDouble() * 0.1);
                if (out.getAxis().isHorizontal()) {
                    yaw = Math.atan2(out.getStepZ(), out.getStepX()) + (random.nextDouble() - 0.5) * Math.toRadians(100);
                    pitch = Math.toRadians(10 + random.nextDouble() * 4);
                } else if (out == Direction.UP) { // lying on the floor: fountain out all round
                    yaw = random.nextDouble() * Math.PI * 2;
                    pitch = Math.toRadians(13 + random.nextDouble() * 4);
                } else { // hanging from a ceiling: rain down and out
                    yaw = random.nextDouble() * Math.PI * 2;
                    pitch = -Math.toRadians(5 + random.nextDouble() * 15);
                    speed *= 0.56;
                }
                double h = Math.cos(pitch) * speed;
                Vec3 v = new Vec3(Math.cos(yaw) * h, Math.sin(pitch) * speed, Math.sin(yaw) * h);
                Vec3 start = origin.add((random.nextDouble() - 0.5) * 0.5 * (1 - Math.abs(out.getStepX())),
                        (random.nextDouble() - 0.5) * 0.5 * (1 - Math.abs(out.getStepY())),
                        (random.nextDouble() - 0.5) * 0.5 * (1 - Math.abs(out.getStepZ())));
                level.addFreshEntity(new ThornShardEntity(level, start, v));
            }
        }
        level.playSound(null, pos, ModSounds.TWIG_CRUNCH.get(), SoundSource.BLOCKS, 1.0F, 1.4F + random.nextFloat() * 0.2F);
    }

    /** A rare, slow green drip from the front of the thorns: the only visible tell. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        Direction face = Direction.getRandom(random);
        if (face == Direction.DOWN || !state.getValue(getFaceProperty(face))) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
        double y = pos.getY() + 0.2 + random.nextDouble() * 0.6;
        double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        double front = 0.5 - 0.12; // just in front of the thorn plane
        switch (face) {
            case NORTH -> z = pos.getZ() + 0.5 - front;
            case SOUTH -> z = pos.getZ() + 0.5 + front;
            case WEST -> x = pos.getX() + 0.5 - front;
            case EAST -> x = pos.getX() + 0.5 + front;
            case UP -> y = pos.getY() + 0.5 + front;
            default -> {}
        }
        level.addParticle(ModParticles.GREEN_DRIP.get(), x, y, z, 0, 0, 0);
    }
}
