package com.hdhhdhhs094coder.chunkinaglobe.component;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.mojang.serialization.Codec;
import net.minecraft.block.Block;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;

import java.util.function.UnaryOperator;

/**
 * Item data components that replace the 1.20.1 {@code base_block} and {@code globe_id} NBT tags.
 */
public final class GlobeComponents {
    /** The block the globe stands on, shown as its base. */
    public static final ComponentType<Block> BASE_BLOCK = register("base_block", builder -> builder
            .codec(Registries.BLOCK.getCodec())
            .packetCodec(PacketCodecs.registryValue(RegistryKeys.BLOCK)));

    /** The id of the pocket chunk this globe opens. Absent until the globe is first entered. */
    public static final ComponentType<Integer> GLOBE_ID = register("globe_id", builder -> builder
            .codec(Codec.intRange(0, Integer.MAX_VALUE))
            .packetCodec(PacketCodecs.VAR_INT));

    private GlobeComponents() {}

    private static <T> ComponentType<T> register(String name, UnaryOperator<ComponentType.Builder<T>> op) {
        return Registry.register(Registries.DATA_COMPONENT_TYPE, ChunkInAGlobe.id(name),
                op.apply(ComponentType.builder()).build());
    }

    /** Forces class loading so the components are registered during mod initialisation. */
    public static void init() {}
}
