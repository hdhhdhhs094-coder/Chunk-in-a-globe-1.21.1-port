package com.hdhhdhhs094coder.chunkinaglobe.test;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.block.GlobeBlockEntity;
import com.hdhhdhhs094coder.chunkinaglobe.component.GlobeComponents;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeBlocksPayload;
import com.hdhhdhhs094coder.chunkinaglobe.network.GlobeEntitiesPayload;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeManager;
import com.hdhhdhhs094coder.chunkinaglobe.world.GlobeSection;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/** Run with {@code ./gradlew runGametest}. Each test uses an empty 8x8x8 area. */
// createMockCreativeServerPlayerInWorld is marked for removal, but is still the only server-side test player in 1.21.1.
@SuppressWarnings("removal")
public class GlobeGameTests implements FabricGameTest {
    private static final BlockPos GLOBE = new BlockPos(1, 1, 1);

    // --- Crafting ------------------------------------------------------------------------------

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void recipeTakesBaseFromBottomRow(TestContext context) {
        ServerWorld world = context.getWorld();
        CraftingRecipeInput input = grid(Items.STONE, Items.STONE, Items.STONE);
        Optional<RecipeEntry<CraftingRecipe>> match = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world);
        context.assertTrue(match.isPresent(), "glass + three stone should match the globe recipe");
        ItemStack result = match.get().value().craft(input, world.getRegistryManager());
        context.assertTrue(result.isOf(ChunkInAGlobe.GLOBE_ITEM), "result should be a globe, got " + result);
        context.assertTrue(result.get(GlobeComponents.BASE_BLOCK) == Blocks.STONE,
                "base should be stone, got " + result.get(GlobeComponents.BASE_BLOCK));
        context.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void recipeRejectsMixedOrInvalidBase(TestContext context) {
        ServerWorld world = context.getWorld();
        context.assertTrue(world.getRecipeManager()
                        .getFirstMatch(RecipeType.CRAFTING, grid(Items.STONE, Items.COBBLESTONE, Items.STONE), world).isEmpty(),
                "a mixed bottom row must not craft a globe");
        context.assertTrue(world.getRecipeManager()
                        .getFirstMatch(RecipeType.CRAFTING, grid(Items.TNT, Items.TNT, Items.TNT), world).isEmpty(),
                "blocks outside #globedimension:base_blocks must not craft a globe");
        context.complete();
    }

    private static CraftingRecipeInput grid(net.minecraft.item.Item a, net.minecraft.item.Item b, net.minecraft.item.Item c) {
        ItemStack glass = new ItemStack(Items.GLASS);
        return CraftingRecipeInput.create(3, 3, List.of(
                glass, glass.copy(), glass.copy(),
                glass.copy(), ItemStack.EMPTY, glass.copy(),
                new ItemStack(a), new ItemStack(b), new ItemStack(c)));
    }

