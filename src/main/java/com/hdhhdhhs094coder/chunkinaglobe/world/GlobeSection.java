package com.hdhhdhhs094coder.chunkinaglobe.world;

import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeEntitiesPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side snapshot of the blocks and entities in one globe room (or the area around a globe).
 * The client half lives in {@code client.ClientGlobeSection}.
 */
public final class GlobeSection {
    /**
     * Rough caps on the NBT sent per update. Custom payloads to the client are limited to 1 MiB,
     * and one oversized packet would disconnect every player near the globe.
     */
    private static final int ENTITY_DATA_BUDGET = 512 * 1024;
    private static final int BLOCK_ENTITY_DATA_BUDGET = 256 * 1024;

    /** Player NBT keys a client needs to draw a player; everything else (ender chest, spawn point...) stays private. */
    private static final List<String> PLAYER_RENDER_KEYS = List.of(
            "Pos", "Motion", "Rotation", "OnGround", "FallFlying", "Health", "HurtTime", "DeathTime", "SelectedItemSlot");

    private int roomSize;
    private List<GlobeBlocksPayload.Entry> blocks = List.of();
    private final List<Entity> entities = new ArrayList<>();

    /** Players that already have the current {@link #blocks}; cleared whenever the blocks change. */
    private final Set<UUID> syncedPlayers = new HashSet<>();

    /**
     * Scans the {@code roomSize}³ blocks inside the shell whose lower corner is {@code origin}.
     *
     * @return true if anything changed since the last scan
     */
    public boolean buildBlockMap(World world, BlockPos origin, int roomSize) {
        List<GlobeBlocksPayload.Entry> scanned = new ArrayList<>();
        int budget = BLOCK_ENTITY_DATA_BUDGET;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = 1; x <= roomSize; x++) {
            for (int y = 1; y <= roomSize; y++) {
                for (int z = 1; z <= roomSize; z++) {
                    mutable.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = world.getBlockState(mutable);
                    if (state.isAir()) {
                        continue;
                    }
                    Optional<NbtCompound> data = Optional.empty();
                    if (state.hasBlockEntity()) {
                        BlockEntity blockEntity = world.getBlockEntity(mutable);
                        if (blockEntity != null) {
                            NbtCompound nbt = blockEntity.toInitialChunkDataNbt(world.getRegistryManager());
                            int size = nbt.getSizeInBytes();
                            if (!nbt.isEmpty() && size <= budget) {
                                budget -= size;
                                data = Optional.of(nbt);
                            }
                        }
                    }
                    scanned.add(new GlobeBlocksPayload.Entry(new BlockPos(x, y, z), state, data));
                }
            }
        }
        if (roomSize == this.roomSize && scanned.equals(blocks)) {
            return false;
        }
        this.roomSize = roomSize;
        this.blocks = List.copyOf(scanned);
        syncedPlayers.clear();
        return true;
    }

    /**
     * Forgets players that are no longer near the globe, so they get the blocks again when they come back
     * (their client may have dropped its copy, for example after changing dimension).
     */
    public void retainSyncedPlayers(Set<UUID> nearby) {
        syncedPlayers.retainAll(nearby);
    }

    /** True if this player has not been sent the current blocks yet; marks them as sent. */
    public boolean needsBlocks(ServerPlayerEntity player) {
        return syncedPlayers.add(player.getUuid());
    }

    public void buildEntityList(World world, BlockPos origin, int roomSize) {
        entities.clear();
        int shell = roomSize + 2;
        Box box = new Box(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + shell, origin.getY() + shell, origin.getZ() + shell);
        for (Entity entity : world.getOtherEntities(null, box)) {
            if (entities.size() >= GlobeEntitiesPayload.MAX_ENTITIES) {
                break;
            }
            entities.add(entity);
        }
    }

    public List<Entity> getEntities() {
        return entities;
    }

    public GlobeBlocksPayload toBlocksPayload(int globeId, boolean inner) {
        return new GlobeBlocksPayload(globeId, inner, roomSize, blocks);
    }

    public GlobeEntitiesPayload toEntitiesPayload(int globeId, boolean inner, BlockPos origin) {
        List<GlobeEntitiesPayload.Entry> entries = new ArrayList<>(entities.size());
        Vec3d originVec = Vec3d.of(origin);
        int budget = ENTITY_DATA_BUDGET;
        for (Entity entity : entities) {
            Vec3d relative = entity.getPos().subtract(originVec);
            Vector3f relativePos = new Vector3f((float) relative.x, (float) relative.y, (float) relative.z);
            NbtCompound data;
            Optional<GameProfile> profile = Optional.empty();
            if (entity instanceof PlayerEntity player) {
                data = playerRenderData(player);
                profile = Optional.of(player.getGameProfile());
            } else {
                data = entity.writeNbt(new NbtCompound());
                data.remove("Passengers");
            }
            budget -= data.getSizeInBytes();
            if (budget < 0) {
                break; // skip the rest rather than send a packet the client would reject
            }
            entries.add(new GlobeEntitiesPayload.Entry(entity.getType(), data, relativePos, profile));
        }
        return new GlobeEntitiesPayload(globeId, inner, entries);
    }

    private static NbtCompound playerRenderData(PlayerEntity player) {
        NbtCompound full = player.writeNbt(new NbtCompound());
        NbtCompound data = new NbtCompound();
        for (String key : PLAYER_RENDER_KEYS) {
            NbtElement element = full.get(key);
            if (element != null) {
                data.put(key, element);
            }
        }
        // Keep only armour (slots 100-103), offhand (-106) and the selected hotbar slot.
        int selected = full.getInt("SelectedItemSlot");
        NbtList visible = new NbtList();
        for (NbtElement element : full.getList("Inventory", NbtElement.COMPOUND_TYPE)) {
            int slot = ((NbtCompound) element).getByte("Slot");
            if (slot >= 100 || slot == -106 || slot == selected) {
                visible.add(element);
            }
        }
        data.put("Inventory", visible);
        return data;
    }
}
