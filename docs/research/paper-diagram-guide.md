# Paper Diagram Guide: Which Diagrams to Include and How to Make Them Authentic

**Paper:** *An Intelligent Framework for Certificate Authenticity Verification Using Adaptive Multi-Evidence Trust Vector Modeling (AMTVM)*
**Date:** 15 December 2026
**Related:** [`figures/`](figures/), [`evaluation-report.md`](evaluation-report.md), [`experimental-results-section.md`](experimental-results-section.md)

> **Short answer:** Do not use AI-generated images anywhere in the paper. Use diagrams and charts that are genuinely created from your own code, architecture, and measured CSV data—hand-authored in Draw.io/PlantUML/TikZ for the conceptual diagrams, and generated deterministically from the evaluation CSVs for the data figures. These are naturally not "AI-generated images," are reproducible, and avoid detector concerns honestly. If your goal is to avoid AI-image detectors flagging the paper, the reliable solution is provenance (vector source files, scripts, exact labels, real data), not trying to disguise synthetic images. Also check your target venue's policy on generative-AI content in figures; the safest approach is zero generative-AI imagery.

---

## 1. Recommended figure set

For a typical 6–8 page IEEE-style paper, use **two original conceptual diagrams + three measured-result figures**, plus your tables. Put the rest in an appendix or supplementary material / viva material only.

| Priority | Figure | Type | Should you include? | What it proves / supports |
|---|---|---|---|---|
| **Core 1** | **Fig. 1 — AMTVM system architecture** | Block diagram (original, vector) | **Yes** | Shows the actual prototype structure and separates the framework-free trust engine from infrastructure; supports the "framework" and modularity claims. |
| **Core 2** | **Fig. 2 — Verification and trust-vector decision workflow** | Flowchart (original, vector) | **Yes** | Explains the contribution: seven evidence sources → evidence contract → adaptive weighting/renormalization → conflict caps → fixed decision order → explainable result. |
| **Core 3** | **Fig. 3 — Fraud-detection performance comparison** (`fig1_metrics_comparison`) | Grouped bar chart from measured CSV | **Yes** | Visual summary of AMTVM vs the three reference baselines on the 20 scored synthetic cases. Pair with Table II for exact numbers. |
| **Core 4** | **Fig. 4 — Three-class confusion matrix** (`fig2_confusion_matrix`) | Heatmap/table figure from measured CSV | **Yes** (or use table if space is tight) | Shows all 22 scored cases on the three-class mapping, including correct `INCONCLUSIVE` behaviour. |
| **Core 5** | **Fig. 5 — Evidence-module outcomes** (`fig3_evidence_outcomes`) | Stacked horizontal bar chart from 161 measured evidence rows | **Yes** | Shows how the seven modules actually behaved across the 23 synthetic documents; supports the evidence-wise analysis. |
| Optional A | **Fig. 6 — Per-case trust score and decision** (`fig4_case_trust_scores`) | Categorical scatter/strip chart from measured CSV | Appendix / supplementary / viva | Useful to show that score alone does not determine decision (U01/U02 high score but `INCONCLUSIVE`; B01 duplicate manual review). Not essential in main text. |
| Optional B | **ER / data model diagram** | Entity-relationship diagram (original) | Only if a section describes the database/administration/library in detail | Shows users, institutions, trusted records, certificates, verification requests, evidence results, trust vectors, reports, and review fields. Skip if space is limited; the architecture figure already covers storage. |
| Optional C | **Deployment or sequence diagram** | Deployment / sequence diagram (original) | Mostly thesis/appendix; usually not needed in a research paper | Sequence diagram could show upload → verify → report; deployment diagram (Caddy/Tailscale/MySQL/host) is implementation detail, not a research contribution. Do not let infrastructure crowd out the trust model. |

### What not to include

- No AI-generated robots, shields, padlocks, "digital certificate" illustrations, stock photos of graduates/handshakes/campuses, or fake futuristic dashboards.
- No unlabelled conceptual art, 3D isometric server icons, glowing circuit boards, holograms, or generic "blockchain" imagery (the project explicitly does not use blockchain, MongoDB, IoT, or microservices—so do not draw those).
- No invented institution logos or real university crests/partnership logos. Mock institutions are DIT, SCE, and MIS; if you show them, label them clearly as mock/synthetic in the caption or text.
- Avoid duplicating the exact same numbers in both a table and a figure unless your venue expects both a visual summary and an exact table. A common compromise: exact numbers in the table, visual comparison in the figure; keep the confusion matrix figure and put only derived counts in text, or vice versa.

