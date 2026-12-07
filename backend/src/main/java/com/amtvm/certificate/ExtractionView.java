package com.amtvm.certificate;

import java.util.List;

import com.amtvm.extraction.ExtractedFields;

/**
 * Extraction summary returned to the client after an upload.
 */
public record ExtractionView(String textSource,
                             int pageCount,
                             List<String> qrPayloads,
                             ExtractedFields fields,
                             List<String> warnings,
                             String textPreview) {
}
