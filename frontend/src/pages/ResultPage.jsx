import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import api from "../api/client";
import AppHeader from "../components/AppHeader";
import { decisionClass, decisionLabel } from "../lib/decisions";

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function number(value) {
  return typeof value === "number" ? value.toFixed(2) : "—";
}

const FIELD_LABELS = {
  studentName: "Student name",
  cgpa: "CGPA",
  course: "Course",
  department: "Department",
  passingYear: "Passing year",
};

function fieldResult(similarity) {
  if (typeof similarity !== "number") return ["unknown", "Unknown"];
  if (similarity >= 0.95) return ["match", "Match"];
  if (similarity >= 0.5) return ["partial_match", "Partial"];
  return ["mismatch", "Differs"];
}

function comparedFields(evidence) {
  const record = evidence?.find((item) => item.type === "ACADEMIC_RECORD");
  if (!record?.details) return [];
  return Object.entries(record.details)
    .filter(([, value]) => value && typeof value === "object" && "similarity" in value)
    .map(([key, value]) => ({ key, label: FIELD_LABELS[key] ?? key, ...value }));
}

function Meter({ label, value }) {
  const percent = Math.round((value ?? 0) * 100);
  return (
    <div className="meter-block">
      <div className="meter-head">
        <span>{label}</span>
        <strong>{percent}%</strong>
      </div>
      <div className="meter">
        <div className="meter-fill" style={{ width: `${percent}%` }} />
      </div>
    </div>
  );
}

