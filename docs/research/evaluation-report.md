# AMTVM Evaluation Report

**Paper:** *An Intelligent Framework for Certificate Authenticity Verification Using Adaptive Multi-Evidence Trust Vector Modeling (AMTVM)*

**Report date:** 15 December 2026

**Evaluation type:** Synthetic, rule-conformance demonstration (not real-world accuracy validation)

**Primary data:** [`per-case-results.csv`](data/per-case-results.csv), [`evidence-cases.csv`](data/evidence-cases.csv), and the clean-fixture harness output in [`harness-output-clean-run.md`](data/harness-output-clean-run.md).

---

## 1. Purpose and scope

This report evaluates whether the AMTVM prototype behaves as documented on a small, labelled, synthetic set of academic certificates. It compares the full AMTVM model with three simpler verification methods that are already implemented in the project's offline evaluation harness:

1. **AMTVM (full model)** — all seven evidence sources, adaptive weighting, conflict caps, and fixed decision order.
2. **QR and signature only** — trusts the QR payload and issuer signature.
3. **Plain weighted average** — uses all available evidence with the base weights, without adaptive weighting or conflict caps.
4. **Trusted record only** — trusts the institution's academic record lookup.

The evaluation measures **rule conformance and comparative behaviour on the synthetic set**. It does **not** measure real-world accuracy, because the dataset is small, synthetic, and built around the tamper types the rules are designed to detect. All institutions and records are mock data (for example, DIT, SCE, and MIS). No real college or university was integrated.

---

## 2. What was measured

### 2.1 Dataset

The labelled set contains **23 synthetic documents**:

| Group | Cases | Description | Scored? |
|---|---:|---|---|
| Genuine certificates | 11 (G01–G11) | Genuine certificates, including no-QR, scanned/OCR, manual-channel issuer, low-resolution, rotated, noisy, multipage, and unreadable-QR variants | Yes |
| Fraudulent certificates | 9 (F01–F09) | Altered CGPA, name, passing year, course, department, swapped register number, corrupted signature, contradictory QR, and impossible CGPA | Yes |
| Unverifiable certificates | 2 (U01–U02) | Unknown register number; issuer with no verification channel | Yes |
| Duplicate | 1 (B01) | Exact duplicate of G01 | No (policy case; reported only) |

All 23 documents were passed through the application's real upload and verification pipeline: upload, PDF text extraction or OCR, QR decoding, Ed25519 signature verification, academic-record comparison, duplicate detection, consistency checks, and the AMTVM trust engine. The per-evidence table contains **23 × 7 = 161 evidence module results**.

### 2.2 Provenance of the measured numbers

- A clean seeded fixture was created with the project's three MOCK institutions and seven MOCK academic records.
- The offline evaluation harness was run against that clean fixture on 15 December 2026. It produced **23 per-case outcomes** and regenerated `evaluation-cases.csv`.
- The regenerated per-case CSV was **identical** to the existing published `docs/evaluation-cases.csv`; the published results were reproduced.
- Per-evidence values, statuses, trust values, weight shares, and conflict fields were exported from the `VerificationResponse` data during the same run using a temporary instrumented copy of `EvaluationService`. The core verification and trust-model code was not modified.
- All **112 backend unit tests** passed before the rerun (`mvn -B -ntp test`).
- The local database and uploads were backed up before the run and restored afterwards. For reproducibility, the harness must be run against a backup or an isolated/clean fixture database, because a modified live database can change results (for example, if an expected mock record has been removed).

### 2.3 Metric definitions

For the binary fraud-detection table, the **positive class is fraudulent**, because accepting a forged certificate is the more dangerous error:

- **TP** = forged certificate rejected
- **FP** = genuine certificate rejected
- **TN** = genuine certificate accepted
- **FN** = forged certificate accepted
- **Precision** = TP / (TP + FP)
- **Recall** = TP / (TP + FN)
- **F1-score** = 2 × Precision × Recall / (Precision + Recall)
- **Accuracy** = (TP + TN) / (TP + FP + TN + FN)
- **False accept rate** = FN / (FN + TP) — share of forged certificates that were accepted
- **False reject rate** = FP / (FP + TN) — share of genuine certificates that were rejected

Unverifiable cases (U01–U02) are excluded from the binary table and evaluated separately in the three-class table. Denominators are handled safely (a zero denominator returns 0 in the implementation). All denominators in this run were non-zero.

For the **three-class agreement** table:

- `VERIFIED` maps to **ACCEPT**.
- `SUSPICIOUS` and `REQUIRES_MANUAL_REVIEW` both map to **REJECT**.
- `INCONCLUSIVE` maps to **UNVERIFIABLE**.

This mapping is useful for comparison, but it hides an important operational detail: four fraudulent cases were routed to **manual review** rather than an automatic `SUSPICIOUS` decision. Section 3.4 shows the exact four-decision distribution so this detail is not lost.

---

## 3. Main results

### 3.1 Fraud-detection performance (binary, scored cases)

The binary set has **n = 20** scored cases (11 genuine, 9 fraudulent); the two unverifiable cases and the unscored duplicate are excluded.

| Method | TP | FP | TN | FN | Precision | Recall | F1 | Accuracy | False accept | False reject |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **AMTVM (full model)** | 9 | 0 | 11 | 0 | 100.0% | 100.0% | 100.0% | 100.0% | 0.0% | 0.0% |
| QR and signature only | 3 | 3 | 8 | 6 | 50.0% | 33.3% | 40.0% | 55.0% | 66.7% | 27.3% |
| Plain weighted average | 1 | 0 | 11 | 8 | 100.0% | 11.1% | 20.0% | 60.0% | 88.9% | 0.0% |
| Trusted record only | 7 | 0 | 11 | 2 | 100.0% | 77.8% | 87.5% | 90.0% | 22.2% | 0.0% |

*Source: [`performance-comparison.csv`](data/performance-comparison.csv), recomputed from the measured outcomes and cross-checked against the clean harness run.*

![Figure 1: Fraud-detection performance of the four methods](figures/fig1_metrics_comparison.png)

*Figure 1. Fraud-detection performance of verification methods on the 20 scored synthetic cases (11 genuine, 9 fraudulent). PNG version; vector PDF and SVG are in [`figures/`](figures/).*

### 3.2 Where each baseline failed

| Method | False accepts (forged accepted) | False rejects (genuine rejected) |
|---|---|---|
| AMTVM (full model) | None | None |
| QR and signature only | F01, F02, F03, F04, F05, F09 | G04, G06, G11 |
| Plain weighted average | F01, F02, F03, F04, F05, F07, F08, F09 | None |
| Trusted record only | F07, F08 | None |

The failures show why the combination of evidence matters on this set:

- QR + signature only accepts field-tampered documents whose QR payload and signature are still valid (F01–F05, F09), and rejects genuine documents when a required QR/signature source is unavailable (G04, G06, G11).
- The plain weighted average misses tampering because agreeing checks can outvote a decisive contradiction; it accepted eight forged documents.
- The trusted record only catches field tampering but cannot detect a corrupted signature (F07) or a QR that contradicts the document (F08).

### 3.3 Three-class agreement (AMTVM)

| Expected \ Predicted | ACCEPT | REJECT | UNVERIFIABLE | Total |
|---|---:|---:|---:|---:|
| GENUINE | 11 | 0 | 0 | 11 |
| FRAUDULENT | 0 | 9 | 0 | 9 |
| UNVERIFIABLE | 0 | 0 | 2 | 2 |
| **Total** | **11** | **9** | **2** | **22** |

**Three-class accuracy:** 22 / 22 = **100.0%**.

The two unverifiable cases (U01, U02) were correctly reported as `INCONCLUSIVE` rather than being falsely rejected as fraudulent. The duplicate case B01 is excluded from this matrix because it is a policy case (exact re-upload), not a right/wrong label.

![Figure 2: Confusion matrix of AMTVM decisions](figures/fig2_confusion_matrix.png)

*Figure 2. Three-class confusion matrix for AMTVM on the 22 scored synthetic cases. ACCEPT = VERIFIED; REJECT = SUSPICIOUS or REQUIRES_MANUAL_REVIEW; UNVERIFIABLE = INCONCLUSIVE.*

### 3.4 Exact decision distribution (keeps manual review visible)

| Expected class | VERIFIED | SUSPICIOUS | REQUIRES_MANUAL_REVIEW | INCONCLUSIVE | Total scored |
|---|---:|---:|---:|---:|---:|
| GENUINE | 11 | 0 | 0 | 0 | 11 |
| FRAUDULENT | 0 | 5 | 4 | 0 | 9 |
| UNVERIFIABLE | 0 | 0 | 0 | 2 | 2 |

*Source: [`decision-distribution-scored.csv`](data/decision-distribution-scored.csv).*

