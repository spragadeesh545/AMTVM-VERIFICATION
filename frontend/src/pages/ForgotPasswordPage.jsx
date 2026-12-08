import { useState } from "react";
import { Link } from "react-router-dom";
import { forgotPassword } from "../api/client";
import AuthShell from "../components/AuthShell";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      setResult(await forgotPassword(email.trim()));
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (result) {
    return (
      <AuthShell title="Check your email" subtitle="Password reset requested.">
        <div className="success-panel">
          <p>{result.message}</p>
          {result.demoResetLink && (
            <div className="demo-callout">
              <p className="small">
                <strong>Demo mode.</strong> Email delivery is not configured, so the reset
                link is shown here.
              </p>
              <a className="btn btn-block" href={result.demoResetLink}>
                Open reset link
              </a>
            </div>
          )}
        </div>
        <div className="auth-links">
          <Link to="/login">Back to sign in</Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="Forgot password"
      subtitle="Enter the email address registered on your account."
    >
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <label className="form-field">
          <span>Email</span>
          <input
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            autoComplete="email"
            autoFocus
            required
          />
        </label>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <button className="btn btn-block" type="submit" disabled={submitting}>
          {submitting ? "Sending…" : "Send reset link"}
        </button>
      </form>

      <div className="auth-links">
        <Link to="/login">Back to sign in</Link>
        <Link to="/signup">Create account</Link>
      </div>
    </AuthShell>
  );
}
