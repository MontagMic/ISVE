package com.voxel.world;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.BufferUtils;

public class BrickMap {
    public final int sizeX, sizeY, sizeZ;
    public final int offsetX, offsetY, offsetZ;
    public final int[] blockIds;
    public final int bricksX, bricksY, bricksZ;
    public final int[] occupancy;
    public final int l1SizeX, l1SizeY, l1SizeZ;
    public final int l2SizeX, l2SizeY, l2SizeZ;
    public final int[] occL1;
    public final int[] occL2;

    public BrickMap(World world, int radius) {
        int chunksPerAxis = radius * 2 + 1;
        sizeX = chunksPerAxis * 16;
        sizeY = 128;
        sizeZ = chunksPerAxis * 16;
        offsetX = radius * 16;
        offsetY = 32;
        offsetZ = radius * 16;

        blockIds = new int[sizeX * sizeY * sizeZ];

        bricksX = (sizeX + 3) / 4;
        bricksY = (sizeY + 3) / 4;
        bricksZ = (sizeZ + 3) / 4;
        occupancy = new int[bricksX * bricksY * bricksZ];

        int brickOffX = offsetX / 4;
        int brickOffZ = offsetZ / 4;

        l1SizeX = (bricksX + 7) / 8;
        l1SizeY = (bricksY + 7) / 8;
        l1SizeZ = (bricksZ + 7) / 8;
        l2SizeX = (l1SizeX + 7) / 8;
        l2SizeY = (l1SizeY + 7) / 8;
        l2SizeZ = (l1SizeZ + 7) / 8;

        occL1 = new int[l1SizeX * l1SizeY * l1SizeZ];
        occL2 = new int[l2SizeX * l2SizeY * l2SizeZ];

        if (world.chunkArray == null) return;

        for (Chunk chunk : world.chunkArray) {
            int baseX = chunk.chunkX * 16 + offsetX;
            int baseZ = chunk.chunkZ * 16 + offsetZ;
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 64; y++) {
                    for (int z = 0; z < 16; z++) {
                        int id = chunk.getBlock(x, y, z);
                        int idx = (baseX + x) + y * sizeX + (baseZ + z) * sizeX * sizeY;
                        blockIds[idx] = id;
                        if (id != 0) {
                            int bx = (baseX + x) / 4;
                            int by = y / 4;
                            int bz = (baseZ + z) / 4;
                            int bIdx = bx + by * bricksX + bz * bricksX * bricksY;
                            occupancy[bIdx] = 1;
                        }
                    }
                }
            }
        }

        // Build L1 occupancy from bricks
        for (int lx = 0; lx < l1SizeX; lx++) {
            for (int ly = 0; ly < l1SizeY; ly++) {
                for (int lz = 0; lz < l1SizeZ; lz++) {
                    int occupied = 0;
                    outer:
                    for (int bdx = 0; bdx < 8; bdx++) {
                        int offBx = lx * 8 + bdx + brickOffX;
                        for (int bdy = 0; bdy < 8; bdy++) {
                            int offBy = ly * 8 + bdy;
                            for (int bdz = 0; bdz < 8; bdz++) {
                                int offBz = lz * 8 + bdz + brickOffZ;
                                if (offBx >= 0 && offBx < bricksX && offBy >= 0 && offBy < bricksY && offBz >= 0 && offBz < bricksZ) {
                                    int brickIdx = offBx + offBy * bricksX + offBz * bricksX * bricksY;
                                    if (occupancy[brickIdx] != 0) {
                                        occupied = 1;
                                        break outer;
                                    }
                                }
                            }
                        }
                    }
                    occL1[lx + ly * l1SizeX + lz * l1SizeX * l1SizeY] = occupied;
                }
            }
        }

        // Build L2 occupancy from L1
        for (int lx = 0; lx < l2SizeX; lx++) {
            for (int ly = 0; ly < l2SizeY; ly++) {
                for (int lz = 0; lz < l2SizeZ; lz++) {
                    int occupied = 0;
                    outer:
                    for (int bdx = 0; bdx < 8; bdx++) {
                        int l1x = lx * 8 + bdx;
                        for (int bdy = 0; bdy < 8; bdy++) {
                            int l1y = ly * 8 + bdy;
                            for (int bdz = 0; bdz < 8; bdz++) {
                                int l1z = lz * 8 + bdz;
                                if (l1x >= 0 && l1x < l1SizeX && l1y >= 0 && l1y < l1SizeY && l1z >= 0 && l1z < l1SizeZ) {
                                    int l1Idx = l1x + l1y * l1SizeX + l1z * l1SizeX * l1SizeY;
                                    if (occL1[l1Idx] != 0) {
                                        occupied = 1;
                                        break outer;
                                    }
                                }
                            }
                        }
                    }
                    occL2[lx + ly * l2SizeX + lz * l2SizeX * l2SizeY] = occupied;
                }
            }
        }
    }

    public ByteBuffer toSsboBuffer() {
        ByteBuffer buf = BufferUtils.createByteBuffer(blockIds.length * 4);
        IntBuffer ibuf = buf.asIntBuffer();
        ibuf.put(blockIds);
        return buf;
    }

    public ByteBuffer toOccupancySsboBuffer() {
        ByteBuffer buf = BufferUtils.createByteBuffer(occupancy.length * 4);
        IntBuffer ibuf = buf.asIntBuffer();
        ibuf.put(occupancy);
        return buf;
    }

    public ByteBuffer toL1SsboBuffer() {
        ByteBuffer buf = BufferUtils.createByteBuffer(occL1.length * 4);
        IntBuffer ibuf = buf.asIntBuffer();
        ibuf.put(occL1);
        return buf;
    }

    public ByteBuffer toL2SsboBuffer() {
        ByteBuffer buf = BufferUtils.createByteBuffer(occL2.length * 4);
        IntBuffer ibuf = buf.asIntBuffer();
        ibuf.put(occL2);
        return buf;
    }
}
