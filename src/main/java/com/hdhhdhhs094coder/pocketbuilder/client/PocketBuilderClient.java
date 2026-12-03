package com.hdhhdhhs094coder.pocketbuilder.client;

import com.hdhhdhhs094coder.pocketbuilder.MiniGridBlockEntity;
import com.hdhhdhhs094coder.pocketbuilder.PocketBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class PocketBuilderClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererFactories.register(PocketBuilder.MINI_GRID_BLOCK_ENTITY, MiniGridBlockEntityRenderer::new);
    }
}
