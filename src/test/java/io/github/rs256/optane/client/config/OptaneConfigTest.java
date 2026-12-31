package io.github.rs256.optane.client.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class OptaneConfigTest {
    @TempDir Path directory;

    @Test
    void defaultsToEnabledAndPersistsBothStates() {
        Path path = directory.resolve("config/optane.json");
        OptaneConfig config = OptaneConfig.load(path);
        assertTrue(config.isEnabled());
        assertFalse(Files.exists(path));
        for (boolean enabled : new boolean[] { false, true }) {
            config.setEnabled(enabled);
            config.save();
            config = OptaneConfig.load(path);
            assertEquals(enabled, config.isEnabled());
        }
    }

    @Test
    void invalidConfigDisablesOptimizationsWithoutOverwritingInput() throws IOException {
        Path path = directory.resolve("optane.json");
        for (String source : new String[] { "{", "null", "{}", "{\"enabled\":\"true\"}" }) {
            Files.writeString(path, source);
            assertFalse(OptaneConfig.load(path).isEnabled());
            assertEquals(source, Files.readString(path));
        }
    }
}
