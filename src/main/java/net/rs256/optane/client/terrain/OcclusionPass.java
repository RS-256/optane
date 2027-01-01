package net.rs256.optane.client.terrain;

import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.LoggerFactory;

import static org.lwjgl.opengl.GL33C.*;

/** One context-bound probe per renderer. No result is retained across draws. */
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
    private int program, vao, query, transform, low, high;
    private boolean failed;

    public boolean begin(ChunkRenderMatrices matrices, CameraTransform camera, RenderRegion region) {
        if (failed) return false;
        var sections = region.getRenderList().sectionsWithGeometryIterator(false);
        if (sections == null) return false;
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
        if (x1 < 0) return false;
        // Sodium's compact position encoding spans [-8,24) around each section origin.
        // Expand by an extra block to tolerate rounding at silhouette and depth edges.
        float dx = region.getOriginX() - camera.intX - camera.fracX;
        float dy = region.getOriginY() - camera.intY - camera.fracY;
        float dz = region.getOriginZ() - camera.intZ - camera.fracZ;
        float ax = dx + x0 * 16 - 9, ay = dy + y0 * 16 - 9, az = dz + z0 * 16 - 9;
        float bx = dx + x1 * 16 + 25, by = dy + y1 * 16 + 25, bz = dz + z1 * 16 + 25;
        clip.set(matrices.projection()).mul(matrices.modelView());
        // Never query boxes intersecting the eye or the near plane.
        float minW = clip.m33() + Math.min(clip.m03() * ax, clip.m03() * bx)
                + Math.min(clip.m13() * ay, clip.m13() * by) + Math.min(clip.m23() * az, clip.m23() * bz);
        if (!(minW > 2) || !clip.isFinite() || !glIsEnabled(GL_DEPTH_TEST) || glIsEnabled(GL_STENCIL_TEST)
                || glIsEnabled(GL_POLYGON_OFFSET_FILL) || glIsEnabled(GL_RASTERIZER_DISCARD)
                || !glGetBoolean(GL_DEPTH_WRITEMASK) || glGetQueryi(GL_ANY_SAMPLES_PASSED, GL_CURRENT_QUERY) != 0
                || glGetQueryi(GL_SAMPLES_PASSED, GL_CURRENT_QUERY) != 0) return false;
        int depth = glGetInteger(GL_DEPTH_FUNC);
        if (depth != GL_LESS && depth != GL_LEQUAL && depth != GL_GREATER && depth != GL_GEQUAL) return false;
        if (program == 0 && !init()) return false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var mask = stack.malloc(4);
            glGetBooleanv(GL_COLOR_WRITEMASK, mask);
            if (mask.getInt(0) != 0x01010101) return false;
            int priorProgram = glGetInteger(GL_CURRENT_PROGRAM);
            int priorVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
            boolean cull = glIsEnabled(GL_CULL_FACE);
            try {
                glUseProgram(program);
                glBindVertexArray(vao);
                glUniformMatrix4fv(transform, false, clip.get(stack.mallocFloat(16)));
                glUniform3f(low, ax, ay, az);
                glUniform3f(high, bx, by, bz);
                glColorMask(false, false, false, false);
                glDepthMask(false);
                if (cull) glDisable(GL_CULL_FACE);
                glBeginQuery(GL_ANY_SAMPLES_PASSED, query);
                glDrawArrays(GL_TRIANGLES, 0, 36);
                glEndQuery(GL_ANY_SAMPLES_PASSED);
            } finally {
                if (cull) glEnable(GL_CULL_FACE);
                glDepthMask(true);
                glColorMask(true, true, true, true);
                glBindVertexArray(priorVao);
                glUseProgram(priorProgram);
            }
        }
        startConditional(query);
        return true;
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
            query = glGenQueries();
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
        if (query != 0) glDeleteQueries(query);
        if (vao != 0) glDeleteVertexArrays(vao);
        if (program != 0) glDeleteProgram(program);
        query = vao = program = 0;
    }
}
