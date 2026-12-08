import { useState } from "react";
import { Link } from "react-router-dom";
import { signup } from "../api/client";
import AuthShell from "../components/AuthShell";

const EMPTY = {
  fullName: "",
  email: "",
  username: "",
  password: "",
  confirmPassword: "",
};

export default function SignupPage() {
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState(null);
  const [created, setCreated] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  function update(field) {
    return (event) => setForm((current) => ({ ...current, [field]: event.target.value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await signup(form);
      setCreated({
        message: result.message,
        username: form.username.trim(),
        email: form.email.trim(),
      });
      setForm(EMPTY);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (created) {
    return (
      <AuthShell title="Account created" subtitle="One more step before you can sign in.">
        <div className="success-panel">
          <p>{created.message}</p>
          <dl className="kv">
            <dt>Username</dt>
            <dd className="mono">{created.username}</dd>
            <dt>Email</dt>
            <dd>{created.email}</dd>
            <dt>Status</dt>
            <dd>
              <span className="badge badge-pending">Pending approval</span>
            </dd>
          </dl>
          <p className="muted small">
            An administrator will review the request in Administration → Users. Sign-in is
            enabled as soon as it is approved.
          </p>
        </div>
        <div className="auth-links">
          <Link to="/login">Back to sign in</Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      wide
      title="Create an account"
      subtitle="Public signup creates a verifier account. Administrator accounts are provisioned separately."
    >
      <form onSubmit={handleSubmit} className="auth-form" noValidate>
        <div className="form-row">
          <label className="form-field">
            <span>Full name</span>
            <input
              type="text"
              value={form.fullName}
              onChange={update("fullName")}
              autoComplete="name"
              minLength={2}
              maxLength={120}
              required
            />
          </label>

          <label className="form-field">
            <span>Email</span>
            <input
              type="email"
              value={form.email}
              onChange={update("email")}
              autoComplete="email"
              maxLength={120}
              required
            />
          </label>
        </div>

        <label className="form-field">
          <span>Username</span>
          <input
            type="text"
            value={form.username}
            onChange={update("username")}
            autoComplete="username"
            pattern="[A-Za-z0-9._-]{3,60}"
            title="3 to 60 letters, numbers, dot, dash or underscore."
            maxLength={60}
            required
          />
        </label>

        <div className="form-row">
          <label className="form-field">
            <span>Password</span>
            <input
              type="password"
              value={form.password}
              onChange={update("password")}
              autoComplete="new-password"
              minLength={8}
              maxLength={72}
              required
            />
          </label>

          <label className="form-field">
            <span>Confirm password</span>
            <input
              type="password"
              value={form.confirmPassword}
              onChange={update("confirmPassword")}
              autoComplete="new-password"
              minLength={8}
              maxLength={72}
              required
            />
          </label>
        </div>

        <ul className="form-hints">
          <li>Full name: 2 to 120 characters.</li>
          <li>Username: 3 to 60 letters, numbers, dot, dash or underscore.</li>
          <li>Password: at least 8 characters with one letter and one number.</li>
        </ul>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <button className="btn btn-block" type="submit" disabled={submitting}>
          {submitting ? "Creating account…" : "Create account"}
        </button>
      </form>

      <div className="auth-links">
        <Link to="/login">Already have an account? Sign in</Link>
      </div>
    </AuthShell>
  );
}
