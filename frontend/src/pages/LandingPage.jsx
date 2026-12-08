import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import AppFooter from "../components/AppFooter";

const EVIDENCE = [
  { name: "Academic record", text: "Compares the printed fields with the institution's trusted record." },
  { name: "OCR text", text: "Checks whether the document text was read reliably." },
  { name: "QR code", text: "Compares the QR payload with the visible document." },
  { name: "Digital signature", text: "Confirms the payload was signed by the issuer's key." },
  { name: "File integrity", text: "Recomputes the SHA-256 fingerprint of the stored file." },
  { name: "Duplicate check", text: "Finds exact files that were already submitted." },
  { name: "Consistency", text: "Checks whether the fields make sense together." },
];

const DECISIONS = [
  { name: "Verified", tone: "verified", text: "Strong, agreeing evidence with no unresolved conflicts." },
  { name: "Suspicious", tone: "suspicious", text: "A critical contradiction or a failed security check." },
  { name: "Inconclusive", tone: "inconclusive", text: "Too little reliable evidence to decide." },
  { name: "Manual review", tone: "manual", text: "A person should look at the result before acting." },
];

export default function LandingPage() {
  const { user, loading, signIn } = useAuth();
  const navigate = useNavigate();

  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (loading) {
    return (
      <div className="center-screen">
        <div className="spinner" />
        <p className="muted">Loading…</p>
      </div>
    );
  }

  if (user) {
    return <Navigate to="/dashboard" replace />;
  }

  async function handleSignIn(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await signIn(identifier.trim(), password);
      navigate("/dashboard", { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="landing">
      <header className="landing-nav">
        <a className="brand brand-link" href="#top">
          <span className="brand-mark">A</span>
          <div>
            <h1>AMTVM</h1>
            <p>Certificate Verification Platform</p>
          </div>
        </a>

        <nav className="landing-links" aria-label="Main navigation">
          <a href="#how">How it works</a>
          <a href="#evidence">Evidence</a>
          <a href="#decisions">Decisions</a>
          <a href="#security">Security</a>
        </nav>

        <div className="landing-actions">
          <Link className="btn-ghost" to="/login">
            Sign in
          </Link>
          <Link className="btn" to="/signup">
            Create account
          </Link>
        </div>
      </header>

      <main id="top">
        <section className="landing-hero">
          <div className="landing-hero-copy">
            <span className="eyebrow">Evidence-based verification</span>
            <h2>Verify certificates with reasoning you can explain.</h2>
            <p>
              AMTVM combines seven independent evidence sources, detects conflicts
              between them, and produces a clear trust score with a decision a person
              can review.
            </p>
            <div className="landing-cta">
              <Link className="btn" to="/signup">
                Create a verifier account
              </Link>
              <a className="btn-ghost" href="#how">
                See how it works
              </a>
            </div>
            <p className="landing-note">
              Demonstration environment. Institution records are simulated and clearly
              labelled as mock data.
            </p>
          </div>

          <aside className="landing-signin" aria-label="Sign in">
            <h3>Sign in</h3>
            <p className="muted small">Authorised verification officers and administrators.</p>

            <form onSubmit={handleSignIn} className="auth-form" noValidate>
              <label className="form-field">
                <span>Username or email</span>
                <input
                  type="text"
                  value={identifier}
                  onChange={(event) => setIdentifier(event.target.value)}
                  autoComplete="username"
                  required
                />
              </label>

              <label className="form-field">
                <span>Password</span>
                <input
                  type="password"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  autoComplete="current-password"
                  required
                />
              </label>

              {error && (
                <p className="form-error" role="alert">
                  {error}
                </p>
              )}

              <button className="btn btn-block" type="submit" disabled={submitting}>
                {submitting ? "Signing in…" : "Sign in"}
              </button>
            </form>

            <div className="auth-links">
              <Link to="/forgot-password">Forgot password?</Link>
              <Link to="/signup">Create account</Link>
            </div>

            <div className="auth-hint">
              <p className="muted small">Demo access</p>
              <p className="mono small">verifier / Verifier@123</p>
              <p className="mono small">admin / Admin@123</p>
            </div>
          </aside>
        </section>

        <section className="landing-section" id="how">
          <h2>How AMTVM decides</h2>
          <p className="section-lead">
            Every document goes through the same four steps. Missing evidence lowers
            confidence instead of being treated as fraud.
          </p>
          <ol className="steps">
            <li>
              <span className="step-number">1</span>
              <h3>Upload and extract</h3>
              <p>The document is read with PDFBox, OCR and QR decoding.</p>
            </li>
            <li>
              <span className="step-number">2</span>
              <h3>Collect evidence</h3>
              <p>Seven checks run independently and report what they found.</p>
            </li>
            <li>
              <span className="step-number">3</span>
              <h3>Adapt and compare</h3>
              <p>Weights adapt to the available evidence and conflicts are detected.</p>
            </li>
            <li>
              <span className="step-number">4</span>
              <h3>Explain the result</h3>
              <p>You receive a score, a confidence value and a human-readable reason.</p>
            </li>
          </ol>
        </section>

        <section className="landing-section" id="evidence">
          <h2>Seven independent evidence sources</h2>
          <p className="section-lead">
            No single signal can produce a verified result on its own.
          </p>
          <div className="evidence-grid">
            {EVIDENCE.map((item) => (
              <article className="feature-card" key={item.name}>
                <h3>{item.name}</h3>
                <p>{item.text}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="landing-section" id="decisions">
          <h2>Four clear decisions</h2>
          <div className="decision-grid">
            {DECISIONS.map((item) => (
              <article className="decision-card" key={item.name}>
                <span className={`badge badge-${item.tone}`}>{item.name}</span>
                <p>{item.text}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="landing-section security-section" id="security">
          <div>
            <h2>Built to be honest</h2>
            <p className="section-lead">
              A verification result is evidence, not proof. AMTVM states what it could
              and could not check.
            </p>
          </div>
          <ul className="security-list">
            <li>No real college or university system is connected.</li>
            <li>Institution records are clearly labelled mock data.</li>
            <li>Missing issuer evidence produces an inconclusive result.</li>
            <li>Administrators approve accounts before verification is allowed.</li>
            <li>Every result keeps the values it was checked against.</li>
          </ul>
        </section>
      </main>

      <AppFooter />
    </div>
  );
}
