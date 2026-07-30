package com.voxel;

import java.awt.Color;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import static com.voxel.world.Constants.*;
import static com.voxel.world.Settings.GUI_PIXELS;
import static com.voxel.world.Settings.renderDistance;
import com.voxel.world.World;
import com.voxel.render.Frustum;
import com.voxel.Colors.ColoredSegment;
import com.voxel.render.GlyphStore;
import com.voxel.render.GlyphStore.GlyphData;
import com.voxel.render.QuadRenderer;

class DebugOverlay {
    private static QuadRenderer quadRenderer;
    private static GlyphStore glyphStore;

    // ── Colors ────────────────────────────────────────────────
    private static final String MINECRAFT_VERSION = "Classic 0.30";
    private static final float BACKGROUND_ALPHA = com.voxel.world.Constants.BACKGROUND_ALPHA;

    private static final Color X = Colors.MINECRAFT_RED;
    private static final Color Y = Colors.MINECRAFT_GREEN;
    private static final Color Z = Colors.MINECRAFT_AQUA;
    private static final Color LABEL = Colors.MINECRAFT_DARK_GRAY;
    private static final Color CHAT = Colors.MINECRAFT_GRAY;

    private static final Color TITLE_COLOR = Colors.MINECRAFT_GOLD;
    private static final Color VERSION_COLOR = Colors.MINECRAFT_GREEN;
    private static final Color RENDER_DISTANCE_LABEL = Colors.MINECRAFT_GOLD;
    private static final Color RENDER_DISTANCE_VAL = Colors.MINECRAFT_AQUA;

    private static final Color FACING_LABEL = Colors.MINECRAFT_DARK_GREEN;
    private static final Color FACING_VAL = Colors.MINECRAFT_AQUA;

    private static final Color RIGHT_COLUMN_LABEL = Colors.MINECRAFT_GOLD;
    private static final Color RIGHT_COLUMN_VALUE = Colors.MINECRAFT_AQUA;

    private static final Color PERFORMANCE_LABEL = Colors.MINECRAFT_DARK_BLUE;
    private static final Color PERFORMANCE_VAL = Colors.MINECRAFT_YELLOW;
    private static final Color PERFORMANCE_GOOD = Colors.MINECRAFT_GREEN;
    private static final Color PERFORMANCE_OK = Colors.MINECRAFT_YELLOW;
    private static final Color PERFORMANCE_BAD = Colors.MINECRAFT_RED;

    // ── Pre-allocated segment pool ────────────────────────────
    private static final int POOL_SIZE = 64;
    private static final ColoredSegment[] pool = new ColoredSegment[POOL_SIZE];
    private static int poolIndex;
    private static final ArrayList<ColoredSegment> reusableList = new ArrayList<>(8);

    // ── Pre-allocated coord segments ──────────────────────────
    private static final ColoredSegment[] coordSegs = new ColoredSegment[6];

    // ── State ─────────────────────────────────────────────────
    private static int previousYawTenths = Integer.MIN_VALUE;
    private static int previousPitchTenths = Integer.MIN_VALUE;
    private static String previousFacingText = "";
    private static String previousRotationText = "";
    private static int previousMessageCount = -1;
    private static int previousChatMegabyawTenthses = -1;
    private static int previousDisplayWidth = -1, previousDisplayHeight = -1;
    private static int snapshotGlCalls;
    private static int snapshotDrawCalls;

    // ── Cached system properties (set once in init) ───────────
    private static String cachedJavaVersion;
    private static String cachedOsArch;
    private static String cachedOsName;
    private static String cachedCpuName;
    private static String cachedGpuString;
    private static String cachedRenderDistStr;
    private static List<java.lang.management.GarbageCollectorMXBean> cachedGcBeans;

