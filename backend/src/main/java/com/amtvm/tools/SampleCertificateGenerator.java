package com.amtvm.tools;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import com.amtvm.evidence.MockIssuerKeys;
import com.amtvm.evidence.QrPayload;

/**
 * Generates the synthetic certificate dataset used for testing and demonstration.
 *
 * <p><strong>These are fabricated documents.</strong> No real student data is used.
 * They are deliberately varied so every AMTVM scenario can be exercised:</p>
 *
 * <ul>
 *   <li>{@code original_arun_kumar.pdf}    - consistent, QR present</li>
 *   <li>{@code tampered_cgpa_arun.pdf}     - CGPA altered, QR unchanged</li>
 *   <li>{@code tampered_name_arun.pdf}     - name altered</li>
 *   <li>{@code no_qr_arun.pdf}             - no QR code</li>
 *   <li>{@code unknown_register_arun.pdf}  - register number not in trusted records</li>
 *   <li>{@code duplicate_original.pdf}     - byte-identical copy of the original</li>
 *   <li>{@code scanned_arun_kumar.png}     - image-only scan (exercises OCR)</li>
 * </ul>
 *
 * <p>Run from the {@code backend} directory:</p>
 * <pre>
 * mvn -q compile exec:java -Dexec.mainClass=com.amtvm.tools.SampleCertificateGenerator
 * </pre>
 */
public final class SampleCertificateGenerator {

    private static final float LEFT = 60f;
    private static final float TOP = 790f;

    private SampleCertificateGenerator() {
    }

    public static void main(String[] args) throws Exception {
        Path outDir = Paths.get(args.length > 0 ? args[0] : "../sample-data/certificates")
                .toAbsolutePath().normalize();
        Files.createDirectories(outDir);

        String qrOriginal = qrPayload("DIT-2025-0001", "21CS001", "DIT", "2025-06-15");
        String qrUnknown = qrPayload("UNKNOWN-0001", "99XX999", "DIT", "2025-06-15");

        Path original = outDir.resolve("original_arun_kumar.pdf");
        writeCertificate(original,
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        writeCertificate(outDir.resolve("tampered_cgpa_arun.pdf"),
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.90", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        writeCertificate(outDir.resolve("tampered_name_arun.pdf"),
                "Arun Kumaar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        writeCertificate(outDir.resolve("no_qr_arun.pdf"),
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", null);

        writeCertificate(outDir.resolve("unknown_register_arun.pdf"),
                "Arun Kumar", "99XX999", "B.E. Computer Science", "Computer Science",
                "9.50", "2025", "UNKNOWN-0001", "15 June 2025", qrUnknown);

        Files.copy(original, outDir.resolve("duplicate_original.pdf"), StandardCopyOption.REPLACE_EXISTING);

        renderToPng(original, outDir.resolve("scanned_arun_kumar.png"), 150);

        System.out.println("Generated sample certificates in: " + outDir);
        try (var files = Files.list(outDir)) {
            files.sorted().forEach(file -> System.out.println("  - " + file.getFileName()));
        }
    }

    private static void writeCertificate(Path target,
                                         String name, String registerNumber, String course,
                                         String department, String cgpa, String passingYear,
                                         String certificateId, String issuedOn,
                                         String qrPayload) throws IOException {

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = TOP;
                y = line(content, "DEMO INSTITUTE OF TECHNOLOGY", 18, true, y);
                y = line(content, "Chennai, Tamil Nadu", 11, false, y);
                y -= 18;
                y = line(content, "CERTIFICATE OF DEGREE", 14, true, y);
                y -= 8;
                y = line(content, "This is to certify that the candidate named below", 10, false, y);
                y -= 14;
                y = line(content, "Student Name : " + name, 12, false, y);
                y = line(content, "Register Number : " + registerNumber, 12, false, y);
                y = line(content, "Course : " + course, 12, false, y);
                y = line(content, "Department : " + department, 12, false, y);
                y = line(content, "CGPA : " + cgpa, 12, false, y);
                y = line(content, "Year of Passing : " + passingYear, 12, false, y);
                y -= 14;
                y = line(content, "Certificate ID : " + certificateId, 11, false, y);
                y = line(content, "Issued on : " + issuedOn, 11, false, y);

                line(content, "SYNTHETIC SAMPLE - generated for the AMTVM prototype", 8, false, 70);

                if (qrPayload != null) {
                    BufferedImage qrImage = qrImage(qrPayload, 240);
                    PDImageXObject image = LosslessFactory.createFromImage(document, qrImage);
                    content.drawImage(image, 420, 560, 120, 120);
                }
            }

            document.save(target.toFile());
        }
    }

    private static float line(PDPageContentStream content, String text, float size,
                              boolean bold, float y) throws IOException {
        content.beginText();
        content.setFont(new PDType1Font(
                bold ? Standard14Fonts.FontName.HELVETICA_BOLD : Standard14Fonts.FontName.HELVETICA), size);
        content.newLineAtOffset(LEFT, y);
        content.showText(text);
        content.endText();
        return y - (size + 8);
    }

    private static BufferedImage qrImage(String payload, int size) {
        try {
            // Error correction M is used explicitly: ZXing's default (L) produces an
            // undecodable code for some payloads at this length.
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");

            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size, hints);
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            return image;
        } catch (WriterException ex) {
            throw new IllegalStateException("Could not build QR code", ex);
        }
    }

    private static void renderToPng(Path pdf, Path png, int dpi) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, dpi, ImageType.RGB);
            ImageIO.write(image, "png", png.toFile());
        }
    }

    private static String qrPayload(String certificateId, String registerNumber,
                                    String issuerId, String issuedAt) {
        QrPayload unsigned = new QrPayload(certificateId, registerNumber, issuerId, issuedAt, null, null);
        String signature = MockIssuerKeys.sign(MockIssuerKeys.canonical(unsigned));
        return String.format(
                "{\"certId\":\"%s\",\"registerNo\":\"%s\",\"issuerId\":\"%s\",\"issuedAt\":\"%s\",\"sig\":\"%s\"}",
                certificateId, registerNumber, issuerId, issuedAt, signature);
    }
}
