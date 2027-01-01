package net.rs256.optane.client.terrain;

//? if <26 {
/*import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.rs256.optane.client.profile.FrameMetrics;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;

import static org.lwjgl.opengl.GL33C.*;

public final class IndexedBatch implements AutoCloseable {
    private static final int MAX_INDICES = 1 << 20;
    private static final int BUDGET = 32 * MAX_INDICES;
    private final IdentityHashMap<MultiDrawBatch, Entry> cache = new IdentityHashMap<>();
    private int frame, used;
    private ByteBuffer scratch;

    private static final class Entry {
        final int buffer, count, base, bytes;
        final int[] ranges;
        int lastUse;

        Entry(int buffer, int count, int[] ranges, int base, int bytes) {
            this.base = base;
            this.bytes = bytes;
            this.buffer = buffer;
            this.count = count;
            this.ranges = ranges;
        }

        boolean matches(MultiDrawBatch batch) {
            if (ranges.length != 2 * batch.size) return false;
            for (int i = 0; i < batch.size; i++) {
                if (offset(batch, i) != 0 || ranges[2*i] != base(batch, i)
                        || ranges[2*i+1] != countOf(batch, i)) return false;
            }
            return true;
        }
    }

    public void start() {
        frame++;
        var it = cache.values().iterator();
        while (it.hasNext()) {
            Entry entry = it.next();
            if (frame - entry.lastUse > 2) {
                release(entry);
                it.remove();
            }
        }
    }

    public boolean draw(CommandList commands, GlTessellation mesh, MultiDrawBatch batch) {
        if (batch.size < 4) return false;
        Entry entry = cache.get(batch);
        if (entry != null && !entry.matches(batch)) {
            release(cache.remove(batch));
            entry = null;
        }
        if (entry == null) {
            entry = build(batch);
            if (entry == null) return false;
            cache.put(batch, entry);
        }
        entry.lastUse = frame;
        long t = FrameMetrics.begin();
        try (var draw = commands.beginTessellating(mesh)) {
            int saved = glGetInteger(GL_ELEMENT_ARRAY_BUFFER_BINDING);
            try {
                glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, entry.buffer);
                submit(batch, entry);
            } finally {
                glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, saved);
            }
        }
        var row = FrameMetrics.current;
        if (row != null) {
            row.submitted(t, 1);
            row.merged += batch.size - 1;
        }
        return true;
    }

    private void submit(MultiDrawBatch batch, Entry entry) {
        if (entry.base >= 0)
            glDrawElementsBaseVertex(GL_TRIANGLES, entry.count, GL_UNSIGNED_SHORT, 0L, entry.base);
        else
            glDrawElements(GL_TRIANGLES, entry.count, GL_UNSIGNED_INT, 0L);
    }

    private Entry build(MultiDrawBatch batch) {
        int total = 0;
        int min = Integer.MAX_VALUE, end = 0;
        for (int i = 0; i < batch.size; i++) {
            int count = countOf(batch, i);
            if (!RegionIndices.supported(base(batch, i), count, offset(batch, i))
                    || count > MAX_INDICES - total) return null;
            total += count;
            int first = base(batch, i);
            min = Math.min(min, first);
            end = Math.max(end, first + count / 6 * 4);
        }
        boolean compact = RegionIndices.compact(min, end);
        int bytes = total * (compact ? 2 : 4);
        if (bytes > BUDGET - used) return null;
        if (scratch == null || scratch.capacity() < bytes) {
            if (scratch != null) MemoryUtil.memFree(scratch);
            scratch = MemoryUtil.memAlloc(Integer.highestOneBit(bytes - 1) << 1);
        }
        scratch.clear().limit(bytes);
        var shorts = compact ? scratch.asShortBuffer() : null;
        var ints = compact ? null : scratch.asIntBuffer();
        int[] ranges = new int[batch.size * 2];
        for (int i = 0; i < batch.size; i++) {
            int base = ranges[2*i] = base(batch, i);
            int count = ranges[2*i+1] = countOf(batch, i);
            if (compact) RegionIndices.append(shorts, base - min, count);
            else RegionIndices.append(ints, base, count);
        }
        long t = FrameMetrics.begin();
        int buffer = glGenBuffers();
        int saved = glGetInteger(GL_COPY_WRITE_BUFFER);
        try {
            glBindBuffer(GL_COPY_WRITE_BUFFER, buffer);
            glBufferData(GL_COPY_WRITE_BUFFER, scratch, GL_STATIC_DRAW);
            if (glGetBufferParameteri(GL_COPY_WRITE_BUFFER, GL_BUFFER_SIZE) != bytes) {
                glDeleteBuffers(buffer);
                return null;
            }
        } finally {
            glBindBuffer(GL_COPY_WRITE_BUFFER, saved);
            if (FrameMetrics.current != null) FrameMetrics.current.uploaded(t, bytes);
        }
        used += bytes;
        return new Entry(buffer, total, ranges, compact ? min : -1, bytes);
    }

    private static long offset(MultiDrawBatch b, int i) {
        return MemoryUtil.memGetAddress(b.pElementPointer + (long) i * Pointer.POINTER_SIZE);
    }

    private static int base(MultiDrawBatch b, int i) {
        return MemoryUtil.memGetInt(b.pBaseVertex + i * 4L);
    }

    private static int countOf(MultiDrawBatch b, int i) {
        return MemoryUtil.memGetInt(b.pElementCount + i * 4L);
    }

    private void release(Entry entry) {
        glDeleteBuffers(entry.buffer);
        used -= entry.bytes;
    }

    @Override public void close() {
        cache.values().forEach(this::release);
        cache.clear();
        if (scratch != null) MemoryUtil.memFree(scratch);
        scratch = null;
    }
}
*///?}
