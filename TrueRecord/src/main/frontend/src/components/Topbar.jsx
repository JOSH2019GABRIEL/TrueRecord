import { useAuth } from '../context/AuthContext';

export default function Topbar() {
  const { session, logout } = useAuth();
  return (
    <header className="topbar">
      <div className="topbar-org">{session?.organizationName}</div>
      <div className="topbar-user">
        <span>{session?.fullName}</span>
        <button className="btn" onClick={logout}>Sign out</button>
      </div>
    </header>
  );
}
