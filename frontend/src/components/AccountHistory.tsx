import { useState } from 'react'
import { Box, Button, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../api/endpoints'
import type { Currency } from '../api/types'
import { counterpartyLabel, failureLabel, formatDateTime, formatMoney, formatMoneyIn, formatMoneyOut, typeLabel } from '../lib/format'
import { StatusBadge } from './Badges'
import { CLICKABLE_ROW_SX, CREDIT_CELL_SX, DEBIT_CELL_SX, LEDGER_TABLE_SX, MONO_SX } from './ledgerTableStyles'
import { EmptyState, ErrorNotice } from './Notice'
import { Pagination } from './Pagination'
import { INITIAL_FILTERS, isFiltered, toQuery } from '../lib/transactionFilters'
import { TransactionFilters } from './TransactionFilters'
import { TransactionDrawer } from './TransactionDrawer'

export function AccountHistory({ accountId, currency }: { accountId: number; currency: Currency }) {
  const { t } = useTranslation(['accounts', 'common'])
  const [filters, setFilters] = useState(INITIAL_FILTERS)
  const [selected, setSelected] = useState<string | null>(null)
  const query = toQuery(filters)
  const history = useQuery({
    queryKey: ['history', accountId, query],
    queryFn: () => api.accountHistory(accountId, query),
    placeholderData: keepPreviousData,
  })
  const rows = history.data?.content ?? []

  return (
    <>
      <TransactionFilters filters={filters} onChange={setFilters} />
      <ErrorNotice error={history.error} />
      {history.isSuccess && rows.length === 0 ? (
        <EmptyState title={isFiltered(filters) ? t('history.empty.filteredTitle') : t('history.empty.title')}>
          {isFiltered(filters) ? (
            <Button size="small" onClick={() => setFilters(INITIAL_FILTERS)}>
              {t('history.empty.clearFilters')}
            </Button>
          ) : (
            t('history.empty.body')
          )}
        </EmptyState>
      ) : (
        <TableContainer>
          <Table sx={LEDGER_TABLE_SX}>
            <TableHead>
              <TableRow>
                <TableCell>{t('common:fields.date')}</TableCell>
                <TableCell>{t('ledger.transaction')}</TableCell>
                <TableCell>{t('ledger.counterparty')}</TableCell>
                <TableCell sx={DEBIT_CELL_SX}>{t('ledger.moneyOut')}</TableCell>
                <TableCell sx={CREDIT_CELL_SX}>{t('ledger.moneyIn')}</TableCell>
                <TableCell>{t('common:fields.status')}</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {rows.map((row) => (
                <TableRow
                  key={row.id}
                  hover
                  tabIndex={0}
                  className={row.status === 'FAILED' ? 'failed' : undefined}
                  sx={CLICKABLE_ROW_SX}
                  onClick={() => setSelected(row.id)}
                  onKeyDown={(event) => event.key === 'Enter' && setSelected(row.id)}
                >
                  <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(row.createdAt)}</TableCell>
                  <TableCell>
                    <Typography variant="body2">{row.description ?? typeLabel(row.type)}</Typography>
                    <Typography variant="caption" component="p" sx={{ ...MONO_SX, color: 'text.secondary' }}>
                      {row.referenceNo}
                    </Typography>
                    {row.failureCode && (
                      <Typography variant="caption" component="p" sx={{ color: 'text.secondary' }}>
                        {failureLabel(row.failureCode) ?? row.failureCode}
                      </Typography>
                    )}
                  </TableCell>
                  <TableCell sx={row.counterpartyAccountNumber ? MONO_SX : undefined}>{counterpartyLabel(row.counterpartyAccountNumber)}</TableCell>
                  <TableCell className="amount" sx={DEBIT_CELL_SX}>
                    {row.direction === 'OUT' && (row.status === 'FAILED' ? formatMoney(row.amount, currency) : formatMoneyOut(row.amount, currency))}
                  </TableCell>
                  <TableCell className="amount" sx={CREDIT_CELL_SX}>
                    {row.direction === 'IN' && (row.status === 'FAILED' ? formatMoney(row.amount, currency) : formatMoneyIn(row.amount, currency))}
                  </TableCell>
                  <TableCell>
                    <StatusBadge status={row.status} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
      {history.data && (
        <Box sx={{ borderTop: 1, borderColor: 'divider' }}>
          <Pagination
            page={history.data.page}
            size={filters.size}
            totalElements={history.data.totalElements}
            onPageChange={(page) => setFilters({ ...filters, page })}
            onSizeChange={(size) => setFilters({ ...filters, size, page: 0 })}
          />
        </Box>
      )}
      <TransactionDrawer transactionId={selected} onClose={() => setSelected(null)} />
    </>
  )
}
