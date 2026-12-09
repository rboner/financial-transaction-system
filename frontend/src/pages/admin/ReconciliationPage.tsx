import {
  Alert,
  Button,
  Card,
  CardHeader,
  List,
  ListItem,
  ListItemIcon,
  ListItemText,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import PassIcon from '@material-symbols/svg-400/rounded/check_circle.svg?react'
import FailIcon from '@material-symbols/svg-400/rounded/cancel.svg?react'
import { api } from '../../api/endpoints'
import type { ReconciliationReport } from '../../api/types'
import { Icon } from '../../components/Icon'
import { AMOUNT_CELL_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { ErrorNotice, LoadingState } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { formatDateTime, formatMoney, formatNumber } from '../../lib/format'

interface Check {
  ok: boolean
  title: string
  detail: string
}

function checksOf(report: ReconciliationReport, t: TFunction<['reconciliation', 'common']>): Check[] {
  return [
    {
      ok: report.balanceMismatches.length === 0,
      title: t('checks.balances.title'),
      detail: report.balanceMismatches.length === 0
        ? t('checks.balances.ok')
        : report.balanceMismatches.map((m) => t('checks.balances.mismatch', {
          accountNumber: m.accountNumber,
          storedBalance: formatNumber(m.storedBalance),
          ledgerBalance: formatNumber(m.ledgerBalance),
        })).join('; '),
    },
    {
      ok: report.unbalancedTransactions.length === 0,
      title: t('checks.balancedTransactions.title'),
      detail: report.unbalancedTransactions.length === 0
        ? t('checks.balancedTransactions.ok')
        : report.unbalancedTransactions.map((transaction) => transaction.referenceNo).join(', '),
    },
    {
      ok: report.unexpectedPostings.length === 0,
      title: t('checks.failedUntouched.title'),
      detail: report.unexpectedPostings.length === 0
        ? t('checks.failedUntouched.ok')
        : report.unexpectedPostings.map((transaction) => transaction.referenceNo).join(', '),
    },
    {
      ok: report.stalePendingTransactions === 0,
      title: t('checks.stalePending.title'),
      detail: report.stalePendingTransactions === 0
        ? t('checks.stalePending.ok')
        : t('checks.stalePending.found', { count: report.stalePendingTransactions }),
    },
  ]
}

export function ReconciliationPage() {
  const { t } = useTranslation(['reconciliation', 'common'])
  const report = useQuery({ queryKey: ['reconciliation'], queryFn: api.reconciliation, staleTime: 0 })
  const data = report.data

  return (
    <>
      <PageHeader
        title={t('title')}
        description={t('description')}
        actions={
          <Button variant="outlined" loading={report.isFetching} onClick={() => report.refetch()}>
            {t('recheck')}
          </Button>
        }
      />
      <ErrorNotice error={report.error} />
      {report.isPending && <LoadingState />}
      {data && (
        <Stack spacing={3}>
          <Alert severity={data.consistent ? 'success' : 'error'}>
            {data.consistent ? t('result.consistent') : t('result.inconsistent')} {t('result.lastChecked', { time: formatDateTime(data.checkedAt) })}
          </Alert>
          <Card>
            <List disablePadding>
              {checksOf(data, t).map((check, index) => (
                <ListItem key={check.title} divider={index < 3} sx={{ px: 3, py: 1.5 }}>
                  <ListItemIcon sx={{ minWidth: 40, color: check.ok ? 'success.text' : 'error.text' }}>
                    <Icon symbol={check.ok ? PassIcon : FailIcon} aria-label={check.ok ? t('checkResult.passed') : t('checkResult.failed')} />
                  </ListItemIcon>
                  <ListItemText
                    primary={check.title}
                    secondary={check.detail}
                    slotProps={{ primary: { variant: 'subtitle2' }, secondary: { variant: 'body2' } }}
                  />
                </ListItem>
              ))}
            </List>
          </Card>
          <Card>
            <CardHeader title={t('positions.title')} slotProps={{ title: { variant: 'subtitle1' } }} />
            <TableContainer>
              <Table size="small" sx={LEDGER_TABLE_SX}>
                <TableHead>
                  <TableRow>
                    <TableCell>{t('common:fields.currency')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('positions.customerBalances')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('positions.cashAccount')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('positions.ledgerTotal')}</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {data.currencyPositions.map((position) => (
                    <TableRow key={position.currency}>
                      <TableCell>{position.currency}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{formatMoney(position.customerBalances, position.currency)}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{formatMoney(position.cashAccountBalance, position.currency)}</TableCell>
                      <TableCell sx={Number(position.ledgerSum) === 0 ? CREDIT_CELL_SX : DEBIT_CELL_SX}>
                        {formatMoney(position.ledgerSum, position.currency)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            <Typography variant="body2" sx={{ color: 'text.secondary', p: 2 }}>
              {t('positions.note')}
            </Typography>
          </Card>
        </Stack>
      )}
    </>
  )
}
