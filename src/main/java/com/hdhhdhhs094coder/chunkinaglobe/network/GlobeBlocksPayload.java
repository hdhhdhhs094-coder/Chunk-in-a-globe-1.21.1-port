package com.hdhhdhhs094coder.chunkinaglobe.network;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Server to client: every non-air block inside a globe, positioned relative to the globe origin.
 * Replaces the {@code section_update} packet's block variant.
 */
public record GlobeBlocksPayload(int globeId, boolean inner, List<Entry> blocks) implements CustomPayload {
    public static final int MAX_BLOCKS = 15 * 15 * 15;
    public static final Id<GlobeBlocksPayload> ID = new Id<>(ChunkInAGlobe.id("globe_blocks"));
    public static final PacketCodec<RegistryByteBuf, GlobeBlocksPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, GlobeBlocksPayload::globeId,
            PacketCodecs.BOOL, GlobeBlocksPayload::inner,
            Entry.CODEC.collect(PacketCodecs.toList(MAX_BLOCKS)), GlobeBlocksPayload::blocks,
            GlobeBlocksPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public record Entry(BlockPos pos, BlockState state) {
        public static final PacketCodec<ByteBuf, Entry> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, Entry::pos,
                PacketCodecs.entryOf(Block.STATE_IDS), Entry::state,
                Entry::new);
    }
}
