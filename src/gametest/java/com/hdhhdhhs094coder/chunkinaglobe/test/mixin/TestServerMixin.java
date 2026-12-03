package com.hdhhdhhs094coder.chunkinaglobe.test.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.SaveLoading;
import net.minecraft.test.TestServer;
import net.minecraft.world.dimension.DimensionOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Test-only. Vanilla's game test server builds its world from an empty dimension registry, so dimensions
 * from data packs (like the globe dimension) never exist there. Hand it the dimensions the data packs
 * actually loaded, as a normal server does, so the tests exercise the mod's real dimension JSON.
 */
@Mixin(TestServer.class)
abstract class TestServerMixin {
    @ModifyArg(method = "method_40377", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder;toConfig(Lnet/minecraft/registry/Registry;)Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder$DimensionsConfig;"))
    private static Registry<DimensionOptions> globedimension$useDataPackDimensions(
            Registry<DimensionOptions> empty, @Local(argsOnly = true) SaveLoading.LoadContextSupplierContext context) {
        return context.dimensionsRegistryManager().get(RegistryKeys.DIMENSION);
    }
}
