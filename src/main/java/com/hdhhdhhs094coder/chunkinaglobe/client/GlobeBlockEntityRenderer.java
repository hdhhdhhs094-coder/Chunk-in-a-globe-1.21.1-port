package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlock;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.profiler.Profiler;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a globe: its base, plus the blocks and entities inside it, shrunk 16 times.
 * Inside a globe the exit globe draws the outside world grown 16 times around the room instead.
 */
public class GlobeBlockEntityRenderer implements BlockEntityRenderer<GlobeBlockEntity> {
    private static final Identifier PORTAL_TEXTURE = ChunkInAGlobe.id("textures/blocks/portal.png");
    /** Base slab models, one per texture size (block textures are not always 16x16). */
    private static final Map<Long, ModelPart> BASE_MODELS = new HashMap<>();
    private static int renderDepth = 0;

    public GlobeBlockEntityRenderer(BlockEntityRendererFactory.Context context) {}

    @Override
    public void render(GlobeBlockEntity blockEntity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        if (blockEntity.getWorld() == null) {
            return;
        }
        boolean inner = blockEntity.isInner();
        renderGlobe(inner, blockEntity.getGlobeID(), matrices, vertexConsumers, light);
        if (inner) {
            // The exit pad on top of the exit globe...
            matrices.push();
            matrices.translate(0, 1, 0);
            renderBase(null, matrices, vertexConsumers, light, overlay);
            matrices.pop();

            // ...and the globe's base, grown to become the room's floor.
            matrices.push();
            matrices.translate(-7.5, 0, -7.5);
            matrices.scale(16F, 16F, 16F);
            renderBase(blockEntity.getBaseBlock(), matrices, vertexConsumers, light, overlay);
            matrices.pop();
        } else {
            renderBase(blockEntity.getBaseBlock(), matrices, vertexConsumers, light, overlay);
        }
    }

    /** The inner view is 16 times larger than the block, so it must not be culled by the block's bounds. */
    @Override
    public boolean rendersOutsideBoundingBox(GlobeBlockEntity blockEntity) {
        return true;
    }

    public static void renderGlobe(boolean inner, int globeId, MatrixStack matrices,
                                   VertexConsumerProvider vertexConsumers, int light) {
        if (renderDepth > 2 || globeId == -1) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        Profiler profiler = client.getProfiler();
        profiler.push("Globe renderer");
        renderDepth++;
        try {
            float scale = inner ? 16F : 1 / 16F;
            BlockRenderManager blockRenderer = client.getBlockRenderManager();
            ClientGlobeSection section = GlobeSectionManagerClient.getGlobeSection(globeId, inner);

            matrices.push();
            if (inner) {
                matrices.translate(-8 * scale, -8 * scale, -8 * scale);
                matrices.translate(-7.5, 0, -7.5);
            } else {
                matrices.translate(-1 / 32F, 0, -1 / 32F);
            }
            matrices.scale(scale, scale, scale);

            profiler.push("blocks");
            for (GlobeBlocksPayload.Entry entry : section.getBlocks()) {
                // Globes inside globes are not drawn (as in the original).
                if (entry.state().getBlock() instanceof GlobeBlock) {
                    continue;
                }
                matrices.push();
                matrices.translate(entry.pos().getX(), entry.pos().getY(), entry.pos().getZ());
                blockRenderer.renderBlockAsEntity(entry.state(), matrices, vertexConsumers, light, OverlayTexture.DEFAULT_UV);
                matrices.pop();
            }

            profiler.swap("entities");
            EntityRenderDispatcher entityRenderer = client.getEntityRenderDispatcher();
            boolean shadows = client.options.getEntityShadows().getValue();
            // Shadows would be cast at the copy's real position (the world origin), so turn them off.
            entityRenderer.setRenderShadows(false);
            try {
                for (Map.Entry<Entity, Vec3d> entry : section.getEntities().entrySet()) {
                    Entity entity = entry.getKey();
                    Vec3d position = entry.getValue();
                    matrices.push();
                    matrices.translate(position.x, position.y, position.z);
                    entityRenderer.render(entity, 0.0D, 0.0D, 0.0D, entity.getYaw(), 1F, matrices, vertexConsumers, light);
                    matrices.pop();
                }
            } finally {
                entityRenderer.setRenderShadows(shadows);
            }
            profiler.pop();

            matrices.pop();
        } finally {
            renderDepth--;
            profiler.pop();
        }
    }

    /** Draws a 16x1x16 slab with the base block's texture, or the portal texture if {@code baseBlock} is null. */
    public static void renderBase(@Nullable Block baseBlock, MatrixStack matrices,
                                  VertexConsumerProvider vertexConsumers, int light, int overlay) {
        BlockRenderManager renderManager = MinecraftClient.getInstance().getBlockRenderManager();
        Identifier texture;
        Sprite sprite;
        if (baseBlock != null) {
            sprite = renderManager.getModel(baseBlock.getDefaultState()).getParticleSprite();
            Identifier spriteId = sprite.getContents().getId();
            texture = Identifier.of(spriteId.getNamespace(), "textures/" + spriteId.getPath() + ".png");
        } else {
            sprite = renderManager.getModel(Blocks.STONE.getDefaultState()).getParticleSprite();
            texture = PORTAL_TEXTURE;
        }
        ModelPart model = baseModel(sprite.getContents().getWidth(), sprite.getContents().getHeight());
        model.render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntitySolid(texture)), light, overlay);
    }

    private static ModelPart baseModel(int textureWidth, int textureHeight) {
        long key = ((long) textureWidth << 32) | (textureHeight & 0xffffffffL);
        return BASE_MODELS.computeIfAbsent(key, k -> {
            ModelData data = new ModelData();
            data.getRoot().addChild("base",
                    ModelPartBuilder.create().uv(0, 0).cuboid(0, 0, 0, 16, 1, 16),
                    ModelTransform.NONE);
            return TexturedModelData.of(data, textureWidth, textureHeight).createModel();
        });
    }
}
