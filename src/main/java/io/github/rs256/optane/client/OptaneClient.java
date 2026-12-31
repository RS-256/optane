package io.github.rs256.optane.client;

import io.github.rs256.optane.client.config.OptaneConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class OptaneClient implements ClientModInitializer {
    private static OptaneConfig config;

    @Override
    public void onInitializeClient() {
        config = OptaneConfig.load(FabricLoader.getInstance().getConfigDir().resolve("optane.json"));
    }

    public static OptaneConfig config() {
        return config;
    }

    public static boolean isEnabled() {
        return config != null && config.isEnabled();
    }
}
