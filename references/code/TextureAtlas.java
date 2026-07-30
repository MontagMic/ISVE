package com.voxel.render;

import java.io.*;
import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBImage;
import static com.voxel.world.Constants.ATLAS_COLUMNS;
import static com.voxel.render.GLCalls.*;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;

public class TextureAtlas {
    private int textureId;

    public TextureAtlas() {
        int cols = ATLAS_COLUMNS;
        int tileSize = 16;
        int w = tileSize * cols;
        int h = tileSize;

        textureId = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, textureId);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GLUtils.setNearestClamp();

        String[] files = {"grass_block_top.png", "dirt.png", "grass_block_side.png", "stone.png"};

        STBImage.stbi_set_flip_vertically_on_load(false);
        for (int col = 0; col < Math.min(cols, files.length); col++) {
            ByteBuffer pixels = loadTexture(files[col]);
            if (pixels != null) {
                glTexSubImage2D(GL_TEXTURE_2D, 0, col * tileSize, 0, tileSize, tileSize, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
                STBImage.stbi_image_free(pixels);
            }
        }

        glGenerateMipmap(GL_TEXTURE_2D);
        GLUtils.setLinearMipmap();
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private ByteBuffer loadTexture(String name) {
        String path = "/textures/" + name;
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.err.println("Texture not found: " + path);
                return null;
            }
            byte[] bytes = is.readAllBytes();
            ByteBuffer buf = BufferUtils.createByteBuffer(bytes.length);
            buf.put(bytes).flip();

            int[] w = new int[1], h = new int[1], comp = new int[1];
            ByteBuffer pixels = STBImage.stbi_load_from_memory(buf, w, h, comp, 4);
            if (pixels == null) {
                System.err.println("STBImage error for " + name + ": " + STBImage.stbi_failure_reason());
                return null;
            }
            return pixels;
        } catch (IOException e) {
            System.err.println("Failed to read " + name + ": " + e.getMessage());
            return null;
        }
    }

    public void bind() {
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, textureId);
    }

    public void delete() {
        glDeleteTextures(textureId);
    }
}
