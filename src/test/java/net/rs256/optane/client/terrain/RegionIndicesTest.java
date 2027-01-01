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
    void ignoresUnsupportedRanges() {
        assertTrue(RegionIndices.supported(0, 6, 0));
        assertFalse(RegionIndices.supported(0, 6, 4));
        assertFalse(RegionIndices.supported(-1, 6, 0));
        assertFalse(RegionIndices.supported(0, 0, 0));
        assertFalse(RegionIndices.supported(0, 9, 0));
        assertFalse(RegionIndices.supported(Integer.MAX_VALUE - 2, 6, 0));
    }
}
