# AMTVM — Adaptive Multi-Evidence Trust Vector Model

**An Intelligent Framework for Certificate Authenticity Verification Using Adaptive Multi-Evidence Trust Vector Modeling**

A web-based academic certificate verification platform that assesses authenticity using
*multiple independent evidence sources*, detects conflicts between them, adapts evidence
weights to reliability and availability, and produces an **explainable** trust score and
decision.

> **Status:** Trusted-record administration and a shared certificate library for verifiers.

---

## 1. The problem

Existing certificate verification usually trusts a single signal — a QR code scans, a
signature validates, or a database lookup matches. Each of those can fail independently,
and none of them catches academic data that was altered *before* the certificate was issued.

AMTVM treats verification as **evidence fusion**:

- a valid signature proves **who signed the content**, not that the content was **correct**;
- a present QR code proves **a link exists**, not that the record behind it is genuine;
- therefore a single passing check must never automatically produce `VERIFIED`.

---

## 2. Evidence sources

| Evidence | Question it answers |
|---|---|
| Academic record comparison | Do the claimed details match an independent trusted record? |
| OCR extraction | What does the document actually say? |
| QR code | Does the document carry issuer-linked data? |
| Digital signature | Was the content signed by the issuer's key? |
| SHA-256 fingerprint / duplicate check | Has this exact file been seen before? |
| Document consistency | Does the document show modification indicators? |

Missing evidence reduces **confidence**; it is never treated as proof of fraud.

---

## 3. Decisions

| Decision | Meaning |
|---|---|
| `VERIFIED` | Strong, consistent, sufficiently independent evidence |
| `SUSPICIOUS` | Significant mismatch, tampering, or contradiction |
| `INCONCLUSIVE` | Not enough reliable evidence available |
| `REQUIRES MANUAL REVIEW` | An authorised person must review the evidence |

---

## 4. Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite, React Router, Axios, CSS3 |
| Backend | Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA, Spring Security, Maven |
| Database | MySQL 8 |
| Extraction | Apache PDFBox, Tesseract OCR (Tess4J), ZXing |
| Integrity | Java Cryptography API, SHA-256 |

No blockchain, no MongoDB, no IoT, no microservices.

---

## 5. Repository structure

```
AMTVM-VERIFICATION/
├── backend/                 Spring Boot REST API (modular monolith)
│   └── src/main/java/com/amtvm/
│       ├── config/          CORS, beans
│       ├── common/          health, shared utilities
│       ├── auth/            (Phase 2, 10) login, JWT, signup & password reset
│       ├── user/            (Phase 2, 10) users, roles & account status
│       ├── admin/           (Phase 10) administrator account approval
│       ├── institution/     (Phase 2) institutions
│       ├── academicrecord/  (Phase 2) trusted mock records
│       ├── trustregistry/   administrator trusted-record management
│       ├── certificate/     (Phase 3) upload, safe storage & shared library
│       ├── extraction/      (Phase 3) PDFBox, OCR, ZXing
│       ├── evidence/        (Phase 4) one class per evidence source
│       ├── trust/           (Phase 5) AMTVM — pure Java, no Spring/JPA
│       ├── verification/    (Phase 4–6) orchestration, history & PDF report
│       └── evaluation/      (Phase 7) offline dataset runner, baselines & metrics
├── frontend/                React single-page application
│   └── src/
│       ├── api/             Axios client
│       ├── auth/            (Phase 2, 10) context, route guards & admin guard
│       ├── components/      shared UI (header, auth shell, tabs)
│       └── pages/           Landing, Login, Signup, Reset, Dashboard, Upload, Result, History, Account, Admin
├── docs/                    architecture, AMTVM model, evaluation results
└── sample-data/             synthetic certificates, evaluation set & mock records
```

---

## 6. Prerequisites (Windows 11)

| Tool | Version | Verify |
|---|---|---|
| JDK | 21 (Temurin) | `java -version` |
| Maven | 3.9+ | `mvn -version` |
| Node.js | 20+ | `node -v` |
| MySQL | 8.0+ | `mysql --version` |
| Tesseract OCR | 5.x (with `eng`) | `tesseract --version` |

---

## 7. Database setup

```sql
CREATE DATABASE amtvm CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'amtvm_user'@'localhost' IDENTIFIED BY 'your-password';
GRANT ALL PRIVILEGES ON amtvm.* TO 'amtvm_user'@'localhost';
FLUSH PRIVILEGES;
```

