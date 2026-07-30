package com.voxel.render;

import java.awt.Color;
import com.voxel.render.GlyphStore.GlyphData;

public class TextRenderer {
    private final GlyphStore glyphStore;
    private final QuadRenderer quadRenderer;

    public TextRenderer(GlyphStore glyphStore, QuadRenderer quadRenderer) {
        this.glyphStore = glyphStore;
        this.quadRenderer = quadRenderer;
    }

    public GlyphStore getGlyphStore() {
        return glyphStore;
    }

    public float getWidth(String text, float fontSize, Color color) {
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            w += glyphStore.get(text.charAt(i), fontSize, color).width();
        }
        return w;
    }

    public int getCellHeight(float fontSize) {
        return glyphStore.getCellHeight(fontSize);
    }

    public float drawString(String text, float fontSize, Color color,
                            float x, float y, float s, float alpha) {
        if (text.isEmpty()) return 0;
        GlyphData first = glyphStore.get(text.charAt(0), fontSize, color);
        int currentPage = first.uv().page();
        quadRenderer.beginTexturedBatch(glyphStore.getPageTextureId(currentPage));
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            GlyphData g = glyphStore.get(text.charAt(i), fontSize, color);
            int page = g.uv().page();
            if (page != currentPage) {
                quadRenderer.flushTexturedBatch();
                currentPage = page;
                quadRenderer.beginTexturedBatch(glyphStore.getPageTextureId(currentPage));
            }
            float gw = g.width() * s;
            float gh = g.height() * s;
            quadRenderer.drawTexturedQuadUV(cx, y, gw, gh,
                g.uv().u0(), g.uv().v0(), g.uv().u1(), g.uv().v1(), alpha);
            cx += gw;
        }
        quadRenderer.flushTexturedBatch();
        return cx - x;
    }
}
