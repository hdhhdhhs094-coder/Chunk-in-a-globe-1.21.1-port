package com.hdhhdhhs094coder.chunkinaglobe.block;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GlobeBlock extends BlockWithEntity {
    public static final MapCodec<GlobeBlock> CODEC = createCodec(GlobeBlock::new);

    public GlobeBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new GlobeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null : validateTicker(type, ChunkInAGlobe.GLOBE_BLOCK_ENTITY, GlobeBlockEntity::serverTick);
    }

    /** Drawn entirely by {@code GlobeBlockEntityRenderer}. */
    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return true;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient && player instanceof ServerPlayerEntity serverPlayer
                && world.getBlockEntity(pos) instanceof GlobeBlockEntity globe) {
            globe.transportPlayer(serverPlayer);
        }
        return ActionResult.success(world.isClient);
    }

    /** Globes keep their id and base when broken, so they are dropped here rather than by a loot table. */
    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && !player.isCreative()) {
            ItemStack stack = getGlobeStack(world, pos);
            if (!stack.isEmpty()) {
                dropStack(world, pos, stack);
            }
        }
        return super.onBreak(world, pos, state, player);
    }

    @Override
    protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        return List.of();
    }

    @Override
    public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        ItemStack stack = getGlobeStack(world, pos);
        return stack.isEmpty() ? super.getPickStack(world, pos, state) : stack;
    }

    private static ItemStack getGlobeStack(BlockView world, BlockPos pos) {
        if (world.getBlockEntity(pos) instanceof GlobeBlockEntity globe) {
            ItemStack stack = new ItemStack(ChunkInAGlobe.GLOBE_ITEM);
            stack.applyComponentsFrom(globe.createComponentMap());
            return stack;
        }
        return ItemStack.EMPTY;
    }
}
