import { ApiError } from '../api/client'
import { i18n } from '../i18n'
import type { Resources } from '../i18n/resources'

type ErrorCode = keyof Resources['errors']['code']

/** Text for an error in the active language; read at render time, so callers re-render through useTranslation. */
export function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    if (i18n.exists(`code.${error.code}`, { ns: 'errors' })) {
      return i18n.t(`code.${error.code as ErrorCode}`, { ns: 'errors' })
    }
    // Codes the API never sends come from a proxy, e.g. an nginx 502 page, so there is no detail worth showing.
    return i18n.t(error.status >= 500 ? 'serverUnavailable' : 'unexpected', { ns: 'errors' })
  }
  if (error instanceof TypeError) {
    return i18n.t('network', { ns: 'errors' })
  }
  return i18n.t('unexpected', { ns: 'errors' })
}

/** A response that carries the recorded transaction has a known outcome, so only a fresh key can try again. */
export function canResendSameKey(error: unknown): boolean {
  if (error instanceof TypeError) return true
  if (!(error instanceof ApiError) || error.transaction) return false
  return error.status >= 500 || error.code === 'TRANSACTION_IN_PROGRESS'
}

/** Field messages arrive already translated: the API reads the Accept-Language header the client sends. */
export function fieldErrorsOf(error: unknown): Record<string, string> {
  if (!(error instanceof ApiError)) return {}
  return Object.fromEntries(error.fieldErrors.map((e) => [e.field, e.message]))
}
