package com.amtvm.tools;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Locale;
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
 * Draws the synthetic certificate PDFs used by the demo and the evaluation.
 *
 * <p><strong>These documents are fabricated.</strong> They are used only to exercise
 * the extraction, evidence and trust pipeline. No real student or institution data is
 * involved.</p>
 *
 * <p>The layout deliberately uses the labelled fields the parser understands:
 * {@code Student Name}, {@code Register Number}, {@code Course}, {@code Department},
 * {@code CGPA}, {@code Year of Passing} and {@code Certificate ID}.</p>
 */
public final class CertificatePdfFactory {

    private static final float LEFT = 60f;
    private static final float TOP = 790f;

    private CertificatePdfFactory() {
    }

    /**
     * Writes one A4 certificate with an optional QR code.
     *
     * @param qrPayload signed, unsigned or corrupted payload string; {@code null} for no QR
     */
    public static void write(Path target, String institutionName, String city,
                             String name, String registerNumber, String course,
                             String department, String cgpa, String passingYear,
                             String certificateId, String issuedOn,
                             String qrPayload) throws IOException {

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = TOP;
                y = line(content, institutionName.toUpperCase(Locale.ROOT), 18, true, y);
                y = line(content, city, 11, false, y);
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

    /** A QR payload signed with the demo issuer key. */
    public static String signedQr(String certId, String registerNo, String issuerId, String issuedAt) {
        QrPayload payload = new QrPayload(certId, registerNo, issuerId, issuedAt, null, null);
        return json(certId, registerNo, issuerId, issuedAt,
                MockIssuerKeys.sign(MockIssuerKeys.canonical(payload)));
    }

    /** A QR payload with no signature: the origin cannot be proven. */
    public static String unsignedQr(String certId, String registerNo, String issuerId, String issuedAt) {
        return json(certId, registerNo, issuerId, issuedAt, null);
    }

    /** A QR payload whose signature is well formed but does not verify. */
    public static String corruptedSignatureQr(String certId, String registerNo,
                                              String issuerId, String issuedAt) {
        QrPayload payload = new QrPayload(certId, registerNo, issuerId, issuedAt, null, null);
        byte[] signature = Base64.getDecoder().decode(MockIssuerKeys.sign(MockIssuerKeys.canonical(payload)));
        signature[0] ^= 0x01;
        return json(certId, registerNo, issuerId, issuedAt, Base64.getEncoder().encodeToString(signature));
    }

    private static String json(String certId, String registerNo, String issuerId,
                               String issuedAt, String signature) {
        StringBuilder text = new StringBuilder("{")
                .append("\"certId\":\"").append(certId).append("\",")
                .append("\"registerNo\":\"").append(registerNo).append("\",")
                .append("\"issuerId\":\"").append(issuerId).append("\",")
                .append("\"issuedAt\":\"").append(issuedAt).append("\"");
        if (signature != null) {
            text.append(",\"sig\":\"").append(signature).append("\"");
        }
        return text.append("}").toString();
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

    public static BufferedImage qrImage(String payload, int size) {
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

    public static void renderToPng(Path pdf, Path png, int dpi) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, dpi, ImageType.RGB);
            ImageIO.write(image, "png", png.toFile());
        }
    }
}
