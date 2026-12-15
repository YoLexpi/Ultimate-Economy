package dev.yolexpi.ultimateeconomy.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Small text helpers. Legacy color codes keep the plugin binary-compatible
 * with both Paper 1.21.11 (Adventure 4) and Paper 26.x (Adventure 5).
 */
public final class Text {
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    private Text() {
    }

    /**
     * Converts ampersand color codes and &#RRGGBB hex colors to legacy codes.
     */
    public static String color(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder result = new StringBuilder(input.length() + 16);
        int length = input.length();
        for (int index = 0; index < length; index++) {
            char current = input.charAt(index);
            if (current == '&') {
                if (index + 7 < length && input.charAt(index + 1) == '#'
                        && isHexRange(input, index + 2, index + 8)) {
                    appendLegacyHex(result, input, index + 2);
                    index += 7;
                    continue;
                }
                if (index + 1 < length && isColorCode(input.charAt(index + 1))) {
                    result.append('\u00A7').append(Character.toLowerCase(input.charAt(index + 1)));
                    index++;
                    continue;
                }
            }
            result.append(current);
        }
        return result.toString();
    }

    public static List<String> colorLines(List<String> lines) {
        List<String> colored = new ArrayList<>(lines.size());
        for (String line : lines) {
            colored.add(color(line));
        }
        return colored;
    }

    public static String stripColor(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder result = new StringBuilder(input.length());
        int length = input.length();
        for (int index = 0; index < length; index++) {
            char current = input.charAt(index);
            if ((current == '\u00A7' || current == '&') && index + 1 < length) {
                char next = input.charAt(index + 1);
                if (next == '#' && index + 7 < length && isHexRange(input, index + 2, index + 8)) {
                    index += 7;
                    continue;
                }
                if ((next == 'x' || next == 'X') && index + 13 < length && isLegacyHexSequence(input, index)) {
                    index += 13;
                    continue;
                }
                if (isColorCode(next)) {
                    index++;
                    continue;
                }
            }
            result.append(current);
        }
        return result.toString();
    }

    /**
     * Builds a per-character legacy hex gradient across the visible text.
     */
    public static String gradient(String input, String startHex, String endHex) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        if (!isHexColor(startHex) || !isHexColor(endHex)) {
            throw new IllegalArgumentException("Gradient colors must be hex colors like #58E078.");
        }
        String visible = stripColor(input);
        if (visible.isEmpty()) {
            return "";
        }
        int[] points = visible.codePoints().toArray();
        int[] from = hexRgb(startHex);
        int[] to = hexRgb(endHex);
        StringBuilder result = new StringBuilder(visible.length() * 14);
        int divisor = Math.max(1, points.length - 1);
        for (int index = 0; index < points.length; index++) {
            double progress = points.length == 1 ? 0.0 : index / (double) divisor;
            int red = (int) Math.round(from[0] + (to[0] - from[0]) * progress);
            int green = (int) Math.round(from[1] + (to[1] - from[1]) * progress);
            int blue = (int) Math.round(from[2] + (to[2] - from[2]) * progress);
            appendLegacyHex(result, red, green, blue);
            result.appendCodePoint(points[index]);
        }
        return result.toString();
    }

    public static boolean isHexColor(String input) {
        return input != null && input.length() == 7 && input.charAt(0) == '#'
                && isHexRange(input, 1, 7);
    }

    public static String truncate(String input, int maxLength) {
        if (input == null || input.length() <= maxLength) {
            return input == null ? "" : input;
        }
        return input.substring(0, Math.max(0, maxLength));
    }

    public static List<String> wrap(String input, int maxLength) {
        List<String> lines = new ArrayList<>();
        if (input == null || input.isBlank() || maxLength < 1) {
            return lines;
        }

        StringBuilder line = new StringBuilder();
        for (String originalWord : input.trim().split("\\s+")) {
            String word = originalWord;
            while (word.length() > maxLength) {
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                lines.add(word.substring(0, maxLength));
                word = word.substring(maxLength);
            }
            if (word.isEmpty()) {
                continue;
            }
            if (line.length() == 0) {
                line.append(word);
            } else if (line.length() + 1 + word.length() <= maxLength) {
                line.append(' ').append(word);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    private static boolean isLegacyHexSequence(String input, int start) {
        for (int offset = 0; offset < 6; offset++) {
            int markerIndex = start + 2 + offset * 2;
            char marker = input.charAt(markerIndex);
            if ((marker != '\u00A7' && marker != '&') || !isHexDigit(input.charAt(markerIndex + 1))) {
                return false;
            }
        }
        return true;
    }

    private static void appendLegacyHex(StringBuilder result, String input, int start) {
        result.append('\u00A7').append('x');
        for (int offset = 0; offset < 6; offset++) {
            result.append('\u00A7').append(Character.toLowerCase(input.charAt(start + offset)));
        }
    }

    private static void appendLegacyHex(StringBuilder result, int red, int green, int blue) {
        result.append('\u00A7').append('x');
        appendByte(result, red);
        appendByte(result, green);
        appendByte(result, blue);
    }

    private static void appendByte(StringBuilder result, int value) {
        result.append('\u00A7').append(HEX_DIGITS[(value >> 4) & 0x0F]);
        result.append('\u00A7').append(HEX_DIGITS[value & 0x0F]);
    }

    private static int[] hexRgb(String hex) {
        String value = hex.startsWith("#") ? hex.substring(1) : hex;
        return new int[]{
                Integer.parseInt(value.substring(0, 2), 16),
                Integer.parseInt(value.substring(2, 4), 16),
                Integer.parseInt(value.substring(4, 6), 16)
        };
    }

    private static boolean isHexRange(String input, int start, int end) {
        for (int index = start; index < end; index++) {
            if (!isHexDigit(input.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isHexDigit(char value) {
        return (value >= '0' && value <= '9') || (value >= 'a' && value <= 'f') || (value >= 'A' && value <= 'F');
    }

    private static boolean isColorCode(char value) {
        char lower = Character.toLowerCase(value);
        return (lower >= '0' && lower <= '9') || (lower >= 'a' && lower <= 'f')
                || (lower >= 'k' && lower <= 'o') || lower == 'r';
    }
}
