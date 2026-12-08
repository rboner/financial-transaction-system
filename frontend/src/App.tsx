import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { useAuth } from './auth/AuthContext'
import { AppLayout } from './components/AppLayout'
import { LoginPage } from './pages/LoginPage'
import { AccountsPage } from './pages/AccountsPage'
import { AccountDetailPage } from './pages/AccountDetailPage'
import { ProfilePage } from './pages/ProfilePage'
import { CustomersPage } from './pages/admin/CustomersPage'
import { CustomerDetailPage } from './pages/admin/CustomerDetailPage'
import { TransactionsPage } from './pages/admin/TransactionsPage'
import { ReconciliationPage } from './pages/admin/ReconciliationPage'

const ReportsPage = lazy(() => import('./pages/ReportsPage').then((module) => ({ default: module.ReportsPage })))

export default function App() {
  const { user, loading } = useAuth()

  if (loading) {
    return <div className="boot" aria-busy="true">Oturum açılıyor…</div>
  }
  if (!user) {
    return (
      <Routes>
        <Route path="*" element={<LoginPage />} />
      </Routes>
    )
  }

  const isAdmin = user.role === 'ADMIN'
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<Navigate to={isAdmin ? '/musteriler' : '/hesaplar'} replace />} />
        <Route path="hesaplar/:accountId" element={<AccountDetailPage />} />
        <Route
          path="raporlar"
          element={
            <Suspense fallback={<div className="page muted">Yükleniyor…</div>}>
              <ReportsPage />
            </Suspense>
          }
        />
        {isAdmin ? (
          <>
            <Route path="musteriler" element={<CustomersPage />} />
            <Route path="musteriler/:customerId" element={<CustomerDetailPage />} />
            <Route path="islemler" element={<TransactionsPage />} />
            <Route path="mutabakat" element={<ReconciliationPage />} />
          </>
        ) : (
          <>
            <Route path="hesaplar" element={<AccountsPage />} />
            <Route path="profil" element={<ProfilePage />} />
          </>
        )}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
