package net.rs256.optane.client.terrain;

//? if >=26 {
import net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch;
import net.rs256.optane.client.terrain.mixin.BatchAccess;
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
    private long first, second;
    private int id;
    private boolean captured, checked, usable;

    public void start() {
        bound = null;
        checked = captured = usable = false;
        regions = draws = 0;
    }

    // The stack buffer expires before Sodium calls draw. Copy exactly the bytes
    // Sodium sends, including the fade time sampled for this particular region.
    public void capture(ByteBuffer data) {
        captured = data.remaining() == 20;
        if (captured) {
            long ptr = memAddress(data);
            first = memGetLong(ptr);
            second = memGetLong(ptr + 8);
            id = memGetInt(ptr + 16);
        }
    }

    public boolean enqueue(Object geometry, MultiDrawBatch batch) {
        boolean valid = captured && geometry != null && batch instanceof BatchAccess
                && batch.size > 0 && batch.size <= LIMIT;
        captured = false;
        // The first normal draw binds the pipeline, vertex array, shared index
        // buffer and textures. Only consecutive draws with those bindings qualify.
        if (!valid || bound != geometry) {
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
        return true;
    }

    public void flush() {
        if (draws == 0) return;
        program.draw(draws, offsets, counts, bases, constants, ids);
        regions = draws = 0;
    }

    @Override public void close() {
        program.close();
        nmemFree(offsets);
    }
}
//?}
