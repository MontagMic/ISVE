package com.voxel.world;

import static com.voxel.world.Constants.BLOCK_SIZE;

public final class Settings {
    public static int renderDistance = 12;
    public static final int GUI_PIXELS = 2;
    public static final float FIELD_OF_VIEW = 60.0f;
    public static final float SENSITIVITY = 0.002f;
    public static float farPlane = renderDistance * 16 * BLOCK_SIZE * 4;

    public static void setRenderDistance(int rd) {
        renderDistance = rd;
        farPlane = rd * 16 * BLOCK_SIZE * 4;
    }

    private Settings() {}
}
