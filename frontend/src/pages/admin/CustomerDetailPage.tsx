import { Link as RouterLink, useParams } from 'react-router'
import { Box, Card, CardContent, CardHeader, Link, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import BackIcon from '@material-symbols/svg-400/outlined/arrow_back.svg?react'
import { api } from '../../api/endpoints'
import { AccountList, OpenAccountButton } from '../../components/AccountList'
import { CustomerProfileForm } from '../../components/CustomerProfileForm'
import { Icon } from '../../components/Icon'
import { ErrorNotice, LoadingState } from '../../components/Notice'
import { PageHeader } from '../../components/PageHeader'

export function CustomerDetailPage() {
  const { t } = useTranslation('customers')
  const customerId = Number(useParams().customerId)
  const customer = useQuery({ queryKey: ['customer', customerId], queryFn: () => api.customer(customerId) })
  const accounts = useQuery({ queryKey: ['accounts', customerId], queryFn: () => api.accounts(customerId) })

  return (
    <>
      <Link
        component={RouterLink}
        to="/musteriler"
        underline="hover"
        variant="body2"
        sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mb: 2, color: 'text.secondary' }}
      >
        <Icon symbol={BackIcon} fontSize="small" />
        {t('list.title')}
      </Link>
      <ErrorNotice error={customer.error} />
      {customer.isPending && <LoadingState />}
      {customer.data && (
        <>
          <PageHeader
            title={`${customer.data.firstName} ${customer.data.lastName}`}
            description={customer.data.email}
            actions={<OpenAccountButton customerId={customerId} />}
          />
          <Stack spacing={3}>
            <Box component="section" aria-labelledby="accounts-title">
              <Typography id="accounts-title" variant="subtitle1" component="h2" sx={{ mb: 1.5 }}>
                {t('detail.accounts')}
              </Typography>
              <ErrorNotice error={accounts.error} />
              {accounts.data && <AccountList accounts={accounts.data} emptyAction={<OpenAccountButton customerId={customerId} />} />}
            </Box>
            <Card component="section">
              <CardHeader title={t('detail.profile')} slotProps={{ title: { variant: 'subtitle1', component: 'h2' } }} />
              <CardContent sx={{ pt: 0 }}>
                <CustomerProfileForm key={customer.data.id} customer={customer.data} />
              </CardContent>
            </Card>
          </Stack>
        </>
      )}
    </>
  )
}
