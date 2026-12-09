import { beforeAll, describe, expect, it } from 'vitest'
import { i18n } from '../i18n'
import { auditDetailsLabel } from './auditDetails'

describe('auditDetailsLabel', () => {
  beforeAll(async () => {
    await i18n.changeLanguage('en')
  })

  it.each([
    ['ACCOUNT_STATUS_CHANGED', 'from=ACTIVE, to=PASSIVE', 'Active → Inactive'],
    ['ACCOUNT_OPENED', 'customer=4, currency=TRY', 'Customer 4, TRY'],
    ['ACCOUNT_STATUS_CHANGED', 'from=ACTIVE, to=FROZEN', 'Active → FROZEN'],
    ['ACCOUNT_STATUS_CHANGED', 'status went from ACTIVE to PASSIVE', 'status went from ACTIVE to PASSIVE'],
    ['CUSTOMER_REGISTERED', 'from=ACTIVE, to=PASSIVE', 'from=ACTIVE, to=PASSIVE'],
    ['CUSTOMER_REGISTERED', null, ''],
  ])('%s with %s reads %s', (action, details, expected) => {
    expect(auditDetailsLabel(action, details)).toBe(expected)
  })
})
