package com.hdhhdhhs094coder.chunkinaglobe.client;

import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockItem;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeEntitiesPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeUpdateRequestPayload;
import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Client cache of globe contents and the requests for globes drawn as items. */
public final class GlobeSectionManagerClient {
    private static final Int2ObjectMap<ClientGlobeSection> SECTIONS = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectMap<ClientGlobeSection> INNER_SECTIONS = new Int2ObjectOpenHashMap<>();
    private static final IntSet UPDATE_QUEUE = new IntLinkedOpenHashSet();

    private GlobeSectionManagerClient() {}

    public static ClientGlobeSection getGlobeSection(int globeId, boolean inner) {
        return (inner ? INNER_SECTIONS : SECTIONS).getOrDefault(globeId, ClientGlobeSection.EMPTY);
    }

    private static ClientGlobeSection getOrCreate(int globeId, boolean inner) {
        return (inner ? INNER_SECTIONS : SECTIONS).computeIfAbsent(globeId, id -> new ClientGlobeSection(inner));
    }

    public static void requestGlobeUpdate(int globeId) {
        UPDATE_QUEUE.add(globeId);
    }

    public static void register() {
        // Fabric runs play payload handlers on the client thread.
        ClientPlayNetworking.registerGlobalReceiver(GlobeBlocksPayload.ID, (payload, context) ->
                getOrCreate(payload.globeId(), payload.inner()).setBlocks(payload.roomSize(), payload.blocks()));

        ClientPlayNetworking.registerGlobalReceiver(GlobeEntitiesPayload.ID, (payload, context) -> {
            if (context.client().world != null) {
                getOrCreate(payload.globeId(), payload.inner()).setEntities(payload.entities(), context.client().world);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(GlobeSectionManagerClient::tick);

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public Identifier getFabricId() {
                        return ChunkInAGlobe.id("globe_meshes");
                    }

                    @Override
                    public void reload(ResourceManager manager) {
                        ClientGlobeSection.onResourceReload();
                    }
                });
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            // Do not carry globe contents across worlds or servers.
            UPDATE_QUEUE.clear();
            SECTIONS.clear();
            INNER_SECTIONS.clear();
            return;
        }
        if (UPDATE_QUEUE.isEmpty()) {
            return;
        }
        boolean holdingGlobe = client.player.getMainHandStack().getItem() instanceof GlobeBlockItem;
        if (client.world.getTime() % 20 == 0 || holdingGlobe) {
            List<Integer> ids = new ArrayList<>(UPDATE_QUEUE);
            if (ids.size() > GlobeUpdateRequestPayload.MAX_REQUESTS) {
                ids = ids.subList(0, GlobeUpdateRequestPayload.MAX_REQUESTS);
            }
            if (ClientPlayNetworking.canSend(GlobeUpdateRequestPayload.ID)) {
                ClientPlayNetworking.send(new GlobeUpdateRequestPayload(List.copyOf(ids)));
            }
            UPDATE_QUEUE.clear();
        }
    }
}
