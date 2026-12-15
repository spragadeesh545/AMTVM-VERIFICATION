# Missing Features, Data, and Evidence Needed for a Stronger AMTVM Evaluation

**Date:** 15 December 2026
**Related reports:** [`evaluation-report.md`](evaluation-report.md), [`evidence-wise-report.md`](evidence-wise-report.md), [`experimental-results-section.md`](experimental-results-section.md)

This document lists what the current project and evaluation **do not** provide, so the paper makes only claims that the existing implementation and measurements support. No new functionality was added during the evaluation work; these are gaps to address or disclose.

---

## 1. Bottom line

The current system is a working prototype with an implemented, explainable, rule-based trust-vector model and an offline evaluation harness. It has been demonstrated on **23 synthetic certificates** (22 scored, 20 binary) using **mock institutions and mock trusted records**, with all 112 backend unit tests passing. That is enough to demonstrate that the implementation is coherent and that the rules behave as documented on targeted synthetic cases.

It is **not** enough to claim real-world accuracy, production readiness, scientific validation, or superiority over published methods. The main missing ingredients are: a real labelled dataset, an independent held-out test set, richer per-module and ablation analyses, security/key-management hardening, and operational measurements.

---

## 2. Missing data

| Missing data | Why it matters | What would be needed |
|---|---|---|
| **Real, labelled certificates** | The current set is synthetic (23 documents) and generated around the tamper types the rules target. High scores on it are expected and do not generalize automatically. | A lawfully collected, consented corpus of genuine and forged certificates from multiple institutions, with documented provenance and ground-truth labels. |
| **Independent held-out test set** | Decision thresholds were tuned on an earlier sample set (`docs/architecture.md`, Section 5.6). The current synthetic set is also project-generated, so there is no clean separation between design/tuning and final testing. | Split data into development/tuning and locked held-out test partitions before final evaluation; never tune thresholds on the test split. |
| **Larger sample size and per-subgroup coverage** | With n = 20 binary and n = 22 three-class cases, 95% Wilson intervals are wide (83.9–100.0% binary accuracy; 85.1–100.0% three-class accuracy; 70.1–100.0% recall on 9 fraud cases). Most tamper types have only one case. | Enough cases per tamper type, issuer, document format, scan quality, and language to report per-group performance and narrower intervals. |
| **Real-world forgery diversity** | The current fraudulent cases are constructed by the project's own generator. Real fraud includes sophisticated copying, recycled QR codes, altered metadata, compromised issuer insiders, template manipulation, and combinations of alterations. | Independently sourced/constructed forgery cases, including multi-field and adversarial tampering, plus legitimate edge cases that must not be rejected. |
| **Document/scan diversity** | The synthetic set covers a small number of PDF/PNG variants (scan, low DPI, 90° rotation, noise, multipage, no/unreadable QR) with English mock fields. | Real certificates across institutions, layouts, fonts, stamps, seals, signatures, languages/scripts, camera photos, photocopies, handwritings, skew, blur, shadows, compression artefacts, and varying resolutions. |
| **Real issuer integration and records** | All institutions (DIT, SCE, MIS) and trusted records are mock/seeded. There is no real college/university API, authorised registry, or record-lifecycle integration. | Authorised issuer integrations or realistic test registries with consent, record-status lifecycle (active/retired/revoked), and audit agreements. |
| **Operational data** | No latency, throughput, CPU/RAM, or manual-review workload measurements exist in the evaluation. Manual review outcomes and reviewer time are not recorded as an evaluation dataset. | Timing/memory benchmarks on specified hardware, concurrency tests, and manual-review time/cost measurements. |

---

## 3. Missing evaluation methodology and evidence

