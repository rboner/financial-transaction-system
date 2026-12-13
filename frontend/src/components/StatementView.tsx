import { useState } from 'react'
import { Box, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../api/endpoints'
import type { Currency } from '../api/types'
import { counterpartyLabel, daysAgoIso, formatDate, formatDateTime, formatMoney, formatMoneyIn, formatMoneyOut, typeLabel } from '../lib/format'
import { DateFilter } from './DateFilter'
import { BALANCE_CELL_SX, CARRY_ROW_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, DOUBLE_RULE_SX, LEDGER_TABLE_SX, MONO_SX, TOTAL_ROW_SX } from './ledgerTableStyles'
import { ErrorNotice } from './Notice'
import { Pagination } from './Pagination'
import { StatGrid } from './StatGrid'

const PAGE_SIZE = 50

/** A passbook page: carried-over balance, every ledger line with its running balance, and the closing balance. */
export function StatementView({ accountId, currency }: { accountId: number; currency: Currency }) {
  const { t } = useTranslation(['accounts', 'common'])
  const [from, setFrom] = useState(daysAgoIso(29))
  const [to, setTo] = useState(daysAgoIso(0))
  const [page, setPage] = useState(0)
  const statement = useQuery({
    queryKey: ['statement', accountId, from, to, page],
    queryFn: () => api.statement(accountId, { from, to, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
    enabled: Boolean(from && to),
  })
  const data = statement.data
  const money = (value: string) => formatMoney(value, currency)
  const lastPage = data ? (page + 1) * PAGE_SIZE >= data.entryCount : false

  return (
    <>
      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 240px))', gap: 1.5, p: 2, bgcolor: 'background.highlighted1', borderBottom: 1, borderColor: 'divider' }}>
        <DateFilter label={t('common:fields.from')} value={from} maxDate={to} onChange={(value) => { setFrom(value); setPage(0) }} />
        <DateFilter label={t('common:fields.to')} value={to} minDate={from} onChange={(value) => { setTo(value); setPage(0) }} />
      </Box>
      <ErrorNotice error={statement.error} />
      {data && (
        <>
          <StatGrid
            items={[
              { label: t('statement.openingBalance'), value: money(data.openingBalance) },
              { label: t('statement.totalMoneyIn'), value: formatMoneyIn(data.totalCredits, currency), tone: 'success' },
              { label: t('statement.totalMoneyOut'), value: formatMoneyOut(data.totalDebits.replace('-', ''), currency) },
              { label: t('statement.closingBalance'), value: money(data.closingBalance) },
            ]}
          />
          <TableContainer>
            <Table sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>{t('common:fields.date')}</TableCell>
                  <TableCell>{t('ledger.transaction')}</TableCell>
                  <TableCell>{t('ledger.counterparty')}</TableCell>
                  <TableCell sx={DEBIT_CELL_SX}>{t('ledger.moneyOut')}</TableCell>
                  <TableCell sx={CREDIT_CELL_SX}>{t('ledger.moneyIn')}</TableCell>
                  <TableCell sx={BALANCE_CELL_SX}>{t('common:fields.balance')}</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {page === 0 && (
                  <TableRow sx={CARRY_ROW_SX}>
                    <TableCell>{formatDate(data.from)}</TableCell>
                    <TableCell colSpan={2}>{t('statement.openingBalance')}</TableCell>
                    <TableCell sx={DEBIT_CELL_SX} />
                    <TableCell sx={CREDIT_CELL_SX} />
                    <TableCell sx={BALANCE_CELL_SX}>{money(data.openingBalance)}</TableCell>
                  </TableRow>
                )}
                {data.lines.map((line) => (
                  <TableRow key={`${line.referenceNo}-${line.direction}`}>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(line.createdAt)}</TableCell>
                    <TableCell>
                      <Typography variant="body2">{line.description ?? typeLabel(line.type)}</Typography>
                      <Typography variant="caption" component="p" sx={{ ...MONO_SX, color: 'text.secondary' }}>
                        {line.referenceNo}
                      </Typography>
                    </TableCell>
                    <TableCell sx={line.counterpartyAccountNumber ? MONO_SX : undefined}>{counterpartyLabel(line.counterpartyAccountNumber)}</TableCell>
                    <TableCell sx={DEBIT_CELL_SX}>{line.direction === 'DEBIT' && formatMoneyOut(line.amount.replace('-', ''), currency)}</TableCell>
                    <TableCell sx={CREDIT_CELL_SX}>{line.direction === 'CREDIT' && formatMoneyIn(line.amount, currency)}</TableCell>
                    <TableCell sx={BALANCE_CELL_SX}>{money(line.balanceAfter)}</TableCell>
                  </TableRow>
                ))}
                {lastPage && (
                  <TableRow sx={TOTAL_ROW_SX}>
                    <TableCell>{formatDate(data.to)}</TableCell>
                    <TableCell colSpan={2}>
                      {t('statement.closingBalance')}
                      {data.failedAttempts > 0 && (
                        <Typography component="span" variant="caption" sx={{ color: 'text.secondary', fontWeight: 'regular' }}>
                          , {t('statement.failedAttempts', { count: data.failedAttempts })}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell sx={DEBIT_CELL_SX}>{formatMoneyOut(data.totalDebits.replace('-', ''), currency)}</TableCell>
                    <TableCell sx={CREDIT_CELL_SX}>{formatMoneyIn(data.totalCredits, currency)}</TableCell>
                    <TableCell sx={BALANCE_CELL_SX}>
                      <Box component="span" sx={DOUBLE_RULE_SX}>{money(data.closingBalance)}</Box>
                    </TableCell>
                  </TableRow>
                )}
              </TableBody>
            </Table>
          </TableContainer>
          <Pagination page={page} size={PAGE_SIZE} totalElements={data.entryCount} onPageChange={setPage} />
        </>
      )}
    </>
  )
}
