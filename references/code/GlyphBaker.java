package com.voxel.render;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class GlyphBaker {

    private record FontSetup(Font font, FontMetrics fm, int cellH) {}

    private static final Map<Integer, FontSetup> fontCache = new HashMap<>();

    private static FontSetup prepareFont(float fontSize) {
        return fontCache.computeIfAbsent(Math.round(fontSize), fs -> {
            Font font = new Font(Font.MONOSPACED, Font.BOLD, fs);
            BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = tmp.createGraphics();
            gg.setFont(font);
            gg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            FontMetrics fm = gg.getFontMetrics();
            gg.dispose();
            return new FontSetup(font, fm, fm.getHeight());
        });
    }

    public static int getCellHeight(float fontSize) {
        return prepareFont(fontSize).cellH();
    }

    public static BufferedImage renderChar(char c, float fontSize, Color color) {
        FontSetup fs = prepareFont(fontSize);
        Font font = fs.font();
        FontMetrics fm = fs.fm();
        int charW = fm.charWidth(c);
        int cellH = fs.cellH();
        int shadowOff = 1;
        int imgW = Math.max(charW + shadowOff, 1);
        int imgH = Math.max(cellH + shadowOff, 1);

        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setColor(Color.BLACK);
        g.drawString(String.valueOf(c), shadowOff, fm.getAscent() + shadowOff);
        g.setColor(color);
        g.drawString(String.valueOf(c), 0, fm.getAscent());
        g.dispose();
        return img;
    }
}
