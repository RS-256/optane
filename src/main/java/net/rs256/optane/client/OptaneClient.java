package net.rs256.optane.client;

import net.rs256.optane.client.config.OptaneConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class OptaneClient implements ClientModInitializer {
    private static OptaneConfig config;

    @Override
    public void onInitializeClient() {
        config = OptaneConfig.load(FabricLoader.getInstance().getConfigDir().resolve("optane.json"));
        net.rs256.optane.client.profile.DebugProfiler.register();
    }

    public static OptaneConfig config() {
        return config;
    }

    public static boolean isEnabled() {
        return config != null && config.isEnabled();
    }
}
