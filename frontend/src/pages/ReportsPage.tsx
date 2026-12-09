import { useState } from 'react'
import {
  Box,
  Card,
  CardHeader,
  LinearProgress,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
  useTheme,
} from '@mui/material'
import { BarChart } from '@mui/x-charts/BarChart'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../api/endpoints'
import type { Currency, Period, Totals } from '../api/types'
import { useCurrentUser } from '../auth/AuthContext'
import { DateFilter } from '../components/DateFilter'
import { AMOUNT_CELL_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, LEDGER_TABLE_SX } from '../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { StatGrid } from '../components/StatGrid'
import {
  daysAgoIso,
  failureLabel,
  formatCompactNumber,
  formatCount,
  formatDate,
  formatMoney,
  formatPercent,
  todayIso,
  typeLabel,
} from '../lib/format'

const PERIODS: Period[] = ['DAILY', 'WEEKLY', 'MONTHLY']

export function ReportsPage() {
  const { t } = useTranslation(['reports', 'common'])
  const user = useCurrentUser()
  const theme = useTheme()
  const isAdmin = user.role === 'ADMIN'
  const [from, setFrom] = useState(daysAgoIso(29))
  const [to, setTo] = useState(todayIso())
  const [period, setPeriod] = useState<Period>('DAILY')
  const [accountId, setAccountId] = useState<number | undefined>(undefined)
  const [chartCurrency, setChartCurrency] = useState<Currency>('TRY')

  const accounts = useQuery({
    queryKey: ['accounts', user.customerId],
    queryFn: () => api.accounts(user.customerId!),
    enabled: !isAdmin,
  })
  const selectedAccount = isAdmin ? accountId : accountId ?? accounts.data?.[0]?.id
  const ready = (isAdmin || selectedAccount !== undefined) && Boolean(from && to)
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
  const shownCurrency = currencies.includes(chartCurrency) ? chartCurrency : currencies[0]
  const chartData = (periodic.data?.buckets ?? [])
    .filter((bucket) => bucket.totals.currency === shownCurrency)
    .map((bucket) => ({
      label: formatDate(bucket.periodStart),
      inflow: Number(bucket.totals.totalInflow),
      outflow: Number(bucket.totals.totalOutflow),
    }))
  const chartMoney = (value: number | null) => (value === null ? '' : formatMoney(String(value), shownCurrency ?? 'TRY'))

  return (
    <>
      <PageHeader
        title={t('title')}
        description={isAdmin ? t('description.admin') : t('description.customer')}
      />
      <Stack spacing={3}>
        <Card>
          <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 1.5, p: 2 }}>
            {!isAdmin && (
              <TextField
                select
                size="small"
                label={t('common:fields.account')}
                value={selectedAccount ?? ''}
                onChange={(event) => setAccountId(Number(event.target.value))}
              >
                {accounts.data?.map((account) => (
                  <MenuItem key={account.id} value={account.id}>
                    {account.name} ({account.accountNumber})
                  </MenuItem>
                ))}
              </TextField>
            )}
            <DateFilter label={t('common:fields.from')} value={from} maxDate={to} onChange={setFrom} />
            <DateFilter label={t('common:fields.to')} value={to} minDate={from} onChange={setTo} />
            <TextField select size="small" label={t('filters.period')} value={period} onChange={(event) => setPeriod(event.target.value as Period)}>
              {PERIODS.map((value) => (
                <MenuItem key={value} value={value}>
                  {t(`period.${value}`)}
                </MenuItem>
              ))}
            </TextField>
          </Box>
        </Card>

        {!isAdmin && accounts.data?.length === 0 && (
          <Card>
            <EmptyState title={t('noAccount')} />
          </Card>
        )}
        <ErrorNotice error={accounts.error ?? summary.error ?? periodic.error ?? stats.error} />

        {summary.data && (
          <Card>
            <CardHeader
              title={t('totals.title')}
              subheader={t('totals.dateRange', { from: formatDate(summary.data.from), to: formatDate(summary.data.to) })}
              slotProps={{ title: { variant: 'subtitle1' }, subheader: { variant: 'body2' } }}
              sx={{ borderBottom: 1, borderColor: 'divider' }}
            />
            {summary.data.totals.length === 0 ? (
              <EmptyState title={t('totals.empty')} />
            ) : (
              summary.data.totals.map((totals) => <TotalsRow key={totals.currency} totals={totals} isAdmin={isAdmin} />)
            )}
          </Card>
        )}

        {chartData.length > 0 && (
          <Card>
            <CardHeader
              title={t(`chart.title.${period}`)}
              slotProps={{ title: { variant: 'subtitle1' } }}
              action={
                currencies.length > 1 && (
                  <ToggleButtonGroup
                    exclusive
                    size="small"
                    value={shownCurrency}
                    aria-label={t('common:fields.currency')}
                    onChange={(_, value: Currency | null) => value && setChartCurrency(value)}
                  >
                    {currencies.map((currency) => (
                      <ToggleButton key={currency} value={currency}>
                        {currency}
                      </ToggleButton>
                    ))}
                  </ToggleButtonGroup>
                )
              }
            />
            <BarChart
              height={300}
              dataset={chartData}
              xAxis={[{ scaleType: 'band', dataKey: 'label', categoryGapRatio: chartData.length < 4 ? 0.75 : 0.4 }]}
              yAxis={[{ width: 72, valueFormatter: formatCompactNumber }]}
              series={[
                { dataKey: 'inflow', label: t('moneyIn'), color: theme.palette.success.main, valueFormatter: chartMoney },
                { dataKey: 'outflow', label: t('moneyOut'), color: theme.palette.error.main, valueFormatter: chartMoney },
              ]}
              borderRadius={4}
            />
          </Card>
        )}

        {stats.data && stats.data.total > 0 && (
          <Card>
            <CardHeader
              title={t('stats.title')}
              subheader={t('stats.successRateValue', { rate: formatPercent(stats.data.successRate) })}
              slotProps={{ title: { variant: 'subtitle1' }, subheader: { variant: 'body2' } }}
            />
            <Box sx={{ px: 2, pb: 2 }}>
              <LinearProgress
                variant="determinate"
                color="success"
                value={Number(stats.data.successRate) * 100}
                aria-label={t('stats.successRate')}
                sx={{ height: 8, borderRadius: 4, bgcolor: 'error.light' }}
              />
            </Box>
            <TableContainer>
              <Table size="small" sx={LEDGER_TABLE_SX}>
                <TableHead>
                  <TableRow>
                    <TableCell>{t('stats.columns.type')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('stats.columns.total')}</TableCell>
                    <TableCell sx={CREDIT_CELL_SX}>{t('stats.columns.success')}</TableCell>
                    <TableCell sx={DEBIT_CELL_SX}>{t('stats.columns.failed')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('stats.columns.pending')}</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>{t('stats.successRate')}</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {stats.data.byType.map((row) => (
                    <TableRow key={row.type}>
                      <TableCell>{typeLabel(row.type)}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{formatCount(row.total)}</TableCell>
                      <TableCell sx={CREDIT_CELL_SX}>{formatCount(row.success)}</TableCell>
                      <TableCell sx={DEBIT_CELL_SX}>{formatCount(row.failed)}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{formatCount(row.pending)}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{formatPercent(row.successRate)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            {stats.data.failureReasons.length > 0 && (
              <Box sx={{ p: 2 }}>
                <Typography variant="subtitle2">{t('stats.failureReasons')}</Typography>
                <List dense disablePadding>
                  {stats.data.failureReasons.map((reason) => (
                    <ListItem key={reason.code} disableGutters>
                      <ListItemText primary={`${failureLabel(reason.code) ?? reason.code}: ${formatCount(reason.count)}`} />
                    </ListItem>
                  ))}
                </List>
              </Box>
            )}
          </Card>
        )}
      </Stack>
    </>
  )
}

function TotalsRow({ totals, isAdmin }: { totals: Totals; isAdmin: boolean }) {
  const { t } = useTranslation('reports')
  const money = (value: string) => formatMoney(value, totals.currency)
  return (
    <StatGrid
      items={[
        {
          label: isAdmin ? t('totals.deposited', { currency: totals.currency }) : t('totals.moneyIn', { currency: totals.currency }),
          value: money(totals.totalInflow),
          tone: 'success',
        },
        { label: isAdmin ? t('totals.withdrawn') : t('moneyOut'), value: money(totals.totalOutflow), tone: 'error' },
        { label: t('totals.net'), value: money(totals.net) },
        { label: t('totals.transferVolume'), value: money(totals.transferVolume) },
        {
          label: t('totals.transactionCount'),
          value: t('totals.transactionCountValue', { total: formatCount(totals.transactionCount), count: totals.failedCount }),
        },
      ]}
    />
  )
}
