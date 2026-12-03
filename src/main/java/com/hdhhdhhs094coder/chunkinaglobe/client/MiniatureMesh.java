package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlock;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything needed to draw a globe's blocks, worked out once per update instead of every frame:
 * model quads with faces hidden by solid neighbours already removed, fluid boxes, block entities
 * for vanilla block entity renderers, and nested globes.
 */
final class MiniatureMesh {
    /** Quads of one block in one render layer. */
    record CompiledBlock(BlockPos pos, List<TintedQuad> quads) {}

    record TintedQuad(BakedQuad quad, float red, float green, float blue) {}

    /** A block drawn through its item renderer every frame (chests, beds, shulker boxes...). */
    record AnimatedBlock(BlockPos pos, BlockState state) {}

    record FluidBlock(BlockPos pos, Sprite sprite, int color, float height, int faceMask, boolean translucent, boolean glows) {}

    record PlacedBlockEntity(BlockPos pos, BlockEntity blockEntity, BlockEntityRenderer<BlockEntity> renderer) {}

    record NestedGlobe(BlockPos pos, int globeId, Block baseBlock) {}

    final Map<RenderLayer, List<CompiledBlock>> layers = new LinkedHashMap<>();
    final List<AnimatedBlock> animated = new ArrayList<>();
    final List<FluidBlock> fluids = new ArrayList<>();
    final List<PlacedBlockEntity> blockEntities = new ArrayList<>();
    final List<NestedGlobe> nestedGlobes = new ArrayList<>();

