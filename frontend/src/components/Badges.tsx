import { Chip } from '@mui/material'
import { useTranslation } from 'react-i18next'
import SuccessIcon from '@material-symbols/svg-400/outlined/check_circle.svg?react'
import FailedIcon from '@material-symbols/svg-400/outlined/cancel.svg?react'
import PendingIcon from '@material-symbols/svg-400/outlined/schedule.svg?react'
import PassiveIcon from '@material-symbols/svg-400/outlined/block.svg?react'
import type { AccountStatus, TransactionStatus } from '../api/types'
import { Icon, type MaterialSymbol } from './Icon'

const STATUS_STYLE: Record<TransactionStatus, { color: 'success' | 'error' | 'warning'; icon: MaterialSymbol }> = {
  SUCCESS: { color: 'success', icon: SuccessIcon },
  FAILED: { color: 'error', icon: FailedIcon },
  PENDING: { color: 'warning', icon: PendingIcon },
}

export function StatusBadge({ status }: { status: TransactionStatus }) {
  const { t } = useTranslation()
  const style = STATUS_STYLE[status]
  return <Chip size="small" color={style.color} icon={<Icon symbol={style.icon} />} label={t(`transactionStatus.${status}`)} />
}

/** Passive is a state, not an error: a neutral tag with a block icon. */
export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  const { t } = useTranslation()
  const active = status === 'ACTIVE'
  return (
    <Chip
      size="small"
      color={active ? 'success' : 'default'}
      icon={<Icon symbol={active ? SuccessIcon : PassiveIcon} />}
      label={t(`accountStatus.${status}`)}
    />
  )
}
