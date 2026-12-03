package com.hdhhdhhs094coder.chunkinaglobe.network;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.GlobeConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Optional;

/**
 * Server to client: every non-air block inside a globe, positioned relative to the globe origin.
 * Replaces the {@code section_update} packet's block variant.
 *
 * @param roomSize inner size of the room, so the client can scale the miniature to fit
 */
public record GlobeBlocksPayload(int globeId, boolean inner, int roomSize, List<Entry> blocks) implements CustomPayload {
    public static final int MAX_BLOCKS = GlobeConfig.MAX_ROOM_SIZE * GlobeConfig.MAX_ROOM_SIZE * GlobeConfig.MAX_ROOM_SIZE;
    public static final Id<GlobeBlocksPayload> ID = new Id<>(ChunkInAGlobe.id("globe_blocks"));
    public static final PacketCodec<RegistryByteBuf, GlobeBlocksPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, GlobeBlocksPayload::globeId,
            PacketCodecs.BOOL, GlobeBlocksPayload::inner,
            PacketCodecs.VAR_INT, GlobeBlocksPayload::roomSize,
            Entry.CODEC.collect(PacketCodecs.toList(MAX_BLOCKS)), GlobeBlocksPayload::blocks,
            GlobeBlocksPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    /**
     * @param blockEntityData what vanilla would send a client about this block's block entity
     *                        (sign text, banner patterns, the id of a globe...), if anything
     */
    public record Entry(BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityData) {
        public static final PacketCodec<RegistryByteBuf, Entry> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, Entry::pos,
                PacketCodecs.entryOf(Block.STATE_IDS), Entry::state,
                PacketCodecs.NBT_COMPOUND.collect(PacketCodecs::optional), Entry::blockEntityData,
                Entry::new);
    }
}
