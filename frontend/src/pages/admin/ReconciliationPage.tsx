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
import PassIcon from '@material-symbols/svg-400/rounded/check_circle.svg?react'
import FailIcon from '@material-symbols/svg-400/rounded/cancel.svg?react'
import { api } from '../../api/endpoints'
import type { ReconciliationReport } from '../../api/types'
import { Icon } from '../../components/Icon'
import { AMOUNT_CELL_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { ErrorNotice, LoadingState } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { formatDateTime, formatMoney } from '../../lib/format'

interface Check {
  ok: boolean
  title: string
  detail: string
}

function checksOf(report: ReconciliationReport): Check[] {
  return [
    {
      ok: report.balanceMismatches.length === 0,
      title: 'Hesap bakiyeleri defterle aynı',
      detail: report.balanceMismatches.length === 0
        ? 'Her müşteri hesabının bakiyesi, defter kayıtlarının toplamına eşit.'
        : report.balanceMismatches.map((m) => `${m.accountNumber}: bakiye ${m.storedBalance}, defter ${m.ledgerBalance}`).join('; '),
    },
    {
      ok: report.unbalancedTransactions.length === 0,
      title: 'Her başarılı işlemin iki tarafı eşit',
      detail: report.unbalancedTransactions.length === 0
        ? 'Başarılı her işlemde bir borç ve bir alacak kaydı var, toplamları sıfır.'
        : report.unbalancedTransactions.map((t) => t.referenceNo).join(', '),
    },
    {
      ok: report.unexpectedPostings.length === 0,
      title: 'Başarısız işlemler bakiyeye dokunmamış',
      detail: report.unexpectedPostings.length === 0
        ? 'Başarısız veya bekleyen hiçbir işlemin defter kaydı yok.'
        : report.unexpectedPostings.map((t) => t.referenceNo).join(', '),
    },
    {
      ok: report.stalePendingTransactions === 0,
      title: 'Takılı kalan işlem yok',
      detail: report.stalePendingTransactions === 0
        ? 'Zaman aşımını geçen bekleyen işlem bulunmuyor.'
        : `${report.stalePendingTransactions} işlem zaman aşımını geçti, otomatik olarak kapatılacak.`,
    },
  ]
}

export function ReconciliationPage() {
  const report = useQuery({ queryKey: ['reconciliation'], queryFn: api.reconciliation, staleTime: 0 })
  const data = report.data

  return (
    <>
      <PageHeader
        title="Mutabakat"
        description="Defterin kendi içinde tutarlı olduğunu doğrular. Her gece 03.00'te otomatik çalışır."
        actions={
          <Button variant="outlined" loading={report.isFetching} onClick={() => report.refetch()}>
            Yeniden kontrol et
          </Button>
        }
      />
      <ErrorNotice error={report.error} />
      {report.isPending && <LoadingState />}
      {data && (
        <Stack spacing={3}>
          <Alert severity={data.consistent ? 'success' : 'error'}>
            {data.consistent ? 'Defter tutarlı.' : 'Tutarsızlık bulundu, ayrıntılar aşağıda.'} Son kontrol {formatDateTime(data.checkedAt)}.
          </Alert>
          <Card>
            <List disablePadding>
              {checksOf(data).map((check, index) => (
                <ListItem key={check.title} divider={index < 3} sx={{ px: 3, py: 1.5 }}>
                  <ListItemIcon sx={{ minWidth: 40, color: check.ok ? 'success.text' : 'error.text' }}>
                    <Icon symbol={check.ok ? PassIcon : FailIcon} aria-label={check.ok ? 'Geçti' : 'Kaldı'} />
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
            <CardHeader title="Para birimi pozisyonları" slotProps={{ title: { variant: 'subtitle1' } }} />
            <TableContainer>
              <Table size="small" sx={LEDGER_TABLE_SX}>
                <TableHead>
                  <TableRow>
                    <TableCell>Para birimi</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Müşteri bakiyeleri</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Kasa hesabı</TableCell>
                    <TableCell sx={AMOUNT_CELL_SX}>Defter toplamı</TableCell>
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
              Müşterilere yatırılan her lira kasa hesabından çıkmış görünür. Bu yüzden iki sütunun toplamı sıfır olmalı.
            </Typography>
          </Card>
        </Stack>
      )}
    </>
  )
}
