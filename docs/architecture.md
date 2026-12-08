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
| 1 | Authentication | `auth` | Login, token issuing, session identity, signup, password reset |
| 2 | User & Role Management | `user` | Accounts, roles, RBAC, account status |
| 3 | Certificate Upload | `certificate` | File validation, safe storage, metadata |
| 4 | Document Extraction | `extraction` | PDFBox text, Tesseract OCR |
| 5 | QR & Signature Verification | `extraction`, `evidence` | ZXing decode, JCA signature check |
| 6 | Academic Record Verification | `academicrecord`, `evidence` | Field-by-field comparison |
| 7 | Integrity & Duplicate Detection | `evidence` | SHA-256 fingerprint, duplicate lookup |
| 8 | AMTVM Trust Evaluation | `trust` | Trust values, weighting, scoring |
| 9 | Conflict Detection | `trust` | Contradiction identification |
| 10 | Verification Report | `verification` | Explainable report generation |
| 11 | Verification History | `verification` | Request history and retrieval |
| 12 | Institution & Record Management | `institution`, `academicrecord` | Mock institutions and trusted records |
| 13 | Evaluation Harness | `evaluation`, `tools` | Labelled dataset, baseline comparison, metrics |
| 14 | Administration | `admin` | Administrator approval of self-registered accounts |
| 15 | Trusted-record & Library Administration | `trustregistry`, `certificate` | Admin CRUD for trusted records and the shared certificate library |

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

### 5.7 Formal specification and conformance (Phase 8)

[`docs/amtvm-model.md`](amtvm-model.md) is the numbered specification: inputs,
evidence thresholds, base weights, adaptation formulas, conflict table, caps,
confidence, decision order, invariants and a rule-to-test map.

`AmtvmModelConformanceTest` (15 tests) is the executable form of that document.
`TrustEngineTest` (13 tests) covers the decision paths and boundary cases. A model
change requires updating the document, the matching test and the published
evaluation numbers together.

## 6. Result, report and history (implemented in Phase 6)

### 6.1 Endpoints

| Method | Path | Behaviour |
|---|---|---|
| `GET` | `/api/verifications` | History, newest first. Verifiers see their own runs; administrators see all. |
| `GET` | `/api/verifications/summary` | Counts of total, each decision and reviewed rows, computed from the same list the history page shows. |
| `GET` | `/api/verifications/export.csv` | The same history as a downloadable UTF-8 CSV. |
| `GET` | `/api/verifications/{id}` | Full stored result, including the engine's reason, coverage and conflicts. |
| `POST` | `/api/verifications/{id}/review` | Saves a manual review note: who reviewed it and when. |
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

### 6.4 Manual review, export and dashboard (implemented in Phase 9)

Three small additions make the engine usable day to day without changing the model:

- **Manual review note.** `review_note`, `reviewed_by` and `reviewed_at` are stored on
  `verification_requests`. A note is the verifier's plain-language conclusion after a
  human check. It does **not** change the engine's decision or score, so the audit trail
  keeps the machine's original answer next to the human one. The same ownership rule as
  `get` applies: a verifier reviews their own run, an administrator any run.
- **Decision summary.** `DecisionSummary.of` counts the rows from `list`, so the cards on
  the history page and the table below them can never disagree.
- **CSV export.** `VerificationCsv` is pure text rendering: columns, quoting and escaping
  are unit tested with no database. The controller adds a UTF-8 marker so Excel opens it
  correctly. The export contains exactly the rows the caller is allowed to see.

The result page also shows a field-by-field table (document value, trusted value, result)
for the academic-record evidence, so a verifier can see *which* field differed instead of
only an aggregate status.

### 6.5 Trusted-record administration and shared library

Two administrator workflows supply the data a verifier needs. Neither changes the trust
model; they only change which documents and records are available.

**Trusted records** (`com.amtvm.trustregistry`)

| Endpoint | Behaviour |
|---|---|
| `GET /api/admin/institutions` | Active institutions for the form |
| `GET /api/admin/academic-records` | Every record with its institution, active and retired |
| `POST /api/admin/academic-records` | Add a record; register number unique per institution |
| `PUT /api/admin/academic-records/{id}` | Edit a record |
| `POST /api/admin/academic-records/{id}/retire` | Keep the row, set `record_status = RETIRED` |
| `DELETE /api/admin/academic-records/{id}` | Permanent delete; body must repeat the admin password |
| `POST /api/admin/academic-records/prefill` | Extract a PDF's fields for the form and delete the temporary upload |

