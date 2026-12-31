package net.rs256.optane.client.config;

import com.sun.management.ThreadMXBean;
import net.minecraft.client.Minecraft;
import net.rs256.optane.client.config.ShadowBenchmark.Sample;
import net.rs256.optane.client.config.ShadowBenchmark.Scene;

import java.lang.management.ManagementFactory;

final class ShadowTiming {
    private static final ThreadMXBean CPU = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static volatile int sink;

    private ShadowTiming() {}

    static void measure(Minecraft client, Scene scene, Sample[] samples, OptaneConfig config) {
        if (CPU == null || !CPU.isCurrentThreadCpuTimeSupported() || !CPU.isThreadAllocatedMemorySupported()) {
            throw new AssertionError("This benchmark requires HotSpot CPU and allocation counters");
        }
        if (!CPU.isThreadCpuTimeEnabled()) CPU.setThreadCpuTimeEnabled(true);
        if (!CPU.isThreadAllocatedMemoryEnabled()) CPU.setThreadAllocatedMemoryEnabled(true);

        // Exercise both branches before sampling. Keep the batch size identical within each scene.
        int repeats = 128;
        long start = System.nanoTime();
        do {
            config.setShadowChunks(false);
            batch(client, samples, repeats);
            config.setShadowChunks(true);
            batch(client, samples, repeats);
        } while (System.nanoTime() - start < 1_000_000_000L);

        for (int pair = 0; pair < 15; pair++) {
            boolean control = pair % 3 == 0;
            boolean firstOn = !control && pair % 2 == 0;
            boolean secondOn = !control && !firstOn;
            Times first = sample(client, samples, config, firstOn, repeats);
            Times second = sample(client, samples, config, secondOn, repeats);
            if (first.pieces != second.pieces) throw new AssertionError("Unstable shadow output");
            System.out.printf("OPTANE_PAIR,%s,%d,%s,%d,%d,%d,%d,%d,%d,%d%n", scene, pair,
                    control ? "AA" : firstOn ? "BA" : "AB", samples.length * repeats,
                    first.wall, first.cpu, first.bytes, second.wall, second.cpu, second.bytes);
        }
    }

    private record Times(long wall, long cpu, long bytes, int pieces) {}

    private static Times sample(Minecraft client, Sample[] samples, OptaneConfig config, boolean on, int repeats) {
        config.setShadowChunks(on);
        long allocated = CPU.getCurrentThreadAllocatedBytes();
        long cpu = CPU.getCurrentThreadCpuTime();
        long wall = System.nanoTime();
        int pieces = batch(client, samples, repeats);
        wall = System.nanoTime() - wall;
        cpu = CPU.getCurrentThreadCpuTime() - cpu;
        allocated = CPU.getCurrentThreadAllocatedBytes() - allocated;
        if (cpu <= 0 || wall <= 0 || allocated < 0) throw new AssertionError("Invalid timing counters");
        return new Times(wall, cpu, allocated, pieces);
    }

    private static int batch(Minecraft client, Sample[] samples, int repeats) {
        int pieces = 0;
        for (int r = 0; r < repeats; r++) {
            for (Sample sample : samples) {
                sample.extract(client);
                pieces += sample.state().shadowPieces.size();
            }
        }
        sink = pieces;
        return pieces;
    }
}
