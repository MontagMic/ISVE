package com.voxel.render;

import java.nio.FloatBuffer;
import com.voxel.Metrics;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINES;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static com.voxel.world.Constants.*;
import static com.voxel.world.Settings.FIELD_OF_VIEW;
import static com.voxel.world.Settings.farPlane;

public class Frustum {
    // Processing: NICHT VERÄNDERN
    float px, py, pz;
    float fwdX, fwdY, fwdZ;
    float rightX, rightY, rightZ;
    float upX, upY, upZ;
    float tanHFov, tanVFov;
    float[][] planes = new float[6][4];

    public void update(float camX, float camY, float camZ, float yaw, float pitch, int width, int height) {
        px = camX; py = camY; pz = camZ;

        float fovRad = (float)Math.toRadians(FIELD_OF_VIEW);
        float aspect = (float)width / (float)height;
        tanHFov = (float)Math.tan(fovRad / 2.0f) * aspect;
        tanVFov = (float)Math.tan(fovRad / 2.0f);

        fwdX = (float)Math.sin(yaw) * (float)Math.cos(pitch);
        fwdY = (float)Math.sin(pitch);
        fwdZ = (float)-Math.cos(yaw) * (float)Math.cos(pitch);

        rightX = -fwdZ; rightY = 0; rightZ = fwdX;
        float rLen = (float)Math.sqrt(rightX*rightX + rightZ*rightZ);
        if (rLen > 0) { rightX /= rLen; rightZ /= rLen; }

        upX = (float)-Math.sin(yaw) * (float)Math.sin(pitch);
        upY = (float)Math.cos(pitch);
        upZ = (float)Math.cos(yaw) * (float)Math.sin(pitch);

        float nX, nY, nZ, len;

        // Near
        nX = -fwdX; nY = -fwdY; nZ = -fwdZ;
        planes[0][0] = nX; planes[0][1] = nY; planes[0][2] = nZ;
        planes[0][3] = (fwdX*px + fwdY*py + fwdZ*pz) + NEAR_PLANE;

        // Far
        nX = fwdX; nY = fwdY; nZ = fwdZ;
        planes[1][0] = nX; planes[1][1] = nY; planes[1][2] = nZ;
        planes[1][3] = -(fwdX*px + fwdY*py + fwdZ*pz) - farPlane;

        // Right
        float rEX = fwdX + rightX*tanHFov;
        float rEY = fwdY + rightY*tanHFov;
        float rEZ = fwdZ + rightZ*tanHFov;
        nX = rEY*upZ - rEZ*upY; nY = rEZ*upX - rEX*upZ; nZ = rEX*upY - rEY*upX;
        len = (float)Math.sqrt(nX*nX + nY*nY + nZ*nZ); if(len>0){nX/=len;nY/=len;nZ/=len;}
        planes[2][0] = nX; planes[2][1] = nY; planes[2][2] = nZ;
        planes[2][3] = -(nX*px + nY*py + nZ*pz);

        // Left
        float lEX = fwdX - rightX*tanHFov;
        float lEY = fwdY - rightY*tanHFov;
        float lEZ = fwdZ - rightZ*tanHFov;
        nX = upY*lEZ - upZ*lEY; nY = upZ*lEX - upX*lEZ; nZ = upX*lEY - upY*lEX;
        len = (float)Math.sqrt(nX*nX + nY*nY + nZ*nZ); if(len>0){nX/=len;nY/=len;nZ/=len;}
        planes[3][0] = nX; planes[3][1] = nY; planes[3][2] = nZ;
        planes[3][3] = -(nX*px + nY*py + nZ*pz);

        // Top
        float tEX = fwdX + upX*tanVFov;
        float tEY = fwdY + upY*tanVFov;
        float tEZ = fwdZ + upZ*tanVFov;
        nX = rightY*tEZ - rightZ*tEY; nY = rightZ*tEX - rightX*tEZ; nZ = rightX*tEY - rightY*tEX;
        len = (float)Math.sqrt(nX*nX + nY*nY + nZ*nZ); if(len>0){nX/=len;nY/=len;nZ/=len;}
        planes[4][0] = nX; planes[4][1] = nY; planes[4][2] = nZ;
        planes[4][3] = -(nX*px + nY*py + nZ*pz);

        // Bottom
        float bEX = fwdX - upX*tanVFov;
        float bEY = fwdY - upY*tanVFov;
        float bEZ = fwdZ - upZ*tanVFov;
        nX = bEY*rightZ - bEZ*rightY; nY = bEZ*rightX - bEX*rightZ; nZ = bEX*rightY - bEY*rightX;
        len = (float)Math.sqrt(nX*nX + nY*nY + nZ*nZ); if(len>0){nX/=len;nY/=len;nZ/=len;}
        planes[5][0] = nX; planes[5][1] = nY; planes[5][2] = nZ;
        planes[5][3] = -(nX*px + nY*py + nZ*pz);
    }

