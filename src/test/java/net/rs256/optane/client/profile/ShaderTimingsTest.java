package net.rs256.optane.client.profile;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.LongStream;

import static net.rs256.optane.client.profile.ShaderPass.*;
import static org.junit.jupiter.api.Assertions.*;

class ShaderTimingsTest {
    private static long[] markers() {
        return LongStream.range(0, ShaderTimings.MARKERS).map(i -> 10 * i).toArray();
    }

    private static void invoke(ShaderTimings s, ShaderPass pass) {
        s.start(pass);
        s.end(pass);
    }

    @Test void separatesShadowAndMainTerrainAndAllowsNestedComposite() {
        var s = new ShaderTimings();
        s.start(SHADOW_MAP);
        invoke(s, SOLID);
        invoke(s, SHADOW_COMP);
        s.end(SHADOW_MAP);
        invoke(s, SOLID);
        invoke(s, ENTITY_SUBMIT);
        long[] times = markers();
        times[5] = 75; // [40..75] includes [60..70]
        s.resolve(-1L, times);
        assertEquals(35, s.gpu[SHADOW_MAP.ordinal()]);
        assertEquals(10, s.gpu[SHADOW_COMP.ordinal()]);
        assertEquals(1, s.calls[SOLID.ordinal()]);
        assertEquals(10, s.gpu[SOLID.ordinal()]);
        assertEquals(-1, s.gpu[ENTITY_SUBMIT.ordinal()]);
        assertEquals(-1, s.cpu(FINAL.ordinal()));
    }

    @Test void includesHighBitsAndDropsIncompleteSumsWhenMarkerCapacityIsExceeded() {
        var s = new ShaderTimings();
        for (int i = 0; i < 29; i++) invoke(s, FEATURES);
        invoke(s, FINAL);
        s.resolve(-1L, markers());
        assertEquals(290, s.gpu[FEATURES.ordinal()]);
        assertEquals(10, s.gpu[FINAL.ordinal()]);
        s.resolve(Long.MAX_VALUE, markers());
        assertEquals(-1, s.gpu[FINAL.ordinal()]);
        invoke(s, FEATURES);
        s.resolve(-1L, markers());
        assertEquals(-1, s.gpu[FEATURES.ordinal()]);
        assertEquals(30, s.calls[FEATURES.ordinal()]);
        assertTrue(s.cpu(FEATURES.ordinal()) >= 0);
    }

    @Test void unmatchedEndpointsAndMissingInvocationsNeverBecomeZeroCostSamples() {
        var s = new ShaderTimings();
        s.start(PREPARE);
        invoke(s, FEATURES);
        invoke(s, FEATURES);
        s.resolve(~(1L << 9), markers());
        assertEquals(-1, s.cpu(PREPARE.ordinal()));
        assertEquals(-1, s.gpu[PREPARE.ordinal()]);
        assertEquals(-1, s.gpu[FEATURES.ordinal()]);
        assertEquals(-1, s.gpu[SHADOW_MAP.ordinal()]);
    }

    @Test void recordsOnlyMeasuredSamplesAndReportsPacingInLiveMode() {
        var rows = List.of(new FrameMetrics(0, false), new FrameMetrics(1, false),
                new FrameMetrics(2, false), new FrameMetrics(3, false));
        for (var row : rows) {
            row.shader = new ShaderTimings();
            row.irisActive = 1;
            row.frameNs = 20_000_000;
        }
        rows.get(1).frameNs = 33_333_333;
        rows.get(2).frameNs = 33_333_334;
        var first = rows.getFirst();
        invoke(first.shader, COMPOSITE);
        first.shader.resolve(-1L, markers());
        var headers = List.of(FrameMetrics.HEADER.split(","));
        var data = first.csv().split(",");
        assertEquals(headers.size(), data.length);
        assertEquals("1", data[headers.indexOf("iris_active")]);
        assertEquals("10", data[headers.indexOf("iris_composite_gpu_ns")]);
        assertEquals("-1", data[headers.indexOf("iris_begin_cpu_ns")]);
        var summary = ProfileReport.summary(rows);
        assertTrue(summary.contains("p99=33.333 >20ms=50.00% >=1/30s=25.00% longest>20ms=2"));
        assertTrue(summary.contains("GPU=0.00001(n=1)"));
        assertTrue(summary.contains("GPU_p95=0.00001"));
        assertTrue(summary.contains("CPU_p95=n/a GPU_p95=n/a"));
        assertFalse(summary.contains("composite hook not observed"));
    }
}
