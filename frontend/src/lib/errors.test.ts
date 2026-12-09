import { describe, expect, it } from 'vitest'
import { ApiError } from '../api/client'
import { canResendSameKey } from './errors'

const recorded = { referenceNo: 'TRX20260101000001' }

describe('canResendSameKey', () => {
  it.each([
    ['a lost connection', true, new TypeError('Failed to fetch')],
    ['a proxy error without a body', true, new ApiError(502, { detail: 'HTTP 502' })],
    ['a request still in progress', true, new ApiError(409, { code: 'TRANSACTION_IN_PROGRESS' })],
    ['a lock timeout recorded as failed', false, new ApiError(503, { code: 'LOCK_TIMEOUT', transaction: recorded })],
    ['a replayed internal error', false, new ApiError(500, { code: 'INTERNAL_ERROR', transaction: recorded })],
    ['a concurrent modification', false, new ApiError(409, { code: 'CONCURRENT_MODIFICATION' })],
    ['a business rejection', false, new ApiError(422, { code: 'INSUFFICIENT_FUNDS', transaction: recorded })],
    ['no error', false, null],
  ])('%s: %s', (_case, expected, error) => {
    expect(canResendSameKey(error)).toBe(expected)
  })
})
