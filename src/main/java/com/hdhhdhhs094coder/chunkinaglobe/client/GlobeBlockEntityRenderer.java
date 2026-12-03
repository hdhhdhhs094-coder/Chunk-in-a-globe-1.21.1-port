package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.profiler.Profiler;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a globe: its base plus a miniature of its room. Inside a globe, the exit globe draws the
 * outside world grown to room size around the room instead.
 */
public class GlobeBlockEntityRenderer implements BlockEntityRenderer<GlobeBlockEntity> {
    private static final Identifier PORTAL_TEXTURE = ChunkInAGlobe.id("textures/blocks/portal.png");
    /** Base slab models, one per texture size (block textures are not always 16x16). */
    private static final Map<Long, ModelPart> BASE_MODELS = new HashMap<>();
    /** Globes inside globes are drawn at most this deep. */
    private static final int MAX_DEPTH = 3;
    private static int renderDepth = 0;

    public GlobeBlockEntityRenderer(BlockEntityRendererFactory.Context context) {}

    @Override
    public void render(GlobeBlockEntity blockEntity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        if (blockEntity.getWorld() == null) {
            return;
        }
        boolean inner = blockEntity.isInner();
        int globeId = blockEntity.getGlobeID();
        renderGlobe(inner, globeId, tickDelta, matrices, vertexConsumers, light);
        if (inner) {
            int scale = GlobeSectionManagerClient.getGlobeSection(globeId, true).getRoomSize() + 1;
            // The exit pad on top of the exit globe...
            matrices.push();
            matrices.translate(0, 1, 0);
            renderBase(null, matrices, vertexConsumers, light, overlay);
            matrices.pop();

            // ...and the globe's base, grown to become the room's floor.
            matrices.push();
            float offset = (scale - 1) / 2F;
            matrices.translate(-offset, 0, -offset);
            matrices.scale(scale, scale, scale);
            renderBase(blockEntity.getBaseBlock(), matrices, vertexConsumers, light, overlay);
            matrices.pop();
        } else {
            renderBase(blockEntity.getBaseBlock(), matrices, vertexConsumers, light, overlay);
        }
    }

    /** The inner view is far larger than the block, so it must not be culled by the block's bounds. */
    @Override
    public boolean rendersOutsideBoundingBox(GlobeBlockEntity blockEntity) {
        return true;
    }

    /**
     * Draws a globe's contents. From outside, the room is shrunk to fit the block; from inside ({@code inner}),
     * the outside world is grown so the room becomes the globe.
     */
    public static void renderGlobe(boolean inner, int globeId, float tickDelta, MatrixStack matrices,
                                   VertexConsumerProvider vertexConsumers, int light) {
        if (renderDepth >= MAX_DEPTH || globeId == -1) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        Profiler profiler = client.getProfiler();
        profiler.push("Globe renderer");
        renderDepth++;
        try {
            ClientGlobeSection section = GlobeSectionManagerClient.getGlobeSection(globeId, inner);
            int roomSize = section.getRoomSize();
            // A room of N blocks plus a 1/2 block margin on each side spans N + 1 units: 16 for the original 15.
            int units = roomSize + 1;
            int center = (roomSize + 1) / 2;

            matrices.push();
            float scale;
            if (inner) {
                scale = units;
                matrices.translate(-center * scale, -center * scale, -center * scale);
                matrices.translate(-(units - 1) / 2F, 0, -(units - 1) / 2F);
            } else {
                scale = 1F / units;
                matrices.translate(-scale / 2, 0, -scale / 2);
            }
            matrices.scale(scale, scale, scale);

            profiler.push("blocks");
            drawMesh(section.getMesh(), tickDelta, matrices, vertexConsumers, light);
            profiler.swap("entities");
            drawEntities(section, matrices, vertexConsumers, light);
            profiler.pop();

            matrices.pop();
        } finally {
            renderDepth--;
            profiler.pop();
        }
    }

