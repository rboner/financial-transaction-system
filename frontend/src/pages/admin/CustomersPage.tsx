import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import {
  Box,
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  InputAdornment,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
} from '@mui/material'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import AddIcon from '@material-symbols/svg-400/outlined/add.svg?react'
import SearchIcon from '@material-symbols/svg-400/outlined/search.svg?react'
import { api, type NewCustomerInput } from '../../api/endpoints'
import { Icon } from '../../components/Icon'
import { CLICKABLE_ROW_SX, LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { Pagination } from '../../components/Pagination'
import { fieldErrorsOf } from '../../lib/errors'
import { formatDateTime } from '../../lib/format'

export function CustomersPage() {
  const { t } = useTranslation('customers')
  const navigate = useNavigate()
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [creating, setCreating] = useState(false)
  const customers = useQuery({
    queryKey: ['customers', search, page, size],
    queryFn: () => api.customers({ q: search.trim() || undefined, page, size }),
    placeholderData: keepPreviousData,
  })
  const rows = customers.data?.content ?? []

  return (
    <>
      <PageHeader
        title={t('list.title')}
        description={t('list.description')}
        actions={
          <Button variant="contained" startIcon={<Icon symbol={AddIcon} />} onClick={() => setCreating(true)}>
            {t('list.add')}
          </Button>
        }
      />
      <Card>
        <Box sx={{ p: 2, bgcolor: 'background.highlighted1', borderBottom: 1, borderColor: 'divider' }}>
          <TextField
            size="small"
            fullWidth
            type="search"
            label={t('list.search')}
            value={search}
            onChange={(event) => {
              setSearch(event.target.value)
              setPage(0)
            }}
            slotProps={{ input: { startAdornment: <InputAdornment position="start"><Icon symbol={SearchIcon} fontSize="small" /></InputAdornment> } }}
          />
        </Box>
        <ErrorNotice error={customers.error} />
        {customers.isSuccess && rows.length === 0 ? (
          <EmptyState title={search ? t('list.noMatches') : t('list.empty')}>
            {!search && t('list.emptyHint')}
          </EmptyState>
        ) : (
          <TableContainer>
            <Table size="small" sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>{t('list.columns.name')}</TableCell>
                  <TableCell>{t('fields.email')}</TableCell>
                  <TableCell>{t('fields.phone')}</TableCell>
                  <TableCell>{t('list.columns.registeredAt')}</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((customer) => (
                  <TableRow
                    key={customer.id}
                    hover
                    tabIndex={0}
                    sx={CLICKABLE_ROW_SX}
                    onClick={() => navigate(`/musteriler/${customer.id}`)}
                    onKeyDown={(event) => event.key === 'Enter' && navigate(`/musteriler/${customer.id}`)}
                  >
                    <TableCell sx={{ fontWeight: 'medium' }}>
                      {customer.firstName} {customer.lastName}
                    </TableCell>
                    <TableCell>{customer.email}</TableCell>
                    <TableCell>{customer.phone ?? '–'}</TableCell>
                    <TableCell>{formatDateTime(customer.createdAt)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
        {customers.data && (
          <Pagination
            page={customers.data.page}
            size={size}
            totalElements={customers.data.totalElements}
            onPageChange={setPage}
            onSizeChange={(next) => {
              setSize(next)
              setPage(0)
            }}
          />
        )}
      </Card>
      {creating && <CreateCustomerDialog onClose={() => setCreating(false)} />}
    </>
  )
}

const EMPTY_CUSTOMER: NewCustomerInput = { firstName: '', lastName: '', email: '', phone: '', username: '', password: '' }

const NEW_CUSTOMER_FIELDS: { key: keyof NewCustomerInput; type?: string; hint?: 'username' | 'password'; half?: boolean }[] = [
  { key: 'firstName', half: true },
  { key: 'lastName', half: true },
  { key: 'email', type: 'email' },
  { key: 'phone', type: 'tel' },
  { key: 'username', hint: 'username', half: true },
  { key: 'password', type: 'password', hint: 'password', half: true },
]

function CreateCustomerDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation(['customers', 'common'])
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [form, setForm] = useState(EMPTY_CUSTOMER)
  const mutation = useMutation({
    mutationFn: () => api.createCustomer({ ...form, phone: form.phone?.trim() || undefined }),
    onSuccess: (customer) => {
      queryClient.invalidateQueries({ queryKey: ['customers'] })
      navigate(`/musteriler/${customer.id}`)
    },
  })
  const errors = fieldErrorsOf(mutation.error)

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{t('create.title')}</DialogTitle>
      <form onSubmit={submit} noValidate>
        <DialogContent sx={{ pt: 0 }}>
          <Stack spacing={2.5} sx={{ pt: 1 }}>
            <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
              {NEW_CUSTOMER_FIELDS.map((field) => (
                <TextField
                  key={field.key}
                  label={t(`create.fields.${field.key}`)}
                  type={field.type ?? 'text'}
                  autoComplete="off"
                  value={form[field.key] ?? ''}
                  error={Boolean(errors[field.key])}
                  helperText={errors[field.key] ?? (field.hint && t(`create.hints.${field.hint}`))}
                  onChange={(event) => {
                    mutation.reset()
                    setForm({ ...form, [field.key]: event.target.value })
                  }}
                  sx={{ gridColumn: field.half ? 'auto' : '1 / -1' }}
                />
              ))}
            </Box>
          </Stack>
        </DialogContent>
        <ErrorNotice error={mutation.error} />
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button color="inherit" onClick={onClose}>
            {t('common:actions.cancel')}
          </Button>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            {t('create.submit')}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
