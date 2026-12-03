package com.hdhhdhhs094coder.chunkinaglobe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * {@code config/globedimension.json}. Only the server's copy matters: clients learn the room size from the server.
 */
public final class GlobeConfig {
    public static final int DEFAULT_ROOM_SIZE = 15;
    public static final int MIN_ROOM_SIZE = 5;
    /** Larger rooms would make the block sync packet too big. */
    public static final int MAX_ROOM_SIZE = 31;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static int roomSize = DEFAULT_ROOM_SIZE;

    private GlobeConfig() {}

    /** Inner width, height and depth of new globe rooms, in blocks. Always odd so the exit sits in the middle. */
    public static int roomSize() {
        return roomSize;
    }

    public static int sanitizeRoomSize(int size) {
        int clamped = Math.max(MIN_ROOM_SIZE, Math.min(MAX_ROOM_SIZE, size));
        return clamped % 2 == 0 ? clamped + 1 : clamped;
    }

    static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(ChunkInAGlobe.MOD_ID + ".json");
        Data data = new Data();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                Data read = GSON.fromJson(reader, Data.class);
                if (read != null) {
                    data = read;
                }
            } catch (IOException | JsonParseException e) {
                ChunkInAGlobe.LOGGER.error("Could not read {}, using defaults", path, e);
            }
        }
        int size = sanitizeRoomSize(data.room_size);
        if (size != data.room_size) {
            ChunkInAGlobe.LOGGER.warn("room_size {} is not an odd number from {} to {}; using {}",
                    data.room_size, MIN_ROOM_SIZE, MAX_ROOM_SIZE, size);
        }
        roomSize = size;
        data.room_size = size;
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException e) {
            ChunkInAGlobe.LOGGER.warn("Could not write {}", path, e);
        }
    }

    @SuppressWarnings("unused") // fields are read and written by Gson
    private static final class Data {
        private String _comment = "room_size: inner size of NEW globe rooms (odd, " + MIN_ROOM_SIZE + "-"
                + MAX_ROOM_SIZE + "). Existing rooms keep their size.";
        private int room_size = DEFAULT_ROOM_SIZE;
    }
}
