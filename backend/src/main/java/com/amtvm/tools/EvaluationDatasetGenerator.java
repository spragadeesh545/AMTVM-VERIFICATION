package com.amtvm.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import com.amtvm.evaluation.EvaluationCase;
import com.amtvm.evaluation.Expected;

/**
 * Builds the labelled evaluation dataset.
 *
 * <p>Every document is synthetic. The set is small on purpose: each case isolates one
 * behaviour so the results table can be read line by line during a viva.</p>
 *
 * <p>The files are written once and then reused. Deleting the directory and running
 * the evaluation again regenerates the whole set.</p>
 */
public final class EvaluationDatasetGenerator {

    private static final String DIT = "Demo Institute of Technology";
    private static final String DIT_CITY = "Chennai, Tamil Nadu";
    private static final String SCE = "Sample College of Engineering";
    private static final String SCE_CITY = "Coimbatore, Tamil Nadu";
    private static final String MIS = "Mock Institute of Science";
    private static final String MIS_CITY = "Bengaluru, Karnataka";

    private static final List<EvaluationCase> CASES = List.of(
            new EvaluationCase("G01", "genuine_arun.pdf", Expected.GENUINE,
                    "Genuine DIT certificate", true,
                    "All fields match the trusted record; QR and signature are valid."),
            new EvaluationCase("G02", "genuine_divya.pdf", Expected.GENUINE,
                    "Genuine DIT certificate", true,
                    "A second student with a different trusted record."),
            new EvaluationCase("G03", "genuine_rahul.pdf", Expected.GENUINE,
                    "Genuine DIT certificate", true,
                    "A different course, department and passing year."),
            new EvaluationCase("G04", "genuine_no_qr.pdf", Expected.GENUINE,
                    "Genuine, no QR code", true,
                    "QR and signature are unavailable; the trusted record must still confirm it."),
            new EvaluationCase("G05", "genuine_scanned.png", Expected.GENUINE,
                    "Genuine scan (OCR)", true,
                    "Image-only copy that exercises OCR and QR decoding from pixels."),
            new EvaluationCase("G06", "genuine_sce.pdf", Expected.GENUINE,
                    "Genuine, manual-channel issuer", true,
                    "The issuer has a record but no API signature key."),
            new EvaluationCase("G07", "robust_low_dpi.png", Expected.GENUINE,
                    "Genuine, low-resolution scan", true,
                    "A 100 DPI image: text and QR must still be readable, or the case must stay inconclusive rather than become suspicious."),
            new EvaluationCase("G08", "robust_rotated_90.png", Expected.GENUINE,
                    "Genuine, rotated scan", true,
                    "A sideways scan that exercises QR decoding and OCR on an unrotated image."),
            new EvaluationCase("G09", "robust_noisy.png", Expected.GENUINE,
                    "Genuine, noisy scan", true,
                    "Salt-and-pepper noise; the median clean-up retry must recover the text and QR."),
            new EvaluationCase("G10", "robust_multipage.pdf", Expected.GENUINE,
                    "Genuine, extra blank page", true,
                    "The certificate is page 1 and page 2 is blank; a second page must not change the decision."),
            new EvaluationCase("G11", "robust_unreadable_qr.pdf", Expected.GENUINE,
                    "Genuine, unreadable QR payload", true,
                    "The QR decodes but is not a valid payload; QR and signature become unavailable, not fraudulent."),
            new EvaluationCase("F01", "fraud_cgpa.pdf", Expected.FRAUDULENT,
                    "CGPA altered", true,
                    "QR copied unchanged, so only the record comparison can catch it."),
            new EvaluationCase("F02", "fraud_name.pdf", Expected.FRAUDULENT,
                    "Name altered", true,
                    "A one-letter change; the record comparison reports a material conflict."),
            new EvaluationCase("F03", "fraud_year.pdf", Expected.FRAUDULENT,
                    "Passing year altered", true,
                    "A decisive numeric field."),
            new EvaluationCase("F04", "fraud_course.pdf", Expected.FRAUDULENT,
                    "Course altered", true,
                    "A material text field."),
            new EvaluationCase("F05", "fraud_department.pdf", Expected.FRAUDULENT,
                    "Department altered", true,
                    "A material text field."),
            new EvaluationCase("F06", "fraud_register_other.pdf", Expected.FRAUDULENT,
                    "Register number swapped", true,
                    "The document points at another real student's record."),
            new EvaluationCase("F07", "fraud_signature.pdf", Expected.FRAUDULENT,
                    "Corrupted signature", true,
                    "The payload is well formed but the signature does not verify."),
            new EvaluationCase("F08", "fraud_qr_register.pdf", Expected.FRAUDULENT,
                    "QR contradicts the document", true,
                    "A valid signature, but the payload names a different certificate."),
            new EvaluationCase("F09", "fraud_consistency.pdf", Expected.FRAUDULENT,
                    "Impossible CGPA", true,
                    "A CGPA outside 0-10 together with a record mismatch."),
            new EvaluationCase("U01", "unverifiable_unknown_register.pdf", Expected.UNVERIFIABLE,
                    "Unknown register number", true,
                    "No trusted record exists, so the system must not guess."),
            new EvaluationCase("U02", "unverifiable_issuer_none.pdf", Expected.UNVERIFIABLE,
                    "Issuer has no verification channel", true,
                    "A record exists, but the issuer cannot be verified."),
            new EvaluationCase("B01", "genuine_duplicate.pdf", Expected.GENUINE,
                    "Duplicate of G01", false,
                    "An exact re-upload; the model downgrades it to manual review by policy.")
    );

    private EvaluationDatasetGenerator() {
    }

    public static List<EvaluationCase> cases() {
        return CASES;
    }

