import { Link, useParams } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/endpoints'
import { AccountList, OpenAccountButton } from '../../components/AccountList'
import { CustomerProfileForm } from '../../components/CustomerProfileForm'
import { ErrorNotice } from '../../components/Notice'

export function CustomerDetailPage() {
  const customerId = Number(useParams().customerId)
  const customer = useQuery({ queryKey: ['customer', customerId], queryFn: () => api.customer(customerId) })
  const accounts = useQuery({ queryKey: ['accounts', customerId], queryFn: () => api.accounts(customerId) })

  return (
    <div className="page">
      <Link className="back-link" to="/musteriler">Müşteriler</Link>
      <ErrorNotice error={customer.error} />
      {customer.data && (
        <div className="stack">
          <header className="page-header" style={{ marginBottom: 0 }}>
            <div>
              <h1>{customer.data.firstName} {customer.data.lastName}</h1>
              <p>{customer.data.email}</p>
            </div>
            <OpenAccountButton customerId={customerId} />
          </header>
          <section className="stack" aria-labelledby="accounts-title">
            <h2 id="accounts-title">Hesaplar</h2>
            <ErrorNotice error={accounts.error} />
            {accounts.data && <AccountList accounts={accounts.data} />}
          </section>
          <section className="panel" aria-labelledby="profile-title">
            <div className="panel-header"><h2 id="profile-title">Müşteri bilgileri</h2></div>
            <div className="panel-body">
              <CustomerProfileForm key={customer.data.updatedAt} customer={customer.data} />
            </div>
          </section>
        </div>
      )}
    </div>
  )
}
