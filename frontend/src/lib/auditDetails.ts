import type { AccountStatus } from '../api/types'
import { i18n } from '../i18n'

const STATUS_CHANGE = /^from=(\w+), to=(\w+)$/
const ACCOUNT_OPENING = /^customer=(\d+), currency=(\w+)$/

function statusLabel(status: string): string {
  return i18n.exists(`accountStatus.${status}`) ? i18n.t(`accountStatus.${status as AccountStatus}`) : status
}

/** The stored details are English key=value text; formats the UI does not recognize are shown as stored. */
export function auditDetailsLabel(action: string, details: string | null): string {
  if (!details) return ''
  const statusChange = action === 'ACCOUNT_STATUS_CHANGED' && STATUS_CHANGE.exec(details)
  if (statusChange) {
    return i18n.t('details.ACCOUNT_STATUS_CHANGED', { ns: 'audit', from: statusLabel(statusChange[1]), to: statusLabel(statusChange[2]) })
  }
  const opening = action === 'ACCOUNT_OPENED' && ACCOUNT_OPENING.exec(details)
  if (opening) {
    return i18n.t('details.ACCOUNT_OPENED', { ns: 'audit', customer: opening[1], currency: opening[2] })
  }
  return details
}
