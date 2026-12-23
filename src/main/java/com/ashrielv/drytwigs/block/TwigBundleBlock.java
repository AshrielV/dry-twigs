package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import com.ashrielv.drytwigs.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A half-height heap of dry sticks. The first mob to walk on it crunches it flat (to snow-layer
 * height) with a loud snap, and every hostile mob within earshot learns where the player is.
 */
public class TwigBundleBlock extends Block {
    public static final MapCodec<TwigBundleBlock> CODEC = simpleCodec(TwigBundleBlock::new);
    public static final BooleanProperty CRUNCHED = BooleanProperty.create("crunched");

    private static final VoxelShape FULL = Block.box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 2, 16);

    public TwigBundleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRUNCHED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRUNCHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(CRUNCHED) ? FLAT : FULL;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level.isClientSide || state.getValue(CRUNCHED) || !(entity instanceof LivingEntity living)) return;
        if (DryTwigsConfig.SNEAKING_AVOIDS_CRUNCH.get() && entity.isSteppingCarefully()) return;
        crunch((ServerLevel) level, pos, state, living);
    }

    public static void crunch(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity cause) {
        level.setBlock(pos, state.setValue(CRUNCHED, true), Block.UPDATE_ALL);
        level.playSound(null, pos, ModSounds.TWIG_CRUNCH.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.05);
        level.gameEvent(cause, GameEvent.BLOCK_CHANGE, pos);

        if (!DryTwigsConfig.ALERT_ENABLED.get()) return;
        if (cause instanceof Player player) {
            if (!player.isCreative() && !player.isSpectator()) {
                alertHostiles(level, pos, player);
            }
        } else if (DryTwigsConfig.NON_PLAYER_CRUNCH_ALERTS.get()) {
            alertHostiles(level, pos, null);
        }
    }

    /**
     * Sends every hostile mob within the alert radius after the player (or, without one, to the spot).
     * Mobs close enough to track the player take them as their target; mobs further away walk to
     * where the crunch happened. Neutral mobs (endermen, zombified piglins...) are left alone.
     */
    private static void alertHostiles(ServerLevel level, BlockPos pos, @Nullable Player player) {
        int radius = DryTwigsConfig.ALERT_RADIUS.get();
        Vec3 center = Vec3.atCenterOf(pos);
        Vec3 dest = player != null ? player.position() : center;
        AABB box = new AABB(pos).inflate(radius);
        double r2 = (double) radius * radius;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
                m -> m instanceof Enemy && !(m instanceof NeutralMob) && m.isAlive() && !m.isNoAi() && m.distanceToSqr(center) <= r2)) {
            if (player != null && mob.getTarget() == player) continue;

            boolean brainDriven = mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
            if (brainDriven) {
                // Piglins, hoglins, wardens, breezes...: point their brain at the noise.
                BlockPos at = BlockPos.containing(dest);
                mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, 1.0F, 1));
                if (mob.getBrain().checkMemory(MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED)) {
                    mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at));
                }
                continue;
            }

            LivingEntity current = mob.getTarget();
            if (current != null && current.isAlive()) continue; // already busy fighting something
            if (player != null && mob.canAttack(player)
                    && mob.distanceTo(player) <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)) {
                mob.setTarget(player);
            } else {
                mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0);
            }
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}