    private static void drawMesh(MiniatureMesh mesh, float tickDelta, MatrixStack matrices,
                                 VertexConsumerProvider vertexConsumers, int light) {
        int overlay = OverlayTexture.DEFAULT_UV;

        for (Map.Entry<RenderLayer, List<MiniatureMesh.CompiledBlock>> layer : mesh.layers.entrySet()) {
            VertexConsumer consumer = vertexConsumers.getBuffer(layer.getKey());
            for (MiniatureMesh.CompiledBlock block : layer.getValue()) {
                matrices.push();
                matrices.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
                MatrixStack.Entry entry = matrices.peek();
                for (MiniatureMesh.TintedQuad quad : block.quads()) {
                    consumer.quad(entry, quad.quad(), quad.red(), quad.green(), quad.blue(), 1F, light, overlay);
                }
                matrices.pop();
            }
        }

        BlockRenderManager blockRenderer = MinecraftClient.getInstance().getBlockRenderManager();
        for (MiniatureMesh.AnimatedBlock block : mesh.animated) {
            matrices.push();
            matrices.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
            blockRenderer.renderBlockAsEntity(block.state(), matrices, vertexConsumers, light, overlay);
            matrices.pop();
        }

        drawFluids(mesh, false, matrices, vertexConsumers, light);
        drawFluids(mesh, true, matrices, vertexConsumers, light);

        for (MiniatureMesh.PlacedBlockEntity placed : mesh.blockEntities) {
            matrices.push();
            matrices.translate(placed.pos().getX(), placed.pos().getY(), placed.pos().getZ());
            try {
                placed.renderer().render(placed.blockEntity(), tickDelta, matrices, vertexConsumers, light, overlay);
            } catch (RuntimeException e) {
                ChunkInAGlobe.LOGGER.debug("Block entity renderer failed inside a globe", e);
            }
            matrices.pop();
        }

        for (MiniatureMesh.NestedGlobe nested : mesh.nestedGlobes) {
            matrices.push();
            matrices.translate(nested.pos().getX(), nested.pos().getY(), nested.pos().getZ());
            renderBase(nested.baseBlock(), matrices, vertexConsumers, light, overlay);
            if (nested.globeId() != -1) {
                renderGlobe(false, nested.globeId(), tickDelta, matrices, vertexConsumers, light);
                GlobeSectionManagerClient.requestGlobeUpdate(nested.globeId());
            }
            matrices.pop();
        }
    }

    private static void drawFluids(MiniatureMesh mesh, boolean translucent, MatrixStack matrices,
                                   VertexConsumerProvider vertexConsumers, int light) {
        VertexConsumer consumer = null;
        for (MiniatureMesh.FluidBlock fluid : mesh.fluids) {
            if (fluid.translucent() != translucent) {
                continue;
            }
            if (consumer == null) {
                consumer = vertexConsumers.getBuffer(translucent
                        ? RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE)
                        : RenderLayer.getEntityCutout(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
            }
            matrices.push();
            matrices.translate(fluid.pos().getX(), fluid.pos().getY(), fluid.pos().getZ());
            drawFluidBox(consumer, matrices.peek(), fluid, fluid.glows() ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light);
            matrices.pop();
        }
    }

    private static void drawFluidBox(VertexConsumer consumer, MatrixStack.Entry entry,
                                     MiniatureMesh.FluidBlock fluid, int light) {
        Sprite sprite = fluid.sprite();
        float h = fluid.height();
        int color = fluid.color();
        for (Direction direction : Direction.values()) {
            if ((fluid.faceMask() & (1 << direction.ordinal())) == 0) {
                continue;
            }
            float[][] corners = switch (direction) {
                case DOWN -> new float[][]{{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}};
                case UP -> new float[][]{{0, h, 0}, {0, h, 1}, {1, h, 1}, {1, h, 0}};
                case NORTH -> new float[][]{{1, h, 0}, {1, 0, 0}, {0, 0, 0}, {0, h, 0}};
                case SOUTH -> new float[][]{{0, h, 1}, {0, 0, 1}, {1, 0, 1}, {1, h, 1}};
                case WEST -> new float[][]{{0, h, 0}, {0, 0, 0}, {0, 0, 1}, {0, h, 1}};
                case EAST -> new float[][]{{1, h, 1}, {1, 0, 1}, {1, 0, 0}, {1, h, 0}};
            };
            boolean side = direction.getAxis().isHorizontal();
            float vTop = side ? 1 - h : 0;
            float[][] uvs = {{0, vTop}, {0, 1}, {1, 1}, {1, vTop}};
            for (int i = 0; i < 4; i++) {
                consumer.vertex(entry, corners[i][0], corners[i][1], corners[i][2])
                        .color(color)
                        .texture(sprite.getFrameU(uvs[i][0]), sprite.getFrameV(uvs[i][1]))
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(entry, direction.getOffsetX(), direction.getOffsetY(), direction.getOffsetZ());
            }
        }
    }

    private static void drawEntities(ClientGlobeSection section, MatrixStack matrices,
                                     VertexConsumerProvider vertexConsumers, int light) {
        if (section.getEntities().isEmpty()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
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
                try {
                    entityRenderer.render(entity, 0.0D, 0.0D, 0.0D, entity.getYaw(), 1F, matrices, vertexConsumers, light);
                } catch (RuntimeException e) {
                    ChunkInAGlobe.LOGGER.debug("Could not draw {} inside a globe", entity, e);
                }
                matrices.pop();
            }
        } finally {
            entityRenderer.setRenderShadows(shadows);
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
