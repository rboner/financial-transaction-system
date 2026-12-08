import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import {
  Box,
  Button,
  Card,
  CardActionArea,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import AddIcon from '@material-symbols/svg-400/rounded/add.svg?react'
import { api } from '../api/endpoints'
import type { Account, Currency } from '../api/types'
import { formatMoney } from '../lib/format'
import { AccountStatusBadge } from './Badges'
import { Icon } from './Icon'
import { EmptyState, ErrorNotice } from './Notice'

const CURRENCY_OPTIONS: { value: Currency; label: string }[] = [
  { value: 'TRY', label: 'Türk lirası (TRY)' },
  { value: 'USD', label: 'ABD doları (USD)' },
  { value: 'EUR', label: 'Euro (EUR)' },
]

export function AccountList({ accounts }: { accounts: Account[] }) {
  if (accounts.length === 0) {
    return (
      <Card>
        <EmptyState title="Henüz hesap yok">Para yatırmak ve transfer yapmak için bir hesap açın.</EmptyState>
      </Card>
    )
  }
  return (
    <Stack spacing={1.5}>
      {accounts.map((account) => (
        <Card key={account.id}>
          <CardActionArea component={Link} to={`/hesaplar/${account.id}`} sx={{ px: 3, py: 2 }}>
            <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2 }}>
              <Box>
                <Box sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
                  <Typography variant="subtitle1">{account.name}</Typography>
                  {account.status === 'PASSIVE' && <AccountStatusBadge status={account.status} />}
                </Box>
                <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                  {account.accountNumber}
                </Typography>
              </Box>
              <Typography variant="h6" component="p" sx={{ textAlign: 'right' }}>
                {formatMoney(account.balance, account.currency)}
              </Typography>
            </Box>
          </CardActionArea>
        </Card>
      ))}
    </Stack>
  )
}

export function OpenAccountButton({ customerId }: { customerId: number }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [currency, setCurrency] = useState<Currency>('TRY')
  const [name, setName] = useState('')
  const mutation = useMutation({
    mutationFn: () => api.openAccount(customerId, currency, name.trim() || undefined),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['accounts', customerId] })
      setOpen(false)
      setName('')
    },
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <>
      <Button
        variant="contained"
        startIcon={<Icon symbol={AddIcon} />}
        onClick={() => {
          mutation.reset()
          setOpen(true)
        }}
      >
        Hesap aç
      </Button>
      <Dialog open={open} onClose={() => setOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Yeni hesap</DialogTitle>
        <form onSubmit={submit}>
          <DialogContent sx={{ pt: 0 }}>
            <Stack spacing={2.5} sx={{ pt: 1 }}>
              <TextField select label="Para birimi" value={currency} onChange={(e) => setCurrency(e.target.value as Currency)}>
                {CURRENCY_OPTIONS.map((option) => (
                  <MenuItem key={option.value} value={option.value}>
                    {option.label}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Hesap adı (isteğe bağlı)"
                placeholder="Örnek: Birikim"
                value={name}
                onChange={(e) => setName(e.target.value)}
                slotProps={{ htmlInput: { maxLength: 100 } }}
              />
            </Stack>
          </DialogContent>
          <ErrorNotice error={mutation.error} />
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button color="inherit" onClick={() => setOpen(false)}>
              Vazgeç
            </Button>
            <Button type="submit" variant="contained" loading={mutation.isPending}>
              Hesabı aç
            </Button>
          </DialogActions>
        </form>
      </Dialog>
    </>
  )
}
