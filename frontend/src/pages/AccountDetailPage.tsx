import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { Alert, Box, Button, Card, Link, Stack, Tab, Tabs, Typography } from '@mui/material'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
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
import { formatInstantDate, formatMoney } from '../lib/format'

type DetailTab = 'history' | 'statement'

export function AccountDetailPage() {
  const { t } = useTranslation(['accounts', 'common'])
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

  if (!account.data) return account.error ? <ErrorNotice error={account.error} /> : <LoadingState />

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
        {isAdmin ? t('detail.backToCustomer') : t('page.title')}
      </Link>

      <ErrorNotice error={account.error} />

      <Card>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'flex-end', justifyContent: 'space-between', gap: 3, p: 3 }}>
          <Box>
            <Typography variant="h5" component="h1">
              {data.name}
            </Typography>
            <Typography variant="body2" sx={{ color: 'text.secondary', mt: 1 }}>
              {t('detail.availableBalance')}
            </Typography>
            <Typography variant="h4" component="p">
              {formatMoney(data.balance, data.currency)}
            </Typography>
          </Box>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <Button variant="contained" startIcon={<Icon symbol={SendIcon} />} disabled={!active} onClick={() => open('transfer')}>
              {t('movement.action.transfer')}
            </Button>
            <Button variant="outlined" startIcon={<Icon symbol={DepositIcon} />} disabled={!active} onClick={() => open('deposit')}>
              {t('movement.action.deposit')}
            </Button>
            <Button variant="outlined" startIcon={<Icon symbol={WithdrawIcon} />} disabled={!active} onClick={() => open('withdraw')}>
              {t('movement.action.withdraw')}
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
          <span>{t('detail.accountNumber')} <strong>{data.accountNumber}</strong></span>
          <span>{t('common:fields.currency')} <strong>{data.currency}</strong></span>
          <span>{t('detail.openedOn')} <strong>{formatInstantDate(data.createdAt)}</strong></span>
          <Box component="span" sx={{ display: 'inline-flex', alignItems: 'center', gap: 1 }}>
            {t('common:fields.status')} <AccountStatusBadge status={data.status} />
          </Box>
          {isAdmin && (
            <Button
              size="small"
              variant="outlined"
              color={active ? 'error' : 'primary'}
              loading={statusChange.isPending}
              onClick={() => statusChange.mutate(active ? 'PASSIVE' : 'ACTIVE')}
            >
              {active ? t('detail.deactivate') : t('detail.activate')}
            </Button>
          )}
        </Box>
        {!active && (
          <Alert severity="info" sx={{ m: 2, mt: 0 }}>
            {t('detail.inactiveNotice')}
          </Alert>
        )}
        <ErrorNotice error={statusChange.error} />
      </Card>

      <Card sx={{ mt: 3 }}>
        <Tabs value={tab} onChange={(_, value: DetailTab) => setTab(value)} sx={{ px: 2, borderBottom: 1, borderColor: 'divider' }}>
          <Tab value="history" label={t('detail.tabs.history')} />
          <Tab value="statement" label={t('detail.tabs.statement')} />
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