Key point for the paper: **all 9 fraudulent cases were rejected at the binary/three-class level, but only 5 were automatically `SUSPICIOUS`; 4 required manual review**. None of the fraudulent cases was `VERIFIED`. If manual-review capacity is limited, these 4 cases still consume human effort, and the paper should report this operational cost rather than hiding it inside a binary rejection label.

### 3.5 Small-sample uncertainty

Because n is small, point estimates such as 100.0% should be reported with uncertainty. The table below gives two-sided 95% Wilson score intervals; these are descriptive only and do not turn the small synthetic sample into a population estimate.

| Metric | Successes k / n | Estimate | 95% Wilson CI |
|---|---:|---:|---:|
| Binary accuracy | 20 / 20 | 100.0% | 83.9% – 100.0% |
| Precision (fraudulent class, TP / (TP + FP)) | 9 / 9 | 100.0% | 70.1% – 100.0% |
| Recall / sensitivity (fraudulent class, TP / (TP + FN)) | 9 / 9 | 100.0% | 70.1% – 100.0% |
| Three-class accuracy | 22 / 22 | 100.0% | 85.1% – 100.0% |

*Source: [`metrics-confidence-intervals.csv`](data/metrics-confidence-intervals.csv).*

In the paper, write for example: *"On the 20 scored synthetic cases, the full model produced 9/9 correct rejections of forged documents and 11/11 correct acceptances of genuine documents (binary accuracy 100.0%, 95% Wilson CI 83.9–100.0%). Because the set is small, synthetic, and designed around the implemented rules, this is evidence of rule-conformance rather than real-world accuracy."*

---

## 4. Per-case outcomes

| ID | File | Expected | Decision | Score | Confidence | Coverage | Conflicts | Scored / correct |
|---|---|---|---:|---:|---:|---:|---:|---|
| G01 | `genuine_arun.pdf` | GENUINE | VERIFIED | 1.00 | 1.00 | 1.00 | 0 | yes / yes |
| G02 | `genuine_divya.pdf` | GENUINE | VERIFIED | 1.00 | 1.00 | 1.00 | 0 | yes / yes |
| G03 | `genuine_rahul.pdf` | GENUINE | VERIFIED | 1.00 | 1.00 | 1.00 | 0 | yes / yes |
| G04 | `genuine_no_qr.pdf` | GENUINE | VERIFIED | 1.00 | 0.73 | 0.73 | 0 | yes / yes |
| G05 | `genuine_scanned.png` | GENUINE | VERIFIED | 0.99 | 1.00 | 1.00 | 0 | yes / yes |
| G06 | `genuine_sce.pdf` | GENUINE | VERIFIED | 1.00 | 0.85 | 0.85 | 0 | yes / yes |
| G07 | `robust_low_dpi.png` | GENUINE | VERIFIED | 0.99 | 1.00 | 1.00 | 0 | yes / yes |
| G08 | `robust_rotated_90.png` | GENUINE | VERIFIED | 0.99 | 1.00 | 1.00 | 0 | yes / yes |
| G09 | `robust_noisy.png` | GENUINE | VERIFIED | 0.99 | 1.00 | 1.00 | 0 | yes / yes |
| G10 | `robust_multipage.pdf` | GENUINE | VERIFIED | 1.00 | 1.00 | 1.00 | 0 | yes / yes |
| G11 | `robust_unreadable_qr.pdf` | GENUINE | VERIFIED | 1.00 | 0.73 | 0.73 | 0 | yes / yes |
| F01 | `fraud_cgpa.pdf` | FRAUDULENT | SUSPICIOUS | 0.45 | 0.70 | 1.00 | 1 | yes / yes |
| F02 | `fraud_name.pdf` | FRAUDULENT | REQUIRES_MANUAL_REVIEW | 0.70 | 0.70 | 1.00 | 1 | yes / yes |
| F03 | `fraud_year.pdf` | FRAUDULENT | SUSPICIOUS | 0.45 | 0.70 | 1.00 | 1 | yes / yes |
| F04 | `fraud_course.pdf` | FRAUDULENT | REQUIRES_MANUAL_REVIEW | 0.70 | 0.70 | 1.00 | 1 | yes / yes |
| F05 | `fraud_department.pdf` | FRAUDULENT | REQUIRES_MANUAL_REVIEW | 0.70 | 0.70 | 1.00 | 1 | yes / yes |
| F06 | `fraud_register_other.pdf` | FRAUDULENT | SUSPICIOUS | 0.25 | 0.50 | 1.00 | 3 | yes / yes |
| F07 | `fraud_signature.pdf` | FRAUDULENT | SUSPICIOUS | 0.20 | 0.70 | 1.00 | 1 | yes / yes |
| F08 | `fraud_qr_register.pdf` | FRAUDULENT | REQUIRES_MANUAL_REVIEW | 0.70 | 0.70 | 1.00 | 1 | yes / yes |
| F09 | `fraud_consistency.pdf` | FRAUDULENT | SUSPICIOUS | 0.45 | 0.70 | 1.00 | 1 | yes / yes |
| U01 | `unverifiable_unknown_register.pdf` | UNVERIFIABLE | INCONCLUSIVE | 0.95 | 0.70 | 0.70 | 0 | yes / yes |
| U02 | `unverifiable_issuer_none.pdf` | UNVERIFIABLE | INCONCLUSIVE | 1.00 | 0.85 | 0.85 | 0 | yes / yes |
| B01 | `genuine_duplicate.pdf` | GENUINE | REQUIRES_MANUAL_REVIEW | 0.84 | 1.00 | 1.00 | 0 | not scored |

