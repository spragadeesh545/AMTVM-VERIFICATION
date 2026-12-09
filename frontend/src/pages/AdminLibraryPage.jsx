import { useCallback, useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import {
  deleteLibraryCertificate,
  getAdminLibrary,
  removeLibraryCertificate,
  restoreLibraryCertificate,
  uploadLibraryCertificate,
} from "../api/client";
import AdminTabs from "../components/AdminTabs";
import AppHeader from "../components/AppHeader";
import { decisionLabel } from "../lib/decisions";

function formatBytes(bytes) {
  if (!bytes && bytes !== 0) return "—";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

export default function AdminLibraryPage() {
  const [rows, setRows] = useState([]);
  const [file, setFile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState(null);
  const [lastUpload, setLastUpload] = useState(null);
  const [dragging, setDragging] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [showRemoved, setShowRemoved] = useState(false);
  const inputRef = useRef(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setRows(await getAdminLibrary());
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function pick(selected) {
    setError(null);
    setLastUpload(null);
    setFile(selected ?? null);
  }

  function handleDrop(event) {
    event.preventDefault();
    setDragging(false);
    const dropped = event.dataTransfer.files?.[0];
    if (dropped) pick(dropped);
  }

  async function handleUpload(event) {
    event.preventDefault();
    if (!file) return;
    setUploading(true);
    setError(null);
    try {
      const result = await uploadLibraryCertificate(file);
      setLastUpload(result);
      setFile(null);
      if (inputRef.current) inputRef.current.value = "";
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setUploading(false);
    }
  }

  async function handleRemove(row) {
    const confirmed = window.confirm(
      `Remove shared access for ${row.originalFilename}? Verifiers will no longer see it. ` +
        "Existing verification results are kept, and you can restore access later.",
    );
    if (!confirmed) return;
    setBusyId(row.id);
    setActionError(null);
    try {
      await removeLibraryCertificate(row.id);
      setRows((current) =>
        current.map((item) => (item.id === row.id ? { ...item, shared: false } : item)),
      );
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  async function handleRestore(row) {
    setBusyId(row.id);
    setActionError(null);
    try {
      await restoreLibraryCertificate(row.id);
      setRows((current) =>
        current.map((item) => (item.id === row.id ? { ...item, shared: true } : item)),
      );
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(row) {
    const confirmed = window.confirm(
      `Permanently delete ${row.originalFilename} and its stored file? This cannot be undone.`,
    );
    if (!confirmed) return;
    setBusyId(row.id);
    setActionError(null);
    try {
      await deleteLibraryCertificate(row.id);
      setRows((current) => current.filter((item) => item.id !== row.id));
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  const fields = lastUpload?.extraction?.fields;
  const sharedCount = rows.filter((row) => row.shared).length;
  const removedCount = rows.length - sharedCount;
  const visibleRows = showRemoved ? rows : rows.filter((row) => row.shared);

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <AdminTabs />

        <section className="hero">
          <h2>Certificate library</h2>
          <p>
            Add a certificate once, and every verifier can open it and run the standard
            seven evidence checks. The document is stored by the backend; only its metadata
            and storage path are written to the database.
          </p>
        </section>

        <form className="card" onSubmit={handleUpload}>
          <div
            className={`dropzone ${dragging ? "dropzone-active" : ""}`}
            onClick={() => inputRef.current?.click()}
            onDragOver={(event) => {
              event.preventDefault();
              setDragging(true);
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={handleDrop}
            role="button"
            tabIndex={0}
            onKeyDown={(event) => {
              if (event.key === "Enter" || event.key === " ") inputRef.current?.click();
            }}
          >
            <input
              ref={inputRef}
              type="file"
              accept=".pdf,.png,.jpg,.jpeg"
              onChange={(event) => pick(event.target.files?.[0])}
              hidden
            />
            {file ? (
              <>
                <strong>{file.name}</strong>
                <span className="muted small">{formatBytes(file.size)} · click to change</span>
              </>
            ) : (
              <>
                <strong>Add a certificate to the library</strong>
                <span className="muted small">PDF, PNG or JPG up to 10 MB</span>
              </>
            )}
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}

          <div className="actions">
            <button className="btn" type="submit" disabled={!file || uploading}>
              {uploading ? "Adding…" : "Add to library"}
            </button>
          </div>
        </form>

        {lastUpload && (
          <section className="card">
            <h3>Added: {lastUpload.originalFilename}</h3>
            <div className="form-grid">
              <dl className="kv">
                <dt>Student name</dt>
                <dd>{fields?.studentName ?? "not found"}</dd>
                <dt>Register number</dt>
                <dd className="mono">{fields?.registerNumber ?? "not found"}</dd>
                <dt>Course</dt>
                <dd>{fields?.course ?? "not found"}</dd>
                <dt>CGPA</dt>
                <dd>{fields?.cgpa ?? "not found"}</dd>
              </dl>
              <dl className="kv">
                <dt>Type</dt>
                <dd>{lastUpload.contentType}</dd>
                <dt>Size</dt>
                <dd>{formatBytes(lastUpload.fileSize)}</dd>
                <dt>Duplicate</dt>
                <dd>{lastUpload.duplicate ? "Yes — seen before" : "No"}</dd>
                <dt>SHA-256</dt>
                <dd className="mono small hash">{lastUpload.sha256Hash}</dd>
              </dl>
            </div>
            <p className="muted small">
              Verifiers can now open this certificate from their shared library view.
            </p>
          </section>
        )}

        <section className="card">
          <div className="card-head">
            <div>
              <h3>Library documents</h3>
              <p className="muted small">
                {sharedCount} document{sharedCount === 1 ? "" : "s"} available to verifiers
                {removedCount > 0 ? ` · ${removedCount} removed from sharing` : ""}.
              </p>
            </div>
            <div className="row-actions">
              <label className="toggle">
                <input
                  type="checkbox"
                  checked={showRemoved}
                  onChange={(event) => setShowRemoved(event.target.checked)}
                />
                Show removed{removedCount > 0 ? ` (${removedCount})` : ""}
              </label>
              <button className="btn-ghost" type="button" onClick={load} disabled={loading}>
                {loading ? "Refreshing…" : "Refresh"}
              </button>
            </div>
          </div>

          <p className="muted small">
            <strong>Remove access</strong> stops sharing but keeps the file and past results.{" "}
            <strong>Restore access</strong> shares it again. <strong>Delete</strong> permanently
            removes a document that has not been verified.
          </p>

          {actionError && (
            <p className="form-error" role="alert">
              {actionError}
            </p>
          )}

          {loading && <p className="muted">Loading library…</p>}

          {!loading && rows.length === 0 && (
            <p className="muted small">
              The library is empty. Add a certificate above so verifiers can verify it.
            </p>
          )}

          {!loading && rows.length > 0 && visibleRows.length === 0 && (
            <p className="muted small">
              No documents are currently shared. Tick <strong>Show removed</strong> to restore one.
            </p>
          )}

          {!loading && visibleRows.length > 0 && (
            <div className="table-scroll">
              <table className="history-table">
                <thead>
                  <tr>
                    <th>File</th>
                    <th>Status</th>
                    <th>Added by</th>
                    <th>Added</th>
                    <th>Checks</th>
                    <th>Latest decision</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {visibleRows.map((row) => (
                    <tr key={row.id}>
                      <td data-label="File">
                        <span className="mono">{row.originalFilename}</span>
                        <div className="muted small">
                          {formatBytes(row.fileSize)} · {row.contentType}
                        </div>
                      </td>
                      <td data-label="Status">
                        <span
                          className={`badge ${row.shared ? "badge-active" : "badge-pending"}`}
                        >
                          {row.shared ? "Shared" : "Removed"}
                        </span>
                      </td>
                      <td data-label="Added by">
                        {row.uploadedByFullName ?? row.uploadedByUsername ?? "—"}
                      </td>
                      <td data-label="Added" className="muted small">
                        {formatDate(row.uploadedAt)}
                      </td>
                      <td data-label="Checks" className="trust-cell">
                        {row.verificationCount}
                      </td>
                      <td data-label="Latest decision">
                        {row.lastDecision ? (
                          <span
                            className={`badge badge-${String(row.lastDecision).toLowerCase()}`}
                          >
                            {decisionLabel(row.lastDecision)}
                          </span>
                        ) : (
                          <span className="muted small">Not checked yet</span>
                        )}
                      </td>
                      <td data-label="">
                        <div className="row-actions">
                          {row.lastVerificationId ? (
                            <Link
                              className="btn-small"
                              to={`/verifications/${row.lastVerificationId}`}
                            >
                              Open
                            </Link>
                          ) : null}
                          {row.shared ? (
                            <button
                              className="btn-small btn-small-warn"
                              type="button"
                              disabled={busyId === row.id}
                              onClick={() => handleRemove(row)}
                            >
                              Remove access
                            </button>
                          ) : (
                            <button
                              className="btn-small"
                              type="button"
                              disabled={busyId === row.id}
                              onClick={() => handleRestore(row)}
                            >
                              Restore access
                            </button>
                          )}
                          <button
                            className="btn-small btn-small-danger"
                            type="button"
                            disabled={busyId === row.id || row.verificationCount > 0}
                            title={
                              row.verificationCount > 0
                                ? "This document has verification history. Remove access instead."
                                : "Permanently delete this document."
                            }
                            onClick={() => handleDelete(row)}
                          >
                            Delete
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
