# Experimental Results (IEEE-Style Section Draft)

> **How to use this draft.** Paste this section into the paper and renumber figures/tables to match the final manuscript. Figure references below assume the architecture diagram is Fig. 1 and the verification workflow is Fig. 2; the measured-result figures are therefore cited as Figs. 4–7 (mapping: Fig. 4 = `fig1_metrics_comparison`, Fig. 5 = `fig2_confusion_matrix`, Fig. 6 = `fig3_evidence_outcomes`, Fig. 7 = `fig4_case_trust_scores`). Every number comes from the measured clean-fixture evaluation output and the CSVs in `docs/research/data/`. All data are synthetic/mock.

---

## V. Experimental Results

### A. Evaluation Setup and Dataset

To examine whether the implemented AMTVM rules behave as specified, we evaluated the prototype on a labelled set of synthetic academic certificates. Every certificate was processed through the same upload and verification pipeline used by the application: file validation and storage, PDF text extraction or OCR, QR decoding, Ed25519 signature verification, academic-record comparison, duplicate detection, document-consistency checks, and the AMTVM trust engine. No decision was simulated outside the application code. The evaluation set, the mock institutions (DIT, SCE, and MIS), and the trusted academic records are synthetic; no real student, institution, or academic record was used, and no real college or university integration was performed.

The evaluation set contains 23 synthetic documents: 11 genuine certificates (including no-QR, scanned, low-resolution, rotated, noisy, multipage, manual-channel-issuer, and unreadable-QR variants), 9 fraudulent certificates (one for each targeted alteration: CGPA, name, passing year, course, department, swapped register number, corrupted signature, contradictory QR, and impossible CGPA), 2 unverifiable certificates (unknown register number and issuer with no verification channel), and 1 exact duplicate of a genuine certificate. Table I summarises the composition. The duplicate case (B01) is reported but excluded from the scored set because downgrading an exact re-upload to manual review is a policy choice rather than a correct/incorrect label. The two unverifiable cases are excluded from the binary fraud-detection metrics and evaluated separately in the three-class analysis. Thus, the binary scored set contains 20 cases (11 genuine, 9 fraudulent), and the three-class scored set contains 22 cases.

We compared the full AMTVM model with three simpler methods implemented in the same offline evaluation harness and evaluated on the same dataset and labels: (i) **QR and signature only**, which trusts the QR payload and issuer signature; (ii) **plain weighted average**, which uses all available sources with the base weights but without adaptive weighting or conflict caps; and (iii) **trusted record only**, which trusts the institution's academic record. For the binary table, the positive class is **fraudulent**, because accepting a forged certificate is the more consequential error: TP denotes a forged certificate rejected, FP a genuine certificate rejected, TN a genuine certificate accepted, and FN a forged certificate accepted. Precision, recall, F1-score, accuracy, false accept rate (FN divided by FN + TP), and false reject rate (FP divided by FP + TN) are computed from these counts; ratio denominators are handled safely. For the three-class analysis, `VERIFIED` maps to ACCEPT, `SUSPICIOUS` and `REQUIRES_MANUAL_REVIEW` map to REJECT, and `INCONCLUSIVE` maps to UNVERIFIABLE. Because this mapping hides the distinction between automatic rejection and manual review, we also report the exact four-decision distribution.

**TABLE I. Composition of the Synthetic Evaluation Set**

| Group | Cases | Scored | Description |
|---|---:|---|---|
| Genuine | 11 (G01–G11) | Yes | Genuine certificates, including no-QR, scanned/OCR, manual-channel issuer, low-resolution, rotated, noisy, multipage, and unreadable-QR variants |
| Fraudulent | 9 (F01–F09) | Yes | Altered CGPA, name, passing year, course, department; swapped register number; corrupted signature; contradictory QR; impossible CGPA |
| Unverifiable | 2 (U01–U02) | Yes | Unknown register number; issuer with no verification channel |
| Duplicate | 1 (B01) | No | Exact duplicate of G01; policy case reported only |
| **Total** | **23** | **22 scored (20 binary)** | Binary metrics exclude the 2 unverifiable cases and B01 |

### B. Comparative Fraud-Detection Performance

Table II reports the binary fraud-detection results on the 20 scored cases. Fig. 4 visualises the same comparison.

