import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { Alert, Box, Button, Card, Link, Stack, Tab, Tabs, Typography } from '@mui/material'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import BackIcon from '@material-symbols/svg-400/outlined/arrow_back.svg?react'
import { api } from '../api/endpoints'
import { useCurrentUser } from '../auth/AuthContext'
import { AccountHistory } from '../components/AccountHistory'
import { AccountStatusBadge } from '../components/Badges'
import { Icon } from '../components/Icon'
import { DOUBLE_RULE_SX, MONO_SX } from '../components/ledgerTableStyles'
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
        sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mb: 3, color: 'primary.text', fontWeight: 600 }}
      >
        <Icon symbol={BackIcon} fontSize="small" />
        {isAdmin ? t('detail.backToCustomer') : t('page.title')}
      </Link>

      <ErrorNotice error={account.error} />

      <Card>
        <Box sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'flex-start', justifyContent: 'space-between', gap: 3, p: 3 }}>
          <Box>
            <Typography variant="h5" component="h1">
              {data.name}
            </Typography>
            <Typography variant="subtitle2" component="p" sx={{ color: 'text.secondary', mt: 1.5 }}>
              {t('detail.availableBalance')}
            </Typography>
            <Typography variant="h4" component="p" sx={{ ...DOUBLE_RULE_SX, mt: 0.5, pb: 0.5 }}>
              {formatMoney(data.balance, data.currency)}
            </Typography>
          </Box>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <Button variant="contained" disabled={!active} onClick={() => open('transfer')}>
              {t('movement.action.transfer')}
            </Button>
            <Button variant="outlined" disabled={!active} onClick={() => open('deposit')}>
              {t('movement.action.deposit')}
            </Button>
            <Button variant="outlined" disabled={!active} onClick={() => open('withdraw')}>
              {t('movement.action.withdraw')}
            </Button>
          </Stack>
        </Box>
        <Box
          component="dl"
          sx={{
            display: 'grid',
            gridTemplateColumns: { xs: '1fr 1fr', sm: 'repeat(4, 1fr)' },
            gap: 2,
            mx: 3,
            my: 0,
            py: 2.5,
            borderTop: 1,
            borderColor: 'divider',
            '& dt': { typography: 'subtitle2', color: 'text.secondary', mb: 0.5 },
            '& dd': { m: 0, typography: 'body2', color: 'text.primary' },
          }}
        >
          <div>
            <dt>{t('detail.accountNumber')}</dt>
            <dd>
              <Box component="span" sx={MONO_SX}>{data.accountNumber}</Box>
            </dd>
          </div>
          <div>
            <dt>{t('common:fields.currency')}</dt>
            <dd>{data.currency}</dd>
          </div>
          <div>
            <dt>{t('detail.openedOn')}</dt>
            <dd>{formatInstantDate(data.createdAt)}</dd>
          </div>
          <div>
            <dt>{t('common:fields.status')}</dt>
            <Box component="dd" sx={{ display: 'flex', alignItems: 'center', gap: 1.5, flexWrap: 'wrap' }}>
              <AccountStatusBadge status={data.status} />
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
          </div>
        </Box>
        {!active && (
          <Alert severity="info" sx={{ m: 3, mt: 0 }}>
            {t('detail.inactiveNotice')}
          </Alert>
        )}
        <ErrorNotice error={statusChange.error} />
      </Card>

      <Card sx={{ mt: 3 }}>
        <Tabs value={tab} onChange={(_, value: DetailTab) => setTab(value)} sx={{ px: 3, borderBottom: 1, borderColor: 'divider' }}>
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
