package com.amtvm.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VerificationCsvTest {

    @Test
    @DisplayName("a simple row is written in the documented column order")
    void simpleRowIsWritten() {
        String csv = VerificationCsv.render(List.of(row("genuine.pdf", "VERIFIED",
                0.9876, false, null)));

        String[] lines = csv.split("\n");
        assertEquals("When,Request ID,File,Register number,Institution,Decision,Score,Confidence,Reviewed,Review note",
                lines[0]);
        assertTrue(lines[1].contains("genuine.pdf"), lines[1]);
        assertTrue(lines[1].contains("VERIFIED"), lines[1]);
        assertTrue(lines[1].contains("0.99"), lines[1]);
        assertTrue(lines[1].contains(",NO,"), lines[1]);
    }

    @Test
    @DisplayName("commas, quotes and newlines in a note are escaped")
    void specialCharactersAreEscaped() {
        String note = "Checked, then said \"ok\"\nsecond line";

        String csv = VerificationCsv.render(List.of(row("cert.pdf", "SUSPICIOUS",
                0.45, true, note)));

        assertTrue(csv.contains("\"Checked, then said \"\"ok\"\"\nsecond line\""), csv);
        assertTrue(csv.contains(",YES,"), csv);
    }

    @Test
    @DisplayName("a null note is an empty field, not the word null")
    void nullNoteIsEmpty() {
        String csv = VerificationCsv.render(List.of(row("cert.pdf", "VERIFIED", 1.0, false, null)));

        assertTrue(csv.contains(",NO,\n"), csv);
        assertTrue(!csv.contains("null"), csv);
    }

    @Test
    @DisplayName("an empty history still writes the header")
    void emptyHistoryWritesHeader() {
        String csv = VerificationCsv.render(List.of());

        assertEquals(1, csv.split("\n").length);
        assertTrue(csv.startsWith("When,Request ID"));
    }

    private static VerificationSummary row(String filename, String decision, double score,
                                           boolean reviewed, String note) {
        return new VerificationSummary(
                7L, 3L, filename, "21CS001", "DIT", decision, score, 0.8,
                LocalDateTime.of(2026, 12, 8, 11, 30), reviewed, note);
    }
}
