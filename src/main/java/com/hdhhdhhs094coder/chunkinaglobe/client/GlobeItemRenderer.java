package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.component.GlobeComponents;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;

/**
 * Draws globe items (the item model's parent is {@code builtin/entity}).
 * Replaces the original's mixin into {@code BuiltinModelItemRenderer}.
 */
public final class GlobeItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        Block baseBlock = stack.getOrDefault(GlobeComponents.BASE_BLOCK, Blocks.BLUE_CONCRETE);
        GlobeBlockEntityRenderer.renderBase(baseBlock, matrices, vertexConsumers, light, overlay);
        Integer globeId = stack.get(GlobeComponents.GLOBE_ID);
        if (globeId != null) {
            GlobeBlockEntityRenderer.renderGlobe(false, globeId, 0F, matrices, vertexConsumers, light);
            GlobeSectionManagerClient.requestGlobeUpdate(globeId);
        }
    }
}
