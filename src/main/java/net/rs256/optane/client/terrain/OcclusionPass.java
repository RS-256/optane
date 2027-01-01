package net.rs256.optane.client.terrain;

import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

import static org.lwjgl.opengl.GL33C.*;

/** One query pool per renderer. Predicates only live for one opaque pass. */
public final class OcclusionPass implements AutoCloseable {
    private static final String VERTEX = """
            #version 330 core
            uniform mat4 clip;
            uniform vec3 lowCorner;
            uniform vec3 highCorner;
            // Six faces, two triangles each. No vertex buffer or terrain data is modified.
            const int corner[36] = int[36](
                0,1,3, 0,3,2, 4,5,7, 4,7,6,
                0,1,5, 0,5,4, 2,3,7, 2,7,6,
                0,2,6, 0,6,4, 1,3,7, 1,7,5);
            void main() {
                int i = corner[gl_VertexID];
                vec3 p = mix(lowCorner, highCorner, notEqual(ivec3(i) & ivec3(1,2,4), ivec3(0)));
                gl_Position = clip * vec4(p, 1.0);
            }
            """;
    private static final String FRAGMENT = """
            #version 330 core
            void main() {}
            """;

    private final Matrix4f clip = new Matrix4f();
    private final Reference2IntOpenHashMap<RenderRegion> predicates = new Reference2IntOpenHashMap<>();
    private int[] queries = new int[32];
    private int program, vao, transform, low, high, submitted;
    private boolean failed;

    public void reset() {
        predicates.clear();
        submitted = 0;
    }

    public boolean begin(ChunkRenderMatrices matrices, CameraTransform camera, RenderRegion region,
                         ChunkRenderListIterable lists) {
        if (failed) return false;
        // Draw nearby terrain normally, test the remaining regions together and keep
        // drawing while the GPU handles those tests. Previously unseen depth can only
        // make this conservative for an opaque pass with monotonic depth writes.
        if (++submitted == 4) prepare(matrices, camera, lists, region);
        int id = predicates.removeInt(region);
        if (id == 0) return false;
        startConditional(id);
        return true;
    }

