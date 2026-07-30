package com.voxel;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.voxel.render.QuadRenderer;
import com.voxel.render.TextRenderer;
import static com.voxel.world.Constants.BACKGROUND_ALPHA;
import static com.voxel.world.Settings.GUI_PIXELS;

public class ChatSystem {
    private boolean active;
    private StringBuilder currentInput = new StringBuilder();
    private ArrayDeque<ChatMessage> messages = new ArrayDeque<>();

    private long gameTimeOffset;
    private long gamePauseStart = -1;
    private long chatPauseStart = -1;
    private long chatPauseOffset;

    private FontMetrics fontMetrics;
    private Font font;

    private TextRenderer textRenderer;

    private static final int CHAT_WIDTH = 320 * GUI_PIXELS;
    private static final int MARGIN = 2 * GUI_PIXELS;
    private static final int FONT_SIZE = 9 * GUI_PIXELS;
    private static final int INPUT_HEIGHT = 12 * GUI_PIXELS;
    private static final int TEXT_PADDING = 2 * GUI_PIXELS;
    private static final int BG_PADDING = 2 * GUI_PIXELS;

    private static final int CLOSED_MAX_LINES = 10;
    private static final int OPEN_MAX_LINES = 50;
    private static final long MAX_CHAT_MEMORY = 8388608;
    private long usedChatMemory;

    private static final long BACKGROUND_FADE_START = 5000;
    private static final long BACKGROUND_FADE_END = 7000;
    private static final long TEXT_FADE_START = 7000;
    private static final long TEXT_FADE_END = 9000;

    public boolean isActive() { return active; }
    public long getUsedMemory() { return usedChatMemory; }
    public int getMessageCount() { return messages.size(); }

    public void setTextRenderer(TextRenderer textRenderer) {
        this.textRenderer = textRenderer;
    }

    public void setGamePaused(boolean paused) {
        if (paused && gamePauseStart == -1) {
            gamePauseStart = System.currentTimeMillis();
        } else if (!paused && gamePauseStart != -1) {
            gameTimeOffset += System.currentTimeMillis() - gamePauseStart;
            gamePauseStart = -1;
        }
    }

    private long getGameTime() {
        if (gamePauseStart != -1) {
            return gamePauseStart - gameTimeOffset;
        }
        return System.currentTimeMillis() - gameTimeOffset;
    }

    public void open() {
        if (!active) {
            chatPauseStart = getGameTime();
            active = true;
        }
    }

    public void close() {
        if (active) {
            if (chatPauseStart != -1) {
                chatPauseOffset += getGameTime() - chatPauseStart;
                chatPauseStart = -1;
            }
            active = false;
        }
        currentInput.setLength(0);
    }

    public void onChar(char c) {
        currentInput.append(c);
    }

    public void onBackspace() {
        if (currentInput.length() == 0) return;
        currentInput.deleteCharAt(currentInput.length() - 1);
    }

    public void onEnter() {
String message = currentInput.toString().trim();
            if (!message.isEmpty() && textRenderer != null) {
                List<String> lines = wrapText(message);
                usedChatMemory += message.length() * 2L;
                messages.add(new ChatMessage(lines, getGameTime(), chatPauseOffset + (chatPauseStart != -1 ? getGameTime() - chatPauseStart : 0)));

            while (usedChatMemory > MAX_CHAT_MEMORY && !messages.isEmpty()) {
                ChatMessage oldest = messages.removeFirst();
                usedChatMemory -= oldest.lines.stream().mapToInt(String::length).sum() * 2L;
            }
        }
        currentInput.setLength(0);
        close();
    }

    public void onEscape() {
        currentInput.setLength(0);
        close();
    }

    private void initFontMetrics() {
        if (fontMetrics != null) return;
        font = new Font(Font.MONOSPACED, Font.BOLD, FONT_SIZE);
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tmp.createGraphics();
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        fontMetrics = g.getFontMetrics();
        g.dispose();
    }

    private List<String> wrapText(String text) {
        initFontMetrics();
        int maxWidth = CHAT_WIDTH - BG_PADDING * 2;

        if (fontMetrics.stringWidth(text) <= maxWidth) {
            return Collections.singletonList(text);
        }

        List<String> result = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();

        for (String word : words) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (fontMetrics.stringWidth(test) <= maxWidth) {
                line = new StringBuilder(test);
            } else {
                if (line.length() > 0) {
                    result.add(line.toString());
                }
                line = new StringBuilder(word);
            }
        }
        if (line.length() > 0) {
            result.add(line.toString());
        }