export default function ResultPage() {
  const { id } = useParams();
  const [verification, setVerification] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);

  const [report, setReport] = useState(null);
  const [reportBusy, setReportBusy] = useState(false);
  const [reportError, setReportError] = useState(null);

  const [note, setNote] = useState("");
  const [reviewBusy, setReviewBusy] = useState(false);
  const [reviewError, setReviewError] = useState(null);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const { data } = await api.get(`/api/verifications/${id}`);
        if (active) {
          setVerification(data);
          setNote(data.reviewNote ?? "");
        }
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [id]);

  async function saveReview(event) {
    event.preventDefault();
    setReviewBusy(true);
    setReviewError(null);
    try {
      const { data } = await api.post(`/api/verifications/${id}/review`, {
        note: note.trim(),
      });
      setVerification(data);
      setNote(data.reviewNote ?? "");
    } catch (err) {
      setReviewError(err.message);
    } finally {
      setReviewBusy(false);
    }
  }

  async function downloadReport() {
    setReportBusy(true);
    setReportError(null);
    try {
      const { data: meta } = await api.post(`/api/verifications/${id}/report`);
      setReport(meta);
      const response = await api.get(`/api/verifications/${id}/report`, {
        responseType: "blob",
      });
      const url = URL.createObjectURL(response.data);
      const link = document.createElement("a");
      link.href = url;
      link.download = meta.filename;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setReportError(err.message);
    } finally {
      setReportBusy(false);
    }
  }

  const fields = verification ? comparedFields(verification.evidence) : [];

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <div className="crumb">
          <Link to="/history">← Back to history</Link>
        </div>

        {loading && <p className="muted">Loading verification…</p>}

        {error && (
          <section className="card">
            <h3>This verification could not be loaded</h3>
            <p className="bad-text">{error}</p>
            <Link className="btn" to="/upload">
              Upload a certificate
            </Link>
          </section>
        )}

        {verification && (
          <>
            <section className="hero">
              <h2>{verification.originalFilename}</h2>
              <p>
                Request #{verification.requestId} · {formatDate(verification.createdAt)} ·
                model {verification.modelVersion}
              </p>
            </section>

            <section className={`decision ${decisionClass(verification.decision)}`}>
              <div className="decision-head">
                <span className="decision-label">{decisionLabel(verification.decision)}</span>
                <span className="decision-numbers">
                  score {number(verification.trustScore)}
                  {" · "}confidence {number(verification.confidence)}
                </span>
              </div>
              <p className="decision-reason">{verification.reason}</p>
              {verification.conflicts?.length > 0 && (
                <ul className="conflict-list">
                  {verification.conflicts.map((conflict) => (
                    <li key={conflict.field}>
                      <strong>{conflict.severity.replaceAll("_", " ")}</strong>
                      {" — "}
                      {conflict.message}
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="grid">
              <article className="card">
                <h3>How sure is the system?</h3>
                <Meter label="Trust score" value={verification.trustScore} />
                <Meter label="Confidence" value={verification.confidence} />
                <Meter label="Evidence usable" value={verification.coverage} />
                <p className="muted small">
                  Score says how genuine the evidence looks. Confidence says how much could
                  actually be checked. They are deliberately separate.
                </p>
              </article>

              <article className="card">
                <h3>Certificate</h3>
                <dl className="kv">
                  <dt>File</dt>
                  <dd>{verification.originalFilename}</dd>
                  <dt>Register number</dt>
                  <dd className="mono">{verification.registerNumber ?? "unknown"}</dd>
                  <dt>Institution</dt>
                  <dd>
                    {verification.institutionCode ?? "unknown"}
                    {verification.institutionName ? ` — ${verification.institutionName}` : ""}
                  </dd>
                  <dt>Channel</dt>
                  <dd>{verification.verificationChannel ?? "unknown"}</dd>
                </dl>
              </article>
            </section>

            <section className="card">
              <h3>Evidence</h3>
              <table className="evidence-table">
                <thead>
                  <tr>
                    <th>Check</th>
                    <th>Result</th>
                    <th>Trust</th>
                    <th>Vote</th>
                    <th>Why</th>
                  </tr>
                </thead>
                <tbody>
                  {verification.evidence.map((item) => (
                    <tr key={item.type}>
                      <td data-label="Check" className="mono">
                        {item.type.replaceAll("_", " ")}
                      </td>
                      <td data-label="Result">
                        <span className={`badge badge-${item.status.toLowerCase()}`}>
                          {item.status.replaceAll("_", " ")}
                        </span>
                      </td>
                      <td data-label="Trust" className="trust-cell">
                        {item.trustValue.toFixed(2)}
                      </td>
                      <td data-label="Vote" className="trust-cell">
                        {item.weight > 0 ? `${Math.round(item.weight * 100)}%` : "—"}
                      </td>
                      <td data-label="Why" className="muted">
                        {item.explanation}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>

            {fields.length > 0 && (
              <section className="card">
                <h3>Field-by-field comparison</h3>
                <p className="muted small">
                  What the document says versus the institution&apos;s trusted record.
                  A difference here is a fact, not an average.
                </p>
                <table className="evidence-table">
                  <thead>
                    <tr>
                      <th>Field</th>
                      <th>Document</th>
                      <th>Trusted record</th>
                      <th>Result</th>
                    </tr>
                  </thead>
                  <tbody>
                    {fields.map((field) => {
                      const [cls, text] = fieldResult(field.similarity);
                      return (
                        <tr key={field.key}>
                          <td data-label="Field">{field.label}</td>
                          <td data-label="Document" className="mono">
                            {field.document || "not found"}
                          </td>
                          <td data-label="Trusted record" className="mono">
                            {field.record || "not found"}
                          </td>
                          <td data-label="Result">
                            <span className={`badge badge-${cls}`}>{text}</span>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </section>
            )}

            <section className="card">
              <h3>Manual review</h3>
              {verification.reviewedAt ? (
                <p className="muted small">
                  Last reviewed by <strong>{verification.reviewedBy}</strong> on{" "}
                  {formatDate(verification.reviewedAt)}.
                </p>
              ) : (
                <p className="muted small">
                  No manual review yet. Use this when the evidence needs a person&apos;s
                  judgement.
                </p>
              )}
              <form className="review-form" onSubmit={saveReview}>
                <label className="form-field">
                  <span>Review note</span>
                  <textarea
                    value={note}
                    maxLength={500}
                    rows={4}
                    onChange={(event) => setNote(event.target.value)}
                    placeholder="e.g. Called the college registry; record confirmed by phone."
                  />
                </label>
                <div className="review-actions">
                  <span className="muted small">{note.length}/500</span>
                  <button className="btn" type="submit" disabled={reviewBusy || !note.trim()}>
                    {reviewBusy
                      ? "Saving…"
                      : verification.reviewedAt
                        ? "Update note"
                        : "Save note"}
                  </button>
                </div>
              </form>
              {reviewError && <p className="bad-text small">{reviewError}</p>}
            </section>

            <section className="card">
              <div className="card-head">
                <div>
                  <h3>Report</h3>
                  <p className="muted small">
                    A one-page PDF with the decision, the evidence and the reasoning.
                  </p>
                </div>
                <button className="btn" type="button" onClick={downloadReport} disabled={reportBusy}>
                  {reportBusy ? "Preparing…" : "Download PDF report"}
                </button>
              </div>
              {report && (
                <p className="muted small">
                  Report {report.reference} · generated {formatDate(report.generatedAt)}
                </p>
              )}
              {reportError && <p className="bad-text small">{reportError}</p>}
            </section>
          </>
        )}
      </main>
    </div>
  );
}
