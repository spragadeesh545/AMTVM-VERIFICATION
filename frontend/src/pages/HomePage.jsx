import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { getHealth } from "../api/client";
import { useAuth } from "../auth/AuthContext";

const PHASES = [
  { id: 1, title: "Setup & connectivity", done: true },
  { id: 2, title: "Database, auth & roles", done: true },
  { id: 3, title: "Upload & extraction", done: false },
  { id: 4, title: "Evidence modules", done: false },
  { id: 5, title: "AMTVM engine", done: false },
  { id: 6, title: "Dashboard & report", done: false },
  { id: 7, title: "Testing & evaluation", done: false },
];

function StatusPill({ ok, label }) {
  return (
    <span className={`pill ${ok ? "pill-ok" : "pill-bad"}`}>
      <span className="dot" />
      {label}
    </span>
  );
}

export default function HomePage() {
  const { user, signOut, isAdmin } = useAuth();
  const navigate = useNavigate();

  const [health, setHealth] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);

  const check = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setHealth(await getHealth());
    } catch (err) {
      setHealth(null);
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    check();
  }, [check]);

  function handleSignOut() {
    signOut();
    navigate("/login", { replace: true });
  }

  const backendUp = health?.status === "UP";
  const dbUp = health?.database?.status === "UP";

  return (
    <div className="page">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark">A</span>
          <div>
            <h1>AMTVM</h1>
            <p>Adaptive Multi-Evidence Trust Vector Model</p>
          </div>
        </div>

        <div className="topbar-actions">
          <StatusPill
            ok={backendUp}
            label={loading ? "Checking…" : backendUp ? "System online" : "System offline"}
          />
          <div className="user-chip">
            <span className="user-name">{user?.fullName}</span>
            <span className="user-role">{isAdmin ? "Administrator" : "Verifier"}</span>
          </div>
          <button className="btn-ghost" onClick={handleSignOut}>
            Sign out
          </button>
        </div>
      </header>

      <main className="content">
        <section className="hero">
          <h2>Welcome back, {user?.fullName?.split(" ")[0] ?? "Verifier"}</h2>
          <p>
            Certificates are assessed using multiple independent evidence sources — issuer
            records, QR data, digital signatures, file fingerprints and document consistency.
            Conflicts between evidence are detected and explained, and missing evidence
            reduces confidence instead of being treated as fraud.
          </p>
        </section>

        <section className="grid">
          <article className="card">
            <h3>Backend API</h3>
            {loading && <p className="muted">Contacting Spring Boot…</p>}
            {!loading && backendUp && (
              <>
                <p className="ok-text">Connected</p>
                <dl className="kv">
                  <dt>Application</dt>
                  <dd>{health.application}</dd>
                  <dt>Phase</dt>
                  <dd>{health.phase}</dd>
                  <dt>Timestamp</dt>
                  <dd className="mono">{health.timestamp}</dd>
                </dl>
              </>
            )}
            {!loading && !backendUp && (
              <>
                <p className="bad-text">Unreachable</p>
                <p className="muted small">{error ?? "Start the backend with: mvn spring-boot:run"}</p>
              </>
            )}
          </article>

          <article className="card">
            <h3>Database</h3>
            {dbUp ? (
              <>
                <p className="ok-text">Connected</p>
                <dl className="kv">
                  <dt>Schema</dt>
                  <dd>{health.database.schema}</dd>
                  <dt>MySQL</dt>
                  <dd>{health.database.serverVersion}</dd>
                </dl>
              </>
            ) : (
              <>
                <p className={loading ? "muted" : "bad-text"}>
                  {loading ? "Waiting for backend…" : "Not reachable"}
                </p>
                <p className="muted small">
                  {health?.database?.error ?? "Database status is reported by /api/health."}
                </p>
              </>
            )}
          </article>

          <article className="card">
            <h3>Your access</h3>
            <dl className="kv">
              <dt>Username</dt>
              <dd className="mono">{user?.username}</dd>
              <dt>Email</dt>
              <dd>{user?.email}</dd>
              <dt>Roles</dt>
              <dd>{user?.roles?.map((role) => role.replace("ROLE_", "")).join(", ")}</dd>
            </dl>
            <p className="muted small">Phase 2 · JWT session active</p>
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
            <p className="muted small">Implemented in Phase 4.</p>
          </article>
        </section>

        <section className="card roadmap">
          <h3>Development roadmap</h3>
          <ol className="phases">
            {PHASES.map((phase) => (
              <li key={phase.id} className={phase.done ? "phase-done" : ""}>
                <span className="phase-num">{phase.done ? "✓" : phase.id}</span>
                <span>{phase.title}</span>
              </li>
            ))}
          </ol>
        </section>

        <div className="actions">
          <button className="btn" onClick={check} disabled={loading}>
            {loading ? "Checking…" : "Re-check connection"}
          </button>
        </div>
      </main>

      <footer className="footer">
        <span>AMTVM · Final-Year Project</span>
        <span className="muted">Prototype uses clearly labelled mock academic data.</span>
      </footer>
    </div>
  );
}
