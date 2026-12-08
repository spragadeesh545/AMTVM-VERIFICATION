package com.amtvm.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates a synthetic certificate for a trusted record that was added through
 * the administration screen.
 *
 * <p><strong>These documents are fabricated.</strong> Use them only to exercise
 * the prototype. The generated PDF matches one record so the verifier can see a
 * trusted-record match; a byte-identical copy is written next to it so the
 * duplicate evidence can be triggered by uploading the copy second.</p>
 *
 * <p>Run from the {@code backend} directory:</p>
 * <pre>
 * mvn -q compile exec:java -Dexec.mainClass=com.amtvm.tools.RecordCertificateGenerator ^
 *   -Dexec.args="--institution DIT --name kumar --register 21CS003 --course B.E --department CSE --cgpa 8.90 --year 2025 --cert DIT-25-206"
 * </pre>
 *
 * <p>Only the mock institution {@code DIT} has a demo signing key. Certificates
 * for {@code SCE} or {@code MIS} are generated with an unsigned QR code, which
 * is honest: the prototype cannot prove those signatures.</p>
 */
public final class RecordCertificateGenerator {

    private record InstitutionInfo(String name, String city) {
    }

    private static final Map<String, InstitutionInfo> INSTITUTIONS = Map.of(
            "DIT", new InstitutionInfo("Demo Institute of Technology", "Chennai, Tamil Nadu"),
            "SCE", new InstitutionInfo("Sample College of Engineering", "Coimbatore, Tamil Nadu"),
            "MIS", new InstitutionInfo("Mock Institute of Science", "Bengaluru, Karnataka"));

    private RecordCertificateGenerator() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> options = parse(args);
        if (options.containsKey("help")) {
            printUsage();
            return;
        }

        String code = required(options, "institution", "DIT").toUpperCase(Locale.ROOT);
        InstitutionInfo institution = INSTITUTIONS.get(code);
        if (institution == null) {
            throw new IllegalArgumentException(
                    "Unknown institution '" + code + "'. Use one of " + INSTITUTIONS.keySet() + ".");
        }

        String name = required(options, "name", null);
        String registerNumber = required(options, "register", null);
        String course = required(options, "course", null);
        String department = options.getOrDefault("department", "");
        String cgpa = options.getOrDefault("cgpa", "");
        String yearText = options.getOrDefault("year", String.valueOf(LocalDate.now().getYear()));
        int year = parseYear(yearText);
        String issuedAt = year + "-06-15";
        String certificateId = options.getOrDefault("cert",
                code + "-" + year + "-" + registerNumber.replaceAll("[^A-Za-z0-9]", ""));

        String qrPayload = "DIT".equals(code)
                ? CertificatePdfFactory.signedQr(certificateId, registerNumber, code, issuedAt)
                : CertificatePdfFactory.unsignedQr(certificateId, registerNumber, code, issuedAt);

        Path target = target(options, registerNumber, certificateId);
        Files.createDirectories(target.toAbsolutePath().getParent());

        CertificatePdfFactory.write(target, institution.name(), institution.city(),
                name, registerNumber, course, department, cgpa, yearText,
                certificateId, "15 June " + year, qrPayload);

        Path duplicate = duplicateOf(target);
        Files.copy(target, duplicate, StandardCopyOption.REPLACE_EXISTING);

        System.out.println("Generated synthetic certificate files:");
        System.out.println("  original : " + target.toAbsolutePath());
        System.out.println("  duplicate: " + duplicate.toAbsolutePath());
        System.out.println();
        System.out.println("Record used:");
        System.out.println("  institution : " + code + " (" + institution.name() + ")");
        System.out.println("  name        : " + name);
        System.out.println("  register    : " + registerNumber);
        System.out.println("  course      : " + course);
        System.out.println("  department  : " + department);
        System.out.println("  CGPA        : " + cgpa);
        System.out.println("  year        : " + year);
        System.out.println("  certificate : " + certificateId);
        System.out.println();
        if ("DIT".equals(code)) {
            System.out.println("The QR code is signed with the mock DIT key, so the signature check can pass.");
        } else {
            System.out.println("WARNING: only DIT has a mock signing key. The QR code is unsigned, so the");
            System.out.println("signature evidence will be unavailable for " + code + ".");
        }
        System.out.println();
        System.out.println("How to test:");
        System.out.println("  1. Sign in as the verifier and upload the ORIGINAL file.");
        System.out.println("  2. Upload the DUPLICATE file as a new upload.");
        System.out.println("  3. The second verification reports DUPLICATE_FOUND and lowers the score.");
        System.out.println();
        System.out.println("These are fabricated documents for the AMTVM prototype, not real certificates.");
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int index = 0; index < args.length; index++) {
            String token = args[index];
            if ("--help".equals(token) || "-h".equals(token)) {
                options.put("help", "true");
                continue;
            }
            if (!token.startsWith("--")) {
                throw new IllegalArgumentException(
                        "Unexpected argument '" + token + "'. Use --key value pairs; --help for usage.");
            }
            if (index + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for " + token);
            }
            options.put(token.substring(2), args[++index]);
        }
        return options;
    }

    private static String required(Map<String, String> options, String key, String fallback) {
        String value = options.getOrDefault(key, fallback);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("--" + key + " is required. Use --help for usage.");
        }
        return value.trim();
    }

    private static int parseYear(String value) {
        try {
            int year = Integer.parseInt(value.trim());
            if (year < 1950 || year > 2100) {
                throw new IllegalArgumentException("--year must be between 1950 and 2100.");
            }
            return year;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("--year must be a number, for example 2025.");
        }
    }

    private static Path target(Map<String, String> options, String registerNumber, String certificateId) {
        String explicit = options.get("out");
        if (explicit != null && !explicit.isBlank()) {
            return Paths.get(explicit).toAbsolutePath().normalize();
        }

        Path workingDirectory = Paths.get("").toAbsolutePath();
        Path projectRoot = workingDirectory.getFileName() != null
                && "backend".equalsIgnoreCase(workingDirectory.getFileName().toString())
                        ? workingDirectory.getParent()
                        : workingDirectory;

        String filename = safe(registerNumber) + "_" + safe(certificateId) + ".pdf";
        return projectRoot.resolve("sample-data").resolve("my-certificate").resolve(filename);
    }

    private static Path duplicateOf(Path target) {
        String filename = target.getFileName().toString();
        String duplicateName = filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                ? filename.substring(0, filename.length() - 4) + "_duplicate.pdf"
                : filename + "_duplicate";
        return target.resolveSibling(duplicateName);
    }

    private static String safe(String value) {
        String cleaned = value == null ? "" : value.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isBlank() ? "record" : cleaned;
    }

    private static void printUsage() {
        System.out.println("""
                Generates a synthetic certificate PDF for a trusted academic record.

                Required:
                  --name        Student name (must match the trusted record)
                  --register    Register number (must match the trusted record)
                  --course      Course (must match the trusted record)

                Optional:
                  --institution DIT (default), SCE or MIS
                  --department  Department
                  --cgpa        CGPA, for example 8.90
                  --year        Year of passing, default: current year
                  --cert        Certificate ID, default: <institution>-<year>-<register>
                  --out         Output PDF path, default: sample-data/my-certificate/
                  --help        Show this message

                Example (run from the backend directory):
                  mvn -q compile exec:java -Dexec.mainClass=com.amtvm.tools.RecordCertificateGenerator ^
                    -Dexec.args="--institution DIT --name kumar --register 21CS003 --course B.E --department CSE --cgpa 8.90 --year 2025 --cert DIT-25-206"
                """);
    }
}