---

## 2. How to make each figure

### Fig. 1 — AMTVM System Architecture (original block diagram)

**Tool:** Draw.io (diagrams.net) desktop, PlantUML, or TikZ. **Export:** PDF/SVG vector + 300+ dpi PNG.

**Draw these layers/groups using names from the actual project:**

1. **Client layer**
   - `Admin` and `Verifier` (browser)
   - `React 19 SPA` (Vite, React Router, Axios, CSS3)
2. **API and security layer**
   - `Spring Boot REST API` (Java 21, Spring Web, Spring Data JPA, Spring Security, JWT/RBAC)
3. **Application services**
   - `Certificate Upload & Shared Library`
   - `Verification Service` (orchestration)
   - `Extraction`: `Apache PDFBox`, `Tesseract OCR (Tess4J)`, `ZXing`
   - `Trust Registry / Admin` (trusted records, institutions, users)
   - `Verification History & PDF Report`
4. **Evidence layer** (list all seven exact identifiers)
   - `ACADEMIC_RECORD` · `OCR_TEXT` · `QR_CODE` · `SIGNATURE` · `HASH` · `DUPLICATE` · `CONSISTENCY`
5. **Trust engine** (highlight as the research contribution; label `com.amtvm.trust — framework-free, pure Java`)
   - `Adaptive Weighting` (availability renormalization + OCR-quality scaling of record/QR)
   - `Conflict Detection & Caps`
   - `Trust Score, Confidence & Decision Order`
6. **Persistence**
   - `MySQL 8` (users, institutions, academic records, certificates, verification requests, evidence results, trust vectors, reports)
   - `File Storage` (uploaded certificates, generated reports)

**External/mock note:** if you include an issuer/registry box, label it **"Mock trusted-record registry (prototype)"**, not "University API", because no real institution integration exists in the evaluated prototype.

**Connections:** solid arrows for requests/control flow, dashed arrows for database reads/writes. Keep arrow direction top-to-bottom or left-to-right, with orthogonal connectors.

**Suggested caption:** *Fig. 1. Architecture of the AMTVM prototype. The modular monolith separates the framework-free trust engine (`com.amtvm.trust`) from extraction, evidence, persistence, and reporting services; institutions and trusted records are mock data in the evaluated prototype.*

**Claim it supports:** the framework is a real implemented architecture with evidence modules feeding a trust engine and persistable explainable results—not a conceptual diagram of unimplemented features.

---

### Fig. 2 — Verification and Trust-Vector Decision Workflow (original flowchart)

**Tool:** Draw.io, PlantUML activity diagram, or TikZ. **Export:** PDF/SVG vector + PNG.

**Flow to draw (match the actual implementation):**

1. **Start:** Verifier uploads a certificate (PDF or image).
2. **Upload validation & safe storage.**
3. **Extraction:** PDF text extraction or OCR; QR decoding.
4. **Run seven evidence modules** (draw as a parallel group or seven labelled boxes):
   - Academic-record comparison (field-by-field against trusted record; unavailable if no record)
   - OCR text quality
   - QR comparison
   - Ed25519 signature verification of QR payload
   - SHA-256 hash check against recorded fingerprint
   - Duplicate check against earlier uploads
   - Internal consistency checks
5. **Evidence results:** each returns `(type, available, status, trustValue, explanation, details)`.
6. **Trust Engine:**
   - Base weights (optionally show the weight table separately as a small table, not inside the diagram)
   - Exclude unavailable sources and renormalize remaining weights
   - OCR-quality scaling of `ACADEMIC_RECORD` and `QR_CODE` weights: `0.5 + 0.5 × t_ocr`
   - Weighted score
   - Conflict detection with caps: `HARD_FAIL → 0.20`, `CRITICAL → 0.45` (`0.25` if two or more), `MAJOR → 0.70`; duplicate subtraction `0.08`
   - `confidence = coverage × agreement` (agreement: 1.00 no conflict, 0.70 one conflict, 0.50 two or more)
