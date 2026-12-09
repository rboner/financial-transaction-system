import { useState } from 'react'
import { Box, Card, Chip, MenuItem, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, TextField, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../api/endpoints'
import { LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { Pagination } from '../../components/Pagination'
import { auditDetailsLabel } from '../../lib/auditDetails'
import { formatDateTime } from '../../lib/format'

export function AuditLogPage() {
  const { t } = useTranslation(['audit', 'common'])
  const [subjectType, setSubjectType] = useState('')
  const [subjectId, setSubjectId] = useState('')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(50)
  const log = useQuery({
    queryKey: ['audit-log', subjectType, subjectId, page, size],
    queryFn: () => api.auditLog({ subjectType: subjectType || undefined, subjectId: subjectId.trim() || undefined, page, size }),
    placeholderData: keepPreviousData,
  })
  const rows = log.data?.content ?? []

  return (
    <>
      <PageHeader title={t('title')} description={t('description')} />
      <Card>
        <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 260px))', gap: 1.5, p: 2, bgcolor: 'background.highlighted1', borderBottom: 1, borderColor: 'divider' }}>
          <TextField
            select
            size="small"
            label={t('filters.subjectType')}
            value={subjectType}
            onChange={(event) => { setSubjectType(event.target.value); setPage(0) }}
            slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
          >
            <MenuItem value="">{t('common:all')}</MenuItem>
            <MenuItem value="CUSTOMER">{t('subjectType.CUSTOMER')}</MenuItem>
            <MenuItem value="ACCOUNT">{t('subjectType.ACCOUNT')}</MenuItem>
          </TextField>
          <TextField
            size="small"
            label={t('filters.subjectId')}
            value={subjectId}
            onChange={(event) => { setSubjectId(event.target.value); setPage(0) }}
          />
        </Box>
        <ErrorNotice error={log.error} />
        {log.isSuccess && rows.length === 0 ? (
          <EmptyState title={t('empty')} />
        ) : (
          <TableContainer>
            <Table size="small" sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>{t('columns.occurredAt')}</TableCell>
                  <TableCell>{t('columns.action')}</TableCell>
                  <TableCell>{t('columns.subject')}</TableCell>
                  <TableCell>{t('columns.details')}</TableCell>
                  <TableCell>{t('columns.actor')}</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((entry) => (
                  <TableRow key={entry.id}>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(entry.occurredAt)}</TableCell>
                    <TableCell>{t(`action.${entry.action}`, { defaultValue: entry.action })}</TableCell>
                    <TableCell>
                      <Chip size="small" label={t(`subjectType.${entry.subjectType}`, { defaultValue: entry.subjectType })} sx={{ mr: 1 }} />
                      {entry.subjectId}
                    </TableCell>
                    <TableCell>
                      <Typography variant="body2" sx={{ color: 'text.secondary' }}>{auditDetailsLabel(entry.action, entry.details)}</Typography>
                    </TableCell>
                    <TableCell>{entry.actorUsername}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
        {log.data && (
          <Pagination
            page={log.data.page}
            size={size}
            totalElements={log.data.totalElements}
            onPageChange={setPage}
            onSizeChange={(next) => { setSize(next); setPage(0) }}
          />
        )}
      </Card>
    </>
  )
}
