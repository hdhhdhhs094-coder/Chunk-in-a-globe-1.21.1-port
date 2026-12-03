package com.hdhhdhhs094coder.chunkinaglobe.network;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

import java.util.List;

/**
 * Client to server: asks for the contents of globes the client is drawing as items.
 * Replaces the {@code update_request} packet.
 */
public record GlobeUpdateRequestPayload(List<Integer> globeIds) implements CustomPayload {
    public static final int MAX_REQUESTS = 32;
    public static final Id<GlobeUpdateRequestPayload> ID = new Id<>(ChunkInAGlobe.id("update_request"));
    public static final PacketCodec<RegistryByteBuf, GlobeUpdateRequestPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT.collect(PacketCodecs.toList(MAX_REQUESTS)), GlobeUpdateRequestPayload::globeIds,
            GlobeUpdateRequestPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
