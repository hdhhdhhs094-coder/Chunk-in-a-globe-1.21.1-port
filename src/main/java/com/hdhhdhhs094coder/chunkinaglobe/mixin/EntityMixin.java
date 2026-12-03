package com.hdhhdhhs094coder.chunkinaglobe.mixin;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Explosions inside a globe cannot destroy its exit globe. Runs on the server (it was client-only before). */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "canExplosionDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void globedimension$protectExitGlobe(Explosion explosion, BlockView world, BlockPos pos, BlockState state,
                                                 float explosionPower, CallbackInfoReturnable<Boolean> cir) {
        if (state.isOf(ChunkInAGlobe.GLOBE_BLOCK)
                && ((Entity) (Object) this).getWorld().getRegistryKey() == ChunkInAGlobe.GLOBE_DIMENSION) {
            cir.setReturnValue(false);
        }
    }
}
