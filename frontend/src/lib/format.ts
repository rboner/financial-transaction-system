import type { Currency, Money, TransactionStatus, TransactionType } from '../api/types'

const TIME_ZONE = 'Europe/Istanbul'

const moneyFormatters = new Map<Currency, Intl.NumberFormat>()

/** Formats the decimal string as is; Intl accepts numeric strings, so no float rounding happens on the way. */
export function formatMoney(amount: Money, currency: Currency): string {
  let formatter = moneyFormatters.get(currency)
  if (!formatter) {
    formatter = new Intl.NumberFormat('tr-TR', { style: 'currency', currency, minimumFractionDigits: 2 })
    moneyFormatters.set(currency, formatter)
  }
  return formatter.format(amount as unknown as number)
}

export function formatNumber(amount: Money): string {
  return new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
    .format(amount as unknown as number)
}

const dateTime = new Intl.DateTimeFormat('tr-TR', {
  timeZone: TIME_ZONE, day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
})
const dateOnly = new Intl.DateTimeFormat('tr-TR', { timeZone: TIME_ZONE, day: '2-digit', month: 'short', year: 'numeric' })

export const formatDateTime = (iso: string) => dateTime.format(new Date(iso))
export const formatDate = (isoDate: string) => dateOnly.format(new Date(`${isoDate}T12:00:00Z`))

export function todayIso(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE }).format(new Date())
}

export function daysAgoIso(days: number): string {
  const date = new Date()
  date.setUTCDate(date.getUTCDate() - days)
  return new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE }).format(date)
}

export const typeLabel: Record<TransactionType, string> = {
  DEPOSIT: 'Para yatırma',
  WITHDRAWAL: 'Para çekme',
  TRANSFER: 'Transfer',
}

export const statusLabel: Record<TransactionStatus, string> = {
  PENDING: 'Beklemede',
  SUCCESS: 'Başarılı',
  FAILED: 'Başarısız',
}

export const failureLabel: Record<string, string> = {
  INSUFFICIENT_FUNDS: 'Yetersiz bakiye',
  ACCOUNT_INACTIVE: 'Hesap pasif',
  CURRENCY_MISMATCH: 'Para birimi uyuşmuyor',
  AMOUNT_LIMIT_EXCEEDED: 'İşlem limiti aşıldı',
  LOCK_TIMEOUT: 'Hesap meşguldü',
  PROCESSING_TIMEOUT: 'Zaman aşımı',
  INTERNAL_ERROR: 'Sistem hatası',
}

export function maskedAccount(accountNumber: string | null): string {
  return accountNumber ?? 'Kasa'
}
