import { Link, NavLink, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

/**
 * Shared application header: brand, primary navigation, current user and sign-out.
 * Administration is only shown to administrators; the backend enforces the same rule.
 */
export default function AppHeader() {
  const { user, signOut, isAdmin } = useAuth();
  const navigate = useNavigate();
  const isVerifier = user?.roles?.includes("ROLE_VERIFIER") ?? false;

  function handleSignOut() {
    signOut();
    navigate("/login", { replace: true });
  }

  return (
    <header className="topbar">
      <Link to="/dashboard" className="brand brand-link">
        <span className="brand-mark">A</span>
        <div>
          <h1>AMTVM</h1>
          <p>Adaptive Multi-Evidence Trust Vector Model</p>
        </div>
      </Link>

      <nav className="nav">
        <NavLink to="/dashboard" end>
          Dashboard
        </NavLink>
        {isVerifier && <NavLink to="/upload">Upload</NavLink>}
        {isVerifier && <NavLink to="/library">Shared library</NavLink>}
        <NavLink to="/history">History</NavLink>
        {isAdmin && <NavLink to="/admin/users">Administration</NavLink>}
      </nav>

      <div className="topbar-actions">
        <Link to="/account" className="user-chip user-chip-link" title="Account settings">
          <span className="user-name">{user?.fullName}</span>
          <span className="user-role">{isAdmin ? "Administrator" : "Verifier"}</span>
        </Link>
        <button className="btn-ghost" onClick={handleSignOut}>
          Sign out
        </button>
      </div>
    </header>
  );
}
