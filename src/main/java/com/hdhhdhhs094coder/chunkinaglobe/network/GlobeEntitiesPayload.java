package com.hdhhdhhs094coder.chunkinaglobe.network;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.RegistryKeys;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * Server to client: the entities inside a globe, so the client can draw copies of them.
 * Replaces the {@code section_update} packet's entity variant.
 */
public record GlobeEntitiesPayload(int globeId, boolean inner, List<Entry> entities) implements CustomPayload {
    public static final int MAX_ENTITIES = 256;
    public static final Id<GlobeEntitiesPayload> ID = new Id<>(ChunkInAGlobe.id("globe_entities"));
    public static final PacketCodec<RegistryByteBuf, GlobeEntitiesPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, GlobeEntitiesPayload::globeId,
            PacketCodecs.BOOL, GlobeEntitiesPayload::inner,
            Entry.CODEC.collect(PacketCodecs.toList(MAX_ENTITIES)), GlobeEntitiesPayload::entities,
            GlobeEntitiesPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    /**
     * @param relativePos position relative to the globe origin
     * @param profile     set for players only, so the client can build a player model with the right skin
     */
    public record Entry(EntityType<?> type, NbtCompound data, Vector3f relativePos, Optional<GameProfile> profile) {
        public static final PacketCodec<RegistryByteBuf, Entry> CODEC = PacketCodec.tuple(
                PacketCodecs.registryValue(RegistryKeys.ENTITY_TYPE), Entry::type,
                PacketCodecs.NBT_COMPOUND, Entry::data,
                PacketCodecs.VECTOR3F, Entry::relativePos,
                PacketCodecs.GAME_PROFILE.collect(PacketCodecs::optional), Entry::profile,
                Entry::new);
    }
}
