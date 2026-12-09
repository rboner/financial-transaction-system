import { useState, type FormEvent } from 'react'
import { Box, Button, Stack, TextField, Typography } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../auth/AuthContext'
import { BrandMark } from '../components/AppLayout'
import { LanguageSwitcher } from '../components/LanguageSwitcher'
import { ErrorNotice } from '../components/Notice'
import { formatMoney } from '../lib/format'

const SAMPLE_AMOUNT = '4500.00'

const SAMPLE_POSTING = [
  { debit: SAMPLE_AMOUNT, credit: '' },
  { debit: '', credit: SAMPLE_AMOUNT },
]

export function LoginPage() {
  const { t } = useTranslation('shell')
  const { login } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [submitting, setSubmitting] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSubmitting(true)
    setError(null)
    try {
      await login(username.trim(), password)
    } catch (caught) {
      setError(caught)
      setSubmitting(false)
    }
  }

  return (
    <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: 'minmax(0, 1fr) 480px' }, minHeight: '100vh' }}>
      <Box
        component="section"
        aria-hidden="true"
        sx={{
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'space-between',
          gap: 4,
          p: { xs: 3, md: 6 },
          bgcolor: 'primary.main',
          color: 'primary.contrastText',
        }}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.25 }}>
          <BrandMark />
          <Typography variant="subtitle1">Hesap Defteri</Typography>
        </Box>
        <Box sx={{ maxWidth: 440 }}>
          <Typography variant="h4" component="p">
            {t('login.tagline')}
          </Typography>
          <Box sx={{ mt: 4, borderTop: 2, borderColor: 'currentColor' }}>
            {SAMPLE_POSTING.map((row, index) => (
              <Box
                key={index}
                sx={{ display: 'grid', gridTemplateColumns: '1fr 110px 110px', gap: 2, py: 1.25, borderBottom: 1, borderColor: 'currentColor', typography: 'body2', opacity: 0.9 }}
              >
                <Box component="span" sx={{ hyphens: 'auto' }}>{t('login.ledgerSample.rentTransfer')}</Box>
                <Box component="span" sx={{ textAlign: 'right' }}>{row.debit && `−${formatMoney(row.debit, 'TRY')}`}</Box>
                <Box component="span" sx={{ textAlign: 'right' }}>{row.credit && `+${formatMoney(row.credit, 'TRY')}`}</Box>
              </Box>
            ))}
          </Box>
        </Box>
        <Typography variant="body2" sx={{ opacity: 0.8 }}>
          {t('login.footnote')}
        </Typography>
      </Box>
      <Box
        component="main"
        sx={{ position: 'relative', display: 'grid', alignContent: 'center', p: { xs: 3, md: 7 }, pt: { xs: 9, md: 7 }, bgcolor: 'background.paper' }}
      >
        <Box sx={{ position: 'absolute', top: { xs: 16, md: 24 }, right: { xs: 16, md: 24 } }}>
          <LanguageSwitcher />
        </Box>
        <Typography variant="h5" component="h1">
          {t('login.title')}
        </Typography>
        <Typography variant="body2" sx={{ color: 'text.secondary', mt: 0.5 }}>
          {t('login.description')}
        </Typography>
        <form onSubmit={submit}>
          <Stack spacing={2.5} sx={{ mt: 3 }}>
            <TextField label={t('login.username')} autoComplete="username" required value={username} onChange={(e) => setUsername(e.target.value)} />
            <TextField
              label={t('login.password')}
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
            {error !== null && <ErrorNotice error={error} />}
            <Button type="submit" variant="contained" size="large" loading={submitting} disabled={!username || !password}>
              {t('login.submit')}
            </Button>
          </Stack>
        </form>
      </Box>
    </Box>
  )
}
