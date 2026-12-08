# AMTVM model specification

**Version:** `amtvm-1.0` (matches `TrustEngine.MODEL_VERSION`)
**Scope:** the decision model only. Extraction, storage and the web application are separate.
**Status:** prototype. All trusted records are synthetic mock data.

This document is the authority for *what the model does*. The code in
`com.amtvm.trust` must match it, and the tests named in section 11 must fail if it
does not. AMTVM is this project's own model; it is not an external standard.

---

## 1. Purpose

Given the evidence collected for one certificate, produce:

- a **score** (weighted support, 0.0 to 1.0),
- a **coverage** (how much evidence was usable, 0.0 to 1.0),
- a **confidence** (coverage reduced by disagreement, 0.0 to 1.0),
- a list of **conflicts** (contradictions, strongest first),
- exactly one **decision** from `VERIFIED`, `SUSPICIOUS`, `INCONCLUSIVE`,
  `REQUIRES_MANUAL_REVIEW`,
- a plain-language **reason**.

The engine is a pure function. It reads no database, network, clock or random source.

---

## 2. Inputs

The engine receives:

| Input | Meaning |
|---|---|
| `EvidenceResult` list | one result per evidence source (see section 3) |
| `EvidenceContext` | extracted fields, text source, QR payload, file hash, trusted record, issuer code, verification channel, duplicate count |

An evidence result carries: `type`, `available`, `status`, `trustValue` (0..1),
`explanation`, `details`.

A result is **usable** when `available == true` and `status != ERROR`.

---

## 3. Evidence sources

| Source | Question it answers | Status rule | Unavailable when |
|---|---|---|---|
| `ACADEMIC_RECORD` | Do the printed fields match the issuer's record? | `MATCH` if score >= 0.95, `PARTIAL_MATCH` if >= 0.60, else `MISMATCH` | no trusted record |
| `OCR_TEXT` | Was the text read reliably? | `VALID` if score >= 0.70, `PARTIAL_MATCH` if >= 0.45, else `INVALID` | text is empty |
| `QR_CODE` | Does the QR payload agree with the record or printed fields? | `MATCH` if score >= 0.95, `PARTIAL_MATCH` if >= 0.50, else `MISMATCH` | no QR payload |
| `SIGNATURE` | Is the QR payload signed by the claimed issuer? | `VALID` or `INVALID` | no QR payload or unknown key |
| `HASH` | Is the stored file unchanged since upload? | `VALID` or `INVALID` | no stored file or hash |
| `DUPLICATE` | Has this exact file been uploaded before? | `DUPLICATE_FOUND` or `MATCH` | never |
| `CONSISTENCY` | Do the fields make sense together? | `VALID` if 8/8 checks, `PARTIAL_MATCH` if >= 5/8, else `INVALID` | no fields |

### 3.1 `ACADEMIC_RECORD` internal weighting

| Field | Weight | Comparison |
|---|---:|---|
| `studentName` | 0.25 | text similarity |
| `cgpa` | 0.25 | equal within 0.01 |
| `course` | 0.20 | text similarity |
| `department` | 0.15 | text similarity |
| `passingYear` | 0.15 | exact year |

`score = sum(weight * similarity)`. Text similarity is 0..1; CGPA and year are
1.0 when equal, else 0.0.

### 3.2 `OCR_TEXT` score

```
score = 0.45 * sourceQuality + 0.40 * (fieldsFound / 7) + 0.15 * min(1, chars / 300)
```

`sourceQuality`: `PDF_TEXT` = 1.0, `OCR` = 0.85, anything else = 0.5.

### 3.3 `QR_CODE` score

```
score = 0.5 * similarity(qr.registerNumber, expectedRegister)
      + 0.5 * similarity(qr.certificateId, expectedCertificateId)
```

`expected*` comes from the trusted record when one exists, otherwise from the printed
fields.

### 3.4 `CONSISTENCY` checks

1. register number looks like `NNLLNNN`,
2. student name has at least two words,
3. course present,
4. department present,
5. CGPA between 0 and 10,
6. passing year between 1980 and current year + 1,
7. passing year is 1 to 6 years after the admission year encoded in the register number,
8. certificate ID starts with the issuer code.

`score = checksPassed / 8`.

---

## 4. Base weights (M1)

| Source | Weight |
|---|---:|
| `ACADEMIC_RECORD` | 0.30 |
| `SIGNATURE` | 0.15 |
| `CONSISTENCY` | 0.13 |
| `QR_CODE` | 0.12 |
| `HASH` | 0.10 |
| `OCR_TEXT` | 0.10 |
| `DUPLICATE` | 0.10 |
| **Total** | **1.00** |

