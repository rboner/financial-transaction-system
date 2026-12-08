import { useState, type FormEvent } from 'react'
import { useAuth } from '../auth/AuthContext'
import { BrandMark } from '../components/AppLayout'
import { ErrorNotice } from '../components/Notice'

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
    <div className="login">
      <section className="login-aside" aria-hidden="true">
        <div className="brand">
          <BrandMark />
          Hesap Defteri
        </div>
        <div>
          <p className="statement">Her kuruşun iki tarafı var. Biri çıkarken diğeri girer, toplam hep sıfırdır.</p>
          <div className="login-ledger">
            <div>
              <span>Transfer, kira</span>
              <span className="minus">−4.500,00 ₺</span>
              <span />
            </div>
            <div>
              <span>Transfer, kira</span>
              <span />
              <span className="plus">+4.500,00 ₺</span>
            </div>
          </div>
        </div>
        <p className="small">Bakiyeler, silinemeyen bir defterden hesaplanır.</p>
      </section>
      <main className="login-main">
        <h1>Giriş yap</h1>
        <p className="muted">Hesaplarınızı görmek ve işlem yapmak için oturum açın.</p>
        <form onSubmit={submit}>
          <div className="field">
            <label htmlFor="username">Kullanıcı adı</label>
            <input id="username" autoComplete="username" required value={username} onChange={(e) => setUsername(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="password">Şifre</label>
            <input
              id="password"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>
          <ErrorNotice error={error} />
          <button type="submit" className="button" disabled={submitting || !username || !password}>
            {submitting ? 'Giriş yapılıyor…' : 'Giriş yap'}
          </button>
        </form>
      </main>
    </div>
  )
}
