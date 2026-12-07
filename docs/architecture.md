# AMTVM — Architecture

## 1. High-level flow

```
HR / External Verifier
        |
        v
React.js Frontend  (port 5173)
        |
        v
Spring Boot REST API  (port 8080)
        |
        v
Certificate Upload & Validation
        |
        v
PDF Extraction / OCR / QR Extraction
        |
        v
Evidence Verification Layer
        |
        +-------------------------------+
        |                               |
        v                               v
Academic Record Comparison      Document Integrity Checks
        |                       (QR / Signature / SHA-256 / Duplicate / Consistency)
        |                               |
        +---------------+---------------+
                        |
                        v
              AMTVM Evaluation Engine
                        |
                        v
                Evidence Trust Values
                        |
                        v
                  Trust Vector
                        |
                        v
                Conflict Detection
                        |
                        v
                 Adaptive Weighting
                        |
                        v
                Trust Score and Decision
                        |
                        v
              Explainable Verification Report
                        |
                        v
                  MySQL Database
```

## 2. Backend module map

| # | Module | Package | Responsibility |
|---|---|---|---|
| 1 | Authentication | `auth` | Login, token issuing, session identity |
| 2 | User & Role Management | `user` | Accounts, roles, RBAC |
| 3 | Certificate Upload | `certificate` | File validation, safe storage, metadata |
| 4 | Document Extraction | `extraction` | PDFBox text, Tesseract OCR |
| 5 | QR & Signature Verification | `extraction`, `evidence` | ZXing decode, JCA signature check |
| 6 | Academic Record Verification | `academicrecord`, `evidence` | Field-by-field comparison |
| 7 | Integrity & Duplicate Detection | `evidence` | SHA-256 fingerprint, duplicate lookup |
| 8 | AMTVM Trust Evaluation | `engine` | Trust values, weighting, scoring |
| 9 | Conflict Detection | `engine` | Contradiction identification |
| 10 | Verification Report | `report` | Explainable report generation |
| 11 | Verification History | `verification` | Request history and retrieval |
| 12 | Institution & Record Management | `institution`, `academicrecord` | Mock institutions and records |

## 3. Design rules

1. **`engine` is framework-free.** No Spring annotations, no JPA, no HTTP. It accepts
   plain value objects and returns plain results. This makes it unit-testable and keeps
   the research contribution separate from infrastructure.
2. **Evidence modules share one contract.** Every evidence source returns
   `EvidenceResult(type, available, status, trustValue, explanation, details)`.
   The engine never knows how evidence was produced.
3. **Controllers stay thin.** They validate input and delegate; business logic lives in
   services.
4. **No secrets in source control.** Database credentials live in
   `application-local.yml`, which is git-ignored.
5. **Uploaded files are never trusted.** File type, size and name are validated; stored
   names are server-generated.

## 4. Evidence result contract (implemented in Phase 4)

```java
public record EvidenceResult(
    EvidenceType type,        // ACADEMIC_RECORD, OCR_TEXT, QR_CODE, SIGNATURE, HASH, DUPLICATE, CONSISTENCY
    boolean available,        // was this evidence source usable at all?
    EvidenceStatus status,    // MATCH, PARTIAL_MATCH, MISMATCH, VALID, INVALID, UNAVAILABLE, ERROR
    double trustValue,        // normalised 0.0 .. 1.0
    String explanation,       // human-readable reason
    Map<String, Object> details
) {}
```

`available == false` is a first-class state: it lowers confidence and can trigger
`INCONCLUSIVE`, but it never by itself implies fraud.

### Implemented modules (`com.amtvm.evidence`)

| Module | Logic | Inputs |
|---|---|---|
| `AcademicRecordEvidence` | Weighted field comparison: name 0.25, CGPA 0.25, course 0.20, department 0.15, year 0.15 | Trusted record |
| `OcrTextEvidence` | Source quality 0.45, field completeness 0.40, text length 0.15 | Extracted text |
| `QrCodeEvidence` | QR fields vs trusted record (or printed fields), 50/50 | QR payload |
| `SignatureEvidence` | Ed25519 verification of the canonical QR payload | QR payload, issuer key |
| `HashEvidence` | Recomputes SHA-256 of the stored file and compares with the recorded hash | Stored file |
| `DuplicateEvidence` | Counts earlier uploads with the same SHA-256 | Certificate table |
| `ConsistencyEvidence` | Eight internal plausibility checks (register format, CGPA range, year vs admission, issuer prefix, …) | Extracted fields |

All modules are pure functions of an `EvidenceContext`. None of them touches the
database, the network or the clock, so each is unit tested directly.


## 5. Database tables (Phase 2)

`users`, `roles`, `institutions`, `academic_records`, `certificates`,
`verification_requests`, `evidence_results`, `trust_vectors`, `verification_reports`,
`audit_logs`.

## 6. Security posture

- Passwords hashed with BCrypt; never stored or logged in plain text.
- Role-based access control: `ROLE_ADMIN`, `ROLE_VERIFIER`.
- Uploaded certificates stored outside the web root with generated filenames.
- All verification actions written to `audit_logs`.
- Student PII treated as sensitive; no PII in application logs.
