package com.voxel.block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class JsonParser {
    private final String src;
    private int pos;

    JsonParser(String src) {
        this.src = src;
    }

    Map<String, Object> parseObject() {
        consume('{');
        Map<String, Object> map = new HashMap<>();
        if (peek() == '}') { pos++; return map; }
        while (true) {
            String key = parseString();
            consume(':');
            map.put(key, parseValue());
            if (peek() == '}') { pos++; return map; }
            consume(',');
        }
    }

    private List<Object> parseArray() {
        consume('[');
        List<Object> list = new ArrayList<>();
        if (peek() == ']') { pos++; return list; }
        while (true) {
            list.add(parseValue());
            if (peek() == ']') { pos++; return list; }
            consume(',');
        }
    }

    private String parseString() {
        consume('"');
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                char next = src.charAt(pos++);
                switch (next) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        int hex = 0;
                        for (int i = 0; i < 4; i++)
                            hex = (hex << 4) | Character.digit(src.charAt(pos++), 16);
                        sb.append((char) hex);
                    }
                    default -> sb.append(next);
                }
            } else {
                sb.append(c);
            }
        }
        throw new RuntimeException("Unterminated string");
    }

    private Object parseNumber() {
        int start = pos;
        if (peek() == '-') pos++;
        while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
        return Integer.parseInt(src.substring(start, pos));
    }

    private Object parseValue() {
        skipWhitespace();
        if (pos >= src.length()) throw new RuntimeException("Unexpected end of JSON");
        char c = src.charAt(pos);
        return switch (c) {
            case '{' -> parseObject();
            case '[' -> parseArray();
            case '"' -> parseString();
            case '-' -> parseNumber();
            default -> {
                if (Character.isDigit(c)) yield parseNumber();
                if (src.startsWith("true", pos)) { pos += 4; yield true; }
                if (src.startsWith("false", pos)) { pos += 5; yield false; }
                if (src.startsWith("null", pos)) { pos += 4; yield null; }
                throw new RuntimeException("Unexpected character: " + c);
            }
        };
    }

    private void consume(char expected) {
        skipWhitespace();
        if (pos >= src.length() || src.charAt(pos) != expected)
            throw new RuntimeException("Expected '" + expected + "' at position " + pos);
        pos++;
    }

    private char peek() {
        skipWhitespace();
        return pos < src.length() ? src.charAt(pos) : '\0';
    }

    private void skipWhitespace() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }
}
