import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { getSharedCertificates, runVerification } from "../api/client";
import AppHeader from "../components/AppHeader";
import { decisionLabel } from "../lib/decisions";

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function formatBytes(bytes) {
  if (!bytes && bytes !== 0) return "—";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export default function SharedCertificatesPage() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const [last, setLast] = useState(null);
  const navigate = useNavigate();

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setRows(await getSharedCertificates());
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function verify(row) {
    setBusyId(row.id);
    setError(null);
    setLast(null);
    try {
      const result = await runVerification(row.id);
      setLast(result);
      navigate(`/verifications/${result.requestId}`);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Shared certificate library</h2>
          <p>
            Documents added by an administrator. Verify a document here without uploading it
            again. The check uses the same seven evidence sources and the same trust model as
            your own uploads.
          </p>
        </section>

        {error && <p className="form-error" role="alert">{error}</p>}

        {last && (
          <p className="info-text">
            Verification #{last.requestId} completed: {decisionLabel(last.decision)}.
          </p>
        )}

        <section className="card">
          <div className="card-head">
            <div>
              <h3>Available documents</h3>
              <p className="muted small">
                {rows.length} document{rows.length === 1 ? "" : "s"} in the library.
              </p>
            </div>
            <button className="btn-ghost" type="button" onClick={load} disabled={loading}>
              {loading ? "Refreshing…" : "Refresh"}
            </button>
          </div>

          {loading && <p className="muted">Loading shared documents…</p>}

          {!loading && rows.length === 0 && (
            <p className="muted small">
              No shared documents yet. An administrator can add certificates from
              Administration → Certificate library.
            </p>
          )}

          {!loading && rows.length > 0 && (
            <div className="table-scroll">
              <table className="history-table">
                <thead>
                  <tr>
                    <th>File</th>
                    <th>Added</th>
                    <th>Added by</th>
                    <th>My check</th>
                    <th>Checks</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {rows.map((row) => (
                    <tr key={row.id}>
                      <td data-label="File">
                        <span className="mono">{row.originalFilename}</span>
                        <div className="muted small">
                          {formatBytes(row.fileSize)} · {row.contentType}
                        </div>
                      </td>
                      <td data-label="Added" className="muted small">
                        {formatDate(row.uploadedAt)}
                      </td>
                      <td data-label="Added by">
                        {row.uploadedByFullName ?? row.uploadedByUsername ?? "—"}
                      </td>
                      <td data-label="My check">
                        {row.verifiedByMe ? (
                          <span
                            className={`badge badge-${String(row.lastDecision).toLowerCase()}`}
                          >
                            {decisionLabel(row.lastDecision)}
                          </span>
                        ) : (
                          <span className="muted small">Not checked yet</span>
                        )}
                      </td>
                      <td data-label="Checks" className="trust-cell">
                        {row.verificationCount}
                      </td>
                      <td data-label="">
                        <div className="row-actions">
                          {row.verifiedByMe && row.lastVerificationId ? (
                            <Link
                              className="btn-small"
                              to={`/verifications/${row.lastVerificationId}`}
                            >
                              Open result
                            </Link>
                          ) : null}
                          <button
                            className="btn-small"
                            type="button"
                            disabled={busyId === row.id}
                            onClick={() => verify(row)}
                          >
                            {busyId === row.id
                              ? "Checking…"
                              : row.verifiedByMe
                                ? "Check again"
                                : "Verify"}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
