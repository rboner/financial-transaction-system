import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type NewCustomerInput } from '../../api/endpoints'
import { Dialog } from '../../components/Dialog'
import { EmptyState, ErrorNotice } from '../../components/Notice'
import { Pagination } from '../../components/Pagination'
import { fieldErrorsOf } from '../../lib/errors'
import { formatDateTime } from '../../lib/format'

export function CustomersPage() {
  const navigate = useNavigate()
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const customers = useQuery({
    queryKey: ['customers', search, page],
    queryFn: () => api.customers({ q: search.trim() || undefined, page, size: 20 }),
    placeholderData: keepPreviousData,
  })
  const rows = customers.data?.content ?? []

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Müşteriler</h1>
          <p>Müşteri kaydı oluşturun, hesaplarını ve işlemlerini yönetin.</p>
        </div>
        <button type="button" className="button" onClick={() => setCreating(true)}>
          Müşteri ekle
        </button>
      </header>
      <div className="panel">
        <div className="filters">
          <div className="field">
            <label htmlFor="c-search">Ad, soyad veya e-posta ile ara</label>
            <input id="c-search" type="search" value={search} onChange={(e) => { setSearch(e.target.value); setPage(0) }} />
          </div>
        </div>
        <ErrorNotice error={customers.error} />
        {customers.isSuccess && rows.length === 0 ? (
          <EmptyState title={search ? 'Aramaya uyan müşteri yok' : 'Henüz müşteri yok'}>
            {!search && 'İlk müşteriyi eklemek için sağ üstteki butonu kullanın.'}
          </EmptyState>
        ) : (
          <div className="table-scroll">
            <table className="passbook">
              <thead>
                <tr>
                  <th>Ad soyad</th>
                  <th>E-posta</th>
                  <th>Telefon</th>
                  <th>Kayıt tarihi</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((customer) => (
                  <tr
                    key={customer.id}
                    tabIndex={0}
                    onClick={() => navigate(`/musteriler/${customer.id}`)}
                    onKeyDown={(e) => e.key === 'Enter' && navigate(`/musteriler/${customer.id}`)}
                  >
                    <td><strong>{customer.firstName} {customer.lastName}</strong></td>
                    <td>{customer.email}</td>
                    <td>{customer.phone ?? '—'}</td>
                    <td>{formatDateTime(customer.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {customers.data && (
          <Pagination page={customers.data.page} totalPages={customers.data.totalPages}
            totalElements={customers.data.totalElements} onChange={setPage} />
        )}
      </div>
      {creating && <CreateCustomerDialog onClose={() => setCreating(false)} />}
    </div>
  )
}

const emptyCustomer: NewCustomerInput = { firstName: '', lastName: '', email: '', phone: '', username: '', password: '' }

function CreateCustomerDialog({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [form, setForm] = useState(emptyCustomer)
  const mutation = useMutation({
    mutationFn: () => api.createCustomer({ ...form, phone: form.phone?.trim() || undefined }),
    onSuccess: (customer) => {
      queryClient.invalidateQueries({ queryKey: ['customers'] })
      navigate(`/musteriler/${customer.id}`)
    },
  })
  const errors = fieldErrorsOf(mutation.error)
  const field = (key: keyof NewCustomerInput, label: string, type = 'text', hint?: string) => (
    <div className="field">
      <label htmlFor={`new-${key}`}>{label}</label>
      <input id={`new-${key}`} type={type} autoComplete="off" value={form[key] ?? ''} aria-invalid={Boolean(errors[key])}
        onChange={(e) => setForm({ ...form, [key]: e.target.value })} />
      {errors[key] ? <span className="error">{errors[key]}</span> : hint && <span className="hint">{hint}</span>}
    </div>
  )

  function submit(event: FormEvent) {
    event.preventDefault()
    mutation.mutate()
  }

  return (
    <Dialog open title="Yeni müşteri" onClose={onClose}>
      <form onSubmit={submit} className="stack">
        <div className="form-grid">
          {field('firstName', 'Ad')}
          {field('lastName', 'Soyad')}
        </div>
        {field('email', 'E-posta', 'email')}
        {field('phone', 'Telefon (isteğe bağlı)', 'tel')}
        <div className="form-grid">
          {field('username', 'Kullanıcı adı', 'text', 'Harf, rakam, nokta veya tire')}
          {field('password', 'Geçici şifre', 'password', 'En az 8 karakter')}
        </div>
        <ErrorNotice error={mutation.error} />
        <div className="button-row">
          <button type="submit" className="button" disabled={mutation.isPending}>Müşteriyi oluştur</button>
          <button type="button" className="button secondary" onClick={onClose}>Vazgeç</button>
        </div>
      </form>
    </Dialog>
  )
}