Verification reads only `record_status = ACTIVE` rows through
`findByInstitutionIdAndRegisterNumberAndRecordStatus` and
`findByRegisterNumberAndRecordStatus`. A retired record therefore becomes
`UNAVAILABLE` evidence instead of being trusted; deleting it has the same effect and
also removes the audit row.

**Password re-authentication on delete.** `DELETE /api/admin/academic-records/{id}` accepts
`{"password": "..."}` and checks it against the signed-in administrator's BCrypt hash
before touching the row. This guards the irreplaceable part of the system: deleting the
wrong trusted record silently changes every later verification. A wrong password is a
`400` and nothing is deleted. Retire remains password-free because it keeps the row and
is reversible by editing the record back to `ACTIVE`.

**Shared certificate library**

`certificates.shared` controls current visibility; `certificates.library_document` marks a
document that an administrator added to the library. The second flag survives Remove access,
so a removed document can still be listed, restored or deleted:

- `POST /api/certificates` (verifier) stores `shared = false` and `library_document = false`;
  only the uploader may verify it.
- `POST /api/admin/certificates` (admin) stores both flags as `true`; every verifier may
  verify it.
- `GET /api/certificates/library` lists shared documents with the caller's own latest
  result (`verifiedByMe`) and the total verification count.
- `GET /api/admin/certificates` lists every library document, including removed ones, and
  returns the `shared` flag so the UI can label each row.
- `POST /api/admin/certificates/{id}/remove` clears `shared`, so the document leaves every
  verifier's library while the stored file and existing results stay for audit.
- `POST /api/admin/certificates/{id}/restore` sets `shared` again, making the document
  visible to verifiers once more.
- `DELETE /api/admin/certificates/{id}` deletes the row and stored file, but only when the
  document has no verification history. Deleting verified documents would erase audit
  evidence, so that case is refused in the service.

`VerificationService.verify` enforces both rules: the caller must have
`ROLE_VERIFIER`, and the certificate must be shared or uploaded by that verifier. The
administrator uploads the document but cannot run the check, so the person who supplies
the reference material is not the person who signs off the result.

## 7. Evaluation harness (implemented in Phase 7)

The evaluation is an **offline** tool, not part of the request flow. It is enabled with
`--app.evaluation.enabled=true`, runs after the data seeder, writes the results, and exits.

### 7.1 What it does

1. Clears verification history so the duplicate check starts from a known state.
2. Generates any missing files in `sample-data/evaluation/`.
3. Uploads and verifies every labelled document through the real services.
4. Computes metrics for AMTVM and three baselines.
5. Writes `docs/evaluation-results.md` and `docs/evaluation-cases.csv`.
6. Clears the evaluation data again, leaving the demo database clean.

To check a **single personal file** without changing the labelled set, pass
`--app.evaluation.file=<path>`. The runner then uploads and verifies only that file,
prints the decision and all seven evidence results, and leaves the published metrics
untouched. History is still reset before and after, so the duplicate check starts clean.

### 7.2 Dataset

23 synthetic documents, 22 scored:

| Group | Cases |
|---|---|
| Genuine | Three DIT certificates, a no-QR case, an OCR scan, an SCE manual-channel issuer |
| Robustness | Genuine copies degraded on purpose: 100 DPI, rotated 90°, salt-and-pepper noise, an extra blank page, an unreadable QR payload |
| Fraudulent | CGPA, name, year, course, department and register changes; corrupted signature; swapped QR; impossible CGPA |
| Unverifiable | Unknown register; issuer with no verification channel |
| Behaviour only | Exact duplicate (reported, not scored) |

PDF pages are rendered at **300 DPI** for QR decoding and OCR. The evaluation found that
some QR patterns decode at 150 and 300 DPI but not at 200, so 300 is the safe default.

When a QR or OCR read fails, extraction retries **once** on a median-cleaned copy of the
page (3×3 per-channel median filter). This removes salt-and-pepper noise from scans and
photos without touching clean documents, because the retry only runs after a failure.
It can be disabled with `app.extraction.denoise-retry=false`.

### 7.3 Baselines

