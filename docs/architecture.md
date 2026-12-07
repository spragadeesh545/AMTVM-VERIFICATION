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
| 8 | AMTVM Trust Evaluation | `trust` | Trust values, weighting, scoring |
| 9 | Conflict Detection | `trust` | Contradiction identification |
| 10 | Verification Report | `verification` | Explainable report generation |
| 11 | Verification History | `verification` | Request history and retrieval |
| 12 | Institution & Record Management | `institution`, `academicrecord` | Mock institutions and records |

## 3. Design rules

1. **`trust` is framework-free.** No Spring annotations, no JPA, no HTTP. It accepts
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
    EvidenceStatus status,    // MATCH, PARTIAL_MATCH, MISMATCH, VALID, INVALID, DUPLICATE_FOUND, UNAVAILABLE, ERROR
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


## 5. Trust model (implemented in Phase 5)

The engine lives in `com.amtvm.trust` and is a pure function:

```java
TrustVector evaluate(List<EvidenceResult> results, EvidenceContext context)
```

It reads no database, calls no network and looks at no clock, so every rule is unit
tested directly. `VerificationService` calls it and stores the output in
`trust_vectors` (`model_version = amtvm-1.0`).

### 5.1 Base weights

| Source | Weight | Reason |
|---|---|---|
| `ACADEMIC_RECORD` | 0.30 | The institution's own data — the strongest signal |
| `SIGNATURE` | 0.15 | Cryptographic proof of the payload's origin |
| `CONSISTENCY` | 0.13 | Internal plausibility only, never proof alone |
| `QR_CODE` | 0.12 | Binds document to payload, but a QR can be copied |
| `HASH` | 0.10 | Integrity at rest only |
| `OCR_TEXT` | 0.10 | A tool measurement, not authenticity |
| `DUPLICATE` | 0.10 | A fraud signal, but re-uploading is a common mistake |

Sum = 1.00. Evidence from the issuer outranks evidence the system generates itself.

### 5.2 Adaptation

1. **Availability.** Unusable sources lose their vote and the remaining weights are
   renormalised. `coverage = available weight / total weight`.
2. **OCR quality.** The record and QR comparisons read fields produced by OCR, so their
   weights are scaled by `0.5 + 0.5 × t_ocr`. Bad text makes those comparisons weaker.

### 5.3 Conflict detection

A contradiction is a fact, not an average, so it **caps** the score:

| Severity | Cause | Cap |
|---|---|---|
| `HARD_FAIL` | signature `INVALID`, stored hash `INVALID` | 0.20 |
| `CRITICAL` | CGPA, passing year or register number mismatch; name similarity below 0.50 | 0.45 (0.25 if two or more) |
| `MAJOR` | name, course or department mismatch; QR contradicts the document; consistency `MISMATCH` | 0.70 |

`score = min(weighted score, cap)`. A repeated file subtracts 0.08.

Without this rule the tampered-CGPA sample would score 0.925 and pass. One proven
falsehood must not be outvoted by six agreeing checks.

### 5.4 Confidence

```
confidence = coverage × agreement
agreement  = 1.00 (no conflict) | 0.70 (one conflict) | 0.50 (two or more)
```

Score answers *"how authentic does the evidence say this is?"*. Confidence answers
*"how much could we check, and did the checks agree?"*. They are reported separately.

### 5.5 Decision order

| # | Condition | Decision |
|---|---|---|
| 1 | `HARD_FAIL` conflict | `SUSPICIOUS` |
| 2 | `CRITICAL` conflict | `SUSPICIOUS` |
| 3 | `MAJOR` conflict | `REQUIRES MANUAL REVIEW` |
| 4 | Issuer channel `NONE` or unknown | `INCONCLUSIVE` — `ISSUER VERIFICATION UNAVAILABLE` |
| 5 | Issuer known but no record for this certificate | `INCONCLUSIVE` — `NO TRUSTED RECORD` |
| 6 | `coverage < 0.40` | `INCONCLUSIVE` |
| 7 | `score < 0.60` | `SUSPICIOUS` |
| 8 | `score ≥ 0.85` **and** `confidence ≥ 0.70` **and** record `MATCH` | `VERIFIED` |
| 9 | Otherwise | `REQUIRES MANUAL REVIEW` |

Rule 8 is why a valid QR code and a valid signature **cannot** produce `VERIFIED` on
their own: the issuer's own record must confirm the certificate.

### 5.6 Measured outcomes on the sample set

| File | Score | Confidence | Decision |
|---|---|---|---|
| `original_arun_kumar.pdf` | 1.00 | 1.00 | `VERIFIED` |
| `tampered_cgpa_arun.pdf` | 0.45 | 0.70 | `SUSPICIOUS` |
| `tampered_name_arun.pdf` | 0.70 | 0.70 | `REQUIRES MANUAL REVIEW` |
| `no_qr_arun.pdf` | 1.00 | 0.73 | `VERIFIED` (lower confidence) |
| `unknown_register_arun.pdf` | 0.95 | 0.70 | `INCONCLUSIVE` |
| `scanned_arun_kumar.png` | 0.99 | 1.00 | `VERIFIED` |
| `duplicate_original.pdf` | 0.84 | 1.00 | `REQUIRES MANUAL REVIEW` |

The thresholds sit in the gaps between these observed clusters. `TrustEngineTest`
covers every decision path, both boundary conditions and the "QR + signature alone"
rule.

## 6. Result, report and history (implemented in Phase 6)

### 6.1 Endpoints

| Method | Path | Behaviour |
|---|---|---|
| `GET` | `/api/verifications` | History, newest first. Verifiers see their own runs; administrators see all. |
| `GET` | `/api/verifications/{id}` | Full stored result, including the engine's reason, coverage and conflicts. |
| `POST` | `/api/verifications/{id}/report` | Writes the PDF once, records it in `verification_reports`, returns the reference. |
| `GET` | `/api/verifications/{id}/report` | Streams the stored PDF with a download filename. |

### 6.2 Ownership

A verifier may open only a verification they requested. An administrator may open any.
The check lives in `VerificationService.get`, so the history list, the result page and
both report endpoints inherit the same rule. Hiding a link in the UI is not treated as
security.

### 6.3 Report

`ReportService` rebuilds the document from the stored verification rather than from
memory, so the PDF cannot drift from what the verifier saw. It is written once per
request; repeating the call returns the existing reference. The reference is
`AMTVM-<year>-<requestId>`, which is unique because there is at most one report per
request.

The report uses PDFBox's standard fonts, which only cover plain ASCII. `ReportText`
replaces unsupported characters instead of letting one unusual character break the
whole file. The layout is deliberately compact so the full result fits on one page.

Reports are stored under `backend/reports/generated/`, which is git-ignored because it
contains student data.

## 7. Database tables (Phase 2)

`users`, `roles`, `institutions`, `academic_records`, `certificates`,
`verification_requests`, `evidence_results`, `trust_vectors`, `verification_reports`,
`audit_logs`.

## 8. Security posture

- Passwords hashed with BCrypt; never stored or logged in plain text.
- Role-based access control: `ROLE_ADMIN`, `ROLE_VERIFIER`.
- Uploaded certificates stored outside the web root with generated filenames.
- All verification actions written to `audit_logs`.
- Student PII treated as sensitive; no PII in application logs.
