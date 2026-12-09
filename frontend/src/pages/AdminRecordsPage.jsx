import { useCallback, useEffect, useRef, useState } from "react";
import {
  createTrustRecord,
  deleteTrustRecord,
  getInstitutions,
  getTrustRecords,
  prefillTrustRecord,
  retireTrustRecord,
  updateTrustRecord,
} from "../api/client";
import AdminTabs from "../components/AdminTabs";
import AppHeader from "../components/AppHeader";
import PasswordConfirmDialog from "../components/PasswordConfirmDialog";

const EMPTY = {
  institutionId: "",
  registerNumber: "",
  studentName: "",
  course: "",
  department: "",
  cgpa: "",
  passingYear: "",
  certificateId: "",
};

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function statusLabel(status) {
  if (status === "ACTIVE") return "Active";
  if (status === "RETIRED") return "Retired";
  return status ?? "—";
}

export default function AdminRecordsPage() {
  const [records, setRecords] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY);
  const [submitting, setSubmitting] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [prefillNote, setPrefillNote] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteError, setDeleteError] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const prefillRef = useRef(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [recordRows, institutionRows] = await Promise.all([
        getTrustRecords(),
        getInstitutions(),
      ]);
      setRecords(recordRows);
      setInstitutions(institutionRows);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function openCreate() {
    setEditingId(null);
    setForm({ ...EMPTY, institutionId: institutions[0]?.id ?? "" });
    setPrefillNote(null);
    setError(null);
    setFormOpen(true);
  }

  function openEdit(record) {
    setEditingId(record.id);
    setForm({
      institutionId: String(record.institutionId ?? ""),
      registerNumber: record.registerNumber ?? "",
      studentName: record.studentName ?? "",
      course: record.course ?? "",
      department: record.department ?? "",
      cgpa: record.cgpa == null ? "" : String(record.cgpa),
      passingYear: record.passingYear == null ? "" : String(record.passingYear),
      certificateId: record.certificateId ?? "",
    });
    setPrefillNote(null);
    setError(null);
    setFormOpen(true);
  }

  function closeForm() {
    setFormOpen(false);
    setEditingId(null);
    setForm(EMPTY);
    setPrefillNote(null);
  }

  function update(field) {
    return (event) => setForm((current) => ({ ...current, [field]: event.target.value }));
  }

  async function handlePrefill(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    setPrefillNote(null);
    setError(null);
    try {
      const data = await prefillTrustRecord(file);
      const fields = data.fields ?? {};
      setForm((current) => ({
        ...current,
        registerNumber: fields.registerNumber || current.registerNumber,
        studentName: fields.studentName || current.studentName,
        course: fields.course || current.course,
        department: fields.department || current.department,
        cgpa: fields.cgpa || current.cgpa,
        passingYear: fields.passingYear || current.passingYear,
        certificateId: fields.certificateId || current.certificateId,
      }));
      const found = [fields.studentName, fields.registerNumber, fields.course].filter(Boolean).length;
      const warnings = data.warnings?.length ? ` ${data.warnings[0]}` : "";
      setPrefillNote(
        found > 0
          ? `Filled from ${file.name}. Check the values before saving.${warnings}`
          : `${file.name} was read, but no academic fields were found. Enter the values manually.${warnings}`,
      );
    } catch (err) {
      setError(err.message);
    } finally {
      if (prefillRef.current) prefillRef.current.value = "";
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    const payload = {
      institutionId: Number(form.institutionId),
      registerNumber: form.registerNumber.trim(),
      studentName: form.studentName.trim(),
      course: form.course.trim(),
      department: form.department.trim() || null,
      cgpa: form.cgpa === "" ? null : Number(form.cgpa),
      passingYear: form.passingYear === "" ? null : Number(form.passingYear),
      certificateId: form.certificateId.trim() || null,
    };
    try {
      const saved = editingId
        ? await updateTrustRecord(editingId, payload)
        : await createTrustRecord(payload);
      setRecords((current) => {
        const next = editingId
          ? current.map((row) => (row.id === saved.id ? saved : row))
          : [...current, saved];
        return next.sort(
          (a, b) =>
            String(a.institutionCode).localeCompare(String(b.institutionCode)) ||
            String(a.registerNumber).localeCompare(String(b.registerNumber)),
        );
      });
      closeForm();
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleRetire(record) {
    setBusyId(record.id);
    setError(null);
    try {
      const updated = await retireTrustRecord(record.id);
      setRecords((current) =>
        current.map((row) => (row.id === updated.id ? updated : row)),
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  function requestDelete(record) {
    setDeleteError(null);
    setDeleteTarget(record);
  }

  function cancelDelete() {
    if (deleting) return;
    setDeleteTarget(null);
    setDeleteError(null);
  }

  async function confirmDelete(password) {
    if (!deleteTarget) return;
    setDeleting(true);
    setDeleteError(null);
    setBusyId(deleteTarget.id);
    try {
      await deleteTrustRecord(deleteTarget.id, password);
      setRecords((current) => current.filter((row) => row.id !== deleteTarget.id));
      setDeleteTarget(null);
    } catch (err) {
      setDeleteError(err.message);
    } finally {
      setDeleting(false);
      setBusyId(null);
    }
  }

  const activeCount = records.filter((record) => record.recordStatus === "ACTIVE").length;

  return (
    <div className="page">
      <AppHeader />

      <main className="content">
        <AdminTabs />

        <section className="hero">
          <h2>Trusted academic records</h2>
          <p>
            These records are the trusted data a verifier's certificate is checked against.
            Add a record manually, or prefill the form from a PDF. Institution and record data
            are mock data: no real college or university is contacted.
          </p>
        </section>

        <p className="notice notice-mock">
          <strong>Mock data.</strong> The three institutions and every record shown here are
          demonstration data. They are not connected to any real institution.
        </p>

        {error && <p className="form-error" role="alert">{error}</p>}

        <div className="section-head">
          <div>
            <h3>Records</h3>
            <p className="muted small">
              {records.length} record{records.length === 1 ? "" : "s"} · {activeCount} active
            </p>
          </div>
          <div className="row-actions">
            <button className="btn-ghost" type="button" onClick={load} disabled={loading}>
              {loading ? "Refreshing…" : "Refresh"}
            </button>
            <button className="btn" type="button" onClick={openCreate} disabled={loading}>
              Add record
            </button>
          </div>
        </div>

        {formOpen && (
          <form className="card record-form" onSubmit={handleSubmit}>
            <div className="card-head">
              <div>
                <h3>{editingId ? "Edit trusted record" : "Add trusted record"}</h3>
                <p className="muted small">
                  Register numbers are unique within one institution. Retiring a record stops
                  verification from using it.
                </p>
              </div>
              <label className="btn-ghost file-button">
                Prefill from PDF
                <input
                  ref={prefillRef}
                  type="file"
                  accept=".pdf,.png,.jpg,.jpeg"
                  onChange={handlePrefill}
                  hidden
                />
              </label>
            </div>

            {prefillNote && <p className="info-text">{prefillNote}</p>}

            <div className="form-grid">
              <label className="form-field">
                <span>Institution</span>
                <select value={form.institutionId} onChange={update("institutionId")} required>
                  <option value="" disabled>
                    Choose an institution
                  </option>
                  {institutions.map((institution) => (
                    <option key={institution.id} value={institution.id}>
                      {institution.code} — {institution.name}
                    </option>
                  ))}
                </select>
              </label>

              <label className="form-field">
                <span>Register number</span>
                <input
                  type="text"
                  value={form.registerNumber}
                  onChange={update("registerNumber")}
                  maxLength={40}
                  placeholder="21CS001"
                  required
                />
              </label>

              <label className="form-field">
                <span>Student name</span>
                <input
                  type="text"
                  value={form.studentName}
                  onChange={update("studentName")}
                  maxLength={150}
                  required
                />
              </label>

              <label className="form-field">
                <span>Course</span>
                <input
                  type="text"
                  value={form.course}
                  onChange={update("course")}
                  maxLength={120}
                  placeholder="B.E. Computer Science"
                  required
                />
              </label>

              <label className="form-field">
                <span>Department</span>
                <input
                  type="text"
                  value={form.department}
                  onChange={update("department")}
                  maxLength={120}
                />
              </label>

              <label className="form-field">
                <span>CGPA</span>
                <input
                  type="number"
                  value={form.cgpa}
                  onChange={update("cgpa")}
                  min="0"
                  max="10"
                  step="0.01"
                  placeholder="8.80"
                />
              </label>

              <label className="form-field">
                <span>Year of passing</span>
                <input
                  type="number"
                  value={form.passingYear}
                  onChange={update("passingYear")}
                  min="1950"
                  max="2100"
                  step="1"
                  placeholder="2025"
                />
              </label>

              <label className="form-field">
                <span>Certificate ID</span>
                <input
                  type="text"
                  value={form.certificateId}
                  onChange={update("certificateId")}
                  maxLength={60}
                  placeholder="DIT-2025-0001"
                />
              </label>
            </div>

            <div className="actions form-actions">
              <button className="btn" type="submit" disabled={submitting}>
                {submitting ? "Saving…" : editingId ? "Save changes" : "Add record"}
              </button>
              <button className="btn-ghost" type="button" onClick={closeForm} disabled={submitting}>
                Cancel
              </button>
            </div>
          </form>
        )}

        <section className="card">
          <div className="table-scroll">
            <table className="history-table">
              <thead>
                <tr>
                  <th>Institution</th>
                  <th>Register</th>
                  <th>Student</th>
                  <th>Course</th>
                  <th>CGPA</th>
                  <th>Year</th>
                  <th>Status</th>
                  <th>Updated</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {loading && (
                  <tr>
                    <td colSpan={9} data-label="" className="muted">
                      Loading records…
                    </td>
                  </tr>
                )}

                {!loading && records.length === 0 && (
                  <tr>
                    <td colSpan={9} data-label="" className="muted">
                      No trusted records yet. Add the first one.
                    </td>
                  </tr>
                )}

                {!loading &&
                  records.map((record) => (
                    <tr key={record.id}>
                      <td data-label="Institution">
                        <strong>{record.institutionCode}</strong>
                        <div className="muted small">{record.institutionName}</div>
                      </td>
                      <td data-label="Register" className="mono">
                        {record.registerNumber}
                      </td>
                      <td data-label="Student">{record.studentName}</td>
                      <td data-label="Course">
                        {record.course}
                        {record.department ? (
                          <div className="muted small">{record.department}</div>
                        ) : null}
                      </td>
                      <td data-label="CGPA" className="trust-cell">
                        {record.cgpa == null ? "—" : Number(record.cgpa).toFixed(2)}
                      </td>
                      <td data-label="Year">{record.passingYear ?? "—"}</td>
                      <td data-label="Status">
                        <span
                          className={`badge badge-${
                            record.recordStatus === "ACTIVE" ? "active" : "pending"
                          }`}
                        >
                          {statusLabel(record.recordStatus)}
                        </span>
                      </td>
                      <td data-label="Updated" className="muted small">
                        {formatDate(record.updatedAt)}
                      </td>
                      <td data-label="">
                        <div className="row-actions">
                          <button
                            className="btn-small"
                            type="button"
                            disabled={busyId === record.id}
                            onClick={() => openEdit(record)}
                          >
                            Edit
                          </button>
                          {record.recordStatus === "ACTIVE" && (
                            <button
                              className="btn-small btn-small-warn"
                              type="button"
                              disabled={busyId === record.id}
                              onClick={() => handleRetire(record)}
                            >
                              Retire
                            </button>
                          )}
                          <button
                            className="btn-small btn-small-danger"
                            type="button"
                            disabled={busyId === record.id}
                            onClick={() => requestDelete(record)}
                          >
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </section>
      </main>

      {deleteTarget && (
        <PasswordConfirmDialog
          key={deleteTarget.id}
          title="Delete trusted record"
          description={`Permanently delete ${deleteTarget.registerNumber} (${deleteTarget.institutionCode})? Certificates will no longer be checked against this record, and it cannot be restored. Enter your admin password to continue.`}
          confirmLabel="Delete permanently"
          busy={deleting}
          error={deleteError}
          onCancel={cancelDelete}
          onConfirm={confirmDelete}
        />
      )}
    </div>
  );
}