Then create `backend/src/main/resources/application-local.yml` (git-ignored):

```yaml
spring:
  datasource:
    username: amtvm_user
    password: "your-password"
```

---

## 8. Demo accounts (MOCK)

These accounts are created automatically on first start by `DataSeeder`. They are
**demo credentials for the prototype only** and must be changed before any real use.

| Username | Password | Roles |
|---|---|---|
| `admin` | `Admin@123` | `ROLE_ADMIN` |
| `verifier` | `Verifier@123` | `ROLE_VERIFIER` |

Roles are separate on purpose: the administrator manages accounts, trusted records and the
shared certificate library, while a verifier runs the evidence checks. If an older database
seeded `admin` with both roles, startup removes `ROLE_VERIFIER` from that account.

Passwords are hashed with BCrypt before storage. Plain-text passwords are never
written to the database or to the logs.

Seeded institutions and academic records are also mock data:

| Code | Name | Verification channel |
|---|---|---|
| `DIT` | Demo Institute of Technology | `API` |
| `SCE` | Sample College of Engineering | `MANUAL` |
| `MIS` | Mock Institute of Science | `NONE` |

The `verification_channel` column exists so the engine can behave honestly: when no
reliable channel exists, the correct outcome is `INCONCLUSIVE`, never a fabricated
"verified" result.

---

## 9. Running the project

### One-click start (recommended)

From the project root:

```powershell
powershell -ExecutionPolicy Bypass -File .\start-dev.ps1
```

This starts MySQL if needed, opens the backend and frontend in their own
windows, waits until `/api/health` answers, then opens the browser.

### Manual start

**Backend** (port 8080):

```powershell
cd backend
mvn spring-boot:run
```

**Frontend** (port 5173):

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 — the public landing page explains the platform and offers
sign-in. After signing in you reach the dashboard at `/dashboard`.

> **"Network error" on the login page means the backend is not running.**
> Start it first; the frontend alone cannot serve API requests.

Health check: http://localhost:8080/api/health

### API endpoints

| Method | Path | Auth | Purpose |
|---|---|---|---|
| `POST` | `/api/auth/login` | public | Exchange a username **or email** and password for a JWT |
| `POST` | `/api/auth/signup` | public | Register a verifier account (starts as `PENDING`) |
| `POST` | `/api/auth/forgot-password` | public | Request a one-time reset link by email |
| `POST` | `/api/auth/reset-password` | public | Set a new password with a valid reset token |
| `GET` | `/api/auth/me` | token | Current user profile |
| `POST` | `/api/auth/change-password` | token | Change the signed-in user's password |
| `GET` | `/api/admin/users` | admin | List accounts for approval (optional `?status=`) |
| `POST` | `/api/admin/users/{id}/approve` | admin | Approve a pending account |
| `POST` | `/api/admin/users/{id}/reject` | admin | Reject an account and disable it |
| `GET` | `/api/admin/institutions` | admin | Active institutions for the trusted-record form |
| `GET` | `/api/admin/academic-records` | admin | List every trusted record, active and retired |
| `POST` | `/api/admin/academic-records` | admin | Add a trusted record |
| `PUT` | `/api/admin/academic-records/{id}` | admin | Edit a trusted record |
| `POST` | `/api/admin/academic-records/{id}/retire` | admin | Stop using a record for verification |
| `DELETE` | `/api/admin/academic-records/{id}` | admin | Permanently delete a record (JSON body `{password}`) |
| `POST` | `/api/admin/academic-records/prefill` | admin | Read a PDF and return fields for the form (nothing is saved) |
| `GET` | `/api/admin/certificates` | admin | List library documents, including removed ones |
| `POST` | `/api/admin/certificates` | admin | Add a certificate to the shared library |
| `POST` | `/api/admin/certificates/{id}/remove` | admin | Stop sharing a document; keep its results for audit |
| `POST` | `/api/admin/certificates/{id}/restore` | admin | Share a removed document again |
| `DELETE` | `/api/admin/certificates/{id}` | admin | Permanently delete a never-verified library document |
| `GET` | `/api/certificates/library` | verifier | Documents a verifier may check |
| `GET` | `/api/health` | public | Backend + database status |
| `POST` | `/api/certificates` | verifier | Upload a private certificate (multipart `file`) |
| `POST` | `/api/verifications` | verifier | Run all evidence checks for a shared or own certificate |
| `GET` | `/api/verifications` | token | Verification history (own runs; all runs for an administrator) |
| `GET` | `/api/verifications/summary` | token | Counts by decision for the same history |
| `GET` | `/api/verifications/export.csv` | token | Download the same history as CSV |
| `GET` | `/api/verifications/{id}` | token | Retrieve a stored verification and its evidence |
| `POST` | `/api/verifications/{id}/review` | token | Save a manual review note (verifier: own run; admin: any run) |
| `POST` | `/api/verifications/{id}/report` | token | Generate the PDF report once and return its reference |
| `GET` | `/api/verifications/{id}/report` | token | Download the stored PDF report |

