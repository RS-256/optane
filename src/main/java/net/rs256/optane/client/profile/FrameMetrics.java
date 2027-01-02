package net.rs256.optane.client.profile;

// Written on the client thread. Only the timestamp reader may update a completed row.
public final class FrameMetrics {
    public static FrameMetrics current;
    public static final int LIVE = -1, OFF = 0, SHADOW = 1, OCCLUSION = 2, BATCHING = 3;
    static final String[] NAMES = {"control", "shadow", "occlusion", "batching"};
    static final int ROUNDS = 8, WARMUP = 6, SAMPLES = 16;
    static final int BLOCK = WARMUP + SAMPLES, PAIR = BLOCK * 2, ROUND = PAIR * 4;
    static final int LENGTH = ROUNDS * ROUND;
    static final String HEADER = "frame,round,pair,phase,mode,warmup,frame_ns,shadow_ns,shadow_calls,shadow_pieces,"
            + "fill_ns,fill_calls,opt_prepare_ns,submit_ns,upload_ns,solid_cpu_ns,all_prepare_ns,"
            + "world_gpu_ns,solid_gpu_ns,passes,regions,draw_calls,subdraws,probes,conditional,merged,upload_bytes,"
            + "fade_buffer_ns,pass_edges_ns,probe_submit_ns,entity_shadows,terrain_supported,shadow_enabled,"
            + "occlusion_enabled,batching_enabled" + ShaderTimings.header();

    int irisActive;
    ShaderTimings shader;

    public final int mode;
    final int index, round, pair, phase;
    final boolean warmup;
    long frameNs, worldGpu = -1, solidGpu = -1;
    boolean entityShadows, shadowEnabled, occlusionEnabled, batchingEnabled;
    public boolean supported;
    public long shadowStart, shadowNs, fillStart, fillNs, optNs, submitNs, uploadNs, solidNs;
    public long prepareStart, allPrepareNs, constantsStart, solidStart, uploadBytes;
    public long fadeStart, fadeNs, setupStart, loopEnd, loopSubmit, edgeNs, probeNs;
    public int shadowCalls, pieces, fills, passes, regions, draws, subdraws, probes, conditional, merged;

    FrameMetrics(int index, boolean compare) {
        this.index = index;
        round = index / ROUND;
        pair = compare ? ((index / PAIR + round) & 3) : -1;
        phase = index / BLOCK % 2;
        warmup = compare && index % BLOCK < WARMUP;
        mode = !compare ? LIVE : phase == (round & 1) ? OFF : pair;
    }

    public static long begin() {
        return current == null ? 0 : System.nanoTime();
    }

    public void submitted(long start, int count) {
        submitNs += System.nanoTime() - start;
        draws++;
        subdraws += count;
    }

    public void uploaded(long start, int bytes) {
        long ns = System.nanoTime() - start;
        uploadNs += ns;
        submitNs += ns;
        uploadBytes += bytes;
    }

    // An optimization can submit work inside its preparation routine.
    // Subtract that nested time so preparation and submission are disjoint.
    public long prepStart() { return System.nanoTime() - submitNs; }
    public void prepared(long start) { optNs += Math.max(0, System.nanoTime() - submitNs - start); }

    public void startSolid(boolean standard) {
        loopEnd = fadeStart = 0;
        supported = standard;
        if (++passes == 1 && standard) DebugProfiler.stamp(2);
        solidStart = System.nanoTime();
    }

    public void endSolid() {
        long now = System.nanoTime();
        if (loopEnd != 0) edgeNs += Math.max(0, now - loopEnd - (submitNs - loopSubmit));
        solidNs += now - solidStart;
        solidStart = 0;
        if (passes == 1 && supported) DebugProfiler.stamp(3);
    }

    static int bit(boolean flag) { return flag ? 1 : 0; }

    String csv() {
        return index + "," + round + "," + (pair < 0 ? "live" : NAMES[pair]) + "," + phase + "," + mode
                + "," + bit(warmup) + "," + frameNs + "," + shadowNs + "," + shadowCalls + "," + pieces
                + "," + fillNs + "," + fills + "," + optNs + "," + submitNs + "," + uploadNs + "," + solidNs
                + "," + allPrepareNs + "," + worldGpu + "," + solidGpu + "," + passes + "," + regions
                + "," + draws + "," + subdraws + "," + probes + "," + conditional + "," + merged + "," + uploadBytes
                + "," + fadeNs + "," + edgeNs + "," + probeNs
                + "," + bit(entityShadows) + "," + bit(supported) + "," + bit(shadowEnabled)
                + "," + bit(occlusionEnabled) + "," + bit(batchingEnabled) + ShaderTimings.csv(this);
    }
}
