import { Chip } from '@mui/material'
import type { AccountStatus, TransactionStatus } from '../api/types'
import { statusLabel } from '../lib/format'

const STATUS_COLOR = { SUCCESS: 'success', FAILED: 'error', PENDING: 'warning' } as const

export function StatusBadge({ status }: { status: TransactionStatus }) {
  return <Chip size="small" color={STATUS_COLOR[status]} label={statusLabel[status]} />
}

export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  return <Chip size="small" color={status === 'ACTIVE' ? 'success' : 'error'} label={status === 'ACTIVE' ? 'Aktif' : 'Pasif'} />
}
