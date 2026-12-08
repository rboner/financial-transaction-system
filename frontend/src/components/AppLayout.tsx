import { NavLink, Outlet } from 'react-router'
import { useCurrentUser, useAuth } from '../auth/AuthContext'

const customerLinks = [
  { to: '/hesaplar', label: 'Hesaplarım' },
  { to: '/raporlar', label: 'Raporlar' },
  { to: '/profil', label: 'Profilim' },
]

const adminLinks = [
  { to: '/musteriler', label: 'Müşteriler' },
  { to: '/islemler', label: 'Tüm işlemler' },
  { to: '/raporlar', label: 'Raporlar' },
  { to: '/mutabakat', label: 'Mutabakat' },
]

export function AppLayout() {
  const user = useCurrentUser()
  const { logout } = useAuth()
  const links = user.role === 'ADMIN' ? adminLinks : customerLinks

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <BrandMark />
          Hesap Defteri
        </div>
        <nav className="nav" aria-label="Ana menü">
          {links.map((link) => (
            <NavLink key={link.to} to={link.to}>
              {link.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <div>
            <div className="who">{user.username}</div>
            <div className="role">{user.role === 'ADMIN' ? 'Yönetici' : 'Müşteri'}</div>
          </div>
          <button type="button" onClick={logout}>
            Çıkış yap
          </button>
        </div>
      </aside>
      <main className="main">
        <Outlet />
      </main>
    </div>
  )
}

export function BrandMark() {
  return (
    <svg className="brand-mark" viewBox="0 0 32 32" aria-hidden="true">
      <rect width="32" height="32" rx="7" fill="#c9a24c" />
      <path d="M16 7v18M9 12h14M9 20h14" stroke="#123b36" strokeWidth="2.4" strokeLinecap="round" />
    </svg>
  )
}
