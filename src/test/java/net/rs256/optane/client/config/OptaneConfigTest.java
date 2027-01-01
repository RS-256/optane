package net.rs256.optane.client.config;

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
    void oldConfigsStayOptedOutAndMasterSwitchPreservesPreference() throws IOException {
        Path path = directory.resolve("optane.json");
        Files.writeString(path, "{\"enabled\":true}");
        OptaneConfig config = OptaneConfig.load(path);
        assertFalse(config.useShadowChunks());
        config.setShadowChunks(true);
        assertTrue(config.useShadowChunks());
        config.setEnabled(false);
        config.save();
        config = OptaneConfig.load(path);
        assertFalse(config.useShadowChunks());
        config.setEnabled(true);
        assertTrue(config.useShadowChunks());
        config.setShadowChunks(false);
        config.save();
        assertFalse(OptaneConfig.load(path).useShadowChunks());
    }

    @Test
    void terrainIsOptInAndRespectsMasterSwitch() throws IOException {
        Path path = directory.resolve("optane.json");
        Files.writeString(path, "{\"enabled\":true,\"shadowChunks\":true}");
        OptaneConfig config = OptaneConfig.load(path);
        assertFalse(config.useTerrainOcclusion());
        config.setTerrainOcclusion(true);
        config.setEnabled(false);
        config.save();
        config = OptaneConfig.load(path);
        assertFalse(config.useTerrainOcclusion());
        config.setEnabled(true);
        assertTrue(config.useTerrainOcclusion());
        assertTrue(config.useShadowChunks());
        Files.writeString(path, "{\"enabled\":true,\"terrainOcclusion\":1}");
        assertFalse(OptaneConfig.load(path).isEnabled());
    }

    @Test
    void batchingDefaultsOffAndPausesForOcclusion() throws IOException {
        Path path = directory.resolve("optane.json");
        Files.writeString(path, "{\"enabled\":true,\"terrainOcclusion\":false}");
        OptaneConfig config = OptaneConfig.load(path);
        assertFalse(config.terrainBatching());
        config.setTerrainBatching(true);
        config.save();
        config = OptaneConfig.load(path);
        assertTrue(config.useTerrainBatching());
        config.setTerrainOcclusion(true);
        assertFalse(config.useTerrainBatching());
        config.setEnabled(false);
        config.setTerrainOcclusion(false);
        assertFalse(config.useTerrainBatching());
        config.setEnabled(true);
        assertTrue(config.useTerrainBatching());
        Files.writeString(path, "{\"enabled\":true,\"terrainBatching\":1}");
        assertFalse(OptaneConfig.load(path).isEnabled());
    }

    @Test
    void invalidConfigDisablesOptimizationsWithoutOverwritingInput() throws IOException {
        Path path = directory.resolve("optane.json");
        for (String source : new String[] { "{", "null", "{}", "{\"enabled\":\"true\"}",
                "{\"enabled\":true,\"shadowChunks\":1}" }) {
            Files.writeString(path, source);
            assertFalse(OptaneConfig.load(path).isEnabled());
            assertEquals(source, Files.readString(path));
        }
    }
}
