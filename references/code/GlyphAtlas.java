package com.voxel.render;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.BufferUtils;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL12.GL_BGRA;

public class GlyphAtlas {
    private static final int INITIAL_SIZE = 1024;
    private static final int PADDING = 1;

    public record UV(int page, float u0, float v0, float u1, float v1) {}

    private static class Page {
        final int textureId;
        final int size;
        int rowX;
        int rowY;
        int rowH;

        Page(int textureId, int size) {
            this.textureId = textureId;
            this.size = size;
        }
    }

    private final List<Page> pages = new ArrayList<>();

    public GlyphAtlas() {
        createPage(INITIAL_SIZE);
    }

    private int createPage(int size) {
        int textureId = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, textureId);
        ByteBuffer byteBuffer = BufferUtils.createByteBuffer(size * size * 4);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, size, size, 0, GL_BGRA, GL_UNSIGNED_BYTE, byteBuffer);
        GLUtils.setNearestClamp();
        Page page = new Page(textureId, size);
        pages.add(page);
        return pages.size() - 1;
    }

    public UV pack(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();

        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            Page p = pages.get(pageIndex);
            if (w > p.size || h > p.size) continue;

            if (p.rowX + w + PADDING <= p.size) {
                if (h > p.rowH) p.rowH = h;
                return uploadToPage(p, pageIndex, img, w, h);
            }
            if (p.rowY + p.rowH + PADDING + h <= p.size) {
                p.rowX = 0;
                p.rowY += p.rowH + PADDING;
                p.rowH = h;
                return uploadToPage(p, pageIndex, img, w, h);
            }
        }

        int newSize = INITIAL_SIZE;
        if (w <= 512 && h <= 512) newSize = 512;
        int pageIndex = createPage(newSize);
        Page p = pages.get(pageIndex);
        p.rowH = h;
        return uploadToPage(p, pageIndex, img, w, h);
    }

    private UV uploadToPage(Page p, int pageIndex, BufferedImage img, int w, int h) {
        int x = p.rowX;
        int y = p.rowY;
        if (p.rowH == 0) p.rowH = h;
        p.rowX += w + PADDING;

        glBindTexture(GL_TEXTURE_2D, p.textureId);
        ByteBuffer buf = toBuffer(img);
        glTexSubImage2D(GL_TEXTURE_2D, 0, x, y, w, h, GL_BGRA, GL_UNSIGNED_BYTE, buf);

        float u0 = (float) x / p.size;
        float v0 = (float) y / p.size;
        float u1 = (float) (x + w) / p.size;
        float v1 = (float) (y + h) / p.size;
        return new UV(pageIndex, u0, v0, u1, v1);
    }

    private static ByteBuffer toBuffer(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] pageIndexxels = new int[w * h];
        img.getRGB(0, 0, w, h, pageIndexxels, 0, w);
        ByteBuffer buffer = BufferUtils.createByteBuffer(w * h * 4);
        buffer.asIntBuffer().put(pageIndexxels);
        return buffer;
    }

    public int getPageCount() {
        return pages.size();
    }

    public int getPageTextureId(int page) {
        return pages.get(page).textureId;
    }

    public void bindAll() {
        for (int i = 0; i < pages.size(); i++) {
            glActiveTexture(GL_TEXTURE0 + i);
            glBindTexture(GL_TEXTURE_2D, pages.get(i).textureId);
        }
    }

    public void delete() {
        for (Page p : pages) {
            glDeleteTextures(p.textureId);
        }
        pages.clear();
    }
}
