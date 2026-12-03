package com.hdhhdhhs094coder.pocketbuilder;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;

public final class MiniGridBlock extends BlockWithEntity {
    public static final MapCodec<MiniGridBlock> CODEC = createCodec(MiniGridBlock::new);

    public MiniGridBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new MiniGridBlockEntity(pos, state);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, net.minecraft.world.BlockView world, BlockPos pos, ShapeContext context) {
        BlockEntity blockEntity = world.getBlockEntity(pos);
        return blockEntity instanceof MiniGridBlockEntity grid ? grid.getCombinedShape() : net.minecraft.util.shape.VoxelShapes.empty();
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, net.minecraft.world.BlockView world, BlockPos pos, ShapeContext context) {
        BlockEntity blockEntity = world.getBlockEntity(pos);
        return blockEntity instanceof MiniGridBlockEntity grid ? grid.getCombinedShape() : net.minecraft.util.shape.VoxelShapes.empty();
    }

    @Override
    public ActionResult onUse(BlockState state, net.minecraft.world.World world, BlockPos pos,
                              PlayerEntity player, BlockHitResult hit) {
        if (world.isClient || player.getAttributeValue(EntityAttributes.GENERIC_SCALE) >= 1.0) {
            return ActionResult.PASS;
        }
        ItemStack stack = player.getStackInHand(player.getActiveHand());
        if (!(stack.getItem() instanceof BlockItem blockItem) || blockItem.getBlock() == this) return ActionResult.PASS;
        BlockState miniState = blockItem.getBlock().getDefaultState();
        MiniGridBlockEntity grid = (MiniGridBlockEntity) world.getBlockEntity(pos);
        if (grid == null || !PocketBuilderEvents.isFullCube(miniState, world, pos)) return ActionResult.PASS;
        int[] cell = PocketBuilderEvents.faceCell(hit, pos);
        if (!grid.setCell(cell[0], cell[1], cell[2], miniState)) return ActionResult.FAIL;
        if (!player.getAbilities().creativeMode) stack.decrement(1);
        return ActionResult.SUCCESS;
    }
}
