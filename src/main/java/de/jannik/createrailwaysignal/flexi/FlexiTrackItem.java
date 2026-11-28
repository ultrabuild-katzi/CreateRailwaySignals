package de.jannik.createrailwaysignal.flexi;

import com.simibubi.create.content.trains.track.TrackBlockItem;
import net.minecraft.block.Block;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

import java.util.List;

public class FlexiTrackItem extends TrackBlockItem {

    public FlexiTrackItem(Block block, Settings settings) {
        super(block, settings);
    }

    @Override
    public Text getName(ItemStack stack) {
        FlexiTrackBlock block = (FlexiTrackBlock) getBlock();
        if (block.getMaterial().isFromMod("railways"))
            return Text.translatable("item.createrailwaysignal.flexi_track.variant",
                    block.getMaterial().getBlock().asItem().getName());
        return super.getName(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        super.appendTooltip(stack, world, tooltip, context);
        tooltip.add(Text.translatable("item.createrailwaysignal.flexi_track.tooltip.marker").formatted(Formatting.YELLOW));
        tooltip.add(Text.translatable("item.createrailwaysignal.flexi_track.tooltip.scroll").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item.createrailwaysignal.flexi_track.tooltip.lock").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item.createrailwaysignal.flexi_track.tooltip.connect").formatted(Formatting.GRAY));
    }
}
