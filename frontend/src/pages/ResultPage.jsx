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

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const { data } = await api.get(`/api/verifications/${id}`);
        if (active) setVerification(data);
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
                      <td className="mono">{item.type.replaceAll("_", " ")}</td>
                      <td>
                        <span className={`badge badge-${item.status.toLowerCase()}`}>
                          {item.status.replaceAll("_", " ")}
                        </span>
                      </td>
                      <td className="trust-cell">{item.trustValue.toFixed(2)}</td>
                      <td className="trust-cell">
                        {item.weight > 0 ? `${Math.round(item.weight * 100)}%` : "—"}
                      </td>
                      <td className="muted">{item.explanation}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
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

      <footer className="footer">
        <span>AMTVM · Phase 6 · Result and report</span>
        <span className="muted">Prototype uses clearly labelled mock data.</span>
      </footer>
    </div>
  );
}
