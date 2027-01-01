package net.rs256.optane.client.terrain;

import java.util.function.Consumer;

// One interval between consecutive opaque passes includes the rest of both frames.
// Discard the first two frames at every transition. Never query GL during timing.
final class FrameTrial {
    private static final String[] ORDER = {"AA", "AB", "BA", "BA", "AB"};
    private static final int FRAMES = 12;
    private static final long[] intervals = new long[ORDER.length * 2 * FRAMES];
    private static Consumer<Boolean> toggle;
    private static int view, block, frame;
    private static long previous;
    private static boolean finished;

    static void start(int yawIndex, Consumer<Boolean> setting) {
        view = yawIndex;
        block = 0;
        frame = -2;
        finished = false;
        toggle = setting;
        toggle.accept(false);
    }

    static boolean finished() {
        return finished;
    }

    static void endFrame() {
        if (toggle == null) return;
        long now = System.nanoTime();
        if (frame >= 0) intervals[block * FRAMES + frame] = now - previous;
        previous = now;
        if (++frame != FRAMES) return;
        frame = -2;
        if (++block < ORDER.length * 2) {
            toggle.accept(ORDER[block / 2].charAt(block % 2) == 'B');
            return;
        }
        toggle.accept(false);
        toggle = null;
        finished = true;
        for (int i = 0; i < ORDER.length; ++i) {
            StringBuilder line = new StringBuilder("OPTANE_FRAMES,").append(view).append(',').append(i).append(',').append(ORDER[i]);
            for (int n = 0; n < 2 * FRAMES; ++n) line.append(',').append(intervals[2 * FRAMES * i + n]);
            System.out.println(line);
        }
    }
}
