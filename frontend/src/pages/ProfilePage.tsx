import { Card, CardContent } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import { CustomerProfileForm } from '../components/CustomerProfileForm'
import { ErrorNotice, LoadingState } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'

export function ProfilePage() {
  const profile = useQuery({ queryKey: ['profile'], queryFn: api.myProfile })
  return (
    <>
      <PageHeader title="Profilim" description="İletişim bilgilerinizi güncel tutun." />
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