7. **Decision order** (show as a concise ordered rule box or decision chain; do not try to draw nine separate diamonds if it gets cluttered—use a numbered box):
   1. `HARD_FAIL` conflict → `SUSPICIOUS`
   2. `CRITICAL` conflict → `SUSPICIOUS`
   3. `MAJOR` conflict → `REQUIRES_MANUAL_REVIEW`
   4. Issuer channel `NONE`/unknown → `INCONCLUSIVE` (issuer verification unavailable)
   5. Known issuer but no trusted record for certificate → `INCONCLUSIVE` (no trusted record)
   6. `coverage < 0.40` → `INCONCLUSIVE`
   7. `score < 0.60` → `SUSPICIOUS`
   8. `score ≥ 0.85` AND `confidence ≥ 0.70` AND record `MATCH` → `VERIFIED`
   9. Otherwise → `REQUIRES_MANUAL_REVIEW`
8. **Persist & explain:** store evidence results, conflicts, trust vector, trust score/confidence/coverage, decision; show result in UI and allow PDF report/history.
9. **End.**

Keep the diagram legible: use one column for extraction/evidence and one for trust engine/decision, or a left-to-right swimlane. Put exact weights/caps in a table or in the text, not as tiny box text.

**Suggested caption:** *Fig. 2. Verification and trust-vector decision workflow. Each evidence module returns a normalized trust value and availability flag; the trust engine adapts weights for unavailable sources and OCR quality, applies conflict caps, and selects a decision using the documented rule order.*

**Claim it supports:** the framework is explainable and rule-governed; missing evidence lowers confidence rather than implying fraud; final decisions follow a fixed, inspectable order (including the requirement that QR + signature alone cannot produce `VERIFIED`).

---

### Figs. 3–6 — Measured-Result Figures (already generated from real evaluation CSVs)

These exist in [`figures/`](figures/) as SVG, PNG (4800 × 2700 px, 3× scale), and vector PDF:

| Figure file | Use in paper | Data source | Caption idea |
|---|---|---|---|
| `fig1_metrics_comparison` | Comparative performance bar chart | `per-case-results.csv` + `performance-comparison.csv` | *Fig. 3. Fraud-detection performance of AMTVM and reference methods on the 20 scored synthetic cases (11 genuine, 9 fraudulent).* |
| `fig2_confusion_matrix` | Three-class confusion matrix heatmap | `confusion-matrix.csv` from `per-case-results.csv` | *Fig. 4. Three-class confusion matrix for AMTVM on the 22 scored synthetic cases. ACCEPT = VERIFIED; REJECT = SUSPICIOUS or REQUIRES_MANUAL_REVIEW; UNVERIFIABLE = INCONCLUSIVE.* |
| `fig3_evidence_outcomes` | Evidence-module status distribution | `evidence-cases.csv` (161 rows) | *Fig. 5. Evidence-module outcomes across the 23 synthetic documents. Each row sums to 23 cases; status counts are computed from the measured per-evidence results.* |
| `fig4_case_trust_scores` | Per-case score/decision plot (optional appendix/supplementary) | `per-case-results.csv` | *Fig. 6. Per-case trust score and final decision. Score alone does not determine the decision; availability and conflicts also matter.* |

**Why these are safe and authentic:** they are generated by [`scripts/build_research_artifacts.mjs`](scripts/build_research_artifacts.mjs) directly from measured CSV files and exported by [`scripts/export_figures.mjs`](scripts/export_figures.mjs). Every number in them is traceable to `docs/research/data/`. Do not replace them with AI-generated charts, 3D renders, or hand-drawn approximations whose values cannot be traced back to the CSV.

**If you want to regenerate:**

```powershell
node docs\research\scripts\build_research_artifacts.mjs
node docs\research\scripts\export_figures.mjs
```

The build script recomputes all metrics from `per-case-results.csv` and `evidence-cases.csv`, checks that the AMTVM totals match the clean run (TP=9, FP=0, TN=11, FN=0), and writes the CSV tables and SVG/PNG/PDF figures.

---

### Optional — ER / Data Model Diagram

Include only if the paper has a section on the database, administration, or shared library. Use entities and fields that actually exist in the project schema/entities (for example: `users`, `institutions`, `academic_records`, `certificates`, `verification_requests`, `evidence_results`, `trust_vectors`, `verification_reports`; include review-note fields and ownership/role relationships only after checking the schema). Use crow's-foot notation, show primary/foreign keys only (not every column), and label mock entities honestly. Export from Draw.io/dbdiagram.io or generate from the schema; do not use a generic AI-generated ER image with invented fields.

