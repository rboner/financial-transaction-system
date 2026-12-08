import { useState, type FormEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Customer } from '../api/types'
import { fieldErrorsOf } from '../lib/errors'
import { ErrorNotice } from './Notice'

export function CustomerProfileForm({ customer }: { customer: Customer }) {
  const queryClient = useQueryClient()
  const [form, setForm] = useState({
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
  const field = (key: keyof typeof form, label: string, type = 'text', autoComplete?: string) => (
    <div className="field">
      <label htmlFor={`profile-${key}`}>{label}</label>
      <input
        id={`profile-${key}`}
        type={type}
        autoComplete={autoComplete}
        value={form[key]}
        aria-invalid={Boolean(errors[key])}
        onChange={(e) => {
          mutation.reset()
          setForm({ ...form, [key]: e.target.value })
        }}
      />
      {errors[key] && <span className="error">{errors[key]}</span>}
    </div>
  )

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <form onSubmit={submit} className="stack">
      <div className="form-grid">
        {field('firstName', 'Ad', 'text', 'given-name')}
        {field('lastName', 'Soyad', 'text', 'family-name')}
        {field('email', 'E-posta', 'email', 'email')}
        {field('phone', 'Telefon', 'tel', 'tel')}
      </div>
      <ErrorNotice error={mutation.error} />
      {mutation.isSuccess && <div className="notice success" role="status">Bilgiler kaydedildi.</div>}
      <div className="button-row">
        <button type="submit" className="button" disabled={mutation.isPending}>
          Bilgileri kaydet
        </button>
      </div>
    </form>
  )
}
