package com.voxel;

import java.nio.LongBuffer;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.ARBTimerQuery.*;

public class Metrics {
    public static int drawCalls;
    public static int glCalls;
    public static int debugBoxGlCalls;
    public static int debugBoxDrawCalls;
    public static int debugViewportGlCalls;
    public static int debugViewportDrawCalls;
    public static int renderWorldGlCalls;
    public static int renderWorldDrawCalls;
    public static long cpuTimeNs;
    public static long gpuTimeNs;
    public static long frameTimeNs;

    public static long geometryPassGpuNs;
    public static long lightingPassGpuNs;
    public static long computePassCpuNs;
    public static int totalVertices;
    public static int visibleSections;
    public static int totalSections;

    private static long frameStartNs;

    private static boolean gpuAvailable;
    private static final LongBuffer queryBuffer = BufferUtils.createLongBuffer(1);

    private static final int SLOTS = 3;
    private static int writeIndex;
    private static int frameCount;
    private static final int[] geomQueries = new int[SLOTS];
    private static final int[] lightQueries = new int[SLOTS];

    public static void init() {
        try {
            for (int i = 0; i < SLOTS; i++) {
                geomQueries[i] = glGenQueries();
                lightQueries[i] = glGenQueries();
            }
            gpuAvailable = true;
        } catch (Exception e) {
            gpuAvailable = false;
        }
    }

    public static void beginFrame() {
        frameStartNs = System.nanoTime();
        drawCalls = 0;
        glCalls = 0;
        debugBoxGlCalls = 0;
        debugBoxDrawCalls = 0;
        debugViewportGlCalls = 0;
        debugViewportDrawCalls = 0;
        renderWorldGlCalls = 0;
        renderWorldDrawCalls = 0;
        cpuTimeNs = 0;
        computePassCpuNs = 0;

        if (gpuAvailable && frameCount >= 2) {
            int readSlot = (writeIndex + 1) % SLOTS;

            if (glGetQueryObjecti(geomQueries[readSlot], GL_QUERY_RESULT_AVAILABLE) == GL_TRUE) {
                glGetQueryObjectui64v(geomQueries[readSlot], GL_QUERY_RESULT, queryBuffer);
                geometryPassGpuNs = queryBuffer.get(0);
                queryBuffer.rewind();
            }

            if (glGetQueryObjecti(lightQueries[readSlot], GL_QUERY_RESULT_AVAILABLE) == GL_TRUE) {
                glGetQueryObjectui64v(lightQueries[readSlot], GL_QUERY_RESULT, queryBuffer);
                lightingPassGpuNs = queryBuffer.get(0);
                queryBuffer.rewind();
            }

            gpuTimeNs = geometryPassGpuNs + lightingPassGpuNs;
        }
    }

    public static void beginGeometryPass() {
        if (gpuAvailable) glBeginQuery(GL_TIME_ELAPSED, geomQueries[writeIndex]);
    }

    public static void endGeometryPass() {
        if (gpuAvailable) glEndQuery(GL_TIME_ELAPSED);
    }

    public static void beginLightingPass() {
        if (gpuAvailable) glBeginQuery(GL_TIME_ELAPSED, lightQueries[writeIndex]);
    }

    public static void endLightingPass() {
        if (gpuAvailable) glEndQuery(GL_TIME_ELAPSED);
    }

    public static void endFrame() {
        frameTimeNs = System.nanoTime() - frameStartNs;
        if (gpuAvailable) {
            writeIndex = (writeIndex + 1) % SLOTS;
            frameCount++;
        }
    }
}
