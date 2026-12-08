import axios from "axios";

const TOKEN_KEY = "amtvm.token";

/** Small wrapper so token storage lives in exactly one place. */
export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

/**
 * Single Axios instance used by every page.
 *
 * The base URL is configurable via VITE_API_BASE_URL (see .env.example)
 * so the same build can point at a different backend host later.
 */
const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080",
  timeout: 15000,
  headers: { "Content-Type": "application/json" },
});

// Attach the bearer token to every request when one is stored.
api.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Normalise errors, and drop an expired/invalid session automatically.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginCall = error.config?.url?.includes("/api/auth/login");
    if (error.response?.status === 401 && !isLoginCall) {
      tokenStore.clear();
      if (window.location.pathname !== "/login") {
        window.location.assign("/login");
      }
    }

    // No response at all means the request never reached the server:
    // the backend is not running, crashed, or the URL/port is wrong.
    // Say that plainly instead of surfacing Axios's bare "Network Error".
    if (!error.response) {
      const base = api.defaults.baseURL ?? "the backend";
      const hint =
        error.code === "ECONNABORTED"
          ? `The request to ${base} timed out.`
          : `Cannot reach the backend at ${base}. Start it with "mvn spring-boot:run" in the backend folder, then try again.`;
      return Promise.reject(new Error(hint));
    }

    const data = error.response.data;
    // Validation responses carry per-field messages. Prefer the first one so
    // the user sees "Username must be..." instead of a generic "Validation failed."
    const fieldMessage =
      data?.fieldErrors && typeof data.fieldErrors === "object"
        ? Object.values(data.fieldErrors).find(Boolean)
        : null;
    const message =
      fieldMessage ??
      data?.message ??
      data?.error ??
      `Request failed (HTTP ${error.response.status}).`;
    return Promise.reject(new Error(message));
  },
);

export const getHealth = () => api.get("/api/health").then((res) => res.data);
export const login = (identifier, password) =>
  api.post("/api/auth/login", { identifier, password }).then((res) => res.data);
export const getMe = () => api.get("/api/auth/me").then((res) => res.data);
export const signup = (payload) =>
  api.post("/api/auth/signup", payload).then((res) => res.data);
export const forgotPassword = (email) =>
  api.post("/api/auth/forgot-password", { email }).then((res) => res.data);
export const resetPassword = (payload) =>
  api.post("/api/auth/reset-password", payload).then((res) => res.data);
export const changePassword = (payload) =>
  api.post("/api/auth/change-password", payload).then((res) => res.data);
export const getAdminUsers = (status) =>
  api
    .get("/api/admin/users", { params: status ? { status } : undefined })
    .then((res) => res.data);
export const approveUser = (id) =>
  api.post(`/api/admin/users/${id}/approve`).then((res) => res.data);
export const rejectUser = (id) =>
  api.post(`/api/admin/users/${id}/reject`).then((res) => res.data);

// --- Administration: trusted academic records -----------------------------
export const getInstitutions = () =>
  api.get("/api/admin/institutions").then((res) => res.data);
export const getTrustRecords = () =>
  api.get("/api/admin/academic-records").then((res) => res.data);
export const createTrustRecord = (payload) =>
  api.post("/api/admin/academic-records", payload).then((res) => res.data);
export const updateTrustRecord = (id, payload) =>
  api.put(`/api/admin/academic-records/${id}`, payload).then((res) => res.data);
export const retireTrustRecord = (id) =>
  api.post(`/api/admin/academic-records/${id}/retire`).then((res) => res.data);
export const deleteTrustRecord = (id, password) =>
  api.delete(`/api/admin/academic-records/${id}`, { data: { password } }).then((res) => res.data);
export const prefillTrustRecord = (file) => {
  const form = new FormData();
  form.append("file", file);
  return api
    .post("/api/admin/academic-records/prefill", form, {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then((res) => res.data);
};

// --- Administration: shared certificate library ---------------------------
export const getAdminLibrary = () =>
  api.get("/api/admin/certificates").then((res) => res.data);
export const uploadLibraryCertificate = (file) => {
  const form = new FormData();
  form.append("file", file);
  return api
    .post("/api/admin/certificates", form, {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then((res) => res.data);
};
export const removeLibraryCertificate = (id) =>
  api.post(`/api/admin/certificates/${id}/remove`).then((res) => res.data);
export const restoreLibraryCertificate = (id) =>
  api.post(`/api/admin/certificates/${id}/restore`).then((res) => res.data);
export const deleteLibraryCertificate = (id) =>
  api.delete(`/api/admin/certificates/${id}`).then((res) => res.data);

// --- Verifier: shared certificate library ---------------------------------
export const getSharedCertificates = () =>
  api.get("/api/certificates/library").then((res) => res.data);
export const runVerification = (certificateId) =>
  api.post("/api/verifications", { certificateId }).then((res) => res.data);

export default api;
