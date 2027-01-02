package net.rs256.optane.client.profile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.ToLongFunction;

final class ProfileReport {
    private ProfileReport() {}

    static String summary(List<FrameMetrics> frames) {
        var out = new StringBuilder("Mean times in ms. GPU missing samples excluded. Lower is better.\n");
        for (int pair = -1; pair < 4; pair++) {
            for (int mode = 0; mode < (pair < 0 ? 1 : 2); mode++) {
                var rows = new ArrayList<FrameMetrics>();
                for (var f : frames) {
                    if (f.warmup || f.pair != pair) continue;
                    if (pair == -1 || (pair == 0 ? f.phase : FrameMetrics.bit(f.mode != 0)) == mode) rows.add(f);
                }
                if (rows.isEmpty()) continue;
                String name = pair < 0 ? "current" : FrameMetrics.NAMES[pair] + " "
                        + (pair == 0 ? "OFF-" + (mode + 1) : mode == 0 ? "OFF" : "ON");
                long[] intervals = rows.stream().mapToLong(f -> f.frameNs).sorted().toArray();
                long p95 = intervals[(int) Math.ceil(0.95 * intervals.length) - 1];
                out.append(String.format(Locale.ROOT, "%s frames=%d FPS=%.2f p95=%.3f frame=%s shadow=%s "
                                + "fill=%s optPrep=%s submit=%s (upload=%s) solidCPU=%s solidGPU=%s worldGPU=%s%n",
                        name, rows.size(), 1e9 / Arrays.stream(intervals).average().orElseThrow(), p95/1e6,
                        mean(rows, f -> f.frameNs), mean(rows, f -> f.shadowNs), mean(rows, f -> f.fillNs),
                        mean(rows, f -> f.optNs), mean(rows, f -> f.submitNs), mean(rows, f -> f.uploadNs),
                        mean(rows, f -> f.solidNs), mean(rows, f -> f.solidGpu), mean(rows, f -> f.worldGpu)));
                out.append("  fadeBuffer=").append(mean(rows, f -> f.fadeNs))
                        .append(" passEdges=").append(mean(rows, f -> f.edgeNs))
                        .append(" probeSubmit(subset)=").append(mean(rows, f -> f.probeNs))
                        .append(" allPrepare=").append(mean(rows, f -> f.allPrepareNs)).append('\n');
                if (rows.getFirst().irisActive == 1) shaderSummary(out, rows, intervals);
            }
        }
        if (!frames.isEmpty() && frames.getFirst().pair >= 0) {
            out.append("\nPaired median differences in microseconds. ON minus OFF, negative is faster.\n")
                    .append("Control = second OFF minus first OFF (absolute difference). Complete blocks only.\n");
            for (int pair = 0; pair < 4; pair++) {
                out.append(FrameMetrics.NAMES[pair])
                        .append(" frame=").append(delta(frames, pair, f -> f.frameNs))
                        .append(" shadow=").append(delta(frames, pair, f -> f.shadowNs))
                        .append(" fill=").append(delta(frames, pair, f -> f.fillNs))
                        .append(" optPrep=").append(delta(frames, pair, f -> f.optNs))
                        .append(" submit=").append(delta(frames, pair, f -> f.submitNs))
                        .append(" upload=").append(delta(frames, pair, f -> f.uploadNs))
                        .append(" solidCPU=").append(delta(frames, pair, f -> f.solidNs))
                        .append(" solidGPU=").append(delta(frames, pair, f -> f.solidGpu))
                        .append(" worldGPU=").append(delta(frames, pair, f -> f.worldGpu)).append('\n');
            }
        }
        out.append("Sodium standard passes=").append(frames.stream().filter(f -> f.supported).count())
                .append(" / ").append(frames.size()).append(", shadow extractions=")
                .append(frames.stream().mapToLong(f -> f.shadowCalls).sum())
                .append(", generated pieces=").append(frames.stream().mapToLong(f -> f.pieces).sum())
                .append(", depth probes=").append(frames.stream().mapToLong(f -> f.probes).sum())
                .append(", merged ranges/calls saved=").append(frames.stream().mapToLong(f -> f.merged).sum())
                .append("\nMissing GPU values are -1 in the CSV. No terrain pass means no terrain data.\n");
        if (frames.stream().noneMatch(f -> f.supported))
            out.append("No supported Sodium OpenGL pass. Ignore terrain comparisons.\n");
        if (frames.stream().noneMatch(f -> f.pieces > 0))
            out.append("No vanilla entity shadow geometry. This is independent of the Iris shadow map.\n");
        return out.toString();
    }

