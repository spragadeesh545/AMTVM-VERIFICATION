import { useCallback, useEffect, useState } from "react";
import { approveUser, getAdminUsers, rejectUser } from "../api/client";
import AdminTabs from "../components/AdminTabs";
import AppHeader from "../components/AppHeader";

const FILTERS = [
  { key: "ALL", label: "All" },
  { key: "PENDING", label: "Pending" },
  { key: "ACTIVE", label: "Active" },
  { key: "REJECTED", label: "Rejected" },
];

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function statusLabel(status) {
  if (status === "PENDING") return "Pending";
  if (status === "ACTIVE") return "Active";
  if (status === "REJECTED") return "Rejected";
  return status ?? "—";
}

export default function AdminUsersPage() {
  const [rows, setRows] = useState(null);
  const [filter, setFilter] = useState("PENDING");
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setRows(await getAdminUsers());
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function act(id, action) {
    setBusyId(id);
    setError(null);
    try {
      const updated = action === "approve" ? await approveUser(id) : await rejectUser(id);
      setRows((current) =>
        current ? current.map((row) => (row.id === updated.id ? updated : row)) : current,
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  const visible = (rows ?? []).filter((row) => filter === "ALL" || row.accountStatus === filter);
  const pending = (rows ?? []).filter((row) => row.accountStatus === "PENDING").length;

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <AdminTabs />

        <section className="hero">
          <h2>Account approvals</h2>
          <p>
            Public signup creates a pending verifier account. Approve only the people
            who are authorised to verify certificates.
          </p>
        </section>

        {pending > 0 && (
          <p className="info-text">
            {pending} account{pending === 1 ? "" : "s"} waiting for approval.
          </p>
        )}

        <section className="card">
          <div className="card-head">
            <div>
              <h3>Accounts</h3>
              <p className="muted small">
                Approving lets the user sign in. Rejecting disables the account and
                invalidates any existing session.
              </p>
            </div>
            <button className="btn-ghost" type="button" onClick={load} disabled={loading}>
              {loading ? "Refreshing…" : "Refresh"}
            </button>
          </div>

          <div className="filter-row">
            {FILTERS.map((item) => (
              <button
                key={item.key}
                type="button"
                className={filter === item.key ? "filter-chip active" : "filter-chip"}
                onClick={() => setFilter(item.key)}
              >
                {item.label}
                {item.key !== "ALL" && rows
                  ? ` (${rows.filter((row) => row.accountStatus === item.key).length})`
                  : ""}
              </button>
            ))}
          </div>

          {error && <p className="bad-text small">{error}</p>}

          {loading && <p className="muted">Loading accounts…</p>}

          {!loading && visible.length === 0 && (
            <p className="muted small">No accounts in this view.</p>
          )}

          {!loading && visible.length > 0 && (
            <div className="table-scroll">
              <table className="history-table">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Username</th>
                    <th>Email</th>
                    <th>Status</th>
                    <th>Requested</th>
                    <th>Reviewed</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {visible.map((row) => (
                    <tr key={row.id}>
                      <td data-label="Name">{row.fullName}</td>
                      <td data-label="Username" className="mono">
                        {row.username}
                      </td>
                      <td data-label="Email">{row.email}</td>
                      <td data-label="Status">
                        <span className={`badge badge-${row.accountStatus.toLowerCase()}`}>
                          {statusLabel(row.accountStatus)}
                        </span>
                      </td>
                      <td data-label="Requested" className="muted small">
                        {formatDate(row.createdAt)}
                      </td>
                      <td data-label="Reviewed" className="muted small">
                        {row.reviewedAt
                          ? `${row.reviewedBy ?? "admin"} · ${formatDate(row.reviewedAt)}`
                          : "—"}
                      </td>
                      <td data-label="">
                        <div className="row-actions">
                          {row.accountStatus !== "ACTIVE" && (
                            <button
                              className="btn-small"
                              type="button"
                              disabled={busyId === row.id}
                              onClick={() => act(row.id, "approve")}
                            >
                              {busyId === row.id ? "Working…" : "Approve"}
                            </button>
                          )}
                          {row.accountStatus !== "REJECTED" && (
                            <button
                              className="btn-small btn-small-danger"
                              type="button"
                              disabled={busyId === row.id}
                              onClick={() => act(row.id, "reject")}
                            >
                              Reject
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
