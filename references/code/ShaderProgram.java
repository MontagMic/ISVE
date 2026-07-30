package com.voxel.render;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;
import com.voxel.ResourceUtils;
import org.lwjgl.BufferUtils;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FALSE;
import static org.lwjgl.opengl.GL31.GL_ACTIVE_UNIFORMS;
import static org.lwjgl.opengl.GL31.GL_ACTIVE_UNIFORM_MAX_LENGTH;
import static org.lwjgl.opengl.GL31.GL_INVALID_INDEX;
import static org.lwjgl.opengl.GL43.GL_COMPUTE_SHADER;
import static org.lwjgl.opengl.GL43.GL_SHADER_STORAGE_BLOCK;
import static org.lwjgl.opengl.GL43.glGetProgramResourceIndex;
import static org.lwjgl.opengl.GL43.glShaderStorageBlockBinding;

public class ShaderProgram {
    private int programId;
    private final Map<String, Integer> uniformCache = new HashMap<>();

    public ShaderProgram(String vertexPath, String fragmentPath) {
        int vert = compileShader(ResourceUtils.loadAsString(vertexPath), GL_VERTEX_SHADER);
        int frag = compileShader(ResourceUtils.loadAsString(fragmentPath), GL_FRAGMENT_SHADER);
        programId = glCreateProgram();
        glAttachShader(programId, vert);
        glAttachShader(programId, frag);
        glLinkProgram(programId);
        if (glGetProgrami(programId, GL_LINK_STATUS) == GL_FALSE) {
            throw new RuntimeException("Shader link error: " + glGetProgramInfoLog(programId));
        }
        glDeleteShader(vert);
        glDeleteShader(frag);
                preFillUniformCache();
    }

    public static ShaderProgram compute(String computePath) {
        int comp = compileShaderStatic(ResourceUtils.loadAsString(computePath), GL_COMPUTE_SHADER);
        int prog = glCreateProgram();
        glAttachShader(prog, comp);
        glLinkProgram(prog);
        if (glGetProgrami(prog, GL_LINK_STATUS) == GL_FALSE) {
            throw new RuntimeException("Compute shader link error: " + glGetProgramInfoLog(prog));
        }
        glDeleteShader(comp);
        ShaderProgram sp = new ShaderProgram(prog);
        sp.preFillUniformCache();
        return sp;
    }

    private ShaderProgram(int programId) {
        this.programId = programId;
    }

    private static int compileShaderStatic(String source, int type) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new RuntimeException("Shader compile error: " + glGetShaderInfoLog(id));
        }
        return id;
    }

    private void preFillUniformCache() {        IntBuffer count = BufferUtils.createIntBuffer(1);
        IntBuffer maxLen = BufferUtils.createIntBuffer(1);
        glGetProgramiv(programId, GL_ACTIVE_UNIFORMS, count);
        glGetProgramiv(programId, GL_ACTIVE_UNIFORM_MAX_LENGTH, maxLen);
        for (int i = 0; i < count.get(0); i++) {
            String name = glGetActiveUniformName(programId, i, maxLen.get(0));
            uniformCache.put(name, glGetUniformLocation(programId, name));
        }
    }

    private int compileShader(String source, int type) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new RuntimeException("Shader compile error: " + glGetShaderInfoLog(id));
        }
        return id;
    }

    public void bind() {
        glUseProgram(programId);
    }

    public static void unbind() {
        glUseProgram(0);
    }

    public void uniformBlockBinding(String name, int bindingPoint) {
        int index = glGetUniformBlockIndex(programId, name);
        if (index == GL_INVALID_INDEX) return;
        glUniformBlockBinding(programId, index, bindingPoint);
    }

    private int getUniformLocation(String name) {
        return uniformCache.computeIfAbsent(name, n -> glGetUniformLocation(programId, n));
    }

    public void setUniform1i(String name, int value) {
        glUniform1i(getUniformLocation(name), value);
    }

    public void setUniform1f(String name, float value) {
        glUniform1f(getUniformLocation(name), value);
    }

    public void setUniform3i(String name, int x, int y, int z) {
        glUniform3i(getUniformLocation(name), x, y, z);
    }

    public void setUniform3f(String name, float x, float y, float z) {
        glUniform3f(getUniformLocation(name), x, y, z);
    }

    public void setUniform4f(String name, float x, float y, float z, float w) {
        glUniform4f(getUniformLocation(name), x, y, z, w);
    }

    public void setUniformMatrix4(String name, FloatBuffer matrix) {
        glUniformMatrix4fv(getUniformLocation(name), false, matrix);
    }

    public void storageBlockBinding(String name, int bindingPoint) {
        int index = glGetProgramResourceIndex(programId, GL_SHADER_STORAGE_BLOCK, name);
        if (index == GL_INVALID_INDEX) return;
        glShaderStorageBlockBinding(programId, index, bindingPoint);
    }

    public void delete() {
        glDeleteProgram(programId);
    }
}
