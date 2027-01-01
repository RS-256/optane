package net.rs256.optane.client.profile;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfileTest {
    @Test void orderIsBalancedAndWarmupExcluded() {
        int[][] counts = new int[4][2];
        for (int i = 0; i < FrameMetrics.LENGTH; i++) {
            var f = new FrameMetrics(i, true);
            if (f.warmup) continue;
            assertEquals(f.phase == (f.round & 1) ? 0 : f.pair, f.mode);
            counts[f.pair][f.phase]++;
        }
        for (int[] pair : counts) assertArrayEquals(new int[] {128, 128}, pair);
        assertEquals(FrameMetrics.LIVE, new FrameMetrics(0, false).mode);
    }

    @Test void missingQueriesAreExcludedAndCsvColumnsAlign() {
        var f = new FrameMetrics(0, false);
        f.frameNs = 1000000;
        assertEquals(FrameMetrics.HEADER.split(",").length, f.csv().split(",").length);
        assertTrue(ProfileReport.summary(java.util.List.of(f)).contains("solidGPU=n/a"));
        f.solidGpu = 2000000;
        assertTrue(ProfileReport.summary(java.util.List.of(f)).contains("solidGPU=2.00000"));
        assertEquals(-1, GpuClock.elapsed(42, 41));
        assertEquals(31, GpuClock.elapsed(11, 42));
    }
}
