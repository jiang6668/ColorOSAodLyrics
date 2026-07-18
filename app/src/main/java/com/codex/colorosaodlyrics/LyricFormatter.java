package com.codex.colorosaodlyrics;

public final class LyricFormatter {
    private static final int MAX_LINE_CODE_POINTS = 12;
    private static final int MIN_REASONABLE_BOUNDARY = 6;
    private static final int ELLIPSIS = 0x2026;

    private LyricFormatter() {}

    public static String format(String lyrics) {
        String normalized = normalizeWhitespace(lyrics);
        int[] codePoints = normalized.codePoints().toArray();
        if (codePoints.length <= MAX_LINE_CODE_POINTS) {
            return normalized;
        }

        int secondLineStart = findBoundary(codePoints);
        int firstLineEnd = secondLineStart;
        if (codePoints[secondLineStart] == ' ') {
            secondLineStart++;
        }

        String firstLine = new String(codePoints, 0, firstLineEnd);
        int remaining = codePoints.length - secondLineStart;
        if (remaining <= MAX_LINE_CODE_POINTS) {
            return firstLine + "\n" + new String(codePoints, secondLineStart, remaining);
        }

        return firstLine
                + "\n"
                + new String(codePoints, secondLineStart, MAX_LINE_CODE_POINTS - 1)
                + new String(Character.toChars(ELLIPSIS));
    }

    private static int findBoundary(int[] codePoints) {
        for (int boundary = MAX_LINE_CODE_POINTS;
                boundary >= MIN_REASONABLE_BOUNDARY;
                boundary--) {
            int secondLineStart = codePoints[boundary] == ' ' ? boundary + 1 : boundary;
            boolean fitsWithoutTruncation =
                    codePoints.length > MAX_LINE_CODE_POINTS * 2
                            || codePoints.length - secondLineStart <= MAX_LINE_CODE_POINTS;
            if (fitsWithoutTruncation
                    && (codePoints[boundary] == ' ' || isCommonPunctuation(codePoints[boundary - 1]))) {
                return boundary;
            }
        }
        return MAX_LINE_CODE_POINTS;
    }

    private static boolean isCommonPunctuation(int codePoint) {
        switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION:
            case Character.DASH_PUNCTUATION:
            case Character.START_PUNCTUATION:
            case Character.END_PUNCTUATION:
            case Character.INITIAL_QUOTE_PUNCTUATION:
            case Character.FINAL_QUOTE_PUNCTUATION:
            case Character.OTHER_PUNCTUATION:
                return true;
            default:
                return false;
        }
    }

    private static String normalizeWhitespace(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        StringBuilder normalized = new StringBuilder();
        boolean pendingSpace = false;
        for (int offset = 0; offset < value.length(); ) {
            int codePoint = value.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint)) {
                pendingSpace = normalized.length() > 0;
            } else {
                if (pendingSpace) {
                    normalized.append(' ');
                    pendingSpace = false;
                }
                normalized.appendCodePoint(codePoint);
            }
        }
        return normalized.toString();
    }
}
