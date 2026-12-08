import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/endpoints'
import { ErrorNotice } from '../../components/Notice'
import { formatDateTime, formatMoney } from '../../lib/format'

export function ReconciliationPage() {
  const report = useQuery({ queryKey: ['reconciliation'], queryFn: api.reconciliation, staleTime: 0 })
  const data = report.data

  const checks = data
    ? [
        {
          ok: data.balanceMismatches.length === 0,
          title: 'Hesap bakiyeleri defterle aynı',
          detail: data.balanceMismatches.length === 0
            ? 'Her müşteri hesabının bakiyesi, defter kayıtlarının toplamına eşit.'
            : data.balanceMismatches.map((m) => `${m.accountNumber}: bakiye ${m.storedBalance}, defter ${m.ledgerBalance}`).join('; '),
        },
        {
          ok: data.unbalancedTransactions.length === 0,
          title: 'Her başarılı işlemin iki tarafı eşit',
          detail: data.unbalancedTransactions.length === 0
            ? 'Başarılı her işlemde bir borç ve bir alacak kaydı var, toplamları sıfır.'
            : data.unbalancedTransactions.map((t) => t.referenceNo).join(', '),
        },
        {
          ok: data.unexpectedPostings.length === 0,
          title: 'Başarısız işlemler bakiyeye dokunmamış',
          detail: data.unexpectedPostings.length === 0
            ? 'Başarısız veya bekleyen hiçbir işlemin defter kaydı yok.'
            : data.unexpectedPostings.map((t) => t.referenceNo).join(', '),
        },
        {
          ok: data.stalePendingTransactions === 0,
          title: 'Takılı kalan işlem yok',
          detail: data.stalePendingTransactions === 0
            ? 'Zaman aşımını geçen bekleyen işlem bulunmuyor.'
            : `${data.stalePendingTransactions} işlem zaman aşımını geçti, otomatik olarak kapatılacak.`,
        },
      ]
    : []

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Mutabakat</h1>
          <p>Defterin kendi içinde tutarlı olduğunu doğrular. Her gece 03.00'te otomatik çalışır.</p>
        </div>
        <button type="button" className="button secondary" disabled={report.isFetching} onClick={() => report.refetch()}>
          {report.isFetching ? 'Kontrol ediliyor…' : 'Yeniden kontrol et'}
        </button>
      </header>
      <ErrorNotice error={report.error} />
      {data && (
        <div className="stack">
          <div className={data.consistent ? 'notice success' : 'notice error'} role="status">
            {data.consistent ? 'Defter tutarlı.' : 'Tutarsızlık bulundu, ayrıntılar aşağıda.'} Son kontrol {formatDateTime(data.checkedAt)}.
          </div>
          <div className="panel">
            <ul className="check-list">
              {checks.map((check) => (
                <li key={check.title} className={check.ok ? 'ok' : 'bad'}>
                  <span className="mark" aria-label={check.ok ? 'Geçti' : 'Kaldı'}>{check.ok ? '✓' : '✕'}</span>
                  <div>
                    <strong>{check.title}</strong>
                    <div className="muted small">{check.detail}</div>
                  </div>
                  <span />
                </li>
              ))}
            </ul>
          </div>
          <div className="panel">
            <div className="panel-header"><h2>Para birimi pozisyonları</h2></div>
            <div className="table-scroll">
              <table className="passbook">
                <thead>
                  <tr>
                    <th>Para birimi</th>
                    <th className="num">Müşteri bakiyeleri</th>
                    <th className="num">Kasa hesabı</th>
                    <th className="num">Defter toplamı</th>
                  </tr>
                </thead>
                <tbody>
                  {data.currencyPositions.map((position) => (
                    <tr key={position.currency} className="static">
                      <td>{position.currency}</td>
                      <td className="num">{formatMoney(position.customerBalances, position.currency)}</td>
                      <td className="num">{formatMoney(position.cashAccountBalance, position.currency)}</td>
                      <td className={Number(position.ledgerSum) === 0 ? 'num in' : 'num out'}>
                        {formatMoney(position.ledgerSum, position.currency)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="panel-body muted small">
              Müşterilere yatırılan her lira kasa hesabından çıkmış görünür. Bu yüzden iki sütunun toplamı sıfır olmalı.
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
