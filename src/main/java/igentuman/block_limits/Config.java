package igentuman.block_limits;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.*;

import static igentuman.block_limits.Main.MODID;

@Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> CHUNK_LIMIT_ENTRIES = BUILDER
            .comment("Per-chunk block limits. Format: \"modid:blockname=count\"")
            .defineListAllowEmpty("chunk_limits", List.of("minecraft:beacon=1", "minecraft:conduit=2"), Config::validateLimitEntry);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> CLAIM_LIMIT_ENTRIES = BUILDER
            .comment("Per-FTB-claim block limits. Format: \"modid:blockname=count\"")
            .defineListAllowEmpty("claim_limits", List.of("minecraft:beacon=3"), Config::validateLimitEntry);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> ADJACENCY_RULE_ENTRIES = BUILDER
            .comment("Adjacency rules. Format: \"modid:blockname=modid:forbidden1,modid:forbidden2\"")
            .defineListAllowEmpty("adjacency_rules", List.of("minecraft:tnt=minecraft:lava,minecraft:fire"), Config::validateAdjacencyEntry);

    private static final ForgeConfigSpec.IntValue CACHE_TTL = BUILDER
            .comment("How many server ticks before an idle cache entry is evicted (default: 6000 = 5 minutes)")
            .defineInRange("cache_ttl_ticks", 6000, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.IntValue NOTIFY_RADIUS_VALUE = BUILDER
            .comment("Radius in blocks within which nearby players are notified when a block placement is denied (0 = only notify the placer)")
            .defineInRange("notify_radius", 32, 0, 256);

    private static final ForgeConfigSpec.BooleanValue PASSIVE_MODE_VALUE = BUILDER
            .comment("When true, violations are reported to nearby players but block placements are NOT cancelled")
            .define("passive_mode", false);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    public static final Map<ResourceLocation, Integer> CHUNK_LIMITS = new HashMap<>();
    public static final Map<ResourceLocation, Integer> CLAIM_LIMITS = new HashMap<>();
    public static final Map<ResourceLocation, Set<ResourceLocation>> ADJACENCY_RULES = new HashMap<>();
    public static final Set<ResourceLocation> TRACKED_BLOCKS = new HashSet<>();
    public static int CACHE_TTL_TICKS = 6000;
    public static int NOTIFY_RADIUS = 32;
    public static boolean PASSIVE_MODE = false;

    private static boolean validateLimitEntry(final Object obj)
    {
        if (!(obj instanceof String s)) return false;
        String[] parts = s.split("=", 2);
        if (parts.length != 2) return false;
        try
        {
            ResourceLocation.tryParse(parts[0].trim());
            int count = Integer.parseInt(parts[1].trim());
            return count > 0;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    private static boolean validateAdjacencyEntry(final Object obj)
    {
        if (!(obj instanceof String s)) return false;
        String[] parts = s.split("=", 2);
        if (parts.length != 2) return false;
        try
        {
            ResourceLocation.tryParse(parts[0].trim());
            return true;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event)
    {
        CACHE_TTL_TICKS = CACHE_TTL.get();
        NOTIFY_RADIUS = NOTIFY_RADIUS_VALUE.get();
        PASSIVE_MODE = PASSIVE_MODE_VALUE.get();

        CHUNK_LIMITS.putAll(parseLimitMap(CHUNK_LIMIT_ENTRIES.get()));
        CLAIM_LIMITS.putAll(parseLimitMap(CLAIM_LIMIT_ENTRIES.get()));
        ADJACENCY_RULES.putAll(parseAdjacencyMap(ADJACENCY_RULE_ENTRIES.get()));
        TRACKED_BLOCKS.addAll(CHUNK_LIMITS.keySet());
        TRACKED_BLOCKS.addAll(CLAIM_LIMITS.keySet());
        TRACKED_BLOCKS.addAll(ADJACENCY_RULES.keySet());
        for (Set<ResourceLocation> neighbours : ADJACENCY_RULES.values())
        {
            TRACKED_BLOCKS.addAll(neighbours);
        }
    }

    private static Map<ResourceLocation, Integer> parseLimitMap(List<? extends String> entries)
    {
        Map<ResourceLocation, Integer> result = new HashMap<>();
        for (String entry : entries)
        {
            String[] parts = entry.split("=", 2);
            if (parts.length != 2)
            {
                LOGGER.warn("[BlockLimits] Skipping invalid limit entry: {}", entry);
                continue;
            }
            try
            {
                ResourceLocation id = ResourceLocation.tryParse(parts[0].trim());
                int count = Integer.parseInt(parts[1].trim());
                result.put(id, count);
            }
            catch (Exception e)
            {
                LOGGER.warn("[BlockLimits] Skipping invalid limit entry: {} ({})", entry, e.getMessage());
            }
        }
        return result;
    }

    private static Map<ResourceLocation, Set<ResourceLocation>> parseAdjacencyMap(List<? extends String> entries)
    {
        Map<ResourceLocation, Set<ResourceLocation>> result = new HashMap<>();
        for (String entry : entries)
        {
            String[] parts = entry.split("=", 2);
            if (parts.length != 2)
            {
                LOGGER.warn("[BlockLimits] Skipping invalid adjacency entry: {}", entry);
                continue;
            }
            try
            {
                ResourceLocation id = ResourceLocation.tryParse(parts[0].trim());
                Set<ResourceLocation> forbidden = new HashSet<>();
                for (String neighbour : parts[1].trim().split(","))
                {
                    String trimmed = neighbour.trim();
                    if (!trimmed.isEmpty())
                    {
                        forbidden.add(ResourceLocation.tryParse(trimmed));
                    }
                }
                result.put(id, forbidden);
            }
            catch (Exception e)
            {
                LOGGER.warn("[BlockLimits] Skipping invalid adjacency entry: {} ({})", entry, e.getMessage());
            }
        }
        return result;
    }
}
