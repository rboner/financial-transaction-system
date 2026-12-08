import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Account, Currency } from '../api/types'
import { formatMoney } from '../lib/format'
import { AccountStatusBadge } from './Badges'
import { Dialog } from './Dialog'
import { EmptyState, ErrorNotice } from './Notice'

export function AccountList({ accounts }: { accounts: Account[] }) {
  if (accounts.length === 0) {
    return (
      <div className="panel">
        <EmptyState title="Henüz hesap yok">Para yatırmak ve transfer yapmak için bir hesap açın.</EmptyState>
      </div>
    )
  }
  return (
    <div className="account-list">
      {accounts.map((account) => (
        <Link key={account.id} to={`/hesaplar/${account.id}`} className="account-row">
          <div>
            <div className="name">
              {account.name} {account.status === 'PASSIVE' && <AccountStatusBadge status={account.status} />}
            </div>
            <div className="number">{account.accountNumber}</div>
          </div>
          <div className="balance">{formatMoney(account.balance, account.currency)}</div>
        </Link>
      ))}
    </div>
  )
}

export function OpenAccountButton({ customerId }: { customerId: number }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [currency, setCurrency] = useState<Currency>('TRY')
  const [name, setName] = useState('')
  const mutation = useMutation({
    mutationFn: () => api.openAccount(customerId, currency, name.trim() || undefined),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['accounts', customerId] })
      setOpen(false)
      setName('')
    },
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <>
      <button type="button" className="button" onClick={() => { mutation.reset(); setOpen(true) }}>
        Hesap aç
      </button>
      <Dialog open={open} title="Yeni hesap" onClose={() => setOpen(false)}>
        <form onSubmit={submit} className="stack">
          <div className="field">
            <label htmlFor="currency">Para birimi</label>
            <select id="currency" value={currency} onChange={(e) => setCurrency(e.target.value as Currency)}>
              <option value="TRY">Türk lirası (TRY)</option>
              <option value="USD">ABD doları (USD)</option>
              <option value="EUR">Euro (EUR)</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="account-name">Hesap adı (isteğe bağlı)</label>
            <input id="account-name" maxLength={100} placeholder="Örnek: Birikim" value={name} onChange={(e) => setName(e.target.value)} />
          </div>
          <ErrorNotice error={mutation.error} />
          <div className="button-row">
            <button type="submit" className="button" disabled={mutation.isPending}>
              Hesabı aç
            </button>
            <button type="button" className="button secondary" onClick={() => setOpen(false)}>
              Vazgeç
            </button>
          </div>
        </form>
      </Dialog>
    </>
  )
}