**TABLE II. Fraud-Detection Performance on the 20 Scored Synthetic Cases (11 Genuine, 9 Fraudulent)**

| Method | TP | FP | TN | FN | Precision | Recall | F1 | Accuracy | False accept | False reject |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **AMTVM (full model)** | 9 | 0 | 11 | 0 | 100.0% | 100.0% | 100.0% | 100.0% | 0.0% | 0.0% |
| QR and signature only | 3 | 3 | 8 | 6 | 50.0% | 33.3% | 40.0% | 55.0% | 66.7% | 27.3% |
| Plain weighted average | 1 | 0 | 11 | 8 | 100.0% | 11.1% | 20.0% | 60.0% | 88.9% | 0.0% |
| Trusted record only | 7 | 0 | 11 | 2 | 100.0% | 77.8% | 87.5% | 90.0% | 22.2% | 0.0% |

The full model produced 9/9 correct rejections of forged documents and 11/11 correct acceptances of genuine documents on this synthetic set. Because the sample is small, this estimate carries wide uncertainty: the two-sided 95% Wilson interval for binary accuracy is 83.9–100.0%, and the interval for recall (and precision) on the 9 fraudulent cases is 70.1–100.0%.

The simpler methods failed in distinct, interpretable ways. **QR and signature only** accepted six forged documents (F01–F05 and F09) whose printed fields had been altered while the QR payload and signature remained valid, and it rejected three genuine documents (G04, G06, and G11) because a QR or signature source it relied on was unavailable. **Plain weighted average** accepted eight forged documents (F01–F05 and F07–F09): without conflict caps, several agreeing checks outvoted a decisive contradiction (for example, a tampered CGPA). **Trusted record only** accepted two forged documents, F07 (corrupted signature) and F08 (QR contradicting the document), because those defects do not alter the academic record fields it checks.

These comparisons are consistent with the design rationale of multi-evidence fusion: field tampering is caught by the trusted-record comparison, corrupted signatures by signature verification, and contradictory QR payloads by QR checks, while unavailable sources reduce confidence instead of implying fraud. The results should not be read as proof that AMTVM is universally superior to these methods; they show that, on this synthetic set, the combination of evidence and conflict handling avoids the specific failure modes of the simpler strategies.

![Fig. 4: Fraud-detection performance of verification methods](figures/fig1_metrics_comparison.png)

*Fig. 4. Fraud-detection performance of the four methods on the 20 scored synthetic cases. Source: `performance-comparison.csv`; vector versions are in `docs/research/figures/`.*

### C. Decision-Level Agreement and Operational Distribution

Table III gives the three-class agreement for AMTVM. The matrix is diagonal: all 11 genuine cases were accepted, all 9 fraudulent cases were rejected, and both unverifiable cases were reported as UNVERIFIABLE. Three-class accuracy is 22/22 = 100.0% (95% Wilson CI 85.1–100.0%). The two unverifiable cases (U01 and U02) were correctly returned as `INCONCLUSIVE` rather than being falsely rejected as fraudulent. Figure 5 shows the same matrix as a heatmap.

**TABLE III. Three-Class Agreement for AMTVM (Scored Synthetic Cases, n = 22)**

| Expected \ Predicted | ACCEPT | REJECT | UNVERIFIABLE | Total |
|---|---:|---:|---:|---:|
| GENUINE | 11 | 0 | 0 | 11 |
| FRAUDULENT | 0 | 9 | 0 | 9 |
| UNVERIFIABLE | 0 | 0 | 2 | 2 |
| **Total** | **11** | **9** | **2** | **22** |

![Fig. 5: Three-class confusion matrix for AMTVM](figures/fig2_confusion_matrix.png)

*Fig. 5. Three-class confusion matrix for AMTVM on the 22 scored synthetic cases (ACCEPT = VERIFIED; REJECT = SUSPICIOUS or REQUIRES_MANUAL_REVIEW; UNVERIFIABLE = INCONCLUSIVE).*

The three-class REJECT column combines two operationally different outcomes, so Table IV reports the exact four-decision distribution. All 11 genuine cases were `VERIFIED`. Among the 9 fraudulent cases, 5 were automatically `SUSPICIOUS` (F01, F03, F06, F07, F09) and 4 required manual review (`REQUIRES_MANUAL_REVIEW`: F02, F04, F05, F08); none was `VERIFIED`. Both unverifiable cases were `INCONCLUSIVE`. The manual-review outcome is therefore an important operational cost: while the binary/three-class analysis counts all 9 fraudulent cases as rejected, four still require human attention. The duplicate case B01 scored 0.84 and returned `REQUIRES_MANUAL_REVIEW`, as intended by the duplicate policy.