### Optional — Sequence or Deployment Diagram

A sequence diagram (Verifier → SPA/API → extraction → evidence → trust engine → DB → response/report) can replace Fig. 2 if you prefer an interaction view; do not include both if space is tight. A deployment diagram (old laptop + Caddy + Tailscale Funnel + backend + MySQL) is useful for a thesis/viva appendix but is usually not central to an IEEE research paper; if included, apply the same original-vector rules and do not imply production-grade infrastructure.

---

## 3. How to make diagrams look genuinely authored (not "AI-looking")

You do not need to trick detectors—AI-image detectors are unreliable and should not be your quality bar. The goal is **real, reproducible, original authorship**. These practices also make diagrams clearer for reviewers:

### Provenance practices (most important)

1. **Draw the conceptual diagrams yourself from your codebase.** Use Draw.io, PlantUML, or TikZ with the actual module names, classes, endpoints, and table names from the repository. Keep the editable source (`.drawio`, `.puml`, `.tex`) in the repo alongside the exported PDF/PNG.
2. **Generate data figures from CSV with scripts.** Use the provided Node scripts (or a Python/Matplotlib equivalent) that read the measured data and write both vector and raster exports. Never manually type chart values into a design tool.
3. **Use real application screenshots only if needed.** If you include a UI screenshot to show the explainable result screen, capture it from your actual prototype, crop it cleanly, and label it "Screenshot of the AMTVM prototype." Do not use AI-generated mock UIs, fake browser windows, or synthetic dashboard images. Hide any real personal emails/credentials before including a screenshot.
4. **Keep labels exact and spell-checked.** Use exact enum/status names from the code (`VERIFIED`, `SUSPICIOUS`, `REQUIRES_MANUAL_REVIEW`, `INCONCLUSIVE`, `ACADEMIC_RECORD`, `OCR_TEXT`, `QR_CODE`, `SIGNATURE`, `HASH`, `DUPLICATE`, `CONSISTENCY`). Inconsistent spelling or garbled labels are a classic giveaway of generated images and a real readability problem.
5. **Make every number traceable.** Tie every count, score, and metric to a CSV or table in `docs/research/data/`. Do not round inconsistently between text, table, figure, and caption. For example, 9/9 and 11/11 with n = 20; three-class 22/22; 5 `SUSPICIOUS` + 4 `REQUIRES_MANUAL_REVIEW`.
6. **Disclose tools if the venue requires.** If your target journal/conference asks about AI assistance, state factually what was used (for example, "figures created by the authors using Draw.io/TikZ; result figures generated programmatically from evaluation CSVs"). Never use generative-AI images and claim you created them manually.

### Visual style rules that read as careful academic work

- **Flat vector shapes**, no drop shadows, no glows, no 3D effects, no gradients, no glassmorphism, no decorative icons. Simple rectangles, rounded rectangles (subtle radius), diamonds only for genuine decisions, and thin orthogonal arrows.
- **One consistent sans-serif or serif font** across all figures (Arial/Helvetica or Times New Roman; the generated figures use Arial/Helvetica). Use the same font size hierarchy and bold only for headings. Minimum ~8 pt at final printed size.
- **Restrained colorblind-safe palette** on white background; the generated charts use the Okabe–Ito palette (`#0072B2`, `#009E73`, `#E69F00`, `#D55E00`, `#CC79A7`, `#56B4E9`, greys). Ensure the figure is still readable in greyscale (use marker shapes and labels, not colour alone).
- **Consistent line weights and arrowheads.** Align boxes to a grid, leave generous whitespace, and do not route arrows through text. Avoid crossing connectors; use one-direction top-to-bottom flow.
- **Caption below figures** (IEEE style), numbered in order of first citation in the text ("as shown in Fig. 1"). Refer to every figure in the text; every figure must add information not already obvious from the text.
- **Size for the column.** IEEE single-column width ≈ 3.5 in; double-column ≈ 7.16 in. The generated charts are 16:9 (`1600 × 900`), best placed as double-column figures or resized to fit; if placing in one column, re-render with a taller aspect ratio rather than shrinking text below readability. Embed vector PDF/SVG or use ≥300 dpi PNG. The provided PNGs are 4800 × 2700 px; PDFs are vector.
- **No decorative borders, watermarks, page numbers, fake logos, or unrelated clip-art.** No gibberish small text, no "Lorem ipsum", no floating UI cards, no stock-photo collages.

