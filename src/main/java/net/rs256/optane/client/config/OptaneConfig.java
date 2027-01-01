package net.rs256.optane.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.rs256.optane.client.profile.FrameMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class OptaneConfig {
    static final boolean DEFAULT_ENABLED = true;
    static final boolean DEFAULT_SHADOW_CHUNKS = false;
    private static final Logger LOGGER = LoggerFactory.getLogger("Optane");

    private final Path path;
    private volatile boolean enabled;
    private volatile boolean shadowChunks = DEFAULT_SHADOW_CHUNKS;
    private volatile boolean terrainOcclusion;
    private volatile boolean terrainBatching;

    private OptaneConfig(Path path, boolean enabled) {
        this.path = path;
        this.enabled = enabled;
    }

    public static OptaneConfig load(Path path) {
        try {
            JsonElement root = JsonParser.parseString(Files.readString(path));
            if (!root.isJsonObject()) throw new JsonParseException("Expected a config object");
            JsonObject json = root.getAsJsonObject();
            OptaneConfig config = new OptaneConfig(path, readBoolean(json, "enabled"));
            if (json.has("shadowChunks")) {
                config.shadowChunks = readBoolean(json, "shadowChunks");
            }
            if (json.has("terrainOcclusion")) {
                config.terrainOcclusion = readBoolean(json, "terrainOcclusion");
            }
            if (json.has("terrainBatching")) {
                config.terrainBatching = readBoolean(json, "terrainBatching");
            }
            return config;
        } catch (NoSuchFileException missing) {
            return new OptaneConfig(path, DEFAULT_ENABLED);
        } catch (IOException | JsonParseException error) {
            LOGGER.warn("Cannot read {}. Disabling Optane until the configuration is corrected.", path, error);
            return new OptaneConfig(path, false);
        }
    }

    private static boolean readBoolean(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new JsonParseException("Expected a boolean '" + key + "' setting");
        }
        return value.getAsBoolean();
    }

    public boolean useShadowChunks() {
        return enabled && selected(FrameMetrics.SHADOW, shadowChunks);
    }

    // Only effective flags change during a comparison. Never persist trial values.
    private static boolean selected(int feature, boolean configured) {
        var row = FrameMetrics.current;
        return row == null || row.mode == FrameMetrics.LIVE ? configured : row.mode == feature;
    }

    public boolean terrainBatching() {
        return terrainBatching;
    }

    public boolean useTerrainBatching() {
        return enabled && selected(FrameMetrics.BATCHING, terrainBatching && !terrainOcclusion);
    }

    void setTerrainBatching(boolean value) {
        terrainBatching = value;
    }

    public boolean terrainOcclusion() {
        return terrainOcclusion;
    }

    public boolean useTerrainOcclusion() {
        return enabled && selected(FrameMetrics.OCCLUSION, terrainOcclusion);
    }

    void setTerrainOcclusion(boolean value) {
        terrainOcclusion = value;
    }

    public boolean shadowChunks() {
        return shadowChunks;
    }

    void setShadowChunks(boolean value) {
        shadowChunks = value;
    }

    public boolean isEnabled() {
        return enabled;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    void save() {
        try {
            Path directory = Files.createDirectories(path.toAbsolutePath().getParent());
            Path temp = Files.createTempFile(directory, "optane-", ".tmp");
            try {
                JsonObject json = new JsonObject();
                json.addProperty("enabled", enabled);
                json.addProperty("shadowChunks", shadowChunks);
                json.addProperty("terrainOcclusion", terrainOcclusion);
                json.addProperty("terrainBatching", terrainBatching);
                Files.writeString(temp, json + "\n");
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException error) {
            LOGGER.error("Cannot save {}. Changes only apply to this session.", path, error);
        }
    }
}
