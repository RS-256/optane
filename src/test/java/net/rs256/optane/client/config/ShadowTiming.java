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
        int repeats = 32;
        int blocks = 32;
        long start = System.nanoTime();
        do {
            config.setShadowChunks(false);
            batch(client, samples, repeats);
            config.setShadowChunks(true);
            batch(client, samples, repeats);
        } while (System.nanoTime() - start < 2_000_000_000L);

        for (int pair = 0; pair < 15; pair++) {
            boolean control = pair % 3 == 0;
            boolean firstOn = pair % 3 == 2;
            boolean secondOn = !control && !firstOn;
            // Interleave short batches to distribute transient host load over both settings.
            Times first = new Times(0, 0, 0, 0);
            Times second = first;
            for (int block = 0; block < blocks; block++) {
                Times a = sample(client, samples, config, firstOn, repeats);
                Times b = sample(client, samples, config, secondOn, repeats);
                if (a.pieces != b.pieces) throw new AssertionError("Unstable shadow output");
                first = first.plus(a);
                second = second.plus(b);
            }
            System.out.printf("OPTANE_PAIR,%s,%d,%s,%d,%d,%d,%d,%d,%d,%d%n", scene, pair,
                    control ? "AA" : firstOn ? "BA" : "AB", samples.length * repeats * blocks,
                    first.wall, first.cpu, first.bytes, second.wall, second.cpu, second.bytes);
        }
    }

    private record Times(long wall, long cpu, long bytes, int pieces) {
        Times plus(Times next) {
            return new Times(wall + next.wall, cpu + next.cpu, bytes + next.bytes, pieces + next.pieces);
        }
    }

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