### Evidence sources (Phase 4)

Every verification runs seven independent checks. Each returns a status, a trust
value between `0.00` and `1.00`, and a one-line explanation.

| Source | Question | Unavailable when |
|---|---|---|
| `ACADEMIC_RECORD` | Do the printed fields match the institution's trusted record? | No record for that register number |
| `OCR_TEXT` | Was the text read reliably? | No text could be extracted |
| `QR_CODE` | Does the QR agree with the document? | No QR code present |
| `SIGNATURE` | Did the issuer sign the QR payload? | Unsigned, or issuer key unknown |
| `HASH` | Is the stored file unchanged since upload? | File missing from disk |
| `DUPLICATE` | Has this exact file been submitted before? | Never |
| `CONSISTENCY` | Do the fields make sense together? | Never |

**`UNAVAILABLE` is not fraud.** It means the system could not check that source, so
confidence is lower. This is what allows an honest `INCONCLUSIVE` decision instead of
guessing.

Signatures use **Ed25519** through the Java Crypto API. The prototype ships a clearly
labelled demo key for the mock issuer `DIT` only; it is not a real issuer key.

Run the unit tests with:

```powershell
cd backend
mvn test
```

### Trust model (Phase 5)

The seven trust values are combined by `com.amtvm.trust.TrustEngine`. It is a pure
function: no database, no network, no clock, so every rule is unit tested.

**Base votes** — issuer evidence outranks self-generated evidence:

| Source | Vote | | Source | Vote |
|---|---|---|---|---|
| `ACADEMIC_RECORD` | 0.30 | | `HASH` | 0.10 |
| `SIGNATURE` | 0.15 | | `OCR_TEXT` | 0.10 |
| `CONSISTENCY` | 0.13 | | `DUPLICATE` | 0.10 |
| `QR_CODE` | 0.12 | | **Total** | **1.00** |

**Two adaptations**

1. Unusable sources lose their vote; the rest are renormalised. The share that was
   usable is reported as **coverage**.
2. The record and QR checks read OCR text, so poor OCR scales their vote down by
   `0.5 + 0.5 × t_ocr`.

**Contradictions cap the score.** An average lets six agreeing checks outvote one
proven falsehood, so a conflict caps the result instead:

| Severity | Cause | Cap |
|---|---|---|
| `HARD_FAIL` | broken signature or altered stored file | 0.20 |
| `CRITICAL` | CGPA or passing year mismatch; a completely different name | 0.45 (0.25 if two or more) |
| `MAJOR` | name misspelling, course, department, QR or consistency disagreement | 0.70 |

A repeated file subtracts 0.08. Without the cap, the tampered-CGPA sample would score
0.925 and wrongly pass.

The full, numbered specification — every threshold, formula, invariant and the test
that proves each rule — is in [`docs/amtvm-model.md`](docs/amtvm-model.md).

**Decisions**

| Condition | Decision |
|---|---|
| Broken signature/hash, or a critical contradiction | `SUSPICIOUS` |
| Material contradiction that could be a reading error | `REQUIRES MANUAL REVIEW` |
| No trustworthy issuer source | `INCONCLUSIVE — ISSUER VERIFICATION UNAVAILABLE` |
| Issuer known but holds no record for the certificate | `INCONCLUSIVE — NO TRUSTED RECORD` |
| Less than 40% of the evidence usable | `INCONCLUSIVE` |
| Score ≥ 0.85, confidence ≥ 0.70, record confirms | `VERIFIED` |
| Anything else | `REQUIRES MANUAL REVIEW` |

`VERIFIED` requires the issuer's own record, so **a valid QR code and signature alone
can never verify a certificate**.

Measured on the sample set:

