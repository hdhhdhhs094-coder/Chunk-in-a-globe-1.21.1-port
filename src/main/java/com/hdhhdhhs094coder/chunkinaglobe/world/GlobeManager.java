package com.hdhhdhhs094coder.chunkinaglobe.world;

import com.hdhhdhhs094coder.chunkinaglobe.ChunkInAGlobe;
import com.hdhhdhhs094coder.chunkinaglobe.GlobeConfig;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;

/**
 * Tracks every globe and keeps the chunks of globes in use force-loaded.
 * Stored with the overworld's persistent state, under the same key as the original mod.
 */
public final class GlobeManager extends PersistentState {
    private static final String SAVE_KEY = ChunkInAGlobe.MOD_ID + "_globes";
    private static final long KEEP_ALIVE_TIME = 20 * 10; // 10 seconds

    private final Int2ObjectMap<Globe> globes = new Int2ObjectOpenHashMap<>();
    private final Int2LongMap tickingGlobes = new Int2LongOpenHashMap();
    private final ServerWorld world;

    private GlobeManager(ServerWorld world) {
        this.world = world;
    }

    public static GlobeManager getInstance(ServerWorld world) {
        ServerWorld overworld = world.getRegistryKey() == World.OVERWORLD ? world : world.getServer().getOverworld();
        PersistentState.Type<GlobeManager> type = new PersistentState.Type<>(
                () -> new GlobeManager(overworld),
                (nbt, registries) -> fromNbt(overworld, nbt),
                null); // Fabric API accepts a null DataFixTypes
        return overworld.getPersistentStateManager().getOrCreate(type, SAVE_KEY);
    }

    /** Creates a globe with the room size currently set in the config. */
    public Globe getNextGlobe() {
        int nextId = 0;
        for (int id : globes.keySet()) {
            nextId = Math.max(nextId, id + 1);
        }
        Globe globe = new Globe(nextId, GlobeConfig.roomSize());
        globes.put(nextId, globe);
        markDirty();
        return globe;
    }

    /** Returns the globe with this id, or null if no globe with this id exists. */
    @Nullable
    public Globe getGlobe(int id) {
        return globes.get(id);
    }

    /**
     * Returns the globe with this id, recreating its record if it is missing
     * (for example a globe item carried over from another save, or a deleted globe).
     */
    public Globe getOrCreateGlobe(int id) {
        if (id < 0) {
            throw new IllegalArgumentException("Invalid globe id: " + id);
        }
        Globe globe = globes.get(id);
        if (globe == null) {
            globe = new Globe(id, GlobeConfig.roomSize());
            globes.put(id, globe);
            markDirty();
        }
        return globe;
    }

    public Collection<Globe> getGlobes() {
        return Collections.unmodifiableCollection(globes.values());
    }

    public boolean isTicking(int id) {
        return tickingGlobes.containsKey(id);
    }

    /** Forgets a globe. The caller clears its room. */
    public void removeGlobe(int id) {
        if (tickingGlobes.containsKey(id)) {
            setForced(id, false);
            tickingGlobes.remove(id);
        }
        globes.remove(id);
        markDirty();
    }

    public void tick() {
        long currentTime = world.getTime();
        IntList expired = new IntArrayList();
        for (Int2LongMap.Entry entry : tickingGlobes.int2LongEntrySet()) {
            if (currentTime - entry.getLongValue() > KEEP_ALIVE_TIME) {
                expired.add(entry.getIntKey());
            }
        }
        for (int id : expired) {
            setForced(id, false);
            tickingGlobes.remove(id);
            markDirty();
        }
    }

    public void markGlobeForTicking(int id) {
        if (!tickingGlobes.containsKey(id)) {
            setForced(id, true);
            markDirty();
        }
        tickingGlobes.put(id, world.getTime());
    }

    private void setForced(int id, boolean forced) {
        ServerWorld globeWorld = world.getServer().getWorld(ChunkInAGlobe.GLOBE_DIMENSION);
        if (globeWorld != null) {
            ChunkPos chunk = Globe.chunkPosOf(id);
            globeWorld.setChunkForced(chunk.x, chunk.z, forced);
        }
    }

    private static GlobeManager fromNbt(ServerWorld world, NbtCompound nbt) {
        GlobeManager manager = new GlobeManager(world);
        NbtCompound globesTag = nbt.getCompound("globes");
        for (String key : globesTag.getKeys()) {
            try {
                int id = Integer.parseInt(key);
                NbtCompound globeTag = globesTag.getCompound(key);
                // Globes saved before room sizes existed are the original 15 blocks.
                int size = globeTag.contains("size", NbtElement.INT_TYPE)
                        ? GlobeConfig.sanitizeRoomSize(globeTag.getInt("size"))
                        : GlobeConfig.DEFAULT_ROOM_SIZE;
                manager.globes.put(id, new Globe(id, size));
            } catch (NumberFormatException ignored) {
            }
        }
        // Globes that were force-loaded when the world was saved stay loaded until they time out.
        NbtCompound tickingTag = nbt.getCompound("ticking_globes");
        for (String key : tickingTag.getKeys()) {
            try {
                manager.tickingGlobes.put(Integer.parseInt(key), world.getTime());
            } catch (NumberFormatException ignored) {
            }
        }
        return manager;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtCompound globesTag = new NbtCompound();
        for (Globe globe : globes.values()) {
            NbtCompound globeTag = new NbtCompound();
            globeTag.putInt("size", globe.getRoomSize());
            globesTag.put(Integer.toString(globe.getId()), globeTag);
        }
        nbt.put("globes", globesTag);

        NbtCompound tickingTag = new NbtCompound();
        for (int id : tickingGlobes.keySet()) {
            tickingTag.putBoolean(Integer.toString(id), true);
        }
        nbt.put("ticking_globes", tickingTag);
        return nbt;
    }

    public static final class Globe {
        private final int id;
        private final int roomSize;
        private final GlobeSection section = new GlobeSection();
        private final GlobeSection innerSection = new GlobeSection();

        private Globe(int id, int roomSize) {
            this.id = id;
            this.roomSize = roomSize;
        }

        static ChunkPos chunkPosOf(int id) {
            return new ChunkPos(0, id * 100);
        }

        public int getId() {
            return id;
        }

        /** Inner size of the room in blocks (15 for the original globes). */
        public int getRoomSize() {
            return roomSize;
        }

        /** Size of the room including its barrier walls. */
        public int getShellSize() {
            return roomSize + 2;
        }

        /** Offset of the exit globe from the shell corner on the x and z axes. */
        public int getCenterOffset() {
            return (roomSize + 1) / 2;
        }

        public ChunkPos getChunkPos() {
            return chunkPosOf(id);
        }

        /** The lower corner of the globe's barrier shell in the globe dimension. */
        public BlockPos getGlobeLocation() {
            ChunkPos chunkPos = getChunkPos();
            return new BlockPos(chunkPos.getStartX(), 128, chunkPos.getStartZ());
        }

        public BlockPos getExitPos() {
            return getGlobeLocation().add(getCenterOffset(), 0, getCenterOffset());
        }

        /**
         * @param inner true for the view out of the globe (the area around the globe in the outside world),
         *              false for the view into it
         */
        public GlobeSection getSection(boolean inner) {
            return inner ? innerSection : section;
        }
    }
}
