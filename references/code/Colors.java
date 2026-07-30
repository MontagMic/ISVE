package com.voxel;

import java.awt.Color;

public class Colors {
    public static final Color MINECRAFT_BLACK = new Color(0, 0, 0);
    public static final Color MINECRAFT_DARK_BLUE = new Color(0, 0, 170);
    public static final Color MINECRAFT_DARK_GREEN = new Color(0, 170, 0);
    public static final Color MINECRAFT_DARK_AQUA = new Color(0, 170, 170);
    public static final Color MINECRAFT_DARK_RED = new Color(170, 0, 0);
    public static final Color MINECRAFT_DARK_PURPLE = new Color(170, 0, 170);
    public static final Color MINECRAFT_GOLD = new Color(255, 170, 0);
    public static final Color MINECRAFT_GRAY = new Color(170, 170, 170);
    public static final Color MINECRAFT_DARK_GRAY = new Color(85, 85, 85);
    public static final Color MINECRAFT_BLUE = new Color(85, 85, 255);
    public static final Color MINECRAFT_GREEN = new Color(85, 255, 85);
    public static final Color MINECRAFT_AQUA = new Color(85, 255, 255);
    public static final Color MINECRAFT_RED = new Color(255, 85, 85);
    public static final Color MINECRAFT_LIGHT_PURPLE = new Color(255, 85, 255);
    public static final Color MINECRAFT_YELLOW = new Color(255, 255, 85);
    public static final Color MINECRAFT_WHITE = new Color(255, 255, 255);

    public static class ColoredSegment {
        public String text;
        public Color color;

        public ColoredSegment(String text, Color color) {
            this.text = text;
            this.color = color;
        }

        public void set(String text, Color color) {
            this.text = text;
            this.color = color;
        }
    }
}
