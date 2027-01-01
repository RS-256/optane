package net.rs256.optane.client.terrain;

import net.rs256.optane.client.config.TerrainSettings;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL33C.*;

// Replay the exact same scene into a private target, then let the client
// render normally. Neither these readbacks nor the counters run during timing.
public final class BatchTrial {
    public static final boolean ENABLED = Boolean.getBoolean("optane.batchTrial");
    public static long time;
    public static boolean collecting;
    private static int all;

    public static void countOriginal(int ranges) {
        //? if >=26 {
        all++;
        //?} else {
        /*all += ranges;
        *///?}
    }
    private static int frames, inputs, outputs, regions, pixels, verifiedViews;
    private static boolean due;
    private static int comparisonTarget;

    // Sodium 0.8 binds its own target in begin() and unbinds it in end().
    // Select the comparison buffer after setup and check it at the actual draw.
    public static void bindTarget() {
        if (time != 0) glBindFramebuffer(GL_FRAMEBUFFER, comparisonTarget);
    }

    public static void checkTarget() {
        if (time != 0 && glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) != comparisonTarget)
            throw new AssertionError("Draw escaped comparison target");
    }

    public static void nextView() { due = true; }

    public static void merged(int count) {
        if (!collecting) return;
        inputs += count;
        outputs++;
        if (count > 1) regions++;
    }

    public static void verify(Runnable render) {
        if (!due) return;
        due = false;
        int previousDraw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int previousRead = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int previousBuffer = glGetInteger(GL_RENDERBUFFER_BINDING);
        int[] viewport = new int[4];
        glGetIntegerv(GL_VIEWPORT, viewport);
        int w = viewport[2], h = viewport[3];
        int target = glGenFramebuffers();
        int color = glGenRenderbuffers();
        int depth = glGenRenderbuffers();
        ByteBuffer a = MemoryUtil.memAlloc(w * h * 8);
        ByteBuffer b = MemoryUtil.memAlloc(a.capacity());
        try {
            glBindFramebuffer(GL_FRAMEBUFFER, target);
            attach(color, GL_COLOR_ATTACHMENT0, GL_RGBA8, w, h);
            attach(depth, GL_DEPTH_ATTACHMENT, GL_DEPTH_COMPONENT32F, w, h);
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE)
                throw new AssertionError("Incomplete terrain comparison target");
            time = System.currentTimeMillis();
            int before = inputs;
            int clear = 1;
            TerrainSettings.apply(false);
            int touched = renderTo(render, target, a, w, h, clear);
            if (touched == 0) {
                clear = 0;
                touched = renderTo(render, target, a, w, h, clear);
            }
            TerrainSettings.apply(true);
            collecting = true;
            renderTo(render, target, b, w, h, clear);
            collecting = false;
            int mismatch = a.mismatch(b);
            if (mismatch >= 0) throw new AssertionError("Different " + (mismatch < w*h*4 ? "color" : "depth")
                    + " byte at " + mismatch + " on view " + frames + " touched=" + touched);
            if (touched > 0 && inputs > before) {
                pixels += touched;
                verifiedViews++;
            }
            frames++;
            System.out.println("OPTANE_COMPARE," + frames + "," + touched + "," + (inputs-before));
        } finally {
            time = 0;
            collecting = false;
            TerrainSettings.apply(true);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, previousDraw);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, previousRead);
            glBindRenderbuffer(GL_RENDERBUFFER, previousBuffer);
            glDeleteFramebuffers(target);
            glDeleteRenderbuffers(color);
            glDeleteRenderbuffers(depth);
            MemoryUtil.memFree(a);
            MemoryUtil.memFree(b);
        }
    }

    private static void attach(int rb, int slot, int format, int w, int h) {
        glBindRenderbuffer(GL_RENDERBUFFER, rb);
        glRenderbufferStorage(GL_RENDERBUFFER, format, w, h);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, slot, GL_RENDERBUFFER, rb);
    }

    private static int renderTo(Runnable render, int target, ByteBuffer out, int w, int h, int clear) {
        comparisonTarget = target;
        bindTarget();
        boolean depth = glGetBoolean(GL_DEPTH_WRITEMASK);
        boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
        if (scissor) glDisable(GL_SCISSOR_TEST);
        glDepthMask(true);
        glClearBufferfv(GL_COLOR, 0, new float[4]);
        glClearBufferfv(GL_DEPTH, 0, new float[] {clear});
        glDepthMask(depth);
        if (scissor) glEnable(GL_SCISSOR_TEST);
        render.run();
        bindTarget();
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, out);
        int split = w*h*4;
        nglReadPixels(0, 0, w, h, GL_DEPTH_COMPONENT, GL_FLOAT, MemoryUtil.memAddress(out) + split);
        int error = glGetError();
        if (error != GL_NO_ERROR) throw new AssertionError("GL error " + error);
        int touched = 0;
        for (int i = split; i < out.capacity(); i += 4) if (out.getFloat(i) != clear) touched++;
        return touched;
    }

    public static void finish() {
        System.out.println("OPTANE_BATCH," + frames + "," + verifiedViews + "," + pixels + "," + inputs + "," + outputs);
        System.out.println("OPTANE_ALL," + all + "," + (all - inputs + outputs));
        if (frames != 8 || verifiedViews != frames || regions == 0 || inputs <= outputs || all < inputs)
            throw new AssertionError("No verified draw consolidation");
    }
}
