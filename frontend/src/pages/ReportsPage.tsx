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
import { api } from '../api/endpoints'
import type { Currency, Period, Totals } from '../api/types'
import { useCurrentUser } from '../auth/AuthContext'
import { DateFilter } from '../components/DateFilter'
import { AMOUNT_CELL_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, LEDGER_TABLE_SX } from '../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { StatGrid } from '../components/StatGrid'
import { daysAgoIso, failureLabel, formatDate, formatMoney, todayIso, typeLabel } from '../lib/format'

const PERIOD_LABELS: Record<Period, string> = { DAILY: 'Günlük', WEEKLY: 'Haftalık', MONTHLY: 'Aylık' }

const percent = (rate: string) => `%${(Number(rate) * 100).toFixed(1)}`

export function ReportsPage() {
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
        title="Raporlar"
        description={isAdmin ? 'Kurum genelinde para girişi, çıkışı ve işlem sonuçları.' : 'Hesabınızın para girişi, çıkışı ve işlem sonuçları.'}
      />
      <Stack spacing={3}>
        <Card>
          <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 1.5, p: 2 }}>
            {!isAdmin && (
              <TextField
                select
                size="small"
                label="Hesap"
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
            <DateFilter label="Başlangıç" value={from} maxDate={to} onChange={setFrom} />
            <DateFilter label="Bitiş" value={to} minDate={from} onChange={setTo} />
            <TextField select size="small" label="Kırılım" value={period} onChange={(event) => setPeriod(event.target.value as Period)}>
              {Object.entries(PERIOD_LABELS).map(([value, label]) => (
                <MenuItem key={value} value={value}>
                  {label}
                </MenuItem>
              ))}
            </TextField>
          </Box>
        </Card>

        {!isAdmin && accounts.data?.length === 0 && (
          <Card>
            <EmptyState title="Rapor için önce bir hesap açın" />
          </Card>
        )}
        <ErrorNotice error={summary.error ?? periodic.error ?? stats.error} />

        {summary.data && (
          <Card>
            <CardHeader
              title="Toplam para girişi ve çıkışı"
              subheader={`${formatDate(from)} ile ${formatDate(to)} arası`}
              slotProps={{ title: { variant: 'subtitle1' }, subheader: { variant: 'body2' } }}
              sx={{ borderBottom: 1, borderColor: 'divider' }}
            />
            {summary.data.totals.length === 0 ? (
              <EmptyState title="Bu tarihlerde işlem yok" />
            ) : (
              summary.data.totals.map((totals) => <TotalsRow key={totals.currency} totals={totals} isAdmin={isAdmin} />)
            )}
          </Card>
        )}

        {chartData.length > 0 && (
          <Card>
            <CardHeader
              title={`${PERIOD_LABELS[period]} hareketler`}
              slotProps={{ title: { variant: 'subtitle1' } }}
              action={
                currencies.length > 1 && (
                  <ToggleButtonGroup
                    exclusive
                    size="small"
                    value={shownCurrency}
                    aria-label="Para birimi"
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
              yAxis={[{ width: 72, valueFormatter: (value: number) => new Intl.NumberFormat('tr-TR', { notation: 'compact' }).format(value) }]}
              series={[
                { dataKey: 'inflow', label: 'Giren', color: theme.palette.success.main, valueFormatter: chartMoney },
                { dataKey: 'outflow', label: 'Çıkan', color: theme.palette.error.main, valueFormatter: chartMoney },
              ]}
              borderRadius={4}
            />
          </Card>
        )}

        {stats.data && stats.data.total > 0 && (
          <Card>
            <CardHeader
              title="Başarılı ve başarısız işlemler"
              subheader={`Başarı oranı ${percent(stats.data.successRate)}`}
              slotProps={{ title: { variant: 'subtitle1' }, subheader: { variant: 'body2' } }}
            />
            <Box sx={{ px: 2, pb: 2 }}>
              <LinearProgress
                variant="determinate"
                color="success"
                value={Number(stats.data.successRate) * 100}
                aria-label="Başarı oranı"
                sx={{ height: 8, borderRadius: 4, bgcolor: 'error.light' }}
              />
            </Box>
            <TableContainer>
              <Table size="small" sx={LEDGER_TABLE_SX}>
                <TableHead>
                  <TableRow>
                    <TableCell>İşlem türü</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Toplam</TableCell>
                    <TableCell sx={CREDIT_CELL_SX}>Başarılı</TableCell>
                    <TableCell sx={DEBIT_CELL_SX}>Başarısız</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Beklemede</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Başarı oranı</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {stats.data.byType.map((row) => (
                    <TableRow key={row.type}>
                      <TableCell>{typeLabel(row.type)}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{row.total}</TableCell>
                      <TableCell sx={CREDIT_CELL_SX}>{row.success}</TableCell>
                      <TableCell sx={DEBIT_CELL_SX}>{row.failed}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{row.pending}</TableCell>
                      <TableCell sx={AMOUNT_CELL_SX}>{percent(row.successRate)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            {stats.data.failureReasons.length > 0 && (
              <Box sx={{ p: 2 }}>
                <Typography variant="subtitle2">Başarısızlık nedenleri</Typography>
                <List dense disablePadding>
                  {stats.data.failureReasons.map((reason) => (
                    <ListItem key={reason.code} disableGutters>
                      <ListItemText primary={`${failureLabel(reason.code) ?? reason.code}: ${reason.count}`} />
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
  const money = (value: string) => formatMoney(value, totals.currency)
  return (
    <StatGrid
      items={[
        { label: `${isAdmin ? 'Yatırılan' : 'Giren'} (${totals.currency})`, value: money(totals.totalInflow), tone: 'success' },
        { label: isAdmin ? 'Çekilen' : 'Çıkan', value: money(totals.totalOutflow), tone: 'error' },
        { label: 'Net', value: money(totals.net) },
        { label: 'Transfer hacmi', value: money(totals.transferVolume) },
        { label: 'İşlem sayısı', value: `${totals.transactionCount} (${totals.failedCount} başarısız)` },
      ]}
    />
  )
}
