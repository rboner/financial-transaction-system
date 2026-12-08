import type { AccountStatus, TransactionStatus } from '../api/types'
import { statusLabel } from '../lib/format'

export function StatusBadge({ status }: { status: TransactionStatus }) {
  return <span className={`badge ${status.toLowerCase()}`}>{statusLabel[status]}</span>
}

export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  return <span className={`badge ${status.toLowerCase()}`}>{status === 'ACTIVE' ? 'Aktif' : 'Pasif'}</span>
}
