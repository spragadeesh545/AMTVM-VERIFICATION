import { Link } from "react-router-dom";
import AppFooter from "./AppFooter";

/**
 * Shared frame for sign-in, signup, forgot-password and reset-password.
 */
export default function AuthShell({ title, subtitle, children, wide = false }) {
  return (
    <div className="auth-page">
      <div className={wide ? "auth-card auth-card-wide" : "auth-card"}>
        <Link to="/" className="auth-brand auth-brand-link">
          <span className="brand-mark">A</span>
          <div>
            <h1>AMTVM</h1>
            <p>Certificate Verification Platform</p>
          </div>
        </Link>

        <h2>{title}</h2>
        {subtitle && <p className="muted small">{subtitle}</p>}
        {children}
      </div>

      <AppFooter />
    </div>
  );
}
