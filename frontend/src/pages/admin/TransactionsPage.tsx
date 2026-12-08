import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api, type HistoryFilters } from '../../api/endpoints'
import { StatusBadge } from '../../components/Badges'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { Pagination } from '../../components/Pagination'
import { TransactionDrawer } from '../../components/TransactionDrawer'
import { parseAmount } from '../../lib/amount'
import { formatDateTime, formatMoney, typeLabel } from '../../lib/format'

const initial: HistoryFilters = {
  from: '', to: '', type: '', status: '', minAmount: '', maxAmount: '',
  page: 0, size: 25, sort: 'createdAt', direction: 'DESC',
}

export function TransactionsPage() {
  const [filters, setFilters] = useState(initial)
  const [selected, setSelected] = useState<string | null>(null)
  const query = {
    ...filters,
    minAmount: filters.minAmount ? parseAmount(filters.minAmount) ?? undefined : undefined,
    maxAmount: filters.maxAmount ? parseAmount(filters.maxAmount) ?? undefined : undefined,
  }
  const transactions = useQuery({
    queryKey: ['transactions', query],
    queryFn: () => api.transactions(query),
    placeholderData: keepPreviousData,
  })
  const set = <K extends keyof HistoryFilters>(key: K, value: HistoryFilters[K]) =>
    setFilters((current) => ({ ...current, [key]: value, page: key === 'page' ? (value as number) : 0 }))
  const rows = transactions.data?.content ?? []

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Tüm işlemler</h1>
          <p>Kurumdaki her para hareketi, başarısız denemeler dahil.</p>
        </div>
      </header>
      <div className="panel">
        <div className="filters">
          <div className="field"><label htmlFor="t-from">Başlangıç</label>
            <input id="t-from" type="date" value={filters.from} onChange={(e) => set('from', e.target.value)} /></div>
          <div className="field"><label htmlFor="t-to">Bitiş</label>
            <input id="t-to" type="date" value={filters.to} onChange={(e) => set('to', e.target.value)} /></div>
          <div className="field"><label htmlFor="t-type">İşlem türü</label>
            <select id="t-type" value={filters.type} onChange={(e) => set('type', e.target.value as HistoryFilters['type'])}>
              <option value="">Tümü</option><option value="DEPOSIT">Para yatırma</option>
              <option value="WITHDRAWAL">Para çekme</option><option value="TRANSFER">Transfer</option>
            </select></div>
          <div className="field"><label htmlFor="t-status">Durum</label>
            <select id="t-status" value={filters.status} onChange={(e) => set('status', e.target.value as HistoryFilters['status'])}>
              <option value="">Tümü</option><option value="SUCCESS">Başarılı</option>
              <option value="FAILED">Başarısız</option><option value="PENDING">Beklemede</option>
            </select></div>
          <div className="field"><label htmlFor="t-min">En az tutar</label>
            <input id="t-min" inputMode="decimal" value={filters.minAmount} onChange={(e) => set('minAmount', e.target.value)} /></div>
          <div className="field"><label htmlFor="t-max">En çok tutar</label>
            <input id="t-max" inputMode="decimal" value={filters.maxAmount} onChange={(e) => set('maxAmount', e.target.value)} /></div>
        </div>
        <ErrorNotice error={transactions.error} />
        {transactions.isSuccess && rows.length === 0 ? (
          <EmptyState title="Bu filtrelere uyan işlem yok" />
        ) : (
          <div className="table-scroll">
            <table className="passbook">
              <thead>
                <tr>
                  <th>Tarih</th><th>İşlem no</th><th>Tür</th><th>Gönderen</th><th>Alıcı</th>
                  <th className="num">Tutar</th><th>Durum</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((tx) => (
                  <tr key={tx.id} className={tx.status === 'FAILED' ? 'failed' : undefined} tabIndex={0}
                    onClick={() => setSelected(tx.id)} onKeyDown={(e) => e.key === 'Enter' && setSelected(tx.id)}>
                    <td>{formatDateTime(tx.createdAt)}</td>
                    <td className="ref">{tx.referenceNo}</td>
                    <td>{typeLabel[tx.type]}</td>
                    <td>{tx.type === 'DEPOSIT' ? 'Kasa' : tx.sourceAccountNumber}</td>
                    <td>{tx.type === 'WITHDRAWAL' ? 'Kasa' : tx.targetAccountNumber}</td>
                    <td className="num">{formatMoney(tx.amount, tx.currency)}</td>
                    <td><StatusBadge status={tx.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {transactions.data && (
          <Pagination page={transactions.data.page} totalPages={transactions.data.totalPages}
            totalElements={transactions.data.totalElements} onChange={(page) => set('page', page)} />
        )}
      </div>
      <TransactionDrawer transactionId={selected} onClose={() => setSelected(null)} />
    </div>
  )
}
