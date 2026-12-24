package com.ashrielv.drytwigs.fire;

import com.ashrielv.drytwigs.config.DryTwigsConfig;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.LongConsumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * <p>No blocks are scanned to find the fires. Per level there is an index of
 * <ul>
 *   <li>blossoms, by chunk: found when the chunk loads, then kept current by block changes. Each chunk's blossoms get
 *       one tick out of every {@value #INTERVAL}, which spreads the work;
 *   <li>fires, by chunk section: a section is read once, the first time a blossom covers it, then kept current by block
 *       changes. Sections no blossom covers are never read or tracked.
 * </ul>
 * So a check is a handful of map lookups, plus a look at the fires actually burning nearby.
 *
 * <p>Some levels load and unload the sections of a chunk separately, as players move up and down (with Better Cubic
 * Chunks, for example). No event or block change tells of that, so the index looks for itself:
 * <ul>
 *   <li>the sections around fires that burn and around players are searched for blossoms, once for as long as they stay
 *       the same section and something keeps asking;
 *   <li>a blossom that turns out to be gone is forgotten, and so are the fires of a section that has been replaced.
 * </ul>
 * Such levels also write into sections that are there already, as the ones around them are generated. So a section whose
 * palette had no fire or no blossom gets another look every second, which costs next to nothing.
 *
 * <p>Such a chunk can have tens of thousands of sections, so nothing here goes through all of them or keeps something
 * for each.
 */
public final class SporeBlossomWard {
    /** Same box as {@link SporeBlossomBlock#animateTick}: 10 blocks sideways, and the blossom's layer plus 9 below. */
    public static final int RADIUS = 10;
    public static final int DEPTH = 9;
    public static final int INTERVAL = 20;

    private static final Predicate<BlockState> IS_FIRE = state -> state.is(BlockTags.FIRE);
    private static final Predicate<BlockState> IS_BLOSSOM = state -> state.getBlock() instanceof SporeBlossomBlock;

    /** Server thread only. */
    private static final Map<ServerLevel, Index> INDEXES = new IdentityHashMap<>();

    private SporeBlossomWard() {}

    private static final class Index {
        /** Blossom positions by chunk, split into one group of chunks per tick of the interval. */
        private final Long2ObjectOpenHashMap<LongOpenHashSet>[] blossoms;
        /** Fires by chunk, then by section index. A missing section hasn't been read yet. */
        private final Long2ObjectOpenHashMap<Int2ObjectMap<SectionFires>> fires = new Long2ObjectOpenHashMap<>();
        /**
         * Sections searched for blossoms since the interval began, and during the one before. Block changes keep what was
         * found current, so the same section isn't read twice in a row. Null for one that couldn't have any.
         */
        private Long2ObjectOpenHashMap<LevelChunkSection> searched = new Long2ObjectOpenHashMap<>();
        private Long2ObjectOpenHashMap<LevelChunkSection> searchedBefore = new Long2ObjectOpenHashMap<>();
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

        /** Forgets a blossom that is no longer there, and that its section was searched: the section may come back. */
        private void forgetBlossom(ChunkPos chunk, BlockPos pos, int section) {
            removeBlossom(chunk.toLong(), pos.asLong());
            long at = SectionPos.asLong(chunk.x, section, chunk.z);
            searched.remove(at);
            searchedBefore.remove(at);
        }

        /** The fires in one section, reading the section if this is the first time it is asked for. */
        @Nullable
        private LongOpenHashSet firesIn(ServerLevel level, int chunkX, int chunkZ, int section) {
            long key = ChunkPos.asLong(chunkX, chunkZ);
            LongOpenHashSet known = knownFires(key, section);
            if (known != null) return known;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) return null;
            LevelChunkSection read = chunk.getSection(section);
            if (!mayHave(read, IS_FIRE)) read = null;
            LongOpenHashSet found = new LongOpenHashSet(0);
            if (read != null) find(chunk, section, IS_FIRE, found::add);
            fires.computeIfAbsent(key, c -> new Int2ObjectArrayMap<>(2)).put(section, new SectionFires(read, found));
            return found;
        }

        /** The fires in one section, or null if it hasn't been read yet. */
        @Nullable
        private LongOpenHashSet knownFires(long chunk, int section) {
            Int2ObjectMap<SectionFires> inChunk = fires.get(chunk);
            SectionFires known = inChunk == null ? null : inChunk.get(section);
            return known == null ? null : known.positions;
        }

        private void beginInterval(ServerLevel level) {
            // Swapped, so sections nobody asks for any more drop out.
            Long2ObjectOpenHashMap<LevelChunkSection> before = searchedBefore;
            searchedBefore = searched;
            searched = before;
            searched.clear();
            forgetReplacedSections(level);
        }

        /** Forgets the fires of sections that are no longer in the level. What replaced them is read when it is needed. */
        private void forgetReplacedSections(ServerLevel level) {
            ObjectIterator<Long2ObjectMap.Entry<Int2ObjectMap<SectionFires>>> it = fires.long2ObjectEntrySet().fastIterator();
            while (it.hasNext()) {
                Long2ObjectMap.Entry<Int2ObjectMap<SectionFires>> entry = it.next();
                LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(entry.getLongKey()), ChunkPos.getZ(entry.getLongKey()));
                if (chunk == null) continue; // about to unload
                Int2ObjectMap<SectionFires> inChunk = entry.getValue();
                inChunk.int2ObjectEntrySet().removeIf(known -> known.getValue().section != chunk.getSection(known.getIntKey()));
                if (inChunk.isEmpty()) it.remove();
            }
        }
    }

    /**
     * The fires found in a section, and the section itself, to tell when another one has taken its place. Null for a
     * section that couldn't have any, so that it is looked at again.
     */
    private record SectionFires(@Nullable LevelChunkSection section, LongOpenHashSet positions) {}

    private static Index index(ServerLevel level) {
        return INDEXES.computeIfAbsent(level, l -> new Index());
    }

    /** With fire ticking off, fires neither spread nor go out by themselves, so blossoms leave them be too. */
    private static boolean active(ServerLevel level) {
        return DryTwigsConfig.BLOSSOMS_ENABLED.get() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
    }

    /** Whether a section may have a matching block, going by its palette. That costs next to nothing. */
    private static boolean mayHave(LevelChunkSection section, Predicate<BlockState> wanted) {
        return !section.hasOnlyAir() && section.maybeHas(wanted);
    }

    /** Reports matching blocks of a chunk section. Ask {@link #mayHave} first: this goes through all of them. */
    private static void find(LevelChunk chunk, int sectionIndex, Predicate<BlockState> wanted, LongConsumer found) {
        LevelChunkSection section = chunk.getSection(sectionIndex);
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
        // The chunk's own search, which only goes through the loaded sections where those load separately.
        chunk.findBlocks(IS_BLOSSOM, (pos, state) -> index(level).addBlossom(key, pos.asLong()));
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
        // and fires are found like saved ones.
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
        LongOpenHashSet inSection = index.knownFires(ChunkPos.asLong(pos), level.getSectionIndex(pos.getY()));
        if (inSection == null) return; // not read yet
        if (fire) {
            inSection.add(pos.asLong());
        } else {
            inSection.remove(pos.asLong());
        }
    }

    /** A burning fire looks for the blossoms that reach it, and makes sure it is known itself. */
    public static void onFireTick(ServerLevel level, BlockPos fire) {
        if (!active(level)) return;
        Index index = index(level);
        findBlossoms(level, index, fire.offset(-RADIUS, 0, -RADIUS), fire.offset(RADIUS, DEPTH, RADIUS));
        LongOpenHashSet inSection = index.knownFires(ChunkPos.asLong(fire), level.getSectionIndex(fire.getY()));
        if (inSection != null) inSection.add(fire.asLong());
    }

    /** Indexes the blossoms in every loaded section between two corners, except in those searched before. */
    private static void findBlossoms(ServerLevel level, Index index, BlockPos from, BlockPos to) {
        int minSection = Math.max(level.getSectionIndex(from.getY()), 0);
        int maxSection = Math.min(level.getSectionIndex(to.getY()), level.getSectionsCount() - 1);
        int maxChunkX = SectionPos.blockToSectionCoord(to.getX());
        int maxChunkZ = SectionPos.blockToSectionCoord(to.getZ());
        for (int cx = SectionPos.blockToSectionCoord(from.getX()); cx <= maxChunkX; cx++) {
            for (int cz = SectionPos.blockToSectionCoord(from.getZ()); cz <= maxChunkZ; cz++) {
                for (int section = minSection; section <= maxSection; section++) {
                    long at = SectionPos.asLong(cx, section, cz);
                    if (index.searched.containsKey(at)) continue;
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) continue;
                    LevelChunkSection read = chunk.getSection(section);
                    if (!mayHave(read, IS_BLOSSOM)) read = null;
                    index.searched.put(at, read);
                    if (read == null || read == index.searchedBefore.get(at)) continue;
                    long key = chunk.getPos().toLong();
                    find(chunk, section, IS_BLOSSOM, pos -> index.addBlossom(key, pos));
                }
            }
        }
    }

    // ---------- the check ----------

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        // A level needs no index until it has a blossom, a burning fire or a player.
        Index index = level.players().isEmpty() ? INDEXES.get(level) : index(level);
        if (index == null) return;
        index.tick = (index.tick + 1) % INTERVAL;
        if (index.tick == 0) index.beginInterval(level);
        if (!active(level)) return;
        // Soul fire never ticks, and fire placed by world generation doesn't start to, so those can't look for blossoms
        // themselves. Each player has one tick of the interval, which spreads the work.
        for (ServerPlayer player : level.players()) {
            if ((player.getId() + index.tick) % INTERVAL != 0) continue;
            BlockPos at = player.blockPosition();
            findBlossoms(level, index, at.offset(-16, -16, -16), at.offset(16, 16, 16));
        }
        Long2ObjectOpenHashMap<LongOpenHashSet> group = index.blossoms[index.tick];
        if (group.isEmpty()) return;

        // Collected first: putting a fire out changes blocks, which may change the index.
        LongArrayList due = index.due;
        due.clear();
        for (Long2ObjectMap.Entry<LongOpenHashSet> entry : group.long2ObjectEntrySet()) {
            if (level.shouldTickBlocksAt(entry.getLongKey())) due.addAll(entry.getValue());
        }
        int limit = DryTwigsConfig.BLOSSOM_FIRES_PER_SECOND.get();
        for (int i = 0; i < due.size(); i++) {
            BlockPos blossom = BlockPos.of(due.getLong(i));
            ChunkPos at = new ChunkPos(blossom);
            LevelChunk chunk = level.getChunkSource().getChunkNow(at.x, at.z);
            if (chunk == null) continue;
            if (IS_BLOSSOM.test(chunk.getBlockState(blossom))) {
                extinguishNearest(level, blossom, limit);
            } else {
                // Its section was unloaded, or it was removed without a block update.
                index.forgetBlossom(at, blossom, chunk.getSectionIndex(blossom.getY()));
            }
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
