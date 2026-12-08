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
import AddIcon from '@material-symbols/svg-400/rounded/add.svg?react'
import SearchIcon from '@material-symbols/svg-400/rounded/search.svg?react'
import { api, type NewCustomerInput } from '../../api/endpoints'
import { Icon } from '../../components/Icon'
import { CLICKABLE_ROW_SX, LEDGER_TABLE_SX } from '../../components/ledgerTableStyles'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'
import { Pagination } from '../../components/Pagination'
import { fieldErrorsOf } from '../../lib/errors'
import { formatDateTime } from '../../lib/format'

export function CustomersPage() {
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
        title="Müşteriler"
        description="Müşteri kaydı oluşturun, hesaplarını ve işlemlerini yönetin."
        actions={
          <Button variant="contained" startIcon={<Icon symbol={AddIcon} />} onClick={() => setCreating(true)}>
            Müşteri ekle
          </Button>
        }
      />
      <Card>
        <Box sx={{ p: 2, bgcolor: 'background.highlighted1', borderBottom: 1, borderColor: 'divider' }}>
          <TextField
            size="small"
            fullWidth
            type="search"
            label="Ad, soyad veya e-posta ile ara"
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
          <EmptyState title={search ? 'Aramaya uyan müşteri yok' : 'Henüz müşteri yok'}>
            {!search && 'İlk müşteriyi eklemek için sağ üstteki butonu kullanın.'}
          </EmptyState>
        ) : (
          <TableContainer>
            <Table size="small" sx={LEDGER_TABLE_SX}>
              <TableHead>
                <TableRow>
                  <TableCell>Ad soyad</TableCell>
                  <TableCell>E-posta</TableCell>
                  <TableCell>Telefon</TableCell>
                  <TableCell>Kayıt tarihi</TableCell>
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

const NEW_CUSTOMER_FIELDS: { key: keyof NewCustomerInput; label: string; type?: string; hint?: string; half?: boolean }[] = [
  { key: 'firstName', label: 'Ad', half: true },
  { key: 'lastName', label: 'Soyad', half: true },
  { key: 'email', label: 'E-posta', type: 'email' },
  { key: 'phone', label: 'Telefon (isteğe bağlı)', type: 'tel' },
  { key: 'username', label: 'Kullanıcı adı', hint: 'Harf, rakam, nokta veya tire', half: true },
  { key: 'password', label: 'Geçici şifre', type: 'password', hint: 'En az 8 karakter', half: true },
]

function CreateCustomerDialog({ onClose }: { onClose: () => void }) {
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
      <DialogTitle>Yeni müşteri</DialogTitle>
      <form onSubmit={submit}>
        <DialogContent sx={{ pt: 0 }}>
          <Stack spacing={2.5} sx={{ pt: 1 }}>
            <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
              {NEW_CUSTOMER_FIELDS.map((field) => (
                <TextField
                  key={field.key}
                  label={field.label}
                  type={field.type ?? 'text'}
                  autoComplete="off"
                  value={form[field.key] ?? ''}
                  error={Boolean(errors[field.key])}
                  helperText={errors[field.key] ?? field.hint}
                  onChange={(event) => setForm({ ...form, [field.key]: event.target.value })}
                  sx={{ gridColumn: field.half ? 'auto' : '1 / -1' }}
                />
              ))}
            </Box>
          </Stack>
        </DialogContent>
        <ErrorNotice error={mutation.error} />
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button color="inherit" onClick={onClose}>
            Vazgeç
          </Button>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            Müşteriyi oluştur
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
