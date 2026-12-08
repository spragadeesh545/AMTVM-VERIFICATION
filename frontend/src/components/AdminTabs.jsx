import { NavLink } from "react-router-dom";

/**
 * Section tabs for the administrator area. The same tabs appear on every admin
 * page so "Administration" reads as one area rather than separate links.
 */
export default function AdminTabs() {
  return (
    <nav className="admin-tabs" aria-label="Administration sections">
      <NavLink to="/admin/users" end>
        Users
      </NavLink>
      <NavLink to="/admin/records" end>
        Trusted records
      </NavLink>
      <NavLink to="/admin/library" end>
        Certificate library
      </NavLink>
    </nav>
  );
}
