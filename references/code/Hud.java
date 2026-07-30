package com.voxel;

import java.awt.Color;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import com.voxel.world.World;
import com.voxel.render.QuadRenderer;
import com.voxel.render.Frustum;
import com.voxel.render.TextRenderer;

class Hud {
    private static QuadRenderer quadRenderer;
    private static TextRenderer textRenderer;

    static void init(QuadRenderer quadRenderer, TextRenderer textRenderer) {
        Hud.quadRenderer = quadRenderer;
        Hud.textRenderer = textRenderer;
        DebugOverlay.init(quadRenderer, textRenderer.getGlyphStore());
    }

    static void renderDebugOverlay(float width, float height, float fps, World world, Camera cam, ChatSystem chat, Frustum frustum) {
        DebugOverlay.render(width, height, fps, world, cam, chat, frustum);
    }

    static void renderHUD(float width, float height, float fps, World world, Camera cam,
                          ChatSystem chat, Frustum frustum, boolean showDebugOverlay) {
        if (!showDebugOverlay || chat.isActive()) {
            chat.render(quadRenderer, width, height);
        }
        if (!chat.isActive()) {
            renderCrosshair(width, height);
            if (showDebugOverlay) renderDebugOverlay(width, height, fps, world, cam, chat, frustum);
        }
    }

    static void renderCrosshair(float width, float height) {
        quadRenderer.beginFrame(width, height);
        float cx = width / 2.0f;
        float cy = height / 2.0f;
        float size = 10.0f;
        float lineW = 2.0f;
        quadRenderer.drawRect(cx - size, cy - lineW / 2, size * 2, lineW, 0, 0, 0, 1);
        quadRenderer.drawRect(cx - lineW / 2, cy - size, lineW, size * 2, 0, 0, 0, 1);
    }

    static void renderLoading(float width, float height) {
        glClear(GL_COLOR_BUFFER_BIT);
        quadRenderer.beginFrame(width, height);
        quadRenderer.drawRect(0, 0, width, height, 0.4f, 0.4f, 0.4f, 1);

        float scale = 2.0f;
        float tw = textRenderer.getWidth("MINECRAFT", 64, Color.WHITE) * scale;
        float th = textRenderer.getCellHeight(64) * scale;
        textRenderer.drawString("MINECRAFT", 64, Color.WHITE, (width - tw) / 2, height / 2 - th - 40, scale, 1.0f);

        float scale2 = 1.0f;
        float lw = textRenderer.getWidth("Lade Welt...", 20, Color.WHITE) * scale2;
        float pulse = 0.5f + 0.5f * (float)Math.sin(System.nanoTime() / 1e9 * 3.0);
        textRenderer.drawString("Lade Welt...", 20, Color.WHITE, (width - lw) / 2, height / 2 + 10, scale2, pulse);

        float barW = width * 0.4f;
        float barH = 8;
        float barX = (width - barW) / 2;
        float barY = height / 2 + 60;
        quadRenderer.drawRect(barX, barY, barW, barH, 0.2f, 0.2f, 0.2f, 1);
        float anim = 0.5f + 0.5f * (float)Math.sin(System.nanoTime() / 1e9 * 2.0);
        quadRenderer.drawRect(barX, barY, barW * anim, barH, 0.5f, 0.8f, 1.0f, 1);
    }

    static void renderPauseOverlay(float width, float height) {
        quadRenderer.beginFrame(width, height);
        quadRenderer.drawRect(0, 0, width, height, 0, 0, 0, 0.5f);
        float scale = 2.0f;
        float tw = textRenderer.getWidth("PAUSED", 48, Color.WHITE) * scale;
        float th = textRenderer.getCellHeight(48) * scale;
        textRenderer.drawString("PAUSED", 48, Color.WHITE, (width - tw) / 2, (height - th) / 2, scale, 1.0f);
    }

    static void cleanup() {
        DebugOverlay.cleanup();
    }
}
