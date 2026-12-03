package com.hdhhdhhs094coder.chunkinaglobe.recipe;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;

/**
 * <pre>
 * G G G
 * G . G     G = glass, B = three of the same block from #globedimension:base_blocks
 * B B B
 * </pre>
 * The globe takes the base block from the bottom row.
 */
public class GlobeCraftingRecipe extends SpecialCraftingRecipe {
    private static final int[] GLASS_SLOTS = {0, 1, 2, 3, 5};
    private static final int[] BLOCK_SLOTS = {6, 7, 8};

    public GlobeCraftingRecipe(CraftingRecipeCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        return !getResult(input).isEmpty();
    }

    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        return getResult(input);
    }

    private static ItemStack getResult(CraftingRecipeInput input) {
        // A 1.21 crafting input is trimmed to its filled area, so this pattern must fill exactly 3x3.
        if (input.getWidth() != 3 || input.getHeight() != 3) {
            return ItemStack.EMPTY;
        }
        for (int slot : GLASS_SLOTS) {
            if (!input.getStackInSlot(slot).isOf(Items.GLASS)) {
                return ItemStack.EMPTY;
            }
        }
        if (!input.getStackInSlot(4).isEmpty()) {
            return ItemStack.EMPTY;
        }
        Block base = null;
        for (int slot : BLOCK_SLOTS) {
            if (!(input.getStackInSlot(slot).getItem() instanceof BlockItem blockItem)) {
                return ItemStack.EMPTY;
            }
            Block block = blockItem.getBlock();
            if (base != null && block != base) {
                return ItemStack.EMPTY;
            }
            if (!block.getDefaultState().isIn(ChunkInAGlobe.BASE_BLOCK_TAG)) {
                return ItemStack.EMPTY;
            }
            base = block;
        }
        return ChunkInAGlobe.GLOBE_ITEM.getWithBase(base);
    }

    @Override
    public boolean fits(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ChunkInAGlobe.GLOBE_CRAFTING;
    }
}
