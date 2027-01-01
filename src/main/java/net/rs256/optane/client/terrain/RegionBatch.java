package net.rs256.optane.client.terrain;

//? if >=26 {
import net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch;
import net.rs256.optane.client.terrain.mixin.BatchAccess;
import net.rs256.optane.client.profile.FrameMetrics;
import org.lwjgl.system.Pointer;

import java.nio.ByteBuffer;

import static net.rs256.optane.client.terrain.BatchSource.LIMIT;
import static org.lwjgl.system.MemoryUtil.*;

public final class RegionBatch implements AutoCloseable {
    private final BatchProgram program = new BatchProgram();
    private final long offsets = nmemAllocChecked(LIMIT * 36L);
    private final long counts = offsets + LIMIT * 8L;
    private final long bases = counts + LIMIT * 4L;
    private final long constants = bases + LIMIT * 4L;
    private final long ids = constants + LIMIT * 16L;

    private Object bound;
    private int draws, regions;
    private boolean sawDraw, queued, checked, usable;

    public void start() {
        bound = null;
        checked = sawDraw = queued = usable = false;
        regions = draws = 0;
    }

    // If another mod removed the draw hook, never divert the constant upload.
    public boolean consumed() {
        sawDraw = true;
        boolean skip = queued;
        queued = false;
        return skip;
    }

    public boolean enqueue(Object geometry, MultiDrawBatch batch, ByteBuffer data) {
        boolean valid = data.remaining() == 20 && geometry != null && batch instanceof BatchAccess
                && batch.size > 0 && batch.size <= LIMIT;
        // The first normal draw binds the pipeline, vertex array, shared index
        // buffer and textures. Only consecutive draws with those bindings qualify.
        if (!sawDraw || !valid || bound != geometry) {
            flush();
            bound = valid ? geometry : null;
            return false;
        }
        if (!checked) {
            usable = program.ready();
            checked = true;
        }
        if (!usable) return false;
        int n = batch.size;
        if (draws + n > LIMIT) flush();
        // Copy the constants before the stack buffer expires. The data goes
        // directly into the combined upload instead of RenderPearl's transient UBO.
        long ptr = memAddress(data);
        long first = memGetLong(ptr);
        long second = memGetLong(ptr + 8);
        int id = memGetInt(ptr + 16);
        BatchAccess command = (BatchAccess) batch;
        memCopy(command.optane$offsets(), offsets + (long) draws * Pointer.POINTER_SIZE, (long) n * Pointer.POINTER_SIZE);
        memCopy(command.optane$counts(), counts + draws * 4L, n * 4L);
        memCopy(command.optane$bases(), bases + draws * 4L, n * 4L);
        for (int i = draws; i < draws + n; i++) {
            memPutLong(constants + 16L * i, first);
            memPutLong(constants + 16L * i + 8, second);
            memPutInt(ids + 4L * i, id);
        }
        draws += n;
        regions++;
        queued = true;
        return true;
    }

    public void flush() {
        if (draws == 0) return;
        if (FrameMetrics.current != null) FrameMetrics.current.merged += regions - 1;
        program.draw(draws, offsets, counts, bases, constants, ids);
        regions = draws = 0;
    }

    @Override public void close() {
        program.close();
        nmemFree(offsets);
    }
}
//?}
