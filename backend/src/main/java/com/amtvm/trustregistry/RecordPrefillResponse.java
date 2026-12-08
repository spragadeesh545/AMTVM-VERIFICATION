package com.amtvm.trustregistry;

import java.util.List;

import com.amtvm.extraction.ExtractedFields;

/**
 * Text recovered from an administrator's PDF, offered as a form prefill.
 * Nothing is saved until the administrator reviews the values and submits.
 */
public record RecordPrefillResponse(ExtractedFields fields,
                                    List<String> qrPayloads,
                                    List<String> warnings,
                                    String textSource,
                                    int pageCount) {
}
