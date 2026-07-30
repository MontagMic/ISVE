package com.voxel.render;

import java.util.Arrays;

class MeshBuilder {
    float[] data = new float[4096];
    int size;

    void addVertex(float x, float y, float z, float u, float v) {
        if (size + 5 > data.length) data = Arrays.copyOf(data, data.length * 2);
        data[size++] = x;
        data[size++] = y;
        data[size++] = z;
        data[size++] = u;
        data[size++] = v;
    }

    void clear() {
        size = 0;
    }

    void trim() {
        if (size < data.length) data = Arrays.copyOf(data, size);
    }

    int vertexCount() {
        return size / 5;
    }
}
