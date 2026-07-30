package com.voxel.block;

import java.util.List;
import java.util.Map;

public class BlockModel {
    public static final int DIRECTION_UP = 0, DIRECTION_DOWN = 1, DIRECTION_NORTH = 2, DIRECTION_SOUTH = 3, DIRECTION_EAST = 4, DIRECTION_WEST = 5;

    public Map<String, Integer> textures;
    public List<ModelElement> elements;

    public static int dirFromString(String s) {
        return switch (s) {
            case "up" -> DIRECTION_UP;
            case "down" -> DIRECTION_DOWN;
            case "north" -> DIRECTION_NORTH;
            case "south" -> DIRECTION_SOUTH;
            case "east" -> DIRECTION_EAST;
            case "west" -> DIRECTION_WEST;
            default -> -1;
        };
    }

    public static class ModelElement {
        public int[] from;
        public int[] toPos;
        public Map<Integer, ModelFace> faces;
    }

    public static class ModelFace {
        public String texture;
        public int cull;
    }
}
