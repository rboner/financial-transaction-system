import { useState } from 'react'
import { Card, Table, TableBody, TableCell, TableContainer, TableHead, TableRow } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../api/endpoints'
import { StatusBadge } from '../../components/Badges'
import { AMOUNT_CELL_SX, CLICKABLE_ROW_SX, LEDGER_TABLE_SX, MONO_SX } from '../../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { Pagination } from '../../components/Pagination'
import { TransactionFilters } from '../../components/TransactionFilters'
import { INITIAL_FILTERS, toQuery } from '../../lib/transactionFilters'
import { TransactionDrawer } from '../../components/TransactionDrawer'
import { formatDateTime, formatMoney, sourceIsCash, targetIsCash, typeLabel } from '../../lib/format'

export function TransactionsPage() {
  const { t } = useTranslation(['transactions', 'common'])
  const [filters, setFilters] = useState(INITIAL_FILTERS)
  const [selected, setSelected] = useState<string | null>(null)
  const query = toQuery(filters)
  const transactions = useQuery({
    queryKey: ['transactions', query],
    queryFn: () => api.transactions(query),
    placeholderData: keepPreviousData,
  })
  const rows = transactions.data?.content ?? []

  return (
    <>
      <PageHeader title={t('allTransactions.title')} description={t('allTransactions.description')} />
      <Card>
        <TransactionFilters wide filters={filters} onChange={setFilters} />
        <ErrorNotice error={transactions.error} />
        {transactions.isSuccess && rows.length === 0 ? (
          <EmptyState title={t('allTransactions.empty')} />
        ) : (
          <TableContainer>
            <Table size="small" sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>{t('common:fields.date')}</TableCell>
                  <TableCell>{t('fields.referenceNo')}</TableCell>
                  <TableCell>{t('common:fields.type')}</TableCell>
                  <TableCell>{t('fields.sender')}</TableCell>
                  <TableCell>{t('fields.recipient')}</TableCell>
                  <TableCell sx={AMOUNT_CELL_SX}>{t('common:fields.amount')}</TableCell>
                  <TableCell>{t('common:fields.status')}</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((tx) => (
                  <TableRow
                    key={tx.id}
                    hover
                    tabIndex={0}
                    className={tx.status === 'FAILED' ? 'failed' : undefined}
                    sx={CLICKABLE_ROW_SX}
                    onClick={() => setSelected(tx.id)}
                    onKeyDown={(event) => event.key === 'Enter' && setSelected(tx.id)}
                  >
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(tx.createdAt)}</TableCell>
                    <TableCell sx={{ ...MONO_SX, color: 'text.secondary', whiteSpace: 'nowrap' }}>{tx.referenceNo}</TableCell>
                    <TableCell>{typeLabel(tx.type)}</TableCell>
                    <TableCell sx={sourceIsCash(tx.type) ? undefined : MONO_SX}>{sourceIsCash(tx.type) ? t('common:cashAccount') : tx.sourceAccountNumber}</TableCell>
                    <TableCell sx={targetIsCash(tx.type) ? undefined : MONO_SX}>{targetIsCash(tx.type) ? t('common:cashAccount') : tx.targetAccountNumber}</TableCell>
                    <TableCell className="amount" sx={AMOUNT_CELL_SX}>
                      {formatMoney(tx.amount, tx.currency)}
                    </TableCell>
                    <TableCell>
                      <StatusBadge status={tx.status} />
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
        {transactions.data && (
          <Pagination
            page={transactions.data.page}
            size={filters.size}
            totalElements={transactions.data.totalElements}
            onPageChange={(page) => setFilters({ ...filters, page })}
            onSizeChange={(size) => setFilters({ ...filters, size, page: 0 })}
          />
        )}
      </Card>
      <TransactionDrawer transactionId={selected} onClose={() => setSelected(null)} />
    </>
  )
}
