import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { api } from '../api/endpoints'
import type { Currency, Period, Totals } from '../api/types'
import { useCurrentUser } from '../auth/AuthContext'
import { EmptyState, ErrorNotice } from '../components/Notice'
import { daysAgoIso, failureLabel, formatDate, formatMoney, todayIso, typeLabel } from '../lib/format'

const periodLabels: Record<Period, string> = { DAILY: 'Günlük', WEEKLY: 'Haftalık', MONTHLY: 'Aylık' }

export function ReportsPage() {
  const user = useCurrentUser()
  const isAdmin = user.role === 'ADMIN'
  const [from, setFrom] = useState(daysAgoIso(29))
  const [to, setTo] = useState(todayIso())
  const [period, setPeriod] = useState<Period>('DAILY')
  const [accountId, setAccountId] = useState<number | undefined>(undefined)

  const accounts = useQuery({
    queryKey: ['accounts', user.customerId],
    queryFn: () => api.accounts(user.customerId!),
    enabled: !isAdmin,
  })
  const selectedAccount = isAdmin ? accountId : accountId ?? accounts.data?.[0]?.id
  const ready = isAdmin || selectedAccount !== undefined
  const range = { accountId: selectedAccount, from, to }

  const summary = useQuery({ queryKey: ['summary', range], queryFn: () => api.summary(range), enabled: ready, placeholderData: keepPreviousData })
  const periodic = useQuery({
    queryKey: ['periodic', range, period],
    queryFn: () => api.periodic({ ...range, period }),
    enabled: ready,
    placeholderData: keepPreviousData,
  })
  const stats = useQuery({ queryKey: ['stats', range], queryFn: () => api.statusStatistics(range), enabled: ready, placeholderData: keepPreviousData })

  const currencies = summary.data?.totals.map((totals) => totals.currency) ?? []
  const [chartCurrency, setChartCurrency] = useState<Currency>('TRY')
  const shownCurrency = currencies.includes(chartCurrency) ? chartCurrency : currencies[0]
  const chartData = (periodic.data?.buckets ?? [])
    .filter((bucket) => bucket.totals.currency === shownCurrency)
    .map((bucket) => ({
      label: formatDate(bucket.periodStart),
      Giren: Number(bucket.totals.totalInflow),
      Çıkan: Number(bucket.totals.totalOutflow),
    }))

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Raporlar</h1>
          <p>{isAdmin ? 'Kurum genelinde para girişi, çıkışı ve işlem sonuçları.' : 'Hesabınızın para girişi, çıkışı ve işlem sonuçları.'}</p>
        </div>
      </header>

      <div className="stack">
        <div className="panel">
          <div className="filters" style={{ borderBottom: 0, borderRadius: 'var(--radius-panel)' }}>
            {!isAdmin && (
              <div className="field">
                <label htmlFor="r-account">Hesap</label>
                <select id="r-account" value={selectedAccount ?? ''} onChange={(e) => setAccountId(Number(e.target.value))}>
                  {accounts.data?.map((account) => (
                    <option key={account.id} value={account.id}>
                      {account.name} ({account.accountNumber})
                    </option>
                  ))}
                </select>
              </div>
            )}
            <div className="field">
              <label htmlFor="r-from">Başlangıç</label>
              <input id="r-from" type="date" value={from} max={to} onChange={(e) => setFrom(e.target.value)} />
            </div>
            <div className="field">
              <label htmlFor="r-to">Bitiş</label>
              <input id="r-to" type="date" value={to} min={from} onChange={(e) => setTo(e.target.value)} />
            </div>
            <div className="field">
              <label htmlFor="r-period">Kırılım</label>
              <select id="r-period" value={period} onChange={(e) => setPeriod(e.target.value as Period)}>
                {Object.entries(periodLabels).map(([value, label]) => (
                  <option key={value} value={value}>{label}</option>
                ))}
              </select>
            </div>
          </div>
        </div>

        {!isAdmin && accounts.data?.length === 0 && (
          <div className="panel"><EmptyState title="Rapor için önce bir hesap açın" /></div>
        )}
        <ErrorNotice error={summary.error ?? periodic.error ?? stats.error} />

        {summary.data && (
          <div className="panel">
            <div className="panel-header">
              <h2>Toplam para girişi ve çıkışı</h2>
              <span className="muted small">{formatDate(from)} ile {formatDate(to)} arası</span>
            </div>
            {summary.data.totals.length === 0 ? (
              <EmptyState title="Bu tarihlerde işlem yok" />
            ) : (
              summary.data.totals.map((totals) => <TotalsRow key={totals.currency} totals={totals} isAdmin={isAdmin} />)
            )}
          </div>
        )}

        {periodic.data && chartData.length > 0 && (
          <div className="panel">
            <div className="panel-header">
              <h2>{periodLabels[period]} hareketler</h2>
              {currencies.length > 1 && (
                <div className="button-row" role="group" aria-label="Para birimi">
                  {currencies.map((currency) => (
                    <button
                      key={currency}
                      type="button"
                      className={currency === shownCurrency ? 'button small' : 'button secondary small'}
                      onClick={() => setChartCurrency(currency)}
                    >
                      {currency}
                    </button>
                  ))}
                </div>
              )}
            </div>
            <div className="chart">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartData} barGap={2} maxBarSize={44}>
                  <CartesianGrid vertical={false} stroke="#d6ddd9" />
                  <XAxis dataKey="label" tickLine={false} axisLine={false} fontSize={12} />
                  <YAxis tickLine={false} axisLine={false} fontSize={12} width={80}
                    tickFormatter={(value: number) => new Intl.NumberFormat('tr-TR', { notation: 'compact' }).format(value)} />
                  <Tooltip formatter={(value) => formatMoney(String(value), shownCurrency!)} cursor={{ fill: '#eef1ee' }} />
                  <Legend iconType="square" />
                  <Bar dataKey="Giren" fill="#1d7549" radius={[3, 3, 0, 0]} />
                  <Bar dataKey="Çıkan" fill="#a8342a" radius={[3, 3, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
        )}

        {stats.data && stats.data.total > 0 && (
          <div className="panel">
            <div className="panel-header">
              <h2>Başarılı ve başarısız işlemler</h2>
              <span className="muted small">Başarı oranı %{(Number(stats.data.successRate) * 100).toFixed(1)}</span>
            </div>
            <div className="panel-body">
              <div className="rate-bar" aria-hidden="true">
                <span style={{ width: `${Number(stats.data.successRate) * 100}%` }} />
              </div>
            </div>
            <div className="table-scroll">
              <table className="passbook">
                <thead>
                  <tr>
                    <th>İşlem türü</th>
                    <th className="num">Toplam</th>
                    <th className="num">Başarılı</th>
                    <th className="num">Başarısız</th>
                    <th className="num">Beklemede</th>
                    <th className="num">Başarı oranı</th>
                  </tr>
                </thead>
                <tbody>
                  {stats.data.byType.map((row) => (
                    <tr key={row.type} className="static">
                      <td>{typeLabel[row.type]}</td>
                      <td className="num">{row.total}</td>
                      <td className="num in">{row.success}</td>
                      <td className="num out">{row.failed}</td>
                      <td className="num">{row.pending}</td>
                      <td className="num">%{(Number(row.successRate) * 100).toFixed(1)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {stats.data.failureReasons.length > 0 && (
              <div className="panel-body">
                <h3>Başarısızlık nedenleri</h3>
                <ul className="small" style={{ margin: '0.5rem 0 0', paddingLeft: '1.25rem' }}>
                  {stats.data.failureReasons.map((reason) => (
                    <li key={reason.code}>
                      {failureLabel[reason.code] ?? reason.code}: {reason.count}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  )
}

function TotalsRow({ totals, isAdmin }: { totals: Totals; isAdmin: boolean }) {
  const money = (value: string) => formatMoney(value, totals.currency)
  return (
    <div className="stat-grid">
      <div className="stat">
        <div className="label">{isAdmin ? 'Yatırılan' : 'Giren'} ({totals.currency})</div>
        <div className="value" style={{ color: 'var(--credit)' }}>{money(totals.totalInflow)}</div>
      </div>
      <div className="stat">
        <div className="label">{isAdmin ? 'Çekilen' : 'Çıkan'}</div>
        <div className="value" style={{ color: 'var(--debit)' }}>{money(totals.totalOutflow)}</div>
      </div>
      <div className="stat">
        <div className="label">Net</div>
        <div className="value">{money(totals.net)}</div>
      </div>
      <div className="stat">
        <div className="label">Transfer hacmi</div>
        <div className="value">{money(totals.transferVolume)}</div>
      </div>
      <div className="stat">
        <div className="label">İşlem sayısı</div>
        <div className="value">
          {totals.transactionCount}
          <span className="muted small" style={{ fontWeight: 500 }}> ({totals.failedCount} başarısız)</span>
        </div>
      </div>
    </div>
  )
}
