import { NavLink, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

/**
 * Shared application header: brand, primary navigation, current user and sign-out.
 */
export default function AppHeader() {
  const { user, signOut, isAdmin } = useAuth();
  const navigate = useNavigate();

  function handleSignOut() {
    signOut();
    navigate("/login", { replace: true });
  }

  return (
    <header className="topbar">
      <div className="brand">
        <span className="brand-mark">A</span>
        <div>
          <h1>AMTVM</h1>
          <p>Adaptive Multi-Evidence Trust Vector Model</p>
        </div>
      </div>

      <nav className="nav">
        <NavLink to="/" end>
          Dashboard
        </NavLink>
        <NavLink to="/upload">Upload</NavLink>
        <NavLink to="/history">History</NavLink>
      </nav>

      <div className="topbar-actions">
        <div className="user-chip">
          <span className="user-name">{user?.fullName}</span>
          <span className="user-role">{isAdmin ? "Administrator" : "Verifier"}</span>
        </div>
        <button className="btn-ghost" onClick={handleSignOut}>
          Sign out
        </button>
      </div>
    </header>
  );
}
