package com.voxel.render;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashMap;

public class GlyphStore {
    public record GlyphData(GlyphAtlas.UV uv, float width, float height) {}

    private final GlyphAtlas atlas;
    private final HashMap<Long, GlyphData> glyphCache = new HashMap<>();

    public GlyphStore(GlyphAtlas atlas) {
        this.atlas = atlas;
    }

    private static long key(char c, int fontSize, int colorRGB) {
        return ((long) c << 32) | ((long) fontSize << 24) | (colorRGB & 0x00FFFFFFL);
    }

    public GlyphData get(char c, float fontSize, Color color) {
        int roundedFontSize = Math.round(fontSize);
        int rgb = color.getRGB();
        long k = key(c, roundedFontSize, rgb);
        GlyphData cached = glyphCache.get(k);
        if (cached != null) return cached;

        BufferedImage img = GlyphBaker.renderChar(c, fontSize, color);
        GlyphAtlas.UV uv = atlas.pack(img);
        GlyphData glyph = new GlyphData(uv, img.getWidth(), img.getHeight());
        glyphCache.put(k, glyph);
        return glyph;
    }

    public int getCellHeight(float fontSize) {
        return GlyphBaker.getCellHeight(fontSize);
    }

    public int getPageCount() {
        return atlas.getPageCount();
    }

    public int getPageTextureId(int page) {
        return atlas.getPageTextureId(page);
    }

    public void delete() {
        glyphCache.clear();
    }
}