    public boolean containsAABB(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        for (int i = 0; i < 6; i++) {
            float a = planes[i][0], b = planes[i][1], c = planes[i][2], d = planes[i][3];
            float ppx = (a >= 0) ? minX : maxX;
            float ppy = (b >= 0) ? minY : maxY;
            float ppz = (c >= 0) ? minZ : maxZ;
            if (a*ppx + b*ppy + c*ppz + d > 0) return false;
        }
        return true;
    }
    // =========================================
    public boolean showViewportLines;
    public FloatBuffer debugProj, debugView;
    private static ShaderProgram lineShader;
    private static int lineVao, lineVbo;
    private static boolean resourcesInitialized;

    private static final int MAX_BOX_FLOATS = 150_000;
    private final float[] boxVerts = new float[MAX_BOX_FLOATS];
    private int boxVertCount;

    private static final float[][] BOX_CORNERS = new float[8][3];
    private static final int[][] LINE_INDICES = {
        {0,1}, {1,2}, {2,3}, {3,0},
        {4,5}, {5,6}, {6,7}, {7,4},
        {0,4}, {1,5}, {2,6}, {3,7}
    };
    private static final float[] LINE_VERTS = new float[72];
    private static int lineVertCount;
    private final float[][] viewportCorners = new float[8][3];

    public void setDebugMatrices(FloatBuffer proj, FloatBuffer view) {
        debugProj = proj;
        debugView = view;
    }

    private static int cubeCornersToVerts(float[][] c) {
        int count = 0;
        for (int i = 0; i < 12; i++) {
            LINE_VERTS[count]   = c[LINE_INDICES[i][0]][0]; LINE_VERTS[count+1] = c[LINE_INDICES[i][0]][1]; LINE_VERTS[count+2] = c[LINE_INDICES[i][0]][2];
            LINE_VERTS[count+3] = c[LINE_INDICES[i][1]][0]; LINE_VERTS[count+4] = c[LINE_INDICES[i][1]][1]; LINE_VERTS[count+5] = c[LINE_INDICES[i][1]][2];
            count += 6;
        }
        return count;
    }

    private void drawLines(float[] verts, int vertCount, FloatBuffer proj, FloatBuffer view, float r, float g, float b, float lineWidth, boolean isWorld) {
        int glBefore = Metrics.glCalls;
        int drawBefore = Metrics.drawCalls;

        int prevProg = getCurrentProgram();
        lineShader.bind();
        lineShader.setUniformMatrix4("uProjection", proj);
        lineShader.setUniformMatrix4("uView", view);
        lineShader.setUniform4f("uColor", r, g, b, 1);
        glLineWidth(lineWidth);
        glBindVertexArray(lineVao);
        glBindBuffer(GL_ARRAY_BUFFER, lineVbo);
        glBufferData(GL_ARRAY_BUFFER, verts, GL_DYNAMIC_DRAW);
        glDrawArrays(GL_LINES, 0, vertCount);
        glBindVertexArray(0);
        glUseProgram(prevProg);

        if (isWorld) {
            Metrics.debugBoxGlCalls += Metrics.glCalls - glBefore;
            Metrics.debugBoxDrawCalls += Metrics.drawCalls - drawBefore;
        } else {
            Metrics.debugViewportGlCalls += Metrics.glCalls - glBefore;
            Metrics.debugViewportDrawCalls += Metrics.drawCalls - drawBefore;
        }
    }