**TABLE IV. Exact Four-Decision Distribution for Scored Synthetic Cases**

| Expected class | VERIFIED | SUSPICIOUS | REQUIRES_MANUAL_REVIEW | INCONCLUSIVE | Total scored |
|---|---:|---:|---:|---:|---:|
| GENUINE | 11 | 0 | 0 | 0 | 11 |
| FRAUDULENT | 0 | 5 | 4 | 0 | 9 |
| UNVERIFIABLE | 0 | 0 | 0 | 2 | 2 |

Two cases illustrate why the trust score must not be interpreted as a probability of authenticity. U01 (unknown register number) scored 0.95 and U02 (issuer has no verification channel) scored 1.00, yet both were `INCONCLUSIVE` because no trusted record or issuer verification channel was available; the decision rules override the score when required external evidence is missing. Conversely, G04 (no QR) and G11 (unreadable QR) remained `VERIFIED` at score 1.00 with lower confidence (0.73), showing that missing evidence reduces confidence but is not itself treated as proof of fraud. Figure 7 in the Appendix/Supplementary Material plots the trust score and final decision for every case.

### D. Evidence-Wise Analysis

To understand how individual modules contributed, we exported all 23 × 7 = 161 evidence outcomes from the verification responses. Table V summarises availability, statuses, trust values, and conflict triggers for each evidence source; Fig. 6 visualises the status counts.

**TABLE V. Evidence-Wise Outcomes Across the 23 Synthetic Documents**

| Evidence source | Base weight | Available | Status breakdown | Mean trust (available) | Conflict cases |
|---|---:|---:|---|---:|---:|
| ACADEMIC_RECORD | 0.30 | 22 | MATCH=15; PARTIAL_MATCH=6; MISMATCH=1; UNAVAILABLE=1 | 0.9261 | 7 (8 entries) |
| OCR_TEXT | 0.10 | 23 | VALID=23 | 0.9883 | 0 |
| QR_CODE | 0.12 | 21 | MATCH=19; MISMATCH=2; UNAVAILABLE=2 | 0.9226 | 2 |
| SIGNATURE | 0.15 | 19 | VALID=18; INVALID=1; UNAVAILABLE=4 | 0.9474 | 1 |
| HASH | 0.10 | 23 | VALID=23 | 1.0000 | 0 |
| DUPLICATE | 0.10 | 23 | MATCH=22; DUPLICATE_FOUND=1 | 0.9652 | 0 |
| CONSISTENCY | 0.13 | 23 | VALID=21; PARTIAL_MATCH=2 | 0.9837 | 0 |

`ACADEMIC_RECORD` was the most decisive source, triggering 7 of the 9 conflict cases and 8 individual field-level conflict entries (altered CGPA, name, passing year, course, department, and register-number cases). `QR_CODE` produced MAJOR conflicts in F06 and F08, and `SIGNATURE` produced the only HARD_FAIL conflict in F07 (corrupted signature). Under the implemented conflict rules, a CRITICAL conflict caps the score at 0.45, a MAJOR-only conflict caps it at 0.70, two CRITICAL conflicts cap it at 0.25, and a HARD_FAIL caps it at 0.20; these caps explain the observed scores (for example, F01 = 0.45, F02 = 0.70, F06 = 0.25, F07 = 0.20) and their decisions. The failing QR and signature cases also explain why the trusted-record-only baseline failed on F07 and F08.

Three evidence modules require careful interpretation. First, `OCR_TEXT` returned `VALID` for all 23 documents, including every fraudulent document, because `VALID` means the extracted text was readable and sufficiently complete, not that the certificate was authentic. Second, `HASH` returned `VALID` for all 23 documents because the harness uploaded each file and immediately verified the stored file against the fingerprint recorded at upload; the hash check is an integrity-at-rest control against post-upload replacement or corruption, not an independent authenticity test for a freshly uploaded forgery. Third, `CONSISTENCY` produced 21 `VALID` and 2 `PARTIAL_MATCH` outcomes without directly triggering a conflict entry in this run; F09 ("impossible CGPA") was rejected through the academic-record CGPA conflict and partial record trust, not via a consistency `MISMATCH`.

