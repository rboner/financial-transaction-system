import { useState, type FormEvent } from 'react'
import { Box, Button, Stack, TextField, Typography } from '@mui/material'
import { useAuth } from '../auth/AuthContext'
import { BrandMark } from '../components/AppLayout'
import { ErrorNotice } from '../components/Notice'

const SAMPLE_POSTING = [
  { label: 'Transfer, kira', debit: '4.500,00 ₺', credit: '' },
  { label: 'Transfer, kira', debit: '', credit: '4.500,00 ₺' },
]

export function LoginPage() {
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
            Her kuruşun iki tarafı var. Biri çıkarken diğeri girer, toplam hep sıfırdır.
          </Typography>
          <Box sx={{ mt: 4, borderTop: 2, borderColor: 'currentColor' }}>
            {SAMPLE_POSTING.map((row, index) => (
              <Box
                key={index}
                sx={{ display: 'grid', gridTemplateColumns: '1fr 110px 110px', gap: 2, py: 1.25, borderBottom: 1, borderColor: 'currentColor', typography: 'body2', opacity: 0.9 }}
              >
                <span>{row.label}</span>
                <Box component="span" sx={{ textAlign: 'right' }}>{row.debit && `−${row.debit}`}</Box>
                <Box component="span" sx={{ textAlign: 'right' }}>{row.credit && `+${row.credit}`}</Box>
              </Box>
            ))}
          </Box>
        </Box>
        <Typography variant="body2" sx={{ opacity: 0.8 }}>
          Bakiyeler, silinemeyen bir defterden hesaplanır.
        </Typography>
      </Box>
      <Box component="main" sx={{ display: 'grid', alignContent: 'center', p: { xs: 3, md: 7 }, bgcolor: 'background.paper' }}>
        <Typography variant="h5" component="h1">
          Giriş yap
        </Typography>
        <Typography variant="body2" sx={{ color: 'text.secondary', mt: 0.5 }}>
          Hesaplarınızı görmek ve işlem yapmak için oturum açın.
        </Typography>
        <form onSubmit={submit}>
          <Stack spacing={2.5} sx={{ mt: 3 }}>
            <TextField label="Kullanıcı adı" autoComplete="username" required value={username} onChange={(e) => setUsername(e.target.value)} />
            <TextField
              label="Şifre"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
            {error !== null && <ErrorNotice error={error} />}
            <Button type="submit" variant="contained" size="large" loading={submitting} disabled={!username || !password}>
              Giriş yap
            </Button>
          </Stack>
        </form>
      </Box>
    </Box>
  )
}
