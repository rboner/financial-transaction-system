import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { Box, Button, CircularProgress, Stack, Typography } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { useAuth } from './auth/AuthContext'
import { AppLayout } from './components/AppLayout'
import { ErrorNotice, LoadingState } from './components/Notice'
import { LoginPage } from './pages/LoginPage'
import { AccountsPage } from './pages/AccountsPage'
import { AccountDetailPage } from './pages/AccountDetailPage'
import { ProfilePage } from './pages/ProfilePage'
import { CustomersPage } from './pages/admin/CustomersPage'
import { CustomerDetailPage } from './pages/admin/CustomerDetailPage'
import { TransactionsPage } from './pages/admin/TransactionsPage'
import { ReconciliationPage } from './pages/admin/ReconciliationPage'
import { AuditLogPage } from './pages/admin/AuditLogPage'

const ReportsPage = lazy(() => import('./pages/ReportsPage').then((module) => ({ default: module.ReportsPage })))

export function App() {
  const { user, loading, restoreError, retryRestore } = useAuth()
  const { t } = useTranslation('shell')

  if (loading) {
    return (
      <Box sx={{ display: 'grid', placeItems: 'center', minHeight: '100vh' }} aria-busy="true">
        <CircularProgress aria-label={t('app.signingIn')} />
      </Box>
    )
  }
  if (restoreError) {
    return (
      <Box component="main" sx={{ display: 'grid', placeItems: 'center', minHeight: '100vh', p: 3 }}>
        <Stack spacing={1} sx={{ alignItems: 'center', maxWidth: 440, textAlign: 'center' }}>
          <Typography variant="h5" component="h1">
            {t('app.restoreFailed')}
          </Typography>
          <ErrorNotice error={restoreError} />
          <Button variant="contained" onClick={retryRestore}>
            {t('app.retry')}
          </Button>
        </Stack>
      </Box>
    )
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
            <Suspense fallback={<LoadingState />}>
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
            <Route path="denetim" element={<AuditLogPage />} />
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
