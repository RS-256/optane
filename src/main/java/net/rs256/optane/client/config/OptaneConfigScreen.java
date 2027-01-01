package net.rs256.optane.client.config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import net.rs256.optane.client.OptaneClient;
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

        Option<Boolean> shadowChunks = Option.<Boolean>createBuilder()
                .name(Component.translatable("optane.config.shadow_chunks"))
                .description(OptionDescription.of(Component.translatable("optane.config.shadow_chunks.description")))
                .binding(OptaneConfig.DEFAULT_SHADOW_CHUNKS, config::shadowChunks, config::setShadowChunks)
                .controller(BooleanControllerBuilder::create)
                .build();

        Option<Boolean> occlusion = Option.<Boolean>createBuilder()
                .name(Component.translatable("optane.config.terrain"))
                .description(OptionDescription.of(Component.translatable("optane.config.terrain.description")))
                .binding(false, config::terrainOcclusion, config::setTerrainOcclusion)
                .controller(BooleanControllerBuilder::create)
                .build();

        Option<Boolean> batching = Option.<Boolean>createBuilder()
                .name(Component.translatable("optane.config.batching"))
                .description(OptionDescription.of(Component.translatable("optane.config.batching.description")))
                .binding(false, config::terrainBatching, config::setTerrainBatching)
                .controller(BooleanControllerBuilder::create)
                .build();

        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("optane.config.title"))
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("optane.config.general"))
                        .option(enabled)
                        .option(shadowChunks)
                        .option(occlusion)
                        .option(batching)
                        .build())
                .save(config::save)
                .build()
                .generateScreen(parent);
    }
}
