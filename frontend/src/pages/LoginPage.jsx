import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

export default function LoginPage() {
  const { user, loading, signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const redirectTo = location.state?.from ?? "/";

  if (!loading && user) {
    return <Navigate to={redirectTo} replace />;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await signIn(username.trim(), password);
      navigate(redirectTo, { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-brand">
          <span className="brand-mark">A</span>
          <div>
            <h1>AMTVM</h1>
            <p>Certificate Verification Platform</p>
          </div>
        </div>

        <h2>Sign in</h2>
        <p className="muted small">
          Authorised verification officers and administrators only.
        </p>

        <form onSubmit={handleSubmit} className="auth-form" noValidate>
          <label className="form-field">
            <span>Username</span>
            <input
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoComplete="username"
              autoFocus
              required
            />
          </label>

          <label className="form-field">
            <span>Password</span>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>

          {error && <p className="form-error" role="alert">{error}</p>}

          <button className="btn btn-block" type="submit" disabled={submitting}>
            {submitting ? "Signing in…" : "Sign in"}
          </button>
        </form>

        <div className="auth-hint">
          <p className="muted small">Demo accounts (mock data)</p>
          <p className="mono small">verifier / Verifier@123</p>
          <p className="mono small">admin / Admin@123</p>
        </div>
      </div>

      <p className="auth-footer muted small">
        AMTVM · Final-Year Project · Prototype uses mock academic data
      </p>
    </div>
  );
}
