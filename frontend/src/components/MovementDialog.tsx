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
import { ApiError } from '../api/client'
import { api } from '../api/endpoints'
import type { Account, Transaction } from '../api/types'
import { parseAmount } from '../lib/amount'
import { describeError, fieldErrorsOf } from '../lib/errors'
import { formatMoney } from '../lib/format'

export type MovementMode = 'deposit' | 'withdraw' | 'transfer'

const TITLES: Record<MovementMode, string> = { deposit: 'Para yatır', withdraw: 'Para çek', transfer: 'Para gönder' }
const SUBMIT_LABELS: Record<MovementMode, string> = { deposit: 'Yatır', withdraw: 'Çek', transfer: 'Gönder' }
const DONE_VERBS: Record<MovementMode, string> = { deposit: 'yatırıldı', withdraw: 'çekildi', transfer: 'gönderildi' }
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
      <DialogTitle>{TITLES[mode]}</DialogTitle>
      {result ? (
        <>
          <DialogContent>
            <Alert severity="success">
              {formatMoney(result.amount, result.currency)} {DONE_VERBS[mode]}. İşlem no: <strong>{result.referenceNo}</strong>
            </Alert>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button variant="contained" onClick={onClose}>
              Tamam
            </Button>
          </DialogActions>
        </>
      ) : (
        <form onSubmit={submit} noValidate>
          <DialogContent sx={{ pt: 0 }}>
            <Stack spacing={2.5}>
              <Typography variant="body2" sx={{ color: 'text.secondary' }}>
                {account.name}, {account.accountNumber}. Bakiye {formatMoney(account.balance, account.currency)}.
              </Typography>
              {mode === 'transfer' && (
                <TextField
                  label="Alıcı hesap numarası"
                  value={targetNumber}
                  onChange={(event) => setTargetNumber(event.target.value.replace(/\D/g, '').slice(0, 10))}
                  error={targetInvalid || recipient.isError || Boolean(recipientMismatch)}
                  helperText={recipientHint()}
                  slotProps={{ htmlInput: { inputMode: 'numeric', autoComplete: 'off' } }}
                  autoFocus
                />
              )}
              <TextField
                label="Tutar"
                value={amountText}
                onChange={(event) => setAmountText(event.target.value)}
                error={amountInvalid}
                helperText={amountInvalid ? 'Sıfırdan büyük, en fazla iki ondalıklı bir tutar girin.' : 'Örnek: 1.250,50'}
                placeholder="0,00"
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
                label="Açıklama (isteğe bağlı)"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                slotProps={{ htmlInput: { maxLength: 255 } }}
              />
              {mutation.error && (
                <Alert severity="error">
                  {describeError(mutation.error)}
                  {recordedFailure && <> İşlem <strong>{recordedFailure.referenceNo}</strong> numarasıyla başarısız olarak kaydedildi.</>}
                  {canRetrySameKey && ' Aynı işlemi güvenle yeniden gönderebilirsiniz, para yalnızca bir kez hareket eder.'}
                </Alert>
              )}
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button color="inherit" onClick={onClose}>
              Vazgeç
            </Button>
            <Button type="submit" variant="contained" loading={mutation.isPending} disabled={Boolean(recordedFailure)}>
              {canRetrySameKey ? 'Tekrar gönder' : SUBMIT_LABELS[mode]}
            </Button>
          </DialogActions>
        </form>
      )}
    </Dialog>
  )

  function recipientHint() {
    if (recipient.data) {
      if (recipientMismatch) {
        return `Bu hesap ${recipient.data.currency} hesabı. Yalnızca ${account.currency} hesaplarına gönderebilirsiniz.`
      }
      return `Alıcı: ${recipient.data.ownerName}${recipient.data.active ? '' : ' (hesap pasif)'}`
    }
    if (recipient.isError) return describeError(recipient.error)
    return '10 haneli hesap numarası'
  }
}
