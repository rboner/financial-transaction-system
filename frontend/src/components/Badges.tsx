import { Chip } from '@mui/material'
import { useTranslation } from 'react-i18next'
import type { AccountStatus, TransactionStatus } from '../api/types'

const STATUS_COLOR = { SUCCESS: 'success', FAILED: 'error', PENDING: 'warning' } as const

export function StatusBadge({ status }: { status: TransactionStatus }) {
  const { t } = useTranslation()
  return <Chip size="small" color={STATUS_COLOR[status]} label={t(`transactionStatus.${status}`)} />
}

export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  const { t } = useTranslation()
  return <Chip size="small" color={status === 'ACTIVE' ? 'success' : 'error'} label={t(`accountStatus.${status}`)} />
}
