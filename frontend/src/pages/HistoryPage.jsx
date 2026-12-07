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

export default function HistoryPage() {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const { data } = await api.get("/api/verifications");
        if (active) setRows(data);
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

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Verification history</h2>
          <p>
            Every certificate you have checked, newest first. Open a row to see the full
            reasoning or to download its report.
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
          <section className="card">
            <table className="history-table">
              <thead>
                <tr>
                  <th>When</th>
                  <th>File</th>
                  <th>Register</th>
                  <th>Institution</th>
                  <th>Decision</th>
                  <th>Score</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {rows.map((row) => (
                  <tr key={row.requestId}>
                    <td className="muted small">{formatDate(row.createdAt)}</td>
                    <td className="mono">{row.originalFilename}</td>
                    <td className="mono">{row.registerNumber ?? "—"}</td>
                    <td>{row.institutionCode ?? "—"}</td>
                    <td>
                      <span className={`badge badge-${String(row.decision).toLowerCase()}`}>
                        {decisionLabel(row.decision)}
                      </span>
                    </td>
                    <td className="trust-cell">{number(row.trustScore)}</td>
                    <td>
                      <Link to={`/verifications/${row.requestId}`}>Open</Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}
      </main>

      <footer className="footer">
        <span>AMTVM · Phase 6 · Result and report</span>
        <span className="muted">Prototype uses clearly labelled mock data.</span>
      </footer>
    </div>
  );
}
