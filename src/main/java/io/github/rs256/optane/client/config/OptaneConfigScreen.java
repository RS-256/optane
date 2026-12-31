package io.github.rs256.optane.client.config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import io.github.rs256.optane.client.OptaneClient;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class OptaneConfigScreen {
    private OptaneConfigScreen() {}

    static Screen create(Screen parent) {
        OptaneConfig config = OptaneClient.config();
        Option<Boolean> enabled = Option.<Boolean>createBuilder()
                .name(Component.translatable("optane.config.enabled"))
                .description(OptionDescription.of(Component.translatable("optane.config.enabled.description")))
                .binding(OptaneConfig.DEFAULT_ENABLED, config::isEnabled, config::setEnabled)
                .controller(BooleanControllerBuilder::create)
                .build();

        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("optane.config.title"))
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("optane.config.general"))
                        .option(enabled)
                        .build())
                .save(config::save)
                .build()
                .generateScreen(parent);
    }
}
