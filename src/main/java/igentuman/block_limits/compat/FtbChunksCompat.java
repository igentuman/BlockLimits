package igentuman.block_limits.compat;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class FtbChunksCompat
{
    @Nullable
    public static UUID getClaimId(ServerLevel level, BlockPos pos)
    {
        ChunkDimPos dimPos = new ChunkDimPos(level, pos);
        ClaimedChunk claimed = FTBChunksAPI.api().getManager().getChunk(dimPos);
        if (claimed == null) return null;
        return claimed.getTeamData().getTeam().getTeamId();
    }

    public static List<ChunkPos> getClaimChunks(ServerLevel level, UUID claimId)
    {
        var dimKey = level.dimension();
        Map<UUID, Collection<ClaimedChunk>> byTeam = FTBChunksAPI.api().getManager().getClaimedChunksByTeam(
            c -> c.getTeamData().getTeam().getTeamId().equals(claimId) && c.getPos().dimension().equals(dimKey)
        );
        Collection<ClaimedChunk> chunks = byTeam.get(claimId);
        if (chunks == null) return Collections.emptyList();
        return chunks.stream()
            .map(c -> c.getPos().getChunkPos())
            .collect(Collectors.toList());
    }
}
