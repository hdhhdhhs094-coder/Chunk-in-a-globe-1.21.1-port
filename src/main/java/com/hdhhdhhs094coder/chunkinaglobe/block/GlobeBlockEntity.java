package com.hdhhdhhs094coder.chunkinaglobe.block;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.component.GlobeComponents;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeNetworking;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeManager;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeTeleporter;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class GlobeBlockEntity extends BlockEntity {
    private int globeID = -1;
    @Nullable
    private Block baseBlock;

    @Nullable
    private BlockPos returnPos;
    @Nullable
    private RegistryKey<World> returnDimType;

    public GlobeBlockEntity(BlockPos pos, BlockState state) {
        super(ChunkInAGlobe.GLOBE_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, GlobeBlockEntity globe) {
        if (globe.globeID != -1 && !globe.isInner()) {
            GlobeManager.getInstance((ServerWorld) world).markGlobeForTicking(globe.globeID);
        }
        GlobeNetworking.updateAndSyncToPlayers(globe, world.getTime() % 20 == 0);
    }

    // --- Saving and client sync -------------------------------------------------------------

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        globeID = nbt.contains("globe_id", NbtElement.INT_TYPE) ? nbt.getInt("globe_id") : -1;
        baseBlock = nbt.contains("base_block", NbtElement.STRING_TYPE) ? parseBlock(nbt.getString("base_block")) : null;
        returnPos = null;
        returnDimType = null;
        if (nbt.contains("return_x")) {
            Identifier dim = Identifier.tryParse(nbt.getString("return_dim"));
            if (dim != null) {
                returnPos = new BlockPos(nbt.getInt("return_x"), nbt.getInt("return_y"), nbt.getInt("return_z"));
                returnDimType = RegistryKey.of(RegistryKeys.WORLD, dim);
            }
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putInt("globe_id", globeID);
        if (baseBlock != null) {
            nbt.putString("base_block", Registries.BLOCK.getId(baseBlock).toString());
        }
        if (returnPos != null && returnDimType != null) {
            nbt.putInt("return_x", returnPos.getX());
            nbt.putInt("return_y", returnPos.getY());
            nbt.putInt("return_z", returnPos.getZ());
            nbt.putString("return_dim", returnDimType.getValue().toString());
        }
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    /** Saves and resends this block entity to clients. Replaces {@code BlockEntityClientSerializable.sync()}. */
    public void sync() {
        markDirty();
        if (world != null && !world.isClient) {
            world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_ALL);
        }
    }

    // --- Item components (replace the item's NBT tag) ---------------------------------------

    @Override
    protected void readComponents(BlockEntity.ComponentsAccess components) {
        super.readComponents(components);
        Block base = components.get(GlobeComponents.BASE_BLOCK);
        Integer id = components.get(GlobeComponents.GLOBE_ID);

        // Globes from 1.20.1 worlds keep their old NBT in minecraft:custom_data after the data fixer runs.
        NbtComponent legacy = components.get(DataComponentTypes.CUSTOM_DATA);
        if (legacy != null) {
            NbtCompound tag = legacy.copyNbt();
            if (base == null && tag.contains("base_block", NbtElement.STRING_TYPE)) {
                base = parseBlock(tag.getString("base_block"));
            }
            if (id == null && tag.contains("globe_id", NbtElement.INT_TYPE)) {
                id = tag.getInt("globe_id");
            }
        }

        if (base != null) {
            baseBlock = base;
        }
        if (id != null) {
            globeID = id;
        }
    }

    @Override
    protected void addComponents(ComponentMap.Builder builder) {
        super.addComponents(builder);
        if (baseBlock != null) {
            builder.add(GlobeComponents.BASE_BLOCK, baseBlock);
        }
        if (globeID != -1) {
            builder.add(GlobeComponents.GLOBE_ID, globeID);
        }
    }

    @Override
    @SuppressWarnings("deprecation") // still the hook vanilla block entities override in 1.21.1
    public void removeFromCopiedStackNbt(NbtCompound nbt) {
        super.removeFromCopiedStackNbt(nbt);
        nbt.remove("base_block");
        nbt.remove("globe_id");
    }

    // --- Teleporting ---------------------------------------------------------------------

    public void transportPlayer(ServerPlayerEntity player) {
        if (!(world instanceof ServerWorld serverWorld)) {
            return;
        }
        if (isInner()) {
            GlobeTeleporter.exitGlobe(player, returnDimType, returnPos);
            return;
        }
        if (globeID == -1) {
            globeID = GlobeManager.getInstance(serverWorld).getNextGlobe().getId();
            sync();
        }
        GlobeTeleporter.enterGlobe(player, globeID, world.getRegistryKey(), pos, baseBlock);
    }

    public void setReturnPos(BlockPos returnPos, RegistryKey<World> returnDimType) {
        this.returnPos = returnPos.toImmutable();
        this.returnDimType = returnDimType;
        markDirty();
    }

    public RegistryKey<World> getReturnDimType() {
        return returnDimType == null ? World.OVERWORLD : returnDimType;
    }

    /**
     * Lower corner of the area outside the globe that is shown from inside it: a room-sized cube
     * centred on the globe that was used to enter.
     */
    public BlockPos getInnerScanPos(GlobeManager.Globe globe) {
        int offset = globe.getCenterOffset();
        return returnPos == null ? BlockPos.ORIGIN : returnPos.add(-offset, -offset, -offset);
    }

    public boolean isInner() {
        return world != null && world.getRegistryKey() == ChunkInAGlobe.GLOBE_DIMENSION;
    }

    public int getGlobeID() {
        return globeID;
    }

    public void setGlobeID(int globeID) {
        this.globeID = globeID;
        markDirty();
    }

    public Block getBaseBlock() {
        return baseBlock == null ? Blocks.OAK_PLANKS : baseBlock;
    }

    public void setBaseBlock(@Nullable Block baseBlock) {
        this.baseBlock = baseBlock;
        markDirty();
    }

    @Nullable
    private static Block parseBlock(String id) {
        Identifier identifier = Identifier.tryParse(id);
        return identifier == null ? null : Registries.BLOCK.getOrEmpty(identifier).orElse(null);
    }
}
