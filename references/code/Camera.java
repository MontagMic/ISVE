package com.voxel;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import static com.voxel.world.Constants.*;
import static com.voxel.world.Settings.SENSITIVITY;
import static com.voxel.world.Settings.farPlane;
import com.voxel.render.Matrix4;

class Camera {
    private final FloatBuffer viewBuffer = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer projectionBuffer = BufferUtils.createFloatBuffer(16);
    private float lastCamX, lastCamY, lastCamZ;
    private float lastYaw, lastPitch;
    private boolean viewDirty = true;
    private int lastWidth = -1, lastHeight = -1;
    private float lastFov = -1;
    private boolean projDirty = true;
    final double[] mouseXBuffer = new double[1];
    final double[] mouseYBuffer = new double[1];
    private final Matrix4 viewMat = new Matrix4();
    private final Matrix4 projMat = new Matrix4();
    boolean ignoreMouse;
    // Processing: NICHT VERÄNDERN
    float playerX, playerY = -200, playerZ;
    float playerYaw, playerPitch;
    float camX, camY = -200, camZ;
    float camYaw, camPitch;
    double lastMouseX, lastMouseY;
    boolean wPressed, aPressed, sPressed, dPressed, spacePressed, shiftPressed;
    boolean freeCam;

    void handleInput(float dt) {
        float speed = 440.0f * dt;
        if (freeCam) speed *= 3.0f;

        float currentYaw = freeCam ? camYaw : playerYaw;

        float moveX = 0, moveY = 0, moveZ = 0;
        if (wPressed) { moveX += (float)Math.sin(currentYaw) * speed; moveZ -= (float)Math.cos(currentYaw) * speed; }
        if (sPressed) { moveX -= (float)Math.sin(currentYaw) * speed; moveZ += (float)Math.cos(currentYaw) * speed; }
        if (aPressed) { moveX -= (float)Math.cos(currentYaw) * speed; moveZ -= (float)Math.sin(currentYaw) * speed; }
        if (dPressed) { moveX += (float)Math.cos(currentYaw) * speed; moveZ += (float)Math.sin(currentYaw) * speed; }
        if (spacePressed) moveY -= speed;
        if (shiftPressed) moveY += speed;

        if (freeCam) {
            camX += moveX; camY += moveY; camZ += moveZ;
        } else {
            playerX += moveX; playerY += moveY; playerZ += moveZ;
            camX = playerX; camY = playerY; camZ = playerZ;
            camYaw = playerYaw; camPitch = playerPitch;
        }

        if (!ignoreMouse) {
            double dx = mouseXBuffer[0] - lastMouseX;
            double dy = mouseYBuffer[0] - lastMouseY;
            lastMouseX = mouseXBuffer[0];
            lastMouseY = mouseYBuffer[0];

            if (freeCam) {
                camYaw += (float)(dx * SENSITIVITY);
                camPitch += (float)(dy * SENSITIVITY);
                float limit = (float)Math.PI / 2.0f - 0.01f;
                camPitch = Math.max(-limit, Math.min(limit, camPitch));
            } else {
                playerYaw += (float)(dx * SENSITIVITY);
                playerPitch += (float)(dy * SENSITIVITY);
                float limit = (float)Math.PI / 2.0f - 0.01f;
                playerPitch = Math.max(-limit, Math.min(limit, playerPitch));
                camYaw = playerYaw;
                camPitch = playerPitch;
            }
        } else {
            ignoreMouse = false;
        }
        // =========================================
    }

    void syncFromPlayer() {
        camX = playerX; camY = playerY; camZ = playerZ;
        camYaw = playerYaw; camPitch = playerPitch;
    }

    FloatBuffer getViewMatrix() {
        if (viewDirty || camX != lastCamX || camY != lastCamY || camZ != lastCamZ ||
            camYaw != lastYaw || camPitch != lastPitch) {
            lastCamX = camX; lastCamY = camY; lastCamZ = camZ;
            lastYaw = camYaw; lastPitch = camPitch;
            viewDirty = false;

            float fwdX = (float)(Math.sin(camYaw) * Math.cos(camPitch));
            float fwdY = (float)Math.sin(camPitch);
            float fwdZ = (float)(-Math.cos(camYaw) * Math.cos(camPitch));

            viewMat.identity();
            viewMat.lookAt(camX, camY, camZ, camX + fwdX, camY + fwdY, camZ + fwdZ, 0, 1, 0);
            viewMat.putInto(viewBuffer);
        }
        return viewBuffer;
    }

    FloatBuffer getProjectionMatrix(int width, int height, float fieldOfViewDegrees) {
        if (projDirty || width != lastWidth || height != lastHeight || fieldOfViewDegrees != lastFov) {
            lastWidth = width; lastHeight = height; lastFov = fieldOfViewDegrees;
            projDirty = false;
            float fovY = (float)Math.toRadians(fieldOfViewDegrees);
            float aspect = (float)width / (float)height;
            Matrix4.makePerspective(projMat, fovY, aspect, NEAR_PLANE, farPlane);
            projMat.putInto(projectionBuffer);
        }
        return projectionBuffer;
    }
}
