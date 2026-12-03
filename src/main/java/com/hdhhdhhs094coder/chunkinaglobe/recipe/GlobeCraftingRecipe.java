package com.hdhhdhhs094coder.chunkinaglobe.recipe;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RawShapedRecipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;

/**
 * A shaped recipe (so the recipe book and recipe viewers can show it) whose globe takes its base
 * from the blocks in the bottom row. The pattern lives in {@code data/globedimension/recipe/globe.json}:
 * <pre>
 * G G G
 * G . G     G = glass, B = three of the same block from #globedimension:base_blocks
 * B B B
 * </pre>
 */
public class GlobeCraftingRecipe extends ShapedRecipe {
    private final RawShapedRecipe pattern;
    private final ItemStack displayResult;

    public GlobeCraftingRecipe(String group, CraftingRecipeCategory category, RawShapedRecipe pattern, ItemStack result) {
        super(group, category, pattern, result, true);
        this.pattern = pattern;
        this.displayResult = result;
    }

    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        return super.matches(input, world) && getBase(input) != null;
    }

    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        Block base = getBase(input);
        return base == null ? ItemStack.EMPTY : ChunkInAGlobe.GLOBE_ITEM.getWithBase(base);
    }

    /** The base block, or null unless the bottom row holds three of the same base block. */
    private static Block getBase(CraftingRecipeInput input) {
        // A 1.21 crafting input is trimmed to its filled area; this pattern always fills 3x3.
        if (input.getWidth() != 3 || input.getHeight() != 3) {
            return null;
        }
        Block base = null;
        for (int slot = 6; slot < 9; slot++) {
            if (!(input.getStackInSlot(slot).getItem() instanceof BlockItem blockItem)) {
                return null;
            }
            Block block = blockItem.getBlock();
            if ((base != null && block != base) || !block.getDefaultState().isIn(ChunkInAGlobe.BASE_BLOCK_TAG)) {
                return null;
            }
            base = block;
        }
        return base;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ChunkInAGlobe.GLOBE_CRAFTING;
    }

    public static final class Serializer implements RecipeSerializer<GlobeCraftingRecipe> {
        private static final MapCodec<GlobeCraftingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
                CraftingRecipeCategory.CODEC.fieldOf("category").orElse(CraftingRecipeCategory.MISC)
                        .forGetter(ShapedRecipe::getCategory),
                RawShapedRecipe.CODEC.forGetter(recipe -> recipe.pattern),
                ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(recipe -> recipe.displayResult)
        ).apply(instance, GlobeCraftingRecipe::new));

        private static final PacketCodec<RegistryByteBuf, GlobeCraftingRecipe> PACKET_CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, ShapedRecipe::getGroup,
                CraftingRecipeCategory.PACKET_CODEC, ShapedRecipe::getCategory,
                RawShapedRecipe.PACKET_CODEC, recipe -> recipe.pattern,
                ItemStack.PACKET_CODEC, recipe -> recipe.displayResult,
                GlobeCraftingRecipe::new);

        @Override
        public MapCodec<GlobeCraftingRecipe> codec() {
            return CODEC;
        }

        @Override
        public PacketCodec<RegistryByteBuf, GlobeCraftingRecipe> packetCodec() {
            return PACKET_CODEC;
        }
    }
}
