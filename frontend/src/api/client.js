import axios from "axios";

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

// Normalise errors so pages can display a readable message.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const message =
      error.response?.data?.message ??
      error.response?.data?.error ??
      error.message ??
      "Unexpected network error";
    return Promise.reject(new Error(message));
  },
);

export const getHealth = () => api.get("/api/health").then((res) => res.data);

export default api;
