package com.voxel.render;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL31.GL_UNIFORM_BUFFER;

public class UniformBuffer {
    private final int uboId;
    private final FloatBuffer data;
    private boolean dirty;

    public UniformBuffer(int bindingPoint, int sizeBytes) {
        this.data = BufferUtils.createFloatBuffer(sizeBytes / Float.BYTES);
        this.uboId = glGenBuffers();
        glBindBuffer(GL_UNIFORM_BUFFER, uboId);
        glBufferData(GL_UNIFORM_BUFFER, sizeBytes, GL_DYNAMIC_DRAW);
        glBindBufferBase(GL_UNIFORM_BUFFER, bindingPoint, uboId);
        glBindBuffer(GL_UNIFORM_BUFFER, 0);
    }

    public void set(int offsetFloats, FloatBuffer matrix) {
        int prevPos = matrix.position();
        int prevLimit = matrix.limit();
        matrix.position(0).limit(16);
        data.position(offsetFloats);
        data.put(matrix);
        matrix.limit(prevLimit).position(prevPos);
        dirty = true;
    }

    public void upload() {
        if (!dirty) return;
        dirty = false;
        data.rewind();
        glBindBuffer(GL_UNIFORM_BUFFER, uboId);
        glBufferSubData(GL_UNIFORM_BUFFER, 0, data);
        glBindBuffer(GL_UNIFORM_BUFFER, 0);
    }

    public void delete() {
        glDeleteBuffers(uboId);
    }
}
