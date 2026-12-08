import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import AdminRoute from "./auth/AdminRoute";
import ProtectedRoute from "./auth/ProtectedRoute";
import AccountPage from "./pages/AccountPage";
import AdminLibraryPage from "./pages/AdminLibraryPage";
import AdminRecordsPage from "./pages/AdminRecordsPage";
import AdminUsersPage from "./pages/AdminUsersPage";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import HistoryPage from "./pages/HistoryPage";
import HomePage from "./pages/HomePage";
import LandingPage from "./pages/LandingPage";
import LoginPage from "./pages/LoginPage";
import ResetPasswordPage from "./pages/ResetPasswordPage";
import ResultPage from "./pages/ResultPage";
import SharedCertificatesPage from "./pages/SharedCertificatesPage";
import SignupPage from "./pages/SignupPage";
import UploadPage from "./pages/UploadPage";

/**
 * Route table.
 *
 * Public:  /  (landing), /login, /signup, /forgot-password, /reset-password
 * Private: /dashboard, /upload, /library, /history, /verifications/:id, /account
 * Admin:   /admin/users, /admin/records, /admin/library
 */
export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />

        <Route element={<ProtectedRoute />}>
          <Route path="/dashboard" element={<HomePage />} />
          <Route path="/upload" element={<UploadPage />} />
          <Route path="/library" element={<SharedCertificatesPage />} />
          <Route path="/history" element={<HistoryPage />} />
          <Route path="/verifications/:id" element={<ResultPage />} />
          <Route path="/account" element={<AccountPage />} />

          <Route element={<AdminRoute />}>
            <Route path="/admin/users" element={<AdminUsersPage />} />
            <Route path="/admin/records" element={<AdminRecordsPage />} />
            <Route path="/admin/library" element={<AdminLibraryPage />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