Principle: evidence held by the issuer outranks evidence the system produces itself.

---

## 5. Adaptive weighting (M2)

### 5.1 OCR quality factor

```
t_OCR   = OCR trust value when OCR_TEXT is available, otherwise 0.5
factor  = 0.5 + 0.5 * t_OCR          (range 0.50 .. 1.00)
w_record = 0.30 * factor
w_qr     = 0.12 * factor
```

Only `ACADEMIC_RECORD` and `QR_CODE` are scaled, because both compare text-derived
fields.

### 5.2 Unavailable sources

```
totalWeight     = sum of adapted weights over all seven sources
availableWeight = sum of adapted weights over usable sources
coverage        = availableWeight / totalWeight        (0 when totalWeight = 0)
score           = sum(w_i * trust_i) / availableWeight (0 when availableWeight = 0)
weightShare_i   = w_i / availableWeight                (usable sources only)
```

An unavailable source does not vote. The remaining votes are renormalised, so
`weightShare` sums to 1.0 when any evidence is usable.

---

## 6. Conflict detection (M3)

A conflict is recorded separately from the score. Conflicts are sorted
**HARD_FAIL, then CRITICAL, then MAJOR**.

| Condition | Field | Severity |
|---|---|---|
| Record similarity for `cgpa` < 0.95 | `cgpa` | `CRITICAL` |
| Record similarity for `passingYear` < 0.95 | `passingYear` | `CRITICAL` |
| Record similarity for `studentName` < 0.50 | `studentName` | `CRITICAL` |
| Record similarity for `studentName` in 0.50 .. < 0.95 | `studentName` | `MAJOR` |
| Record similarity for `course` < 0.95 | `course` | `MAJOR` |
| Record similarity for `department` < 0.95 | `department` | `MAJOR` |
| `SIGNATURE` status is `INVALID` | `signature` | `HARD_FAIL` |
| `HASH` status is `INVALID` | `hash` | `HARD_FAIL` |
| `QR_CODE` status is `MISMATCH` | `qrCode` | `MAJOR` |
| `CONSISTENCY` status is `MISMATCH` | `consistency` | `MAJOR` |

A duplicate is **not** a conflict. It is a warning handled in section 7.

---

## 7. Caps and penalty (M3)

After the weighted score is computed:

| Condition, checked in this order | Cap |
|---|---:|
| any `HARD_FAIL` | 0.20 |
| two or more `CRITICAL` | 0.25 |
| exactly one `CRITICAL` | 0.45 |
| any `MAJOR` | 0.70 |
| otherwise | 1.00 |

```
score = min(score, cap)
if DUPLICATE status == DUPLICATE_FOUND:
    score = max(0.0, score - 0.08)
```

The cap makes a contradiction decisive: several agreeing checks cannot outvote a
proven falsehood.

---

## 8. Confidence (M4)

```
confidence = coverage * agreementFactor

agreementFactor = 1.00  when there are no conflicts
                = 0.70  when there is exactly one conflict
                = 0.50  when there are two or more conflicts
```

Confidence therefore falls for two independent reasons: missing evidence (coverage)
and contradictory evidence (agreement).

---

## 9. Decision order (M5)

Evaluated top to bottom; the first matching rule wins.

| Step | Condition | Decision |
|---:|---|---|
| 1 | any `HARD_FAIL` conflict | `SUSPICIOUS` |
| 2 | any `CRITICAL` conflict | `SUSPICIOUS` |
| 3 | any `MAJOR` conflict | `REQUIRES_MANUAL_REVIEW` |
| 4 | issuer unavailable (channel `NONE`, or no record and no channel) | `INCONCLUSIVE` |
| 5 | no trusted record | `INCONCLUSIVE` |
| 6 | coverage < 0.40 | `INCONCLUSIVE` |
| 7 | score < 0.60 | `SUSPICIOUS` |
| 8 | score >= 0.85 and confidence >= 0.70 and record status is `MATCH` | `VERIFIED` |
| 9 | record not confirmed | `REQUIRES_MANUAL_REVIEW` |
| 10 | otherwise | `REQUIRES_MANUAL_REVIEW` |

The order is part of the model. For example, a major conflict is reviewed even when
the issuer channel is `NONE`, because a concrete contradiction is more informative
than missing infrastructure.

---

## 10. Invariants

These must hold for every input.