| File | Score | Confidence | Decision |
|---|---|---|---|
| `original_arun_kumar.pdf` | 1.00 | 1.00 | `VERIFIED` |
| `tampered_cgpa_arun.pdf` | 0.45 | 0.70 | `SUSPICIOUS` |
| `tampered_name_arun.pdf` | 0.70 | 0.70 | `REQUIRES MANUAL REVIEW` |
| `no_qr_arun.pdf` | 1.00 | 0.73 | `VERIFIED` |
| `unknown_register_arun.pdf` | 0.95 | 0.70 | `INCONCLUSIVE` |
| `scanned_arun_kumar.png` | 0.99 | 1.00 | `VERIFIED` |
| `duplicate_original.pdf` | 0.84 | 1.00 | `REQUIRES MANUAL REVIEW` |

### Public site, accounts and approval (Phase 10)

The public landing page at `/` explains the seven evidence sources, the four decisions,
the account model, the technology stack and the limits of the system. Sign-in and signup
are available from the top navigation and lead to their own pages; the main content is
reserved for explaining the project.

| Page | Purpose |
|---|---|
| `/` | Public explanation of the platform with sign-in |
| `/signup` | Register a **verifier** account; administrator accounts are provisioned separately |
| `/forgot-password` | Request a one-time reset link |
| `/reset-password?token=…` | Set a new password from the link |
| `/account` | Signed-in profile and change-password form |
| `/admin/users` | Administrator approval of self-registered accounts |

**Account lifecycle.** A new signup is stored as `PENDING` and cannot sign in. An
administrator approves it from **Administration → Users**; approval sets it `ACTIVE`.
Rejection keeps the record for audit but disables sign-in. An administrator cannot
change their own status.

**Login** accepts either the username or the registered email address.

**Password reset.** The request always returns the same neutral message, so it cannot be
used to discover which emails are registered. The token is 32 random bytes, stored only
as a SHA-256 hash, valid for 30 minutes and usable once. A successful reset invalidates
every previously issued JWT.

If SMTP is not configured, the reset link is written to the backend log and the
interface shows a clearly labelled **demo reset link** instead of claiming an email was
sent. To send real email, add `spring.mail.*` settings to `application-local.yml` (an
example is included) and set `app.auth.reset.expose-link` to `false`. The `app.mail.from`
address must be a sender verified in your Brevo account (the default is
`amtvmverifier@gmail.com`). Never commit `application-local.yml` — it contains the SMTP
key, database password and JWT secret.

### Administration, trusted records and the shared library

Administration is one area with three tabs:

| Tab | Page | What the administrator does |
|---|---|---|
| Users | `/admin/users` | Review and approve self-registered verifier accounts |
| Trusted records | `/admin/records` | Add, edit, retire or delete the academic data used for comparison |
| Certificate library | `/admin/library` | Add a certificate once so every verifier can check it |

**Adding trusted data.** A record is entered with the institution, register number,
student name, course, department, CGPA, passing year and certificate ID. A PDF can be
uploaded to **prefill** the form: the backend extracts the text and QR fields, then deletes
the temporary file. Nothing is saved until the administrator reviews the values and
submits the form. Register numbers are unique within one institution.

A record can be **retired** or **permanently deleted**. Retiring keeps the row for audit
but removes it from verification; only `ACTIVE` records are used for comparison. Delete
removes the row completely and cannot be undone.

**Deleting trusted data needs the admin password.** Because every certificate is judged
against this registry, a permanent delete asks for the signed-in administrator's password
again and the backend verifies it before removing the row. A valid token alone is not
enough for an irreversible change. A wrong password returns `400` and the record is left
untouched. Retiring a record does not need the password: it keeps the audit row and only
stops the record being used.

**Adding a certificate.** An administrator uploads a PDF or image from the certificate
library tab. The file is stored normally and marked `shared`; every verifier can then see
it under **Shared library** and run their own verification. A verifier's own upload stays
private to that verifier. If a verifier tries to check a private document uploaded by
someone else, the service refuses with `403`.

**Removing a certificate.** The library table has three actions. **Remove access** clears
`shared`, so verifiers no longer see the document, while the stored file and any earlier
verification results remain for audit. **Restore access** shares it again; removed documents
stay in the administrator table behind the **Show removed** toggle, so they never become
unreachable. **Delete** removes the document and its stored file permanently; it is only
offered when nobody has verified the document. Once verification history exists, the correct
action is Remove access, so the audit trail is not erased.