    // ── Two-pass rendering: background batch + glyph queue ────
    private static final int MAX_GLYPHS = 2048;
    private static final float[] glyphX = new float[MAX_GLYPHS];
    private static final float[] glyphY = new float[MAX_GLYPHS];
    private static final float[] glyphW = new float[MAX_GLYPHS];
    private static final float[] glyphH = new float[MAX_GLYPHS];
    private static final float[] glyphU0 = new float[MAX_GLYPHS];
    private static final float[] glyphV0 = new float[MAX_GLYPHS];
    private static final float[] glyphU1 = new float[MAX_GLYPHS];
    private static final float[] glyphV1 = new float[MAX_GLYPHS];
    private static final float[] glyphA = new float[MAX_GLYPHS];
    private static final int[] glyphPage = new int[MAX_GLYPHS];
    private static int glyphCount;

    // ── Throttle: time-based rebuild every 150ms ──────────────
    private static long throttleNanos = 150_000_000L;
    private static long lastRebuildNanos;
    private static int cachedBackgroundCount;
    private static final float[] cachedBackgroundX = new float[64];
    private static final float[] cachedBackgroundY = new float[64];
    private static final float[] cachedBackgroundWidth = new float[64];
    private static final float[] cachedBackgroundHeight = new float[64];
    private static int cachedGlyphCount;
    private static final float[] cachedGlyphX = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphY = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphW = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphH = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphU0 = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphV0 = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphU1 = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphV1 = new float[MAX_GLYPHS];
    private static final float[] cachedGlyphA = new float[MAX_GLYPHS];
    private static final int[] cachedGlyphPage = new int[MAX_GLYPHS];

    // ── Accumulators (per-frame metrics, averaged over throttle interval) ──
    private static long accumulatedFrameTimeNs;
    private static long accumulatedCpuTimeNs;
    private static long accumulatedGpuTimeNs;
    private static long accumulatedGeometryNs;
    private static long accumulatedLightingNs;
    private static long accumulatedComputeNs;
    private static long accumulatedDrawCalls;
    private static long accumulatedGlCalls;
    private static long accumulatedWorldGlCalls;
    private static long accumulatedWorldDrawCalls;
    private static long accumulatedDebugGlCalls;
    private static long accumulatedDebugDrawCalls;
    private static int accumulatedFrameCount;

    // ── Reusable StringBuilder for formatting ──────────────────
    private static final StringBuilder formatBuilder = new StringBuilder(64);

    // ── Segment pool helpers ──────────────────────────────────

    private static ColoredSegment segment(String text, Color color) {
        if (poolIndex >= POOL_SIZE) {
            poolIndex = 0;
        }
        ColoredSegment s = pool[poolIndex];
        if (s == null) {
            s = new ColoredSegment("", null);
            pool[poolIndex] = s;
        }
        s.set(text, color);
        poolIndex++;
        return s;
    }

    private static List<ColoredSegment> segments2(String t1, Color c1, String t2, Color c2) {
        reusableList.clear();
        reusableList.add(segment(t1, c1));
        reusableList.add(segment(t2, c2));
        return reusableList;
    }

    private static List<ColoredSegment> segments3(String t1, Color c1, String t2, Color c2, String t3, Color c3) {
        reusableList.clear();
        reusableList.add(segment(t1, c1));
        reusableList.add(segment(t2, c2));
        reusableList.add(segment(t3, c3));
        return reusableList;
    }

    // ── Helpers ───────────────────────────────────────────────

