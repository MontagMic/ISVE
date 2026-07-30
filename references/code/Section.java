package com.voxel.render;

import com.voxel.world.Chunk;
import static com.voxel.world.Constants.*;
import com.voxel.block.BlockModel;
import com.voxel.block.BlockModelRegistry;
import java.util.Map;

public class Section {
    // Processing: NICHT VERÄNDERN
    public Chunk parentChunk;
    public int sectionIndex;

    public float minX, minY, minZ, maxX, maxY, maxZ;

    // Java-spezifisch: MeshBuilder statt PShape (Regel 8)
    volatile MeshBuilder pendingMesh;
    private final float[] uvBuffer = new float[4];

    // Java-spezifisch: Giant-VBO (Regel 8)
    public int meshOffset;
    public int meshVertexCount;

    public Section(Chunk parent, int index) {
        this.parentChunk = parent;
        this.sectionIndex = index;
        int baseY = sectionIndex * SECTION_HEIGHT;
        this.minX = (parent.chunkX * 16) * BLOCK_SIZE;
        this.maxX = (parent.chunkX * 16 + 16) * BLOCK_SIZE;
        this.minZ = (parent.chunkZ * 16) * BLOCK_SIZE;
        this.maxZ = (parent.chunkZ * 16 + 16) * BLOCK_SIZE;
        this.maxY = -baseY * BLOCK_SIZE;
        this.minY = -(baseY + SECTION_HEIGHT) * BLOCK_SIZE;
    }

    public void buildMesh() {
        // Java-spezifisch: MeshBuilder statt PShape
        MeshBuilder mb = new MeshBuilder();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < SECTION_HEIGHT; y++) {
                    int globalY = sectionIndex * SECTION_HEIGHT + y;
                    int block = parentChunk.getBlock(x, globalY, z);
                    if (block != AIR) {
                        addBlockToShape(mb, x, globalY, z, block);
                    }
                }
            }
        }

        pendingMesh = mb;
    }

    private void addFace(MeshBuilder mb,
        float x1, float y1, float z1, float u1, float v1,
        float x2, float y2, float z2, float u2, float v2,
        float x3, float y3, float z3, float u3, float v3,
        float x4, float y4, float z4, float u4, float v4) {
        mb.addVertex(x1, y1, z1, u1, v1);
        mb.addVertex(x2, y2, z2, u2, v2);
        mb.addVertex(x3, y3, z3, u3, v3);

        mb.addVertex(x1, y1, z1, u1, v1);
        mb.addVertex(x3, y3, z3, u3, v3);
        mb.addVertex(x4, y4, z4, u4, v4);
    }

    void addBlockToShape(MeshBuilder mb, int x, int y, int z, int type) {
        BlockModel model = BlockModelRegistry.get(type);
        if (model == null) return;

        float bx = (parentChunk.chunkX * 16 + x) * BLOCK_SIZE;
        float by = -y * BLOCK_SIZE;
        float bz = (parentChunk.chunkZ * 16 + z) * BLOCK_SIZE;
        float s = BLOCK_SIZE / 2.0f;

        int worldX = parentChunk.chunkX * 16 + x;
        int worldZ = parentChunk.chunkZ * 16 + z;

        for (BlockModel.ModelElement elem : model.elements) {
            for (Map.Entry<Integer, BlockModel.ModelFace> entry : elem.faces.entrySet()) {
                int dir = entry.getKey();
                BlockModel.ModelFace face = entry.getValue();

                if (face.cull != -1 && !isAdjacentAir(worldX, y, worldZ, face.cull)) continue;

                int textureId = model.textures.get(face.texture);
                parentChunk.getUVs(textureId, uvBuffer);
                addModelFace(mb, dir,
                    bx, by, bz, s,
                    elem.from[0], elem.from[1], elem.from[2],
                    elem.toPos[0], elem.toPos[1], elem.toPos[2],
                    uvBuffer[0], uvBuffer[1], uvBuffer[2], uvBuffer[3]);
            }
        }
    }

    private boolean isAdjacentAir(int wx, int wy, int wz, int dir) {
        return switch (dir) {
            case BlockModel.DIRECTION_UP -> parentChunk.parentWorld.isAir(wx, wy + 1, wz);
            case BlockModel.DIRECTION_DOWN -> wy != 0 && parentChunk.parentWorld.isAir(wx, wy - 1, wz);
            case BlockModel.DIRECTION_EAST -> parentChunk.parentWorld.isAirLoaded(wx + 1, wy, wz);
            case BlockModel.DIRECTION_WEST -> parentChunk.parentWorld.isAirLoaded(wx - 1, wy, wz);
            case BlockModel.DIRECTION_NORTH -> parentChunk.parentWorld.isAirLoaded(wx, wy, wz - 1);
            case BlockModel.DIRECTION_SOUTH -> parentChunk.parentWorld.isAirLoaded(wx, wy, wz + 1);
            default -> true;
        };
    }

    private void addModelFace(MeshBuilder mb, int direction,
                              float bx, float by, float bz, float s,
                              int fromX, int fromY, int fromZ,
                              int toX, int toY, int toZ,
                              float u0, float u1, float v0, float v1) {
        float sx = s / 8.0f;
        float fx = bx + (fromX - 8) * sx;
        float fy = by + (fromY - 8) * sx;
        float fz = bz + (fromZ - 8) * sx;
        float tx = bx + (toX - 8) * sx;
        float ty = by + (toY - 8) * sx;
        float tz = bz + (toZ - 8) * sx;

        switch (direction) {
            case BlockModel.DIRECTION_SOUTH -> addFace(mb,
                fx, fy, tz, u0, v0,
                tx, fy, tz, u1, v0,
                tx, ty, tz, u1, v1,
                fx, ty, tz, u0, v1);
            case BlockModel.DIRECTION_NORTH -> addFace(mb,
                tx, fy, fz, u0, v0,
                fx, fy, fz, u1, v0,
                fx, ty, fz, u1, v1,
                tx, ty, fz, u0, v1);
            case BlockModel.DIRECTION_WEST -> addFace(mb,
                fx, fy, fz, u0, v0,
                fx, fy, tz, u1, v0,
                fx, ty, tz, u1, v1,
                fx, ty, fz, u0, v1);
            case BlockModel.DIRECTION_EAST -> addFace(mb,
                tx, fy, tz, u0, v0,
                tx, fy, fz, u1, v0,
                tx, ty, fz, u1, v1,
                tx, ty, tz, u0, v1);
            case BlockModel.DIRECTION_UP -> addFace(mb,
                fx, fy, tz, u0, v0,
                tx, fy, tz, u1, v0,
                tx, fy, fz, u1, v1,
                fx, fy, fz, u0, v1);
            case BlockModel.DIRECTION_DOWN -> addFace(mb,
                fx, ty, tz, u0, v1,
                tx, ty, tz, u1, v1,
                tx, ty, fz, u1, v0,
                fx, ty, fz, u0, v0);
        }
    }
    // =========================================
}
