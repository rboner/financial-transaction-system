import { describe, expect, it } from 'vitest'
import { formatDate, formatInstantDate } from './format'

describe('formatInstantDate', () => {
  it.each([
    ['2026-12-08T20:59:59Z', '2026-12-08'],
    ['2026-12-08T21:00:00Z', '2026-12-09'],
    ['2026-12-08T22:30:00.120Z', '2026-12-09'],
  ])('puts %s on the Istanbul day %s', (instant, istanbulDay) => {
    expect(formatInstantDate(instant)).toBe(formatDate(istanbulDay))
  })
})
