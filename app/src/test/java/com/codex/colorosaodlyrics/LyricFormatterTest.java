package com.codex.colorosaodlyrics;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class LyricFormatterTest {
    @Test
    public void keepsTwelveCodePointsOnOneLine() {
        assertEquals("123456789012", LyricFormatter.format("123456789012"));
    }

    @Test
    public void splitsThirteenCodePointsAcrossTwoLines() {
        assertEquals("123456789012\n3", LyricFormatter.format("1234567890123"));
    }

    @Test
    public void keepsTwentyFourCodePointsAcrossTwoFullLines() {
        assertEquals(
                "123456789012\n345678901234",
                LyricFormatter.format("123456789012345678901234"));
    }

    @Test
    public void truncatesTwentyFiveCodePointsWithAnEllipsis() {
        assertEquals(
                "123456789012\n34567890123\u2026",
                LyricFormatter.format("1234567890123456789012345"));
    }

    @Test
    public void prefersASpaceBoundaryNearColumnTwelve() {
        assertEquals("12345678901\nabc", LyricFormatter.format("12345678901 abc"));
    }

    @Test
    public void prefersAPunctuationBoundaryNearColumnTwelve() {
        assertEquals("12345678901,\nabc", LyricFormatter.format("12345678901,abc"));
    }

    @Test
    public void countsEmojiAsSingleCodePoints() {
        assertEquals(
                "12345678901\uD83D\uDE00\nZ",
                LyricFormatter.format("12345678901\uD83D\uDE00Z"));
    }

    @Test
    public void normalizesWhitespaceAndNewlines() {
        assertEquals("one two\nthree four", LyricFormatter.format("  one\t two \r\n three   four  "));
    }

    @Test
    public void returnsEmptyStringForEmptyInput() {
        assertEquals("", LyricFormatter.format(""));
    }
}
