package igentuman.block_limits.cache;

import igentuman.block_limits.Config;
import igentuman.block_limits.compat.ClaimResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public class BlockLimitCache
{
    public static BlockLimitCache INSTANCE = new BlockLimitCache();

    static class CacheEntry
    {
        final Map<ResourceLocation, Set<Long>> blocks = new HashMap<>();
        int ttl;

        CacheEntry(int ttl)
        {
            this.ttl = ttl;
        }
    }

    private final Map<Long, CacheEntry> chunkCache = new HashMap<>();

    public void onBlockPlaced(ResourceLocation blockId, BlockPos pos, ServerLevel level)
    {
        if (!Config.TRACKED_BLOCKS.contains(blockId)) return;

        CacheEntry chunkEntry = getOrInitChunk(new ChunkPos(pos), level);
        chunkEntry.blocks.computeIfAbsent(blockId, k -> new HashSet<>()).add(pos.asLong());
    }

    public void onBlockRemoved(ResourceLocation blockId, BlockPos pos, ServerLevel level)
    {
        if (!Config.TRACKED_BLOCKS.contains(blockId)) return;

        long key = new ChunkPos(pos).toLong();
        CacheEntry chunkEntry = chunkCache.get(key);
        if (chunkEntry != null)
        {
            Set<Long> positions = chunkEntry.blocks.get(blockId);
            if (positions != null)
            {
                positions.remove(pos.asLong());
            }
            chunkEntry.ttl = Config.CACHE_TTL_TICKS;
        }
    }

    public int passiveCountInChunk(ResourceLocation blockId, ChunkPos chunk, ServerLevel level)
    {
        if (!chunkCache.containsKey(chunk.toLong()))  return 0;
        CacheEntry entry = getOrInitChunk(chunk, level);
        Set<Long> positions = entry.blocks.get(blockId);
        return positions == null ? 0 : positions.size();
    }

    public int countInChunk(ResourceLocation blockId, BlockPos pos, ServerLevel level)
    {
        CacheEntry entry = getOrInitChunk(new ChunkPos(pos), level);
        Set<Long> positions = entry.blocks.get(blockId);
        if(positions == null) {
            return 0;
        }
        if(positions.size() == 1 && positions.contains(pos.asLong())) {
            return 0;
        }
        return positions.size();
    }

    public int countInChunk(ResourceLocation blockId, ChunkPos chunk, ServerLevel level)
    {
        CacheEntry entry = getOrInitChunk(chunk, level);
        Set<Long> positions = entry.blocks.get(blockId);
        return positions == null ? 0 : positions.size();
    }

    public int countInClaim(ResourceLocation blockId, UUID claimId, ServerLevel level)
    {
        int total = 0;
        for (ChunkPos chunkPos : ClaimResolver.getClaimChunks(level, claimId))
        {
            total += countInChunk(blockId, chunkPos, level);
        }
        return total;
    }

    public Set<Long> positionsInChunk(ResourceLocation blockId, ChunkPos chunk)
    {
        CacheEntry entry = chunkCache.get(chunk.toLong());
        if (entry == null) return Collections.emptySet();
        return entry.blocks.getOrDefault(blockId, Collections.emptySet());
    }

    public void tick()
    {
        chunkCache.values().removeIf(e -> --e.ttl < 1);
    }

    public void evictChunk(ChunkPos pos)
    {
        chunkCache.remove(pos.toLong());
    }

    public void clear()
    {
        chunkCache.clear();
    }

    private CacheEntry getOrInitChunk(ChunkPos chunkPos, ServerLevel level)
    {
        long key = chunkPos.toLong();
        CacheEntry entry = chunkCache.get(key);
        if (entry == null)
        {
            entry = scanChunk(level.getChunk(chunkPos.x, chunkPos.z));
            chunkCache.put(key, entry);
        }
        entry.ttl = Config.CACHE_TTL_TICKS;
        return entry;
    }

    private CacheEntry scanChunk(LevelChunk chunk)
    {
        CacheEntry entry = new CacheEntry(Config.CACHE_TTL_TICKS);
        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX();
        int minZ = chunkPos.getMinBlockZ();

        LevelChunkSection[] sections = chunk.getSections();
        for (int sectionIdx = 0; sectionIdx < sections.length; sectionIdx++)
        {
            LevelChunkSection section = sections[sectionIdx];
            if (section == null || section.hasOnlyAir()) continue;

            int baseY = chunk.getSectionYFromSectionIndex(sectionIdx) << 4;

            for (int x = 0; x < 16; x++)
            {
                for (int y = 0; y < 16; y++)
                {
                    for (int z = 0; z < 16; z++)
                    {
                        var state = section.getBlockState(x, y, z);
                        ResourceLocation blockId = CacheHelper.getBlockId(state.getBlock());
                        if (blockId != null && Config.TRACKED_BLOCKS.contains(blockId))
                        {
                            BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                            entry.blocks.computeIfAbsent(blockId, k -> new HashSet<>()).add(pos.asLong());
                        }
                    }
                }
            }
        }
        return entry;
    }
}
