package igentuman.block_limits.cache;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;

public class CacheHelper
{
    private static final HashMap<Block, ResourceLocation> BLOCK_ID_CACHE = new HashMap<>();

    public static ResourceLocation getBlockId(Block block)
    {
        return BLOCK_ID_CACHE.computeIfAbsent(block, ForgeRegistries.BLOCKS::getKey);
    }
}