| ID | Invariant |
|---|---|
| I1 | A valid QR and signature alone can never produce `VERIFIED`. |
| I2 | Without a trusted record, the decision is never `VERIFIED`. |
| I3 | An issuer with channel `NONE` yields `INCONCLUSIVE` unless a conflict rule outranks it. |
| I4 | `score`, `coverage` and `confidence` are always in 0.0 .. 1.0. |
| I5 | The seven base weights sum to 1.0. |
| I6 | `weightShare` sums to 1.0 when any evidence is usable. |
| I7 | When a conflict exists, the score never exceeds its cap. |
| I8 | Only the four `Decision` values are produced. |
| I9 | A duplicate is never a conflict and never alone produces `SUSPICIOUS`. |
| I10 | The engine has no side effects: same inputs give the same output. |

---

## 11. Rule-to-test map

Run `mvn test` from `backend`. Every rule below is executable.

| Rule | Test |
|---|---|
| M1 base weights and total | `AmtvmModelConformanceTest#baseWeightsMatchModel` |
| M2 unavailable source, renormalisation | `AmtvmModelConformanceTest#unavailableSourceIsRemovedAndVotesRenormalise` |
| M2 poor OCR shrinks record and QR votes | `AmtvmModelConformanceTest#poorOcrShrinksRecordAndQrVotes` |
| M2 poor OCR shrinks record vote (older test) | `TrustEngineTest#poorOcrReducesRecordWeight` |
| M3 two critical conflicts cap 0.25 | `AmtvmModelConformanceTest#twoCriticalConflictsCapAt025` |
| M3 invalid hash is hard fail 0.20 | `AmtvmModelConformanceTest#invalidHashIsHardFailAt020` |
| M3 QR mismatch is major 0.70 | `AmtvmModelConformanceTest#qrMismatchIsMajorAt070` |
| M3 consistency mismatch is major 0.70 | `AmtvmModelConformanceTest#consistencyMismatchIsMajorAt070` |
| M3 duplicate penalty 0.08 | `AmtvmModelConformanceTest#duplicatePenaltyIs008` |
| M3 duplicate goes to manual review | `TrustEngineTest#duplicateNeedsManualReview` |
| M4 one conflict gives 0.70 confidence | `AmtvmModelConformanceTest#oneConflictGives70PercentConfidence` |
| M4 two conflicts give 0.50 confidence | `AmtvmModelConformanceTest#twoConflictsGive50PercentConfidence` |
| M5 hard fail outranks critical | `AmtvmModelConformanceTest#hardFailOutranksCritical` |
| M5 major outranks issuer unavailable | `AmtvmModelConformanceTest#majorConflictOutranksIssuerUnavailable` |
| M5 empty evidence is inconclusive | `AmtvmModelConformanceTest#emptyEvidenceIsInconclusive` |
| M5 score below 0.60 is suspicious | `AmtvmModelConformanceTest#weakUsableEvidenceIsSuspicious` |
| M5 verified requires a MATCH record | `AmtvmModelConformanceTest#partialRecordMatchCannotVerify` |
| M5 genuine certificate is verified | `TrustEngineTest#genuineIsVerified` |
| M5 CGPA tampering is suspicious | `TrustEngineTest#tamperedCgpaIsSuspicious` |
| M5 name misspelling needs review | `TrustEngineTest#tamperedNameNeedsManualReview` |
| M5 no issuer source is inconclusive | `TrustEngineTest#noIssuerSourceIsInconclusive` |
| M5 invalid signature is suspicious | `TrustEngineTest#invalidSignatureIsSuspicious` |
| M5 low confidence prevents verified | `TrustEngineTest#lowConfidencePreventsVerified` |
| M5 missing QR verifies with lower confidence | `TrustEngineTest#missingQrVerifiesWithLowerConfidence` |
| M5 completely different name is critical | `TrustEngineTest#completelyDifferentNameIsCritical` |
| M5 too little evidence is inconclusive | `TrustEngineTest#tooLittleEvidenceIsInconclusive` |
| I1, I2 QR and signature alone cannot verify | `TrustEngineTest#qrAndSignatureAloneCannotVerify` |
| I4, I6 score and shares are well formed | `TrustEngineTest#weightsAndScoreAreWellFormed` |

---

## 12. Change control

Changing any constant in `TrustWeights` or `TrustEngine` is a **model change** and
requires all three steps:

1. update this document and the version string if the behaviour changes,
2. update or add the conformance test for the changed rule,
3. regenerate `docs/evaluation-results.md` and update the README numbers.

This keeps the specification, the tests and the published results consistent.
