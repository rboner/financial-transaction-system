import { useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import type { Account, Currency } from '../api/types'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountList, OpenAccountButton } from '../components/AccountList'
import { ErrorNotice, LoadingState } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { formatMoney } from '../lib/format'

export function AccountsPage() {
  const user = useCurrentUser()
  const customerId = user.customerId!
  const accounts = useQuery({ queryKey: ['accounts', customerId], queryFn: () => api.accounts(customerId) })

  return (
    <>
      <PageHeader
        title="Hesaplarım"
        description={accounts.data && accounts.data.length > 0 ? totalsLine(accounts.data) : undefined}
        actions={<OpenAccountButton customerId={customerId} />}
      />
      <ErrorNotice error={accounts.error} />
      {accounts.isPending && <LoadingState />}
      {accounts.data && <AccountList accounts={accounts.data} />}
    </>
  )
}

/** Totals per currency, summed in integer kuruş so no float error creeps in. */
function totalsLine(accounts: Account[]): string {
  const cents = new Map<Currency, bigint>()
  for (const account of accounts) {
    const [whole, fraction = '00'] = account.balance.split('.')
    const value = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2))
    cents.set(account.currency, (cents.get(account.currency) ?? 0n) + value)
  }
  return [...cents.entries()]
    .map(([currency, value]) => `${formatMoney(`${value / 100n}.${String(value % 100n).padStart(2, '0')}`, currency)} toplam`)
    .join(', ')
}
