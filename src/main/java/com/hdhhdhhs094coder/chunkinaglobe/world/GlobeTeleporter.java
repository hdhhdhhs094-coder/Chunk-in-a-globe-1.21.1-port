package com.hdhhdhhs094coder.chunkinaglobe.world;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Moves players into and out of globes. Replaces {@code GlobeDimensionPlacer} and {@code ExitPlacer},
 * which were built on the removed {@code FabricDimensions.teleport} API.
 */
public final class GlobeTeleporter {
    private GlobeTeleporter() {}

    /** Builds the globe's shell and exit, then puts the player in the middle of its floor. */
    public static void enterGlobe(ServerPlayerEntity player, int globeId, RegistryKey<World> returnDimension,
                                  BlockPos returnPos, Block baseBlock) {
        ServerWorld globeWorld = player.getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION);
        if (globeWorld == null) {
            ChunkInAGlobe.LOGGER.error("Globe dimension {} is missing; is the mod's data pack enabled?",
                    ChunkInAGlobe.GLOBE_DIMENSION.getValue());
            return;
        }
        GlobeManager.Globe globe = GlobeManager.getInstance(globeWorld).getOrCreateGlobe(globeId);
        BlockPos globePos = globe.getGlobeLocation();
        BlockPos spawnPos = globePos.add(8, 1, 8);
        buildGlobe(globeWorld, globePos, spawnPos, globeId, returnDimension, returnPos, baseBlock);

        player.teleportTo(new TeleportTarget(globeWorld, Vec3d.ofBottomCenter(spawnPos), Vec3d.ZERO,
                player.getYaw(), player.getPitch(), TeleportTarget.NO_OP));
    }

    /** Sends the player back to the globe they came from, or to their respawn point if that is unknown. */
    public static void exitGlobe(ServerPlayerEntity player, @Nullable RegistryKey<World> returnDimension,
                                 @Nullable BlockPos returnPos) {
        ServerWorld destination = returnDimension == null ? null : player.getServer().getWorld(returnDimension);
        TeleportTarget target;
        if (destination != null && returnPos != null) {
            // Stand on top of the globe that was used to enter.
            target = new TeleportTarget(destination, Vec3d.ofBottomCenter(returnPos.up()), Vec3d.ZERO,
                    player.getYaw(), player.getPitch(), TeleportTarget.NO_OP);
        } else {
            target = player.getRespawnTarget(true, TeleportTarget.NO_OP);
        }
        player.teleportTo(target);
    }

    private static void buildGlobe(ServerWorld world, BlockPos globePos, BlockPos spawnPos, int globeId,
                                   RegistryKey<World> returnDimension, BlockPos returnPos, Block baseBlock) {
        int max = GlobeSection.GLOBE_SIZE - 1;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = 0; x <= max; x++) {
            for (int y = 0; y <= max; y++) {
                for (int z = 0; z <= max; z++) {
                    if (x == 0 || x == max || y == 0 || y == max || z == 0 || z == max) {
                        mutable.set(globePos.getX() + x, globePos.getY() + y, globePos.getZ() + z);
                        world.setBlockState(mutable, Blocks.BARRIER.getDefaultState());
                    }
                }
            }
        }

        BlockPos exitPos = spawnPos.down();
        world.setBlockState(exitPos, ChunkInAGlobe.GLOBE_BLOCK.getDefaultState());
        if (world.getBlockEntity(exitPos) instanceof GlobeBlockEntity exit) {
            exit.setGlobeID(globeId);
            exit.setBaseBlock(baseBlock);
            if (returnPos != null && returnDimension != null) {
                exit.setReturnPos(returnPos, returnDimension);
            }
            exit.sync();
        }
    }
}