| Missing evaluation element | Current state | Needed for stronger claims |
|---|---|---|
| **Independent validation/test protocol** | One deterministic clean-fixture run on a fixed synthetic set; thresholds tuned on an earlier sample set. | Pre-registered protocol, held-out test set, and no threshold tuning on test data. |
| **Full component ablation** | Four methods are compared: full AMTVM, QR+signature only, plain weighted average, and trusted-record only. There is no full ablation isolating adaptive weighting alone vs conflict caps alone vs each of the seven sources. | Same-data ablation of each evidence source, adaptive weighting, conflict caps, and decision-order rules; measure change in false accept/reject and manual-review rate. |
| **Per-module ground-truth accuracy** | The evidence-wise table records each module's rule output/trust/status (161 outcomes), not independent per-module correctness labels. | Annotated per-module ground truth (for example, whether OCR truly extracted the correct field, whether a signature really was valid, whether a field truly matched) to measure precision/recall per module. |
| **Calibration and score interpretation** | The trust score is a rule-based score capped by conflicts, not a calibrated probability. High scores can still be `INCONCLUSIVE` (U01 = 0.95, U02 = 1.00). | Calibration analysis on independent data; report score distributions by class and explain that score ≠ probability/accuracy. |
| **Manual-review analysis** | Four of nine fraudulent cases were `REQUIRES_MANUAL_REVIEW` rather than automatic `SUSPICIOUS`; the binary/three-class tables map both to REJECT. | Report exact four-decision confusion matrix, manual-review rate, reviewer effort, and how many manual-review cases are ultimately confirmed forged. |
| **Error analysis and confidence intervals** | Wilson intervals have been added to the current report, but the sample is too small for strong inference; no dataset-level repeated-sampling variance exists. | Power/sample-size planning, confidence intervals in the paper, subgroup error analysis, and multiple independent evaluation sets if possible. |
| **Adversarial/security evaluation** | No adversarial tests: compromised issuer key, replayed/copied QR from another document, altered embedded payload, OCR spoofing, tampered metadata, malicious file uploads, or collusion. | Threat model and adversarial test suite; red-team evaluation of both the verification logic and web platform. |
| **Baseline comparison breadth** | Baselines are simple reference strategies implemented in the same harness; no comparison with prior literature or public datasets. | Related-work comparison on shared data/metrics where feasible, or clearly state that the comparison is an internal reference baseline study. |
| **Fair denominator reporting and statistical tests** | Denominators were non-zero in this run and zero-safe handling exists; no significance testing is reported. | Explicit per-metric denominators, zero-safe definitions in the paper, and appropriate statistical tests once sample size permits. |
| **Reproducibility on a clean fixture** | Results reproduce exactly on a clean seeded fixture, but running against a modified live database can change outcomes (for example, a removed seeded record changed G03 to `INCONCLUSIVE` in an initial rerun). The harness resets verification history and deletes/rewrites evaluation artifacts, so a backup/isolated DB is required. | Document a one-command isolated evaluation environment/fixture (for example, separate schema or Testcontainers profile) and archive the exact dataset and configuration used for the paper. |

---

## 4. Model and functional limitations (describe honestly in the paper)

- **"Adaptive" is heuristic, not learned.** Adaptation currently means unavailable-source renormalization and OCR-quality scaling of `ACADEMIC_RECORD` and `QR_CODE` weights by `0.5 + 0.5 × t_ocr`. Weights are fixed base weights: 0.30, 0.10, 0.12, 0.15, 0.10, 0.10, 0.13. There is no training/optimization of weights. Do not claim a trained ML model unless one is actually built and evaluated.
- **Weights were hand-specified.** The base weights reflect design judgement; there is no sensitivity analysis on this dataset showing how much results change if weights are varied modestly.
- **Conflict detection is field/rule-specific.** It depends on specific fields (`cgpa`, `passingYear`, names, `course`, `department`, QR mismatches, signature/hash invalidation, consistency mismatch) and fixed thresholds/caps. It has not been tested against unseen tamper types.
- **CGPA tolerance = 0.01.** A forgery whose CGPA differs by 0.01 or less is treated as a match; this is intentional OCR/rounding accommodation but is a limitation.
- **Consistency did not trigger a conflict in this run.** F09 (`fraud_consistency.pdf`, impossible CGPA) was rejected via the academic-record CGPA conflict and partial record trust; consistency returned `PARTIAL_MATCH` (0.875) rather than `MISMATCH`. Do not claim consistency conflicts drove F09.
- **Hash is at-rest integrity only.** In the evaluation, upload and verification are immediate, so `HASH` is always `VALID` for all 23 cases. It detects post-upload file changes, not a forged document uploaded as-is.
- **OCR validity is not authenticity.** `OCR_TEXT` is `VALID` for all 23 documents, including fraudulent ones, because validity means readable/complete extraction.
- **Duplicate handling is a policy choice.** B01 (exact duplicate) is downgraded to `REQUIRES_MANUAL_REVIEW` and not scored. No evidence here proves this policy is optimal.
- **Signature scope and key management.** The demo Ed25519 private key is public in the source and is not a production security control. The signature covers the QR payload only, not a full-document PDF PAdES/PKCS#7 signature. No production key management (HSM/KMS), key rotation, certification path/chain validation, revocation, or timestamping is demonstrated.
- **Decision rules and manual review.** Four of nine fraudulent cases were `REQUIRES_MANUAL_REVIEW`. The paper should present the exact decision distribution (not only binary rejection) and the operational cost.
- **No proof of robustness to real OCR conditions.** Only a few synthetic scan variants (one each: scanned, low DPI, rotated 90°, noisy, extra blank page, unreadable QR) were tested; this is not a substitute for a real document-quality benchmark.
- **No multi-issuer authorisation model evaluated.** The prototype has mock institutions and admin management, but no real issuer onboarding, authorised registry, or cross-institution trust policy was evaluated.

---

## 5. Missing or unverified production/security capabilities

These are outside the scope of a purely synthetic rule-conformance evaluation but should be disclosed if the paper discusses deployment or security:

