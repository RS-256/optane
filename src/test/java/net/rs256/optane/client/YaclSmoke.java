package net.rs256.optane.client;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.gui.YACLScreen;
import net.rs256.optane.client.config.OptaneConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class YaclSmoke {
    @SuppressWarnings("unchecked")
    static void verify(Minecraft client, Screen screen) {
        YACLScreen settings = (YACLScreen) screen;
        client.setScreenAndShow(settings);
        var options = settings.config.categories().getFirst().groups().getFirst().options();
        Option<Boolean> toggle = (Option<Boolean>) options.getFirst();
        Option<Boolean> shadows = (Option<Boolean>) options.get(1);
        Option<Boolean> terrain = (Option<Boolean>) options.get(2);
        Option<Boolean> batching = (Option<Boolean>) options.get(3);
        boolean initialBatching = batching.pendingValue();
        boolean initialTerrain = terrain.pendingValue();
        boolean initialShadows = shadows.pendingValue();
        boolean initial = OptaneClient.isEnabled();
        toggle.requestSet(!initial);
        shadows.requestSet(!initialShadows);
        terrain.requestSet(!initialTerrain);
        batching.requestSet(!initialBatching);
        if (OptaneClient.isEnabled() != initial || OptaneClient.config().shadowChunks() != initialShadows) {
            throw new AssertionError("Applied before saving");
        }
        settings.finishOrSave();
        var file = FabricLoader.getInstance().getConfigDir().resolve("optane.json");
        OptaneConfig stored = OptaneConfig.load(file);
        if (OptaneClient.isEnabled() == initial || stored.isEnabled() == initial
                || stored.terrainOcclusion() == initialTerrain || OptaneClient.config().terrainOcclusion() == initialTerrain
                || stored.terrainBatching() == initialBatching || OptaneClient.config().terrainBatching() == initialBatching
                || OptaneClient.config().shadowChunks() == initialShadows || stored.shadowChunks() == initialShadows
                || stored.useShadowChunks() != (!initial && !initialShadows)) {
            throw new AssertionError("Failed to apply or persist the toggle");
        }
    }
}
