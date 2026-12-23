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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A half-height heap of dry sticks. The first mob to walk on it crunches it flat (to snow-layer height,
 * after which it can be walked through) with a loud snap, and every hostile mob within earshot learns
 * where the player is. Sneaking players and arthropods (anything Bane of Arthropods affects) tread quietly.
 * Mobs path around it like magma, unless it has been disguised with leaves (right-click with any leaves).
 */
public class TwigBundleBlock extends Block implements EntityBlock {
    public static final MapCodec<TwigBundleBlock> CODEC = simpleCodec(TwigBundleBlock::new);
    public static final BooleanProperty CRUNCHED = BooleanProperty.create("crunched");
    public static final BooleanProperty LEAFY = BooleanProperty.create("leafy");

    private static final VoxelShape FULL = Block.box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 2, 16);

    public TwigBundleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRUNCHED, false).setValue(LEAFY, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRUNCHED, LEAFY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(CRUNCHED) ? FLAT : FULL;
    }

    /** Once crunched flat it no longer holds anything up: like a single snow layer, you walk through it. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(CRUNCHED) ? Shapes.empty() : FULL;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    // ---- leaf disguise ----

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(LEAFY) ? new LeafyTwigBundleBlockEntity(pos, state) : null;
    }

    @Nullable
    public static Block leavesOf(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem bi && bi.getBlock().defaultBlockState().is(BlockTags.LEAVES)) {
            return bi.getBlock();
        }
        return null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        Block leaves = leavesOf(stack);
        if (leaves == null || state.getValue(CRUNCHED) || state.getValue(LEAFY)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(LEAFY, true), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof LeafyTwigBundleBlockEntity be) {
                be.setLeaves(leaves);
            }
            level.playSound(null, pos, leaves.defaultBlockState().getSoundType(level, pos, player).getPlaceSound(),
                    SoundSource.BLOCKS, 1.0F, 0.9F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- crunch ----

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level.isClientSide || state.getValue(CRUNCHED) || !(entity instanceof LivingEntity living)) return;
        if (entity.isSteppingCarefully()) return; // sneaking
        if (entity.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) return; // arthropods tread quietly
        crunch((ServerLevel) level, pos, state, living);
    }

    public static void crunch(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity cause) {
        BlockState leaves = null;
        if (state.getValue(LEAFY) && level.getBlockEntity(pos) instanceof LeafyTwigBundleBlockEntity be) {
            leaves = be.getLeavesState();
        }
        level.setBlock(pos, state.setValue(CRUNCHED, true).setValue(LEAFY, false), Block.UPDATE_ALL);
        level.removeBlockEntity(pos);
        level.playSound(null, pos, ModSounds.TWIG_CRUNCH.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state.setValue(LEAFY, false)),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.05);
        if (leaves != null) {
            // The disguise goes flying.
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaves),
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 20, 0.35, 0.15, 0.35, 0.12);
            level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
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
                BlockPos at = BlockPos.containing(dest);
                mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, 1.0F, 1));
                if (mob.getBrain().checkMemory(MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED)) {
                    mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at));
                }
                continue;
            }

            LivingEntity current = mob.getTarget();
            if (current != null && current.isAlive()) continue;
            if (player != null && mob.canAttack(player)
                    && mob.distanceTo(player) <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)) {
                mob.setTarget(player);
            } else {
                mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0);
            }
        }
    }

    // ---- pathfinding & fire ----

    /**
     * Mobs route around an intact, undisguised bundle as if it were magma (a high cost, not a wall: if it's the
     * only way through, they'll still walk on it). Crunched or leaf-covered bundles are ordinary ground.
     */
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        if (state.getValue(CRUNCHED) || state.getValue(LEAFY)) return null;
        if (mob != null && mob.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) return null;
        return PathType.DAMAGE_FIRE;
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
