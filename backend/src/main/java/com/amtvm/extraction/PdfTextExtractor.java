package com.amtvm.extraction;

import java.io.IOException;
import java.nio.file.Path;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

/**
 * Reads the text layer of a PDF with Apache PDFBox.
 *
 * <p>A PDF that contains only scanned page images has no text layer; the caller
 * detects that and falls back to OCR.</p>
 */
@Service
public class PdfTextExtractor {

    public PdfText extract(Path file) {
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            int pageCount = document.getNumberOfPages();
            String text = new PDFTextStripper().getText(document);
            return new PdfText(text, pageCount);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the PDF document: " + ex.getMessage(), ex);
        }
    }
}
