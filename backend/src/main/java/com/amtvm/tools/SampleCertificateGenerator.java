package com.amtvm.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Generates the small demo dataset used for manual testing.
 *
 * <p><strong>These are fabricated documents.</strong> No real student data is used.
 * They are deliberately varied so the main AMTVM scenarios can be exercised:</p>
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

    private static final String INSTITUTION = "Demo Institute of Technology";
    private static final String CITY = "Chennai, Tamil Nadu";

    private SampleCertificateGenerator() {
    }

    public static void main(String[] args) throws Exception {
        Path outDir = Paths.get(args.length > 0 ? args[0] : "../sample-data/certificates")
                .toAbsolutePath().normalize();
        Files.createDirectories(outDir);

        String qrOriginal = CertificatePdfFactory.signedQr(
                "DIT-2025-0001", "21CS001", "DIT", "2025-06-15");
        String qrUnknown = CertificatePdfFactory.signedQr(
                "UNKNOWN-0001", "99XX999", "DIT", "2025-06-15");

        Path original = outDir.resolve("original_arun_kumar.pdf");
        CertificatePdfFactory.write(original, INSTITUTION, CITY,
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        CertificatePdfFactory.write(outDir.resolve("tampered_cgpa_arun.pdf"), INSTITUTION, CITY,
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.90", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        CertificatePdfFactory.write(outDir.resolve("tampered_name_arun.pdf"), INSTITUTION, CITY,
                "Arun Kumaar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", qrOriginal);

        CertificatePdfFactory.write(outDir.resolve("no_qr_arun.pdf"), INSTITUTION, CITY,
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", null);

        CertificatePdfFactory.write(outDir.resolve("unknown_register_arun.pdf"), INSTITUTION, CITY,
                "Arun Kumar", "99XX999", "B.E. Computer Science", "Computer Science",
                "9.50", "2025", "UNKNOWN-0001", "15 June 2025", qrUnknown);

        Files.copy(original, outDir.resolve("duplicate_original.pdf"), StandardCopyOption.REPLACE_EXISTING);

        CertificatePdfFactory.renderToPng(original, outDir.resolve("scanned_arun_kumar.png"), 150);

        System.out.println("Generated sample certificates in: " + outDir);
        try (var files = Files.list(outDir)) {
            files.sorted().forEach(file -> System.out.println("  - " + file.getFileName()));
        }
    }
}
