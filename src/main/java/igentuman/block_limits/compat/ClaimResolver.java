package igentuman.block_limits.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ClaimResolver
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean ftbChunksPresent = false;

    public static void init()
    {
        ftbChunksPresent = ModList.get().isLoaded("ftbchunks");
        if (ftbChunksPresent)
        {
            LOGGER.info("[BlockLimits] FTB Chunks detected — claim limits enabled.");
        }
    }

    @Nullable
    public static UUID getClaimAt(ServerLevel level, BlockPos pos)
    {
        if (!ftbChunksPresent) return null;
        try
        {
            return FtbChunksCompat.getClaimId(level, pos);
        }
        catch (Throwable t)
        {
            LOGGER.warn("[BlockLimits] FTB Chunks claim lookup failed: {}", t.getMessage());
            return null;
        }
    }

    public static List<ChunkPos> getClaimChunks(ServerLevel level, UUID claimId)
    {
        if (!ftbChunksPresent) return Collections.emptyList();
        try
        {
            return FtbChunksCompat.getClaimChunks(level, claimId);
        }
        catch (Throwable t)
        {
            LOGGER.warn("[BlockLimits] FTB Chunks claim chunk lookup failed: {}", t.getMessage());
            return Collections.emptyList();
        }
    }
}
