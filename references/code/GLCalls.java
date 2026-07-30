package com.voxel.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import com.voxel.Metrics;

public final class GLCalls {
    private GLCalls() {}

    private static int currentProgram;

    public static int getCurrentProgram() {
        return currentProgram;
    }

    // ── GL11 ──────────────────────────────────────────────────

    public static void glBindTexture(int target, int texture) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glBindTexture(target, texture);
    }

    public static void glBlendFunc(int sfactor, int dfactor) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glBlendFunc(sfactor, dfactor);
    }

    public static void glClear(int mask) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glClear(mask);
    }

    public static void glClearColor(float red, float green, float blue, float alpha) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glClearColor(red, green, blue, alpha);
    }

    public static void glClearDepth(double depth) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glClearDepth(depth);
    }

    public static void glDepthFunc(int func) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glDepthFunc(func);
    }

    public static void glDeleteTextures(int texture) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glDeleteTextures(texture);
    }

    public static void glDisable(int cap) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glDisable(cap);
    }

    public static void glDrawArrays(int mode, int first, int count) {
        Metrics.glCalls++;
        Metrics.drawCalls++;
        org.lwjgl.opengl.GL11.glDrawArrays(mode, first, count);
    }

    public static void glDrawElements(int mode, int count, int type, long indices) {
        Metrics.glCalls++;
        Metrics.drawCalls++;
        org.lwjgl.opengl.GL11.glDrawElements(mode, count, type, indices);
    }

    public static void glEnable(int cap) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glEnable(cap);
    }

    public static void glGenerateMipmap(int target) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glGenerateMipmap(target);
    }

    public static int glGenTextures() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL11.glGenTextures();
    }

    public static int glGetInteger(int pname) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL11.glGetInteger(pname);
    }

    public static String glGetString(int pname) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL11.glGetString(pname);
    }

    public static void glLineWidth(float width) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glLineWidth(width);
    }

    public static void glTexImage2D(int target, int level, int internalformat, int width, int height, int border, int format, int type, ByteBuffer pixels) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, pixels);
    }

    public static void glTexParameteri(int target, int pname, int param) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glTexParameteri(target, pname, param);
    }

    public static void glTexSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height, int format, int type, ByteBuffer pixels) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, pixels);
    }

    public static void glViewport(int x, int y, int width, int height) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL11.glViewport(x, y, width, height);
    }

    // ── GL13 ──────────────────────────────────────────────────

    public static void glActiveTexture(int texture) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL13.glActiveTexture(texture);
    }

    // ── GL15 ──────────────────────────────────────────────────

    public static void glBindBuffer(int target, int buffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBindBuffer(target, buffer);
    }

    public static void glBufferData(int target, FloatBuffer data, int usage) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBufferData(target, data, usage);
    }

    public static void glBufferData(int target, ByteBuffer data, int usage) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBufferData(target, data, usage);
    }

    public static void glBufferData(int target, float[] data, int usage) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBufferData(target, data, usage);
    }

    public static void glBufferData(int target, long size, int usage) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBufferData(target, size, usage);
    }

    public static void glBufferSubData(int target, long offset, FloatBuffer data) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glBufferSubData(target, offset, data);
    }

    public static void glDeleteBuffers(int buffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL15.glDeleteBuffers(buffer);
    }

    public static int glGenBuffers() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL15.glGenBuffers();
    }

    // ── GL20 ──────────────────────────────────────────────────

    public static void glAttachShader(int program, int shader) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glAttachShader(program, shader);
    }

    public static void glCompileShader(int shader) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glCompileShader(shader);
    }

    public static int glCreateProgram() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glCreateProgram();
    }

    public static int glCreateShader(int type) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glCreateShader(type);
    }

    public static void glDeleteProgram(int program) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glDeleteProgram(program);
    }

    public static void glDeleteShader(int shader) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glDeleteShader(shader);
    }

    public static void glEnableVertexAttribArray(int index) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glEnableVertexAttribArray(index);
    }

    public static String glGetActiveUniformName(int program, int uniformIndex, int bufSize) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL31.glGetActiveUniformName(program, uniformIndex, bufSize);
    }

    public static String glGetProgramInfoLog(int program) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glGetProgramInfoLog(program);
    }

    public static int glGetProgrami(int program, int pname) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glGetProgrami(program, pname);
    }

    public static String glGetShaderInfoLog(int shader) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glGetShaderInfoLog(shader);
    }

    public static int glGetShaderi(int shader, int pname) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glGetShaderi(shader, pname);
    }

    public static int glGetUniformLocation(int program, String name) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL20.glGetUniformLocation(program, name);
    }

    public static void glLinkProgram(int program) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glLinkProgram(program);
    }

    public static void glShaderSource(int shader, String string) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glShaderSource(shader, string);
    }

    public static void glUniform1i(int location, int value) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniform1i(location, value);
    }

    public static void glUniform1f(int location, float value) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniform1f(location, value);
    }

    public static void glUniform3i(int location, int x, int y, int z) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniform3i(location, x, y, z);
    }

    public static void glUniform3f(int location, float x, float y, float z) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniform3f(location, x, y, z);
    }

    public static void glUniform4f(int location, float x, float y, float z, float w) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniform4f(location, x, y, z, w);
    }

    public static void glUniformMatrix4fv(int location, boolean transpose, FloatBuffer value) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glUniformMatrix4fv(location, transpose, value);
    }

    public static void glUseProgram(int program) {
        Metrics.glCalls++;
        currentProgram = program;
        org.lwjgl.opengl.GL20.glUseProgram(program);
    }

    public static void glVertexAttribPointer(int index, int size, int type, boolean normalized, int stride, long buffer_offset) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL20.glVertexAttribPointer(index, size, type, normalized, stride, buffer_offset);
    }

    // ── GL30 ──────────────────────────────────────────────────

    public static void glBindBufferBase(int target, int index, int buffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glBindBufferBase(target, index, buffer);
    }

    public static void glBindFramebuffer(int target, int framebuffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glBindFramebuffer(target, framebuffer);
    }

    public static void glBindRenderbuffer(int target, int renderbuffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glBindRenderbuffer(target, renderbuffer);
    }

    public static void glBindVertexArray(int array) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glBindVertexArray(array);
    }

    public static int glCheckFramebufferStatus(int target) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL30.glCheckFramebufferStatus(target);
    }

    public static void glDeleteFramebuffers(int framebuffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glDeleteFramebuffers(framebuffer);
    }

    public static void glDeleteRenderbuffers(int renderbuffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glDeleteRenderbuffers(renderbuffer);
    }

    public static void glDeleteVertexArrays(int array) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glDeleteVertexArrays(array);
    }

    public static void glDrawBuffers(int[] bufs) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glDrawBuffers(bufs);
    }

    public static void glFramebufferRenderbuffer(int target, int attachment, int renderbuffertarget, int renderbuffer) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glFramebufferRenderbuffer(target, attachment, renderbuffertarget, renderbuffer);
    }

    public static void glFramebufferTexture2D(int target, int attachment, int textarget, int texture, int level) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glFramebufferTexture2D(target, attachment, textarget, texture, level);
    }

    public static int glGenFramebuffers() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL30.glGenFramebuffers();
    }

    public static int glGenRenderbuffers() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL30.glGenRenderbuffers();
    }

    public static int glGenVertexArrays() {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL30.glGenVertexArrays();
    }

    public static void glRenderbufferStorage(int target, int internalformat, int width, int height) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL30.glRenderbufferStorage(target, internalformat, width, height);
    }

    // ── GL31 ──────────────────────────────────────────────────

    public static void glGetProgramiv(int program, int pname, IntBuffer params) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL31.glGetProgramiv(program, pname, params);
    }

    public static int glGetUniformBlockIndex(int program, String uniformBlockName) {
        Metrics.glCalls++;
        return org.lwjgl.opengl.GL31.glGetUniformBlockIndex(program, uniformBlockName);
    }

    public static void glUniformBlockBinding(int program, int uniformBlockIndex, int uniformBlockBinding) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL31.glUniformBlockBinding(program, uniformBlockIndex, uniformBlockBinding);
    }

    // ── GL43 (Compute + Multi-Draw-Indirect) ────────────────────

    public static void glDispatchCompute(int numGroupsX, int numGroupsY, int numGroupsZ) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL43.glDispatchCompute(numGroupsX, numGroupsY, numGroupsZ);
    }

    public static void glMemoryBarrier(int barriers) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL43.glMemoryBarrier(barriers);
    }

    public static void glShaderStorageBlockBinding(int program, int storageBlockIndex, int storageBlockBinding) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL43.glShaderStorageBlockBinding(program, storageBlockIndex, storageBlockBinding);
    }

    public static void glMultiDrawArraysIndirect(int mode, long indirect, int drawcount, int stride) {
        Metrics.glCalls++;
        Metrics.drawCalls++;
        org.lwjgl.opengl.GL43.glMultiDrawArraysIndirect(mode, indirect, drawcount, stride);
    }

    public static void glMultiDrawElementsIndirect(int mode, int type, long indirect, int drawcount, int stride) {
        Metrics.glCalls++;
        Metrics.drawCalls++;
        org.lwjgl.opengl.GL43.glMultiDrawElementsIndirect(mode, type, indirect, drawcount, stride);
    }

    public static void glBindImageTexture(int unit, int texture, int level, boolean layered, int layer, int access, int format) {
        Metrics.glCalls++;
        org.lwjgl.opengl.GL42.glBindImageTexture(unit, texture, level, layered, layer, access, format);
    }
}
