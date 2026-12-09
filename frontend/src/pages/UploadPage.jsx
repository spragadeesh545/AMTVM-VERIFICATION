import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import api from "../api/client";
import AppHeader from "../components/AppHeader";
import { decisionClass, decisionLabel } from "../lib/decisions";

const FIELD_LABELS = [
  ["studentName", "Student name"],
  ["registerNumber", "Register number"],
  ["course", "Course"],
  ["department", "Department"],
  ["cgpa", "CGPA"],
  ["passingYear", "Year of passing"],
  ["certificateId", "Certificate ID"],
];

function formatBytes(bytes) {
  if (!bytes && bytes !== 0) return "—";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export default function UploadPage() {
  const [file, setFile] = useState(null);
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [verification, setVerification] = useState(null);
  const [verifying, setVerifying] = useState(false);
  const inputRef = useRef(null);

  function pick(selected) {
    setResult(null);
    setVerification(null);
    setError(null);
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

    setBusy(true);
    setError(null);
    setResult(null);
    setVerification(null);

    try {
      const form = new FormData();
      form.append("file", file);
      const { data } = await api.post("/api/certificates", form, {
        headers: { "Content-Type": "multipart/form-data" },
      });
      setResult(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  const extraction = result?.extraction;

  async function runChecks() {
    if (!result) return;
    setVerifying(true);
    setError(null);
    try {
      const { data } = await api.post("/api/verifications", { certificateId: result.id });
      setVerification(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setVerifying(false);
    }
  }

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Upload a certificate</h2>
          <p>
            PDF, PNG or JPG up to 10 MB. The file is validated by its actual content, stored
            under a generated name, fingerprinted with SHA-256, then read with PDFBox and
            OCR. No file is executed or trusted by its extension alone.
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
                <strong>Click to choose a file</strong>
                <span className="muted small">or drag and drop it here</span>
              </>
            )}
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}

          <div className="actions">
            <button className="btn" type="submit" disabled={!file || busy}>
              {busy ? "Extracting…" : "Upload and extract"}
            </button>
          </div>
        </form>

        {result && (
          <>
            <section className="grid">
              <article className="card">
                <h3>Document</h3>
                <dl className="kv">
                  <dt>Certificate #</dt>
                  <dd>{result.id}</dd>
                  <dt>File</dt>
                  <dd>{result.originalFilename}</dd>
                  <dt>Type</dt>
                  <dd>{result.contentType}</dd>
                  <dt>Size</dt>
                  <dd>{formatBytes(result.fileSize)}</dd>
                  <dt>Duplicate</dt>
                  <dd>
                    {result.duplicate ? (
                      <span className="bad-text">Yes — seen before</span>
                    ) : (
                      <span className="ok-text">No</span>
                    )}
                  </dd>
                </dl>
                <p className="muted small mono hash">{result.sha256Hash}</p>
              </article>

              <article className="card">
                <h3>Extraction</h3>
                <dl className="kv">
                  <dt>Source</dt>
                  <dd>{extraction.textSource}</dd>
                  <dt>Pages</dt>
                  <dd>{extraction.pageCount}</dd>
                  <dt>QR codes</dt>
                  <dd>{extraction.qrPayloads.length}</dd>
                </dl>
                {extraction.qrPayloads.length > 0 && (
                  <ul className="qr-list">
                    {extraction.qrPayloads.map((payload, index) => (
                      <li key={index} className="mono small">{payload}</li>
                    ))}
                  </ul>
                )}
              </article>
            </section>

            <section className="card">
              <h3>Extracted fields</h3>
              <table className="data-table">
                <tbody>
                  {FIELD_LABELS.map(([key, label]) => (
                    <tr key={key}>
                      <th>{label}</th>
                      <td className={extraction.fields?.[key] ? "" : "muted"}>
                        {extraction.fields?.[key] ?? "not found"}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>

            {extraction.warnings.length > 0 && (
              <section className="card">
                <h3>Warnings</h3>
                <ul className="warnings">
                  {extraction.warnings.map((warning, index) => (
                    <li key={index}>{warning}</li>
                  ))}
                </ul>
              </section>
            )}

            <section className="card">
              <div className="card-head">
                <div>
                  <h3>Evidence checks</h3>
                  <p className="muted small">
                    Seven independent sources. Each reports how far it supports the document.
                    Unavailable is not fraud — it only lowers confidence.
                  </p>
                </div>
                <button
                  className="btn"
                  type="button"
                  onClick={runChecks}
                  disabled={verifying}
                >
                  {verifying ? "Checking…" : verification ? "Run again" : "Run checks"}
                </button>
              </div>

              {verification && (
                <div className={`decision ${decisionClass(verification.decision)}`}>
                  <div className="decision-head">
                    <span className="decision-label">
                      {decisionLabel(verification.decision)}
                    </span>
                    <span className="decision-numbers">
                      score {verification.trustScore?.toFixed(2) ?? "—"}
                      {" · "}confidence {verification.confidence?.toFixed(2) ?? "—"}
                      {" · "}evidence {Math.round((verification.coverage ?? 0) * 100)}%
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
                </div>
              )}

              {verification && (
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
              )}

              {verification && (
                <p className="small">
                  <Link to={`/verifications/${verification.requestId}`}>Open full result →</Link>
                </p>
              )}

              {verification && (
                <p className="muted small">
                  Request #{verification.requestId} · register {verification.registerNumber ?? "unknown"} ·
                  institution {verification.institutionCode ?? "unknown"} · model {verification.modelVersion}
                </p>
              )}
            </section>

            <section className="card">
              <h3>Extracted text</h3>
              <pre className="text-preview">{extraction.textPreview || "(no text)"}</pre>
            </section>
          </>
        )}
      </main>
    </div>
  );
}
