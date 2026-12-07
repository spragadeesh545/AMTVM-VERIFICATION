package com.amtvm.extraction;

import java.util.List;

/**
 * Everything the extraction stage could learn from a document.
 *
 * @param text        full extracted text (empty if nothing could be read)
 * @param textSource  PDF_TEXT, OCR or NONE
 * @param pageCount   number of pages processed
 * @param qrPayloads  decoded QR payloads (may be empty)
 * @param fields      parsed academic fields
 * @param warnings    human-readable notes about missing/failed evidence
 */
public record ExtractionResult(String text,
                               String textSource,
                               int pageCount,
                               List<String> qrPayloads,
                               ExtractedFields fields,
                               List<String> warnings) {
}
