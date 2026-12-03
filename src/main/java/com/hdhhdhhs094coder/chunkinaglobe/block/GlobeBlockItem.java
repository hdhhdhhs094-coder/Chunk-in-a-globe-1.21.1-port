package com.hdhhdhhs094coder.chunkinaglobe.block;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.component.GlobeComponents;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

import java.util.List;

public class GlobeBlockItem extends BlockItem {
    public GlobeBlockItem(Block block, Settings settings) {
        super(block, settings);
    }

    public ItemStack getWithBase(Block base) {
        ItemStack stack = new ItemStack(this);
        stack.set(GlobeComponents.BASE_BLOCK, base);
        return stack;
    }

    /** Globes cannot be placed inside a globe. */
    @Override
    public ActionResult place(ItemPlacementContext context) {
        if (context.getWorld().getRegistryKey() == ChunkInAGlobe.GLOBE_DIMENSION) {
            if (!context.getWorld().isClient && context.getPlayer() != null) {
                context.getPlayer().sendMessage(Text.translatable("globedimension.block.error"), true);
            }
            return ActionResult.FAIL;
        }
        return super.place(context);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        Block base = stack.get(GlobeComponents.BASE_BLOCK);
        if (base != null) {
            tooltip.add(base.getName().formatted(Formatting.GRAY));
        }
    }
}