*Scores shown to two decimals as in the harness output; exact values are in [`per-case-results.csv`](data/per-case-results.csv). Coverage is the available weight share; confidence = coverage × agreement.*

Observations that should be mentioned honestly in the paper:

- **U01 and U02 have high trust scores (0.95 and 1.00) but are `INCONCLUSIVE`.** This demonstrates that the decision is not a simple threshold on the trust score: missing issuer channel or missing trusted record overrides the score. The paper should explain that the trust score is not the same as a probability of authenticity.
- **B01 is an exact duplicate of G01**; its duplicate trust value is 0.20 and its score is 0.84, so the decision is `REQUIRES_MANUAL_REVIEW`. It is reported but not scored because downgrading duplicates to manual review is a policy choice.
- **G04 and G11 have lower confidence (0.73)** because QR/signature evidence is unavailable, yet they are still `VERIFIED` at score 1.00 from the remaining evidence. This illustrates the design choice that missing evidence lowers confidence/coverage but is not proof of fraud.
- **G06 (SCE, manual-channel issuer) has confidence 0.85** because the signature source is unavailable; the remaining evidence is consistent.
- **All genuine cases are correctly accepted**, including scanned, low-resolution, rotated, noisy, multipage, no-QR, and unreadable-QR variants. The evaluation set is small, so these should be described as targeted robustness checks, not a general robustness guarantee.

![Figure 4: Per-case trust score and final decision](figures/fig4_case_trust_scores.png)

*Figure 4. Per-case trust score and final decision for all 23 synthetic cases. Score alone does not determine the decision; issuer/record availability and conflicts also matter. Recommended for appendix/supplementary material or viva demonstration.*

---

## 5. Evidence-wise results (summary)

The complete evidence-wise report is in [`evidence-wise-report.md`](evidence-wise-report.md); raw per-case evidence rows are in [`evidence-cases.csv`](data/evidence-cases.csv), and the summary table is [`evidence-summary.csv`](data/evidence-summary.csv).

| Evidence source | Base weight | Available (of 23) | Status breakdown | Mean trust (available) | Conflict cases |
|---|---:|---:|---|---:|---:|
| ACADEMIC_RECORD | 0.30 | 22 | MATCH=15; PARTIAL_MATCH=6; MISMATCH=1; UNAVAILABLE=1 | 0.9261 | 7 (8 entries) |
| OCR_TEXT | 0.10 | 23 | VALID=23 | 0.9883 | 0 |
| QR_CODE | 0.12 | 21 | MATCH=19; MISMATCH=2; UNAVAILABLE=2 | 0.9226 | 2 |
| SIGNATURE | 0.15 | 19 | VALID=18; INVALID=1; UNAVAILABLE=4 | 0.9474 | 1 |
| HASH | 0.10 | 23 | VALID=23 | 1.0000 | 0 |
| DUPLICATE | 0.10 | 23 | MATCH=22; DUPLICATE_FOUND=1 | 0.9652 | 0 |
| CONSISTENCY | 0.13 | 23 | VALID=21; PARTIAL_MATCH=2 | 0.9837 | 0 |

Notes on this table:

- **ACADEMIC_RECORD** is the most decisive source: 7 conflict-triggering cases (F01–F06 and F09), with 8 individual field conflict entries.
- **OCR_TEXT** is available and `VALID` for all 23 cases, including fraudulent ones, because `VALID` means the text was readable and had sufficient quality — it is not an authenticity verdict.
- **HASH** is always `VALID` because the harness uploads a file and immediately verifies the stored file against the fingerprint recorded at upload. It detects post-upload file replacement or corruption, not a forged certificate that was uploaded as-is.
- **SIGNATURE** is `INVALID` only for F07 (`fraud_signature.pdf`), triggering a `HARD_FAIL` cap. It is unavailable for 4 physical scan cases where a payload signature could not be checked.
- **DUPLICATE** is `MATCH` for 22 cases and `DUPLICATE_FOUND` for B01; it does not create a conflict entry but contributes its low trust value (0.20) to B01's score.
- **CONSISTENCY** never triggers a conflict entry in this run; it degrades to `PARTIAL_MATCH` for U01 (0.75) and F09 (0.875). F09 is still rejected because the academic-record comparison contributes a CGPA conflict and partial trust.

![Figure 3: Evidence-module outcomes across the evaluation set](figures/fig3_evidence_outcomes.png)

*Figure 3. Status counts for all seven evidence sources across the 23 synthetic documents. Each row totals 23 cases.*

---

## 6. Honest interpretation

### 6.1 What these results do show

On this small synthetic set, the implemented AMTVM rule set behaved as documented:

- Genuine certificates were accepted (`VERIFIED`).
- Fraudulent certificates were never `VERIFIED`; five were `SUSPICIOUS` and four were `REQUIRES_MANUAL_REVIEW`.
- Unverifiable certificates were returned as `INCONCLUSIVE` instead of being falsely rejected.
- The full model outperformed each simpler baseline on the binary fraud-detection task, and the baseline failures are consistent with the evidence each baseline omits.
- The three-class mapping produced a 22/22 diagonal matrix, with all off-diagonal cells zero.
- On the 23-case set, the duplicate case was routed to manual review as a policy choice.

### 6.2 What these results do not show

- They do **not** establish real-world accuracy, generalization, or production readiness.
- They do **not** prove that AMTVM is better than all alternative methods; they compare it only with the simple baselines implemented in the same harness, using the same synthetic evidence.
- They do **not** validate real college/university integration. All institutions and academic records are mock/synthetic.
- They do **not** test adversarial attackers, compromised issuer keys, sophisticated forgeries, multilingual/handwritten documents, or real-world scan quality.
- They do **not** show that the adaptive weighting is learned or statistically optimized. In the implementation, adaptation is limited to unavailable-source renormalization and OCR-quality scaling of the ACADEMIC_RECORD and QR_CODE weights (`0.5 + 0.5 × t_ocr`). The weights are fixed base weights (0.30, 0.10, 0.12, 0.15, 0.10, 0.10, 0.13).
- They do **not** provide an independent holdout estimate: the synthetic dataset is generated by the project's own generator around the targeted tamper types, and the decision thresholds were tuned on an earlier sample set (`docs/architecture.md`, Section 5.6).

### 6.3 Small-sample and mapping caveats

- With n = 20 binary and n = 22 three-class cases, all 100.0% figures have wide Wilson intervals (83.9–100.0% for binary accuracy; 85.1–100.0% for three-class accuracy; 70.1–100.0% for precision/recall on the 9 fraudulent cases). Report these intervals alongside point estimates.
- The binary and three-class tables map both `SUSPICIOUS` and `REQUIRES_MANUAL_REVIEW` to `REJECT`. That is a valid high-level mapping, but it obscures the 5/4 automatic/manual split among the 9 fraudulent cases. Always report the exact four-decision distribution as well.
- The trust score is not a probability and is not itself accuracy. High scores can still be `INCONCLUSIVE` when a trusted record or issuer channel is missing (U01, U02).

---

## 7. Specific caveats to state in the paper