    /**
     * @param skip a position to leave out (from inside a globe, the globe that was used to enter it), or null
     */
    static MiniatureMesh compile(List<GlobeBlocksPayload.Entry> entries, @Nullable BlockPos skip, @Nullable ClientWorld world) {
        MiniatureMesh mesh = new MiniatureMesh();
        MinecraftClient client = MinecraftClient.getInstance();
        BlockRenderManager blockRenderer = client.getBlockRenderManager();
        BlockColors colors = client.getBlockColors();

        Map<BlockPos, BlockState> states = new HashMap<>(entries.size() * 2);
        for (GlobeBlocksPayload.Entry entry : entries) {
            states.put(entry.pos(), entry.state());
        }

        Random random = Random.create();
        for (GlobeBlocksPayload.Entry entry : entries) {
            BlockPos pos = entry.pos();
            BlockState state = entry.state();
            if (pos.equals(skip)) {
                continue;
            }

            if (state.getBlock() instanceof GlobeBlock) {
                entry.blockEntityData().ifPresent(data -> addNestedGlobe(mesh, pos, data));
                continue;
            }

            BlockRenderType renderType = state.getRenderType();
            if (renderType == BlockRenderType.MODEL) {
                compileModel(mesh, blockRenderer.getModel(state), state, pos, states, colors, random);
            } else if (renderType == BlockRenderType.ENTITYBLOCK_ANIMATED) {
                mesh.animated.add(new AnimatedBlock(pos, state));
            }

            if (state.hasBlockEntity() && renderType != BlockRenderType.ENTITYBLOCK_ANIMATED && world != null) {
                addBlockEntity(mesh, pos, state, entry.blockEntityData().orElse(null), world);
            }

            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                addFluid(mesh, pos, fluid, states);
            }
        }
        return mesh;
    }

    private static void compileModel(MiniatureMesh mesh, BakedModel model, BlockState state, BlockPos pos,
                                     Map<BlockPos, BlockState> states, BlockColors colors, Random random) {
        List<TintedQuad> quads = new ArrayList<>();
        for (Direction cullFace : DIRECTIONS_AND_NULL) {
            if (cullFace != null && isOpaqueCube(states.get(pos.offset(cullFace)))) {
                continue; // hidden behind a solid neighbour
            }
            random.setSeed(42L);
            for (BakedQuad quad : model.getQuads(state, cullFace, random)) {
                float r = 1, g = 1, b = 1;
                if (quad.hasColor()) {
                    int color = colors.getColor(state, null, null, quad.getColorIndex());
                    r = (color >> 16 & 255) / 255F;
                    g = (color >> 8 & 255) / 255F;
                    b = (color & 255) / 255F;
                }
                quads.add(new TintedQuad(quad, r, g, b));
            }
        }
        if (!quads.isEmpty()) {
            RenderLayer layer = RenderLayers.getEntityBlockLayer(state, false);
            mesh.layers.computeIfAbsent(layer, l -> new ArrayList<>()).add(new CompiledBlock(pos, quads));
        }
    }

    @SuppressWarnings("unchecked")
    private static void addBlockEntity(MiniatureMesh mesh, BlockPos pos, BlockState state,
                                       @Nullable NbtCompound data, ClientWorld world) {
        if (!(state.getBlock() instanceof BlockEntityProvider provider)) {
            return;
        }
        try {
            BlockEntity blockEntity = provider.createBlockEntity(pos, state);
            if (blockEntity == null) {
                return;
            }
            blockEntity.setWorld(world);
            if (data != null) {
                blockEntity.read(data, world.getRegistryManager());
            }
            BlockEntityRenderer<BlockEntity> renderer =
                    MinecraftClient.getInstance().getBlockEntityRenderDispatcher().get(blockEntity);
            if (renderer != null) {
                mesh.blockEntities.add(new PlacedBlockEntity(pos, blockEntity, renderer));
            }
        } catch (RuntimeException e) {
            ChunkInAGlobe.LOGGER.debug("Cannot draw block entity of {} in a globe", state, e);
        }
    }

    /** A globe inside a globe. Its base is always drawn; its contents only once it has been entered (id != -1). */
    private static void addNestedGlobe(MiniatureMesh mesh, BlockPos pos, NbtCompound data) {
        int id = data.contains("globe_id", NbtElement.INT_TYPE) ? data.getInt("globe_id") : -1;
        Block base = Blocks.OAK_PLANKS;
        Identifier baseId = Identifier.tryParse(data.getString("base_block"));
        if (baseId != null && Registries.BLOCK.containsId(baseId)) {
            base = Registries.BLOCK.get(baseId);
        }
        mesh.nestedGlobes.add(new NestedGlobe(pos, id, base));
    }

    private static void addFluid(MiniatureMesh mesh, BlockPos pos, FluidState fluid, Map<BlockPos, BlockState> states) {
        FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(fluid.getFluid());
        if (handler == null) {
            return;
        }
        Sprite[] sprites;
        int color;
        try {
            sprites = handler.getFluidSprites(null, null, fluid);
            color = handler.getFluidColor(null, null, fluid);
        } catch (RuntimeException e) {
            return; // a modded handler that needs a world
        }
        if (sprites == null || sprites.length == 0 || sprites[0] == null) {
            return;
        }
        boolean water = fluid.isIn(FluidTags.WATER);
        if (color == -1 && water) {
            color = 0x3F76E4; // default water colour, as there is no biome to ask
        }

        boolean coveredBySameFluid = sameFluid(fluid, states.get(pos.up()));
        float height = coveredBySameFluid ? 1F : Math.min(fluid.getHeight(), 8F / 9F);
        int faceMask = 0;
        for (Direction direction : Direction.values()) {
            BlockState neighbour = states.get(pos.offset(direction));
            boolean hidden = sameFluid(fluid, neighbour) || isOpaqueCube(neighbour);
            if (!hidden || (direction == Direction.UP && !coveredBySameFluid)) {
                faceMask |= 1 << direction.ordinal();
            }
        }
        boolean translucent = RenderLayers.getFluidLayer(fluid) == RenderLayer.getTranslucent();
        mesh.fluids.add(new FluidBlock(pos, sprites[0], color | 0xFF000000, height, faceMask, translucent,
                fluid.isIn(FluidTags.LAVA)));
    }

    private static boolean sameFluid(FluidState fluid, @Nullable BlockState neighbour) {
        return neighbour != null && neighbour.getFluidState().getFluid().matchesType(fluid.getFluid());
    }

    private static final Map<BlockState, Boolean> OPAQUE_CACHE = new HashMap<>();

    private static boolean isOpaqueCube(@Nullable BlockState state) {
        if (state == null) {
            return false;
        }
        return OPAQUE_CACHE.computeIfAbsent(state,
                s -> s.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN));
    }

    private static final Direction[] DIRECTIONS_AND_NULL = {
            null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
}
