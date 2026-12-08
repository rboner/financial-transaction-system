import { useRef, useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/client'
import { api } from '../api/endpoints'
import type { Account, Transaction } from '../api/types'
import { parseAmount } from '../lib/amount'
import { describeError, fieldErrorsOf } from '../lib/errors'
import { formatMoney } from '../lib/format'
import { Dialog } from './Dialog'

export type MovementMode = 'deposit' | 'withdraw' | 'transfer'

const titles: Record<MovementMode, string> = {
  deposit: 'Para yatır',
  withdraw: 'Para çek',
  transfer: 'Para gönder',
}

const submitLabels: Record<MovementMode, string> = {
  deposit: 'Yatır',
  withdraw: 'Çek',
  transfer: 'Gönder',
}

interface MovementDialogProps {
  mode: MovementMode
  account: Account
  onClose: () => void
}

/**
 * Mount a fresh instance per attempt. The Idempotency-Key is fixed for the lifetime of the form, so pressing
 * the button again after a timeout retries the same request and the server moves the money at most once.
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
    enabled: mode === 'transfer' && /^\d{10}$/.test(targetNumber),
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

  function submit(event: FormEvent) {
    event.preventDefault()
    setTouched(true)
    if (!amount || (mode === 'transfer' && !/^\d{10}$/.test(targetNumber))) return
    mutation.mutate()
  }

  if (result) {
    return (
      <Dialog open title={titles[mode]} onClose={onClose}>
        <div className="notice success" role="status">
          {formatMoney(result.amount, result.currency)} {mode === 'deposit' ? 'yatırıldı' : mode === 'withdraw' ? 'çekildi' : 'gönderildi'}.
          İşlem no: <strong>{result.referenceNo}</strong>
        </div>
        <div className="button-row">
          <button type="button" className="button" onClick={onClose}>
            Tamam
          </button>
        </div>
      </Dialog>
    )
  }

  return (
    <Dialog open title={titles[mode]} onClose={onClose}>
      <form onSubmit={submit} className="stack" noValidate>
        <p className="muted small">
          {account.name}, {account.accountNumber}. Bakiye {formatMoney(account.balance, account.currency)}.
        </p>

        {mode === 'transfer' && (
          <div className="field">
            <label htmlFor="target">Alıcı hesap numarası</label>
            <input
              id="target"
              inputMode="numeric"
              autoComplete="off"
              maxLength={10}
              value={targetNumber}
              onChange={(event) => setTargetNumber(event.target.value.replace(/\D/g, ''))}
              aria-invalid={touched && !/^\d{10}$/.test(targetNumber)}
              aria-describedby="target-hint"
            />
            <span id="target-hint" className={recipient.isError || recipientMismatch ? 'error' : 'hint'}>
              {recipient.data
                ? recipientMismatch
                  ? `Bu hesap ${recipient.data.currency} hesabı. Yalnızca ${account.currency} hesaplarına gönderebilirsiniz.`
                  : `Alıcı: ${recipient.data.ownerName}${recipient.data.active ? '' : ' (hesap pasif)'}`
                : recipient.isError
                  ? describeError(recipient.error)
                  : '10 haneli hesap numarası'}
            </span>
          </div>
        )}

        <div className="field amount-input">
          <label htmlFor="amount">Tutar ({account.currency})</label>
          <input
            id="amount"
            inputMode="decimal"
            autoComplete="off"
            placeholder="0,00"
            value={amountText}
            onChange={(event) => setAmountText(event.target.value)}
            aria-invalid={(touched && !amount) || Boolean(fieldErrors.amount)}
            aria-describedby="amount-hint"
          />
          <span id="amount-hint" className={touched && !amount ? 'error' : 'hint'}>
            {touched && !amount ? 'Sıfırdan büyük, en fazla iki ondalıklı bir tutar girin.' : 'Örnek: 1.250,50'}
          </span>
        </div>

        <div className="field">
          <label htmlFor="description">Açıklama (isteğe bağlı)</label>
          <input id="description" maxLength={255} value={description} onChange={(event) => setDescription(event.target.value)} />
        </div>

        {mutation.error && (
          <div className="notice error" role="alert">
            {describeError(mutation.error)}
            {recordedFailure && <> İşlem <strong>{recordedFailure.referenceNo}</strong> numarasıyla başarısız olarak kaydedildi.</>}
            {canRetrySameKey && ' Aynı işlemi güvenle yeniden gönderebilirsiniz, para yalnızca bir kez hareket eder.'}
          </div>
        )}

        <div className="button-row">
          <button type="submit" className="button" disabled={mutation.isPending || Boolean(recordedFailure)}>
            {mutation.isPending ? 'İşleniyor…' : canRetrySameKey ? 'Tekrar gönder' : submitLabels[mode]}
          </button>
          <button type="button" className="button secondary" onClick={onClose}>
            Vazgeç
          </button>
        </div>
      </form>
    </Dialog>
  )
}