1. **Synthetic data only:** all 23 evaluation certificates and the trusted records are synthetic/mock. They were generated by the project's own synthetic data tooling and labelled by construction. No real student or institution data was used.
2. **Rule-conformance framing:** describe the results as a demonstration that the rules behave as documented on targeted synthetic cases, not as real-world accuracy or scientific validation of the model.
3. **Curated/hand-directed set:** the set covers the tamper types the model targets (field alterations, corrupted signature, contradictory QR, unverifiable cases, and scan robustness variants), and the dataset generator belongs to the same project as the trusted-record fixtures. Perfect scores are expected when the cases align with the rules.
4. **Thresholds were tuned on an earlier sample:** the decision thresholds sit in gaps between observed clusters from the earlier sample set (Section 5.6 of `docs/architecture.md`), so the current set is not a fully independent holdout. An independent validation set is needed before general accuracy claims.
5. **Adaptive weighting is heuristic, not learned:** describe it as OCR-quality scaling plus unavailable-source renormalization, not as trained adaptive weights.
6. **Automatic vs manual rejection:** 4 of 9 fraudulent cases returned `REQUIRES_MANUAL_REVIEW`, not automatic `SUSPICIOUS`. Report the manual-review workload and note that none of the 9 was `VERIFIED`.
7. **Signature scope and demo keys:** the prototype's Ed25519 demonstration key is public in source and is not a production security control. The signature covers the QR payload, not a full-document PDF PAdES/PKCS#7 signature.
8. **CGPA tolerance:** the trusted-record comparison tolerates a CGPA difference up to 0.01; a forgery within that tolerance is treated as a match. This is an intentional OCR/rounding accommodation, but it is a limitation.
9. **Hash evidence scope:** HASH validates the stored file against its upload-time fingerprint. In the harness, upload and verification happen back-to-back, so HASH is always `VALID`; it is not an independent authenticity signal for a freshly uploaded forged document.
10. **Duplicate case unscored:** B01 is excluded from the scored set because downgrading an exact re-upload to manual review is a policy choice, not a correct/incorrect answer.
11. **No real integration:** no real college/university API or registry was integrated. Institution records are seeded mock data. Do not name real institutions in the paper or claim partnerships/approvals.
12. **Single evaluation run:** these are results from one clean-fixture run of a deterministic pipeline on a fixed dataset. There is no repeated-sampling/variance estimate across datasets. Wilson intervals quantify only binomial small-sample uncertainty under a simple model, not dataset-sampling variability.

---

## 8. Recommended next evaluation steps

To make the evaluation suitable for stronger scientific claims, the following would be needed (see also [`missing-features-and-data.md`](missing-features-and-data.md)):

1. Collect a real, consented, lawfully obtained, independently labelled certificate corpus across multiple institutions, formats, scanners, resolutions, and languages, with clear genuine/forged/unverifiable ground truth.
2. Separate data into a development/tuning split and a locked held-out test split; do not tune thresholds on the test split.
3. Pre-register primary metrics: false accept rate (forged accepted), false reject rate (genuine rejected), per-decision precision/recall, manual-review rate, and calibration/coverage measures.
4. Include independent adversarial tests: compromised issuer key, copied QR with edited fields, re-uploaded duplicates, OCR spoofing, metadata manipulation, and unreadable documents.
5. Run an ablation over individual evidence sources, adaptive weighting, conflict caps, and decision rules on the same dataset/labels to isolate each component's contribution beyond the four current methods.
6. Measure operational metrics (latency, throughput, manual-review effort) on specified hardware.
7. Replace the public demo key with proper key management and a real document-signature standard (for example PAdES) before making any security claims.

---

## 9. Artifact index

| Artifact | Path |
|---|---|
| Per-case outcomes (measured) | [`data/per-case-results.csv`](data/per-case-results.csv) |
| Per-case × evidence results (measured, 161 rows) | [`data/evidence-cases.csv`](data/evidence-cases.csv) |
| Clean harness output (Markdown) | [`data/harness-output-clean-run.md`](data/harness-output-clean-run.md) |
| Method comparison table | [`data/performance-comparison.csv`](data/performance-comparison.csv) |
| Three-class confusion matrix table | [`data/confusion-matrix.csv`](data/confusion-matrix.csv) |
| Exact decision distribution table | [`data/decision-distribution-scored.csv`](data/decision-distribution-scored.csv) |
| Evidence-wise summary table | [`data/evidence-summary.csv`](data/evidence-summary.csv) |
| Wilson 95% confidence intervals | [`data/metrics-confidence-intervals.csv`](data/metrics-confidence-intervals.csv) |
| Figures (SVG, PNG, PDF) | [`figures/`](figures/) |
| Evidence-wise report | [`evidence-wise-report.md`](evidence-wise-report.md) |
| IEEE-style results section | [`experimental-results-section.md`](experimental-results-section.md) |
| Missing features and data list | [`missing-features-and-data.md`](missing-features-and-data.md) |
| Paper diagram guide | [`paper-diagram-guide.md`](paper-diagram-guide.md) |
| Generation script | [`scripts/build_research_artifacts.mjs`](scripts/build_research_artifacts.mjs) |
| Figure export script | [`scripts/export_figures.mjs`](scripts/export_figures.mjs) |