**Role separation.** Running a verification requires `ROLE_VERIFIER`; adding data or
documents requires `ROLE_ADMIN`. The administrator cannot run a verification, and the
verifier cannot call any `/api/admin/**` endpoint. Both paths use the same seven evidence
modules and the same AMTVM trust engine — the trust model, weights, thresholds, decisions
and evaluation results are unchanged.

All institutions and academic records remain **mock data**. No real college or university
is contacted, and the record screen says so.

---

### Result page, report and history (Phase 6)

Every verification is stored, so a result can be reopened after a reload or days later.

| Page | What it shows |
|---|---|
| `/verifications/:id` | The full result: decision, score, confidence, coverage, conflicts and all seven evidence rows |
| `/history` | Past verifications, newest first, with a link to each result |

The **PDF report** is built with PDFBox from the stored verification, so it always matches
what the verifier saw. It carries a reference such as `AMTVM-2026-000047`, the decision,
the evidence table, the conflicts, the model rules and a clear statement that the data is
mock. It is generated once per verification; asking again returns the same document.
Reports are written to `backend/reports/generated/`, which is git-ignored because it
contains student data.

**Who may see what.** A verifier can open only their own verifications. An administrator
can open any verification, which is why the history page shows administrators every run.
This rule is enforced in the service, not only hidden in the interface.

### Review, export and dashboard (Phase 9)

| Feature | What it does |
|---|---|
| Manual review note | A verifier records their own conclusion on a result. The note, author and time are stored; the engine's decision and score are never altered |
| Field-by-field table | The result page shows the document value, the trusted value and the outcome for each compared field |
| Decision summary | The history page shows counts for total, verified, suspicious, inconclusive, manual review and reviewed runs |
| CSV export | Downloads exactly the rows the caller can see, with a UTF-8 marker so Excel opens it correctly |

A review is an **addition** to the evidence, not an override. This keeps the machine's
original answer available for audit next to the person's judgement.

### Evaluation (Phase 7)

The model is evaluated offline against a labelled synthetic set. The harness runs the
**real** upload and verification pipeline, then compares AMTVM with three simpler
methods:

| Method | What it uses | What it leaves out |
|---|---|---|
| **AMTVM** | All seven sources, adaptive weights, conflict caps, decision order | — |
| QR and signature only | QR payload and issuer signature | Printed fields, trusted record, text quality, consistency, duplicates |
| Plain weighted average | All sources with the base weights | Adaptive weighting and conflict caps |
| Trusted record only | The institution's academic record | QR, signature, hash, text quality, consistency |

The dataset lives in `sample-data/evaluation/` and is generated by
`EvaluationDatasetGenerator`. It contains genuine DIT and SCE certificates, a no-QR
case, an OCR scan, five harder genuine copies (100 DPI, rotated, noisy, extra blank
page, unreadable QR), field tampering (CGPA, name, year, course, department, register),
a corrupted signature, a swapped QR, an impossible CGPA, an unknown register, an
issuer with no verification channel, and a duplicate.

Run it from `backend`:

```powershell
mvn -B -ntp -DskipTests package
java -jar target/amtvm-backend-0.1.0-SNAPSHOT.jar `
  --spring.main.web-application-type=none `
  --app.evaluation.enabled=true
```

It writes `docs/evaluation-results.md` and `docs/evaluation-cases.csv`, and resets
verification history before and after the run.

To check **one file of your own** without touching the labelled set or its metrics:

```powershell
java -jar target/amtvm-backend-0.1.0-SNAPSHOT.jar `
  --spring.main.web-application-type=none `
  --app.evaluation.enabled=true `
  --app.evaluation.file="C:\path\to\certificate.pdf"
