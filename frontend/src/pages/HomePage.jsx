import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api, { getAdminUsers, getHealth } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import AppHeader from "../components/AppHeader";
import { decisionLabel } from "../lib/decisions";

const SUMMARY_CARDS = [
  { key: "total", label: "Total runs" },
  { key: "verified", label: "Verified" },
  { key: "suspicious", label: "Suspicious" },
  { key: "inconclusive", label: "Inconclusive" },
  { key: "manualReview", label: "Manual review" },
  { key: "reviewed", label: "Reviewed" },
];

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

export default function HomePage() {
  const { user, isAdmin } = useAuth();

  const [health, setHealth] = useState(null);
  const [summary, setSummary] = useState(null);
  const [recent, setRecent] = useState([]);
  const [pendingAccounts, setPendingAccounts] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [healthData, summaryResponse, historyResponse] = await Promise.all([
        getHealth(),
        api.get("/api/verifications/summary"),
        api.get("/api/verifications"),
      ]);
      setHealth(healthData);
      setSummary(summaryResponse.data);
      setRecent(historyResponse.data.slice(0, 5));

      if (isAdmin) {
        const pending = await getAdminUsers("PENDING");
        setPendingAccounts(pending.length);
      }
    } catch (err) {
      setHealth(null);
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [isAdmin]);

  useEffect(() => {
    load();
  }, [load]);

  const backendUp = health?.status === "UP";
  const dbUp = health?.database?.status === "UP";

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Welcome back, {user?.fullName?.split(" ")[0] ?? "there"}</h2>
          {isAdmin ? (
            <p>
              Review account requests, maintain the trusted record registry and add
              certificates to the shared library. Verifiers run the evidence checks, so the
              administration area never changes a decision itself.
            </p>
          ) : (
            <p>
              Upload a certificate to run the seven evidence checks, or open the shared library
              to verify a document added by an administrator. Every decision keeps its reason
              and the evidence behind it.
            </p>
          )}
        </section>

        {isAdmin && pendingAccounts > 0 && (
          <p className="info-text">
            {pendingAccounts} account{pendingAccounts === 1 ? "" : "s"} waiting for approval.{" "}
            <Link to="/admin/users">Review accounts</Link>
          </p>
        )}

        {error && (
          <section className="card">
            <h3>Could not load the dashboard</h3>
            <p className="bad-text small">{error}</p>
            <button className="btn" type="button" onClick={load} disabled={loading}>
              {loading ? "Retrying…" : "Try again"}
            </button>
          </section>
        )}

        {!error && (
          <>
            <section className="summary-grid">
              {SUMMARY_CARDS.map((card) => (
                <article className="summary-card" key={card.key}>
                  <span className="summary-value">{summary?.[card.key] ?? 0}</span>
                  <span className="summary-label">{card.label}</span>
                </article>
              ))}
            </section>

            <section className="grid">
              <article className="card">
                <h3>Quick actions</h3>
                <p className="muted small">
                  {isAdmin
                    ? "Maintain the trusted data and the shared certificate library."
                    : "Start a new verification or review earlier runs."}
                </p>
                <div className="quick-actions">
                  {isAdmin ? (
                    <>
                      <Link className="btn" to="/admin/records">
                        Trusted records
                      </Link>
                      <Link className="btn-ghost" to="/admin/library">
                        Certificate library
                      </Link>
                      <Link className="btn-ghost" to="/admin/users">
                        Account approvals
                      </Link>
                    </>
                  ) : (
                    <>
                      <Link className="btn" to="/upload">
                        Upload certificate
                      </Link>
                      <Link className="btn-ghost" to="/library">
                        Shared library
                      </Link>
                      <Link className="btn-ghost" to="/history">
                        Open history
                      </Link>
                    </>
                  )}
                </div>
              </article>

              <article className="card">
                <h3>System status</h3>
                {loading && <p className="muted">Checking services…</p>}
                {!loading && (
                  <dl className="kv">
                    <dt>Backend</dt>
                    <dd className={backendUp ? "ok-text" : "bad-text"}>
                      {backendUp ? "Connected" : "Unreachable"}
                    </dd>
                    <dt>Database</dt>
                    <dd className={dbUp ? "ok-text" : "bad-text"}>
                      {dbUp ? "Connected" : "Unreachable"}
                    </dd>
                    <dt>Your role</dt>
                    <dd>{isAdmin ? "Administrator" : "Verifier"}</dd>
                  </dl>
                )}
              </article>

              <article className="card card-wide">
                <div className="card-head">
                  <div>
                    <h3>Recent verifications</h3>
                    <p className="muted small">
                      {isAdmin
                        ? "The five most recent runs from all verifiers."
                        : "Your five most recent runs."}
                    </p>
                  </div>
                  <Link to="/history">View all</Link>
                </div>

                {!loading && recent.length === 0 && (
                  <p className="muted small">
                    {isAdmin
                      ? "No verifications have been run yet."
                      : "No verifications yet. Upload a certificate to begin."}
                  </p>
                )}

                {recent.length > 0 && (
                  <div className="table-scroll">
                    <table className="history-table">
                      <thead>
                        <tr>
                          <th>When</th>
                          <th>File</th>
                          <th>Register</th>
                          <th>Decision</th>
                          <th>Score</th>
                          <th />
                        </tr>
                      </thead>
                      <tbody>
                        {recent.map((row) => (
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
                            <td data-label="Decision">
                              <span
                                className={`badge badge-${String(row.decision).toLowerCase()}`}
                              >
                                {decisionLabel(row.decision)}
                              </span>
                            </td>
                            <td data-label="Score" className="trust-cell">
                              {typeof row.trustScore === "number"
                                ? row.trustScore.toFixed(2)
                                : "—"}
                            </td>
                            <td data-label="">
                              <Link to={`/verifications/${row.requestId}`}>Open</Link>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </article>

              <article className="card">
                <h3>Evidence sources</h3>
                <ul className="chips">
                  <li>Academic record</li>
                  <li>OCR text</li>
                  <li>QR code</li>
                  <li>Signature</li>
                  <li>SHA-256</li>
                  <li>Duplicates</li>
                  <li>Consistency</li>
                </ul>
                <p className="muted small">
                  Collected independently, then combined into one explainable decision.
                </p>
              </article>
            </section>
          </>
        )}
      </main>
    </div>
  );
}
