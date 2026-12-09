import { Card, CardContent } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../api/endpoints'
import { CustomerProfileForm } from '../components/CustomerProfileForm'
import { ErrorNotice, LoadingState } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'

export function ProfilePage() {
  const { t } = useTranslation('shell')
  const profile = useQuery({ queryKey: ['profile'], queryFn: api.myProfile })
  return (
    <>
      <PageHeader title={t('profile.title')} description={t('profile.description')} />
      <ErrorNotice error={profile.error} />
      {profile.isPending && <LoadingState />}
      {profile.data && (
        <Card>
          <CardContent sx={{ p: 3 }}>
            <CustomerProfileForm customer={profile.data} />
          </CardContent>
        </Card>
      )}
    </>
  )
}
