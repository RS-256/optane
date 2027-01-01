package net.rs256.optane.client;

import com.terraformersmc.modmenu.api.ModMenuApi;
import net.rs256.optane.client.config.OptaneModMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;

public final class ClientSmoke implements ClientModInitializer {
    private boolean started;

    @Override
    public void onInitializeClient() {
        if (Boolean.getBoolean("optane.terrain")) {
            net.rs256.optane.client.terrain.TerrainTrial.start();
            return;
        }
        if (Boolean.getBoolean("optane.benchmark")) {
            net.rs256.optane.client.config.ShadowBenchmark.start();
            return;
        }
        boolean expected = Boolean.parseBoolean(System.getProperty("optane.test.yacl"));
        FabricLoader loader = FabricLoader.getInstance();
        if (loader.isModLoaded("yet_another_config_lib_v3") != expected) {
            throw new AssertionError("Unexpected YACL installation");
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (started || !client.isGameLoadFinished()) return;
            started = true;
            ModMenuApi api = loader.getEntrypoints("modmenu", ModMenuApi.class).stream()
                    .filter(OptaneModMenu.class::isInstance).findFirst().orElseThrow();
            var factory = api.getModConfigScreenFactory();
            var screen = factory.create(new TitleScreen());
            if (expected) {
                YaclSmoke.verify(client, screen);
            } else if (screen != null || OptaneClient.config() == null) {
                throw new AssertionError("Expected file-only configuration");
            }
            System.out.println("Optane client smoke passed (YACL=" + expected + ")");
            client.stop();
        });
    }
}
