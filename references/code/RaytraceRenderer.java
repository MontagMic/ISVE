package com.voxel.render;

import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import com.voxel.world.BrickMap;
import com.voxel.world.World;
import static com.voxel.world.Constants.*;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL30.GL_RGBA8;
import static org.lwjgl.opengl.GL42.GL_WRITE_ONLY;
import static org.lwjgl.opengl.GL43.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT;
import static org.lwjgl.opengl.GL43.GL_SHADER_STORAGE_BUFFER;

public class RaytraceRenderer {
    private int resultTexId = -1;
    private int blockSsboId = -1;
    private int occupancySsboId = -1;
    private int l1SsboId = -1;
    private int l2SsboId = -1;
    private int quadVao = -1;
    private int quadVbo = -1;
    private int quadEbo = -1;

    private ShaderProgram raytraceShader;
    private ShaderProgram presentShader;

    private int worldSizeX, worldSizeY, worldSizeZ;
    private int worldOffsetX, worldOffsetY, worldOffsetZ;
    private int bricksX, bricksY, bricksZ;
    private int l1SizeX, l1SizeY, l1SizeZ;
    private int l2SizeX, l2SizeY, l2SizeZ;
    private int width = -1, height = -1;

    public void init() {
        raytraceShader = ShaderProgram.compute("/shaders/raytracing.comp");
        presentShader = new ShaderProgram("/shaders/present.vert", "/shaders/present.frag");
        createResultTexture(800, 600);
        createScreenQuad();
    }