- **No real issuer/database integration** and no evidence of data-sharing agreements, consent, retention, or privacy compliance for real student records.
- **Demo cryptographic key is public.** Any real deployment requires secure key custody, access control, rotation, and revocation; the prototype's signature should be described as proof-of-concept only.
- **No independent security audit/penetration test results** are reported for the web application (authentication, authorisation, upload handling, report generation, or infrastructure).
- **No load/performance benchmark** (latency, throughput, memory, OCR runtime) is reported in the evaluation.
- **No adversarial robustness** against deliberate manipulation of QR/signature/OCR/metadata or against malicious uploads beyond ordinary input validation.
- **No formal insurance of model invariants against future changes** beyond the existing unit/conformance tests (112 tests pass in this snapshot); the paper should not claim formal verification.
- **Evaluation harness operations are destructive to verification history/trusted fixture** (it resets history and rewrites output docs). A safe isolated evaluation environment or backup procedure should be standard practice before any public reproduction instructions.

---

## 6. Claims checklist for the paper

### Safe to claim (with context and qualifiers)

- The prototype implements a modular, explainable, rule-based multi-evidence verification framework with seven evidence sources, fixed base weights, availability renormalization, OCR-quality scaling, conflict caps, and a documented decision order.
- All 112 backend unit tests pass for the evaluated snapshot; the evaluation reproduces the existing published per-case results on a clean seeded fixture.
- On the 23-document synthetic evaluation set (22 scored; 20 binary scored), the full model achieved 9/9 correct forged-certificate rejections and 11/11 correct genuine-certificate acceptances (binary accuracy 100.0%, 95% Wilson CI 83.9–100.0%; three-class accuracy 22/22 = 100.0%, 95% Wilson CI 85.1–100.0%).
- All 9 fraudulent cases were rejected at the binary level (5 `SUSPICIOUS`, 4 `REQUIRES_MANUAL_REVIEW`; none `VERIFIED`), and both unverifiable cases were `INCONCLUSIVE`.
- In this synthetic comparison, simpler reference baselines (QR+signature only, plain weighted average, trusted-record only) exhibited specific false-accept/false-reject failure modes that the full model did not exhibit on the same cases; this is evidence of complementarity on the demonstration set, not universal superiority.
- The evidence-wise analysis documents how conflicts, availability, and weight renormalization produced the observed scores/decisions (161 evidence outcomes).

### Do not claim without new data/implementation

- "The system achieves 100% accuracy" without "on a small synthetic demonstration set" and without the confidence-interval/limitation context.
- Real-world accuracy, production readiness, or superiority over prior published systems.
- Real college/university integration, real student records, or institutional partnerships/approval.
- That the adaptive weights are learned/trained, or that the model uses machine learning/deep learning.
- That the prototype has a production-grade security control (the demo key is public; signature covers only QR payload).
- That F09 was rejected by a consistency conflict (in this run, consistency was `PARTIAL_MATCH`; rejection came from the academic-record CGPA conflict and partial record trust).
- That `HASH` independently proves authenticity of a freshly uploaded document, or that OCR `VALID` means authentic.
- That binary/three-class 9/9 rejection means all fraudulent cases are automatically rejected (4 required manual review).
- That B01's duplicate case was scored or that duplicate policy is proven optimal.
- That the evaluation is a fully independent holdout test (thresholds were tuned on an earlier sample set; dataset is synthetic and project-generated).

---

## 7. Practical plan to close the gaps

### Short term (before submission, without changing the model)

1. Keep the paper's claims to **rule-conformance/demonstration evaluation**; include the evaluation setup, exact four-decision distribution, Wilson intervals, and limitations listed above.
2. Generate and include the original architecture/workflow diagrams plus the measured-results figures and tables (see [`paper-diagram-guide.md`](paper-diagram-guide.md)).
3. Archive the exact dataset files, clean-fixture configuration, and generation scripts; document that the harness requires an isolated/clean database.
4. If space allows, add an ablation using the existing evidence CSV logic or instrumented temporary harness copy (without changing production behavior) to separate the effect of conflict caps from weighting; clearly label it as a post-hoc synthetic analysis if added.

### Medium term (stronger research evaluation)

5. Collect a real, consented, lawfully obtained labelled certificate corpus across institutions, formats, scan conditions, and languages. Define a locked test split and pre-register metrics.
6. Obtain independent per-module labels or manual annotations to measure OCR, QR, signature, record-comparison, and consistency performance separately.
7. Build adversarial test cases (copied QR, tampered metadata, multiple field edits, invalid signatures, unknown issuers, unreadable scans) and test manual-review workload.
8. Compare against at least one published or standard baseline on the same real dataset, or clearly frame the study as a prototype case study rather than a benchmark paper.

### Longer term (production/research system)

9. Integrate an authorised issuer registry and real trusted-record source with record-status lifecycle and consent/privacy controls.
10. Replace the demo key with secure production key management and, if claiming document authenticity, support full-document signatures (for example PAdES) with key rotation/revocation and timestamping.
11. Measure latency, throughput, resource use, and operational cost on specified hardware; conduct an independent security review.
12. If the research contribution is meant to be learned adaptive weighting, collect sufficient labelled data to train/validate weights and compare learned adaptation with the current heuristic weighting under proper cross-validation and calibration.
