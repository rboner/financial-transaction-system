import { useState, type FormEvent } from 'react'
import { Alert, Box, Button, Stack, TextField } from '@mui/material'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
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

function fieldsOf(customer: Customer): ProfileFields {
  return {
    firstName: customer.firstName,
    lastName: customer.lastName,
    email: customer.email,
    phone: customer.phone ?? '',
  }
}

const FIELDS: { key: keyof ProfileFields; type: string; autoComplete: string }[] = [
  { key: 'firstName', type: 'text', autoComplete: 'given-name' },
  { key: 'lastName', type: 'text', autoComplete: 'family-name' },
  { key: 'email', type: 'email', autoComplete: 'email' },
  { key: 'phone', type: 'tel', autoComplete: 'tel' },
]

export function CustomerProfileForm({ customer }: { customer: Customer }) {
  const { t } = useTranslation('customers')
  const queryClient = useQueryClient()
  const [form, setForm] = useState<ProfileFields>(() => fieldsOf(customer))
  const mutation = useMutation({
    mutationFn: () => api.updateCustomer(customer.id, { ...form, phone: form.phone.trim() || undefined }),
    onSuccess: (updated) => {
      setForm(fieldsOf(updated))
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
    <form onSubmit={submit} noValidate>
      <Stack spacing={2.5}>
        <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
          {FIELDS.map((field) => (
            <TextField
              key={field.key}
              label={field.key === 'phone' ? t('create.fields.phone') : t(`fields.${field.key}`)}
              type={field.type}
              autoComplete={field.autoComplete}
              value={form[field.key]}
              error={Boolean(errors[field.key])}
              helperText={errors[field.key]}
              disabled={mutation.isPending}
              onChange={(event) => {
                mutation.reset()
                setForm({ ...form, [field.key]: event.target.value })
              }}
            />
          ))}
        </Box>
        <ErrorNotice error={mutation.error} />
        {mutation.isSuccess && <Alert severity="success">{t('profileForm.saved')}</Alert>}
        <Box>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            {t('profileForm.submit')}
          </Button>
        </Box>
      </Stack>
    </form>
  )
}