    /**
     * Generates the files if any are missing, then returns the case list.
     */
    public static List<EvaluationCase> generateIfMissing(Path directory) throws IOException {
        Files.createDirectories(directory);
        if (!allPresent(directory)) {
            generate(directory);
        }
        return CASES;
    }

    /**
     * Writes the complete dataset, replacing any existing files.
     */
    public static void generate(Path directory) throws IOException {
        Files.createDirectories(directory);

        String qrArun = CertificatePdfFactory.signedQr(
                "DIT-2025-0001", "21CS001", "DIT", "2025-06-15");
        String qrDivya = CertificatePdfFactory.signedQr(
                "DIT-2025-0002", "21CS002", "DIT", "2025-06-15");
        String qrRahul = CertificatePdfFactory.signedQr(
                "DIT-2024-0010", "21EC010", "DIT", "2024-06-15");
        String qrSce = CertificatePdfFactory.unsignedQr(
                "SCE-2025-0045", "22ME045", "SCE", "2025-06-15");
        String qrMis = CertificatePdfFactory.unsignedQr(
                "MIS-2024-0100", "20CS100", "MIS", "2024-06-15");
        String qrUnknown = CertificatePdfFactory.signedQr(
                "UNKNOWN-0001", "99XX999", "DIT", "2025-06-15");
        String qrBadSignature = CertificatePdfFactory.corruptedSignatureQr(
                "DIT-2025-0001", "21CS001", "DIT", "2025-06-15");
        String qrOtherCertificate = CertificatePdfFactory.signedQr(
                "ZZZ-0000-0000", "99XX999", "DIT", "2025-06-15");

        Path arun = directory.resolve("genuine_arun.pdf");
        write(arun, DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("genuine_divya.pdf"), DIT, DIT_CITY, "Divya R", "21CS002",
                "B.E. Computer Science", "Computer Science", "9.10", "2025",
                "DIT-2025-0002", "15 June 2025", qrDivya);

        write(directory.resolve("genuine_rahul.pdf"), DIT, DIT_CITY, "Rahul Menon", "21EC010",
                "B.E. Electronics and Communication", "Electronics", "7.95", "2024",
                "DIT-2024-0010", "15 June 2024", qrRahul);

        write(directory.resolve("genuine_no_qr.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", null);

        CertificatePdfFactory.renderToPng(arun, directory.resolve("genuine_scanned.png"), 150);

        write(directory.resolve("genuine_sce.pdf"), SCE, SCE_CITY, "Priya S", "22ME045",
                "B.E. Mechanical Engineering", "Mechanical", "8.25", "2025",
                "SCE-2025-0045", "15 June 2025", qrSce);

        // Harder genuine copies. Each isolates one real-world imperfection so the
        // evaluation shows whether the pipeline degrades to INCONCLUSIVE (honest) or
        // wrongly calls a genuine document SUSPICIOUS.
        ScanVariants.render(arun, directory.resolve("robust_low_dpi.png"), 100);

        Path rotated = directory.resolve("robust_rotated_90.png");
        ScanVariants.render(arun, rotated, 200);
        ScanVariants.rotate90Clockwise(rotated, rotated);

        Path noisy = directory.resolve("robust_noisy.png");
        ScanVariants.render(arun, noisy, 200);
        ScanVariants.addSaltAndPepperNoise(noisy, noisy, 0.02, 42L);

        ScanVariants.appendBlankPage(arun, directory.resolve("robust_multipage.pdf"));

        write(directory.resolve("robust_unreadable_qr.pdf"), DIT, DIT_CITY,
                "Arun Kumar", "21CS001", "B.E. Computer Science", "Computer Science",
                "8.80", "2025", "DIT-2025-0001", "15 June 2025", "HELLO-NOT-JSON");

        write(directory.resolve("fraud_cgpa.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.90", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_name.pdf"), DIT, DIT_CITY, "Arun Kumaar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_year.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2024",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_course.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.Tech Information Technology", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_department.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Information Technology", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_register_other.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS002",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("fraud_signature.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrBadSignature);

        write(directory.resolve("fraud_qr_register.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025",
                "DIT-2025-0001", "15 June 2025", qrOtherCertificate);

        write(directory.resolve("fraud_consistency.pdf"), DIT, DIT_CITY, "Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "12.50", "2025",
                "DIT-2025-0001", "15 June 2025", qrArun);

        write(directory.resolve("unverifiable_unknown_register.pdf"), DIT, DIT_CITY,
                "Arun Kumar", "99XX999", "B.E. Computer Science", "Computer Science",
                "9.50", "2025", "UNKNOWN-0001", "15 June 2025", qrUnknown);

        write(directory.resolve("unverifiable_issuer_none.pdf"), MIS, MIS_CITY,
                "Sneha M", "20CS100", "B.Sc Computer Science", "Computer Science",
                "8.05", "2024", "MIS-2024-0100", "15 June 2024", qrMis);

        // Byte-identical copy, generated last so the duplicate case sees exactly one
        // earlier upload of the same fingerprint.
        Files.copy(arun, directory.resolve("genuine_duplicate.pdf"),
                StandardCopyOption.REPLACE_EXISTING);
    }

    private static void write(Path target, String institution, String city,
                              String name, String registerNumber, String course,
                              String department, String cgpa, String passingYear,
                              String certificateId, String issuedOn, String qrPayload)
            throws IOException {
        CertificatePdfFactory.write(target, institution, city, name, registerNumber, course,
                department, cgpa, passingYear, certificateId, issuedOn, qrPayload);
    }

    private static boolean allPresent(Path directory) {
        return CASES.stream().allMatch(testCase ->
                Files.isRegularFile(directory.resolve(testCase.filename())));
    }
}
