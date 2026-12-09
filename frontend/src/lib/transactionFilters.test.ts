import { describe, expect, it } from 'vitest'
import { amountRangeInverted, INITIAL_FILTERS } from './transactionFilters'

describe('amountRangeInverted', () => {
  it.each([
    ['1000', '10', true],
    ['10', '10', false],
    ['10', '1000', false],
    ['1000', '', false],
    ['abc', '10', false],
  ])('min %s and max %s: %s', (minAmount, maxAmount, expected) => {
    expect(amountRangeInverted({ ...INITIAL_FILTERS, minAmount, maxAmount })).toBe(expected)
  })
})
