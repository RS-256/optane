package net.rs256.optane.client.profile;

import org.lwjgl.opengl.GL;
import org.slf4j.LoggerFactory;

import static org.lwjgl.opengl.GL33C.*;

// Four non-nesting timestamp markers. Never open a GL_TIME_ELAPSED query
// (the client/another profiler can already have one in flight).
final class GpuClock implements AutoCloseable {
    private static final int SIZE = 32;
    private final Slot[] slots = new Slot[SIZE];
    private int cursor;
    private Slot writing;
    private final Object context;
    final String renderer;
    private int bits;

    private static final class Slot {
        final int[] ids = new int[4];
        final long[] values = new long[4];
        FrameMetrics frame;
        int mask;

        boolean read() {
            if (frame == null) return true;
            for (int i = 0; i < 4; i++) {
                if ((mask & (1 << i)) == 0) continue;
                if (glGetQueryObjecti(ids[i], GL_QUERY_RESULT_AVAILABLE) == 0) return false;
            }
            for (int i = 0; i < 4; i++) {
                if ((mask & (1 << i)) != 0) values[i] = glGetQueryObjectui64(ids[i], GL_QUERY_RESULT);
            }
            if ((mask & 3) == 3) frame.worldGpu = elapsed(values[0], values[1]);
            if ((mask & 12) == 12 && frame.passes == 1) frame.solidGpu = elapsed(values[2], values[3]);
            frame = null;
            mask = 0;
            return true;
        }
    }

    static long elapsed(long a, long b) { return b > a ? b - a : -1; }

    private static Object context() {
        try { return GL.getCapabilities(); }
        catch (IllegalStateException | LinkageError unavailable) { return null; }
    }

    GpuClock() {
        context = context();
        if (context != null && GL.getCapabilities().OpenGL33) {
            bits = glGetQueryi(GL_TIMESTAMP, GL_QUERY_COUNTER_BITS);
            renderer = glGetString(GL_RENDERER) + " / " + glGetString(GL_VERSION) + " / timestamp bits=" + bits;
            if (bits > 0) {
                for (int i = 0; i < SIZE; i++) {
                    slots[i] = new Slot();
                    glGenQueries(slots[i].ids);
                }
            }
        } else renderer = "OpenGL timer unavailable";
    }

    void advance(FrameMetrics next) {
        writing = null;
        if (bits == 0) return;
        if (context != context()) {
            bits = 0;
            LoggerFactory.getLogger("Optane").warn("Render context changed. Ending GPU measurements.");
            return;
        }
        Slot old = slots[(cursor + SIZE - 5) % SIZE];
        old.read();
        Slot free = slots[cursor];
        if (next != null && free.read()) {
            writing = free;
            free.frame = next;
        }
        cursor = (cursor + 1) % SIZE;
    }

    void stamp(int index) {
        if (writing == null || (writing.mask & (1 << index)) != 0) return;
        glQueryCounter(writing.ids[index], GL_TIMESTAMP);
        writing.mask |= 1 << index;
    }

    boolean drained() {
        if (bits == 0) return true;
        boolean ready = true;
        for (Slot slot : slots) ready &= slot.read();
        return ready;
    }

    @Override public void close() {
        if (bits > 0 && context == context()) {
            drained();
            for (Slot slot : slots) glDeleteQueries(slot.ids);
        }
        bits = 0;
    }
}