### Common "AI-generated" red flags to avoid

- Garbled or inconsistent text, made-up abbreviations, numbers that do not match your tables, or typos in graph labels.
- Wrong or invented module names, imaginary "blockchain layer", nonexistent APIs, or arrows that imply capabilities you did not implement.
- Photorealistic/holographic shields, glowing padlocks, robot hands, 3D server rooms, or dramatic lighting.
- Overly decorative dashboards with fake metrics, unknown icons, mixed icon styles, and inconsistent borders.
- Resolution mismatch (blurry images upscaled inside a crisp paper), uneven margins, or diagrams clearly pasted from an unrelated generator.
- Claims in captions that overstate the data (for example, captioning synthetic results as "real-world validation" or "accuracy on university certificates").

---

## 4. Suggested figure/table placement in the paper

| Section | Include | Notes |
|---|---|---|
| Introduction | None required; maybe Fig. 1 referenced early | Keep introduction textual; cite Fig. 1/Fig. 2 in contributions. |
| Related Work / Background | None | Do not include generic stock illustrations. |
| Proposed Framework / Methodology | **Fig. 1 architecture**, **Fig. 2 workflow**; **Table** of base weights/caps/decision rules; optionally ER diagram if data model is described | This is where original authored diagrams carry the explanation. Put exact thresholds and weight table in text/table; keep diagram readable. |
| Experimental Setup | **Table I** dataset composition; short run/reproducibility description | Clearly label synthetic/mock data and clean fixture. |
| Results | **Table II** comparison + **Fig. 3** performance chart; **Table III** confusion matrix + **Fig. 4** heatmap (choose one as primary if space-constrained); **Table IV** exact four-decision distribution; **Table V** evidence summary + **Fig. 5** evidence outcomes | State Wilson intervals in text or a small table; cite exact CSVs in supplementary/data availability. |
| Discussion / Threats to Validity | Limitations in text; **Fig. 6** per-case scores and optional ER in Appendix/Supplementary | Emphasize manual-review rate, heuristic weighting, synthetic data, tuned thresholds, no real integration. |
| Appendix / Supplementary / Viva | Fig. 6 per-case trust scores, ER diagram, deployment/sequence diagram, reproduction scripts and CSV tables | Useful for final-year review/viva questions; not all need main-paper space. |

---

## 5. Practical production checklist

- [ ] Author Fig. 1 and Fig. 2 in Draw.io/PlantUML/TikZ from the actual code modules (not from a generic template).
- [ ] Save editable sources in repo (for example `docs/research/figures/src/architecture.drawio`, `workflow.puml`); keep exported SVG/PDF/PNG beside them.
- [ ] Use exact project labels and mock-data wording where relevant.
- [ ] Keep figure captions factual and consistent with the evaluation report; do not say "real-world accuracy."
- [ ] Regenerate results figures from CSVs with the provided scripts; do not hand-edit data values.
- [ ] Switch figure references in the text to match final numbering; verify every figure is cited in order.
- [ ] Check greyscale readability, minimum font size, and column width; embed vector PDF or high-resolution PNG.
- [ ] If using any UI screenshot, take it from the actual prototype, hide secrets/personal data, and caption it as a prototype screenshot.
- [ ] Confirm no AI-generated bitmap artwork is included; follow your target venue's disclosure policy.

---

## 6. Note on the current generated figures

The four measured-result figures in [`figures/`](figures/) were generated deterministically from the clean evaluation run:

- `fig1_metrics_comparison` — grouped bars of accuracy, precision, recall, F1 for the four methods (n = 20 binary scored cases).
- `fig2_confusion_matrix` — three-class confusion matrix (n = 22 scored cases; diagonal 11/9/2; three-class accuracy 22/22 = 100.0%, 95% Wilson CI 85.1–100.0%).
- `fig3_evidence_outcomes` — stacked status counts for all seven evidence sources across 23 documents.
- `fig4_case_trust_scores` — per-case trust score and decision for all 23 cases with score thresholds annotated.

Each has SVG, PDF (vector), and 3× PNG (4800 × 2700 px) versions. They are original, CSVs-driven figures, not AI-generated images. The only figures you still need to author for the paper are the conceptual architecture and workflow diagrams (and optional ER/sequence diagrams if your venue/thesis needs them).
