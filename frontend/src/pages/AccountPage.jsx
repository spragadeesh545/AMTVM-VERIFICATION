import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { changePassword } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import AppFooter from "../components/AppFooter";
import AppHeader from "../components/AppHeader";

export default function AccountPage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await changePassword({
        currentPassword,
        newPassword,
        confirmPassword,
      });
      navigate("/login", { replace: true, state: { message: result.message } });
      signOut();
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <section className="hero">
          <h2>Your account</h2>
          <p>Review your profile and change your sign-in password.</p>
        </section>

        <section className="grid">
          <article className="card">
            <h3>Profile</h3>
            <dl className="kv">
              <dt>Full name</dt>
              <dd>{user?.fullName}</dd>
              <dt>Username</dt>
              <dd className="mono">{user?.username}</dd>
              <dt>Email</dt>
              <dd>{user?.email}</dd>
              <dt>Roles</dt>
              <dd>{user?.roles?.map((role) => role.replace("ROLE_", "")).join(", ")}</dd>
            </dl>
          </article>

          <article className="card">
            <h3>Change password</h3>
            <p className="muted small">
              Changing your password signs out every existing session, including this one.
            </p>

            <form className="auth-form" onSubmit={handleSubmit} noValidate>
              <label className="form-field">
                <span>Current password</span>
                <input
                  type="password"
                  value={currentPassword}
                  onChange={(event) => setCurrentPassword(event.target.value)}
                  autoComplete="current-password"
                  required
                />
              </label>

              <label className="form-field">
                <span>New password</span>
                <input
                  type="password"
                  value={newPassword}
                  onChange={(event) => setNewPassword(event.target.value)}
                  autoComplete="new-password"
                  minLength={8}
                  maxLength={72}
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

              <button className="btn" type="submit" disabled={submitting}>
                {submitting ? "Saving…" : "Change password"}
              </button>
            </form>
          </article>
        </section>
      </main>

      <AppFooter />
    </div>
  );
}
