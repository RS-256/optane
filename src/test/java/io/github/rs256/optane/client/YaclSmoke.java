package io.github.rs256.optane.client;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.gui.YACLScreen;
import io.github.rs256.optane.client.config.OptaneConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class YaclSmoke {
    @SuppressWarnings("unchecked")
    static void verify(Minecraft client, Screen screen) {
        YACLScreen settings = (YACLScreen) screen;
        client.setScreenAndShow(settings);
        Option<Boolean> toggle = (Option<Boolean>) settings.config.categories().getFirst()
                .groups().getFirst().options().getFirst();
        boolean initial = OptaneClient.isEnabled();
        toggle.requestSet(!initial);
        if (OptaneClient.isEnabled() != initial) throw new AssertionError("Applied before saving");
        settings.finishOrSave();
        var file = FabricLoader.getInstance().getConfigDir().resolve("optane.json");
        if (OptaneClient.isEnabled() == initial || OptaneConfig.load(file).isEnabled() == initial) {
            throw new AssertionError("Failed to apply or persist the toggle");
        }
    }
}
