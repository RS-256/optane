package net.rs256.optane.client.profile;

import java.util.Arrays;

// The first four markers belong to the legacy world/solid timers. Each additional
// invocation gets its own pair, even if a feature pass runs several times.
final class ShaderTimings {
    static final int MARKERS = Long.SIZE;
    private static final int FIRST = 4;
    private final int[] open = new int[ShaderPass.ALL.length];
    private final long[] started = new long[open.length];
    private final int[] owner = new int[(MARKERS - FIRST) / 2];
    private int pairs;
    final int[] calls = new int[open.length];
    final long[] cpu = new long[open.length], gpu = new long[open.length];

    ShaderTimings() {
        Arrays.fill(gpu, -1);
        Arrays.fill(cpu, -1);
    }

    void start(ShaderPass pass) {
        if (pass != ShaderPass.SHADOW_COMP && open[ShaderPass.SHADOW_MAP.ordinal()] != 0) return;
        int i = pass.ordinal();
        if (open[i] != 0) {
            open[i] = -1; // Ambiguous recursion or a lost end marker.
            return;
        }
        if (++calls[i] == 1) cpu[i] = 0;
        if (pairs < owner.length && pass != ShaderPass.ENTITY_SUBMIT) {
            owner[pairs] = i;
            open[i] = FIRST + 2 * pairs++;
            DebugProfiler.stamp(open[i]);
        } else open[i] = 1; // CPU only
        started[i] = System.nanoTime();
    }

    void end(ShaderPass pass) {
        int i = pass.ordinal();
        if (open[i] <= 0) return;
        cpu[i] += System.nanoTime() - started[i];
        if (open[i] >= FIRST) DebugProfiler.stamp(open[i] + 1);
        open[i] = 0;
    }

    long cpu(int i) { return open[i] == 0 ? cpu[i] : -1; }

    void resolve(long mask, long[] times) {
        int[] complete = new int[open.length];
        for (int pair = 0; pair < pairs; pair++) {
            int k = FIRST + 2 * pair;
            if (((mask >>> k) & 3) != 3) continue;
            long elapsed = GpuClock.elapsed(times[k], times[k + 1]);
            if (elapsed < 0) continue;
            int i = owner[pair];
            gpu[i] = complete[i]++ == 0 ? elapsed : gpu[i] + elapsed;
        }
        for (int i = 0; i < calls.length; i++)
            if (complete[i] != calls[i] || open[i] != 0) gpu[i] = -1;
    }

    static String header() {
        var out = new StringBuilder(",iris_active");
        for (var pass : ShaderPass.ALL) {
            String prefix = "," + pass.column;
            out.append(prefix).append("_calls").append(prefix).append("_cpu_ns").append(prefix).append("_gpu_ns");
        }
        return out.toString();
    }

    static String csv(FrameMetrics row) {
        var out = new StringBuilder().append(',').append(row.irisActive);
        var s = row.shader;
        for (int i = 0; i < ShaderPass.ALL.length; i++) {
            if (s == null) out.append(",0,-1,-1");
            else out.append(',').append(s.calls[i]).append(',').append(s.cpu(i)).append(',').append(s.gpu[i]);
        }
        return out.toString();
    }
}
