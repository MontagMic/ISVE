package com.voxel.world;

import com.voxel.render.Section;
import static com.voxel.world.Constants.*;

public class Chunk {
    // Processing: NICHT VERÄNDERN
    int chunkWidth = 16;
    int chunkDepth = 16;
    int chunkHeight = 64;
    BlockPalette blockPalette;
    public int chunkX, chunkZ;
    public World parentWorld;
    
    public Section[] sections;

    Chunk(int chunkX, int chunkZ, World parentWorld, Noise noise) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.parentWorld = parentWorld;
        int volume = chunkWidth * chunkHeight * chunkDepth;
        blockPalette = new BlockPalette(volume, new int[]{AIR});
        
        int numSections = chunkHeight / SECTION_HEIGHT;
        sections = new Section[numSections];
        for (int i = 0; i < numSections; i++) {
            sections[i] = new Section(this, i);
        }

        generate(noise);
    }

    void generate(Noise noise) {
        for (int x = 0; x < chunkWidth; x++) {
            for (int z = 0; z < chunkDepth; z++) {
                float noiseVal = noise.noise((chunkX * chunkWidth + x) * 0.05f, (chunkZ * chunkDepth + z) * 0.05f);
                int h = (int)(noiseVal * chunkHeight);
                for (int y = 0; y < chunkHeight; y++) {
                    int id = (y < h) ? GRASS : AIR;
                    int index = y * chunkWidth * chunkDepth + z * chunkWidth + x;
                    blockPalette.set(index, id);
                }
            }
        }
    }

    public void buildAllSectionMeshes() {
        for (Section s : sections) {
            s.buildMesh();
        }
    }

    public int getHighestBlock(int x, int z) {
        for (int y = chunkHeight - 1; y >= 0; y--) {
            int index = y * chunkWidth * chunkDepth + z * chunkWidth + x;
            if (blockPalette.get(index) != AIR) return y;
        }
        return 0;
    }

    boolean isLocalAir(int x, int y, int z) {
        if (x < 0 || x >= chunkWidth || y < 0 || y >= chunkHeight || z < 0 || z >= chunkDepth) return true;
        int index = y * chunkWidth * chunkDepth + z * chunkWidth + x;
        return blockPalette.get(index) == AIR;
    }

    public int getBlock(int x, int y, int z) {
        int index = y * chunkWidth * chunkDepth + z * chunkWidth + x;
        return blockPalette.get(index);
    }

    public void getUVs(int id, float[] out) {
        float padding = 0.005f;
        float col = id;
        out[0] = (col / ATLAS_COLUMNS) + padding;
        out[1] = ((col + 1) / ATLAS_COLUMNS) - padding;
        out[2] = 0.0f + padding;
        out[3] = 1.0f - padding;
    }
    // ==========================================
}
