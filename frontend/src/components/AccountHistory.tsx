import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api, type HistoryFilters } from '../api/endpoints'
import type { Currency } from '../api/types'
import { parseAmount } from '../lib/amount'
import { failureLabel, formatDateTime, formatMoney, maskedAccount, typeLabel } from '../lib/format'
import { StatusBadge } from './Badges'
import { EmptyState, ErrorNotice } from './Notice'
import { Pagination } from './Pagination'
import { TransactionDrawer } from './TransactionDrawer'

const initialFilters: HistoryFilters = {
  from: '', to: '', type: '', status: '', minAmount: '', maxAmount: '',
  page: 0, size: 20, sort: 'createdAt', direction: 'DESC',
}

export function AccountHistory({ accountId, currency }: { accountId: number; currency: Currency }) {
  const [filters, setFilters] = useState(initialFilters)
  const [selected, setSelected] = useState<string | null>(null)

  const query = {
    ...filters,
    minAmount: filters.minAmount ? parseAmount(filters.minAmount) ?? undefined : undefined,
    maxAmount: filters.maxAmount ? parseAmount(filters.maxAmount) ?? undefined : undefined,
  }
  const history = useQuery({
    queryKey: ['history', accountId, query],
    queryFn: () => api.accountHistory(accountId, query),
    placeholderData: keepPreviousData,
  })

  function update<K extends keyof HistoryFilters>(key: K, value: HistoryFilters[K]) {
    setFilters((current) => ({ ...current, [key]: value, page: key === 'page' ? (value as number) : 0 }))
  }

  const rows = history.data?.content ?? []
  const filtered = JSON.stringify({ ...filters, page: 0 }) !== JSON.stringify(initialFilters)

  return (
    <>
      <div className="filters">
        <div className="field">
          <label htmlFor="h-from">Başlangıç</label>
          <input id="h-from" type="date" value={filters.from} onChange={(e) => update('from', e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="h-to">Bitiş</label>
          <input id="h-to" type="date" value={filters.to} onChange={(e) => update('to', e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="h-type">İşlem türü</label>
          <select id="h-type" value={filters.type} onChange={(e) => update('type', e.target.value as HistoryFilters['type'])}>
            <option value="">Tümü</option>
            <option value="DEPOSIT">Para yatırma</option>
            <option value="WITHDRAWAL">Para çekme</option>
            <option value="TRANSFER">Transfer</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="h-status">Durum</label>
          <select id="h-status" value={filters.status} onChange={(e) => update('status', e.target.value as HistoryFilters['status'])}>
            <option value="">Tümü</option>
            <option value="SUCCESS">Başarılı</option>
            <option value="FAILED">Başarısız</option>
            <option value="PENDING">Beklemede</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="h-min">En az tutar</label>
          <input id="h-min" inputMode="decimal" value={filters.minAmount} onChange={(e) => update('minAmount', e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="h-max">En çok tutar</label>
          <input id="h-max" inputMode="decimal" value={filters.maxAmount} onChange={(e) => update('maxAmount', e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="h-sort">Sıralama</label>
          <select
            id="h-sort"
            value={`${filters.sort}:${filters.direction}`}
            onChange={(e) => {
              const [sort, direction] = e.target.value.split(':') as [HistoryFilters['sort'], HistoryFilters['direction']]
              setFilters((current) => ({ ...current, sort, direction, page: 0 }))
            }}
          >
            <option value="createdAt:DESC">En yeni önce</option>
            <option value="createdAt:ASC">En eski önce</option>
            <option value="amount:DESC">Tutar, büyükten küçüğe</option>
            <option value="amount:ASC">Tutar, küçükten büyüğe</option>
          </select>
        </div>
      </div>

      <ErrorNotice error={history.error} />
      {history.isSuccess && rows.length === 0 ? (
        <EmptyState title={filtered ? 'Bu filtrelere uyan işlem yok' : 'Henüz işlem yok'}>
          {filtered ? (
            <button type="button" className="button secondary small" onClick={() => setFilters(initialFilters)}>
              Filtreleri temizle
            </button>
          ) : (
            'İlk işlemi yukarıdaki butonlarla başlatabilirsiniz.'
          )}
        </EmptyState>
      ) : (
        <div className="table-scroll">
          <table className="passbook">
            <thead>
              <tr>
                <th>Tarih</th>
                <th>İşlem</th>
                <th>Karşı hesap</th>
                <th className="num ledger-column">Çıkan</th>
                <th className="num">Giren</th>
                <th>Durum</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr
                  key={row.id}
                  className={row.status === 'FAILED' ? 'failed' : undefined}
                  tabIndex={0}
                  onClick={() => setSelected(row.id)}
                  onKeyDown={(e) => e.key === 'Enter' && setSelected(row.id)}
                >
                  <td>{formatDateTime(row.createdAt)}</td>
                  <td>
                    <div>{row.description ?? typeLabel[row.type]}</div>
                    <div className="ref">
                      {row.referenceNo}
                      {row.failureCode && `, ${failureLabel[row.failureCode] ?? row.failureCode}`}
                    </div>
                  </td>
                  <td>{maskedAccount(row.counterpartyAccountNumber)}</td>
                  <td className="num out ledger-column">{row.direction === 'OUT' ? formatMoney(row.amount, currency) : ''}</td>
                  <td className="num in">{row.direction === 'IN' ? formatMoney(row.amount, currency) : ''}</td>
                  <td>
                    <StatusBadge status={row.status} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {history.data && (
        <Pagination
          page={history.data.page}
          totalPages={history.data.totalPages}
          totalElements={history.data.totalElements}
          onChange={(page) => update('page', page)}
        />
      )}
      <TransactionDrawer transactionId={selected} onClose={() => setSelected(null)} />
    </>
  )
}
