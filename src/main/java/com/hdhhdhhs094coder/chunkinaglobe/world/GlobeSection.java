package com.hdhhdhhs094coder.chunkinaglobe.world;

import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeEntitiesPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Server-side snapshot of the blocks and entities in a 17x17x17 globe.
 * The client half lives in {@code client.ClientGlobeSection}.
 */
public final class GlobeSection {
    public static final int GLOBE_SIZE = 17;

    /** Player NBT keys a client needs to draw a player; everything else (ender chest, spawn point...) stays private. */
    private static final List<String> PLAYER_RENDER_KEYS = List.of(
            "Pos", "Motion", "Rotation", "OnGround", "FallFlying", "Health", "HurtTime", "DeathTime", "SelectedItemSlot");

    /**
     * Rough cap on the entity NBT sent per update. Custom payloads to the client are limited to 1 MiB,
     * and one oversized packet would disconnect every player near the globe.
     */
    private static final int ENTITY_DATA_BUDGET = 512 * 1024;

    private final List<GlobeBlocksPayload.Entry> blocks = new ArrayList<>();
    private final List<Entity> entities = new ArrayList<>();

    public void buildBlockMap(World world, BlockPos origin) {
        blocks.clear();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = 1; x < GLOBE_SIZE - 1; x++) {
            for (int y = 1; y < GLOBE_SIZE - 1; y++) {
                for (int z = 1; z < GLOBE_SIZE - 1; z++) {
                    mutable.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = world.getBlockState(mutable);
                    if (!state.isAir()) {
                        blocks.add(new GlobeBlocksPayload.Entry(new BlockPos(x, y, z), state));
                    }
                }
            }
        }
    }

    public void buildEntityList(World world, BlockPos origin) {
        entities.clear();
        Box box = new Box(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + GLOBE_SIZE, origin.getY() + GLOBE_SIZE, origin.getZ() + GLOBE_SIZE);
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
        return new GlobeBlocksPayload(globeId, inner, List.copyOf(blocks));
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
