package com.hdhhdhhs094coder.pocketbuilder;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

public final class PocketBuilderEvents {
    private PocketBuilderEvents() {}

    public static void register() {
        UseBlockCallback.EVENT.register(PocketBuilderEvents::onUseBlock);
        AttackBlockCallback.EVENT.register(PocketBuilderEvents::onAttackBlock);
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        if (player.getAttributeValue(EntityAttributes.GENERIC_SCALE) >= 1.0) return ActionResult.PASS;
        ItemStack stack = player.getStackInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem)) return ActionResult.PASS;
        BlockState miniState = blockItem.getBlock().getDefaultState();
        BlockPos clickedPos = hit.getBlockPos();
        if (!isFullCube(miniState, world, clickedPos) || world.getBlockState(clickedPos).getBlock() == PocketBuilder.MINI_GRID_BLOCK) return ActionResult.PASS;
        BlockPos gridPos = clickedPos.offset(hit.getSide());
        if (!world.getBlockState(gridPos).isReplaceable()) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        if (!world.setBlockState(gridPos, PocketBuilder.MINI_GRID_BLOCK.getDefaultState(), Block.NOTIFY_ALL)) return ActionResult.FAIL;
        MiniGridBlockEntity grid = (MiniGridBlockEntity) world.getBlockEntity(gridPos);
        int[] cell = faceCell(hit, clickedPos);
        if (hit.getSide().getAxis() == Direction.Axis.X) cell[0] = hit.getSide() == Direction.EAST ? 0 : 3;
        if (hit.getSide().getAxis() == Direction.Axis.Y) cell[1] = hit.getSide() == Direction.UP ? 0 : 3;
        if (hit.getSide().getAxis() == Direction.Axis.Z) cell[2] = hit.getSide() == Direction.SOUTH ? 0 : 3;
        if (grid == null || !grid.setCell(cell[0], cell[1], cell[2], miniState)) {
            world.removeBlock(gridPos, false);
            return ActionResult.FAIL;
        }
        if (!player.getAbilities().creativeMode) stack.decrement(1);
        return ActionResult.SUCCESS;
    }

    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (!(world.getBlockEntity(pos) instanceof MiniGridBlockEntity grid)
                || player.getAttributeValue(EntityAttributes.GENERIC_SCALE) >= 1.0) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        HitResult hit = player.raycast(6.0, 0.0F, false);
        if (!(hit instanceof BlockHitResult ray)) return ActionResult.SUCCESS;
        if (!ray.getBlockPos().equals(pos)) return ActionResult.SUCCESS;
        int[] cell = coords(ray.getPos(), pos);
        BlockState removed = grid.removeCell(cell[0], cell[1], cell[2]);
        if (!removed.isAir() && !player.getAbilities().creativeMode) {
            Block.dropStack(world, pos, new ItemStack(removed.getBlock()));
        }
        if (grid.isEmpty()) world.removeBlock(pos, false);
        return ActionResult.SUCCESS;
    }

    static boolean isFullCube(BlockState state, World world, BlockPos pos) {
        if (state.isAir()) return false;
        VoxelShape shape = state.getCollisionShape(world, pos);
        net.minecraft.util.math.Box box = shape.getBoundingBox();
        return !shape.isEmpty() && box.minX <= 0.0 && box.minY <= 0.0 && box.minZ <= 0.0
                && box.maxX >= 1.0 && box.maxY >= 1.0 && box.maxZ >= 1.0;
    }

    static int[] faceCell(BlockHitResult hit, BlockPos pos) {
        int[] cell = coords(hit.getPos(), pos);
        Direction side = hit.getSide();
        if (side.getAxis() == Direction.Axis.X) cell[0] = side == Direction.EAST ? 3 : 0;
        if (side.getAxis() == Direction.Axis.Y) cell[1] = side == Direction.UP ? 3 : 0;
        if (side.getAxis() == Direction.Axis.Z) cell[2] = side == Direction.SOUTH ? 3 : 0;
        return cell;
    }

    private static int[] coords(Vec3d point, BlockPos pos) {
        return new int[]{cell(point.x - pos.getX()), cell(point.y - pos.getY()), cell(point.z - pos.getZ())};
    }

    private static int cell(double local) {
        return Math.max(0, Math.min(3, (int) Math.floor(local * 4.0)));
    }
}