```

It prints the decision, score, confidence, reason and all seven evidence results,
then resets verification history. This is the offline equivalent of one website upload.

**Headline result** (23 synthetic documents, 22 scored; binary metrics exclude the two
unverifiable cases):

| Method | Precision | Recall | F1 | False accepts | False rejects |
|---|---|---:|---:|---:|---:|
| **AMTVM** | 100.0% | 100.0% | 100.0% | 0 | 0 |
| QR and signature only | 50.0% | 33.3% | 40.0% | 6 | 3 |
| Plain weighted average | 100.0% | 11.1% | 20.0% | 8 | 0 |
| Trusted record only | 100.0% | 77.8% | 87.5% | 2 | 0 |

These numbers are a **sanity check on the documented rules**, not a claim of
real-world accuracy: the set is small and was built around the tamper types the model
targets. The full per-case table, confusion matrix, baseline failures and limitations
are in `docs/evaluation-results.md`.

### Sample certificates

The repository includes a synthetic dataset in `sample-data/certificates/`.
**These documents are fabricated** and contain no real student data.

| File | Purpose |
|---|---|
| `original_arun_kumar.pdf` | Consistent certificate with QR code |
| `tampered_cgpa_arun.pdf` | CGPA changed from 8.80 to 8.90 |
| `tampered_name_arun.pdf` | Student name altered |
| `no_qr_arun.pdf` | No QR code present |
| `unknown_register_arun.pdf` | Register number absent from trusted records |
| `duplicate_original.pdf` | Byte-identical copy of the original |
| `scanned_arun_kumar.png` | Image-only scan (exercises OCR) |

Regenerate them at any time from the `backend` directory:

```powershell
mvn -q compile exec:java -Dexec.mainClass=com.amtvm.tools.SampleCertificateGenerator
```

**Generate a certificate for a record you added yourself.** After adding a trusted record in
**Administration → Trusted records**, run the generator from `backend` with the same values.
It writes a synthetic PDF and a byte-identical copy:

```powershell
mvn -q compile exec:java -Dexec.mainClass=com.amtvm.tools.RecordCertificateGenerator ^
  -Dexec.args="--institution DIT --name kumar --register 21CS003 --course B.E --department CSE --cgpa 8.20 --year 2025 --cert DIT-25-206"
```

The files are written to `sample-data/my-certificate/` (git-ignored). Upload the
`..._original` file as the verifier first, then upload the `..._duplicate` copy. The first
run checks the trusted record; the second run reports `DUPLICATE_FOUND` for the SHA-256
fingerprint and lowers the score. Only `DIT` has a mock signing key, so certificates for
`SCE` or `MIS` use an unsigned QR code and the signature evidence is unavailable.

Extraction notes:

- **PDF with a text layer** → PDFBox (`textSource = PDF_TEXT`)
- **Scanned image or image-only PDF** → Tesseract OCR (`textSource = OCR`)
- **QR codes** are decoded with ZXing from the page rendered at **300 DPI**. Some QR
  patterns decode at 150 and 300 DPI but not at 200, so 300 is the safe default.
- **Noisy scans** are retried once on a median-cleaned copy of the page. The retry only
  runs when the first QR/OCR read fails, so clean documents are unaffected.
- A missing QR code or unreadable text is recorded as a **warning**, never as fraud

---

## 10. Development phases

| Phase | Scope | Status |
|---|---|---|
| 1 | Setup, scaffold, frontend ↔ backend ↔ MySQL | ✅ |
| 2 | Schema, authentication, RBAC, mock records | ✅ |
| 3 | Upload, PDFBox, OCR, QR extraction | ✅ |
| 4 | Evidence modules (record, QR, signature, hash, duplicate, consistency) | ✅ |
| 5 | AMTVM engine + unit tests | ✅ |
| 6 | Result page, explainable report, history | ✅ |
| 7 | Test dataset, comparison, evaluation metrics | ✅ |
| 8 | Formal model, conformance tests, scan robustness | ✅ |
| 9 | Manual review notes, CSV export, decision dashboard | ✅ |
| 10 | Public site, signup approval, password reset, account page | ✅ |
| 11 | Trusted-record administration, shared certificate library | ✅ |

---

## 11. Important limitations (stated honestly)

1. **Mock data only.** Trusted academic records are synthetic and clearly labelled. No
   real college or university database is accessed.
2. **No institutional API integration.** If no trusted source is available, the system
   returns `INCONCLUSIVE — ISSUER VERIFICATION UNAVAILABLE`. It never fabricates a
   trusted record to force a result.
3. **The trust score is not proof.** It represents the strength of *available* evidence,
   not mathematical certainty that a document is genuine.
4. **Digital signature scope.** Signatures are verified with the Java Cryptography API
   against a mock issuer key. Full PAdES/PKCS#7 PDF signature validation is out of scope
   for the prototype.

---

## 12. Base paper

Laltu Sardar, *"Fake Me If You Can: Unforgeable Digi-Physical Academic Certificates With
Instant Verifiability"*, IEEE Access (FastVer / SFastVer).

AMTVM is **not** a replacement for cryptographic verification. It adds an adaptive,
multi-evidence assessment layer on top of it — targeting the paper's acknowledged gaps:
the quasi-honest Local Authority assumption, pre-issuance data manipulation, and
real-world heterogeneous integration.
