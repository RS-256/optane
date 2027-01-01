package net.rs256.optane.client.config;

import net.rs256.optane.client.OptaneClient;

public final class TerrainSettings {
    private TerrainSettings() {}

    public static void apply(boolean enabled) {
        OptaneConfig config = OptaneClient.config();
        config.setEnabled(true);
        config.setShadowChunks(false);
        boolean batch = net.rs256.optane.client.terrain.BatchTrial.ENABLED;
        config.setTerrainOcclusion(enabled && !batch);
        config.setTerrainBatching(enabled && batch);
    }
}
