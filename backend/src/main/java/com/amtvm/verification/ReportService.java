package com.amtvm.verification;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Writes the verification report as a formatted PDF.
 *
 * <p>The report is generated from the stored verification, so it always matches what
 * the verifier saw on screen. It is written once per request and then reused.</p>
 *
 * <p>The layout uses PDFBox's standard Helvetica family: bold for headings, regular for
 * body text, and real tables with header fills and row separators. Standard fonts only
 * cover plain ASCII, so {@link ReportText} replaces unsupported characters instead of
 * letting one unusual name break the file.</p>
 */
@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final VerificationService verificationService;
    private final UserRepository userRepository;
    private final ReportRecordRepository reportRepository;
    private final String reportDir;

    public ReportService(VerificationService verificationService,
                         UserRepository userRepository,
                         ReportRecordRepository reportRepository,
                         @Value("${app.storage.report-dir:reports/generated}") String reportDir) {
        this.verificationService = verificationService;
        this.userRepository = userRepository;
        this.reportRepository = reportRepository;
        this.reportDir = reportDir;
    }

    @Transactional
    public ReportView create(Long requestId, String username) {
        VerificationResponse verification = verificationService.get(requestId, username);

        ReportRecord existing = reportRepository.findByVerificationRequestId(requestId).orElse(null);
        if (existing != null) {
            return new ReportView(existing.getReportReference(),
                    existing.getReportReference() + ".pdf",
                    existing.getGeneratedAt());
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));

        String reference = ReportReference.of(requestId, LocalDate.now().getYear());
        String filename = reference + ".pdf";
        Path directory = Paths.get(reportDir).toAbsolutePath().normalize();
        Path file = directory.resolve(filename);

        try {
            Files.createDirectories(directory);
            writePdf(file, verification, reference, user);
        } catch (IOException ex) {
            throw new IllegalStateException("The report could not be written: " + ex.getMessage(), ex);
        }

        ReportRecord saved = reportRepository.save(new ReportRecord(
                requestId,
                reference,
                user.getId(),
                file.toString(),
                summaryOf(verification)));
        log.info("Report {} generated for verification {}", reference, requestId);

        return new ReportView(saved.getReportReference(), filename, saved.getGeneratedAt());
    }

    /** Returns the stored file, after checking that the caller may see this verification. */
    @Transactional(readOnly = true)
    public Path locate(Long requestId, String username) {
        verificationService.get(requestId, username);
        ReportRecord record = reportRepository.findByVerificationRequestId(requestId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No report has been generated for this verification yet."));
        return Paths.get(record.getFilePath());
    }

    // ------------------------------------------------------------------
    // Report content
    // ------------------------------------------------------------------

    private void writePdf(Path file, VerificationResponse verification, String reference, User user)
            throws IOException {
        try (Pdf pdf = new Pdf(reference)) {
            pdf.cover(reference, LocalDateTime.now(), user, verification);

            pdf.section("Certificate");
            pdf.keyValue("File", orUnknown(verification.originalFilename()));
            pdf.keyValue("Register number", orUnknown(verification.registerNumber()));
            pdf.keyValue("Institution", institution(verification));
            pdf.keyValue("Verification channel", orUnknown(verification.verificationChannel()));

            pdf.section("Decision");
            pdf.decisionBanner(
                    verification.decision(),
                    verification.reason(),
                    number(verification.trustScore()),
                    number(verification.confidence()),
                    percent(verification.coverage()));

            pdf.section("Evidence");
            pdf.evidenceTable(verification.evidence());

            pdf.section("Conflicts");
            pdf.conflicts(verification.conflicts());

            pdf.section("Model");
            pdf.paragraph("Model version " + orUnknown(verification.modelVersion())
                    + ". Base votes are the percentages in the evidence table and sum to 1.00.");
            pdf.paragraph("A contradiction caps the score: 0.20 for a failed signature or file-integrity "
                    + "check, 0.45 for a critical field mismatch, 0.70 for a material field mismatch. "
                    + "A repeated file subtracts 0.08.");
            pdf.paragraph("VERIFIED requires a score of at least 0.85, confidence of at least 0.70 and a "
                    + "matching trusted record. A valid QR code or signature alone cannot verify a certificate.");

            pdf.section("Important");
            pdf.note("This report was produced by a research prototype. Trusted academic records are "
                    + "synthetic mock data. No real college or university database was accessed, and this "
                    + "report is not proof of authenticity.");

            pdf.finish(file);
        }
    }

    private static String summaryOf(VerificationResponse verification) {
        return "Decision " + verification.decision()
                + "; score " + number(verification.trustScore())
                + "; confidence " + number(verification.confidence());
    }

    private static String institution(VerificationResponse verification) {
        if (verification.institutionCode() == null && verification.institutionName() == null) {
            return "unknown";
        }
        if (verification.institutionName() == null) {
            return verification.institutionCode();
        }
        return verification.institutionCode() + " - " + verification.institutionName();
    }

    private static String decisionLabel(String decision) {
        if (decision == null) {
            return "PENDING";
        }
        return switch (decision) {
            case "VERIFIED" -> "VERIFIED";
            case "SUSPICIOUS" -> "SUSPICIOUS";
            case "INCONCLUSIVE" -> "INCONCLUSIVE";
            case "REQUIRES_MANUAL_REVIEW" -> "REQUIRES MANUAL REVIEW";
            default -> decision;
        };
    }

    private static String pretty(String value) {
        return value == null ? "" : value.replace('_', ' ');
    }

    private static String prettyField(String field) {
        if (field == null) {
            return "";
        }
        return switch (field) {
            case "cgpa" -> "CGPA";
            case "passingYear" -> "Passing year";
            case "studentName" -> "Student name";
            case "registerNumber" -> "Register number";
            case "certificateId" -> "Certificate ID";
            case "course" -> "Course";
            case "department" -> "Department";
            default -> field;
        };
    }

    private static String number(Double value) {
        return value == null ? "n/a" : String.format("%.2f", value);
    }

    private static String percent(Double value) {
        return value == null ? "n/a" : Math.round(value * 100) + "%";
    }

    private static String orUnknown(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }

    // ------------------------------------------------------------------
    // Page layout
    // ------------------------------------------------------------------

    private static final class Pdf implements AutoCloseable {

        private static final float LEFT = 50f;
        private static final float RIGHT = 545f;
        private static final float BOTTOM = 58f;
        private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
        private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();

        private static final PDColor ACCENT = rgb(29, 78, 216);
        private static final PDColor INK = rgb(15, 23, 42);
        private static final PDColor MUTED = rgb(100, 116, 139);
        private static final PDColor BORDER = rgb(226, 232, 240);
        private static final PDColor HEADER_FILL = rgb(241, 245, 249);
        private static final PDColor NOTE_FILL = rgb(248, 250, 252);

        private static final PDColor GREEN = rgb(21, 128, 61);
        private static final PDColor GREEN_FILL = rgb(240, 253, 244);
        private static final PDColor RED = rgb(185, 28, 28);
        private static final PDColor RED_FILL = rgb(254, 242, 242);
        private static final PDColor AMBER = rgb(180, 83, 9);
        private static final PDColor AMBER_FILL = rgb(255, 251, 235);
        private static final PDColor SLATE = rgb(71, 85, 105);
        private static final PDColor SLATE_FILL = rgb(241, 245, 249);

        private static final float[] EVIDENCE_WIDTHS = {100f, 82f, 45f, 45f, 223f};

        private final PDDocument document = new PDDocument();
        private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private final String reference;

        private PDPageContentStream stream;
        private float y;

        Pdf(String reference) throws IOException {
            this.reference = reference;
            stream = openPage();
            fillRect(0, PAGE_HEIGHT - 5f, PAGE_WIDTH, 5f, ACCENT);
            y = 738f;
        }

        private PDPageContentStream openPage() throws IOException {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            return new PDPageContentStream(document, page);
        }

        private void nextPage() throws IOException {
            stream.close();
            stream = openPage();
            y = 792f;
            draw("Certificate Verification Report (continued)", bold, 8.5f, MUTED, LEFT, y);
            y -= 8f;
            rule(BORDER, 0.8f);
            y -= 14f;
        }

        void cover(String reference, LocalDateTime generatedAt, User user, VerificationResponse verification)
                throws IOException {
            draw("AMTVM  |  ADAPTIVE MULTI-EVIDENCE TRUST VECTOR MODEL",
                    bold, 7.5f, MUTED, LEFT, 810f);
            drawRight(reference, bold, 9f, ACCENT, RIGHT, 810f);
            drawRight("Generated " + generatedAt.format(STAMP), regular, 7.5f, MUTED, RIGHT, 798f);

            draw("Certificate Verification Report", bold, 19f, INK, LEFT, 776f);
            draw("Prepared by " + user.getFullName() + " (" + user.getUsername() + ")"
                    + "   |   Verification request #" + verification.requestId(),
                    regular, 8.5f, MUTED, LEFT, 760f);
            y = 748f;
            rule(BORDER, 1f);
            y = 734f;
        }

        void section(String title) throws IOException {
            ensure(36f);
            y -= 19f;
            draw(title.toUpperCase(), bold, 10f, ACCENT, LEFT, y);
            y -= 5f;
            rule(BORDER, 0.8f);
            y -= 10f;
        }

        void keyValue(String label, String value) throws IOException {
            List<String> lines = wrap(value, RIGHT - 165f, regular, 9.5f);
            if (lines.isEmpty()) {
                lines = List.of("");
            }
            ensure(lines.size() * 13f + 4f);

            draw(label, regular, 8.5f, MUTED, LEFT, y - 10f);
            float baseline = y - 10f;
            for (String line : lines) {
                draw(line, regular, 9.5f, INK, 165f, baseline);
                baseline -= 12f;
            }
            y -= lines.size() * 12.5f + 2f;
        }

        void decisionBanner(String decision, String reason, String score, String confidence, String coverage)
                throws IOException {
            float height = 60f;
            ensure(height + 8f);

            PDColor strong = strongFor(decision);
            fillRect(LEFT, y - height, RIGHT - LEFT, height, fillFor(decision));
            fillRect(LEFT, y - height, 4f, height, strong);

            draw(decisionLabel(decision), bold, 14f, strong, LEFT + 14f, y - 24f);
            drawRight("Score " + score + "     Confidence " + confidence + "     Evidence " + coverage,
                    bold, 8.5f, INK, RIGHT - 12f, y - 22f);

            List<String> lines = wrap("Reason: " + orUnknown(reason), RIGHT - LEFT - 30f, regular, 8.8f);
            float baseline = y - 42f;
            for (String line : lines) {
                draw(line, regular, 8.8f, INK, LEFT + 14f, baseline);
                baseline -= 11f;
            }
            y -= height + 6f;
        }

        void evidenceTable(List<EvidenceView> rows) throws IOException {
            drawEvidenceHeader();
            for (EvidenceView evidence : rows) {
                List<String> why = wrap(evidence.explanation(), EVIDENCE_WIDTHS[4] - 12f, regular, 8f);
                if (why.isEmpty()) {
                    why = List.of("");
                }
                float height = why.size() * 10.5f + 7f;
                if (y - height < BOTTOM) {
                    nextPage();
                    drawEvidenceHeader();
                }

                float x = LEFT;
                draw(pretty(evidence.type()), bold, 8.2f, INK, x + 6f, y - 12f);
                x += EVIDENCE_WIDTHS[0];
                badge(evidence.status(), x + 6f, y, EVIDENCE_WIDTHS[1] - 12f);
                x += EVIDENCE_WIDTHS[1];
                drawRight(number(evidence.trustValue()), regular, 8.2f, INK,
                        x + EVIDENCE_WIDTHS[2] - 8f, y - 12f);
                x += EVIDENCE_WIDTHS[2];
                drawRight(evidence.weight() > 0 ? Math.round(evidence.weight() * 100) + "%" : "-",
                        regular, 8.2f, MUTED, x + EVIDENCE_WIDTHS[3] - 8f, y - 12f);
                x += EVIDENCE_WIDTHS[3];
                float baseline = y - 11f;
                for (String line : why) {
                    draw(line, regular, 8f, MUTED, x + 6f, baseline);
                    baseline -= 10.5f;
                }

                y -= height;
                rule(BORDER, 0.6f);
            }
            y -= 2f;
        }

        private void drawEvidenceHeader() throws IOException {
            ensure(22f);
            fillRect(LEFT, y - 20f, RIGHT - LEFT, 20f, HEADER_FILL);
            String[] labels = {"CHECK", "RESULT", "TRUST", "VOTE", "WHY"};
            float x = LEFT;
            for (int i = 0; i < labels.length; i++) {
                draw(labels[i], bold, 7.5f, MUTED, x + 6f, y - 13f);
                x += EVIDENCE_WIDTHS[i];
            }
            y -= 20f;
            rule(BORDER, 0.6f);
        }

        void conflicts(List<ConflictView> conflicts) throws IOException {
            if (conflicts.isEmpty()) {
                draw("No contradictions were found.", regular, 9f, MUTED, LEFT, y - 10f);
                y -= 18f;
                return;
            }
            for (ConflictView conflict : conflicts) {
                List<String> lines = wrap(conflict.message(), RIGHT - (LEFT + 80f), regular, 8.3f);
                float height = 20f + lines.size() * 10f;
                ensure(height + 4f);

                draw("[" + pretty(conflict.severity()) + "]", bold, 7.5f,
                        strongForSeverity(conflict.severity()), LEFT, y - 11f);
                draw(prettyField(conflict.field()), bold, 8.8f, INK, LEFT + 80f, y - 11f);
                float baseline = y - 25f;
                for (String line : lines) {
                    draw(line, regular, 8.3f, INK, LEFT + 80f, baseline);
                    baseline -= 10f;
                }
                y -= height;
                rule(BORDER, 0.6f);
            }
            y -= 2f;
        }

        void paragraph(String text) throws IOException {
            List<String> lines = wrap(text, RIGHT - LEFT, regular, 9.2f);
            ensure(lines.size() * 11.5f + 4f);
            float baseline = y - 9f;
            for (String line : lines) {
                draw(line, regular, 9.2f, INK, LEFT, baseline);
                baseline -= 11.5f;
            }
            y -= lines.size() * 11.5f + 5f;
        }

        void note(String text) throws IOException {
            List<String> lines = wrap(text, RIGHT - LEFT - 20f, regular, 8.3f);
            float height = lines.size() * 10f + 12f;
            ensure(height + 4f);

            fillRect(LEFT, y - height, RIGHT - LEFT, height, NOTE_FILL);
            strokeRect(LEFT, y - height, RIGHT - LEFT, height, BORDER, 0.7f);

            float baseline = y - 13f;
            for (String line : lines) {
                draw(line, regular, 8.3f, SLATE, LEFT + 10f, baseline);
                baseline -= 10f;
            }
            y -= height + 4f;
        }

        private void badge(String status, float x, float top, float maxWidth) throws IOException {
            String label = pretty(status);
            float size = 7.5f;
            float width = Math.min(width(label, bold, size) + 10f, maxWidth);
            fillRect(x, top - 14f, width, 13f, badgeFill(status));
            draw(label, bold, size, badgeText(status), x + 5f, top - 10.5f);
        }

        void finish(Path file) throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }

            int total = document.getNumberOfPages();
            for (int index = 0; index < total; index++) {
                PDPage page = document.getPage(index);
                try (PDPageContentStream footer = new PDPageContentStream(
                        document, page, AppendMode.APPEND, true, true)) {
                    footer.setStrokingColor(BORDER);
                    footer.setLineWidth(0.6f);
                    footer.moveTo(LEFT, 40f);
                    footer.lineTo(RIGHT, 40f);
                    footer.stroke();

                    drawOn(footer, "AMTVM research prototype - mock academic data only",
                            regular, 7.2f, MUTED, LEFT, 30f);
                    String right = reference + "   |   Page " + (index + 1) + " of " + total;
                    float textWidth = width(right, regular, 7.2f);
                    drawOn(footer, right, regular, 7.2f, MUTED, RIGHT - textWidth, 30f);
                }
            }

            document.save(file.toFile());
        }

        // --------------------------------------------------------------
        // Drawing primitives
        // --------------------------------------------------------------

        private void ensure(float needed) throws IOException {
            if (y - needed < BOTTOM) {
                nextPage();
            }
        }

        private void draw(String text, PDType1Font font, float size, PDColor color, float x, float baseline)
                throws IOException {
            drawOn(stream, text, font, size, color, x, baseline);
        }

        private static void drawOn(PDPageContentStream target, String text, PDType1Font font, float size,
                                   PDColor color, float x, float baseline) throws IOException {
            target.setNonStrokingColor(color);
            target.beginText();
            target.setFont(font, size);
            target.newLineAtOffset(x, baseline);
            target.showText(ReportText.safe(text));
            target.endText();
        }

        private void drawRight(String text, PDType1Font font, float size, PDColor color, float right,
                               float baseline) throws IOException {
            draw(text, font, size, color, right - width(text, font, size), baseline);
        }

        private void fillRect(float x, float bottom, float width, float height, PDColor color)
                throws IOException {
            stream.setNonStrokingColor(color);
            stream.addRect(x, bottom, width, height);
            stream.fill();
        }

        private void strokeRect(float x, float bottom, float width, float height, PDColor color,
                                float lineWidth) throws IOException {
            stream.setStrokingColor(color);
            stream.setLineWidth(lineWidth);
            stream.addRect(x, bottom, width, height);
            stream.stroke();
        }

        private void rule(PDColor color, float lineWidth) throws IOException {
            stream.setStrokingColor(color);
            stream.setLineWidth(lineWidth);
            stream.moveTo(LEFT, y);
            stream.lineTo(RIGHT, y);
            stream.stroke();
        }

        private float width(String text, PDType1Font font, float size) throws IOException {
            return font.getStringWidth(ReportText.safe(text)) / 1000f * size;
        }

        private List<String> wrap(String text, float maxWidth, PDType1Font font, float size)
                throws IOException {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isBlank()) {
                return lines;
            }
            for (String paragraph : text.split("\\R")) {
                StringBuilder current = new StringBuilder();
                for (String word : ReportText.safe(paragraph).trim().split("\\s+")) {
                    if (word.isEmpty()) {
                        continue;
                    }
                    String candidate = current.length() == 0 ? word : current + " " + word;
                    if (width(candidate, font, size) <= maxWidth) {
                        current.setLength(0);
                        current.append(candidate);
                        continue;
                    }
                    if (current.length() > 0) {
                        lines.add(current.toString());
                        current.setLength(0);
                    }
                    String rest = word;
                    while (width(rest, font, size) > maxWidth && rest.length() > 1) {
                        int cut = rest.length();
                        while (cut > 1 && width(rest.substring(0, cut), font, size) > maxWidth) {
                            cut--;
                        }
                        lines.add(rest.substring(0, cut));
                        rest = rest.substring(cut);
                    }
                    current.append(rest);
                }
                if (current.length() > 0) {
                    lines.add(current.toString());
                }
            }
            return lines;
        }

        private static PDColor strongFor(String decision) {
            if (decision == null) {
                return SLATE;
            }
            return switch (decision) {
                case "VERIFIED" -> GREEN;
                case "SUSPICIOUS" -> RED;
                case "REQUIRES_MANUAL_REVIEW" -> AMBER;
                default -> SLATE;
            };
        }

        private static PDColor fillFor(String decision) {
            if (decision == null) {
                return SLATE_FILL;
            }
            return switch (decision) {
                case "VERIFIED" -> GREEN_FILL;
                case "SUSPICIOUS" -> RED_FILL;
                case "REQUIRES_MANUAL_REVIEW" -> AMBER_FILL;
                default -> SLATE_FILL;
            };
        }

        private static PDColor strongForSeverity(String severity) {
            if (severity == null) {
                return SLATE;
            }
            return switch (severity) {
                case "HARD_FAIL", "CRITICAL" -> RED;
                case "MAJOR" -> AMBER;
                default -> SLATE;
            };
        }

        private static PDColor badgeFill(String status) {
            if (status == null) {
                return SLATE_FILL;
            }
            return switch (status) {
                case "MATCH", "VALID" -> GREEN_FILL;
                case "PARTIAL_MATCH" -> AMBER_FILL;
                case "MISMATCH", "INVALID", "DUPLICATE_FOUND", "ERROR" -> RED_FILL;
                default -> SLATE_FILL;
            };
        }

        private static PDColor badgeText(String status) {
            if (status == null) {
                return SLATE;
            }
            return switch (status) {
                case "MATCH", "VALID" -> GREEN;
                case "PARTIAL_MATCH" -> AMBER;
                case "MISMATCH", "INVALID", "DUPLICATE_FOUND", "ERROR" -> RED;
                default -> SLATE;
            };
        }

        private static PDColor rgb(int red, int green, int blue) {
            return new PDColor(new float[]{red / 255f, green / 255f, blue / 255f}, PDDeviceRGB.INSTANCE);
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
            document.close();
        }
    }
}
