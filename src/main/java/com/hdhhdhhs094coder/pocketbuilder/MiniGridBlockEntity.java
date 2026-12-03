package com.hdhhdhhs094coder.pocketbuilder;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

public final class MiniGridBlockEntity extends BlockEntity {
    private final BlockState[] cells = new BlockState[64];

    public MiniGridBlockEntity(BlockPos pos, BlockState state) {
        super(PocketBuilder.MINI_GRID_BLOCK_ENTITY, pos, state);
        java.util.Arrays.fill(cells, Blocks.AIR.getDefaultState());
    }

    public BlockState getCell(int x, int y, int z) {
        return cells[index(x, y, z)];
    }

    public boolean setCell(int x, int y, int z, BlockState state) {
        int index = index(x, y, z);
        if (!cells[index].isAir()) return false;
        cells[index] = state;
        markDirty();
        sync();
        return true;
    }

    public BlockState removeCell(int x, int y, int z) {
        int index = index(x, y, z);
        BlockState old = cells[index];
        if (old.isAir()) return Blocks.AIR.getDefaultState();
        cells[index] = Blocks.AIR.getDefaultState();
        markDirty();
        sync();
        return old;
    }

    public boolean isEmpty() {
        for (BlockState state : cells) if (!state.isAir()) return false;
        return true;
    }

    public VoxelShape getCombinedShape() {
        VoxelShape result = VoxelShapes.empty();
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].isAir()) continue;
            int x = i & 3;
            int z = (i >> 2) & 3;
            int y = (i >> 4) & 3;
            result = VoxelShapes.union(result, VoxelShapes.cuboid(
                    new Box(x / 4.0, y / 4.0, z / 4.0, (x + 1) / 4.0, (y + 1) / 4.0, (z + 1) / 4.0)));
        }
        return result;
    }

    private void sync() {
        if (world != null && !world.isClient) world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_ALL);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        NbtList list = new NbtList();
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].isAir()) continue;
            NbtCompound entry = new NbtCompound();
            entry.putInt("Slot", i);
            BlockState.CODEC.encodeStart(registries.getOps(NbtOps.INSTANCE), cells[i])
                    .result().ifPresent(encoded -> entry.put("State", encoded));
            list.add(entry);
        }
        nbt.put("Cells", list);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        java.util.Arrays.fill(cells, Blocks.AIR.getDefaultState());
        NbtList list = nbt.getList("Cells", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            int slot = entry.getInt("Slot");
            if (slot < 0 || slot >= cells.length || !entry.contains("State", NbtElement.COMPOUND_TYPE)) continue;
            cells[slot] = BlockState.CODEC.parse(registries.getOps(NbtOps.INSTANCE), entry.get("State"))
                    .result().orElse(Blocks.AIR.getDefaultState());
        }
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    @Override
    public Packet<net.minecraft.network.listener.ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    private static int index(int x, int y, int z) {
        if (x < 0 || x > 3 || y < 0 || y > 3 || z < 0 || z > 3) throw new IndexOutOfBoundsException();
        return x | (z << 2) | (y << 4);
    }
}
