package com.voxel;

import java.io.*;
import java.nio.charset.StandardCharsets;

public class ResourceUtils {
    public static String loadAsString(String path) {
        try (InputStream is = ResourceUtils.class.getResourceAsStream(path)) {
            if (is == null) throw new RuntimeException("Resource not found: " + path);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load: " + path, e);
        }
    }
}
