import { Link, Navigate } from "react-router-dom";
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

const PIPELINE = [
  { step: "01", title: "Upload", text: "PDF or scanned image" },
  { step: "02", title: "Extract", text: "Text, QR code and signature" },
  { step: "03", title: "Evaluate", text: "Seven evidence checks" },
  { step: "04", title: "Decide", text: "Score, reason and audit trail" },
];

const STATS = [
  { value: "7", label: "Independent evidence sources" },
  { value: "4", label: "Clear decision outcomes" },
  { value: "SHA-256", label: "File integrity fingerprint" },
  { value: "100%", label: "Evidence kept with every result" },
];

const TECHNOLOGY = [
  { name: "React", text: "Verification workspace in the browser." },
  { name: "Spring Boot · Java 21", text: "REST API, security and verification services." },
  { name: "MySQL", text: "Accounts, records, verifications and audit history." },
  { name: "PDFBox", text: "Reads the certificate text layer." },
  { name: "Tesseract", text: "OCR for scanned certificates." },
  { name: "ZXing", text: "Decodes QR codes from rendered pages." },
  { name: "Java Crypto", text: "Checks the issuer's digital signature." },
  { name: "SHA-256", text: "Detects changed or duplicated files." },
];

export default function LandingPage() {
  const { user, loading } = useAuth();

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
          <a href="#accounts">Accounts</a>
          <a href="#technology">Technology</a>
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
              labelled as mock data. Sign in from the top navigation at any time.
            </p>
          </div>

          <aside className="landing-visual" aria-label="Verification pipeline">
            <p className="visual-title">How a document is verified</p>
            <ol className="pipeline">
              {PIPELINE.map((item) => (
                <li key={item.step}>
                  <span className="pipeline-step">{item.step}</span>
                  <div>
                    <strong>{item.title}</strong>
                    <p>{item.text}</p>
                  </div>
                </li>
              ))}
            </ol>
            <div className="visual-footer">
              <span>7 evidence sources</span>
              <span>4 decisions</span>
              <span>Full audit trail</span>
            </div>
          </aside>
        </section>

        <section className="landing-stats" aria-label="Platform at a glance">
          {STATS.map((item) => (
            <div className="stat" key={item.label}>
              <span className="stat-value">{item.value}</span>
              <span className="stat-label">{item.label}</span>
            </div>
          ))}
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
          <p className="section-lead">
            The outcome always states how strong the available evidence was.
          </p>
          <div className="decision-grid">
            {DECISIONS.map((item) => (
              <article className="decision-card" key={item.name}>
                <span className={`badge badge-${item.tone}`}>{item.name}</span>
                <p>{item.text}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="landing-section" id="accounts">
          <h2>Account access</h2>
          <p className="section-lead">
            The platform is used by verification officers and administrators. Sign in,
            create an account or reset a password from the navigation at the top.
          </p>
          <div className="accounts-grid">
            <article className="feature-card">
              <h3>Verification officer</h3>
              <p>
                Uploads certificates, reviews evidence, records a manual review note and
                exports verification history.
              </p>
            </article>
            <article className="feature-card">
              <h3>Administrator</h3>
              <p>
                Reviews new account requests, sees every verification, and keeps the
                audit trail. Administrator accounts are provisioned separately.
              </p>
            </article>
            <article className="feature-card">
              <h3>Approval before access</h3>
              <p>
                A public signup creates a verifier account in a pending state. It becomes
                usable only after an administrator approves it.
              </p>
            </article>
          </div>
        </section>

        <section className="landing-section" id="technology">
          <h2>Built with a fixed, auditable stack</h2>
          <p className="section-lead">
            Every layer is chosen for a specific verification task, not for appearance.
          </p>
          <div className="technology-grid">
            {TECHNOLOGY.map((item) => (
              <article className="tech-card" key={item.name}>
                <strong>{item.name}</strong>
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
