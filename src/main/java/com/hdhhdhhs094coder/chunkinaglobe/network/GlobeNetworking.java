package com.hdhhdhhs094coder.chunkinaglobe.network;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeManager;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeSection;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Server side of globe syncing. Ported from {@code GlobeSectionManagerServer}. */
public final class GlobeNetworking {
    /** Players within this many blocks of a globe receive its contents (8 blocks, as in the original). */
    private static final double SYNC_RANGE_SQ = 8 * 8;

    private GlobeNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(GlobeBlocksPayload.ID, GlobeBlocksPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GlobeEntitiesPayload.ID, GlobeEntitiesPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(GlobeUpdateRequestPayload.ID, GlobeUpdateRequestPayload.CODEC);

        // Fabric runs play payload handlers on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(GlobeUpdateRequestPayload.ID, (payload, context) -> {
            for (int id : new LinkedHashSet<>(payload.globeIds())) {
                syncToPlayer(context.player(), id);
            }
        });
    }

    /**
     * Called every tick by a placed globe. Blocks are rescanned once a second but only sent when they changed
     * (or to players that have not had them yet); entities are sent every tick while there are any.
     */
    public static void updateAndSyncToPlayers(GlobeBlockEntity blockEntity, boolean blocks) {
        if (!(blockEntity.getWorld() instanceof ServerWorld serverWorld) || blockEntity.getGlobeID() == -1) {
            return;
        }

        Vec3d center = Vec3d.ofCenter(blockEntity.getPos());
        List<ServerPlayerEntity> nearbyPlayers = new ArrayList<>();
        for (ServerPlayerEntity player : serverWorld.getPlayers()) {
            if (player.squaredDistanceTo(center) < SYNC_RANGE_SQ) {
                nearbyPlayers.add(player);
            }
        }
        if (nearbyPlayers.isEmpty()) {
            return;
        }

        GlobeManager.Globe globe = GlobeManager.getInstance(serverWorld).getGlobe(blockEntity.getGlobeID());
        if (globe == null) {
            return;
        }

        boolean inner = blockEntity.isInner();
        ServerWorld scanWorld = serverWorld.getServer().getWorld(
                inner ? blockEntity.getReturnDimType() : ChunkInAGlobe.GLOBE_DIMENSION);
        if (scanWorld == null) {
            return;
        }
        BlockPos origin = inner ? blockEntity.getInnerScanPos(globe) : globe.getGlobeLocation();
        GlobeSection section = globe.getSection(inner);

        if (blocks) {
            section.buildBlockMap(scanWorld, origin, globe.getRoomSize());
            Set<UUID> nearbyIds = new HashSet<>();
            nearbyPlayers.forEach(player -> nearbyIds.add(player.getUuid()));
            section.retainSyncedPlayers(nearbyIds);
            GlobeBlocksPayload payload = null;
            for (ServerPlayerEntity player : nearbyPlayers) {
                if (section.needsBlocks(player)) {
                    if (payload == null) {
                        payload = section.toBlocksPayload(globe.getId(), inner);
                    }
                    ServerPlayNetworking.send(player, payload);
                }
            }
        } else {
            section.buildEntityList(scanWorld, origin, globe.getRoomSize());
            if (section.getEntities().isEmpty()) {
                return;
            }
            GlobeEntitiesPayload payload = section.toEntitiesPayload(globe.getId(), inner, origin);
            for (ServerPlayerEntity player : nearbyPlayers) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    /** Answers a client request for a globe it is drawing as an item or inside another globe. */
    private static void syncToPlayer(ServerPlayerEntity player, int globeId) {
        if (globeId < 0) {
            return;
        }
        GlobeManager.Globe globe = GlobeManager.getInstance(player.getServerWorld()).getGlobe(globeId);
        ServerWorld globeWorld = player.getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION);
        if (globe == null || globeWorld == null) {
            return;
        }

        BlockPos origin = globe.getGlobeLocation();
        GlobeSection section = globe.getSection(false);
        section.buildBlockMap(globeWorld, origin, globe.getRoomSize());
        // The request path cannot tell whether the client still has the blocks, so it always sends them.
        ServerPlayNetworking.send(player, section.toBlocksPayload(globeId, false));
        section.buildEntityList(globeWorld, origin, globe.getRoomSize());
        ServerPlayNetworking.send(player, section.toEntitiesPayload(globeId, false, origin));
    }
}
