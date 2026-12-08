import { useState } from "react";

/**
 * Confirmation dialog that asks for the signed-in administrator's password.
 *
 * <p>Used for irreversible actions such as deleting trusted records. The parent
 * gives the component a new `key` for each target so the password field starts
 * empty every time the dialog opens.</p>
 */
export default function PasswordConfirmDialog({
  title,
  description,
  confirmLabel = "Delete",
  busy = false,
  error,
  onCancel,
  onConfirm,
}) {
  const [password, setPassword] = useState("");

  function handleSubmit(event) {
    event.preventDefault();
    if (!password || busy) return;
    onConfirm(password);
  }

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !busy) onCancel();
      }}
      onKeyDown={(event) => {
        if (event.key === "Escape" && !busy) onCancel();
      }}
    >
      <form
        className="modal-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="password-dialog-title"
        onSubmit={handleSubmit}
      >
        <h3 id="password-dialog-title">{title}</h3>
        <p className="muted small">{description}</p>

        <label className="form-field">
          <span>Admin password</span>
          <input
            type="password"
            autoFocus
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            disabled={busy}
            required
          />
        </label>

        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}

        <div className="modal-actions">
          <button className="btn-ghost" type="button" onClick={onCancel} disabled={busy}>
            Cancel
          </button>
          <button className="btn-danger" type="submit" disabled={busy || !password}>
            {busy ? "Deleting…" : confirmLabel}
          </button>
        </div>
      </form>
    </div>
  );
}