Observed weight shares also confirm that the implemented adaptation is rule-based rather than learned. Base weights are 0.30, 0.10, 0.12, 0.15, 0.10, 0.10, and 0.13 (sum 1.00). Unavailable sources are excluded and the remaining weights renormalized; for example, at G04 (QR and signature unavailable) `ACADEMIC_RECORD` carries 0.30/0.73 = 0.4110, and at U01 (record unavailable) the remaining sources are divided by 0.70. In addition, the weights of `ACADEMIC_RECORD` and `QR_CODE` are scaled by `0.5 + 0.5 × t_ocr`, so lower OCR quality slightly reduces the influence of the two OCR-dependent comparisons. No weight is trained from data.

![Fig. 6: Evidence-module outcomes across the evaluation set](figures/fig3_evidence_outcomes.png)

*Fig. 6. Status counts for the seven evidence modules across the 23 synthetic documents (each row totals 23 cases). Source: `evidence-cases.csv` / `evidence-summary.csv`.*

### E. Threats to Validity and Scope of Claims

The results above must be interpreted in light of several limitations.

1. **Synthetic, small, and targeted data.** All 23 documents, institutions, and records are synthetic. The set was generated by the project's own dataset generator and constructed around the tamper types the model targets. With n = 20 binary and n = 22 three-class cases, the 100% point estimates have wide Wilson intervals (for example, 83.9–100.0% for binary accuracy). The results demonstrate rule conformance and comparative behaviour on this set; they do not establish real-world accuracy, generalization, or production readiness.
2. **No independent holdout.** Decision thresholds were tuned on an earlier sample set and sit between its observed clusters (`docs/architecture.md`, Section 5.6). The current synthetic set is therefore not a fully independent held-out test set. The high scores are consistent with expected rule behaviour when cases match the implemented rules; they are not evidence of learned generalization.
3. **Heuristic, not learned, adaptation.** The "adaptive" weighting consists of availability renormalization and OCR-quality scaling of two comparisons. The paper should not describe it as trained or machine-learned adaptation.
4. **Coarse binary mapping.** Both `SUSPICIOUS` and `REQUIRES_MANUAL_REVIEW` map to REJECT in the binary and three-class tables. Four of the nine fraudulent cases were routed to manual review rather than automatic `SUSPICIOUS`; both the 5/4 split and the operational manual-review cost must be reported.
5. **Evidence-module scope.** `HASH` is always valid when verification immediately follows upload; `OCR_TEXT` validity reflects extractability rather than authenticity; `CONSISTENCY` did not trigger a conflict entry in this run. Per-module accuracy cannot be claimed from these status counts because independent per-module ground-truth labels were not collected.
6. **Prototype security and integration limits.** No real college/university integration or issuer registry was used; trusted records are seeded mock data. The demonstration Ed25519 private key is public in the source and is not a security control, and the signature covers the QR payload rather than a full-document PAdES/PKCS#7 signature. The CGPA comparison tolerates a difference of up to 0.01, so a forgery inside that tolerance would be treated as a match. The duplicate case B01 is unscored.
7. **Baseline scope.** The baselines are simple reference strategies implemented in the same harness, not an exhaustive comparison with prior literature or a full ablation of every AMTVM component. An independent evaluation on real, lawfully obtained, held-out data—with adversarial cases, per-tamper-type analysis, manual-review workload measurement, and component ablations—is needed before stronger scientific claims are made.

In summary, on the small synthetic demonstration set, the full AMTVM model returned no false acceptances of forged certificates and no false rejections of genuine certificates (binary accuracy 100.0%, 95% Wilson CI 83.9–100.0%), all 9 fraudulent cases were rejected (5 `SUSPICIOUS`, 4 `REQUIRES_MANUAL_REVIEW`), all 11 genuine cases were `VERIFIED`, and both unverifiable cases were `INCONCLUSIVE` (three-class accuracy 100.0%, 95% Wilson CI 85.1–100.0%). These findings show that the implemented rules behave as documented on a targeted synthetic set and that combining multiple evidence sources with conflict-aware decision rules avoids the failure modes of the simpler baselines tested; they are not a claim of real-world accuracy or production validation.