    private static String getCpuName() {
        String cpu = System.getenv("PROCESSOR_IDENTIFIER");
        if (cpu != null && !cpu.isEmpty()) return cpu;
        try {
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/proc/cpuinfo"))) {
                if (line.startsWith("model name")) {
                    return line.substring(line.indexOf(':') + 2).strip();
                }
            }
        } catch (Exception e) {}
        return System.getProperty("os.arch") + " (" + Runtime.getRuntime().availableProcessors() + " cores)";
    }

    private static String facingDirection(float yaw) {
        float deg = (float)Math.toDegrees(yaw) % 360;
        if (deg < 0) deg += 360;
        if (deg < 22.5) return "North";
        if (deg < 67.5) return "Northeast";
        if (deg < 112.5) return "East";
        if (deg < 157.5) return "Southeast";
        if (deg < 202.5) return "South";
        if (deg < 247.5) return "Southwest";
        if (deg < 292.5) return "West";
        if (deg < 337.5) return "Northwest";
        return "North";
    }

    private static String towardsDirection(float yaw) {
        float deg = (float)Math.toDegrees(yaw) % 360;
        if (deg < 0) deg += 360;
        if (deg < 22.5) return "-Z";
        if (deg < 67.5) return "-Z / +X";
        if (deg < 112.5) return "+X";
        if (deg < 157.5) return "+X / +Z";
        if (deg < 202.5) return "+Z";
        if (deg < 247.5) return "+Z / -X";
        if (deg < 292.5) return "-X";
        if (deg < 337.5) return "-X / -Z";
        return "-Z";
    }

    private static void formatFloatTwoDecimals(float v) {
        int abs = Math.round(Math.abs(v) * 100);
        int whole = abs / 100;
        int frac = abs % 100;
        if (v < 0) formatBuilder.append('-');
        formatBuilder.append(whole).append('.');
        if (frac < 10) formatBuilder.append('0');
        formatBuilder.append(frac);
    }

    private static void fmtSecs(long ms) {
        int sec = (int)(ms / 1000);
        int dec = (int)(ms % 1000) / 10;
        formatBuilder.append(sec).append('.');
        if (dec < 10) formatBuilder.append('0');
        formatBuilder.append(dec).append('s');
    }

    private static void appendInt(int v) {
        formatBuilder.append(v);
    }

    private static void appendMilliseconds(long ns) {
        long milli = ns / 1_000_000;
        long micro = (ns % 1_000_000) / 10_000;
        formatBuilder.append(milli).append('.');
        if (micro < 10) formatBuilder.append('0');
        formatBuilder.append(micro).append("ms");
    }

    private static void appendFloatOneDecimal(float v) {
        int whole = Math.round(Math.abs(v) * 10);
        int w = whole / 10;
        int f = whole % 10;
        if (v < 0) formatBuilder.append('-');
        formatBuilder.append(w).append('.').append(f);
    }

    // ── Background + queue helpers ────────────────────────────

    private static int backgroundCount;

    private static float queueText(String text, Color color, float fontSize,
                                   float x, float y, float s, float alpha) {
        if (text.isEmpty()) return 0;
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            GlyphData gd = glyphStore.get(text.charAt(i), fontSize, color);
            float gw = gd.width() * s;
            float gh = gd.height() * s;
            int index = glyphCount;
            glyphX[index] = cx;
            glyphY[index] = y;
            glyphW[index] = gw;
            glyphH[index] = gh;
            glyphU0[index] = gd.uv().u0();
            glyphV0[index] = gd.uv().v0();
            glyphU1[index] = gd.uv().u1();
            glyphV1[index] = gd.uv().v1();
            glyphA[index] = alpha;
            glyphPage[index] = gd.uv().page();
            glyphCount++;
            cx += gw;
        }
        return cx - x;
    }

    private static float queueMultiText(List<ColoredSegment> segs, float fontSize,
                                        float x, float y, float s, float alpha) {
        float cx = x;
        for (ColoredSegment seg : segs) {
            cx += queueText(seg.text, seg.color, fontSize, cx, y, s, alpha);
        }
        return cx - x;
    }

    private static float getMultiWidth(List<ColoredSegment> segs, float fontSize) {
        float w = 0;
        for (ColoredSegment seg : segs) {
            for (int i = 0; i < seg.text.length(); i++) {
                w += glyphStore.get(seg.text.charAt(i), fontSize, seg.color).width();
            }
        }
        return w;
    }

    private static void drawBackground(String text, Color color, float fontSize,
                           float x, float y, float s) {
        float w = queueText(text, color, fontSize, x, y, s, 1.0f);
        float h = glyphStore.getCellHeight(fontSize) * s;
        quadRenderer.drawRect(x, y, w, h, 0, 0, 0, BACKGROUND_ALPHA);
        if (backgroundCount < 64) { cachedBackgroundX[backgroundCount] = x; cachedBackgroundY[backgroundCount] = y; cachedBackgroundWidth[backgroundCount] = w; cachedBackgroundHeight[backgroundCount] = h; backgroundCount++; }
    }

    private static float drawBackgroundMulti(List<ColoredSegment> segs, float fontSize,
                                 float x, float y, float s) {
        return drawBackgroundMulti(segs, fontSize, x, y, s, false);
    }

    private static float drawBackgroundMulti(List<ColoredSegment> segs, float fontSize,
                                 float x, float y, float s, boolean alignRight) {
        float bgX;
        if (alignRight) {
            float totalW = getMultiWidth(segs, fontSize) * s;
            bgX = x - 10 - totalW;
        } else {
            bgX = x;
        }
        float w = queueMultiText(segs, fontSize, bgX, y, s, 1.0f);
        float h = glyphStore.getCellHeight(fontSize) * s;
        quadRenderer.drawRect(bgX, y, w, h, 0, 0, 0, BACKGROUND_ALPHA);
        if (backgroundCount < 64) { cachedBackgroundX[backgroundCount] = bgX; cachedBackgroundY[backgroundCount] = y; cachedBackgroundWidth[backgroundCount] = w; cachedBackgroundHeight[backgroundCount] = h; backgroundCount++; }
        return w;
    }

    private static void drawCachedBackgrounds() {
        for (int i = 0; i < cachedBackgroundCount; i++) {
            quadRenderer.drawRect(cachedBackgroundX[i], cachedBackgroundY[i], cachedBackgroundWidth[i], cachedBackgroundHeight[i], 0, 0, 0, BACKGROUND_ALPHA);
        }
    }

    private static void drawCachedGlyphs() {
        if (cachedGlyphCount == 0) return;
        int lastPage = -1;
        for (int i = 0; i < cachedGlyphCount; i++) {
            if (cachedGlyphPage[i] != lastPage) {
                if (lastPage >= 0) quadRenderer.flushTexturedBatch();
                quadRenderer.beginTexturedBatch(glyphStore.getPageTextureId(cachedGlyphPage[i]));
                lastPage = cachedGlyphPage[i];
            }
            quadRenderer.drawTexturedQuadUV(cachedGlyphX[i], cachedGlyphY[i], cachedGlyphW[i], cachedGlyphH[i],
                cachedGlyphU0[i], cachedGlyphV0[i], cachedGlyphU1[i], cachedGlyphV1[i], cachedGlyphA[i]);
        }
        quadRenderer.flushTexturedBatch();
    }

    // ── Coord segment helper (reuses coordSegs array) ─────────

    private static List<ColoredSegment> coordSegments(String prefix, String xVal, String yVal, String zVal) {
        coordSegs[0].set(prefix, LABEL);
        coordSegs[1].set("X: " + xVal, X);
        coordSegs[2].set(" / ", LABEL);
        coordSegs[3].set("Y: " + yVal, Y);
        coordSegs[4].set(" / ", LABEL);
        coordSegs[5].set("Z: " + zVal, Z);
        reusableList.clear();
        for (int i = 0; i < 6; i++) reusableList.add(coordSegs[i]);
        return reusableList;
    }

    // ── Init + Render ─────────────────────────────────────────

    static void init(QuadRenderer quadRenderer, GlyphStore glyphStore) {
        DebugOverlay.quadRenderer = quadRenderer;
        DebugOverlay.glyphStore = glyphStore;

        for (int i = 0; i < POOL_SIZE; i++) pool[i] = new ColoredSegment("", null);
        for (int i = 0; i < 6; i++) coordSegs[i] = new ColoredSegment("", null);

        cachedJavaVersion = System.getProperty("java.version");
        cachedOsArch = System.getProperty("os.arch");
        cachedOsName = System.getProperty("os.name");
        cachedCpuName = getCpuName();
        cachedGpuString = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)
            + " (OpenGL " + org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION) + ")";
        cachedRenderDistStr = String.valueOf(renderDistance);
        cachedGcBeans = ManagementFactory.getGarbageCollectorMXBeans();
    }

    static void render(float width, float height, float fps, World world, Camera cam, ChatSystem chat, Frustum frustum) {
        snapshotGlCalls = Metrics.glCalls;
        snapshotDrawCalls = Metrics.drawCalls;
        quadRenderer.beginFrame(width, height);

        long now = System.nanoTime();
        boolean rebuild = (now - lastRebuildNanos >= throttleNanos);

        // ── Accumulate per-frame metrics (every frame) ──
        accumulatedFrameTimeNs += Metrics.frameTimeNs;
        accumulatedCpuTimeNs += Metrics.cpuTimeNs;
        accumulatedGpuTimeNs += Metrics.gpuTimeNs;
        accumulatedGeometryNs += Metrics.geometryPassGpuNs;
        accumulatedLightingNs += Metrics.lightingPassGpuNs;
        accumulatedComputeNs += Metrics.computePassCpuNs;
        accumulatedDrawCalls += snapshotDrawCalls;
        accumulatedGlCalls += snapshotGlCalls;
        accumulatedWorldGlCalls += Metrics.renderWorldGlCalls;
        accumulatedWorldDrawCalls += Metrics.renderWorldDrawCalls;
        accumulatedDebugGlCalls += Metrics.debugBoxGlCalls + Metrics.debugViewportGlCalls;
        accumulatedDebugDrawCalls += Metrics.debugBoxDrawCalls + Metrics.debugViewportDrawCalls;
        accumulatedFrameCount++;

        if (!rebuild) {
            drawCachedBackgrounds();
            quadRenderer.flush();
            drawCachedGlyphs();
            return;
        }
        lastRebuildNanos = now;
        int frameCount = accumulatedFrameCount > 0 ? accumulatedFrameCount : 1;

        int fontSize = 9 * GUI_PIXELS;
        float s = 1.0f;
        float leftX = 10;
        float yOffset = 10;
        float lineGap = glyphStore.getCellHeight(fontSize) * s;
        glyphCount = 0;
        poolIndex = 0;
        backgroundCount = 0;

        // ── Phase 1: Backgrounds (batched) ───────────────────

        // ── Identität ────────────────────────────────────────
        drawBackgroundMulti(segments2("Minecraft ", TITLE_COLOR, MINECRAFT_VERSION, VERSION_COLOR),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        formatBuilder.setLength(0);
        formatBuilder.append("FPS: ").append(Math.round(fps));
        drawBackground(formatBuilder.toString(), fps >= 60 ? Color.GREEN : fps >= 30 ? Color.YELLOW : Color.RED,
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        drawBackgroundMulti(segments2("Render Distance: ", RENDER_DISTANCE_LABEL, cachedRenderDistStr, RENDER_DISTANCE_VAL),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        // ── Position ─────────────────────────────────────────
        float cx = cam.camX / BLOCK_SIZE;
        float cy = -cam.camY / BLOCK_SIZE;
        float cz = cam.camZ / BLOCK_SIZE;
        formatBuilder.setLength(0); formatFloatTwoDecimals(cx); String xStr = formatBuilder.toString();
        formatBuilder.setLength(0); formatFloatTwoDecimals(cy); String yStr = formatBuilder.toString();
        formatBuilder.setLength(0); formatFloatTwoDecimals(cz); String zStr = formatBuilder.toString();
        drawBackgroundMulti(coordSegments("XYZ: ", xStr, yStr, zStr), fontSize, leftX, yOffset, s); yOffset += lineGap;

        int bx = (int)Math.floor(cx);
        int by = (int)Math.floor(cy);
        int bz = (int)Math.floor(cz);
        drawBackgroundMulti(coordSegments("Block: ", String.valueOf(bx), String.valueOf(by), String.valueOf(bz)),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        drawBackgroundMulti(coordSegments("Chunk: ", String.valueOf(bx >> 4), String.valueOf(by >> 4), String.valueOf(bz >> 4)),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        drawBackgroundMulti(coordSegments("Chunk Relative: ", String.valueOf(bx & 15), String.valueOf(by & 15), String.valueOf(bz & 15)),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        float yawDeg = (float)Math.toDegrees(cam.camYaw) % 360;
        if (yawDeg < 0) yawDeg += 360;
        float pitchDeg = (float)Math.toDegrees(cam.camPitch);
        int yawTenths = Math.round(yawDeg * 10);
        int pitchTenths = Math.round(pitchDeg * 10);
        if (yawTenths != previousYawTenths || pitchTenths != previousPitchTenths) {
            previousYawTenths = yawTenths;
            previousPitchTenths = pitchTenths;
            formatBuilder.setLength(0);
            formatBuilder.append(facingDirection(cam.camYaw)).append(" (Towards: ").append(towardsDirection(cam.camYaw)).append(')');
            previousFacingText = formatBuilder.toString();
            formatBuilder.setLength(0);
            appendFloatOneDecimal(yawDeg);
            formatBuilder.append('\u00B0').append(" / ");
            appendFloatOneDecimal(pitchDeg);
            formatBuilder.append('\u00B0');
            previousRotationText = formatBuilder.toString();
        }
        drawBackgroundMulti(segments2("Facing: ", FACING_LABEL, previousFacingText, FACING_VAL),
            fontSize, leftX, yOffset, s); yOffset += lineGap;
        drawBackgroundMulti(segments2("Rotation: ", FACING_LABEL, previousRotationText, FACING_VAL),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        // ── Debug Toggles ────────────────────────────────────
        drawBackgroundMulti(segments2("Freecam [F]: ", FACING_LABEL,
            cam.freeCam ? "ON" : "OFF", cam.freeCam ? Colors.MINECRAFT_GREEN : Colors.MINECRAFT_RED),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        drawBackgroundMulti(segments2("Frustum Debug [F3+U]: ", FACING_LABEL,
            frustum.showViewportLines ? "ON" : "OFF", frustum.showViewportLines ? Colors.MINECRAFT_GREEN : Colors.MINECRAFT_RED),
            fontSize, leftX, yOffset, s); yOffset += lineGap;

        // ── Timing ───────────────────────────────────────────
        {
            long avg = accumulatedFrameTimeNs / frameCount;
            Color c = avg < 16_666_667 ? PERFORMANCE_GOOD : avg < 33_333_333 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Frame Time: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            long avg = accumulatedCpuTimeNs / frameCount;
            Color c = avg < 10_000_000 ? PERFORMANCE_GOOD : avg < 20_000_000 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("CPU Time: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            long avg = accumulatedGpuTimeNs / frameCount;
            Color c = avg < 10_000_000 ? PERFORMANCE_GOOD : avg < 20_000_000 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("GPU Time: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            long avg = accumulatedGeometryNs / frameCount;
            Color c = avg < 5_000_000 ? PERFORMANCE_GOOD : avg < 10_000_000 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Geometry Pass: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            long avg = accumulatedLightingNs / frameCount;
            Color c = avg < 2_000_000 ? PERFORMANCE_GOOD : avg < 5_000_000 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Lighting Pass: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            long avg = accumulatedComputeNs / frameCount;
            Color c = avg < 500_000 ? PERFORMANCE_GOOD : avg < 2_000_000 ? PERFORMANCE_OK : PERFORMANCE_BAD;
            formatBuilder.setLength(0); appendMilliseconds(avg);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Compute Pass: ", PERFORMANCE_LABEL, val, c), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }

        // ── Draw Calls ───────────────────────────────────────
        {
            formatBuilder.setLength(0); appendInt((int)(accumulatedDrawCalls / frameCount));
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Draw Calls: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            formatBuilder.setLength(0); appendInt((int)(accumulatedGlCalls / frameCount));
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("GL Calls: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            int avgGl = (int)((accumulatedWorldGlCalls - accumulatedDebugGlCalls) / frameCount);
            int avgDraw = (int)((accumulatedWorldDrawCalls - accumulatedDebugDrawCalls) / frameCount);
            formatBuilder.setLength(0);
            appendInt(avgGl); formatBuilder.append(" GL / "); appendInt(avgDraw); formatBuilder.append(" Draw");
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("World Calls: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            int avgGl = (int)(accumulatedDebugGlCalls / frameCount);
            int avgDraw = (int)(accumulatedDebugDrawCalls / frameCount);
            formatBuilder.setLength(0);
            appendInt(avgGl); formatBuilder.append(" GL / "); appendInt(avgDraw); formatBuilder.append(" Draw");
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Debug Calls: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }

        // ── Szene ────────────────────────────────────────────
        {
            formatBuilder.setLength(0); appendInt(Metrics.visibleSections); formatBuilder.append(" / "); appendInt(Metrics.totalSections);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Sections: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            formatBuilder.setLength(0); appendInt(Metrics.totalVertices);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Vertices: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }
        {
            formatBuilder.setLength(0); appendInt(Metrics.totalVertices / 3);
            String val = formatBuilder.toString();
            drawBackgroundMulti(segments2("Triangles: ", PERFORMANCE_LABEL, val, PERFORMANCE_VAL), fontSize, leftX, yOffset, s); yOffset += lineGap;
        }

        // ── Right column ─────────────────────────────────────
        yOffset = 10;

        drawBackgroundMulti(segments2("Java Version: ", RIGHT_COLUMN_LABEL, cachedJavaVersion + " (" + cachedOsArch + ")", RIGHT_COLUMN_VALUE),
            fontSize, width, yOffset, s, true); yOffset += lineGap;

        drawBackgroundMulti(segments2("OS: ", RIGHT_COLUMN_LABEL, cachedOsName, RIGHT_COLUMN_VALUE),
            fontSize, width, yOffset, s, true); yOffset += lineGap;

        drawBackgroundMulti(segments2("CPU: ", RIGHT_COLUMN_LABEL, cachedCpuName + " (" + Runtime.getRuntime().availableProcessors() + " cores)", RIGHT_COLUMN_VALUE),
            fontSize, width, yOffset, s, true); yOffset += lineGap;

        drawBackgroundMulti(segments2("GPU: ", RIGHT_COLUMN_LABEL, cachedGpuString, RIGHT_COLUMN_VALUE),
            fontSize, width, yOffset, s, true); yOffset += lineGap;

        {
            int dw = (int)width;
            int dh = (int)height;
            if (dw != previousDisplayWidth || dh != previousDisplayHeight) {
                previousDisplayWidth = dw;
                previousDisplayHeight = dh;
            }
            drawBackgroundMulti(segments2("Display: ", RIGHT_COLUMN_LABEL, dw + "x" + dh, RIGHT_COLUMN_VALUE),
                fontSize, width, yOffset, s, true); yOffset += lineGap;
        }

        {
            Runtime rt = Runtime.getRuntime();
            long max = rt.maxMemory();
            long used = rt.totalMemory() - rt.freeMemory();
            int usedMB = (int)(used / BYTES_PER_MB);
            int maxMB = (int)(max / BYTES_PER_MB);
            int pct = max > 0 ? (int)(used * 100 / max) : 0;
            Color pctColor = pct >= 80 ? Colors.MINECRAFT_RED : pct >= 50 ? Colors.MINECRAFT_YELLOW : Colors.MINECRAFT_GREEN;
            drawBackgroundMulti(segments3("Memory Usage: ", RIGHT_COLUMN_LABEL, pct + "%", pctColor, " " + usedMB + "/" + maxMB + " MB", Colors.MINECRAFT_GRAY),
                fontSize, width, yOffset, s, true); yOffset += lineGap;
        }

        {
            Runtime rt = Runtime.getRuntime();
            long total = rt.totalMemory();
            long max = rt.maxMemory();
            int totalMB = (int)(total / BYTES_PER_MB);
            int pct = max > 0 ? (int)(total * 100 / max) : 0;
            formatBuilder.setLength(0); formatBuilder.append(pct).append("% ").append(totalMB).append("MB");
            String heapVal = formatBuilder.toString();
            drawBackgroundMulti(segments2("Heap: ", RIGHT_COLUMN_LABEL, heapVal, RIGHT_COLUMN_VALUE),
                fontSize, width, yOffset, s, true); yOffset += lineGap;
        }

        {
            long gcCount = 0;
            long gcTime = 0;
            for (var bean : cachedGcBeans) {
                gcCount += bean.getCollectionCount();
                gcTime += bean.getCollectionTime();
            }
            formatBuilder.setLength(0); formatBuilder.append(gcCount).append(" collections, "); fmtSecs(gcTime);
            String gcVal = formatBuilder.toString();
            drawBackgroundMulti(segments2("Garbage Collector: ", RIGHT_COLUMN_LABEL, gcVal, RIGHT_COLUMN_VALUE),
                fontSize, width, yOffset, s, true); yOffset += lineGap;
        }

        {
            int msgCount = chat.getMessageCount();
            int chatMB = (int)(chat.getUsedMemory() / BYTES_PER_MB);
            if (msgCount != previousMessageCount || chatMB != previousChatMegabyawTenthses) {
                previousMessageCount = msgCount;
                previousChatMegabyawTenthses = chatMB;
            }
            formatBuilder.setLength(0); formatBuilder.append("Chat: ").append(msgCount).append(" msgs / ").append(chatMB).append(" MB");
            String chatText = formatBuilder.toString();
            drawBackgroundMulti(segments2("", CHAT, chatText, CHAT), fontSize, width, yOffset, s, true);
        }

        // Reset accumulators for next interval
        accumulatedFrameTimeNs = 0;
        accumulatedCpuTimeNs = 0;
        accumulatedGpuTimeNs = 0;
        accumulatedGeometryNs = 0;
        accumulatedLightingNs = 0;
        accumulatedComputeNs = 0;
        accumulatedDrawCalls = 0;
        accumulatedGlCalls = 0;
        accumulatedWorldGlCalls = 0;
        accumulatedWorldDrawCalls = 0;
        accumulatedDebugGlCalls = 0;
        accumulatedDebugDrawCalls = 0;
        accumulatedFrameCount = 0;

        // ── Phase 2: Flush backgrounds, batch-draw all glyphs ─
        quadRenderer.flush();

        // Cache BG rects
        cachedBackgroundCount = backgroundCount;
        // Cache glyph queue
        cachedGlyphCount = glyphCount;
        System.arraycopy(glyphX, 0, cachedGlyphX, 0, glyphCount);
        System.arraycopy(glyphY, 0, cachedGlyphY, 0, glyphCount);
        System.arraycopy(glyphW, 0, cachedGlyphW, 0, glyphCount);
        System.arraycopy(glyphH, 0, cachedGlyphH, 0, glyphCount);
        System.arraycopy(glyphU0, 0, cachedGlyphU0, 0, glyphCount);
        System.arraycopy(glyphV0, 0, cachedGlyphV0, 0, glyphCount);
        System.arraycopy(glyphU1, 0, cachedGlyphU1, 0, glyphCount);
        System.arraycopy(glyphV1, 0, cachedGlyphV1, 0, glyphCount);
        System.arraycopy(glyphA, 0, cachedGlyphA, 0, glyphCount);
        System.arraycopy(glyphPage, 0, cachedGlyphPage, 0, glyphCount);

        if (glyphCount > 0) {
            int lastPage = -1;
            for (int i = 0; i < glyphCount; i++) {
                if (glyphPage[i] != lastPage) {
                    if (lastPage >= 0) quadRenderer.flushTexturedBatch();
                    quadRenderer.beginTexturedBatch(glyphStore.getPageTextureId(glyphPage[i]));
                    lastPage = glyphPage[i];
                }
                quadRenderer.drawTexturedQuadUV(glyphX[i], glyphY[i], glyphW[i], glyphH[i],
                    glyphU0[i], glyphV0[i], glyphU1[i], glyphV1[i], glyphA[i]);
            }
            quadRenderer.flushTexturedBatch();
        }
    }

    static void cleanup() {
        if (glyphStore != null) glyphStore.delete();
    }
}
