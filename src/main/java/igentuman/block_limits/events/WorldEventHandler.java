package igentuman.block_limits.events;

import igentuman.block_limits.cache.BlockLimitCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraft.server.level.ServerLevel;

import static igentuman.block_limits.Main.MODID;

@Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class WorldEventHandler
{
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END)
        {
            BlockLimitCache.INSTANCE.tick();
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event)
    {
        if (event.getLevel().isClientSide()) return;
        BlockLimitCache.INSTANCE.evictChunk(new ChunkPos(event.getChunk().getPos().x, event.getChunk().getPos().z));
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event)
    {
        BlockLimitCache.INSTANCE = new BlockLimitCache();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event)
    {
        BlockLimitCache.INSTANCE.clear();
    }
}
