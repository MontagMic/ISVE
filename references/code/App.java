package com.voxel;

import java.nio.FloatBuffer;
import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
import com.voxel.world.World;
import com.voxel.world.Chunk;
import static com.voxel.world.Constants.*;
import static com.voxel.world.Settings.FIELD_OF_VIEW;
import static com.voxel.world.Settings.renderDistance;
import static com.voxel.world.Settings.farPlane;
import com.voxel.render.ShaderProgram;
import com.voxel.render.TextureAtlas;
import com.voxel.render.QuadRenderer;
import com.voxel.render.GlyphAtlas;
import com.voxel.render.GlyphStore;
import com.voxel.render.TextRenderer;
import com.voxel.render.FrameBuffer;
import com.voxel.render.UniformBuffer;
import com.voxel.render.Matrix4;
import com.voxel.render.Frustum;
import com.voxel.block.BlockModelRegistry;
import com.voxel.render.RaytraceRenderer;

import static org.lwjgl.glfw.GLFW.*;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_GREATER;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_DEPTH_ATTACHMENT;

public class App {
    private long window;
    private boolean fullscreen;
    private int windowedX, windowedY, windowedW = 800, windowedH = 600;
    private int width = 800, height = 600;

    private enum GameState { LOADING, PLAYING, PAUSED }
    private GameState state = GameState.LOADING;

    private boolean showDebugOverlay;
    private boolean f3Held;
    private boolean f3ComboUsed;

    private Camera camera = new Camera();
    private Frustum frustum = new Frustum();
    private ChatSystem chatSystem = new ChatSystem();

    private boolean toggleFullscreenRequested;
    private double lastFrameTime;
    private double fpsCounter;

    private volatile World world;
    private volatile boolean worldGenerated;

    private ShaderProgram geometryShader;
    private ShaderProgram deferredShader;
    private ShaderProgram cullingShader;
    private TextureAtlas textureAtlas;
    private QuadRenderer quadRenderer;
    private FrameBuffer gbuffer;
    private UniformBuffer matrixUbo;
    private GlyphAtlas glyphAtlas;
    private GlyphStore glyphStore;
    private TextRenderer textRenderer;
    private int screenQuadVao;
    private int screenQuadVbo;
    private int screenQuadEbo;

    private RaytraceRenderer raytraceRenderer;
    private boolean raytraceMode;

    private final Matrix4 tempProj = new Matrix4();
    private final Matrix4 tempView = new Matrix4();
    private final Matrix4 tempViewProj = new Matrix4();
    private final FloatBuffer viewProjectionBuffer = BufferUtils.createFloatBuffer(16);

    public void run() {
        init();
        loop();
        cleanup();
    }

