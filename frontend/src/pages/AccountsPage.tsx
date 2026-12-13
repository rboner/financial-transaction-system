import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../api/endpoints'
import type { Account, Currency } from '../api/types'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountList, OpenAccountButton } from '../components/AccountList'
import { ErrorNotice, LoadingState } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { formatMoney } from '../lib/format'

export function AccountsPage() {
  const { t } = useTranslation('accounts')
  const user = useCurrentUser()
  const customerId = user.customerId!
  const accounts = useQuery({ queryKey: ['accounts', customerId], queryFn: () => api.accounts(customerId) })

  return (
    <>
      <PageHeader
        title={t('page.title')}
        description={
          accounts.data && accounts.data.length > 0
            ? currencyTotals(accounts.data).map((amount) => t('page.total', { amount })).join(', ')
            : undefined
        }
        actions={<OpenAccountButton customerId={customerId} />}
      />
      <ErrorNotice error={accounts.error} />
      {accounts.isPending && <LoadingState />}
      {accounts.data && <AccountList accounts={accounts.data} emptyAction={<OpenAccountButton customerId={customerId} />} />}
    </>
  )
}

/** Totals per currency, summed in integer kuruş so no float error creeps in. */
function currencyTotals(accounts: Account[]): string[] {
  const cents = new Map<Currency, bigint>()
  for (const account of accounts) {
    const [whole, fraction = '00'] = account.balance.split('.')
    const value = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2))
    cents.set(account.currency, (cents.get(account.currency) ?? 0n) + value)
  }
  return [...cents.entries()].map(([currency, value]) =>
    formatMoney(`${value / 100n}.${String(value % 100n).padStart(2, '0')}`, currency),
  )
}
