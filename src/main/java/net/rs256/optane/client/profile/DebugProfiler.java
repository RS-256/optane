package net.rs256.optane.client.profile;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.rs256.optane.client.OptaneClient;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

public final class DebugProfiler {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("Optane");
    private static final int LIMIT = 3600;
    private static DebugProfiler session;
    private static Path lastCsv;
    private final ArrayList<FrameMetrics> rows = new ArrayList<>(LIMIT);
    private final boolean compare;
    private final Object level;
    private final IrisState iris = IrisState.capture();
    private final GpuClock clock = new GpuClock(iris.active() == 1);
    private final String environment;
    private long start;
    private int drain;
    private boolean stopping;

    private DebugProfiler(Minecraft mc, boolean compare) {
        this.compare = compare;
        level = mc.level;
        environment = "MC " + version("minecraft") + " / Sodium " + version("sodium") + " / Iris " + version("iris")
                + "\n" + clock.renderer + "\n" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                + " distance=" + mc.options.renderDistance().get() + " vsync=" + mc.options.enableVsync().get()
                + " fpsLimit=" + mc.options.framerateLimit().get() + " compare=" + compare + "\n"
                + "Iris active=" + iris.active() + " pack=" + iris.name() + "\n";
    }

    private static String version(String id) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("absent");
    }

    public static void register() {
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("optane", "profile"));
        var record = register("record", category);
        var compare = register("compare", category);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (record.consumeClick()) toggle(mc, false);
            while (compare.consumeClick()) toggle(mc, true);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            if (session != null) session.finish(mc);
        });
    }

    private static KeyMapping register(String action, KeyMapping.Category category) {
        KeyMapping key = new KeyMapping("key.optane." + action,
                com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), category);
        //? if >=26 {
        return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(key);
        //?} else {
        /*return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(key);
        *///?}
    }

    public static boolean active() { return session != null; }
    public static Path lastCsv() { return lastCsv; }

    public static void toggle(Minecraft mc, boolean compare) {
        if (session != null) {
            session.stopping = true;
            return;
        }
        if (mc.level == null || mc.player == null) return;
        if (compare && !OptaneClient.isEnabled()) {
            note(mc, "disabled");
            return;
        }
        lastCsv = null;
        session = new DebugProfiler(mc, compare);
        note(mc, compare ? "compare" : "record");
    }

    private static void note(Minecraft mc, String key, Object... args) {
        if (mc.player == null) return;
        Component msg = Component.translatable("optane.profile." + key, args);
        //? if >=26 {
        mc.player.sendSystemMessage(msg);
        //?} else {
        /*mc.player.displayClientMessage(msg, false);
        *///?}
    }

    public static void frame(Minecraft mc) {
        if (session != null) session.advance(mc);
    }

    private void advance(Minecraft mc) {
        long now = System.nanoTime();
        if (FrameMetrics.current != null) FrameMetrics.current.frameNs = now - start;
        FrameMetrics.current = null;
        if (!stopping && iris.changed()) {
            // Exclude the frame that crossed a pack switch or reload.
            if (!rows.isEmpty()) rows.removeLast();
            stopping = true;
        }
        if (mc.level != level || mc.player == null || (compare && (!OptaneClient.isEnabled() || screenOpen(mc))))
            stopping = true;
        if (stopping || rows.size() >= (compare ? FrameMetrics.LENGTH : LIMIT)) {
            clock.advance(null);
            if (clock.drained() || ++drain >= 20) finish(mc);
            return;
        }
        start = now;
        var row = new FrameMetrics(rows.size(), compare);
        row.irisActive = iris.active();
        if (row.irisActive == 1) row.shader = new ShaderTimings();
        rows.add(row);
        FrameMetrics.current = row;
        var config = OptaneClient.config();
        row.shadowEnabled = config.useShadowChunks();
        row.occlusionEnabled = config.useTerrainOcclusion();
        row.batchingEnabled = config.useTerrainBatching();
        row.entityShadows = mc.options.entityShadows().get();
        clock.advance(row);
    }

    public static void stamp(int index) {
        if (FrameMetrics.current != null) session.clock.stamp(index);
    }

    private static boolean screenOpen(Minecraft mc) {
        //? if >=26 {
        return mc.gui.screen() != null;
        //?} else {
        /*return mc.screen != null;
        *///?}
    }

    private void finish(Minecraft mc) {
        session = null;
        FrameMetrics.current = null;
        clock.close();
        if (!rows.isEmpty() && rows.getLast().frameNs == 0) rows.removeLast();
        if (rows.isEmpty()) {
            note(mc, "empty");
            return;
        }
        try {
            Path directory = Files.createDirectories(FabricLoader.getInstance().getGameDir().resolve("debug/optane"));
            String base = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"))
                    + (compare ? "-compare" : "-record");
            var csv = directory.resolve(base + ".csv");
            StringBuilder data = new StringBuilder(FrameMetrics.HEADER).append('\n');
            for (var row : rows) data.append(row.csv()).append('\n');
            Files.writeString(csv, data, StandardOpenOption.CREATE_NEW);
            String summary = environment + ProfileReport.summary(rows);
            Files.writeString(directory.resolve(base + ".txt"), summary, StandardOpenOption.CREATE_NEW);
            lastCsv = csv;
            LOG.info("Optane profile {}\n{}", csv, summary);
            note(mc, "saved", rows.size(), "debug/optane/" + base);
        } catch (IOException | RuntimeException error) {
            LOG.error("Failed to save profile", error);
            note(mc, "failed");
        }
    }
}
