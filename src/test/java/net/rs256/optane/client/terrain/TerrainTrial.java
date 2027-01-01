package net.rs256.optane.client.terrain;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.rs256.optane.client.testmixin.CreateWorldInvoker;
import net.rs256.optane.client.config.TerrainSettings;
import org.lwjgl.opengl.GL33C;
import static org.lwjgl.opengl.GL33C.*;

public final class TerrainTrial {
    public static boolean probing, verifying;
    private static Object lastRegion, lastBuffer;
    private static int calls, draws, compatible, shared, empty, emptyDraws, query, size, passes;
    private boolean creating;
    private boolean timing;
    private int ticks, view = -1, startPass;

    public static void start() {
        var mod = FabricLoader.getInstance().getModContainer("sodium").orElseThrow();
        System.out.println("Terrain Sodium " + mod.getMetadata().getVersion());
        ClientTickEvents.END_CLIENT_TICK.register(new TerrainTrial()::tick);
    }

    private static Screen screen(Minecraft client) {
        //? if >=26 {
        return client.gui.screen();
        //?} else {
        /*return client.screen;
        *///?}
    }

    private void tick(Minecraft client) {
        if (view >= 8) return;
        if (!client.isGameLoadFinished()) return;
        if (!creating) {
            creating = true;
            TerrainSettings.apply(false);
            client.options.pauseOnLostFocus = false;
            client.options.renderDistance().set(12);
            client.options.enableVsync().set(false);
            client.options.framerateLimit().set(260);
            client.options.bobView().set(false);
            //? if >=26 {
            if (net.caffeinemc.mods.sodium.client.gpu.device.backend.DrawBackend.BACKEND
                    != net.caffeinemc.mods.sodium.client.gpu.device.backend.DrawBackend.OPENGL) {
                throw new AssertionError("Terrain survey requires a current OpenGL context");
            }
            //?}
            System.out.println("Terrain OpenGL " + GL33C.glGetString(GL33C.GL_RENDERER));
            CreateWorldScreen.openFresh(client, () -> { throw new AssertionError("World cancelled"); });
            var world = (CreateWorldScreen) screen(client);
            world.getUiState().setSeed("256");
            world.getUiState().setGenerateStructures(false);
            ((CreateWorldInvoker) world).optane$create();
            return;
        }
        if (++ticks > 11000) throw new AssertionError("No terrain progress: " + screen(client) + " passes=" + passes);
        if (client.level == null || client.player == null || screen(client) != null) return;
        if (passes < 100 || passes == startPass) return;
        if (view >= 0 && passes - startPass < 20) {
            probing = passes - startPass >= 12 && passes - startPass < 16;
            verifying = passes - startPass >= 16;
            TerrainSettings.apply(verifying);
            return;
        }
        probing = false;
        verifying = false;
        if (view >= 0 && !timing && Boolean.getBoolean("optane.timeTerrain")) {
            timing = true;
            FrameTrial.start(view, TerrainSettings::apply);
            return;
        }
        if (timing && !FrameTrial.finished()) return;
        timing = false;
        if (view >= 0) {
            if (calls == 0 || draws == 0) throw new AssertionError("No opaque terrain");
            System.out.printf("OPTANE_TERRAIN,%d,%d,%d,%d,%d,%d,%d%n", view, calls, draws, shared, compatible, empty, emptyDraws);
        }
        if (++view == 8) {
            if (Boolean.getBoolean("optane.timeTerrain")) {
                System.out.println("OPTANE_VALIDATE," + tested + "," + rejected);
                if (tested == 0) throw new AssertionError("No occlusion checks");
            }
            System.out.println("Optane terrain survey passed");
            client.stop();
            return;
        }
        client.player.setYRot(view * 45);
        client.player.setXRot(8);
        startPass = passes;
        calls = draws = shared = compatible = empty = emptyDraws = 0;
    }

    public static void before(Object region, Object buffer, int count) {
        if (lastBuffer == buffer) {
            shared++;
            if (lastRegion == region) compatible++;
        }
        lastRegion = region;
        lastBuffer = buffer;
        size = count;
        calls++;
        draws += count;
        query = GL33C.glGenQueries();
        GL33C.glBeginQuery(GL33C.GL_ANY_SAMPLES_PASSED, query);
    }

    public static void after() {
        if (query == 0) return;
        GL33C.glEndQuery(GL33C.GL_ANY_SAMPLES_PASSED);
        // A blocking read is confined to the opportunity survey, never a timing sample.
        if (GL33C.glGetQueryObjecti(query, GL33C.GL_QUERY_RESULT) == 0) {
            empty++;
            emptyDraws += size;
        }
        GL33C.glDeleteQueries(query);
        query = 0;
        if (!inspected) inspectProgram();
    }

    private static boolean inspected;

    private static void inspectProgram() {
        inspected = true;
        int p = glGetInteger(GL_CURRENT_PROGRAM);
        System.out.println("BATCH_GL " + p + " drawParams=" + org.lwjgl.opengl.GL.getCapabilities().GL_ARB_shader_draw_parameters);
        int[] shaders = new int[glGetProgrami(p, GL_ATTACHED_SHADERS)];
        glGetAttachedShaders(p, (int[]) null, shaders);
        for (int shader : shaders) {
            if (glGetShaderi(shader, GL_SHADER_TYPE) != GL_VERTEX_SHADER) continue;
            String source = glGetShaderSource(shader);
            System.out.println("BATCH_GL length=" + source.length());
            source.lines().filter(l -> l.contains("Region") || l.contains("CurrentTime") || l.contains("void main")
                    || l.contains("version ") || l.contains("SectionTime") || l.contains("push_constant"))
                    .forEach(l -> System.out.println("BATCH_GL " + l));
        }
        for (int i = 0; i < glGetProgrami(p, GL_ACTIVE_UNIFORMS); i++) {
            String name = glGetActiveUniformName(p, i);
            if (glGetUniformLocation(p, name) >= 0) System.out.println("BATCH_GL uniform=" + name);
        }
    }

    private static int tested, rejected, reference;

    // In validation frames, run the real draw even when the proxy would reject it.
    public static void checkProxy(int proxy) {
        tested++;
        if (GL33C.glGetQueryObjecti(proxy, GL33C.GL_QUERY_RESULT) != 0) return;
        rejected++;
        reference = GL33C.glGenQueries();
        GL33C.glBeginQuery(GL33C.GL_ANY_SAMPLES_PASSED, reference);
    }

    public static void checkReference() {
        if (reference == 0) return;
        GL33C.glEndQuery(GL33C.GL_ANY_SAMPLES_PASSED);
        int visible = GL33C.glGetQueryObjecti(reference, GL33C.GL_QUERY_RESULT);
        GL33C.glDeleteQueries(reference);
        reference = 0;
        if (visible != 0) throw new AssertionError("Occlusion rejected visible terrain");
    }

    public static void solidPass() {
        FrameTrial.endFrame();
        passes++;
        lastRegion = lastBuffer = null;
    }
}
