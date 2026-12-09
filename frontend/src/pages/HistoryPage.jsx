import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api from "../api/client";
import AppHeader from "../components/AppHeader";
import { decisionLabel } from "../lib/decisions";

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function number(value) {
  return typeof value === "number" ? value.toFixed(2) : "—";
}

const SUMMARY_CARDS = [
  { key: "total", label: "Total runs" },
  { key: "verified", label: "Verified" },
  { key: "suspicious", label: "Suspicious" },
  { key: "inconclusive", label: "Inconclusive" },
  { key: "manualReview", label: "Manual review" },
  { key: "reviewed", label: "Reviewed" },
];

export default function HistoryPage() {
  const [rows, setRows] = useState(null);
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState(null);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const [history, counts] = await Promise.all([
          api.get("/api/verifications"),
          api.get("/api/verifications/summary"),
        ]);
        if (active) {
          setRows(history.data);
          setSummary(counts.data);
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
  }, []);

  async function downloadCsv() {
    setExporting(true);
    setExportError(null);
    try {
      const response = await api.get("/api/verifications/export.csv", {
        responseType: "blob",
      });
      const url = URL.createObjectURL(response.data);
      const link = document.createElement("a");
      link.href = url;
      link.download = "amtvm-history.csv";
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setExportError(err.message);
    } finally {
      setExporting(false);
    }
  }

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Verification history</h2>
          <p>
            Every certificate you have checked, newest first. Open a row to see the full
            reasoning, add a review note, or download its report.
          </p>
        </section>

        {loading && <p className="muted">Loading history…</p>}

        {error && (
          <section className="card">
            <p className="bad-text">{error}</p>
          </section>
        )}

        {!loading && !error && rows?.length === 0 && (
          <section className="card">
            <h3>No verifications yet</h3>
            <p className="muted">Upload a certificate and run the checks to see it here.</p>
            <Link className="btn" to="/upload">
              Upload a certificate
            </Link>
          </section>
        )}

        {!loading && !error && rows?.length > 0 && (
          <>
            <section className="summary-grid">
              {SUMMARY_CARDS.map((card) => (
                <article className="summary-card" key={card.key}>
                  <span className="summary-value">{summary?.[card.key] ?? 0}</span>
                  <span className="summary-label">{card.label}</span>
                </article>
              ))}
            </section>

            <section className="card">
              <div className="card-head">
                <div>
                  <h3>All runs</h3>
                  <p className="muted small">
                    {summary?.reviewed ?? 0} of {summary?.total ?? 0} runs have a manual
                    review note.
                  </p>
                </div>
                <button className="btn-ghost" type="button" onClick={downloadCsv} disabled={exporting}>
                  {exporting ? "Preparing…" : "Download CSV"}
                </button>
              </div>

              {exportError && <p className="bad-text small">{exportError}</p>}

              <div className="table-scroll">
                <table className="history-table">
                  <thead>
                    <tr>
                      <th>When</th>
                      <th>File</th>
                      <th>Register</th>
                      <th>Institution</th>
                      <th>Decision</th>
                      <th>Score</th>
                      <th>Review</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((row) => (
                      <tr key={row.requestId}>
                        <td data-label="When" className="muted small">
                          {formatDate(row.createdAt)}
                        </td>
                        <td data-label="File" className="mono">
                          {row.originalFilename}
                        </td>
                        <td data-label="Register" className="mono">
                          {row.registerNumber ?? "—"}
                        </td>
                        <td data-label="Institution">{row.institutionCode ?? "—"}</td>
                        <td data-label="Decision">
                          <span className={`badge badge-${String(row.decision).toLowerCase()}`}>
                            {decisionLabel(row.decision)}
                          </span>
                        </td>
                        <td data-label="Score" className="trust-cell">
                          {number(row.trustScore)}
                        </td>
                        <td data-label="Review">
                          {row.reviewed ? (
                            <span className="badge badge-reviewed" title={row.reviewNote ?? ""}>
                              Reviewed
                            </span>
                          ) : (
                            <span className="muted small">—</span>
                          )}
                        </td>
                        <td data-label="">
                          <Link to={`/verifications/${row.requestId}`}>Open</Link>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        )}
      </main>
    </div>
  );
}
