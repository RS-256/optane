package net.rs256.optane.client.terrain;

import org.lwjgl.opengl.GL;
import net.rs256.optane.client.profile.FrameMetrics;
import org.slf4j.LoggerFactory;

import static org.lwjgl.opengl.GL33C.*;

// Link a private variant. Never relink or edit RenderPearl's program.
final class BatchProgram implements AutoCloseable {
    private int source, program, fragment, data, ids;
    private final int[] attached = new int[2];

    boolean ready() {
        int current = glGetInteger(GL_CURRENT_PROGRAM);
        if (current == 0 || !GL.getCapabilities().GL_ARB_shader_draw_parameters
                || glGetProgrami(current, GL_ATTACHED_SHADERS) != 2) return false;
        glGetAttachedShaders(current, (int[]) null, attached);
        int vert = attached[0], frag = attached[1];
        if (glGetShaderi(vert, GL_SHADER_TYPE) == GL_FRAGMENT_SHADER) {
            vert = attached[1];
            frag = attached[0];
        }
        if (glGetShaderi(vert, GL_SHADER_TYPE) != GL_VERTEX_SHADER
                || glGetShaderi(frag, GL_SHADER_TYPE) != GL_FRAGMENT_SHADER) return false;
        if (source == current && fragment == frag) return program != 0;
        close();
        source = current;
        fragment = frag;
        String code = BatchSource.adapt(glGetShaderSource(vert));
        if (code == null) return false;
        int shader = glCreateShader(GL_VERTEX_SHADER);
        int variant = glCreateProgram();
        try {
            glShaderSource(shader, code);
            glCompileShader(shader);
            if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE)
                throw new IllegalStateException(glGetShaderInfoLog(shader));
            glAttachShader(variant, shader);
            glAttachShader(variant, frag);
            glLinkProgram(variant);
            if (glGetProgrami(variant, GL_LINK_STATUS) == GL_FALSE)
                throw new IllegalStateException(glGetProgramInfoLog(variant));
            data = glGetUniformLocation(variant, "optaneData[0]");
            ids = glGetUniformLocation(variant, "optaneIds[0]");
            if (data < 0 || ids < 0 || !copyBindings(variant)) return false;
            program = variant;
            return true;
        } catch (RuntimeException error) {
            LoggerFactory.getLogger("Optane").warn("Cannot link terrain batch shader", error);
            return false;
        } finally {
            glUseProgram(source);
            glDeleteShader(shader);
            if (program == 0) glDeleteProgram(variant);
        }
    }

    private boolean copyBindings(int variant) {
        glUseProgram(variant);
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var size = stack.mallocInt(1);
            var type = stack.mallocInt(1);
            for (int i = 0; i < glGetProgrami(variant, GL_ACTIVE_ATTRIBUTES); i++) {
                String name = glGetActiveAttrib(variant, i, 256, size, type);
                if (glGetAttribLocation(variant, name) != glGetAttribLocation(source, name)) return false;
            }
        }
        for (int i = 0; i < glGetProgrami(variant, GL_ACTIVE_UNIFORM_BLOCKS); i++) {
            String name = glGetActiveUniformBlockName(variant, i);
            int from = glGetUniformBlockIndex(source, name);
            if (from < 0 || glGetActiveUniformBlocki(source, from, GL_UNIFORM_BLOCK_DATA_SIZE)
                    != glGetActiveUniformBlocki(variant, i, GL_UNIFORM_BLOCK_DATA_SIZE)) return false;
            glUniformBlockBinding(variant, i, glGetActiveUniformBlocki(source, from, GL_UNIFORM_BLOCK_BINDING));
        }
        for (int i = 0; i < glGetProgrami(variant, GL_ACTIVE_UNIFORMS); i++) {
            String name = glGetActiveUniformName(variant, i);
            int loc = glGetUniformLocation(variant, name);
            if (loc < 0 || loc == data || loc == ids) continue;
            int from = glGetUniformLocation(source, name);
            if (from < 0 || !name.startsWith("_uniform_") || glGetActiveUniformsi(variant, i, GL_UNIFORM_SIZE) != 1) return false;
            switch (glGetActiveUniformsi(variant, i, GL_UNIFORM_TYPE)) {
                case GL_SAMPLER_2D, GL_INT_SAMPLER_BUFFER, GL_SAMPLER_2D_ARRAY, GL_SAMPLER_BUFFER ->
                        glUniform1i(loc, glGetUniformi(source, from));
                default -> { return false; }
            }
        }
        return true;
    }

    void draw(int n, long offsets, long counts, long bases, long constants, long regionIds) {
        var row = FrameMetrics.current;
        long t = FrameMetrics.begin();
        try {
            glUseProgram(program);
            nglUniform4iv(data, n, constants);
            nglUniform1iv(ids, n, regionIds);
            if (row != null) {
                row.uploaded(t, n * 20);
                t = System.nanoTime();
            }
            nglMultiDrawElementsBaseVertex(GL_TRIANGLES, counts, GL_UNSIGNED_INT, offsets, n, bases);
        } finally {
            glUseProgram(source);
            if (row != null) row.submitted(t, n);
        }
    }

    @Override public void close() {
        if (program != 0) glDeleteProgram(program);
        source = program = fragment = 0;
    }
}
