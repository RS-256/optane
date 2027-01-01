package net.rs256.optane.client.terrain;

import java.nio.IntBuffer;
import java.nio.ShortBuffer;

// Sodium's shared quad buffer draws two triangles per quad. Rebase each
// independent range without changing the order of faces or provoking vertices.
final class RegionIndices {
    private RegionIndices() {}

    static boolean supported(int base, int count, long offset) {
        return offset == 0 && base >= 0 && count > 0 && count % 6 == 0
                && (long) base + count / 6 * 4 <= Integer.MAX_VALUE;
    }

    static void append(IntBuffer indices, int base, int count) {
        for (int end = base + count / 6 * 4; base < end; base += 4) {
            indices.put(base).put(base + 1).put(base + 2);
            indices.put(base + 2).put(base + 3).put(base);
        }
    }

    static boolean compact(int min, int end) {
        // Reserve 0xffff even on devices using fixed primitive restart.
        return min >= 0 && end > min && end - min <= 0xffff;
    }

    static void append(ShortBuffer indices, int base, int count) {
        for (int end = base + count / 6 * 4; base < end; base += 4) {
            indices.put((short) base).put((short) (base + 1)).put((short) (base + 2));
            indices.put((short) (base + 2)).put((short) (base + 3)).put((short) base);
        }
    }
}
