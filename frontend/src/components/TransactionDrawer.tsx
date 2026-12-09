import { Alert, Box, Divider, Drawer, IconButton, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import CloseIcon from '@material-symbols/svg-400/rounded/close.svg?react'
import { api } from '../api/endpoints'
import type { Currency, LedgerEntry, Transaction } from '../api/types'
import { failureLabel, formatDateTime, formatMoney, sourceIsCash, targetIsCash, typeLabel } from '../lib/format'
import { StatusBadge } from './Badges'
import { Icon } from './Icon'
import { ErrorNotice, LoadingState } from './Notice'

interface TransactionDrawerProps {
  transactionId: string | null
  onClose: () => void
}

export function TransactionDrawer({ transactionId, onClose }: TransactionDrawerProps) {
  const { t } = useTranslation(['transactions', 'common'])
  const detail = useQuery({
    queryKey: ['transaction', transactionId],
    queryFn: () => api.transaction(transactionId!),
    enabled: transactionId !== null,
  })
  const tx = detail.data?.transaction

  return (
    <Drawer anchor="right" open={transactionId !== null} onClose={onClose} slotProps={{ paper: { 'aria-label': t('drawer.title') } }}>
      <Box sx={{ width: { xs: '100vw', sm: 480 }, p: 3 }}>
        <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', mb: 2 }}>
          <Typography variant="h6" component="h2">
            {t('drawer.title')}
          </Typography>
          <IconButton aria-label={t('common:actions.close')} onClick={onClose}>
            <Icon symbol={CloseIcon} />
          </IconButton>
        </Box>
        <ErrorNotice error={detail.error} />
        {detail.isPending && <LoadingState />}
        {tx && (
          <Stack spacing={3}>
            <DetailList transaction={tx} />
            <Box>
              <Typography variant="subtitle2" sx={{ mb: 1 }}>
                {t('drawer.ledgerEntry')}
              </Typography>
              {tx.status === 'SUCCESS' ? (
                <TAccount entries={detail.data?.entries ?? []} transaction={tx} />
              ) : (
                <Alert severity={tx.status === 'FAILED' ? 'warning' : 'info'}>
                  {tx.status === 'FAILED' ? t('drawer.failedNotRecorded') : t('drawer.notCompleted')}
                </Alert>
              )}
            </Box>
          </Stack>
        )}
      </Box>
    </Drawer>
  )
}

function DetailList({ transaction: tx }: { transaction: Transaction }) {
  const { t } = useTranslation(['transactions', 'common'])
  const rows: [string, React.ReactNode][] = [
    [t('fields.referenceNo'), tx.referenceNo],
    [t('common:fields.type'), typeLabel(tx.type)],
    [t('common:fields.status'), <StatusBadge key="status" status={tx.status} />],
    [t('common:fields.amount'), formatMoney(tx.amount, tx.currency)],
    [t('fields.sender'), sourceIsCash(tx.type) ? t('drawer.cashDeposit') : tx.sourceAccountNumber],
    [t('fields.recipient'), targetIsCash(tx.type) ? t('drawer.cashWithdrawal') : tx.targetAccountNumber],
    ...(tx.description ? ([[t('common:fields.description'), tx.description]] as [string, string][]) : []),
    [t('drawer.createdAt'), formatDateTime(tx.createdAt)],
    ...(tx.completedAt ? ([[t('drawer.completedAt'), formatDateTime(tx.completedAt)]] as [string, string][]) : []),
    ...(tx.failureCode
      ? ([[t('drawer.failureReason'), failureLabel(tx.failureCode) ?? tx.failureReason]] as [string, string][])
      : []),
  ]
  return (
    <Box component="dl" sx={{ display: 'grid', gridTemplateColumns: 'max-content 1fr', columnGap: 3, rowGap: 1, m: 0 }}>
      {rows.map(([label, value]) => (
        <Box key={label} sx={{ display: 'contents' }}>
          <Typography component="dt" variant="body2" sx={{ color: 'text.secondary' }}>
            {label}
          </Typography>
          <Typography component="dd" variant="body2" sx={{ m: 0, fontWeight: 'medium', overflowWrap: 'anywhere' }}>
            {value}
          </Typography>
        </Box>
      ))}
    </Box>
  )
}

function TAccount({ entries, transaction }: { entries: LedgerEntry[]; transaction: Transaction }) {
  const { t } = useTranslation('transactions')
  const debit = entries.find((entry) => entry.direction === 'DEBIT')
  const credit = entries.find((entry) => entry.direction === 'CREDIT')
  return (
    <Box sx={{ borderTop: 2, borderColor: 'text.primary' }} aria-label={t('ledger.doubleEntry')}>
      <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr' }}>
        <Typography variant="subtitle2" sx={{ p: 1 }}>
          {t('ledger.debit')}
        </Typography>
        <Typography variant="subtitle2" sx={{ p: 1, borderLeft: 2, borderColor: 'text.primary' }}>
          {t('ledger.credit')}
        </Typography>
        <Side entry={debit} kind="debit" fallbackAccount={transaction.sourceAccountNumber} transaction={transaction} />
        <Box sx={{ borderLeft: 2, borderColor: 'text.primary' }}>
          <Side entry={credit} kind="credit" fallbackAccount={transaction.targetAccountNumber} transaction={transaction} />
        </Box>
      </Box>
      <Divider />
      <Box sx={{ display: 'flex', justifyContent: 'space-between', p: 1, typography: 'caption', color: 'text.secondary' }}>
        <span>{t('ledger.balanced')}</span>
        <span>{formatMoney(transaction.amount, transaction.currency)}</span>
      </Box>
    </Box>
  )
}

interface SideProps {
  entry: LedgerEntry | undefined
  kind: 'debit' | 'credit'
  fallbackAccount: string
  transaction: Transaction
}

/** A customer sees only their own entries; the other side shows the account number without its balance. */
function Side({ entry, kind, fallbackAccount, transaction }: SideProps) {
  const { t } = useTranslation('transactions')
  const currency: Currency = transaction.currency
  const accountNumber = entry?.accountNumber ?? fallbackAccount
  const isCash = kind === 'debit' ? sourceIsCash(transaction.type) : targetIsCash(transaction.type)
  return (
    <Box sx={{ p: 1, pb: 1.5 }}>
      <Typography variant="h6" component="p" sx={{ color: kind === 'debit' ? 'error.text' : 'success.text' }}>
        {formatMoney(transaction.amount, currency)}
      </Typography>
      <Typography variant="caption" component="p" sx={{ color: 'text.secondary' }}>
        {isCash ? t('ledger.cashAccount') : accountNumber}
      </Typography>
      <Typography variant="caption" component="p" sx={{ color: 'text.secondary' }}>
        {entry?.balanceAfter
          ? t(kind === 'debit' ? 'ledger.remainingBalance' : 'ledger.newBalance', {
              amount: formatMoney(entry.balanceAfter, currency),
            })
          : !entry && t('ledger.counterAccount')}
      </Typography>
    </Box>
  )
}
