package com.hdhhdhhs094coder.chunkinaglobe;

import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeManager;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeTeleporter;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.TeleportTarget;

import java.util.Comparator;
import java.util.List;

/**
 * {@code /globedimension list | info <id> | tp <id> | delete <id>}, for operators to find and remove
 * globe rooms nobody uses any more.
 */
public final class GlobeCommand {
    private static final DynamicCommandExceptionType UNKNOWN_GLOBE =
            new DynamicCommandExceptionType(id -> Text.translatable("commands.globedimension.unknown", id));
    private static final SimpleCommandExceptionType NO_DIMENSION =
            new SimpleCommandExceptionType(Text.translatable("commands.globedimension.no_dimension"));

    private GlobeCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal(ChunkInAGlobe.MOD_ID)
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("list").executes(GlobeCommand::list))
                .then(CommandManager.literal("info")
                        .then(CommandManager.argument("id", IntegerArgumentType.integer(0))
                                .executes(context -> info(context, IntegerArgumentType.getInteger(context, "id")))))
                .then(CommandManager.literal("tp")
                        .then(CommandManager.argument("id", IntegerArgumentType.integer(0))
                                .executes(context -> teleport(context, IntegerArgumentType.getInteger(context, "id")))))
                .then(CommandManager.literal("delete")
                        .then(CommandManager.argument("id", IntegerArgumentType.integer(0))
                                .executes(context -> delete(context, IntegerArgumentType.getInteger(context, "id"))))));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        GlobeManager manager = GlobeManager.getInstance(source.getServer().getOverworld());
        List<GlobeManager.Globe> globes = manager.getGlobes().stream()
                .sorted(Comparator.comparingInt(GlobeManager.Globe::getId))
                .toList();
        if (globes.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("commands.globedimension.list.empty"), false);
            return 0;
        }
        source.sendFeedback(() -> Text.translatable("commands.globedimension.list", globes.size()), false);
        for (GlobeManager.Globe globe : globes) {
            source.sendFeedback(() -> describe(manager, globe), false);
        }
        return globes.size();
    }

    private static int info(CommandContext<ServerCommandSource> context, int id) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        GlobeManager manager = GlobeManager.getInstance(source.getServer().getOverworld());
        GlobeManager.Globe globe = requireGlobe(manager, id);
        source.sendFeedback(() -> describe(manager, globe), false);
        return 1;
    }

    private static Text describe(GlobeManager manager, GlobeManager.Globe globe) {
        BlockPos corner = globe.getGlobeLocation();
        return Text.translatable("commands.globedimension.info", globe.getId(), globe.getRoomSize(),
                corner.getX(), corner.getY(), corner.getZ(),
                Text.translatable(manager.isTicking(globe.getId())
                        ? "commands.globedimension.info.loaded" : "commands.globedimension.info.unloaded"));
    }

    /** Visits a room; its exit then brings the operator back to where they ran the command. */
    private static int teleport(CommandContext<ServerCommandSource> context, int id) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayerOrThrow();
        GlobeManager manager = GlobeManager.getInstance(source.getServer().getOverworld());
        requireGlobe(manager, id);
        if (source.getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION) == null) {
            throw NO_DIMENSION.create();
        }
        // Leaving the room puts the player on top of the "return" position, so aim one block below them.
        GlobeTeleporter.enterGlobe(player, id, player.getServerWorld().getRegistryKey(),
                player.getBlockPos().down(), Blocks.OAK_PLANKS);
        return 1;
    }

    /** Empties a room, sends anyone inside it home, and forgets the globe. */
    private static int delete(CommandContext<ServerCommandSource> context, int id) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        GlobeManager manager = GlobeManager.getInstance(source.getServer().getOverworld());
        GlobeManager.Globe globe = requireGlobe(manager, id);
        ServerWorld globeWorld = source.getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION);
        if (globeWorld == null) {
            throw NO_DIMENSION.create();
        }

        BlockPos corner = globe.getGlobeLocation();
        int shell = globe.getShellSize();
        Box box = new Box(corner.getX(), corner.getY(), corner.getZ(),
                corner.getX() + shell, corner.getY() + shell, corner.getZ() + shell);

        for (ServerPlayerEntity player : globeWorld.getEntitiesByClass(ServerPlayerEntity.class, box, p -> true)) {
            player.teleportTo(player.getRespawnTarget(true, TeleportTarget.NO_OP));
        }

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = 0; x < shell; x++) {
            for (int y = 0; y < shell; y++) {
                for (int z = 0; z < shell; z++) {
                    mutable.set(corner.getX() + x, corner.getY() + y, corner.getZ() + z);
                    BlockEntity blockEntity = globeWorld.getBlockEntity(mutable);
                    // Empty containers first so deleting the room does not spill their items.
                    Clearable.clear(blockEntity);
                    globeWorld.setBlockState(mutable, Blocks.AIR.getDefaultState(),
                            Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                }
            }
        }
        for (Entity entity : globeWorld.getOtherEntities(null, box, entity -> !(entity instanceof ServerPlayerEntity))) {
            entity.discard();
        }

        manager.removeGlobe(id);
        source.sendFeedback(() -> Text.translatable("commands.globedimension.delete", id), true);
        return 1;
    }

    private static GlobeManager.Globe requireGlobe(GlobeManager manager, int id) throws CommandSyntaxException {
        GlobeManager.Globe globe = manager.getGlobe(id);
        if (globe == null) {
            throw UNKNOWN_GLOBE.create(id);
        }
        return globe;
    }
}
