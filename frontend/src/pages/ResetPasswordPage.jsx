import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { resetPassword } from "../api/client";
import AuthShell from "../components/AuthShell";

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get("token") ?? "";

  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [message, setMessage] = useState(null);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await resetPassword({ token, newPassword, confirmPassword });
      setMessage(result.message);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (!token) {
    return (
      <AuthShell title="Reset link missing" subtitle="This page needs a valid reset token.">
        <p className="muted">
          Open the link from your password-reset email, or request a new one.
        </p>
        <div className="auth-links">
          <Link to="/forgot-password">Request a new link</Link>
        </div>
      </AuthShell>
    );
  }

  if (message) {
    return (
      <AuthShell title="Password changed" subtitle="Your new password is ready.">
        <div className="success-panel">
          <p>{message}</p>
        </div>
        <div className="auth-links">
          <Link to="/login">Sign in with the new password</Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell title="Set a new password" subtitle="Choose a password you have not used before.">
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <label className="form-field">
          <span>New password</span>
          <input
            type="password"
            value={newPassword}
            onChange={(event) => setNewPassword(event.target.value)}
            autoComplete="new-password"
            minLength={8}
            maxLength={72}
            autoFocus
            required
          />
        </label>

        <label className="form-field">
          <span>Confirm new password</span>
          <input
            type="password"
            value={confirmPassword}
            onChange={(event) => setConfirmPassword(event.target.value)}
            autoComplete="new-password"
            minLength={8}
            maxLength={72}
            required
          />
        </label>

        <p className="muted small">
          At least 8 characters, including one letter and one number.
        </p>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <button className="btn btn-block" type="submit" disabled={submitting}>
          {submitting ? "Saving…" : "Set new password"}
        </button>
      </form>

      <div className="auth-links">
        <Link to="/login">Back to sign in</Link>
        <Link to="/forgot-password">Request a new link</Link>
      </div>
    </AuthShell>
  );
}
