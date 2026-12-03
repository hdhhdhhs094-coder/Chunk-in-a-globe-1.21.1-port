package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeEntitiesPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Map;

/** Client copy of a globe's contents, as last sent by the server. */
public final class ClientGlobeSection {
    public static final ClientGlobeSection EMPTY = new ClientGlobeSection();

    private List<GlobeBlocksPayload.Entry> blocks = List.of();
    private Map<Entity, Vec3d> entities = Map.of();

    public List<GlobeBlocksPayload.Entry> getBlocks() {
        return blocks;
    }

    /** Entities to draw, with their position relative to the globe origin. */
    public Map<Entity, Vec3d> getEntities() {
        return entities;
    }

    void setBlocks(List<GlobeBlocksPayload.Entry> blocks) {
        this.blocks = blocks;
    }

    void setEntities(List<GlobeEntitiesPayload.Entry> entries, ClientWorld world) {
        Map<Entity, Vec3d> created = new java.util.LinkedHashMap<>();
        for (GlobeEntitiesPayload.Entry entry : entries) {
            Entity entity = create(entry, world);
            if (entity != null) {
                created.put(entity, new Vec3d(entry.relativePos()));
            }
        }
        this.entities = created;
    }

    private static Entity create(GlobeEntitiesPayload.Entry entry, ClientWorld world) {
        try {
            Entity entity;
            if (entry.type() == EntityType.PLAYER) {
                GameProfile profile = entry.profile().orElseGet(() -> MinecraftClient.getInstance().getGameProfile());
                entity = new OtherClientPlayerEntity(world, profile);
            } else {
                entity = entry.type().create(world);
                if (entity == null) {
                    return null;
                }
            }
            entity.readNbt(entry.data());
            entity.setPos(0, 0, 0);
            entity.prevX = 0;
            entity.prevY = 0;
            entity.prevZ = 0;
            entity.lastRenderX = 0;
            entity.lastRenderY = 0;
            entity.lastRenderZ = 0;
            return entity;
        } catch (RuntimeException e) {
            ChunkInAGlobe.LOGGER.debug("Could not create globe copy of {}", entry.type(), e);
            return null;
        }
    }
}
