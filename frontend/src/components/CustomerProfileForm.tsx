import { useState, type FormEvent } from 'react'
import { Alert, Box, Button, Stack, TextField } from '@mui/material'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Customer } from '../api/types'
import { fieldErrorsOf } from '../lib/errors'
import { ErrorNotice } from './Notice'

interface ProfileFields {
  firstName: string
  lastName: string
  email: string
  phone: string
}

const FIELDS: { key: keyof ProfileFields; label: string; type: string; autoComplete: string }[] = [
  { key: 'firstName', label: 'Ad', type: 'text', autoComplete: 'given-name' },
  { key: 'lastName', label: 'Soyad', type: 'text', autoComplete: 'family-name' },
  { key: 'email', label: 'E-posta', type: 'email', autoComplete: 'email' },
  { key: 'phone', label: 'Telefon', type: 'tel', autoComplete: 'tel' },
]

export function CustomerProfileForm({ customer }: { customer: Customer }) {
  const queryClient = useQueryClient()
  const [form, setForm] = useState<ProfileFields>({
    firstName: customer.firstName,
    lastName: customer.lastName,
    email: customer.email,
    phone: customer.phone ?? '',
  })
  const mutation = useMutation({
    mutationFn: () => api.updateCustomer(customer.id, { ...form, phone: form.phone.trim() || undefined }),
    onSuccess: (updated) => {
      queryClient.setQueryData(['customer', customer.id], updated)
      queryClient.invalidateQueries({ queryKey: ['customers'] })
      queryClient.invalidateQueries({ queryKey: ['profile'] })
    },
  })
  const errors = fieldErrorsOf(mutation.error)

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <form onSubmit={submit}>
      <Stack spacing={2.5}>
        <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
          {FIELDS.map((field) => (
            <TextField
              key={field.key}
              label={field.label}
              type={field.type}
              autoComplete={field.autoComplete}
              value={form[field.key]}
              error={Boolean(errors[field.key])}
              helperText={errors[field.key]}
              onChange={(event) => {
                mutation.reset()
                setForm({ ...form, [field.key]: event.target.value })
              }}
            />
          ))}
        </Box>
        <ErrorNotice error={mutation.error} />
        {mutation.isSuccess && <Alert severity="success">Bilgiler kaydedildi.</Alert>}
        <Box>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            Bilgileri kaydet
          </Button>
        </Box>
      </Stack>
    </form>
  )
}
