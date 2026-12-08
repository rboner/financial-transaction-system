import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { Alert, Box, Button, Card, Link, Stack, Tab, Tabs, Typography } from '@mui/material'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import BackIcon from '@material-symbols/svg-400/rounded/arrow_back.svg?react'
import SendIcon from '@material-symbols/svg-400/rounded/send.svg?react'
import DepositIcon from '@material-symbols/svg-400/rounded/download.svg?react'
import WithdrawIcon from '@material-symbols/svg-400/rounded/upload.svg?react'
import { api } from '../api/endpoints'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountHistory } from '../components/AccountHistory'
import { AccountStatusBadge } from '../components/Badges'
import { Icon } from '../components/Icon'
import { MovementDialog, type MovementMode } from '../components/MovementDialog'
import { ErrorNotice, LoadingState } from '../components/Notice'
import { StatementView } from '../components/StatementView'
import { formatDate, formatMoney } from '../lib/format'

type DetailTab = 'history' | 'statement'

export function AccountDetailPage() {
  const accountId = Number(useParams().accountId)
  const user = useCurrentUser()
  const queryClient = useQueryClient()
  const [tab, setTab] = useState<DetailTab>('history')
  const [movement, setMovement] = useState<{ mode: MovementMode; attempt: number } | null>(null)

  const account = useQuery({ queryKey: ['account', accountId], queryFn: () => api.account(accountId) })
  const statusChange = useMutation({
    mutationFn: (status: 'ACTIVE' | 'PASSIVE') => api.changeAccountStatus(accountId, status),
    onSuccess: (updated) => {
      queryClient.setQueryData(['account', accountId], updated)
      queryClient.invalidateQueries({ queryKey: ['accounts', updated.customerId] })
    },
  })

  if (account.error) return <ErrorNotice error={account.error} />
  if (!account.data) return <LoadingState />

  const data = account.data
  const isAdmin = user.role === 'ADMIN'
  const active = data.status === 'ACTIVE'
  const open = (mode: MovementMode) => setMovement((current) => ({ mode, attempt: (current?.attempt ?? 0) + 1 }))

  return (
    <>
      <Link
        component={RouterLink}
        to={isAdmin ? `/musteriler/${data.customerId}` : '/hesaplar'}
        underline="hover"
        variant="body2"
        sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mb: 2, color: 'text.secondary' }}
      >
        <Icon symbol={BackIcon} fontSize="small" />
        {isAdmin ? 'Müşteriye dön' : 'Hesaplarım'}
      </Link>

      <Card>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'flex-end', justifyContent: 'space-between', gap: 3, p: 3 }}>
          <Box>
            <Typography variant="h5" component="h1">
              {data.name}
            </Typography>
            <Typography variant="body2" sx={{ color: 'text.secondary', mt: 1 }}>
              Kullanılabilir bakiye
            </Typography>
            <Typography variant="h4" component="p">
              {formatMoney(data.balance, data.currency)}
            </Typography>
          </Box>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <Button variant="contained" startIcon={<Icon symbol={SendIcon} />} disabled={!active} onClick={() => open('transfer')}>
              Para gönder
            </Button>
            <Button variant="outlined" startIcon={<Icon symbol={DepositIcon} />} disabled={!active} onClick={() => open('deposit')}>
              Para yatır
            </Button>
            <Button variant="outlined" startIcon={<Icon symbol={WithdrawIcon} />} disabled={!active} onClick={() => open('withdraw')}>
              Para çek
            </Button>
          </Stack>
        </Box>
        <Box
          sx={{
            display: 'flex',
            flexWrap: 'wrap',
            alignItems: 'center',
            columnGap: 4,
            rowGap: 1,
            px: 3,
            py: 1.5,
            borderTop: 1,
            borderColor: 'divider',
            typography: 'body2',
            color: 'text.secondary',
            '& strong': { color: 'text.primary', fontWeight: 'medium' },
          }}
        >
          <span>Hesap no <strong>{data.accountNumber}</strong></span>
          <span>Para birimi <strong>{data.currency}</strong></span>
          <span>Açılış <strong>{formatDate(data.createdAt.slice(0, 10))}</strong></span>
          <Box component="span" sx={{ display: 'inline-flex', alignItems: 'center', gap: 1 }}>
            Durum <AccountStatusBadge status={data.status} />
          </Box>
          {isAdmin && (
            <Button
              size="small"
              variant="outlined"
              color={active ? 'error' : 'primary'}
              loading={statusChange.isPending}
              onClick={() => statusChange.mutate(active ? 'PASSIVE' : 'ACTIVE')}
            >
              {active ? 'Pasife al' : 'Aktifleştir'}
            </Button>
          )}
        </Box>
        {!active && (
          <Alert severity="info" sx={{ m: 2, mt: 0 }}>
            Hesap pasif. Para hareketi yapılamaz, geçmiş görüntülenebilir.
          </Alert>
        )}
        <ErrorNotice error={statusChange.error} />
      </Card>

      <Card sx={{ mt: 3 }}>
        <Tabs value={tab} onChange={(_, value: DetailTab) => setTab(value)} sx={{ px: 2, borderBottom: 1, borderColor: 'divider' }}>
          <Tab value="history" label="İşlem geçmişi" />
          <Tab value="statement" label="Hesap ekstresi" />
        </Tabs>
        {tab === 'history' ? (
          <AccountHistory accountId={accountId} currency={data.currency} />
        ) : (
          <StatementView accountId={accountId} currency={data.currency} />
        )}
      </Card>

      {movement && (
        <MovementDialog key={movement.attempt} mode={movement.mode} account={data} onClose={() => setMovement(null)} />
      )}
    </>
  )
}
