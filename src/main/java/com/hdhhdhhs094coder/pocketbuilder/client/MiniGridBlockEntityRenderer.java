package com.hdhhdhhs094coder.pocketbuilder.client;

import com.hdhhdhhs094coder.pocketbuilder.MiniGridBlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

public final class MiniGridBlockEntityRenderer implements BlockEntityRenderer<MiniGridBlockEntity> {
    public MiniGridBlockEntityRenderer(BlockEntityRendererFactory.Context context) {}

    @Override
    public void render(MiniGridBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        var world = entity.getWorld();
        if (world == null) return;
        BlockPos pos = entity.getPos();
        var manager = MinecraftClient.getInstance().getBlockRenderManager();
        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 4; z++) {
                for (int x = 0; x < 4; x++) {
                    BlockState state = entity.getCell(x, y, z);
                    if (state.isAir()) continue;
                    matrices.push();
                    matrices.translate(x / 4.0, y / 4.0, z / 4.0);
                    matrices.scale(0.25F, 0.25F, 0.25F);
                    RenderLayer layer = RenderLayers.getBlockLayer(state);
                    manager.renderBlock(state, pos, world, matrices, vertexConsumers.getBuffer(layer), true, Random.create());
                    matrices.pop();
                }
            }
        }
    }
}
