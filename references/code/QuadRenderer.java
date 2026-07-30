package com.voxel.render;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;

public class QuadRenderer {
    private int vao, vbo;
    private ShaderProgram shader;

    private float[] batchData;
    private int batchQuadCount;
    private boolean batchHasTexture;
    private int batchTexId;
    private static final int MAX_BATCH_QUADS = 4096;
    private static final int FLOATS_PER_VERTEX = 8;
    private static final int VERTS_PER_QUAD = 6;

    private final FloatBuffer uploadBuffer;
    private final float[] tempVertices = new float[VERTS_PER_QUAD * FLOATS_PER_VERTEX];
    private final FloatBuffer orthoBuffer = BufferUtils.createFloatBuffer(16);
    private final Matrix4 ortho = new Matrix4();

    public QuadRenderer() {
        batchData = new float[MAX_BATCH_QUADS * VERTS_PER_QUAD * FLOATS_PER_VERTEX];
        batchQuadCount = 0;
        uploadBuffer = BufferUtils.createFloatBuffer(MAX_BATCH_QUADS * VERTS_PER_QUAD * FLOATS_PER_VERTEX);

        vao = glGenVertexArrays();
        glBindVertexArray(vao);

        vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_BATCH_QUADS * VERTS_PER_QUAD * FLOATS_PER_VERTEX * Float.BYTES, GL_DYNAMIC_DRAW);

        int stride = FLOATS_PER_VERTEX * Float.BYTES;
        glVertexAttribPointer(0, 2, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 2L * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, stride, 4L * Float.BYTES);
        glEnableVertexAttribArray(2);

        glBindVertexArray(0);

        shader = new ShaderProgram("/shaders/quad.vert", "/shaders/quad.frag");
    }

    public void beginFrame(float width, float height) {
        flush();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        shader.bind();
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        Matrix4.makeOrtho(ortho, 0, width, height, 0, -1, 1);
        ortho.putInto(orthoBuffer);
        shader.setUniformMatrix4("projection", orthoBuffer);
        shader.setUniform1i("tex", 0);
        shader.setUniform1i("useTexture", 0);
    }

    public void drawRect(float x, float y, float w, float h, float r, float g, float b, float a) {
        if (batchQuadCount >= MAX_BATCH_QUADS) flush();
        if (batchHasTexture) flush();
        int i = batchQuadCount * VERTS_PER_QUAD * FLOATS_PER_VERTEX;
        batchData[i++]=x;   batchData[i++]=y;   batchData[i++]=0; batchData[i++]=0; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchData[i++]=x+w; batchData[i++]=y;   batchData[i++]=1; batchData[i++]=0; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchData[i++]=x+w; batchData[i++]=y+h; batchData[i++]=1; batchData[i++]=1; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchData[i++]=x;   batchData[i++]=y;   batchData[i++]=0; batchData[i++]=0; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchData[i++]=x+w; batchData[i++]=y+h; batchData[i++]=1; batchData[i++]=1; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchData[i++]=x;   batchData[i++]=y+h; batchData[i++]=0; batchData[i++]=1; batchData[i++]=r; batchData[i++]=g; batchData[i++]=b; batchData[i++]=a;
        batchQuadCount++;
    }

    public void beginTextured(int textureId) {
        flush();
        shader.setUniform1i("useTexture", 1);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, textureId);
    }

    public void drawTexturedQuad(float x, float y, float w, float h, float alpha) {
        int i = 0;
        tempVertices[i++]=x;   tempVertices[i++]=y;   tempVertices[i++]=0; tempVertices[i++]=0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y;   tempVertices[i++]=1; tempVertices[i++]=0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y+h; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x;   tempVertices[i++]=y;   tempVertices[i++]=0; tempVertices[i++]=0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y+h; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x;   tempVertices[i++]=y+h; tempVertices[i++]=0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;

        uploadBuffer.clear();
        uploadBuffer.put(tempVertices);
        uploadBuffer.flip();
        glBufferSubData(GL_ARRAY_BUFFER, 0, uploadBuffer);
        glDrawArrays(GL_TRIANGLES, 0, VERTS_PER_QUAD);
    }

    public void drawTexturedRect(int textureId, float x, float y, float w, float h,
                                  float u0, float v0, float u1, float v1, float alpha) {
        flush();
        shader.setUniform1i("useTexture", 1);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, textureId);

        int i = 0;
        tempVertices[i++]=x;   tempVertices[i++]=y;   tempVertices[i++]=u0; tempVertices[i++]=v0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y;   tempVertices[i++]=u1; tempVertices[i++]=v0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y+h; tempVertices[i++]=u1; tempVertices[i++]=v1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x;   tempVertices[i++]=y;   tempVertices[i++]=u0; tempVertices[i++]=v0; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x+w; tempVertices[i++]=y+h; tempVertices[i++]=u1; tempVertices[i++]=v1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;
        tempVertices[i++]=x;   tempVertices[i++]=y+h; tempVertices[i++]=u0; tempVertices[i++]=v1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=1; tempVertices[i++]=alpha;

        uploadBuffer.clear();
        uploadBuffer.put(tempVertices);
        uploadBuffer.flip();
        glBufferSubData(GL_ARRAY_BUFFER, 0, uploadBuffer);
        glDrawArrays(GL_TRIANGLES, 0, VERTS_PER_QUAD);
    }

    public void flush() {
        if (batchQuadCount == 0) return;
        shader.setUniform1i("useTexture", batchHasTexture ? 1 : 0);
        if (batchHasTexture) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, batchTexId);
        }
        uploadBuffer.clear();
        uploadBuffer.put(batchData, 0, batchQuadCount * VERTS_PER_QUAD * FLOATS_PER_VERTEX);
        uploadBuffer.flip();
        glBufferSubData(GL_ARRAY_BUFFER, 0, uploadBuffer);
        glDrawArrays(GL_TRIANGLES, 0, batchQuadCount * VERTS_PER_QUAD);
        batchQuadCount = 0;
        batchHasTexture = false;
    }

    public void beginTexturedBatch(int textureId) {
        flush();
        batchHasTexture = true;
        batchTexId = textureId;
    }

    public void drawTexturedQuadUV(float x, float y, float w, float h,
                                   float u0, float v0, float u1, float v1, float alpha) {
        if (batchQuadCount >= MAX_BATCH_QUADS) flush();
        int i = batchQuadCount * VERTS_PER_QUAD * FLOATS_PER_VERTEX;
        batchData[i++]=x;   batchData[i++]=y;   batchData[i++]=u0; batchData[i++]=v0; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchData[i++]=x+w; batchData[i++]=y;   batchData[i++]=u1; batchData[i++]=v0; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchData[i++]=x+w; batchData[i++]=y+h; batchData[i++]=u1; batchData[i++]=v1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchData[i++]=x;   batchData[i++]=y;   batchData[i++]=u0; batchData[i++]=v0; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchData[i++]=x+w; batchData[i++]=y+h; batchData[i++]=u1; batchData[i++]=v1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchData[i++]=x;   batchData[i++]=y+h; batchData[i++]=u0; batchData[i++]=v1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=1; batchData[i++]=alpha;
        batchQuadCount++;
    }

    public void flushTexturedBatch() {
        flush();
    }

    public void delete() {
        shader.delete();
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
    }
}
