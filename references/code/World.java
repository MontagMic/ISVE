package com.voxel.world;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import com.voxel.render.WorldMeshBuffer;

public class World {
    // Processing: NICHT VERÄNDERN
    ConcurrentHashMap<Integer, ConcurrentHashMap<Integer, Chunk>> chunks = new ConcurrentHashMap<>();
    public Chunk[] chunkArray;
    Noise noise;

    private final ExecutorService pool;

    public World() {
        noise = new Noise(42);
        pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
    }
    
    public Chunk getChunk(int cx, int cz) {
        ConcurrentHashMap<Integer, Chunk> inner = chunks.get(cx);
        return inner != null ? inner.get(cz) : null;
    }
    
    public void generateChunksAround(int centerCX, int centerCZ, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerCX + dx;
                int cz = centerCZ + dz;
                ConcurrentHashMap<Integer, Chunk> inner = chunks.computeIfAbsent(cx, k -> new ConcurrentHashMap<>());
                if (!inner.containsKey(cz)) {
                    final int fcx = cx;
                    final int fcz = cz;
                    pool.submit(() -> {
                        inner.put(fcz, new Chunk(fcx, fcz, this, noise));
                    });
                }
            }
        }

        pool.shutdown();
        try {
            pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        chunkArray = chunks.values().stream()
                .flatMap(inner -> inner.values().stream())
                .toArray(Chunk[]::new);
    }
    
    public void buildAllMeshes() {
        for (Chunk c : chunkArray) {
            c.buildAllSectionMeshes();
        }
    }

    public boolean isChunkLoaded(int worldX, int worldZ) {
        return getChunk(Math.floorDiv(worldX, 16), Math.floorDiv(worldZ, 16)) != null;
    }

    public boolean isAir(int worldX, int worldY, int worldZ) {
        if (worldY < 0 || worldY >= 64) return true;
        
        int chunkX = Math.floorDiv(worldX, 16);
        int chunkZ = Math.floorDiv(worldZ, 16);
        int localX = worldX - chunkX * 16;
        int localZ = worldZ - chunkZ * 16;
        
        Chunk c = getChunk(chunkX, chunkZ);
        if (c == null) return true;
        return c.isLocalAir(localX, worldY, localZ);
    }

    public boolean isAirLoaded(int worldX, int worldY, int worldZ) {
        if (worldY < 0 || worldY >= 64) return true;
        int chunkX = Math.floorDiv(worldX, 16);
        int chunkZ = Math.floorDiv(worldZ, 16);
        Chunk c = getChunk(chunkX, chunkZ);
        if (c == null) return false;
        int localX = worldX - chunkX * 16;
        int localZ = worldZ - chunkZ * 16;
        return c.isLocalAir(localX, worldY, localZ);
    }
    // ==========================================

    private final WorldMeshBuffer meshBuffer = new WorldMeshBuffer();

    public WorldMeshBuffer getMeshBuffer() {
        return meshBuffer;
    }

    public void cleanup() {
        pool.shutdown();
        meshBuffer.delete();
        chunks.clear();
    }
}
