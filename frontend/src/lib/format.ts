import type { Currency, Money, TransactionType } from '../api/types'
import { currentLocale, i18n } from '../i18n'
import type { Resources } from '../i18n/resources'

type FailureCode = keyof Resources['common']['failureReason']

const TIME_ZONE = 'Europe/Istanbul'

const numberFormats = new Map<string, Intl.NumberFormat>()
const dateFormats = new Map<string, Intl.DateTimeFormat>()

function numberFormat(key: string, options: Intl.NumberFormatOptions) {
  const locale = currentLocale()
  const cacheKey = `${locale}:${key}`
  let format = numberFormats.get(cacheKey)
  if (!format) {
    format = new Intl.NumberFormat(locale, options)
    numberFormats.set(cacheKey, format)
  }
  return format
}

function dateFormat(key: string, options: Intl.DateTimeFormatOptions) {
  const locale = currentLocale()
  const cacheKey = `${locale}:${key}`
  let format = dateFormats.get(cacheKey)
  if (!format) {
    format = new Intl.DateTimeFormat(locale, { timeZone: TIME_ZONE, ...options })
    dateFormats.set(cacheKey, format)
  }
  return format
}

/** Formats the decimal string as is; Intl accepts numeric strings, so no float rounding happens on the way. */
export function formatMoney(amount: Money, currency: Currency): string {
  return numberFormat(`money:${currency}`, {
    style: 'currency',
    currency,
    currencyDisplay: 'narrowSymbol',
    minimumFractionDigits: 2,
  }).format(amount as unknown as number)
}

const isZero = (amount: Money) => /^-?0+(\.0+)?$/.test(amount)

/** A zero amount has no direction, so it gets no sign; Intl would otherwise print "-0.00" as "-₺0,00". */
const unsignedZero = (amount: Money, currency: Currency) => formatMoney(amount.replace('-', ''), currency)

/** Outgoing money in ink with a true minus sign (U+2212); red is kept for errors and failures. */
export const formatMoneyOut = (amount: Money, currency: Currency) =>
  isZero(amount) ? unsignedZero(amount, currency) : `\u2212${formatMoney(amount, currency)}`

export const formatMoneyIn = (amount: Money, currency: Currency) =>
  isZero(amount) ? unsignedZero(amount, currency) : `+${formatMoney(amount, currency)}`

export function formatNumber(amount: Money): string {
  return numberFormat('number', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
    .format(amount as unknown as number)
}

export const formatCount = (value: number) => numberFormat('count', { maximumFractionDigits: 0 }).format(value)

export const formatCompactNumber = (value: number) => numberFormat('compact', { notation: 'compact' }).format(value)

/** The API sends rates as a decimal fraction string, e.g. "0.125" for 12.5%. */
export const formatPercent = (rate: string) =>
  numberFormat('percent', { style: 'percent', minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(Number(rate))

export const formatDateTime = (iso: string) =>
  dateFormat('dateTime', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })
    .format(new Date(iso))

export const formatInstantDate = (iso: string) =>
  dateFormat('date', { day: '2-digit', month: 'short', year: 'numeric' }).format(new Date(iso))

export const formatDate = (isoDate: string) => formatInstantDate(`${isoDate}T12:00:00Z`)

export function todayIso(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE }).format(new Date())
}

export function daysAgoIso(days: number): string {
  const date = new Date()
  date.setUTCDate(date.getUTCDate() - days)
  return new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE }).format(date)
}

export const typeLabel = (type: TransactionType) => i18n.t(`transactionType.${type}`)

/** Undefined for a code the UI has no text for, so callers can fall back to the server's reason. */
export function failureLabel(code: string): string | undefined {
  return i18n.exists(`failureReason.${code}`) ? i18n.t(`failureReason.${code as FailureCode}`) : undefined
}

export function counterpartyLabel(accountNumber: string | null): string {
  return accountNumber ?? i18n.t('cashAccount')
}

const CASH_SIDE: Record<TransactionType, 'source' | 'target' | 'none'> = {
  DEPOSIT: 'source',
  WITHDRAWAL: 'target',
  TRANSFER: 'none',
}

export const sourceIsCash = (type: TransactionType) => CASH_SIDE[type] === 'source'

export const targetIsCash = (type: TransactionType) => CASH_SIDE[type] === 'target'
