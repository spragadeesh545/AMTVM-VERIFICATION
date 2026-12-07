package com.amtvm.extraction;

/**
 * Text extracted from a PDF, together with its page count.
 */
public record PdfText(String text, int pageCount) {
}
