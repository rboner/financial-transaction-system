import { useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountList, OpenAccountButton } from '../components/AccountList'
import { ErrorNotice } from '../components/Notice'
import { formatMoney } from '../lib/format'
import type { Account, Currency } from '../api/types'

export function AccountsPage() {
  const user = useCurrentUser()
  const customerId = user.customerId!
  const accounts = useQuery({ queryKey: ['accounts', customerId], queryFn: () => api.accounts(customerId) })

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Hesaplarım</h1>
          {accounts.data && accounts.data.length > 0 && <p>{totalsLine(accounts.data)}</p>}
        </div>
        <OpenAccountButton customerId={customerId} />
      </header>
      <ErrorNotice error={accounts.error} />
      {accounts.data && <AccountList accounts={accounts.data} />}
    </div>
  )
}

/** Totals per currency, summed with integer kuruş so no float error creeps in. */
function totalsLine(accounts: Account[]): string {
  const cents = new Map<Currency, bigint>()
  for (const account of accounts) {
    const [whole, fraction = '00'] = account.balance.split('.')
    const value = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2))
    cents.set(account.currency, (cents.get(account.currency) ?? 0n) + value)
  }
  return [...cents.entries()]
    .map(([currency, value]) => {
      const text = `${value / 100n}.${String(value % 100n).padStart(2, '0')}`
      return `${formatMoney(text, currency)} toplam`
    })
    .join(', ')
}
