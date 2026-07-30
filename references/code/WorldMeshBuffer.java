package com.voxel.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import com.voxel.world.Chunk;
import com.voxel.world.World;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL40.GL_DRAW_INDIRECT_BUFFER;
import static org.lwjgl.opengl.GL43.GL_SHADER_STORAGE_BUFFER;
import static org.lwjgl.opengl.GL43.GL_COMMAND_BARRIER_BIT;
import static org.lwjgl.opengl.GL43.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT;

public class WorldMeshBuffer {
    private int vaoId = -1;
    private int vboId = -1;
    private int ssboId = -1;
    private int drawCmdBufferId = -1;
    private int sectionCount;

    private Section[] sections;
    private int[] sectionVertexOffset;
    private int[] sectionVertexCount;

    private boolean uploaded = false;
    private boolean cullingDirty = true;
    private float lastCullX, lastCullY, lastCullZ, lastCullYaw, lastCullPitch;

    public static final int SSBO_BINDING = 0;
    public static final int DRAW_COMMAND_BINDING = 1;
    public static final int SECTION_DATA_SIZE = 32;
    public static final int DRAW_COMMAND_SIZE = 16;

    public void collectAndUpload(World world) {
        if (uploaded) return;

        Chunk[] chunkArray = world.chunkArray;
        if (chunkArray == null || chunkArray.length == 0) return;

        int totalSections = 0;
        for (Chunk c : chunkArray) {
            totalSections += c.sections.length;
        }

        sections = new Section[totalSections];
        sectionVertexOffset = new int[totalSections];
        sectionVertexCount = new int[totalSections];

        int totalVerts = 0;
        int index = 0;
        for (Chunk c : chunkArray) {
            for (Section s : c.sections) {
                MeshBuilder mb = s.pendingMesh;
                if (mb != null && mb.vertexCount() > 0) {
                    sectionVertexOffset[index] = totalVerts;
                    sectionVertexCount[index] = mb.vertexCount();
                    totalVerts += mb.vertexCount();
                    sections[index] = s;
                } else {
                    sectionVertexCount[index] = 0;
                    sections[index] = s;
                }
                index++;
            }
        }

        if (totalVerts == 0) return;
        sectionCount = index;

        FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(totalVerts * 5);
        ByteBuffer storageBufferData = BufferUtils.createByteBuffer(index * SECTION_DATA_SIZE);

for (int i = 0; i < index; i++) {
            if (sectionVertexCount[i] == 0) continue;
            MeshBuilder meshBuilder = sections[i].pendingMesh;
            if (meshBuilder == null) continue;

            floatBuffer.put(meshBuilder.data, 0, sectionVertexCount[i] * 5);

            sections[i].meshOffset = sectionVertexOffset[i];
            sections[i].meshVertexCount = sectionVertexCount[i];
            sections[i].pendingMesh = null;
        }
        floatBuffer.flip();

        for (int i = 0; i < index; i++) {
            Section s = sections[i];
            storageBufferData.putFloat(s.minX);
            storageBufferData.putFloat(s.minY);
            storageBufferData.putFloat(s.minZ);
            storageBufferData.putFloat(sectionVertexOffset[i]);
            storageBufferData.putFloat(s.maxX);
            storageBufferData.putFloat(s.maxY);
            storageBufferData.putFloat(s.maxZ);
            storageBufferData.putFloat(sectionVertexCount[i]);
        }
        storageBufferData.flip();

        vaoId = glGenVertexArrays();
        glBindVertexArray(vaoId);

        vboId = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vboId);
        glBufferData(GL_ARRAY_BUFFER, floatBuffer, GL_STATIC_DRAW);

        int stride = 5 * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);

        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 3L * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);

        ssboId = glGenBuffers();
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, ssboId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, storageBufferData, GL_STATIC_DRAW);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, SSBO_BINDING, ssboId);

        drawCmdBufferId = glGenBuffers();
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, drawCmdBufferId);
        glBufferData(GL_SHADER_STORAGE_BUFFER, (long) index * DRAW_COMMAND_SIZE, GL_DYNAMIC_DRAW);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, DRAW_COMMAND_BINDING, drawCmdBufferId);

        uploaded = true;
        cullingDirty = true;
    }

    public void dispatchCulling(ShaderProgram cullingShader, FloatBuffer viewProjection) {
        if (!uploaded) return;

        cullingShader.bind();
        cullingShader.setUniformMatrix4("viewProjection", viewProjection);

        int workGroupCount = (sectionCount + 255) / 256;
        glDispatchCompute(workGroupCount, 1, 1);
        glMemoryBarrier(GL_COMMAND_BARRIER_BIT | GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT);
    }

    public void drawIndirect() {
        if (!uploaded) return;

        glBindVertexArray(vaoId);
        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, drawCmdBufferId);

        glMultiDrawArraysIndirect(GL_TRIANGLES, 0, sectionCount, DRAW_COMMAND_SIZE);

        glBindBuffer(GL_DRAW_INDIRECT_BUFFER, 0);
        glBindVertexArray(0);
    }

    public void drawDebugBoxes(Frustum frustum) {
        if (!uploaded || !frustum.showViewportLines) return;

        for (int i = 0; i < sections.length; i++) {
            if (sectionVertexCount[i] == 0) continue;
            Section s = sections[i];
            if (!frustum.containsAABB(s.minX, s.minY, s.minZ, s.maxX, s.maxY, s.maxZ)) {
                frustum.drawBox(s.minX, s.minY, s.minZ, s.maxX, s.maxY, s.maxZ, 1, 0, 0);
            }
        }
    }

    public void delete() {
        if (vaoId != -1) glDeleteVertexArrays(vaoId);
        if (vboId != -1) glDeleteBuffers(vboId);
        if (ssboId != -1) glDeleteBuffers(ssboId);
        if (drawCmdBufferId != -1) glDeleteBuffers(drawCmdBufferId);
        vaoId = -1;
        vboId = -1;
        ssboId = -1;
        drawCmdBufferId = -1;
        uploaded = false;
    }

    public boolean isUploaded() {
        return uploaded;
    }

    public boolean needsCulling(float px, float py, float pz, float yaw, float pitch) {
        if (cullingDirty || px != lastCullX || py != lastCullY || pz != lastCullZ
                || yaw != lastCullYaw || pitch != lastCullPitch) {
            lastCullX = px;
            lastCullY = py;
            lastCullZ = pz;
            lastCullYaw = yaw;
            lastCullPitch = pitch;
            cullingDirty = false;
            return true;
        }
        return false;
    }


    public int getSectionCount() {
        return sectionCount;
    }

    public int getTotalVertices() {
        int total = 0;
        for (int i = 0; i < sectionCount; i++) total += sectionVertexCount[i];
        return total;
    }

    public int getVisibleSections() {
        int count = 0;
        for (int i = 0; i < sectionCount; i++) {
            if (sectionVertexCount[i] > 0) count++;
        }
        return count;
    }
}