| Method | What it uses | What it leaves out |
|---|---|---|
| **AMTVM** | All seven sources, adaptive weights, conflict caps, decision order | — |
| QR and signature only | QR payload and issuer signature | Printed fields, record, text quality, consistency |
| Plain weighted average | All sources with the base weights | Adaptive weighting and conflict caps |
| Trusted record only | The institution's academic record | QR, signature, hash, text quality, consistency |

### 7.4 Metrics

The positive class is **fraudulent**, because a false accept is the dangerous error:

- `TP` forged rejected, `FP` genuine rejected, `TN` genuine accepted, `FN` forged accepted.
- `precision = TP / (TP + FP)`, `recall = TP / (TP + FN)`, `F1 = 2PR / (P + R)`.
- `accuracy = (TP + TN) / total`.
- `false accept = FN / (FN + TP)`; `false reject = FP / (FP + TN)`.

The three-class view (`GENUINE` / `FRAUDULENT` / `UNVERIFIABLE`) is a confusion matrix.
Unverifiable cases are excluded from the binary table but included in the three-class view.

### 7.5 Results

| Method | Precision | Recall | F1 | Accuracy | False accepts | False rejects |
|---|---:|---:|---:|---:|---:|---:|
| **AMTVM** | 100.0% | 100.0% | 100.0% | 100.0% | 0 | 0 |
| QR and signature only | 50.0% | 33.3% | 40.0% | 55.0% | 6 | 3 |
| Plain weighted average | 100.0% | 11.1% | 20.0% | 60.0% | 8 | 0 |
| Trusted record only | 100.0% | 77.8% | 87.5% | 90.0% | 2 | 0 |

The full per-case table, confusion matrix and limitations are in
`docs/evaluation-results.md`. The set is small and targeted, so these numbers are a
sanity check on the rules, not a claim of real-world accuracy.

### 7.6 Why the baselines fail

- **QR + signature only** accepts any document whose QR was copied unchanged, so every
  field-tampering case passes. It also rejects genuine documents whose QR or signature is
  unavailable.
- **Plain weighted average** lets six agreeing checks outvote one decisive contradiction.
  It catches only the cases where enough sources fail at once.
- **Trusted record only** accepts a forged payload when the printed fields match, because
  it never checks the signature or the QR.

## 8. Database tables (Phase 2, extended in Phase 10)

`users`, `roles`, `institutions`, `academic_records`, `certificates`,
`verification_requests`, `evidence_results`, `trust_vectors`, `verification_reports`,
`audit_logs`, `password_reset_tokens`.

`users` additionally stores the account lifecycle: `account_status`
(`PENDING`/`ACTIVE`/`REJECTED`), `reviewed_by`, `reviewed_at` and `token_version`.
`password_reset_tokens` stores only the SHA-256 hash of the one-time token, together
with its expiry and use time.

`certificates.shared` controls whether verifiers can see a library document, and
`certificates.library_document` marks the documents that belong to the library at all.
The indexes `idx_certificates_shared` and `idx_certificates_library` support the two listing
queries. Records use `academic_records.record_status` (`ACTIVE`/`RETIRED`) so retirement does
not delete history. On an existing database, apply
`backend/src/main/resources/db/phase11-migration.sql` and
`backend/src/main/resources/db/phase12-migration.sql` once, in that order.

## 9. Security posture

- Passwords hashed with BCrypt; never stored or logged in plain text.
- One password policy for signup, reset and change-password (8–72 characters, at least
  one letter and one number).
- Role-based access control: `ROLE_ADMIN`, `ROLE_VERIFIER`.
- Public signup can only create `ROLE_VERIFIER`; administrators are provisioned separately.
- Separation of duties: `/api/admin/**` requires `ROLE_ADMIN`; uploading a private
  certificate and running a verification require `ROLE_VERIFIER`. A verifier only sees a
  shared document or their own private upload.
- New accounts stay `PENDING` until an administrator approves them.
- Password-reset tokens are random, single-use, expire after 30 minutes and are stored
  only as hashes. Unknown emails receive the same neutral response as known ones.
- `token_version` is embedded in every JWT. A password change, a password reset or an
  account rejection invalidates all earlier tokens, so old sessions cannot continue.
- Uploaded certificates stored outside the web root with generated filenames.
- All verification actions written to `audit_logs`.
- Student PII treated as sensitive; no PII in application logs.
