package com.hdhhdhhs094coder.pocketbuilder;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class PocketBuilder implements ModInitializer {
    public static final String MOD_ID = "pocketbuilder";
    public static final Block MINI_GRID_BLOCK = Registry.register(Registries.BLOCK,
            Identifier.of(MOD_ID, "mini_grid_block"),
            new MiniGridBlock(AbstractBlock.Settings.copy(Blocks.GLASS).nonOpaque().noBlockBreakParticles()));
    public static final BlockEntityType<MiniGridBlockEntity> MINI_GRID_BLOCK_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, Identifier.of(MOD_ID, "mini_grid_block"),
            FabricBlockEntityTypeBuilder.create(MiniGridBlockEntity::new, MINI_GRID_BLOCK).build());
    public static final Item MINI_GRID_BLOCK_ITEM = Registry.register(Registries.ITEM,
            Identifier.of(MOD_ID, "mini_grid_block"), new BlockItem(MINI_GRID_BLOCK, new Item.Settings()));
    public static final Item SHRINK_DEVICE = Registry.register(Registries.ITEM,
            Identifier.of(MOD_ID, "shrink_device"), new ShrinkDeviceItem(new Item.Settings().maxCount(1)));

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(SHRINK_DEVICE);
            entries.add(MINI_GRID_BLOCK_ITEM);
        });
        PocketBuilderEvents.register();
    }
}
