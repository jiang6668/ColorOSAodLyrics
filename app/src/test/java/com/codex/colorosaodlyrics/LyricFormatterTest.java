package com.codex.colorosaodlyrics;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class LyricFormatterTest {
    @Test
    public void keepsTwelveCodePointsOnOneLine() {
        assertEquals("123456789012", LyricFormatter.format("123456789012"));
    }
}
