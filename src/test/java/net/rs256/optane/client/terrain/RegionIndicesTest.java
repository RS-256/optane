package net.rs256.optane.client.terrain;

import org.junit.jupiter.api.Test;
import java.nio.IntBuffer;
import static org.junit.jupiter.api.Assertions.*;

class RegionIndicesTest {
    @Test
    void preservesNonContiguousDrawsAndTriangleOrder() {
        IntBuffer stream = IntBuffer.allocate(18);
        RegionIndices.append(stream, 200, 12);
        RegionIndices.append(stream, 8, 6);
        assertArrayEquals(new int[] {200,201,202,202,203,200, 204,205,206,206,207,204,
                8,9,10,10,11,8}, stream.array());
    }

    @Test
    void rebasedUnsignedShortsMatchWideIndices() {
        assertTrue(RegionIndices.compact(100000, 165535));
        assertFalse(RegionIndices.compact(100000, 165536));
        var narrow = java.nio.ShortBuffer.allocate(12);
        var wide = IntBuffer.allocate(12);
        for (int offset : new int[]{65531, 0}) {
            RegionIndices.append(narrow, offset, 6);
            RegionIndices.append(wide, 100000 + offset, 6);
        }
        for (int i = 0; i < 12; ++i)
            assertEquals(wide.get(i), 100000 + Short.toUnsignedInt(narrow.get(i)));
    }

    @Test
    void ignoresUnsupportedRanges() {
        assertTrue(RegionIndices.supported(0, 6, 0));
        assertFalse(RegionIndices.supported(0, 6, 4));
        assertFalse(RegionIndices.supported(-1, 6, 0));
        assertFalse(RegionIndices.supported(0, 0, 0));
        assertFalse(RegionIndices.supported(0, 9, 0));
        assertFalse(RegionIndices.supported(Integer.MAX_VALUE - 2, 6, 0));
    }
}
