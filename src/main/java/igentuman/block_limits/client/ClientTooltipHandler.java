package igentuman.block_limits.client;

import igentuman.block_limits.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

public class ClientTooltipHandler
{
    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event)
    {
        Item item = event.getItemStack().getItem();
        if (!(item instanceof BlockItem blockItem)) return;
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(blockItem.getBlock());
        if (blockId == null) return;

        Integer chunkLimit = Config.CHUNK_LIMITS.get(blockId);
        if (chunkLimit != null)
        {
            event.getToolTip().add(Component.translatable("block_limits.tooltip.chunk_limit", chunkLimit).withStyle(ChatFormatting.GOLD));
        }

        Integer claimLimit = Config.CLAIM_LIMITS.get(blockId);
        if (claimLimit != null)
        {
            event.getToolTip().add(Component.translatable("block_limits.tooltip.claim_limit", claimLimit).withStyle(ChatFormatting.AQUA));
        }

        Set<ResourceLocation> forbidden = Config.ADJACENCY_RULES.get(blockId);
        if (forbidden != null && !forbidden.isEmpty())
        {
            event.getToolTip().add(Component.translatable("block_limits.tooltip.adjacency_header").withStyle(ChatFormatting.RED));
            forbidden.forEach(id ->
                event.getToolTip().add(Component.translatable("block_limits.tooltip.adjacency_entry", id).withStyle(ChatFormatting.RED)));
        }
    }
}
