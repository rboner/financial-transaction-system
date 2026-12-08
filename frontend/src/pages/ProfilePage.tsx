import { useQuery } from '@tanstack/react-query'
import { api } from '../api/endpoints'
import { CustomerProfileForm } from '../components/CustomerProfileForm'
import { ErrorNotice } from '../components/Notice'

export function ProfilePage() {
  const profile = useQuery({ queryKey: ['profile'], queryFn: api.myProfile })
  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Profilim</h1>
          <p>İletişim bilgilerinizi güncel tutun.</p>
        </div>
      </header>
      <ErrorNotice error={profile.error} />
      {profile.data && (
        <div className="panel">
          <div className="panel-body">
            <CustomerProfileForm customer={profile.data} />
          </div>
        </div>
      )}
    </div>
  )
}
