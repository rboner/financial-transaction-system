import { useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Currency, LedgerEntry, Transaction } from '../api/types'
import { failureLabel, formatDateTime, formatMoney, typeLabel } from '../lib/format'
import { StatusBadge } from './Badges'
import { Dialog } from './Dialog'
import { ErrorNotice } from './Notice'

interface TransactionDrawerProps {
  transactionId: string | null
  onClose: () => void
}

export function TransactionDrawer({ transactionId, onClose }: TransactionDrawerProps) {
  const detail = useQuery({
    queryKey: ['transaction', transactionId],
    queryFn: () => api.transaction(transactionId!),
    enabled: transactionId !== null,
  })
  const tx = detail.data?.transaction

  return (
    <Dialog open={transactionId !== null} title="İşlem detayı" onClose={onClose} variant="drawer">
      <ErrorNotice error={detail.error} />
      {detail.isPending && <p className="muted">Yükleniyor…</p>}
      {tx && (
        <>
          <dl className="detail-list">
            <dt>İşlem no</dt>
            <dd>{tx.referenceNo}</dd>
            <dt>Tür</dt>
            <dd>{typeLabel[tx.type]}</dd>
            <dt>Durum</dt>
            <dd>
              <StatusBadge status={tx.status} />
            </dd>
            <dt>Tutar</dt>
            <dd>{formatMoney(tx.amount, tx.currency)}</dd>
            <dt>Gönderen</dt>
            <dd>{tx.type === 'DEPOSIT' ? 'Kasa (para yatırma)' : tx.sourceAccountNumber}</dd>
            <dt>Alıcı</dt>
            <dd>{tx.type === 'WITHDRAWAL' ? 'Kasa (para çekme)' : tx.targetAccountNumber}</dd>
            {tx.description && (
              <>
                <dt>Açıklama</dt>
                <dd>{tx.description}</dd>
              </>
            )}
            <dt>Oluşturulma</dt>
            <dd>{formatDateTime(tx.createdAt)}</dd>
            {tx.completedAt && (
              <>
                <dt>Sonuçlanma</dt>
                <dd>{formatDateTime(tx.completedAt)}</dd>
              </>
            )}
            {tx.failureCode && (
              <>
                <dt>Neden</dt>
                <dd>{failureLabel[tx.failureCode] ?? tx.failureReason}</dd>
              </>
            )}
          </dl>

          <h3>Defter kaydı</h3>
          {tx.status === 'SUCCESS' ? (
            <TAccount entries={detail.data?.entries ?? []} transaction={tx} />
          ) : (
            <p className="muted small">
              {tx.status === 'FAILED'
                ? 'İşlem başarısız olduğu için deftere kayıt yazılmadı ve bakiye değişmedi.'
                : 'İşlem henüz sonuçlanmadı.'}
            </p>
          )}
        </>
      )}
    </Dialog>
  )
}

function TAccount({ entries, transaction }: { entries: LedgerEntry[]; transaction: Transaction }) {
  const currency = transaction.currency
  const debit = entries.find((entry) => entry.direction === 'DEBIT')
  const credit = entries.find((entry) => entry.direction === 'CREDIT')

  return (
    <div className="t-account" aria-label="Çift taraflı kayıt">
      <div className="t-account-head">
        <div>Borç (çıkan)</div>
        <div>Alacak (giren)</div>
      </div>
      <div className="t-account-body">
        <div>
          <Side entry={debit} kind="debit" fallbackAccount={transaction.sourceAccountNumber} amount={transaction.amount} currency={currency} />
        </div>
        <div>
          <Side entry={credit} kind="credit" fallbackAccount={transaction.targetAccountNumber} amount={transaction.amount} currency={currency} />
        </div>
      </div>
      <div className="t-account-total">
        <span>İki tarafın toplamı eşit</span>
        <span>{formatMoney(transaction.amount, currency)}</span>
      </div>
    </div>
  )
}

interface SideProps {
  entry: LedgerEntry | undefined
  kind: 'debit' | 'credit'
  fallbackAccount: string
  amount: string
  currency: Currency
}

/** A customer sees only their own entries; the other side is shown by account number without its balance. */
function Side({ entry, kind, fallbackAccount, amount, currency }: SideProps) {
  const accountNumber = entry?.accountNumber ?? fallbackAccount
  const name = accountNumber.startsWith('SYS-') ? 'Kasa hesabı' : accountNumber
  return (
    <div className={`t-entry ${kind}`}>
      <span className="t-amount">{formatMoney(amount, currency)}</span>
      <span className="t-account-name">{name}</span>
      {entry?.balanceAfter ? (
        <span className="t-account-name">
          {kind === 'debit' ? 'Kalan' : 'Yeni'} bakiye {formatMoney(entry.balanceAfter, currency)}
        </span>
      ) : (
        !entry && <span className="t-account-name">Karşı hesap</span>
      )}
    </div>
  )
}
