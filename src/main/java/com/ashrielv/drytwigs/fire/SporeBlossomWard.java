package com.ashrielv.drytwigs.fire;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.LongConsumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SporeBlossomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Spore blossoms put out fire in the box they fill with particles: once a second, each one extinguishes the fire
 * nearest to it.
 *
 * <p>No blocks are scanned to do that. Per level there is an index of
 * <ul>
 *   <li>blossoms, by chunk: found when the chunk loads, then kept current by block changes. Each chunk's blossoms get
 *       one tick out of every {@value #INTERVAL}, which spreads the work;
 *   <li>fires, by chunk section: a section is read once, the first time a blossom covers it, then kept current by block
 *       changes. Sections no blossom covers are never read or tracked.
 * </ul>
 * So a check is a handful of map lookups, plus a look at the fires actually burning nearby.
 */
public final class SporeBlossomWard {
    /** Same box as {@link SporeBlossomBlock#animateTick}: 10 blocks sideways, and the blossom's layer plus 9 below. */
    public static final int RADIUS = 10;
    public static final int DEPTH = 9;
    public static final int INTERVAL = 20;

    private static final Predicate<BlockState> IS_FIRE = state -> state.is(BlockTags.FIRE);
    private static final Predicate<BlockState> IS_BLOSSOM = state -> state.getBlock() instanceof SporeBlossomBlock;

    /** Only levels that have had a blossom have an index. Server thread only. */
    private static final Map<ServerLevel, Index> INDEXES = new IdentityHashMap<>();

    private SporeBlossomWard() {}

    private static final class Index {
        /** Blossom positions by chunk, split into one group of chunks per tick of the interval. */
        private final Long2ObjectOpenHashMap<LongOpenHashSet>[] blossoms;
        /** Fire positions by chunk, then by section index. A null section hasn't been read yet. */
        private final Long2ObjectOpenHashMap<LongOpenHashSet[]> fires = new Long2ObjectOpenHashMap<>();
        private final LongArrayList due = new LongArrayList();
        private int tick;

        @SuppressWarnings("unchecked")
        private Index() {
            blossoms = new Long2ObjectOpenHashMap[INTERVAL];
            for (int i = 0; i < INTERVAL; i++) blossoms[i] = new Long2ObjectOpenHashMap<>();
        }

        private Long2ObjectOpenHashMap<LongOpenHashSet> blossomGroup(long chunk) {
            return blossoms[(int) Long.remainderUnsigned(HashCommon.mix(chunk), INTERVAL)];
        }

        private void addBlossom(long chunk, long pos) {
            blossomGroup(chunk).computeIfAbsent(chunk, c -> new LongOpenHashSet(4)).add(pos);
        }

        private void removeBlossom(long chunk, long pos) {
            Long2ObjectOpenHashMap<LongOpenHashSet> group = blossomGroup(chunk);
            LongOpenHashSet inChunk = group.get(chunk);
            if (inChunk != null && inChunk.remove(pos) && inChunk.isEmpty()) group.remove(chunk);
        }

        /** The fires in one section, reading the section if this is the first time it is asked for. */
        @Nullable
        private LongOpenHashSet firesIn(ServerLevel level, int chunkX, int chunkZ, int section) {
            long key = ChunkPos.asLong(chunkX, chunkZ);
            LongOpenHashSet[] inChunk = fires.get(key);
            if (inChunk != null && inChunk[section] != null) return inChunk[section];
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) return null;
            if (inChunk == null) fires.put(key, inChunk = new LongOpenHashSet[chunk.getSectionsCount()]);
            LongOpenHashSet found = new LongOpenHashSet(0);
            find(chunk, section, IS_FIRE, found::add);
            return inChunk[section] = found;
        }
    }

    private static Index index(ServerLevel level) {
        return INDEXES.computeIfAbsent(level, l -> new Index());
    }

    /** Reports matching blocks of a chunk section. Asks its palette first, so a section without any costs next to nothing. */
    private static void find(LevelChunk chunk, int sectionIndex, Predicate<BlockState> wanted, LongConsumer found) {
        LevelChunkSection section = chunk.getSection(sectionIndex);
        if (section.hasOnlyAir() || !section.maybeHas(wanted)) return;
        int minX = chunk.getPos().getMinBlockX();
        int minY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(sectionIndex));
        int minZ = chunk.getPos().getMinBlockZ();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (wanted.test(section.getBlockState(x, y, z))) found.accept(BlockPos.asLong(minX + x, minY + y, minZ + z));
                }
            }
        }
    }

    // ---------- keeping the index current ----------

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        long key = chunk.getPos().toLong();
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            find(chunk, i, IS_BLOSSOM, pos -> index(level).addBlossom(key, pos));
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Index index = INDEXES.get(level);
        if (index == null) return;
        long key = event.getChunk().getPos().toLong();
        index.blossomGroup(key).remove(key);
        index.fires.remove(key);
    }

    public static void onLevelUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) INDEXES.remove(level);
    }

    /** Called for every block change on the server, so it stays trivial for everything but blossoms and fire. */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        // World generation reports what it places too, from its own threads and before it is in the level. Those blossoms
        // are found like saved ones.
        if (!level.getServer().isSameThread()) return;
        boolean blossom = IS_BLOSSOM.test(newState);
        if (blossom != IS_BLOSSOM.test(oldState)) {
            if (blossom) {
                index(level).addBlossom(ChunkPos.asLong(pos), pos.asLong());
            } else {
                index(level).removeBlossom(ChunkPos.asLong(pos), pos.asLong());
            }
        }

        Index index = INDEXES.get(level);
        if (index == null || index.fires.isEmpty()) return;
        boolean fire = IS_FIRE.test(newState);
        if (fire == IS_FIRE.test(oldState)) return;
        LongOpenHashSet[] inChunk = index.fires.get(ChunkPos.asLong(pos));
        LongOpenHashSet inSection = inChunk == null ? null : inChunk[level.getSectionIndex(pos.getY())];
        if (inSection == null) return; // not read yet
        if (fire) {
            inSection.add(pos.asLong());
        } else {
            inSection.remove(pos.asLong());
        }
    }

    // ---------- the check ----------

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Index index = INDEXES.get(level);
        if (index == null || !level.tickRateManager().runsNormally()) return;
        index.tick = (index.tick + 1) % INTERVAL;
        Long2ObjectOpenHashMap<LongOpenHashSet> group = index.blossoms[index.tick];
        if (group.isEmpty() || !DryTwigsConfig.BLOSSOMS_ENABLED.get()) return;
        // With fire ticking off, fires neither spread nor go out by themselves, so blossoms leave them be too.
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;

        // Collected first: putting a fire out changes blocks, which may change the index.
        LongArrayList due = index.due;
        due.clear();
        for (Long2ObjectMap.Entry<LongOpenHashSet> entry : group.long2ObjectEntrySet()) {
            if (level.shouldTickBlocksAt(entry.getLongKey())) due.addAll(entry.getValue());
        }
        int limit = DryTwigsConfig.BLOSSOM_FIRES_PER_SECOND.get();
        for (int i = 0; i < due.size(); i++) {
            extinguishNearest(level, BlockPos.of(due.getLong(i)), limit);
        }
    }

    /** Puts out up to {@code limit} of the fires nearest to the blossom, and returns how many that was. */
    public static int extinguishNearest(ServerLevel level, BlockPos blossom, int limit) {
        Index index = index(level);
        int extinguished = 0;
        while (extinguished < limit) {
            BlockPos fire = nearestFire(level, index, blossom);
            if (fire == null) break;
            if (IS_FIRE.test(level.getBlockState(fire))) {
                smother(level, fire);
                extinguished++;
            }
            // Normally gone from the index by now. This also covers fires removed without a block update.
            LongOpenHashSet inSection = index.firesIn(level, SectionPos.blockToSectionCoord(fire.getX()),
                    SectionPos.blockToSectionCoord(fire.getZ()), level.getSectionIndex(fire.getY()));
            if (inSection != null) inSection.remove(fire.asLong());
        }
        return extinguished;
    }

    @Nullable
    private static BlockPos nearestFire(ServerLevel level, Index index, BlockPos blossom) {
        int bx = blossom.getX();
        int by = blossom.getY();
        int bz = blossom.getZ();
        int minSection = Math.max(level.getSectionIndex(by - DEPTH), 0);
        int maxSection = Math.min(level.getSectionIndex(by), level.getSectionsCount() - 1);
        int maxChunkX = SectionPos.blockToSectionCoord(bx + RADIUS);
        int maxChunkZ = SectionPos.blockToSectionCoord(bz + RADIUS);
        long nearest = 0;
        int nearestDistance = Integer.MAX_VALUE;
        for (int cx = SectionPos.blockToSectionCoord(bx - RADIUS); cx <= maxChunkX; cx++) {
            for (int cz = SectionPos.blockToSectionCoord(bz - RADIUS); cz <= maxChunkZ; cz++) {
                for (int section = minSection; section <= maxSection; section++) {
                    LongOpenHashSet fires = index.firesIn(level, cx, cz, section);
                    if (fires == null || fires.isEmpty()) continue;
                    for (LongIterator it = fires.iterator(); it.hasNext(); ) {
                        long fire = it.nextLong();
                        int dx = BlockPos.getX(fire) - bx;
                        int down = by - BlockPos.getY(fire);
                        int dz = BlockPos.getZ(fire) - bz;
                        if (Math.abs(dx) > RADIUS || Math.abs(dz) > RADIUS || down < 0 || down > DEPTH) continue;
                        int distance = dx * dx + down * down + dz * dz;
                        if (distance < nearestDistance) {
                            nearestDistance = distance;
                            nearest = fire;
                        }
                    }
                }
            }
        }
        return nearestDistance == Integer.MAX_VALUE ? null : BlockPos.of(nearest);
    }

    private static void smother(ServerLevel level, BlockPos fire) {
        level.removeBlock(fire, false);
        level.levelEvent(LevelEvent.SOUND_EXTINGUISH_FIRE, fire, 0);
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, fire.getX() + 0.5, fire.getY() + 0.5, fire.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
    }
}
