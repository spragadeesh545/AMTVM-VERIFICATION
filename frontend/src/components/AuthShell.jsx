import { Link } from "react-router-dom";

/**
 * Shared frame for sign-in, signup, forgot-password and reset-password.
 *
 * <p>The page has the same slim brand header as the public site, then a centred
 * card. No footer is shown on account screens.</p>
 */
export default function AuthShell({ title, subtitle, children, wide = false }) {
  return (
    <div className="auth-page">
      <header className="auth-nav">
        <Link to="/" className="brand brand-link">
          <span className="brand-mark">A</span>
          <div>
            <h1>AMTVM</h1>
            <p>Certificate Verification Platform</p>
          </div>
        </Link>

        <Link to="/" className="auth-nav-back">
          Back to home
        </Link>
      </header>

      <main className="auth-main">
        <div className={wide ? "auth-card auth-card-wide" : "auth-card"}>
          <h2>{title}</h2>
          {subtitle && <p className="muted small">{subtitle}</p>}
          {children}
        </div>
      </main>
    </div>
  );
}
