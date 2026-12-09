import { useState } from 'react'
import { Box, Card, Chip, MenuItem, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, TextField, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api } from '../../api/endpoints'
import type { AuditEntry } from '../../api/types'
import { LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { Pagination } from '../../components/Pagination'
import { formatDateTime } from '../../lib/format'

const ACTION_LABELS: Record<AuditEntry['action'], string> = {
  CUSTOMER_REGISTERED: 'Müşteri oluşturuldu',
  CUSTOMER_PROFILE_UPDATED: 'Müşteri bilgileri güncellendi',
  ACCOUNT_OPENED: 'Hesap açıldı',
  ACCOUNT_STATUS_CHANGED: 'Hesap durumu değişti',
}

const SUBJECT_LABELS: Record<AuditEntry['subjectType'], string> = { CUSTOMER: 'Müşteri', ACCOUNT: 'Hesap' }

export function AuditLogPage() {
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
      <PageHeader title="Denetim kaydı" description="Müşteri ve hesaplarda kimin neyi, ne zaman değiştirdiği. Kayıtlar silinemez." />
      <Card>
        <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 260px))', gap: 1.5, p: 2, bgcolor: 'background.highlighted1', borderBottom: 1, borderColor: 'divider' }}>
          <TextField
            select
            size="small"
            label="Kayıt türü"
            value={subjectType}
            onChange={(event) => { setSubjectType(event.target.value); setPage(0) }}
            slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
          >
            <MenuItem value="">Tümü</MenuItem>
            <MenuItem value="CUSTOMER">Müşteri</MenuItem>
            <MenuItem value="ACCOUNT">Hesap</MenuItem>
          </TextField>
          <TextField
            size="small"
            label="Müşteri no veya hesap no"
            value={subjectId}
            onChange={(event) => { setSubjectId(event.target.value); setPage(0) }}
          />
        </Box>
        <ErrorNotice error={log.error} />
        {log.isSuccess && rows.length === 0 ? (
          <EmptyState title="Bu filtrelere uyan kayıt yok" />
        ) : (
          <TableContainer>
            <Table size="small" sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>Zaman</TableCell>
                  <TableCell>İşlem</TableCell>
                  <TableCell>Kayıt</TableCell>
                  <TableCell>Ayrıntı</TableCell>
                  <TableCell>Yapan</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((entry) => (
                  <TableRow key={entry.id}>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(entry.occurredAt)}</TableCell>
                    <TableCell>{ACTION_LABELS[entry.action] ?? entry.action}</TableCell>
                    <TableCell>
                      <Chip size="small" label={SUBJECT_LABELS[entry.subjectType] ?? entry.subjectType} sx={{ mr: 1 }} />
                      {entry.subjectId}
                    </TableCell>
                    <TableCell>
                      <Typography variant="body2" sx={{ color: 'text.secondary' }}>{entry.details ?? ''}</Typography>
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