    public void buildBrickMap(World world) {
        BrickMap map = new BrickMap(world, com.voxel.world.Settings.renderDistance);
        int occCount = 0;
        for (int v : map.occupancy) if (v != 0) occCount++;
        System.out.println("[RaytraceRenderer] bricks=" + map.bricksX + "x" + map.bricksY + "x" + map.bricksZ
            + " total=" + map.occupancy.length + " occupied=" + occCount);
        if (occCount == 0) {
            System.out.println("[RaytraceRenderer] !! NO occupied bricks !! Check occupancy fill logic");
            // Print first few non-zero block IDs to verify blockIds has data
            for (int i = 0; i < Math.min(100, map.blockIds.length); i++) {
                if (map.blockIds[i] != 0) { System.out.println("[RaytraceRenderer] sample block at idx=" + i + " id=" + map.blockIds[i]); break; }
            }
        }
        worldSizeX = map.sizeX;
        worldSizeY = map.sizeY;
        worldSizeZ = map.sizeZ;
        worldOffsetX = map.offsetX;
        worldOffsetY = map.offsetY;
        worldOffsetZ = map.offsetZ;
        bricksX = map.bricksX;
        bricksY = map.bricksY;
        bricksZ = map.bricksZ;

        ByteBuffer buffer = map.toSsboBuffer();
        buffer.rewind();

        if (blockSsboId == -1) {
            blockSsboId = glGenBuffers();
        }
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, blockSsboId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, buffer, GL_STATIC_DRAW);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, blockSsboId);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);

        ByteBuffer occBuf = map.toOccupancySsboBuffer();
        occBuf.rewind();

        if (occupancySsboId == -1) {
            occupancySsboId = glGenBuffers();
        }
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, occupancySsboId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, occBuf, GL_STATIC_DRAW);

        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 3, occupancySsboId);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);

        l1SizeX = map.l1SizeX;
        l1SizeY = map.l1SizeY;
        l1SizeZ = map.l1SizeZ;
        l2SizeX = map.l2SizeX;
        l2SizeY = map.l2SizeY;
        l2SizeZ = map.l2SizeZ;

        ByteBuffer l1Buf = map.toL1SsboBuffer();
        l1Buf.rewind();
        if (l1SsboId == -1) {
            l1SsboId = glGenBuffers();
        }
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, l1SsboId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, l1Buf, GL_STATIC_DRAW);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 4, l1SsboId);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);

        ByteBuffer l2Buf = map.toL2SsboBuffer();
        l2Buf.rewind();
        if (l2SsboId == -1) {
            l2SsboId = glGenBuffers();
        }
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, l2SsboId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, l2Buf, GL_STATIC_DRAW);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 5, l2SsboId);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
    }

    public void render(float playerX, float playerY, float playerZ,
                       float playerYaw, float playerPitch,
                       float fovDeg, int screenW, int screenH) {
        resizeIfNeeded(screenW, screenH);

        float camBlockX = playerX / BLOCK_SIZE;
        float camBlockY = -playerY / BLOCK_SIZE;
        float camBlockZ = playerZ / BLOCK_SIZE;

        float yaw = playerYaw;
        float pitch = playerPitch;
        float cosPitch = (float)Math.cos(pitch);
        float sinPitch = (float)Math.sin(pitch);
        float cosYaw = (float)Math.cos(yaw);
        float sinYaw = (float)Math.sin(yaw);

        raytraceShader.bind();
        raytraceShader.setUniform3f("camBlockPos", camBlockX, camBlockY, camBlockZ);
        raytraceShader.setUniform3f("camForward", sinYaw * cosPitch, -sinPitch, -cosYaw * cosPitch);
        raytraceShader.setUniform3f("camRight", cosYaw, 0, sinYaw);
        raytraceShader.setUniform3f("camUp", sinYaw * sinPitch, cosPitch, -cosYaw * sinPitch);
        raytraceShader.setUniform3i("worldSize", worldSizeX, worldSizeY, worldSizeZ);
        raytraceShader.setUniform3i("worldOffset", worldOffsetX, worldOffsetY, worldOffsetZ);
        raytraceShader.setUniform3i("bricksSize", bricksX, bricksY, bricksZ);
        raytraceShader.setUniform3i("l1Size", l1SizeX, l1SizeY, l1SizeZ);
        raytraceShader.setUniform3i("l2Size", l2SizeX, l2SizeY, l2SizeZ);
        raytraceShader.setUniform1f("tanHalfFov", (float)Math.tan(Math.toRadians(fovDeg) * 0.5));
        raytraceShader.setUniform1f("aspect", (float)screenW / (float)screenH);

        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, blockSsboId);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 3, occupancySsboId);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 4, l1SsboId);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 5, l2SsboId);

        glBindImageTexture(0, resultTexId, 0, false, 0, GL_WRITE_ONLY, GL_RGBA8);

        int gx = (screenW + 15) / 16;
        int gy = (screenH + 15) / 16;
        glDispatchCompute(gx, gy, 1);
        glMemoryBarrier(GL_SHADER_IMAGE_ACCESS_BARRIER_BIT);

        ShaderProgram.unbind();

        glDisable(GL_DEPTH_TEST);
        presentShader.bind();
        presentShader.setUniform1i("resultTex", 0);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, resultTexId);

        glBindVertexArray(quadVao);
        glDrawElements(GL_TRIANGLES, 6, GL_UNSIGNED_BYTE, 0);
        glBindVertexArray(0);

        ShaderProgram.unbind();
    }

    public void resizeIfNeeded(int w, int h) {
        if (w == width && h == height) return;
        width = w;
        height = h;
        if (resultTexId != -1) glDeleteTextures(resultTexId);
        createResultTexture(w, h);
    }

    public void cleanup() {
        if (resultTexId != -1) glDeleteTextures(resultTexId);
        if (blockSsboId != -1) glDeleteBuffers(blockSsboId);
        if (occupancySsboId != -1) glDeleteBuffers(occupancySsboId);
        if (l1SsboId != -1) glDeleteBuffers(l1SsboId);
        if (l2SsboId != -1) glDeleteBuffers(l2SsboId);
        if (raytraceShader != null) raytraceShader.delete();
        if (presentShader != null) presentShader.delete();
        if (quadVao != -1) glDeleteVertexArrays(quadVao);
        if (quadVbo != -1) glDeleteBuffers(quadVbo);
        if (quadEbo != -1) glDeleteBuffers(quadEbo);
    }

    private void createResultTexture(int w, int h) {
        resultTexId = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, resultTexId);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private void createScreenQuad() {
        float[] verts = {
            -1, -1,  0, 0,
             1, -1,  1, 0,
             1,  1,  1, 1,
            -1,  1,  0, 1,
        };
        byte[] indices = { 0, 1, 2, 0, 2, 3 };

        quadVao = glGenVertexArrays();
        glBindVertexArray(quadVao);

        quadVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, quadVbo);
        var vBuf = BufferUtils.createFloatBuffer(verts.length);
        vBuf.put(verts).flip();
        glBufferData(GL_ARRAY_BUFFER, vBuf, GL_STATIC_DRAW);

        quadEbo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, quadEbo);
        var iBuf = BufferUtils.createByteBuffer(indices.length);
        iBuf.put(indices).flip();
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, iBuf, GL_STATIC_DRAW);

        int stride = 4 * Float.BYTES;
        glVertexAttribPointer(0, 2, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 2L * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
    }
}
