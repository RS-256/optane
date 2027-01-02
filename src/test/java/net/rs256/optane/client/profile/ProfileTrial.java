package net.rs256.optane.client.profile;

import net.minecraft.client.Minecraft;
import net.rs256.optane.client.config.ProfileFixtures;
import net.rs256.optane.client.OptaneClient;
import java.io.IOException;
import java.nio.file.Files;

public final class ProfileTrial {
    public static final boolean ENABLED = Boolean.getBoolean("optane.profileTrial");
    private static final boolean IRIS = Boolean.getBoolean("optane.irisTrial");
    private static int first = -1, direction = -1;
    private static boolean started, stopped;
    private static boolean done;

    private ProfileTrial() {}

    public static void tick(Minecraft client, int passes) {
        if (done) return;
        if (started) {
            if (DebugProfiler.active()) {
                var row = FrameMetrics.current;
                if (row != null && direction != row.round) turn(client, row.round);
                return;
            }
            try {
                if (DebugProfiler.lastCsv() == null ||
                        Files.readAllLines(DebugProfiler.lastCsv()).size() != FrameMetrics.LENGTH + 1)
                    throw new AssertionError("Incomplete profile");
            } catch (IOException e) {
                throw new AssertionError(e);
            }
            if (FrameMetrics.current != null || OptaneClient.config().useShadowChunks()
                    || OptaneClient.config().useTerrainOcclusion() || OptaneClient.config().useTerrainBatching())
                throw new AssertionError("A temporary feature override leaked");
            System.out.println("Optane profiler passed");
            client.stop();
            return;
        }
        if (first < 0) {
            if (!client.player.getAbilities().instabuild) throw new AssertionError("Expected a creative test world");
            first = passes;
            client.options.entityShadows().set(true);
            DebugProfiler.toggle(client, false);
        }
        if (IRIS) {
            if (passes - first < 48) return;
            if (!stopped) {
                DebugProfiler.toggle(client, false);
                stopped = true;
            } else if (!DebugProfiler.active()) {
                if (DebugProfiler.lastCsv() == null) throw new AssertionError("Missing shader profile");
                System.out.println("Optane shader profile saved");
                done = true;
                client.stop();
            }
            return;
        }
        int view = (passes - first) / 16;
        if (view < 8) {
            if (view != direction) turn(client, view);
            return;
        }
        if (direction != 0) turn(client, 0);
        if (!stopped) {
            DebugProfiler.toggle(client, false);
            stopped = true;
        }
        if (view == 8 || DebugProfiler.active()) return;
        if (DebugProfiler.lastCsv() == null || !DebugProfiler.lastCsv().toString().endsWith("-record.csv"))
            throw new AssertionError("Missing live profile");
        ProfileFixtures.measure(client);
        started = true;
        DebugProfiler.toggle(client, true);
    }

    private static void turn(Minecraft client, int view) {
        direction = view;
        client.player.setYRot(45 * view);
        client.player.setXRot(8);
    }
}