    private static void shaderSummary(StringBuilder out, List<FrameMetrics> rows, long[] intervals) {
        int run = 0, longest = 0, slow = 0, verySlow = 0;
        for (var row : rows) {
            if (row.frameNs > 20_000_000L) {
                slow++;
                longest = Math.max(longest, ++run);
            } else run = 0;
            if (row.frameNs >= 33_333_334L) verySlow++;
        }
        out.append(String.format(Locale.ROOT, "  p99=%.3f >20ms=%.2f%% >=1/30s=%.2f%%",
                intervals[(int) Math.ceil(.99 * intervals.length) - 1] / 1e6,
                100.0 * slow / rows.size(), 100.0 * verySlow / rows.size()));
        if (rows.getFirst().mode == FrameMetrics.LIVE) out.append(" longest>20ms=").append(longest);
        out.append("\n  Iris pass means and p95 (ms, measured frames only). Shadow map includes shadow_comp. ")
                .append("Entity submission is CPU only. Features are shared. Do not sum nested intervals.\n");
        for (var pass : ShaderPass.ALL) {
            int i = pass.ordinal();
            long calls = rows.stream().mapToLong(f -> f.shader.calls[i]).sum();
            out.append("  ").append(pass.column).append(" calls=").append(calls)
                    .append(" CPU=").append(mean(rows, f -> f.shader.cpu(i)))
                    .append(" GPU=").append(mean(rows, f -> f.shader.gpu[i]))
                    .append(" CPU_p95=").append(p95(rows, f -> f.shader.cpu(i)))
                    .append(" GPU_p95=").append(p95(rows, f -> f.shader.gpu[i])).append('\n');
        }
        if (rows.stream().noneMatch(f -> f.shader.calls[ShaderPass.COMPOSITE.ordinal()] > 0))
            out.append("  Iris composite hook not observed. Check version and active pipeline.\n");
    }

    private static String delta(List<FrameMetrics> frames, int pair, ToLongFunction<FrameMetrics> metric) {
        double[] deltas = new double[FrameMetrics.ROUNDS];
        int n = 0;
        for (int round = 0; round < FrameMetrics.ROUNDS; round++) {
            long difference = 0;
            int count = 0;
            for (var row : frames) {
                if (row.round != round || row.pair != pair || row.warmup) continue;
                long value = metric.applyAsLong(row);
                if (value < 0) continue;
                count++;
                boolean second = pair == 0 ? row.phase == 1 : row.mode != FrameMetrics.OFF;
                difference += second ? value : -value;
            }
            if (count == FrameMetrics.SAMPLES * 2)
                deltas[n++] = (pair == 0 ? Math.abs(difference) : difference) / (1000.0 * FrameMetrics.SAMPLES);
        }
        if (n == 0) return "n/a";
        Arrays.sort(deltas, 0, n);
        return String.format(Locale.ROOT, "%.3f", (deltas[(n-1)/2] + deltas[n/2])/2)
                + (n == FrameMetrics.ROUNDS ? "" : "(pairs=" + n + ")");
    }

    private static String p95(List<FrameMetrics> rows, ToLongFunction<FrameMetrics> fn) {
        long[] values = rows.stream().mapToLong(fn).filter(n -> n >= 0).sorted().toArray();
        if (values.length == 0) return "n/a";
        return String.format(Locale.ROOT, "%.5f", values[(int) Math.ceil(.95 * values.length) - 1] / 1e6);
    }

    private static String mean(List<FrameMetrics> rows, ToLongFunction<FrameMetrics> fn) {
        var sample = rows.stream().mapToLong(fn).filter(n -> n >= 0).summaryStatistics();
        if (sample.getCount() == 0) return "n/a";
        return String.format(Locale.ROOT, "%.5f", sample.getAverage()/1e6)
                + (sample.getCount() == rows.size() ? "" : "(n=" + sample.getCount() + ")");
    }
}
