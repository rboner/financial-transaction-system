import { useRef, useState, type FormEvent } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  InputAdornment,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Trans, useTranslation } from 'react-i18next'
import { ApiError } from '../api/client'
import { api } from '../api/endpoints'
import type { Account, Transaction } from '../api/types'
import { parseAmount } from '../lib/amount'
import { describeError, fieldErrorsOf } from '../lib/errors'
import { formatMoney, formatNumber } from '../lib/format'

export type MovementMode = 'deposit' | 'withdraw' | 'transfer'

const ACCOUNT_NUMBER = /^\d{10}$/

interface MovementDialogProps {
  mode: MovementMode
  account: Account
  onClose: () => void
}

/**
 * Mount a fresh instance per attempt. The Idempotency-Key is fixed for the lifetime of the form, so sending
 * again after a timeout retries the same request and the server moves the money at most once.
 */
export function MovementDialog({ mode, account, onClose }: MovementDialogProps) {
  const { t } = useTranslation(['accounts', 'common'])
  const queryClient = useQueryClient()
  const idempotencyKey = useRef(crypto.randomUUID()).current
  const [amountText, setAmountText] = useState('')
  const [description, setDescription] = useState('')
  const [targetNumber, setTargetNumber] = useState('')
  const [touched, setTouched] = useState(false)
  const [result, setResult] = useState<Transaction | null>(null)

  const amount = parseAmount(amountText)
  const recipient = useQuery({
    queryKey: ['lookup', targetNumber],
    queryFn: () => api.lookupAccount(targetNumber),
    enabled: mode === 'transfer' && ACCOUNT_NUMBER.test(targetNumber),
    retry: false,
  })

  const mutation = useMutation({
    mutationFn: () => {
      const note = description.trim() || undefined
      if (mode === 'deposit') return api.deposit(idempotencyKey, { accountId: account.id, amount: amount!, description: note })
      if (mode === 'withdraw') return api.withdraw(idempotencyKey, { accountId: account.id, amount: amount!, description: note })
      return api.transfer(idempotencyKey, { fromAccountId: account.id, toAccountNumber: targetNumber, amount: amount!, description: note })
    },
    onSuccess: setResult,
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ['account', account.id] })
      queryClient.invalidateQueries({ queryKey: ['accounts'] })
      queryClient.invalidateQueries({ queryKey: ['history', account.id] })
      queryClient.invalidateQueries({ queryKey: ['statement', account.id] })
    },
  })

  const fieldErrors = fieldErrorsOf(mutation.error)
  const recordedFailure = mutation.error instanceof ApiError ? mutation.error.transaction : undefined
  const canRetrySameKey = mutation.error instanceof TypeError || (mutation.error instanceof ApiError && mutation.error.status >= 500)
  const recipientMismatch = recipient.data && recipient.data.currency !== account.currency
  const targetInvalid = touched && !ACCOUNT_NUMBER.test(targetNumber)
  const amountInvalid = (touched && !amount) || Boolean(fieldErrors.amount)

  function submit(event: FormEvent) {
    event.preventDefault()
    setTouched(true)
    if (!amount || (mode === 'transfer' && !ACCOUNT_NUMBER.test(targetNumber))) return
    mutation.mutate()
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>{t(`movement.action.${mode}`)}</DialogTitle>
      {result ? (
        <>
          <DialogContent>
            <Alert severity="success">
              {t(`movement.done.${mode}`, { amount: formatMoney(result.amount, result.currency) })}{' '}
              <Trans
                ns="accounts"
                i18nKey="movement.referenceNo"
                values={{ referenceNo: result.referenceNo }}
                components={{ strong: <strong /> }}
              />
            </Alert>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button variant="contained" onClick={onClose}>
              {t('movement.ok')}
            </Button>
          </DialogActions>
        </>
      ) : (
        <form onSubmit={submit} noValidate>
          <DialogContent sx={{ pt: 0 }}>
            <Stack spacing={2.5}>
              <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                {t('movement.accountSummary', {
                  name: account.name,
                  accountNumber: account.accountNumber,
                  balance: formatMoney(account.balance, account.currency),
                })}
              </Typography>
              {mode === 'transfer' && (
                <TextField
                  label={t('movement.recipient.label')}
                  value={targetNumber}
                  onChange={(event) => setTargetNumber(event.target.value.replace(/\D/g, '').slice(0, 10))}
                  error={targetInvalid || recipient.isError || Boolean(recipientMismatch)}
                  helperText={recipientHint()}
                  slotProps={{ htmlInput: { inputMode: 'numeric', autoComplete: 'off' } }}
                  autoFocus
                />
              )}
              <TextField
                label={t('common:fields.amount')}
                value={amountText}
                onChange={(event) => setAmountText(event.target.value)}
                error={amountInvalid}
                helperText={
                  amountInvalid ? t('movement.amount.invalid') : t('movement.amount.example', { example: formatNumber('1250.50') })
                }
                placeholder={formatNumber('0.00')}
                autoFocus={mode !== 'transfer'}
                slotProps={{
                  htmlInput: { inputMode: 'decimal', autoComplete: 'off' },
                  input: {
                    endAdornment: <InputAdornment position="end">{account.currency}</InputAdornment>,
                    sx: { typography: 'h6' },
                  },
                }}
              />
              <TextField
                label={t('movement.descriptionLabel')}
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                slotProps={{ htmlInput: { maxLength: 255 } }}
              />
              {mutation.error && (
                <Alert severity="error">
                  {describeError(mutation.error)}
                  {recordedFailure && (
                    <>
                      {' '}
                      <Trans
                        ns="accounts"
                        i18nKey="movement.recordedFailure"
                        values={{ referenceNo: recordedFailure.referenceNo }}
                        components={{ strong: <strong /> }}
                      />
                    </>
                  )}
                  {canRetrySameKey && ` ${t('movement.retrySafe')}`}
                </Alert>
              )}
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button color="inherit" onClick={onClose}>
              {t('common:actions.cancel')}
            </Button>
            <Button type="submit" variant="contained" loading={mutation.isPending} disabled={Boolean(recordedFailure)}>
              {canRetrySameKey ? t('movement.resend') : t(`movement.submit.${mode}`)}
            </Button>
          </DialogActions>
        </form>
      )}
    </Dialog>
  )

  function recipientHint() {
    if (recipient.data) {
      if (recipientMismatch) {
        return t('movement.recipient.currencyMismatch', {
          recipientCurrency: recipient.data.currency,
          accountCurrency: account.currency,
        })
      }
      const name = recipient.data.ownerName
      return recipient.data.active ? t('movement.recipient.owner', { name }) : t('movement.recipient.ownerInactive', { name })
    }
    if (recipient.isError) return describeError(recipient.error)
    return t('movement.recipient.hint')
  }
}
