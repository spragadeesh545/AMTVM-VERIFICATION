package com.amtvm.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReportTextTest {

    @Test
    @DisplayName("the report reference is readable and zero-padded")
    void referenceFormat() {
        assertEquals("AMTVM-2026-000042", ReportReference.of(42L, 2026));
        assertEquals("AMTVM-2026-123456", ReportReference.of(123456L, 2026));
    }

    @Test
    @DisplayName("characters outside plain ASCII are replaced, never dropped")
    void nonAsciiIsReplaced() {
        assertEquals("Arun Kumaar?", ReportText.safe("Arun Kumaar\u00e9"));
    }

    @Test
    @DisplayName("long text is wrapped to the requested width")
    void wrapping() {
        String text = "The institution's own record confirms the certificate and every evidence check agrees";
        List<String> lines = ReportText.wrap(text, 30);

        assertTrue(lines.size() > 1);
        assertTrue(lines.stream().allMatch(line -> line.length() <= 30));
        assertEquals(text, String.join(" ", lines));
    }

    @Test
    @DisplayName("explicit line breaks are preserved")
    void keepsParagraphs() {
        List<String> lines = ReportText.wrap("first line\nsecond line", 40);

        assertEquals(List.of("first line", "second line"), lines);
    }
}