        return result;
    }

    public void render(QuadRenderer quadRenderer, float width, float height) {
        if (!active && messages.isEmpty()) return;

        quadRenderer.beginFrame(width, height);

        float chatLeft = MARGIN;
        float inputTop = height - MARGIN - INPUT_HEIGHT;

        if (active) {
            quadRenderer.drawRect(chatLeft, inputTop, CHAT_WIDTH, INPUT_HEIGHT, 0, 0, 0, BACKGROUND_ALPHA);

            String inputDisplay = currentInput.toString();
            if (!inputDisplay.isEmpty() && textRenderer != null) {
                float textX = chatLeft + TEXT_PADDING;
                float textY = inputTop + (INPUT_HEIGHT - textRenderer.getCellHeight(FONT_SIZE)) / 2;
                textRenderer.drawString(inputDisplay, FONT_SIZE, Color.WHITE, textX, textY, 1.0f, 1.0f);
            }

            float inputWidth = textRenderer != null ? textRenderer.getWidth(inputDisplay, FONT_SIZE, Color.WHITE) : 0;
            float cursorX = chatLeft + TEXT_PADDING + inputWidth;
            float cursorY = inputTop + (INPUT_HEIGHT - FONT_SIZE) / 2 + 1;
            if ((System.nanoTime() / 500_000_000) % 2 == 0) {
                quadRenderer.drawRect(cursorX, cursorY, 1, FONT_SIZE - 1, 1, 1, 1, 1);
            }
        }

        int maxLines = active ? OPEN_MAX_LINES : CLOSED_MAX_LINES;
        float lineY = active ? inputTop - 2 : height - MARGIN;
        int linesRendered = 0;

        var it = messages.descendingIterator();
        while (it.hasNext()) {
            ChatMessage message = it.next();

            float backgroundAlpha, textAlpha;
            if (active) {
                backgroundAlpha = BACKGROUND_ALPHA;
                textAlpha = 1.0f;
            } else {
                long age = getGameTime() - message.sendTime - (chatPauseOffset - message.pauseAtCreation);
                if (age < BACKGROUND_FADE_START) {
                    backgroundAlpha = BACKGROUND_ALPHA;
                    textAlpha = 1.0f;
                } else if (age < BACKGROUND_FADE_END) {
                    float t = (float)(age - BACKGROUND_FADE_START) / (BACKGROUND_FADE_END - BACKGROUND_FADE_START);
                    backgroundAlpha = (BACKGROUND_ALPHA) * (1.0f - t);
                    textAlpha = 1.0f;
                } else if (age < TEXT_FADE_END) {
                    float t = (float)(age - TEXT_FADE_START) / (TEXT_FADE_END - TEXT_FADE_START);
                    backgroundAlpha = 0.0f;
                    textAlpha = 1.0f - t;
                } else {
                    continue;
                }
            }

            for (int j = message.lines.size() - 1; j >= 0; j--) {
                if (linesRendered >= maxLines) return;

                String line = message.lines.get(j);
                float h = textRenderer != null ? textRenderer.getCellHeight(FONT_SIZE) : FONT_SIZE;
                lineY -= h;
                if (lineY < 0) return;

if (backgroundAlpha > 0.001f) {
                    quadRenderer.drawRect(chatLeft, lineY, CHAT_WIDTH, h, 0, 0, 0, backgroundAlpha);
                }
                if (textAlpha > 0.001f) {
                    textRenderer.drawString(line, FONT_SIZE, Color.WHITE,
                        chatLeft + BG_PADDING, lineY, 1.0f, textAlpha);
                }

                linesRendered++;
            }
        }
    }

    public void cleanup() {
        messages.clear();
        usedChatMemory = 0;
    }

    private static class ChatMessage {
        List<String> lines;
        long sendTime;
        long pauseAtCreation;

        ChatMessage(List<String> lines, long sendTime, long pauseAtCreation) {
            this.lines = lines;
            this.sendTime = sendTime;
            this.pauseAtCreation = pauseAtCreation;
        }
    }
}
