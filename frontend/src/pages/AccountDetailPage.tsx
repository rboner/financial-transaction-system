import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountHistory } from '../components/AccountHistory'
import { AccountStatusBadge } from '../components/Badges'
import { MovementDialog, type MovementMode } from '../components/MovementDialog'
import { ErrorNotice } from '../components/Notice'
import { StatementView } from '../components/StatementView'
import { formatDate, formatMoney } from '../lib/format'

type Tab = 'history' | 'statement'

export function AccountDetailPage() {
  const accountId = Number(useParams().accountId)
  const user = useCurrentUser()
  const queryClient = useQueryClient()
  const [tab, setTab] = useState<Tab>('history')
  const [movement, setMovement] = useState<{ mode: MovementMode; attempt: number } | null>(null)

  const account = useQuery({ queryKey: ['account', accountId], queryFn: () => api.account(accountId) })
  const statusChange = useMutation({
    mutationFn: (status: 'ACTIVE' | 'PASSIVE') => api.changeAccountStatus(accountId, status),
    onSuccess: (updated) => {
      queryClient.setQueryData(['account', accountId], updated)
      queryClient.invalidateQueries({ queryKey: ['accounts', updated.customerId] })
    },
  })

  if (account.error) {
    return (
      <div className="page">
        <ErrorNotice error={account.error} />
      </div>
    )
  }
  if (!account.data) return <div className="page muted">Yükleniyor…</div>

  const data = account.data
  const isAdmin = user.role === 'ADMIN'
  const active = data.status === 'ACTIVE'
  const open = (mode: MovementMode) => setMovement((current) => ({ mode, attempt: (current?.attempt ?? 0) + 1 }))

  return (
    <div className="page">
      <Link className="back-link" to={isAdmin ? `/musteriler/${data.customerId}` : '/hesaplar'}>
        {isAdmin ? 'Müşteriye dön' : 'Hesaplarım'}
      </Link>
      <div className="panel">
        <div className="balance-hero">
          <div>
            <h1>{data.name}</h1>
            <p className="caption">Kullanılabilir bakiye</p>
            <div className="figure">{formatMoney(data.balance, data.currency)}</div>
          </div>
          <div className="button-row">
            <button type="button" className="button" disabled={!active} onClick={() => open('transfer')}>
              Para gönder
            </button>
            <button type="button" className="button secondary" disabled={!active} onClick={() => open('deposit')}>
              Para yatır
            </button>
            <button type="button" className="button secondary" disabled={!active} onClick={() => open('withdraw')}>
              Para çek
            </button>
          </div>
        </div>
        <div className="meta-row">
          <span>Hesap no <strong>{data.accountNumber}</strong></span>
          <span>Para birimi <strong>{data.currency}</strong></span>
          <span>Açılış <strong>{formatDate(data.createdAt.slice(0, 10))}</strong></span>
          <span>
            Durum <AccountStatusBadge status={data.status} />
          </span>
          {isAdmin && (
            <button
              type="button"
              className={active ? 'button danger small' : 'button secondary small'}
              disabled={statusChange.isPending}
              onClick={() => statusChange.mutate(active ? 'PASSIVE' : 'ACTIVE')}
            >
              {active ? 'Pasife al' : 'Aktifleştir'}
            </button>
          )}
        </div>
        {!active && (
          <div className="panel-body">
            <div className="notice info">Hesap pasif. Para hareketi yapılamaz, geçmiş görüntülenebilir.</div>
          </div>
        )}
        <ErrorNotice error={statusChange.error} />
      </div>

      <div className="panel" style={{ marginTop: '1.5rem' }}>
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'history'} onClick={() => setTab('history')}>
            İşlem geçmişi
          </button>
          <button type="button" role="tab" aria-selected={tab === 'statement'} onClick={() => setTab('statement')}>
            Hesap ekstresi
          </button>
        </div>
        {tab === 'history' ? (
          <AccountHistory accountId={accountId} currency={data.currency} />
        ) : (
          <StatementView accountId={accountId} currency={data.currency} />
        )}
      </div>

      {movement && (
        <MovementDialog
          key={movement.attempt}
          mode={movement.mode}
          account={data}
          onClose={() => setMovement(null)}
        />
      )}
    </div>
  )
}