    public void drawBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float r, float g, float b) {
        initLineResources();

        BOX_CORNERS[0][0] = minX; BOX_CORNERS[0][1] = minY; BOX_CORNERS[0][2] = minZ;
        BOX_CORNERS[1][0] = maxX; BOX_CORNERS[1][1] = minY; BOX_CORNERS[1][2] = minZ;
        BOX_CORNERS[2][0] = maxX; BOX_CORNERS[2][1] = maxY; BOX_CORNERS[2][2] = minZ;
        BOX_CORNERS[3][0] = minX; BOX_CORNERS[3][1] = maxY; BOX_CORNERS[3][2] = minZ;
        BOX_CORNERS[4][0] = minX; BOX_CORNERS[4][1] = minY; BOX_CORNERS[4][2] = maxZ;
        BOX_CORNERS[5][0] = maxX; BOX_CORNERS[5][1] = minY; BOX_CORNERS[5][2] = maxZ;
        BOX_CORNERS[6][0] = maxX; BOX_CORNERS[6][1] = maxY; BOX_CORNERS[6][2] = maxZ;
        BOX_CORNERS[7][0] = minX; BOX_CORNERS[7][1] = maxY; BOX_CORNERS[7][2] = maxZ;

        int pos = boxVertCount;
        for (int i = 0; i < 12; i++) {
            boxVerts[pos]   = BOX_CORNERS[LINE_INDICES[i][0]][0]; boxVerts[pos+1] = BOX_CORNERS[LINE_INDICES[i][0]][1]; boxVerts[pos+2] = BOX_CORNERS[LINE_INDICES[i][0]][2];
            boxVerts[pos+3] = BOX_CORNERS[LINE_INDICES[i][1]][0]; boxVerts[pos+4] = BOX_CORNERS[LINE_INDICES[i][1]][1]; boxVerts[pos+5] = BOX_CORNERS[LINE_INDICES[i][1]][2];
            pos += 6;
        }
        boxVertCount = pos;
    }

    public void flushBoxes() {
        if (boxVertCount == 0) return;
        initLineResources();

        int glBefore = Metrics.glCalls;
        int drawBefore = Metrics.drawCalls;

        int prevProg = getCurrentProgram();
        lineShader.bind();
        lineShader.setUniformMatrix4("uProjection", debugProj);
        lineShader.setUniformMatrix4("uView", debugView);
        lineShader.setUniform4f("uColor", 1, 0, 0, 1);
        glLineWidth(3);
        glBindVertexArray(lineVao);
        glBindBuffer(GL_ARRAY_BUFFER, lineVbo);
        glBufferData(GL_ARRAY_BUFFER, boxVerts, GL_DYNAMIC_DRAW);
        glDrawArrays(GL_LINES, 0, boxVertCount / 3);
        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glUseProgram(prevProg);

        Metrics.debugBoxGlCalls += Metrics.glCalls - glBefore;
        Metrics.debugBoxDrawCalls += Metrics.drawCalls - drawBefore;

        boxVertCount = 0;
    }

    private static void initLineResources() {
        if (resourcesInitialized) return;
        resourcesInitialized = true;

        lineShader = new ShaderProgram("/shaders/line.vert", "/shaders/line.frag");

        lineVao = glGenVertexArrays();
        glBindVertexArray(lineVao);
        lineVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, lineVbo);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0);
        glEnableVertexAttribArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    public void drawViewportLines(FloatBuffer projMatrix, FloatBuffer viewMatrix) {
        if (!showViewportLines) return;
        initLineResources();

        float debugDist = 500;
        float nW = tanVFov * NEAR_PLANE;
        float nH = tanHFov * NEAR_PLANE;
        float fW = tanVFov * debugDist;
        float fH = tanHFov * debugDist;

        viewportCorners[0][0] = px + fwdX * NEAR_PLANE - rightX * nH + upX * nW;
        viewportCorners[0][1] = py + fwdY * NEAR_PLANE - rightY * nH + upY * nW;
        viewportCorners[0][2] = pz + fwdZ * NEAR_PLANE - rightZ * nH + upZ * nW;
        viewportCorners[1][0] = px + fwdX * NEAR_PLANE + rightX * nH + upX * nW;
        viewportCorners[1][1] = py + fwdY * NEAR_PLANE + rightY * nH + upY * nW;
        viewportCorners[1][2] = pz + fwdZ * NEAR_PLANE + rightZ * nH + upZ * nW;
        viewportCorners[2][0] = px + fwdX * NEAR_PLANE + rightX * nH - upX * nW;
        viewportCorners[2][1] = py + fwdY * NEAR_PLANE + rightY * nH - upY * nW;
        viewportCorners[2][2] = pz + fwdZ * NEAR_PLANE + rightZ * nH - upZ * nW;
        viewportCorners[3][0] = px + fwdX * NEAR_PLANE - rightX * nH - upX * nW;
        viewportCorners[3][1] = py + fwdY * NEAR_PLANE - rightY * nH - upY * nW;
        viewportCorners[3][2] = pz + fwdZ * NEAR_PLANE - rightZ * nH - upZ * nW;
        viewportCorners[4][0] = px + fwdX * debugDist - rightX * fH + upX * fW;
        viewportCorners[4][1] = py + fwdY * debugDist - rightY * fH + upY * fW;
        viewportCorners[4][2] = pz + fwdZ * debugDist - rightZ * fH + upZ * fW;
        viewportCorners[5][0] = px + fwdX * debugDist + rightX * fH + upX * fW;
        viewportCorners[5][1] = py + fwdY * debugDist + rightY * fH + upY * fW;
        viewportCorners[5][2] = pz + fwdZ * debugDist + rightZ * fH + upZ * fW;
        viewportCorners[6][0] = px + fwdX * debugDist + rightX * fH - upX * fW;
        viewportCorners[6][1] = py + fwdY * debugDist + rightY * fH - upY * fW;
        viewportCorners[6][2] = pz + fwdZ * debugDist + rightZ * fH - upZ * fW;
        viewportCorners[7][0] = px + fwdX * debugDist - rightX * fH - upX * fW;
        viewportCorners[7][1] = py + fwdY * debugDist - rightY * fH - upY * fW;
        viewportCorners[7][2] = pz + fwdZ * debugDist - rightZ * fH - upZ * fW;

        lineVertCount = cubeCornersToVerts(viewportCorners);
        drawLines(LINE_VERTS, lineVertCount, projMatrix, viewMatrix, 0, 1, 0, 2, false);
    }

    public static void cleanup() {
        if (lineShader != null) lineShader.delete();
        if (lineVao != 0) glDeleteVertexArrays(lineVao);
        if (lineVbo != 0) glDeleteBuffers(lineVbo);
        lineShader = null;
        lineVao = 0;
        lineVbo = 0;
        resourcesInitialized = false;
    }
}