    private void prepare(ChunkRenderMatrices matrices, CameraTransform camera, ChunkRenderListIterable lists,
                         RenderRegion current) {
        clip.set(matrices.projection()).mul(matrices.modelView());
        if (!clip.isFinite() || glGetInteger(GL_DRAW_BUFFER1) != GL_NONE
                || !glIsEnabled(GL_DEPTH_TEST) || glIsEnabled(GL_STENCIL_TEST)
                || glIsEnabled(GL_POLYGON_OFFSET_FILL) || glIsEnabled(GL_RASTERIZER_DISCARD)
                || !glGetBoolean(GL_DEPTH_WRITEMASK) || glGetQueryi(GL_ANY_SAMPLES_PASSED, GL_CURRENT_QUERY) != 0
                || glGetQueryi(GL_SAMPLES_PASSED, GL_CURRENT_QUERY) != 0) return;
        int depth = glGetInteger(GL_DEPTH_FUNC);
        if (depth != GL_LESS && depth != GL_LEQUAL && depth != GL_GREATER && depth != GL_GEQUAL) return;
        if (program == 0 && !init()) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var mask = stack.malloc(4);
            glGetBooleanv(GL_COLOR_WRITEMASK, mask);
            if (mask.getInt(0) != 0x01010101) return;
            int priorProgram = glGetInteger(GL_CURRENT_PROGRAM);
            int priorVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
            boolean cull = glIsEnabled(GL_CULL_FACE);
            try {
                glUseProgram(program);
                glBindVertexArray(vao);
                glUniformMatrix4fv(transform, false, clip.get(stack.mallocFloat(16)));
                glColorMaski(0, false, false, false, false);
                glDepthMask(false);
                if (cull) glDisable(GL_CULL_FACE);
                boolean reached = false;
                for (var it = lists.iterator(false); it.hasNext();) {
                    var list = it.next();
                    var region = list.getRegion();
                    if (!reached) {
                        reached = region == current;
                        continue;
                    }
                    // Avoid paying the probe cost for sparse regions.
                    if (list.getSectionsWithGeometryCount() < 8 ||
                            region.getStorage(DefaultTerrainRenderPasses.SOLID) == null) continue;
                    probe(list, region, camera);
                }
            } finally {
                if (cull) glEnable(GL_CULL_FACE);
                glDepthMask(true);
                glColorMaski(0, true, true, true, true);
                glBindVertexArray(priorVao);
                glUseProgram(priorProgram);
            }
        }
    }

    private void probe(ChunkRenderList list, RenderRegion region, CameraTransform camera) {
        var sections = list.sectionsWithGeometryIterator(false);
        if (sections == null) return;
        int x0 = 8, y0 = 4, z0 = 8, x1 = -1, y1 = -1, z1 = -1;
        while (sections.hasNext()) {
            int id = sections.nextByteAsInt();
            int x = LocalSectionIndex.unpackX(id);
            int y = LocalSectionIndex.unpackY(id);
            int z = LocalSectionIndex.unpackZ(id);
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            z0 = Math.min(z0, z);
            x1 = Math.max(x1, x);
            y1 = Math.max(y1, y);
            z1 = Math.max(z1, z);
        }
        if (x1 < 0) return;
        // Sodium's compact position encoding spans [-8,24) around each section origin.
        // Expand by an extra block to tolerate rounding at silhouette and depth edges.
        float dx = region.getOriginX() - camera.intX - camera.fracX;
        float dy = region.getOriginY() - camera.intY - camera.fracY;
        float dz = region.getOriginZ() - camera.intZ - camera.fracZ;
        float ax = dx + x0 * 16 - 9, ay = dy + y0 * 16 - 9, az = dz + z0 * 16 - 9;
        float bx = dx + x1 * 16 + 25, by = dy + y1 * 16 + 25, bz = dz + z1 * 16 + 25;
        // Never query boxes intersecting the eye or the near plane.
        float minW = clip.m33() + Math.min(clip.m03() * ax, clip.m03() * bx)
                + Math.min(clip.m13() * ay, clip.m13() * by) + Math.min(clip.m23() * az, clip.m23() * bz);
        if (!(minW > 2)) return;
        int slot = predicates.size();
        if (slot >= queries.length) queries = Arrays.copyOf(queries, queries.length * 2);
        if (queries[slot] == 0) queries[slot] = glGenQueries();
        int id = queries[slot];
        glUniform3f(low, ax, ay, az);
        glUniform3f(high, bx, by, bz);
        glBeginQuery(GL_ANY_SAMPLES_PASSED, id);
        glDrawArrays(GL_TRIANGLES, 0, 36);
        glEndQuery(GL_ANY_SAMPLES_PASSED);
        predicates.put(region, id);
    }

    // Only the GPU consumes this draw's predicate. No client readback.
    private void startConditional(int id) {
        glBeginConditionalRender(id, GL_QUERY_WAIT);
    }

    public void endConditional() {
        glEndConditionalRender();
    }

    private boolean init() {
        try {
            program = glCreateProgram();
            attach(GL_VERTEX_SHADER, VERTEX);
            attach(GL_FRAGMENT_SHADER, FRAGMENT);
            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE) throw new IllegalStateException(glGetProgramInfoLog(program));
            transform = glGetUniformLocation(program, "clip");
            low = glGetUniformLocation(program, "lowCorner");
            high = glGetUniformLocation(program, "highCorner");
            vao = glGenVertexArrays();
            return true;
        } catch (RuntimeException error) {
            close();
            failed = true;
            LoggerFactory.getLogger("Optane").warn("Cannot initialize terrain occlusion", error);
            return false;
        }
    }

    private void attach(int type, String source) {
        int shader = glCreateShader(type);
        try {
            glShaderSource(shader, source);
            glCompileShader(shader);
            if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) throw new IllegalStateException(glGetShaderInfoLog(shader));
            glAttachShader(program, shader);
        } finally {
            glDeleteShader(shader);
        }
    }

    @Override
    public void close() {
        for (int id : queries) if (id != 0) glDeleteQueries(id);
        Arrays.fill(queries, 0);
        reset();
        if (vao != 0) glDeleteVertexArrays(vao);
        if (program != 0) glDeleteProgram(program);
        vao = program = 0;
    }
}
