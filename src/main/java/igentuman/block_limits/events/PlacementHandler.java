package igentuman.block_limits.events;

import igentuman.block_limits.Config;
import igentuman.block_limits.cache.BlockLimitCache;
import igentuman.block_limits.cache.CacheHelper;
import igentuman.block_limits.compat.ClaimResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static igentuman.block_limits.Main.MODID;

@Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class PlacementHandler
{
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event)
    {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;

        BlockState state = event.getPlacedBlock();
        ResourceLocation blockId = CacheHelper.getBlockId(state.getBlock());
        if (blockId == null || !Config.TRACKED_BLOCKS.contains(blockId)) return;

        BlockPos pos = event.getPos();
        ServerLevel serverLevel = (ServerLevel) level;

        Component denial = validate(blockId, pos, serverLevel);
        if (denial != null)
        {
            if (Config.PASSIVE_MODE)
            {
                notifyNearbyPlayers(denial, pos, serverLevel);
            }
            else
            {
                event.setCanceled(true);
                BlockLimitCache.INSTANCE.onBlockRemoved(blockId, pos, serverLevel);
                Block.dropResources(state, serverLevel, pos, null, event.getEntity(), ItemStack.EMPTY);
                notifyNearbyPlayers(denial, pos, serverLevel);
                return;
            }
        }

        BlockLimitCache.INSTANCE.onBlockPlaced(blockId, pos, serverLevel);
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event)
    {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;

        BlockState state = event.getState();
        ResourceLocation blockId = CacheHelper.getBlockId(state.getBlock());
        if (blockId == null || !Config.TRACKED_BLOCKS.contains(blockId)) return;

        BlockPos pos = event.getPos();
        ServerLevel serverLevel = (ServerLevel) level;
        BlockLimitCache.INSTANCE.onBlockRemoved(blockId, pos, serverLevel);
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event)
    {
        Level level = event.getLevel();
        if (level.isClientSide()) return;

        ServerLevel serverLevel = (ServerLevel) level;
        for (BlockPos pos : event.getAffectedBlocks())
        {
            BlockState state = level.getBlockState(pos);
            ResourceLocation blockId = CacheHelper.getBlockId(state.getBlock());
            if (blockId != null && Config.TRACKED_BLOCKS.contains(blockId))
            {
                BlockLimitCache.INSTANCE.onBlockRemoved(blockId, pos, serverLevel);
            }
        }
    }

    public static Component validate(ResourceLocation blockId, BlockPos pos, ServerLevel level)
    {
        Integer chunkLimit = Config.CHUNK_LIMITS.get(blockId);
        if (chunkLimit != null)
        {
            int count = BlockLimitCache.INSTANCE.countInChunk(blockId, pos, level);
            if (count >= chunkLimit)
            {
                return Component.literal("[BlockLimits] Max " + chunkLimit + " " + blockId + " per chunk").withStyle(ChatFormatting.RED);
            }
        }

        UUID claimId = ClaimResolver.getClaimAt(level, pos);
        if (claimId != null)
        {
            Integer claimLimit = Config.CLAIM_LIMITS.get(blockId);
            if (claimLimit != null)
            {
                int count = BlockLimitCache.INSTANCE.countInClaim(blockId, claimId, level);
                if (count >= claimLimit)
                {
                    return Component.literal("[BlockLimits] Max " + claimLimit + " " + blockId + " per claim").withStyle(ChatFormatting.RED);
                }
            }
        }

        Set<ResourceLocation> forbidden = Config.ADJACENCY_RULES.get(blockId);
        if (forbidden != null)
        {
            for (Direction dir : Direction.values())
            {
                BlockState neighbourState = level.getBlockState(pos.relative(dir));
                ResourceLocation neighbourId = CacheHelper.getBlockId(neighbourState.getBlock());
                if (neighbourId != null && forbidden.contains(neighbourId))
                {
                    return Component.literal("[BlockLimits] Not allowed to place " + blockId + " next to " + neighbourId).withStyle(ChatFormatting.RED);
                }
            }
        }

        return null;
    }

    @SubscribeEvent
    public static void onPistonPre(PistonEvent.Pre event)
    {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;
        ServerLevel serverLevel = (ServerLevel) level;

        boolean isRetract = event.getPistonMoveType() == PistonEvent.PistonMoveType.RETRACT;
        Direction moveDir = isRetract ? event.getDirection().getOpposite() : event.getDirection();

        PistonStructureResolver resolver = event.getStructureHelper();
        if (!resolver.resolve()) return;

        List<BlockPos> toMove = resolver.getToPush();
        if (toMove.isEmpty()) return;

        Map<ChunkPos, Map<ResourceLocation, Integer>> chunkDeltas = new HashMap<>();
        Map<UUID, Map<ResourceLocation, Integer>> claimDeltas = new HashMap<>();
        Set<ChunkPos> chunksToEvict = new HashSet<>();

        Set<Long> movingPositions = new HashSet<>();
        for (BlockPos pos : toMove)
        {
            movingPositions.add(pos.asLong());
        }

        for (BlockPos pos : toMove)
        {
            BlockState state = level.getBlockState(pos);
            ResourceLocation blockId = CacheHelper.getBlockId(state.getBlock());
            if (blockId == null || !Config.TRACKED_BLOCKS.contains(blockId)) continue;

            ChunkPos srcChunk = new ChunkPos(pos);
            BlockPos newPos = pos.relative(moveDir);
            ChunkPos dstChunk = new ChunkPos(newPos);

            chunksToEvict.add(srcChunk);
            chunksToEvict.add(dstChunk);

            if (!srcChunk.equals(dstChunk))
            {
                if (Config.CHUNK_LIMITS.containsKey(blockId))
                {
                    chunkDeltas.computeIfAbsent(dstChunk, k -> new HashMap<>()).merge(blockId, 1, Integer::sum);
                }

                UUID srcClaim = ClaimResolver.getClaimAt(serverLevel, pos);
                UUID dstClaim = ClaimResolver.getClaimAt(serverLevel, newPos);
                if (dstClaim != null && !dstClaim.equals(srcClaim) && Config.CLAIM_LIMITS.containsKey(blockId))
                {
                    claimDeltas.computeIfAbsent(dstClaim, k -> new HashMap<>()).merge(blockId, 1, Integer::sum);
                }
            }

            Set<ResourceLocation> forbidden = Config.ADJACENCY_RULES.get(blockId);
            for (Direction dir : Direction.values())
            {
                BlockPos neighbour = newPos.relative(dir);
                if (movingPositions.contains(neighbour.asLong())) continue;

                BlockState neighbourState = level.getBlockState(neighbour);
                ResourceLocation neighbourId = CacheHelper.getBlockId(neighbourState.getBlock());
                if (neighbourId == null) continue;

                if (forbidden != null && forbidden.contains(neighbourId))
                {
                    Component denial = Component.literal("[BlockLimits] Piston would place " + blockId + " next to " + neighbourId).withStyle(ChatFormatting.RED);
                    notifyNearbyPlayers(denial, event.getPos(), serverLevel);
                    if (!Config.PASSIVE_MODE)
                    {
                        event.setCanceled(true);
                        return;
                    }
                }

                Set<ResourceLocation> neighbourForbidden = Config.ADJACENCY_RULES.get(neighbourId);
                if (neighbourForbidden != null && neighbourForbidden.contains(blockId))
                {
                    Component denial = Component.literal("[BlockLimits] Piston would place " + blockId + " next to " + neighbourId).withStyle(ChatFormatting.RED);
                    notifyNearbyPlayers(denial, event.getPos(), serverLevel);
                    if (!Config.PASSIVE_MODE)
                    {
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }

        for (Map.Entry<ChunkPos, Map<ResourceLocation, Integer>> entry : chunkDeltas.entrySet())
        {
            ChunkPos chunk = entry.getKey();
            for (Map.Entry<ResourceLocation, Integer> blockEntry : entry.getValue().entrySet())
            {
                ResourceLocation blockId = blockEntry.getKey();
                int delta = blockEntry.getValue();
                Integer limit = Config.CHUNK_LIMITS.get(blockId);
                if (limit == null) continue;
                int current = BlockLimitCache.INSTANCE.countInChunk(blockId, chunk, serverLevel);
                if (current + delta > limit)
                {
                    Component denial = Component.literal("[BlockLimits] Piston would exceed max " + limit + " " + blockId + " per chunk").withStyle(ChatFormatting.RED);
                    notifyNearbyPlayers(denial, event.getPos(), serverLevel);
                    if (!Config.PASSIVE_MODE)
                    {
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }

        for (Map.Entry<UUID, Map<ResourceLocation, Integer>> entry : claimDeltas.entrySet())
        {
            UUID claimId = entry.getKey();
            for (Map.Entry<ResourceLocation, Integer> blockEntry : entry.getValue().entrySet())
            {
                ResourceLocation blockId = blockEntry.getKey();
                int delta = blockEntry.getValue();
                Integer limit = Config.CLAIM_LIMITS.get(blockId);
                if (limit == null) continue;
                int current = BlockLimitCache.INSTANCE.countInClaim(blockId, claimId, serverLevel);
                if (current + delta > limit)
                {
                    Component denial = Component.literal("[BlockLimits] Piston would exceed max " + limit + " " + blockId + " per claim").withStyle(ChatFormatting.RED);
                    notifyNearbyPlayers(denial, event.getPos(), serverLevel);
                    if (!Config.PASSIVE_MODE)
                    {
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }

        for (ChunkPos chunk : chunksToEvict)
        {
            BlockLimitCache.INSTANCE.evictChunk(chunk);
        }
    }

    private static void notifyNearbyPlayers(Component message, BlockPos pos, ServerLevel level)
    {
        double radiusSq = (double) Config.NOTIFY_RADIUS * Config.NOTIFY_RADIUS;
        List<ServerPlayer> players = level.getPlayers(player ->
                player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radiusSq
        );
        for (ServerPlayer player : players)
        {
            player.sendSystemMessage(message);
        }
    }

}
