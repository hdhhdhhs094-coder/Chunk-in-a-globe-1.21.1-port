package com.hdhhdhhs094coder.chunkinaglobe;

import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlock;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockItem;
import com.hdhhdhhs094coder.chunkinaglobe.component.GlobeComponents;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeNetworking;
import com.hdhhdhhs094coder.chunkinaglobe.recipe.GlobeCraftingRecipe;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashSet;
import java.util.Set;

public final class ChunkInAGlobe implements ModInitializer {
    /** Same id as the original mod, so blocks and items in existing worlds keep working. */
    public static final String MOD_ID = "globedimension";
    public static final Logger LOGGER = LoggerFactory.getLogger("Chunk In A Globe");

    public static final RegistryKey<World> GLOBE_DIMENSION = RegistryKey.of(RegistryKeys.WORLD, id("globe"));
    public static final TagKey<Block> BASE_BLOCK_TAG = TagKey.of(RegistryKeys.BLOCK, id("base_blocks"));

    public static final GlobeBlock GLOBE_BLOCK = Registry.register(Registries.BLOCK, id("globe"),
            new GlobeBlock(AbstractBlock.Settings.create()
                    .strength(0.3F)
                    .sounds(BlockSoundGroup.GLASS)
                    .nonOpaque()
                    .allowsSpawning(Blocks::never)
                    .solidBlock(Blocks::never)
                    .suffocates(Blocks::never)
                    .blockVision(Blocks::never)));

    public static final GlobeBlockItem GLOBE_ITEM = Registry.register(Registries.ITEM, id("globe"),
            new GlobeBlockItem(GLOBE_BLOCK, new Item.Settings()));

    public static final BlockEntityType<GlobeBlockEntity> GLOBE_BLOCK_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, id("globe"),
            BlockEntityType.Builder.create(GlobeBlockEntity::new, GLOBE_BLOCK).build(null));

    public static final GlobeCraftingRecipe.Serializer GLOBE_CRAFTING = Registry.register(
            Registries.RECIPE_SERIALIZER, id("globe_crafting"), new GlobeCraftingRecipe.Serializer());

    public static final ItemGroup GLOBE_ITEM_GROUP = Registry.register(Registries.ITEM_GROUP, id("globes"),
            FabricItemGroup.builder()
                    .displayName(Text.translatable("itemGroup.globedimension.globes"))
                    .icon(() -> GLOBE_ITEM.getWithBase(Blocks.OAK_PLANKS))
                    .entries((context, entries) -> {
                        // One globe per block in the base block tag.
                        Set<Block> bases = new LinkedHashSet<>();
                        context.lookup().getOptionalWrapper(RegistryKeys.BLOCK)
                                .flatMap(blocks -> blocks.getOptional(BASE_BLOCK_TAG))
                                .ifPresent(tag -> tag.stream().map(RegistryEntry::value).forEach(bases::add));
                        if (bases.isEmpty()) {
                            bases.add(Blocks.OAK_PLANKS);
                        }
                        bases.forEach(base -> entries.add(GLOBE_ITEM.getWithBase(base)));
                    })
                    .build());

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        GlobeConfig.load();
        GlobeComponents.init();
        GlobeNetworking.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> GlobeCommand.register(dispatcher));

        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getRegistryKey() == World.OVERWORLD) {
                GlobeManager.getInstance(world).tick();
            }
        });

        // Inside a globe, its walls and exit cannot be broken...
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (world.getRegistryKey() == GLOBE_DIMENSION && !player.isSpectator()) {
                BlockState state = world.getBlockState(pos);
                if (state.isOf(GLOBE_BLOCK) || state.isOf(Blocks.BARRIER)) {
                    return ActionResult.FAIL;
                }
            }
            return ActionResult.PASS;
        });

        // ...and no new walls can be placed.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.getRegistryKey() == GLOBE_DIMENSION && player.getStackInHand(hand).isOf(Items.BARRIER)) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
    }
}
