import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Currency } from '../api/types'
import { daysAgoIso, formatDate, formatDateTime, formatMoney, maskedAccount, typeLabel } from '../lib/format'
import { ErrorNotice } from './Notice'
import { Pagination } from './Pagination'

const PAGE_SIZE = 50

/** A passbook page: carried-over balance, every ledger line with the running balance, and the closing balance. */
export function StatementView({ accountId, currency }: { accountId: number; currency: Currency }) {
  const [from, setFrom] = useState(daysAgoIso(29))
  const [to, setTo] = useState(daysAgoIso(0))
  const [page, setPage] = useState(0)

  const statement = useQuery({
    queryKey: ['statement', accountId, from, to, page],
    queryFn: () => api.statement(accountId, { from, to, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
    enabled: Boolean(from && to),
  })
  const data = statement.data
  const money = (value: string) => formatMoney(value, currency)

  return (
    <>
      <div className="filters">
        <div className="field">
          <label htmlFor="s-from">Başlangıç</label>
          <input id="s-from" type="date" value={from} max={to} onChange={(e) => { setFrom(e.target.value); setPage(0) }} />
        </div>
        <div className="field">
          <label htmlFor="s-to">Bitiş</label>
          <input id="s-to" type="date" value={to} min={from} onChange={(e) => { setTo(e.target.value); setPage(0) }} />
        </div>
      </div>
      <ErrorNotice error={statement.error} />
      {data && (
        <>
          <div className="stat-grid">
            <div className="stat"><div className="label">Devreden bakiye</div><div className="value">{money(data.openingBalance)}</div></div>
            <div className="stat"><div className="label">Toplam giren</div><div className="value">{money(data.totalCredits)}</div></div>
            <div className="stat"><div className="label">Toplam çıkan</div><div className="value">{money(data.totalDebits)}</div></div>
            <div className="stat"><div className="label">Kapanış bakiyesi</div><div className="value">{money(data.closingBalance)}</div></div>
          </div>
          <div className="table-scroll">
            <table className="passbook">
              <thead>
                <tr>
                  <th>Tarih</th>
                  <th>İşlem</th>
                  <th>Karşı hesap</th>
                  <th className="num ledger-column">Çıkan</th>
                  <th className="num">Giren</th>
                  <th className="num ledger-column">Bakiye</th>
                </tr>
              </thead>
              <tbody>
                {page === 0 && (
                  <tr className="carry">
                    <td>{formatDate(data.from)}</td>
                    <td colSpan={4}>Devreden bakiye</td>
                    <td className="num ledger-column">{money(data.openingBalance)}</td>
                  </tr>
                )}
                {data.lines.map((line) => (
                  <tr key={`${line.referenceNo}-${line.direction}`} className="static">
                    <td>{formatDateTime(line.createdAt)}</td>
                    <td>
                      <div>{line.description ?? typeLabel[line.type]}</div>
                      <div className="ref">{line.referenceNo}</div>
                    </td>
                    <td>{maskedAccount(line.counterpartyAccountNumber)}</td>
                    <td className="num out ledger-column">{line.direction === 'DEBIT' ? money(line.amount.replace('-', '')) : ''}</td>
                    <td className="num in">{line.direction === 'CREDIT' ? money(line.amount) : ''}</td>
                    <td className="num ledger-column">{money(line.balanceAfter)}</td>
                  </tr>
                ))}
                {(page + 1) * PAGE_SIZE >= data.entryCount && (
                  <tr className="carry">
                    <td>{formatDate(data.to)}</td>
                    <td colSpan={4}>
                      Kapanış bakiyesi
                      {data.failedAttempts > 0 && <span className="muted small">, dönemde {data.failedAttempts} başarısız deneme bakiyeyi etkilemedi</span>}
                    </td>
                    <td className="num ledger-column">{money(data.closingBalance)}</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <Pagination
            page={page}
            totalPages={Math.ceil(data.entryCount / PAGE_SIZE)}
            totalElements={data.entryCount}
            onChange={setPage}
          />
        </>
      )}
    </>
  )
}
