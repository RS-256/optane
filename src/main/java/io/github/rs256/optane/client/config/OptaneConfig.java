package io.github.rs256.optane.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class OptaneConfig {
    static final boolean DEFAULT_ENABLED = true;
    private static final Logger LOGGER = LoggerFactory.getLogger("Optane");

    private final Path path;
    private volatile boolean enabled;

    private OptaneConfig(Path path, boolean enabled) {
        this.path = path;
        this.enabled = enabled;
    }

    public static OptaneConfig load(Path path) {
        try {
            JsonElement root = JsonParser.parseString(Files.readString(path));
            JsonElement value = root.isJsonObject() ? root.getAsJsonObject().get("enabled") : null;
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new JsonParseException("Expected a boolean 'enabled' setting");
            }
            return new OptaneConfig(path, value.getAsBoolean());
        } catch (NoSuchFileException missing) {
            return new OptaneConfig(path, DEFAULT_ENABLED);
        } catch (IOException | JsonParseException error) {
            LOGGER.warn("Cannot read {}. Disabling Optane until the configuration is corrected.", path, error);
            return new OptaneConfig(path, false);
        }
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
                Files.writeString(temp, "{\n  \"enabled\": " + enabled + "\n}\n");
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException error) {
            LOGGER.error("Cannot save {}. Changes only apply to this session.", path, error);
        }
    }
}