    private void init() {
        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) {
            throw new IllegalStateException("GLFW init failed");
        }

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 4);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);

        window = glfwCreateWindow(windowedW, windowedH, "Minecraft Clone", 0, 0);
        if (window == 0) {
            throw new RuntimeException("Window creation failed");
        }

        glfwSetWindowSizeLimits(window, 400, 300, GLFW_DONT_CARE, GLFW_DONT_CARE);

        var mode = glfwGetVideoMode(glfwGetPrimaryMonitor());
        glfwSetWindowPos(window, (mode.width() - windowedW) / 2, (mode.height() - windowedH) / 2);

        // Callbacks
        glfwSetKeyCallback(window, (w, key, scancode, action, mods) -> {
            if (key == GLFW_KEY_F11 && action == GLFW_RELEASE) {
                toggleFullscreenRequested = true;
                return;
            }
            if (chatSystem.isActive()) {
                handleChatInput(key, action);
            } else {
                handleGameInput(key, action);
            }
        });

        glfwSetCursorEnterCallback(window, (w, entered) -> {
            if (entered) camera.ignoreMouse = true;
        });

        glfwSetCursorPosCallback(window, (w, x, y) -> {
            if (camera.ignoreMouse) {
                camera.lastMouseX = x;
                camera.lastMouseY = y;
            }
        });

        glfwSetCharCallback(window, (w, codepoint) -> {
            if (chatSystem.isActive()) {
                chatSystem.onChar((char) codepoint);
            }
        });

        glfwSetFramebufferSizeCallback(window, (w, newW, newH) -> {
            width = newW;
            height = newH;
            glViewport(0, 0, width, height);
            if (gbuffer != null) gbuffer.resize(newW, newH);
            if (raytraceRenderer != null) raytraceRenderer.resizeIfNeeded(newW, newH);
        });

        // OpenGL context
        glfwMakeContextCurrent(window);
        glfwSwapInterval(0);
        glfwShowWindow(window);

        GL.createCapabilities();
        Metrics.init();

        // Compute Shader Support prüfen
        if (!GL.getCapabilities().GL_ARB_compute_shader) {
            throw new IllegalStateException("OpenGL 4.3 Compute Shaders werden nicht unterstützt!");
        }
        if (!GL.getCapabilities().GL_ARB_multi_draw_indirect) {
            throw new IllegalStateException("OpenGL 4.3 Multi-Draw-Indirect wird nicht unterstützt!");
        }

        glClearColor(0.47f, 0.66f, 1.0f, 0.0f);
        glClearDepth(0.0);
        glDepthFunc(GL_GREATER);

        // Render objects
        gbuffer = new FrameBuffer(width, height);
        quadRenderer = new QuadRenderer();
        glyphAtlas = new GlyphAtlas();
        glyphStore = new GlyphStore(glyphAtlas);
        textRenderer = new TextRenderer(glyphStore, quadRenderer);
        Hud.init(quadRenderer, textRenderer);
        chatSystem.setTextRenderer(textRenderer);

        geometryShader = new ShaderProgram("/shaders/gbuffer.vert", "/shaders/gbuffer.frag");
        matrixUbo = new UniformBuffer(0, 128);
        geometryShader.uniformBlockBinding("Matrices", 0);
        deferredShader = new ShaderProgram("/shaders/deferred.vert", "/shaders/deferred.frag");
        cullingShader = ShaderProgram.compute("/shaders/culling.comp");
        raytraceRenderer = new RaytraceRenderer();
        raytraceRenderer.init();
        textureAtlas = new TextureAtlas();
        BlockModelRegistry.load();
        screenQuadVao = createScreenQuad();

        // World generation
        new Thread(() -> {
            // Processing: NICHT VERÄNDERN
            world = new World();
            world.generateChunksAround(0, 0, renderDistance);
            world.buildAllMeshes();
            Chunk spawnChunk = world.getChunk(0, 0);
            if (spawnChunk != null) {
                int highest = spawnChunk.getHighestBlock(8, 8);
                camera.playerX = 8 * BLOCK_SIZE;
                camera.playerY = -(highest + 3) * BLOCK_SIZE;
                camera.playerZ = 8 * BLOCK_SIZE;

                camera.camX = camera.playerX;
                camera.camY = camera.playerY;
                camera.camZ = camera.playerZ;
                camera.camYaw = camera.playerYaw;
                camera.camPitch = camera.playerPitch;
            }
            worldGenerated = true;
            // =========================================
        }).start();
    }

    private void captureCursor() {
        glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_DISABLED);
        camera.ignoreMouse = true;
    }

    private void setState(GameState newState) {
        state = newState;
        switch (newState) {
            case PLAYING -> captureCursor();
            case LOADING, PAUSED -> glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_NORMAL);
        }
    }

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        long monitor = glfwGetPrimaryMonitor();
        if (fullscreen) {
            int[] x = new int[1], y = new int[1];
            glfwGetWindowPos(window, x, y);
            windowedX = x[0];
            windowedY = y[0];
            int[] w = new int[1], h = new int[1];
            glfwGetWindowSize(window, w, h);
            windowedW = w[0];
            windowedH = h[0];
            var mode = glfwGetVideoMode(monitor);
            glfwSetWindowMonitor(window, monitor, 0, 0, mode.width(), mode.height(), mode.refreshRate());
        } else {
            glfwSetWindowMonitor(window, 0, windowedX, windowedY, windowedW, windowedH, GLFW_DONT_CARE);
        }
        camera.ignoreMouse = true;
    }

    private void closeChat() {
        if (state == GameState.PLAYING) {
            captureCursor();
        }
    }

    private void handleChatInput(int key, int action) {
        if (key == GLFW_KEY_BACKSPACE && (action == GLFW_RELEASE || action == GLFW_REPEAT)) {
            chatSystem.onBackspace();
        } else if (action == GLFW_RELEASE) {
            switch (key) {
                case GLFW_KEY_ENTER -> { chatSystem.onEnter(); closeChat(); }
                case GLFW_KEY_ESCAPE -> { chatSystem.onEscape(); closeChat(); }
            }
        }
    }

    private void handleGameInput(int key, int action) {
        switch (key) {
            case GLFW_KEY_ESCAPE -> {
                if (action != GLFW_RELEASE) return;
                if (state == GameState.PLAYING) {
                    chatSystem.setGamePaused(true);
                    setState(GameState.PAUSED);
                } else if (state == GameState.PAUSED) {
                    chatSystem.setGamePaused(false);
                    setState(GameState.PLAYING);
                }
            }
            case GLFW_KEY_F -> {
                if (action != GLFW_PRESS || state != GameState.PLAYING) return;
                camera.freeCam = !camera.freeCam;
                if (!camera.freeCam) {
                    camera.camX = camera.playerX;
                    camera.camY = camera.playerY;
                    camera.camZ = camera.playerZ;
                    camera.camYaw = camera.playerYaw;
                    camera.camPitch = camera.playerPitch;
                    glfwSetCursorPos(window, width / 2.0, height / 2.0);
                    camera.lastMouseX = width / 2.0;
                    camera.lastMouseY = height / 2.0;
                    camera.ignoreMouse = true;
                }
            }
            case GLFW_KEY_F3 -> {
                if (action == GLFW_PRESS) {
                    f3Held = true;
                    f3ComboUsed = false;
                } else if (action == GLFW_RELEASE) {
                    f3Held = false;
                    if (!f3ComboUsed) showDebugOverlay = !showDebugOverlay;
                    if (!showDebugOverlay) frustum.showViewportLines = false;
                    f3ComboUsed = false;
                }
            }
            case GLFW_KEY_U -> {
                if (action != GLFW_RELEASE || !f3Held || state != GameState.PLAYING) return;
                if (showDebugOverlay) {
                    frustum.showViewportLines = !frustum.showViewportLines;
                    f3ComboUsed = true;
                }
            }
            case GLFW_KEY_T -> {
                if (action != GLFW_RELEASE || state != GameState.PLAYING) return;
                openChat();
            }
            case GLFW_KEY_G -> {
                if (action != GLFW_PRESS || state != GameState.PLAYING) return;
                if (!worldGenerated) return;
                raytraceMode = !raytraceMode;
                if (raytraceMode) {
                    raytraceRenderer.buildBrickMap(world);
                }
            }
            default -> {
                if (state != GameState.PLAYING) return;
                boolean held = action != GLFW_RELEASE;
                switch (key) {
                    case GLFW_KEY_W -> camera.wPressed = held;
                    case GLFW_KEY_S -> camera.sPressed = held;
                    case GLFW_KEY_A -> camera.aPressed = held;
                    case GLFW_KEY_D -> camera.dPressed = held;
                    case GLFW_KEY_SPACE -> camera.spacePressed = held;
                    case GLFW_KEY_LEFT_SHIFT -> camera.shiftPressed = held;
                }
            }
        }
    }

    private void openChat() {
        camera.wPressed = false;
        camera.aPressed = false;
        camera.sPressed = false;
        camera.dPressed = false;
        camera.spacePressed = false;
        camera.shiftPressed = false;
        chatSystem.open();
        glfwGetCursorPos(window, camera.mouseXBuffer, camera.mouseYBuffer);
        camera.lastMouseX = camera.mouseXBuffer[0];
        camera.lastMouseY = camera.mouseYBuffer[0];
        glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_NORMAL);
    }

    private void loop() {
        while (!glfwWindowShouldClose(window)) {
            glfwPollEvents();
            Metrics.beginFrame();

            double now = glfwGetTime();
            double dt = now - lastFrameTime;
            lastFrameTime = now;
            fpsCounter = 0.9 * fpsCounter + 0.1 / dt;

            switch (state) {
                case LOADING -> {
                    Hud.renderLoading(width, height);
                    if (worldGenerated) {
                        chatSystem.setGamePaused(false);
                        setState(GameState.PLAYING);
                    }
                }
                case PLAYING -> {
                    if (!chatSystem.isActive()) {
                        glfwGetCursorPos(window, camera.mouseXBuffer, camera.mouseYBuffer);
                        camera.handleInput((float)dt);
                    }
                    frustum.update(camera.playerX, camera.playerY, camera.playerZ, camera.playerYaw, camera.playerPitch, width, height);
                    frustum.setDebugMatrices(camera.getProjectionMatrix(width, height, FIELD_OF_VIEW), camera.getViewMatrix());
                    renderWorld();
                    Hud.renderHUD(width, height, (float)fpsCounter, world, camera, chatSystem, frustum, showDebugOverlay);
                }
                case PAUSED -> {
                    renderWorld();
                    Hud.renderPauseOverlay(width, height);
                }
            }

            if (toggleFullscreenRequested) {
                toggleFullscreenRequested = false;
                toggleFullscreen();
            }

            Metrics.endFrame();
            glfwSwapBuffers(window);
        }
    }

    private void renderWorld() {
        if (raytraceMode && world != null) {
            raytraceRenderer.render(camera.playerX, camera.playerY, camera.playerZ,
                camera.playerYaw, camera.playerPitch,
                FIELD_OF_VIEW, width, height);
            return;
        }

        int startWorldGl = Metrics.glCalls;
        int startWorldDraw = Metrics.drawCalls;
        
        if (world != null && !world.getMeshBuffer().isUploaded()) {
            world.getMeshBuffer().collectAndUpload(world);
        }

        long computeStart = System.nanoTime();
        if (world != null && world.getMeshBuffer().isUploaded()
                && world.getMeshBuffer().needsCulling(camera.playerX, camera.playerY, camera.playerZ, camera.playerYaw, camera.playerPitch)) {
            Matrix4.makePerspective(tempProj, (float)Math.toRadians(FIELD_OF_VIEW), (float)width / (float)height, NEAR_PLANE, farPlane);
            float fwdX = (float)(Math.sin(camera.playerYaw) * Math.cos(camera.playerPitch));
            float fwdY = (float)Math.sin(camera.playerPitch);
            float fwdZ = (float)(-Math.cos(camera.playerYaw) * Math.cos(camera.playerPitch));
            tempView.identity().lookAt(camera.playerX, camera.playerY, camera.playerZ,
                        camera.playerX + fwdX, camera.playerY + fwdY, camera.playerZ + fwdZ,
                        0, 1, 0);
            tempViewProj.set(tempProj).multiply(tempView);
            tempViewProj.putInto(viewProjectionBuffer);

            world.getMeshBuffer().dispatchCulling(cullingShader, viewProjectionBuffer);
        }
        Metrics.computePassCpuNs = System.nanoTime() - computeStart;

        Metrics.beginGeometryPass();
        long cpuStart = System.nanoTime();

        gbuffer.bindForWriting();
        glViewport(0, 0, gbuffer.getWidth(), gbuffer.getHeight());
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glEnable(GL_DEPTH_TEST);
        glDisable(GL_BLEND);

        geometryShader.bind();
        matrixUbo.set(0, camera.getProjectionMatrix(width, height, FIELD_OF_VIEW));
        matrixUbo.set(16, camera.getViewMatrix());
        matrixUbo.upload();
        geometryShader.setUniform1i("textureAtlas", 0);
        textureAtlas.bind();

        if (world != null && world.getMeshBuffer().isUploaded()) {
            world.getMeshBuffer().drawIndirect();
            world.getMeshBuffer().drawDebugBoxes(frustum);
        }
        frustum.flushBoxes();
        ARBInvalidateSubdata.glInvalidateFramebuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT);
        Metrics.endGeometryPass();

        Metrics.beginLightingPass();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glViewport(0, 0, width, height);
        glClear(GL_COLOR_BUFFER_BIT);
        glDisable(GL_DEPTH_TEST);

        deferredShader.bind();
        deferredShader.setUniform1i("albedoMap", 0);
        deferredShader.setUniform1i("normalMap", 1);
        deferredShader.setUniform3f("lightDirection", 0.5f, 0.8f, 0.6f);
        gbuffer.bindAlbedo(0);
        gbuffer.bindNormal(1);

        glBindVertexArray(screenQuadVao);
        glDrawElements(GL_TRIANGLES, 6, GL_UNSIGNED_BYTE, 0);
        glBindVertexArray(0);
        Metrics.endLightingPass();

        Metrics.renderWorldGlCalls = Metrics.glCalls - startWorldGl;
        Metrics.renderWorldDrawCalls = Metrics.drawCalls - startWorldDraw;

        frustum.drawViewportLines(camera.getProjectionMatrix(width, height, FIELD_OF_VIEW), camera.getViewMatrix());
        glEnable(GL_DEPTH_TEST);

        Metrics.cpuTimeNs = System.nanoTime() - cpuStart;

        if (world != null && world.getMeshBuffer().isUploaded()) {
            Metrics.totalVertices = world.getMeshBuffer().getTotalVertices();
            Metrics.visibleSections = world.getMeshBuffer().getVisibleSections();
            Metrics.totalSections = world.getMeshBuffer().getSectionCount();
        }
    }

    private int createScreenQuad() {
        float[] vertices = {
            -1, -1, 0, 0,
             1, -1, 1, 0,
             1,  1, 1, 1,
            -1,  1, 0, 1,
        };
        byte[] indices = {0, 1, 2, 0, 2, 3};

        int vao = glGenVertexArrays();
        glBindVertexArray(vao);

        screenQuadVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, screenQuadVbo);
        FloatBuffer vertexBuffer = BufferUtils.createFloatBuffer(vertices.length);
        vertexBuffer.put(vertices).flip();
        glBufferData(GL_ARRAY_BUFFER, vertexBuffer, GL_STATIC_DRAW);

        screenQuadEbo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, screenQuadEbo);
        ByteBuffer indexBuffer = BufferUtils.createByteBuffer(indices.length);
        indexBuffer.put(indices).flip();
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indexBuffer, GL_STATIC_DRAW);

        int stride = 4 * Float.BYTES;
        glVertexAttribPointer(0, 2, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 2 * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
        return vao;
    }

    private void cleanup() {
        Hud.cleanup();
        if (world != null) world.cleanup();
        if (quadRenderer != null) quadRenderer.delete();
        if (glyphAtlas != null) glyphAtlas.delete();
        if (glyphStore != null) glyphStore.delete();
        if (matrixUbo != null) matrixUbo.delete();
        if (geometryShader != null) geometryShader.delete();
        if (deferredShader != null) deferredShader.delete();
        if (textureAtlas != null) textureAtlas.delete();
        if (gbuffer != null) gbuffer.delete();
        if (screenQuadVao != 0) glDeleteVertexArrays(screenQuadVao);
        if (screenQuadVbo != 0) glDeleteBuffers(screenQuadVbo);
        if (screenQuadEbo != 0) glDeleteBuffers(screenQuadEbo);
        if (cullingShader != null) cullingShader.delete();
        Frustum.cleanup();
        if (raytraceRenderer != null) raytraceRenderer.cleanup();
        chatSystem.cleanup();
        glfwDestroyWindow(window);
        glfwTerminate();
    }

    public static void main(String[] args) {
        new App().run();
    }
}