    // --- Entering and leaving --------------------------------------------------------------------

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void enterBuildsRoomAndExitReturns(TestContext context) {
        GlobeBlockEntity globe = placeGlobe(context);
        ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
        try {
            globe.transportPlayer(player);
            context.assertTrue(player.getServerWorld().getRegistryKey() == ChunkInAGlobe.GLOBE_DIMENSION,
                    "player should be in the globe dimension");

            GlobeManager.Globe record = GlobeManager.getInstance(context.getWorld()).getGlobe(globe.getGlobeID());
            context.assertTrue(record != null, "entering should create a globe record");
            ServerWorld globeWorld = globeWorld(context);
            context.assertTrue(globeWorld.getBlockState(record.getGlobeLocation()).isOf(Blocks.BARRIER),
                    "the room's corner should be a barrier");
            context.assertTrue(player.getBlockPos().equals(record.getExitPos().up()),
                    "player should stand on the exit, at " + player.getBlockPos());

            GlobeBlockEntity exit = (GlobeBlockEntity) globeWorld.getBlockEntity(record.getExitPos());
            context.assertTrue(exit != null && exit.getGlobeID() == globe.getGlobeID(), "exit globe should match");
            exit.transportPlayer(player);
            context.assertTrue(player.getServerWorld() == context.getWorld(), "player should be back in the test world");
            context.assertTrue(player.getBlockPos().equals(context.getAbsolutePos(GLOBE).up()),
                    "player should be on top of the globe, at " + player.getBlockPos());
        } finally {
            removePlayer(player);
        }
        context.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void brokenGlobeKeepsItsRoom(TestContext context) {
        GlobeBlockEntity globe = placeGlobe(context);
        globe.setGlobeID(GlobeManager.getInstance(context.getWorld()).getNextGlobe().getId());
        ItemStack stack = context.getWorld().getBlockState(context.getAbsolutePos(GLOBE)).getBlock()
                .getPickStack(context.getWorld(), context.getAbsolutePos(GLOBE), context.getWorld().getBlockState(context.getAbsolutePos(GLOBE)));
        context.assertTrue(Integer.valueOf(globe.getGlobeID()).equals(stack.get(GlobeComponents.GLOBE_ID)),
                "the item should carry the globe id");
        context.assertTrue(stack.get(GlobeComponents.BASE_BLOCK) == Blocks.STONE, "the item should carry the base block");
        context.complete();
    }

    // --- Syncing ----------------------------------------------------------------------------------

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void sectionSendsBlockEntityDataAndOnlyChanges(TestContext context) {
        ServerWorld globeWorld = globeWorld(context);
        GlobeManager.Globe record = GlobeManager.getInstance(context.getWorld()).getNextGlobe();
        BlockPos corner = record.getGlobeLocation();
        globeWorld.setBlockState(corner.add(2, 1, 2), Blocks.OAK_SIGN.getDefaultState());
        globeWorld.setBlockState(corner.add(3, 1, 3), Blocks.WATER.getDefaultState());

        GlobeSection section = new GlobeSection();
        context.assertTrue(section.buildBlockMap(globeWorld, corner, record.getRoomSize()), "first scan should change");
        GlobeBlocksPayload payload = section.toBlocksPayload(record.getId(), false);
        GlobeBlocksPayload.Entry sign = payload.blocks().stream()
                .filter(entry -> entry.state().isOf(Blocks.OAK_SIGN)).findFirst().orElse(null);
        context.assertTrue(sign != null && sign.pos().equals(new BlockPos(2, 1, 2)), "sign should be in the payload");
        context.assertTrue(sign.blockEntityData().isPresent() && sign.blockEntityData().get().contains("front_text"),
                "sign text should be sent");
        context.assertTrue(payload.blocks().stream().anyMatch(entry -> entry.state().isOf(Blocks.WATER)),
                "water should be sent");

        context.assertTrue(!section.buildBlockMap(globeWorld, corner, record.getRoomSize()),
                "an unchanged room should not count as changed");
        globeWorld.setBlockState(corner.add(4, 1, 4), Blocks.STONE.getDefaultState());
        context.assertTrue(section.buildBlockMap(globeWorld, corner, record.getRoomSize()),
                "placing a block should count as a change");

        ServerPlayerEntity a = context.createMockCreativeServerPlayerInWorld();
        ServerPlayerEntity b = context.createMockCreativeServerPlayerInWorld();
        try {
            context.assertTrue(section.needsBlocks(a) && section.needsBlocks(b), "both players need the blocks");
            context.assertTrue(!section.needsBlocks(a), "a player should not get the same blocks twice");
            section.retainSyncedPlayers(java.util.Set.of(b.getUuid()));
            context.assertTrue(section.needsBlocks(a), "a player who walked away should get the blocks again");
        } finally {
            removePlayer(a);
            removePlayer(b);
        }
        context.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void payloadsSurviveTheNetworkCodec(TestContext context) {
        RegistryByteBuf buf = new RegistryByteBuf(Unpooled.buffer(), context.getWorld().getRegistryManager());
        NbtCompound data = new NbtCompound();
        data.putInt("globe_id", 7);
        GlobeBlocksPayload blocks = new GlobeBlocksPayload(3, true, 21, List.of(
                new GlobeBlocksPayload.Entry(new BlockPos(1, 2, 3), Blocks.OAK_SIGN.getDefaultState(), Optional.of(data)),
                new GlobeBlocksPayload.Entry(new BlockPos(4, 5, 6), Blocks.WATER.getDefaultState(), Optional.empty())));
        GlobeBlocksPayload.CODEC.encode(buf, blocks);
        context.assertTrue(blocks.equals(GlobeBlocksPayload.CODEC.decode(buf)), "block payload should round-trip");

        GlobeEntitiesPayload entities = new GlobeEntitiesPayload(3, false, List.of(
                new GlobeEntitiesPayload.Entry(EntityType.PIG, new NbtCompound(), new Vector3f(1.5F, 2F, 3.25F), Optional.empty())));
        GlobeEntitiesPayload.CODEC.encode(buf, entities);
        context.assertTrue(entities.equals(GlobeEntitiesPayload.CODEC.decode(buf)), "entity payload should round-trip");
        context.complete();
    }

    // --- Admin command ----------------------------------------------------------------------------

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void deleteCommandEmptiesRoom(TestContext context) {
        ServerWorld globeWorld = globeWorld(context);
        GlobeManager manager = GlobeManager.getInstance(context.getWorld());
        GlobeManager.Globe record = manager.getNextGlobe();
        BlockPos corner = record.getGlobeLocation();
        globeWorld.setBlockState(corner, Blocks.BARRIER.getDefaultState());
        globeWorld.setBlockState(corner.add(2, 1, 2), Blocks.CHEST.getDefaultState());

        var server = context.getWorld().getServer();
        server.getCommandManager().executeWithPrefix(server.getCommandSource(),
                "globedimension delete " + record.getId());

        context.assertTrue(manager.getGlobe(record.getId()) == null, "the globe record should be gone");
        context.assertTrue(globeWorld.getBlockState(corner).isAir(), "the room's walls should be gone");
        context.assertTrue(globeWorld.getBlockState(corner.add(2, 1, 2)).isAir(), "the room's contents should be gone");
        context.complete();
    }

    // --- Helpers ----------------------------------------------------------------------------------

    private static GlobeBlockEntity placeGlobe(TestContext context) {
        context.setBlockState(GLOBE, ChunkInAGlobe.GLOBE_BLOCK);
        GlobeBlockEntity globe = context.getBlockEntity(GLOBE);
        globe.setBaseBlock(Blocks.STONE);
        return globe;
    }

    private static ServerWorld globeWorld(TestContext context) {
        ServerWorld world = context.getWorld().getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION);
        if (world == null) {
            context.throwGameTestException("the globe dimension was not loaded from the data pack");
        }
        return world;
    }

    private static void removePlayer(ServerPlayerEntity player) {
        player.getServer().getPlayerManager().remove(player);
    }
}
