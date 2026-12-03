package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class ChunkInAGlobeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererFactories.register(ChunkInAGlobe.GLOBE_BLOCK_ENTITY, GlobeBlockEntityRenderer::new);
        BuiltinItemRendererRegistry.INSTANCE.register(ChunkInAGlobe.GLOBE_ITEM, new GlobeItemRenderer());
        GlobeSectionManagerClient.register();
    }
}
